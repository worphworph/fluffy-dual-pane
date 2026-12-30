package app.fluffy.ui.components

/** Two complete, distinct short presses by the same focused top-edge item. */
internal class DoubleUpGate {
    private val press = DpadReleaseGate()
    private var first: Pair<String, Int>? = null

    fun down(owner: String, key: Int, time: Long, device: Int, repeat: Int) {
        if (repeat != 0) {
            clear()
            return
        }
        if (first != null && first != (owner to device)) clear()
        press.down(owner, key, time, device, repeat)
    }

    fun up(owner: String, key: Int, time: Long, device: Int, cancelled: Boolean): Boolean {
        if (!press.up(owner, key, time, device, cancelled)) {
            clear()
            return false
        }
        if (first == (owner to device)) {
            clear()
            return true
        }
        first = owner to device
        return false
    }

    fun cancel(owner: String) {
        press.cancel(owner)
        if (first?.first == owner) first = null
    }

    fun clear() {
        press.clear()
        first = null
    }
}
