package app.fluffy.ui.viewers

import app.fluffy.librera.engine.LibreraPdfReflow
import org.junit.Assert.*
import org.junit.Test

class LibreraReflowPolicyTest {
    @Test fun scannedOrEmptyTextDoesNotOfferReflow() {
        assertFalse(LibreraPdfReflow.hasText(null))
        assertFalse(LibreraPdfReflow.hasText("   \n  "))
        assertFalse(LibreraPdfReflow.hasText("1"))
        assertTrue(LibreraPdfReflow.hasText("Czytanie książki"))
    }
    @Test fun pinnedLibreraLineNormalizationAndStablePageAnchor() {
        assertEquals("international word",LibreraPdfReflow.normalize("inter-<end-line>national<end-line>word<end-block>"))
        assertEquals("page-0.xhtml",LibreraPdfReflow.pageHref(0))
        assertEquals("page-9.xhtml",LibreraPdfReflow.pageHref(9))
    }
}
