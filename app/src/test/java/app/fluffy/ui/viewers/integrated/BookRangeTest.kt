package app.fluffy.ui.viewers.integrated
import org.junit.Assert.*
import org.junit.Test
class BookRangeTest {
    @Test fun validRangesAreExclusiveAndBoundedByFileLength() {
        assertTrue(BookRange.valid(0, 1, 10))
        assertTrue(BookRange.valid(8, 10, 10))
        assertTrue(BookRange.valid(10, 10, 10))
        assertFalse(BookRange.valid(-1, 1, 10))
        assertFalse(BookRange.valid(0, 11, 10))
        assertFalse(BookRange.valid(9, 8, 10))
        assertFalse(BookRange.valid(0, 0, 0))
    }
}
