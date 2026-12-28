package app.fluffy.ui.viewers.integrated
import org.junit.Assert.*
import org.junit.Test
class IntegratedReaderFormatTest {
    @Test fun routesOnlyCurrentlySupportedFormats() {
        assertTrue(IntegratedReader.supports("test.PDF"))
        assertTrue(IntegratedReader.supports("test.epub"))
        assertTrue(IntegratedReader.supports("test.cbz"))
        assertTrue(IntegratedReader.supports("test.mobi"))
        assertTrue(IntegratedReader.supports("test.AZW3"))
        assertTrue(IntegratedReader.supports("test.FB2"))
        assertTrue(IntegratedReader.supports("test.fb2.zip"))
        assertFalse(IntegratedReader.supports("test.djvu"))
        assertFalse(IntegratedReader.supports("test.cbr"))
        assertFalse(IntegratedReader.supports("test.zip"))
        assertFalse(IntegratedReader.supports("pdf"))
    }
}
