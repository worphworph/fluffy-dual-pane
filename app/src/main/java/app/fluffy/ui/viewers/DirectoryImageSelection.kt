package app.fluffy.ui.viewers

/** Ordered, metadata-only snapshot of the currently visible directory. */
internal data class DirectoryImageEntry(val uri: String, val isImage: Boolean)
internal data class DirectoryImageSelection(val uris: List<String>, val selectedIndex: Int) {
    companion object {
        fun fromVisible(rows: List<DirectoryImageEntry>, selected: String): DirectoryImageSelection {
            val images = rows.asSequence().filter { it.isImage || it.uri == selected }.map { it.uri }.distinct().toList()
            val index = images.indexOf(selected)
            return if (index >= 0) DirectoryImageSelection(images, index) else DirectoryImageSelection(listOf(selected), 0)
        }
        fun currentUri(uris: List<String>, current: Int): String? =
            if (uris.isEmpty()) null else uris[current.coerceIn(0, uris.lastIndex)]

        fun returnIndex(rows: List<String>, lastViewed: String): Int = rows.indexOf(lastViewed)

        fun adjacent(current: Int, size: Int, delta: Int): Int =
            if (size <= 0) 0 else (current + delta).coerceIn(0, size - 1)
    }
}
