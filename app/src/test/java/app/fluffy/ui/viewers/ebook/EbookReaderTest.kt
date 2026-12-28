package app.fluffy.ui.viewers.ebook

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EbookReaderTest {
    @Test fun supportsOnlyApprovedFormats() {
        assertTrue(EbookReader.supports("chapter.EPUB"))
        assertTrue(EbookReader.supports("volume.cbz"))
        assertFalse(EbookReader.supports("document.pdf"))
        assertFalse(EbookReader.supports("archive.zip"))
        assertFalse(EbookReader.supports("book.epub.zip"))
        assertFalse(EbookReader.supports("text.txt"))
    }
}
