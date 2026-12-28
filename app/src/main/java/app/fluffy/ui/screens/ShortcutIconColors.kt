package app.fluffy.ui.screens

import android.content.SharedPreferences
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

internal object ShortcutIconColorIds {
    private val valid = Regex("^#[0-9A-Fa-f]{6}$")
    fun normalize(value: String?): String? = value?.takeIf(valid::matches)?.uppercase(Locale.ROOT)
    fun input(value: String): String? = normalize(if (value.startsWith("#")) value else "#$value")
    fun update(old: Map<String,String>, key: String, value: String?): Map<String,String> =
        normalize(value)?.let { old + (key to it) } ?: (old - key)
    fun recent(old: List<String>, value: String?): List<String> {
        val id=normalize(value) ?: return old
        return (listOf(id)+old.mapNotNull(::normalize)).distinct().take(8)
    }
    fun rgb(value: String?): List<Int>? = normalize(value)?.substring(1)?.toInt(16)?.let {
        listOf((it shr 16) and 255,(it shr 8) and 255,it and 255)
    }
    fun hex(r: Int, g: Int, b: Int): String =
        String.format(Locale.ROOT,"#%02X%02X%02X",r.coerceIn(0,255),g.coerceIn(0,255),b.coerceIn(0,255))
    data class Hsv(val hue: Float, val saturation: Float, val value: Float)
    fun hsv(value: String?): Hsv {
        val (r,g,b)=(rgb(value) ?: listOf(0,0,0)).map { it/255f }
        val max=maxOf(r,g,b); val min=minOf(r,g,b); val delta=max-min
        val raw=when {
            delta==0f -> 0f
            max==r -> 60f*((g-b)/delta%6f)
            max==g -> 60f*((b-r)/delta+2f)
            else -> 60f*((r-g)/delta+4f)
        }
        return Hsv((raw+360f)%360f,if(max==0f)0f else delta/max,max)
    }
    /** Explicit hue movement preserves chromatic saturation/value. Gray/black becomes visibly colored. */
    fun withHue(value: String?, hue: Float): String {
        val old=hsv(value)
        val h=((hue%360f)+360f)%360f
        val s=if(old.saturation<0.005f)0.8f else old.saturation
        val v=if(old.saturation<0.005f && old.value<0.15f)0.8f else old.value
        val chroma=v*s
        val x=chroma*(1f-kotlin.math.abs((h/60f)%2f-1f))
        val m=v-chroma
        val (r,g,b)=when(h.toInt()/60){
            0->Triple(chroma,x,0f);1->Triple(x,chroma,0f);2->Triple(0f,chroma,x)
            3->Triple(0f,x,chroma);4->Triple(x,0f,chroma);else->Triple(chroma,0f,x)
        }
        fun channel(n:Float)=kotlin.math.round((n+m)*255f).toInt().coerceIn(0,255)
        return hex(channel(r),channel(g),channel(b))
    }
}

internal const val SHORTCUT_ICON_COLORS_PREF = "shortcut_icon_colors_v1"
internal const val SHORTCUT_ICON_RECENT_COLORS_PREF = "shortcut_icon_recent_colors_v1"
internal fun readShortcutIconColors(prefs: SharedPreferences): Map<String,String> = runCatching {
    val json=JSONObject(prefs.getString(SHORTCUT_ICON_COLORS_PREF,"{}") ?: "{}")
    json.keys().asSequence().mapNotNull { key -> ShortcutIconColorIds.normalize(json.optString(key))?.let { key to it } }.toMap()
}.getOrDefault(emptyMap())
internal fun encodeShortcutIconColors(map: Map<String,String>): String =
    JSONObject().apply { map.forEach { (key,value) -> put(key,value) } }.toString()
internal fun readShortcutRecentColors(prefs: SharedPreferences): List<String> = runCatching {
    val json=JSONArray(prefs.getString(SHORTCUT_ICON_RECENT_COLORS_PREF,"[]") ?: "[]")
    (0 until json.length()).mapNotNull { ShortcutIconColorIds.normalize(json.optString(it)) }.distinct().take(8)
}.getOrDefault(emptyList())
internal fun encodeShortcutRecentColors(colors: List<String>): String = JSONArray(colors).toString()
internal fun shortcutIconTint(id: String?, scheme: ColorScheme): Color =
    ShortcutIconColorIds.normalize(id)?.let { Color(0xFF000000L or it.substring(1).toLong(16)) } ?: scheme.primary
internal fun shortcutColorHex(color: Color): String = String.format(Locale.ROOT,"#%06X",color.toArgb() and 0xFFFFFF)

internal data class ShortcutThemeColor(val id: String?, val label: String, val recent: Boolean = false)

/** Full Material theme palette, including fixed roles and surface tones; identical RGB values share a swatch. */
@Suppress("DEPRECATION")
internal fun shortcutThemePalette(scheme: ColorScheme, polish: Boolean, recent: List<String>): List<ShortcutThemeColor> {
    fun role(pl: String,en: String,color: Color) = Triple(if(polish)pl else en,color,Unit)
    val roles = listOf(
        role("Główny", "Primary", scheme.primary),
        role("Na głównym", "On primary", scheme.onPrimary),
        role("Tło główne", "Primary container", scheme.primaryContainer),
        role("Na tle głównym", "On primary container", scheme.onPrimaryContainer),
        role("Główny odwrócony", "Inverse primary", scheme.inversePrimary),
        role("Dodatkowy", "Secondary", scheme.secondary),
        role("Na dodatkowym", "On secondary", scheme.onSecondary),
        role("Tło dodatkowe", "Secondary container", scheme.secondaryContainer),
        role("Na tle dodatkowym", "On secondary container", scheme.onSecondaryContainer),
        role("Trzeci", "Tertiary", scheme.tertiary),
        role("Na trzecim", "On tertiary", scheme.onTertiary),
        role("Tło trzecie", "Tertiary container", scheme.tertiaryContainer),
        role("Na tle trzecim", "On tertiary container", scheme.onTertiaryContainer),
        role("Główny stały", "Primary fixed", scheme.primaryFixed),
        role("Główny stały ciemniejszy", "Primary fixed dim", scheme.primaryFixedDim),
        role("Na głównym stałym", "On primary fixed", scheme.onPrimaryFixed),
        role("Wariant na głównym stałym", "On primary fixed variant", scheme.onPrimaryFixedVariant),
        role("Dodatkowy stały", "Secondary fixed", scheme.secondaryFixed),
        role("Dodatkowy stały ciemniejszy", "Secondary fixed dim", scheme.secondaryFixedDim),
        role("Na dodatkowym stałym", "On secondary fixed", scheme.onSecondaryFixed),
        role("Wariant na dodatkowym stałym", "On secondary fixed variant", scheme.onSecondaryFixedVariant),
        role("Trzeci stały", "Tertiary fixed", scheme.tertiaryFixed),
        role("Trzeci stały ciemniejszy", "Tertiary fixed dim", scheme.tertiaryFixedDim),
        role("Na trzecim stałym", "On tertiary fixed", scheme.onTertiaryFixed),
        role("Wariant na trzecim stałym", "On tertiary fixed variant", scheme.onTertiaryFixedVariant),
        role("Błąd", "Error", scheme.error),
        role("Na błędzie", "On error", scheme.onError),
        role("Tło błędu", "Error container", scheme.errorContainer),
        role("Na tle błędu", "On error container", scheme.onErrorContainer),
        role("Tło", "Background", scheme.background),
        role("Na tle", "On background", scheme.onBackground),
        role("Powierzchnia", "Surface", scheme.surface),
        role("Na powierzchni", "On surface", scheme.onSurface),
        role("Wariant powierzchni", "Surface variant", scheme.surfaceVariant),
        role("Na wariancie powierzchni", "On surface variant", scheme.onSurfaceVariant),
        role("Odcień powierzchni", "Surface tint", scheme.surfaceTint),
        role("Powierzchnia odwrócona", "Inverse surface", scheme.inverseSurface),
        role("Na odwróconej powierzchni", "Inverse on surface", scheme.inverseOnSurface),
        role("Obrys", "Outline", scheme.outline),
        role("Wariant obrysu", "Outline variant", scheme.outlineVariant),
        role("Przyciemnienie", "Scrim", scheme.scrim),
        role("Jasna powierzchnia", "Surface bright", scheme.surfaceBright),
        role("Ciemna powierzchnia", "Surface dim", scheme.surfaceDim),
        role("Najniższe tło", "Surface container lowest", scheme.surfaceContainerLowest),
        role("Niższe tło", "Surface container low", scheme.surfaceContainerLow),
        role("Tło elementów", "Surface container", scheme.surfaceContainer),
        role("Wyższe tło", "Surface container high", scheme.surfaceContainerHigh),
        role("Najwyższe tło", "Surface container highest", scheme.surfaceContainerHighest),
    )
    val grouped=linkedMapOf<String,MutableList<String>>()
    for ((label,color) in roles) {
        if (color == Color.Unspecified) continue
        grouped.getOrPut(shortcutColorHex(color)) { mutableListOf() }.add(label)
    }
    val validRecent=recent.mapNotNull(ShortcutIconColorIds::normalize).distinct().take(8)
    return listOf(ShortcutThemeColor(null,if(polish)"Automatyczny" else "Automatic")) +
        validRecent.map { hex -> ShortcutThemeColor(hex,(if(polish)"Ostatni" else "Recent") + (grouped[hex]?.joinToString(" / ")?.let { " · $it" } ?: ""),true) } +
        grouped.filterKeys { it !in validRecent }.map { (hex,labels) -> ShortcutThemeColor(hex,labels.joinToString(" / ")) }
}

internal const val QUICK_BACKGROUND_COLORS_PREF = "quick_background_colors_v1"
internal fun readQuickBackgroundColors(prefs: SharedPreferences): Map<String,String> = runCatching {
    val json = JSONObject(prefs.getString(QUICK_BACKGROUND_COLORS_PREF, "{}") ?: "{}")
    json.keys().asSequence().mapNotNull { key -> ShortcutIconColorIds.normalize(json.optString(key))?.let { key to it } }.toMap()
}.getOrDefault(emptyMap())
internal fun shortcutBackgroundColor(id: String?): Color? =
    ShortcutIconColorIds.normalize(id)?.let { Color(0xFF000000L or it.substring(1).toLong(16)) }
/** Choose the higher WCAG contrast for arbitrary user-selected backgrounds. */
internal fun quickContrastText(background: Color): Color =
    if ((background.luminance() + .05f) / .05f >= 1.05f / (background.luminance() + .05f)) Color.Black else Color.White

internal fun quickAutomaticIcon(default: Color, background: Color?): Color {
    if (background == null) return default
    val ratio = (maxOf(default.luminance(), background.luminance()) + .05f) /
        (minOf(default.luminance(), background.luminance()) + .05f)
    return if (ratio >= 3f) default else quickContrastText(background)
}
