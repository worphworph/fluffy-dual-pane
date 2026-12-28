package app.fluffy.ui.components

/**
 * A directional action is valid only when both ends of the same physical press
 * were received by the same focus owner. A focus handoff cannot turn an orphan
 * key release into a selection or a second handoff in the destination.
 */
internal class DpadReleaseGate {
    private data class Press(val owner: String, val key: Int, val downTime: Long, val device: Int)
    private var armed: Press? = null

    fun down(owner: String, key: Int, downTime: Long, device: Int, repeatCount: Int) {
        if (repeatCount == 0) armed = Press(owner, key, downTime, device)
    }

    fun up(owner: String, key: Int, downTime: Long, device: Int, cancelled: Boolean): Boolean {
        val pending = armed
        if (pending != null && pending.key == key && pending.device == device) armed = null
        return !cancelled && pending == Press(owner, key, downTime, device)
    }

    fun cancel(owner: String) {
        if (armed?.owner == owner) clear()
    }

    fun clear() { armed = null }
}
