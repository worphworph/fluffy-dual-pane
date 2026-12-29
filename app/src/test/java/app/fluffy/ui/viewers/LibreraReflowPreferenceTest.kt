package app.fluffy.ui.viewers

import org.junit.Assert.*
import org.junit.Test

class LibreraReflowPreferenceTest {
    @Test fun defaultAndGlobalSelection() {
        val initial=LibreraReflowPreference()
        assertFalse(initial.enabled)
        assertEquals(24,initial.fontSize)
        val chosen=initial.selected(LibreraReflowMode.BOOK,36)
        assertTrue(chosen.enabled);assertEquals(36,chosen.fontSize);assertEquals(36,chosen.preferredSize)
        val disabled=chosen.selected(LibreraReflowMode.OFF,36)
        assertFalse(disabled.enabled);assertEquals(36,disabled.fontSize);assertEquals(36,disabled.preferredSize)
        val page=disabled.selected(LibreraReflowMode.PAGE,28)
        assertTrue(page.enabled);assertEquals(LibreraReflowMode.PAGE,page.mode);assertEquals(28,page.fontSize)
    }
    @Test fun shortOkBaselineDoesNotLosePreferredSize() {
        val baseline=LibreraReflowPreference(LibreraReflowMode.BOOK,32,32).selected(LibreraReflowMode.BOOK,18)
        assertEquals(18,baseline.fontSize);assertEquals(32,baseline.preferredSize)
    }
    @Test fun boundedValue() {
        assertEquals(12,LibreraReflowPreference(LibreraReflowMode.PAGE,0,0).normalized().fontSize)
        assertEquals(48,LibreraReflowPreference(LibreraReflowMode.PAGE,100,100).normalized().preferredSize)
    }
}
