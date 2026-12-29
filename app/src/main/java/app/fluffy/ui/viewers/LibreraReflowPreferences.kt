package app.fluffy.ui.viewers

import android.content.Context

/** Small global Librera-only preference; no document IDs, page positions, caches or native state. */
internal data class LibreraReflowPreference(
    val enabled:Boolean=false,
    val fontSize:Int=24,
    val preferredSize:Int=24
) {
    fun normalized()=copy(fontSize=fontSize.coerceIn(12,48),preferredSize=preferredSize.coerceIn(20,48))
    fun selected(enabled:Boolean,size:Int):LibreraReflowPreference {
        val safe=size.coerceIn(12,48)
        return copy(enabled=enabled,fontSize=safe,preferredSize=if(safe>18)safe.coerceAtLeast(20) else preferredSize).normalized()
    }
}
internal class LibreraReflowPreferences(context:Context) {
    private val prefs=context.getSharedPreferences("librera_reflow",Context.MODE_PRIVATE)
    fun load():LibreraReflowPreference = LibreraReflowPreference(
        enabled=prefs.getBoolean("enabled",false),
        fontSize=prefs.getInt("font_size",24),
        preferredSize=prefs.getInt("preferred_size",24)
    ).normalized()
    /** Persist only explicit, successful layout changes; unsupported files never call this. */
    fun save(value:LibreraReflowPreference) {
        val p=value.normalized()
        prefs.edit().putBoolean("enabled",p.enabled).putInt("font_size",p.fontSize)
            .putInt("preferred_size",p.preferredSize).apply()
    }
}
