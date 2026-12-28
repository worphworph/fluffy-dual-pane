package app.fluffy.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutIconIdsTest {
    @Test fun oldAndUnknownChoicesUseOriginalBookmarkIcon() {
        assertEquals("bookmark", ShortcutIconIds.normalize(null))
        assertEquals("bookmark", ShortcutIconIds.normalize("unknown"))
        assertEquals("pictures", ShortcutIconIds.normalize("pictures"))
        assertEquals(ShortcutIconIds.all.size, ShortcutIconIds.all.distinct().size)
    }

    @Test fun changingOneShortcutNeverAffectsAnother() {
        val a = "file:/a"
        val b = "content:content://provider/b"
        val old = mapOf(a to "music", b to "movies")
        assertEquals(mapOf(a to "pictures", b to "movies"), ShortcutIconIds.update(old, a, "pictures"))
        assertEquals(mapOf(b to "movies"), ShortcutIconIds.update(old, a, null))
        assertEquals(mapOf(b to "movies"), ShortcutIconIds.update(old, a, "bookmark"))
        assertTrue(ShortcutIconIds.update(emptyMap(), a, "unknown").isEmpty())
    }
}
