package app.fluffy.ui.viewers.integrated

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderBookmarkListTest {
    @Test fun pdfPageIsZeroBasedAndSharedAcrossBothPdfBackends() {
        assertEquals(12, ReaderPosition.pdfPage(12).pageIndex())
        assertFalse(ReaderPosition.pdfPage(-1).isValid())
        assertEquals(1, ReaderBookmarkList.add(
            listOf(ReaderBookmark(ReaderPosition.pdfPage(12))),
            ReaderBookmark(ReaderPosition.pdfPage(12))
        ).size)
    }

    @Test fun locationsAreOpaqueAndIndependentAcrossEngines() {
        val pdf = ReaderBookmark(ReaderPosition.pdfPage(1))
        val readium = ReaderBookmark(ReaderPosition(ReaderPositionKind.READIUM_LOCATOR, "{locator}"))
        val future = ReaderBookmark(ReaderPosition(ReaderPositionKind.FOLIATE_CFI, "epubcfi(/6/2)"))
        val all = listOf(pdf, readium, future)
        assertEquals(listOf(readium), ReaderBookmarkList.forKind(all, ReaderPositionKind.READIUM_LOCATOR))
        assertEquals(listOf(pdf, future), ReaderBookmarkList.remove(all, readium.position))
        assertTrue(ReaderBookmarkList.add(emptyList(), readium).single().position.isValid())
    }

    @Test fun bookmarkRemembersLocationNotTitle() {
        val location = ReaderPosition.pdfPage(9)
        val first = ReaderBookmark(location, "first")
        assertEquals(listOf(first), ReaderBookmarkList.add(listOf(first), ReaderBookmark(location, "new title")))
    }
}
