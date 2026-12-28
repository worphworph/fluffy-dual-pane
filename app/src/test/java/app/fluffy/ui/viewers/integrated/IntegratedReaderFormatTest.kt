package app.fluffy.ui.viewers.integrated
import org.junit.Assert.*
import org.junit.Test
class IntegratedReaderFormatTest {
    @Test fun routesOnlyCurrentlySupportedFormats() {
        assertTrue(IntegratedReader.supports("test.PDF"))
        assertTrue(IntegratedReader.supports("test.epub"))
        assertTrue(IntegratedReader.supports("test.cbz"))
        assertFalse(IntegratedReader.supports("test.mobi")) // not until Foliate integration
        assertFalse(IntegratedReader.supports("test.zip"))
        assertFalse(IntegratedReader.supports("pdf"))
    }
}
