package app.fluffy.ui.viewers

import org.junit.Assert.*
import org.junit.Test

class LibreraReflowPreferenceTest {
    @Test fun defaultAndGlobalSelection() {
        val initial=LibreraReflowPreference()
        assertFalse(initial.enabled)
        assertEquals(24,initial.fontSize)
        val chosen=initial.selected(true,36)
        assertTrue(chosen.enabled);assertEquals(36,chosen.fontSize);assertEquals(36,chosen.preferredSize)
        val disabled=chosen.selected(false,36)
        assertFalse(disabled.enabled);assertEquals(36,disabled.fontSize);assertEquals(36,disabled.preferredSize)
    }
    @Test fun shortOkBaselineDoesNotLosePreferredSize() {
        val baseline=LibreraReflowPreference(true,32,32).selected(true,18)
        assertEquals(18,baseline.fontSize);assertEquals(32,baseline.preferredSize)
    }
    @Test fun boundedValue() {
        assertEquals(12,LibreraReflowPreference(true,0,0).normalized().fontSize)
        assertEquals(48,LibreraReflowPreference(true,100,100).normalized().preferredSize)
    }
}
