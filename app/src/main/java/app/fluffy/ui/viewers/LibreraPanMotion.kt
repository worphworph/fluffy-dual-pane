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
    private val holdScroller = Scroller(context, android.view.animation.LinearInterpolator())
    private var pending: LibreraPanPoint? = null
    private var frameJob: Job? = null
    private var pressed: LibreraPanPoint? = null
    private var holdActive = false
    private var pressedBounds = LibreraPanBounds(0,0)
    // Same held velocity as Dual19, but one uninterrupted linear path to the real edge.
    private val stepDurationMs=120

    private fun startHeld(from:LibreraPanPoint):Boolean {
        val direction=pressed?:return false
        val target=LibreraPanPoint(
            when { direction.x>0->pressedBounds.x;direction.x<0->-pressedBounds.x;else->from.x },
            when { direction.y>0->pressedBounds.y;direction.y<0->-pressedBounds.y;else->from.y }
        )
        val distance=maxOf(abs(target.x-from.x),abs(target.y-from.y))
        if(distance==0)return false
        val step=maxOf(abs(direction.x),abs(direction.y)).coerceAtLeast(1)
        val duration=(distance.toLong()*stepDurationMs/step).coerceIn(1L,Int.MAX_VALUE.toLong()).toInt()
        holdScroller.startScroll(from.x,from.y,target.x-from.x,target.y-from.y,duration)
        holdActive=true
        pending=null
        return true
    }

    fun move(currentOffset: Offset, dx:Int, dy:Int, bounds:LibreraPanBounds,
             repeated:Boolean=false,publish:suspend(Offset)->Unit) {
        val current=LibreraPanPoint.from(currentOffset)
        val direction=LibreraPanPoint(dx,dy)
        if(repeated) {
            // KeyDown/KeyUp, not remote repeat cadence, are the lifetime of a hold.
            // A same-direction repeat must never restart, stretch or interrupt motion.
            if(pressed==direction)return
            stop()
            pressed=direction;pressedBounds=bounds
            if(startHeld(current))runFrames(publish)
            return
        }
        if(holdActive)stop()
        pressed=direction;pressedBounds=bounds
        val target=LibreraPanTarget.next(current,if(tapScroller.isFinished)null else pending,dx,dy,bounds)
        if(target==current){stop();return}
        pending=target
        // Short independent taps retain the exact Dual19 easing/displacement.
        tapScroller.startScroll(current.x,current.y,target.x-current.x,target.y-current.y)
        runFrames(publish)
    }

    private fun runFrames(publish:suspend(Offset)->Unit) {
        if(frameJob?.isActive==true)return
        frameJob=scope.launch {
            while(true) {
                withFrameNanos { }
                val scroller=if(holdActive)holdScroller else tapScroller
                if(!scroller.computeScrollOffset())break
                val visible=LibreraPanPoint(scroller.currX,scroller.currY)
                publish(visible.offset())
                if(scroller.isFinished) {
                    // A still-held initial key continues immediately after the tap;
                    // don't wait for the OS's delayed first repeat.
                    if(!holdActive && pressed!=null && startHeld(visible))continue
                    break
                }
            }
            pending=null;holdActive=false
        }
    }

    fun release(dx:Int,dy:Int) {
        val direction=pressed?:return
        if(Integer.signum(direction.x)!=Integer.signum(dx)||Integer.signum(direction.y)!=Integer.signum(dy))return
        pressed=null
        // Released short taps settle normally; a genuine continuous hold stops immediately.
        if(holdActive)stop()
    }

    fun stop() {
        frameJob?.cancel();frameJob=null
        tapScroller.forceFinished(true);holdScroller.forceFinished(true)
        pending=null;pressed=null;holdActive=false
    }
}
