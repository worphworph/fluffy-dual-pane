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

    @Test fun catalogIsPracticalAndBilingualWithoutBreakingLegacyIds() {
        assertEquals(135,ShortcutIconIds.all.size)
        assertEquals(135,ShortcutIconCatalog.entries.map { it.id }.distinct().size)
        assertEquals("material_menu_book",ShortcutIconIds.normalize("material_menu_book"))
        assertTrue(ShortcutIconCatalog.filter(ShortcutIconCatalog.ALL,"epub").any { it.id=="material_menu_book" })
        assertTrue(ShortcutIconCatalog.filter(ShortcutIconCatalog.ALL,"google drive").any { it.id=="material_cloud_queue" })
        assertTrue(ShortcutIconCatalog.filter(ShortcutIconCatalog.ALL,"zdjecia").any { it.id=="pictures" })
        assertTrue(ShortcutIconCatalog.filter(ShortcutIconCatalog.ALL,"apk").any { it.id=="material_android" })
        assertTrue(ShortcutIconCatalog.filter("network","sftp").any { it.id=="material_lan" })
        assertTrue(ShortcutIconCatalog.filter("network","epub").isEmpty())
        assertTrue(ShortcutIconCatalog.entries.all { ShortcutIconIds.normalize(it.id)==it.id })
    }

    @Test fun gridNavigationDoesNotWrapAndReachesPartialFinalRow() {
        assertEquals(12,ShortcutGridNavigation.target(6,14,6,ShortcutDirection.DOWN))
        assertEquals(13,ShortcutGridNavigation.target(11,14,6,ShortcutDirection.DOWN))
        assertEquals(null,ShortcutGridNavigation.target(5,14,6,ShortcutDirection.RIGHT))
        assertEquals(null,ShortcutGridNavigation.target(6,14,6,ShortcutDirection.LEFT))
        assertEquals(null,ShortcutGridNavigation.target(2,14,6,ShortcutDirection.UP))
        assertEquals(7,ShortcutGridNavigation.target(13,14,6,ShortcutDirection.UP))
    }

    @Test fun customColorIsScopedAndRecentRgbIsBounded() {
        val old=mapOf("a" to "#00D9B5","b" to "#FFFFFF")
        assertEquals(mapOf("a" to "#AABBCC","b" to "#FFFFFF"),ShortcutIconColorIds.update(old,"a","#aabbcc"))
        assertEquals(mapOf("b" to "#FFFFFF"),ShortcutIconColorIds.update(old,"a",null))
        assertEquals(null,ShortcutIconColorIds.normalize("#11223344"))
        assertEquals("#123456",ShortcutIconColorIds.input("123456"))
        assertEquals(listOf(18,52,86),ShortcutIconColorIds.rgb("#123456"))
        assertEquals("#0001FF",ShortcutIconColorIds.hex(-1,1,256))
        assertEquals(listOf("#123456","#FFFFFF"),ShortcutIconColorIds.recent(listOf("#FFFFFF","#123456"),"#123456"))
        val palette=shortcutThemePalette(androidx.compose.material3.darkColorScheme(),true,listOf("#123456"))
        assertEquals(null,palette.first().id)
        assertEquals(palette.size,palette.map{it.id}.distinct().size)
        assertTrue(palette.any {it.id=="#123456" && it.recent})
    }

    @Test fun rightEdgeRoutesDirectlyToTopColorWithoutSearch() {
        assertTrue(ShortcutGridNavigation.reachesTopColor(5,135,6,ShortcutDirection.RIGHT))
        assertTrue(ShortcutGridNavigation.reachesTopColor(41,135,6,ShortcutDirection.RIGHT))
        assertTrue(ShortcutGridNavigation.reachesTopColor(134,135,6,ShortcutDirection.RIGHT))
        assertEquals(false,ShortcutGridNavigation.reachesTopColor(4,135,6,ShortcutDirection.RIGHT))
        assertEquals(false,ShortcutGridNavigation.reachesTopColor(5,135,6,ShortcutDirection.DOWN))
    }
    @Test fun hueChangesQuicklyAndRetainsSaturationAndBrightness() {
        assertEquals("#00FF00",ShortcutIconColorIds.withHue("#FF0000",120f))
        assertEquals("#0000FF",ShortcutIconColorIds.withHue("#FF0000",240f))
        assertEquals("#FF0000",ShortcutIconColorIds.withHue("#FF0000",360f))
        val original=ShortcutIconColorIds.hsv("#804040")
        val adjusted=ShortcutIconColorIds.hsv(ShortcutIconColorIds.withHue("#804040",220f))
        assertEquals(original.saturation,adjusted.saturation,0.01f)
        assertEquals(original.value,adjusted.value,0.01f)
        val fromGray=ShortcutIconColorIds.hsv(ShortcutIconColorIds.withHue("#808080",180f))
        assertTrue(fromGray.saturation>0.7f)
        assertTrue(fromGray.value>0.45f)
    }
}
