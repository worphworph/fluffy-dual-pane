package app.fluffy.ui.viewers

import android.content.Context

/** Small global Librera-only preference; no document IDs, page positions, caches or native state. */
internal enum class LibreraReflowMode { OFF, BOOK, PAGE }
internal data class LibreraReflowPreference(
    val mode:LibreraReflowMode=LibreraReflowMode.OFF,
    val fontSize:Int=24,
    val preferredSize:Int=24
) {
    val enabled get()=mode!=LibreraReflowMode.OFF
    fun normalized()=copy(fontSize=fontSize.coerceIn(12,48),preferredSize=preferredSize.coerceIn(20,48))
    fun selected(mode:LibreraReflowMode,size:Int):LibreraReflowPreference {
        val safe=size.coerceIn(12,48)
        return copy(mode=mode,fontSize=safe,preferredSize=if(safe>18)safe.coerceAtLeast(20) else preferredSize).normalized()
    }
}
internal class LibreraReflowPreferences(context:Context) {
    private val prefs=context.getSharedPreferences("librera_reflow",Context.MODE_PRIVATE)
    fun load():LibreraReflowPreference = LibreraReflowPreference(
        mode=runCatching{LibreraReflowMode.valueOf(prefs.getString("mode",null) ?: if(prefs.getBoolean("enabled",false))"BOOK" else "OFF")}.getOrDefault(LibreraReflowMode.OFF),
        fontSize=prefs.getInt("font_size",24),
        preferredSize=prefs.getInt("preferred_size",24)
    ).normalized()
    fun loadScrollSpeed()=LibreraScrollSpeed.normalize(prefs.getInt("scroll_speed_percent",LibreraScrollSpeed.DEFAULT))
    fun saveScrollSpeed(value:Int){prefs.edit().putInt("scroll_speed_percent",LibreraScrollSpeed.normalize(value)).apply()}
    /** Persist only explicit, successful layout changes; unsupported files never call this. */
    fun save(value:LibreraReflowPreference) {
        val p=value.normalized()
        prefs.edit().putString("mode",p.mode.name).putInt("font_size",p.fontSize)
            .putInt("preferred_size",p.preferredSize).apply()
    }
}
