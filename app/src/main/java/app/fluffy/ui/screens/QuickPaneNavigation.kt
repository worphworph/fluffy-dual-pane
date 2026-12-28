package app.fluffy.ui.screens

/** Coordinates are relative to the shortcut/bookmark section, not lazy-grid headers. */
data class QuickPaneCross(val bookmark: Boolean, val row: Int, val enterFromLeft: Boolean)
internal object QuickPaneNavigation {
    fun target(request: QuickPaneCross, top: List<String>, bookmarks: List<String>, columns: Int): String? {
        if (columns <= 0) return null
        val preferred = if (request.bookmark) bookmarks else top
        val other = if (request.bookmark) top else bookmarks
        val keys = preferred.ifEmpty { other }
        if (keys.isEmpty()) return null
        val row = request.row.coerceIn(0, keys.lastIndex / columns)
        val start = row * columns
        return keys[if (request.enterFromLeft) start else minOf(start + columns - 1, keys.lastIndex)]
    }
    fun appearanceKey(kind: String, legacyKey: String): String =
        if (kind == "shortcut") legacyKey else "$kind:$legacyKey"
}
