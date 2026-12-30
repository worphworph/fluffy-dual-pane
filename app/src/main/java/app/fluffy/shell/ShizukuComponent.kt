package app.fluffy.shell

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import app.fluffy.util.AppLog

/** The existing Shizuku preference controls both backend entry and provider exposure.
 * A disabled manifest component cannot be started by the Shizuku server.
 */
internal object ShizukuComponent {
    @Volatile private var enabled = false

    fun isEnabled(): Boolean = enabled

    @Synchronized
    fun synchronize(context: Context, requested: Boolean) {
        if (!requested) enabled = false
        val pm = context.packageManager
        val component = ComponentName(context, "rikka.shizuku.ShizukuProvider")
        val target = if (requested) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        try {
            if (pm.getComponentEnabledSetting(component) != target) {
                pm.setComponentEnabledSetting(component, target, PackageManager.DONT_KILL_APP)
            }
            enabled = requested
        } catch (failure: RuntimeException) {
            enabled = false
            AppLog.d("ShizukuComponent", "Failed to synchronize provider state", failure)
        }
    }
}
