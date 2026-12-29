package app.fluffy.ui.viewers

import android.view.KeyEvent
import app.fluffy.data.repository.AppSettings
import org.junit.Assert.*
import org.junit.Test

class LibreraOledPolicyTest {
    @Test fun optInAndBrightnessDefaults() {
        assertFalse(AppSettings().enableLibreraOled)
        assertEquals(80f, AppSettings().libreraOledBrightness, 0f)
        assertEquals(.8f, LibreraOledPolicy.brightness(80f), .001f)
        assertEquals(.3f, LibreraOledPolicy.brightness(10f), .001f)
        assertEquals(1f, LibreraOledPolicy.brightness(150f), .001f)
    }
    @Test fun exactIdleThresholdsWithAcceleratedLogicalClock() {
        assertEquals(LibreraOledVisibility(true,false), LibreraOledPolicy.visibility(4999))
        assertEquals(LibreraOledVisibility(false,false), LibreraOledPolicy.visibility(5000))
        assertEquals(LibreraOledVisibility(false,false), LibreraOledPolicy.visibility(299999))
        assertEquals(LibreraOledVisibility(false,true), LibreraOledPolicy.visibility(300000))
    }
    @Test fun firstWakeSequenceConsumedIncludingRepeatsAndRelease() {
        val gate = LibreraOledWakeGate()
        assertTrue(gate.consume(20,KeyEvent.ACTION_DOWN,true))
        assertTrue(gate.consume(20,KeyEvent.ACTION_DOWN,false))
        assertTrue(gate.consume(20,KeyEvent.ACTION_UP,false))
        assertFalse(gate.consume(20,KeyEvent.ACTION_DOWN,false))
    }
    @Test fun pixelShiftCycleIsBoundedAndReturnsToOrigin() {
        var index=0
        val points=mutableSetOf<Pair<Int,Int>>()
        repeat(9) {
            val p=LibreraOledPolicy.shift(index)
            assertTrue(kotlin.math.abs(p.first)<=LibreraOledPolicy.MAX_SHIFT_PX)
            assertTrue(kotlin.math.abs(p.second)<=LibreraOledPolicy.MAX_SHIFT_PX)
            points.add(p)
            index=LibreraOledPolicy.nextShift(index)
        }
        assertEquals(9,points.size)
        assertEquals(0 to 0,LibreraOledPolicy.shift(index))
    }
}
