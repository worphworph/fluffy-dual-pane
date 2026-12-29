package app.fluffy.ui.viewers

import android.content.Context
import android.widget.Scroller
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

internal data class LibreraPanPoint(val x: Int, val y: Int) {
    fun offset() = Offset(x.toFloat(), y.toFloat())
    companion object { fun from(offset: Offset) = LibreraPanPoint(offset.x.roundToInt(), offset.y.roundToInt()) }
}

internal data class LibreraPanBounds(val x: Int, val y: Int) {
    fun clamp(p: LibreraPanPoint) = LibreraPanPoint(p.x.coerceIn(-x, x), p.y.coerceIn(-y, y))
    companion object {
        fun from(pageWidth: Float, pageHeight: Float, viewportWidth: Int, viewportHeight: Int, zoom: Float) =
            LibreraPanBounds(
                floor((pageWidth * zoom - viewportWidth) / 2f).toInt().coerceAtLeast(0),
                floor((pageHeight * zoom - viewportHeight) / 2f).toInt().coerceAtLeast(0)
            )
        // Classic Librera's default keyboard scroll is 70 pixels; preserve that
        // screen-relative feel on larger/smaller displays.
        fun step(viewportWidth: Int, viewportHeight: Int) =
            (minOf(viewportWidth, viewportHeight) * 70f / 1080f).roundToInt().coerceAtLeast(16)
    }
}

internal object LibreraPanTarget {
    /** Bounded repeat debt. Reversal or changing axis starts from the visible point. */
    fun next(current: LibreraPanPoint, pending: LibreraPanPoint?, dx: Int, dy: Int, bounds: LibreraPanBounds): LibreraPanPoint {
        fun axis(now: Int, future: Int?, delta: Int): Int {
            if (delta == 0) return now
            val remaining = (future ?: now) - now
            val sameDirection = remaining != 0 && (remaining > 0) == (delta > 0)
            val step = abs(delta)
            val desired = (if (sameDirection) future!! else now) + delta
            return desired.coerceIn(now - 3 * step, now + 3 * step)
        }
        return bounds.clamp(LibreraPanPoint(axis(current.x, pending?.x, dx), axis(current.y, pending?.y, dy)))
    }
}

/** Remote-panning adapter for the same Android Scroller used by classic Librera
 * PdfSurfaceView.startPageScroll/continueScroll. One active Scroller and frame loop,
 * no competing animation jobs; the caller owns sharp buffered tile rendering.
 */
internal class LibreraPanMotion(context: Context, private val scope: CoroutineScope) {
    private val scroller = Scroller(context)
    private var pending: LibreraPanPoint? = null
    private var frameJob: Job? = null

    fun move(currentOffset: Offset, dx: Int, dy: Int, bounds: LibreraPanBounds, publish: suspend (Offset) -> Unit) {
        val current = LibreraPanPoint.from(currentOffset)
        val target = LibreraPanTarget.next(current, if (scroller.isFinished) null else pending, dx, dy, bounds)
        if (target == current) { stop(); return }
        pending = target
        // Retarget from the position actually visible, not the old animation endpoint.
        scroller.startScroll(current.x, current.y, target.x - current.x, target.y - current.y)
        if (frameJob?.isActive == true) return
        frameJob = scope.launch {
            while (true) {
                withFrameNanos { }
                if (!scroller.computeScrollOffset()) break
                publish(Offset(scroller.currX.toFloat(), scroller.currY.toFloat()))
                if (scroller.isFinished) break
            }
            pending = null
        }
    }

    fun stop() {
        frameJob?.cancel()
        frameJob = null
        scroller.forceFinished(true)
        pending = null
    }
}
