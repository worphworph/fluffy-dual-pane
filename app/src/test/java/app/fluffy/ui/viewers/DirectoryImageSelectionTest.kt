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
    @Test fun respectsPrecomputedNameSizeDateTypeAndReverseOrdering() {
        val a=DirectoryImageEntry("a.jpg",true)
        val b=DirectoryImageEntry("b.png",true)
        val c=DirectoryImageEntry("c.webp",true)
        val folder=DirectoryImageEntry("folder",false)
        // These orders represent the final visible list from each file manager sort.
        val modes=listOf(listOf(a,b,c),listOf(c,a,b),listOf(b,c,a),listOf(a,c,b))
        for (mode in modes) for (ordered in listOf(mode,mode.reversed())) {
            val rows=listOf(folder)+ordered
            val selection=DirectoryImageSelection.fromVisible(rows,b.uri)
            assertEquals(ordered.map { it.uri },selection.uris)
            assertEquals(ordered.indexOf(b),selection.selectedIndex)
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
    @Test fun returnsLastViewedUriRegardlessOfSortOrOffset() {
        val opened = listOf("c", "b", "a")
        assertEquals("b", DirectoryImageSelection.currentUri(opened, 1))
        assertEquals(2, DirectoryImageSelection.returnIndex(listOf("folder", "a", "b", "c"), "b"))
        assertEquals(1, DirectoryImageSelection.returnIndex(listOf("c", "b", "a"), "b"))
        assertEquals(-1, DirectoryImageSelection.returnIndex(listOf("a", "c"), "b"))
    }
    @Test fun deletedLastImageIsNotReturned() {
        assertEquals(null, DirectoryImageSelection.currentUri(emptyList(), 0))
        assertEquals("b", DirectoryImageSelection.currentUri(listOf("a", "b"), 2))
    }
}
