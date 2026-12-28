package app.fluffy.ui.viewers
import org.junit.Assert.*
import org.junit.Test

class DirectoryImageSelectionTest {
    @Test fun retainsVisibleOrderAndSelectedIndexForLocalAndSaf() {
        for (prefix in listOf("file:///images/", "content://drive/tree/root/document/")) {
            val rows=listOf(DirectoryImageEntry(prefix+"z.jpg",true), DirectoryImageEntry(prefix+"folder.jpg",false),
                DirectoryImageEntry(prefix+"a.png",true), DirectoryImageEntry(prefix+"notes.txt",false),
                DirectoryImageEntry(prefix+"c.webp",true))
            val selection=DirectoryImageSelection.fromVisible(rows,prefix+"a.png")
            assertEquals(listOf(prefix+"z.jpg",prefix+"a.png",prefix+"c.webp"),selection.uris)
            assertEquals(1, selection.selectedIndex)
        }
    }
    @Test fun panesUseIndependentVisibleSnapshots() {
        val left=listOf(DirectoryImageEntry("left2",true),DirectoryImageEntry("left1",true))
        val right=listOf(DirectoryImageEntry("right1",true),DirectoryImageEntry("right2",true))
        assertEquals(0,DirectoryImageSelection.fromVisible(left,"left2").selectedIndex)
        assertEquals(1,DirectoryImageSelection.fromVisible(right,"right2").selectedIndex)
    }
    @Test fun singletonFallbackAndBoundedNavigation() {
        assertEquals(DirectoryImageSelection(listOf("chosen"),0),DirectoryImageSelection.fromVisible(emptyList(),"chosen"))
        assertEquals(0,DirectoryImageSelection.adjacent(0,5,-1))
        assertEquals(4,DirectoryImageSelection.adjacent(4,5,1))
        assertEquals(1,DirectoryImageSelection.adjacent(2,5,-1))
        assertEquals(3,DirectoryImageSelection.adjacent(2,5,1))
    }
}
