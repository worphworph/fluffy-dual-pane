package app.fluffy

import android.net.Uri
import android.provider.DocumentsContract

/** Guard direct copy/move before entering the existing file operation queue. */
internal object DualPaneTransferPolicy {
    private val localSchemes = setOf("file", "root", "shizuku")

    internal fun sameOrNested(source: String, target: String): Boolean {
        val parent = source.trimEnd('/')
        val child = target.trimEnd('/')
        return child == parent || child.startsWith("$parent/")
    }

    private fun identity(uri: Uri): Pair<String, String>? {
        val scheme = uri.scheme ?: return null
        return when {
            scheme in localSchemes -> "local" to (uri.path ?: return null)
            scheme == "content" -> {
                val id = runCatching { DocumentsContract.getDocumentId(uri) }.getOrElse {
                    runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
                } ?: return null
                "content:${uri.authority}" to id
            }
            scheme in setOf("smb", "ftp", "sftp", "webdav") ->
                "$scheme:${uri.authority}" to (uri.path ?: return null)
            else -> null
        }
    }

    fun blocked(sources: List<Uri>, current: Uri?, destination: Uri): Boolean {
        if (current == destination || destination in sources) return true
        val dest = identity(destination) ?: return false
        val parent = current?.let(::identity)
        if (parent != null && parent.first == dest.first &&
            parent.second.trimEnd('/') == dest.second.trimEnd('/')) return true
        return sources.any { source ->
            val id = identity(source)
            id != null && id.first == dest.first && sameOrNested(id.second, dest.second)
        }
    }
}
