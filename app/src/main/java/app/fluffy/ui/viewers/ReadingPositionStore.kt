package app.fluffy.ui.viewers

import android.content.Context
import java.security.MessageDigest

internal data class ReadingPosition(
    val page: Int, val pageCount: Int, val layout: String = "original", val hint: String = ""
) {
    fun clamped(count: Int): Int = page.coerceIn(0, (count - 1).coerceAtLeast(0))
    fun sameLocation(other: ReadingPosition?): Boolean =
        other != null && page == other.page && pageCount == other.pageCount && layout == other.layout
}

internal fun readingPositionKey(originalUri: String): String =
    MessageDigest.getInstance("SHA-256").digest(originalUri.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it.toInt() and 255) }

/** Private local state; never stores a temporary document URI or sends it to a server. */
internal class ReadingPositionStore(context: Context, originalUri: String) {
    private val prefs = context.getSharedPreferences("reader_last_position", Context.MODE_PRIVATE)
    private val key = readingPositionKey(originalUri)

    fun load(): ReadingPosition? {
        val count = prefs.getInt("$key.count", 0)
        val page = prefs.getInt("$key.page", -1)
        if (count <= 0 || page !in 0 until count) return null
        return ReadingPosition(page, count, prefs.getString("$key.layout", "original") ?: "original",
            prefs.getString("$key.hint", "") ?: "")
    }

    fun save(position: ReadingPosition) {
        if (position.page !in 0 until position.pageCount) return
        prefs.edit().putInt("$key.page", position.page).putInt("$key.count", position.pageCount)
            .putString("$key.layout", position.layout).putString("$key.hint", position.hint).apply()
    }

    // A slow native text hint must never replace a more recent settled page.
    fun addHint(position: ReadingPosition, hint: String) {
        if (hint.isNotBlank() && position.sameLocation(load())) save(position.copy(hint = hint))
    }
}
