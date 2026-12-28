package app.fluffy.ui.screens
import org.junit.Assert.*
import org.junit.Test

class QuickPaneNavigationTest {
    private val top = (0..7).map { "top$it" }
    private val saved = (0..3).map { "saved$it" }
    @Test fun crossesSameRowInBothDirections() {
        assertEquals("top3", QuickPaneNavigation.target(QuickPaneCross(false,1,true),top,saved,3))
        assertEquals("top5", QuickPaneNavigation.target(QuickPaneCross(false,1,false),top,saved,3))
    }
    @Test fun clampsPartialAndUnequalRows() {
        assertEquals("top6", QuickPaneNavigation.target(QuickPaneCross(false,4,true),top,saved,3))
        assertEquals("top7", QuickPaneNavigation.target(QuickPaneCross(false,4,false),top,saved,3))
    }
    @Test fun keepsBookmarksSeparateAndHandlesEmpty() {
        assertEquals("saved3", QuickPaneNavigation.target(QuickPaneCross(true,1,false),top,saved,3))
        assertEquals("top2", QuickPaneNavigation.target(QuickPaneCross(true,0,false),top,emptyList(),3))
        assertNull(QuickPaneNavigation.target(QuickPaneCross(false,0,true),emptyList(),emptyList(),3))
    }
    @Test fun separateAppearanceKeysPreserveLegacyAndExplicitDefault() {
        val key = "file:/music"
        val shortcut = QuickPaneNavigation.appearanceKey("shortcut", key)
        val system = QuickPaneNavigation.appearanceKey("system", key)
        val bookmark = QuickPaneNavigation.appearanceKey("bookmark", key)
        assertEquals(key,shortcut)
        assertEquals(3,setOf(shortcut,system,bookmark).size)
        val icons=ShortcutIconIds.update(mapOf(shortcut to "music"),system,"bookmark")
        assertEquals("bookmark",icons[system])
        assertEquals("music",icons[shortcut])
        assertFalse(ShortcutIconIds.update(icons,system,null).containsKey(system))
        val colors=ShortcutIconColorIds.update(mapOf(shortcut to "#123456"),bookmark,"#ABCDEF")
        assertEquals("#ABCDEF",colors[bookmark])
        assertEquals("#123456",colors[shortcut])
        assertFalse(ShortcutIconColorIds.update(colors,bookmark,null).containsKey(bookmark))
    }
}
