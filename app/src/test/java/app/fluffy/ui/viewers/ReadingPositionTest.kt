package app.fluffy.ui.viewers

import org.junit.Assert.*
import org.junit.Test

class ReadingPositionTest {
    @Test fun stableDocumentIdentityNotDisplayNameOrTemporaryCopy() {
        val local = "file:///sdcard/Download/book.epub"
        val saf = "content://com.example.documents/document/book"
        val drive = "content://app.fluffy.drive/document/book"
        assertEquals(readingPositionKey(local), readingPositionKey(local))
        assertEquals(64, readingPositionKey(local).length)
        assertEquals(3, setOf(readingPositionKey(local), readingPositionKey(saf), readingPositionKey(drive)).size)
        assertNotEquals(readingPositionKey("file:///cache/temp-copy.epub"), readingPositionKey(local))
    }

    @Test fun clampAndLayoutIdentity() {
        val a = ReadingPosition(19, 40)
        assertEquals(19, a.clamped(40))
        assertEquals(9, a.clamped(10))
        assertEquals(0, a.clamped(0))
        assertTrue(a.sameLocation(a.copy(hint="neutral fixture")))
        assertFalse(a.sameLocation(a.copy(page=20)))
        assertFalse(a.sameLocation(a.copy(pageCount=41)))
        assertFalse(a.sameLocation(a.copy(layout="book:24:800:600")))
        assertFalse(a.sameLocation(null))
    }

    @Test fun newestBookmarksPrependRegardlessOfPageNumberAndPreserveLegacyOrder() {
        val old = listOf(LibreraBookmark(3,""), LibreraBookmark(8,""))
        val updated = prependReadingBookmark(old,LibreraBookmark(2,"neutral fixture"))
        assertEquals(listOf(2,3,8), updated.map { it.page })
        assertEquals(listOf(20,2,3,8), prependReadingBookmark(updated,LibreraBookmark(20,"")).map { it.page })
        assertSame(updated, prependReadingBookmark(updated,LibreraBookmark(3,"")))
        assertEquals(listOf(1), prependReadingBookmark(emptyList(),LibreraBookmark(1,"")).map { it.page })
    }
}
