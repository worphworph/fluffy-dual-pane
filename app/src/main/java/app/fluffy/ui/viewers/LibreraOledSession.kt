package app.fluffy.ui.viewers

import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal data class LibreraOledVisibility(val toolbar: Boolean, val blackout: Boolean)

internal object LibreraOledPolicy {
    const val TOOLBAR_IDLE_MS = 5_000L
    const val BLACK_IDLE_MS = 300_000L
    const val SHIFT_MS = 60_000L
    const val MAX_SHIFT_PX = 2
    private val shifts = listOf(0 to 0, 2 to 0, 2 to 2, 0 to 2, -2 to 2, -2 to 0, -2 to -2, 0 to -2, 2 to -2)

    fun visibility(elapsedMs: Long) = LibreraOledVisibility(
        toolbar = elapsedMs < TOOLBAR_IDLE_MS,
        blackout = elapsedMs >= BLACK_IDLE_MS
    )
    fun brightness(percent: Float) = percent.coerceIn(30f, 100f) / 100f
    fun shift(index: Int) = shifts[index.mod(shifts.size)]
    fun nextShift(index: Int) = (index + 1) % shifts.size
}

/** One waking down/repeat/up sequence cannot reach the document's key handler. */
internal class LibreraOledWakeGate {
    private var wakingKey: Int? = null
    fun consume(code: Int, action: Int, blackout: Boolean): Boolean {
        if (wakingKey == code) {
            if (action == KeyEvent.ACTION_UP) wakingKey = null
            return true
        }
        if (blackout && action == KeyEvent.ACTION_DOWN) {
            wakingKey = code
            return true
        }
        return false
    }
    fun reset() { wakingKey = null }
}

internal class LibreraOledSession {
    var interactionEpoch by mutableStateOf(0)
        private set
    var toolbarVisible by mutableStateOf(true)
        private set
    var blackout by mutableStateOf(false)
        private set
    private var shiftIndex by mutableStateOf(0)
    val shiftX get() = LibreraOledPolicy.shift(shiftIndex).first
    val shiftY get() = LibreraOledPolicy.shift(shiftIndex).second
    private val wakeGate = LibreraOledWakeGate()

    fun resetVisibility() { toolbarVisible = true; blackout = false }
    fun applyIdle(elapsedMs: Long) {
        val v = LibreraOledPolicy.visibility(elapsedMs)
        toolbarVisible = v.toolbar
        blackout = v.blackout
    }
    fun interact(): Boolean {
        val wasBlack = blackout
        resetVisibility()
        interactionEpoch++
        return wasBlack
    }
    fun handleKey(code: Int, action: Int): Boolean {
        val consumed = wakeGate.consume(code, action, blackout)
        if (action == KeyEvent.ACTION_DOWN) interact()
        return consumed
    }
    fun advanceShift() { shiftIndex = LibreraOledPolicy.nextShift(shiftIndex) }
    fun resetShift() { shiftIndex = 0 }
    fun resetWakeKey() { wakeGate.reset() }
}
