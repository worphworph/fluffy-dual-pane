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
    private val tapScroller = Scroller(context, android.view.animation.AccelerateDecelerateInterpolator())
    // Android's same Scroller for held keys, linear segments keep speed continuous;
    // incoming repeated key events refresh intent, never restart the active segment.
    private val holdScroller = Scroller(context, android.view.animation.LinearInterpolator())
    private var pending: LibreraPanPoint? = null
    private var frameJob: Job? = null
    private var held: LibreraPanPoint? = null
    private var lastRepeatMs = 0L
    private var holdBounds = LibreraPanBounds(0,0)
    private val holdSegmentMs=120
    private val repeatTimeoutMs=300L

    fun move(currentOffset: Offset, dx: Int, dy: Int, bounds: LibreraPanBounds,
             repeated:Boolean=false, publish: suspend (Offset) -> Unit) {
        val current = LibreraPanPoint.from(currentOffset)
        if(repeated) {
            val direction=LibreraPanPoint(dx,dy)
            lastRepeatMs=android.os.SystemClock.uptimeMillis()
            holdBounds=bounds
            if(held==direction && frameJob?.isActive==true)return
            stop()
            held=direction
            holdBounds=bounds
            lastRepeatMs=android.os.SystemClock.uptimeMillis()
            fun segment(from:LibreraPanPoint):Boolean {
                val target=holdBounds.clamp(LibreraPanPoint(from.x+direction.x,from.y+direction.y))
                if(target==from)return false
                holdScroller.startScroll(from.x,from.y,target.x-from.x,target.y-from.y,holdSegmentMs)
                return true
            }
            if(!segment(current)){held=null;return}
            frameJob=scope.launch {
                while(held==direction) {
                    withFrameNanos {}
                    if(android.os.SystemClock.uptimeMillis()-lastRepeatMs>repeatTimeoutMs)break
                    if(!holdScroller.computeScrollOffset())break
                    val actual=LibreraPanPoint(holdScroller.currX,holdScroller.currY)
                    publish(actual.offset())
                    if(holdScroller.isFinished&&!segment(actual))break
                }
                held=null
            }
            return
        }
        if(held!=null)stop()
        val target = LibreraPanTarget.next(current, if (tapScroller.isFinished) null else pending, dx, dy, bounds)
        if (target == current) { stop(); return }
        pending = target
        // Independent taps retain original Scroller response. Hardware repeats use
        // the continuous lane above, not a succession of restarted easing curves.
        tapScroller.startScroll(current.x, current.y, target.x - current.x, target.y - current.y)
        if (frameJob?.isActive == true) return
        frameJob = scope.launch {
            while (true) {
                withFrameNanos { }
                if (!tapScroller.computeScrollOffset()) break
                publish(Offset(tapScroller.currX.toFloat(), tapScroller.currY.toFloat()))
                if (tapScroller.isFinished) break
            }
            pending = null
        }
    }

    fun release(dx:Int,dy:Int) {
        val direction=held?:return
        if(Integer.signum(direction.x)==Integer.signum(dx)&&Integer.signum(direction.y)==Integer.signum(dy))stop()
    }

    fun stop() {
        frameJob?.cancel()
        frameJob = null
        tapScroller.forceFinished(true)
        holdScroller.forceFinished(true)
        pending = null
        held=null
    }
}
