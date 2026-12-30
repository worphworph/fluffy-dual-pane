package app.fluffy.ui.components

/** Two complete, distinct short presses by the same focused top-edge item. */
internal class DoubleUpGate {
    private val press = DpadReleaseGate()
    private data class Click(val owner: String, val device: Int, val completedAt: Long)
    private var first: Click? = null

    fun down(owner: String, key: Int, time: Long, device: Int, repeat: Int) {
        if (repeat != 0) {
            clear()
            return
        }
        if (first?.let { it.owner != owner || it.device != device } == true) clear()
        press.down(owner, key, time, device, repeat)
    }

    fun up(owner: String, key: Int, time: Long, device: Int, cancelled: Boolean, completedAt: Long = time): Boolean {
        if (!press.up(owner, key, time, device, cancelled)) {
            clear()
            return false
        }
        val previous = first
        if (previous != null && previous.owner == owner && previous.device == device &&
            completedAt - previous.completedAt in 0L..500L) {
            clear()
            return true
        }
        first = Click(owner, device, completedAt)
        return false
    }

    fun cancel(owner: String) {
        press.cancel(owner)
        if (first?.owner == owner) first = null
    }

    fun clear() {
        press.clear()
        first = null
    }
}
