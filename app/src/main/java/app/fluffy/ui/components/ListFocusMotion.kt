package app.fluffy.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One animated rectangle for the two file lists. Navigation itself is never delayed. */
class ListFocusMotion(private val scope: CoroutineScope) {
    private val converter = TwoWayConverter<Rect, AnimationVector4D>(
        convertToVector = { AnimationVector4D(it.left, it.top, it.right, it.bottom) },
        convertFromVector = { Rect(it.v1, it.v2, it.v3, it.v4) }
    )
    private val animated = Animatable(Rect.Zero, converter)
    private var visible by mutableStateOf(false)
    private var owner: Any? = null
    private var target: Rect? = null
    private var moveJob: Job? = null
    private var hideJob: Job? = null

    val current: Rect?
        get() = if (visible) animated.value else null

    fun focus(newOwner: Any, bounds: Rect) {
        if (bounds.width <= 0f || bounds.height <= 0f) return
        hideJob?.cancel()
        val sameOwner = owner === newOwner
        owner = newOwner
        if (target == bounds && visible) return
        target = bounds
        moveJob?.cancel()
        moveJob = scope.launch {
            if (!visible || sameOwner) {
                animated.snapTo(bounds)
                visible = true
            } else {
                animated.animateTo(bounds, tween(durationMillis = 125, easing = FastOutSlowInEasing))
            }
        }
    }

    fun blur(oldOwner: Any) {
        if (owner !== oldOwner) return
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(32)
            if (owner === oldOwner) {
                owner = null
                target = null
                visible = false
                moveJob?.cancel()
            }
        }
    }
}
