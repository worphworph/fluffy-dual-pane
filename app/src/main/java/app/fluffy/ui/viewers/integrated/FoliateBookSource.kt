package app.fluffy.ui.viewers.integrated

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal object BookRange {
    fun valid(start: Long, end: Long, size: Long): Boolean =
        size > 0 && start >= 0 && end >= start && end <= size
}

/** Seekable, local-only backing file; each response reads its own position, never the whole archive. */
internal class FoliateBookSource private constructor(
    private val input: ParcelFileDescriptor.AutoCloseInputStream,
    private val channel: FileChannel,
    val size: Long,
    private val temporary: File?
) : AutoCloseable {
    fun stream(start: Long, end: Long): InputStream {
        require(BookRange.valid(start, end, size))
        return object : InputStream() {
            private var position = start
            override fun read(): Int {
                val b = ByteArray(1)
                return if (read(b, 0, 1) == -1) -1 else b[0].toInt() and 255
            }
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (length == 0) return 0
                if (position >= end) return -1
                val count = minOf(length.toLong(), end - position).toInt()
                val bytes = channel.read(ByteBuffer.wrap(buffer, offset, count), position)
                if (bytes > 0) position += bytes
                return bytes
            }
            // The per-response stream must not close the shared seekable backing file.
            override fun close() = Unit
        }
    }

    override fun close() {
        runCatching { input.close() }
        temporary?.delete()
    }

    companion object {
        private fun fromDescriptor(descriptor: ParcelFileDescriptor, temporary: File?): FoliateBookSource {
            val input = ParcelFileDescriptor.AutoCloseInputStream(descriptor)
            try {
                val channel = input.channel
                val size = descriptor.statSize.takeIf { it > 0 } ?: channel.size()
                require(size > 0 && channel.read(ByteBuffer.allocate(1), 0) == 1)
                return FoliateBookSource(input, channel, size, temporary)
            } catch (e: Exception) {
                input.close()
                throw e
            }
        }

        suspend fun open(context: Context, uri: Uri): FoliateBookSource {
            require(uri.scheme in setOf("content", "file"))
            val resolver = context.contentResolver
            runCatching { resolver.openFileDescriptor(uri, "r") }.getOrNull()?.let { descriptor ->
                runCatching { fromDescriptor(descriptor, null) }.getOrNull()?.let { return it }
            }
            // A non-seekable SAF/cloud provider is staged on disk, not in the Java/JS heap.
            val dir = File(context.cacheDir, "integrated-reader").apply { mkdirs() }
            dir.listFiles()?.filter { it.isFile && it.name.startsWith("book-") &&
                System.currentTimeMillis() - it.lastModified() > 24L * 60 * 60 * 1000 }?.forEach { it.delete() }
            val temp = File.createTempFile("book-", ".tmp", dir)
            try {
                resolver.openInputStream(uri)?.use { source ->
                    temp.outputStream().use { target ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = source.read(buffer)
                            if (read < 0) break
                            target.write(buffer, 0, read)
                        }
                    }
                } ?: error("Cannot open source")
                return fromDescriptor(ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY), temp)
            } catch (e: Throwable) {
                temp.delete()
                throw e
            }
        }
    }
}
