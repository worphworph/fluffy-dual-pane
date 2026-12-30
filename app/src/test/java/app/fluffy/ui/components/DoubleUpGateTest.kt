package app.fluffy.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DoubleUpGateTest {
    private val up = 19
    private fun DoubleUpGate.tap(owner: String, time: Long, device: Int = 1): Boolean {
        down(owner, up, time, device, 0)
        return up(owner, up, time, device, false)
    }

    @Test fun twoFreshPressesOnlyForSameTopOwner() {
        for (owner in listOf("left-file", "right-file", "left-quick", "right-quick", "empty")) {
            val gate = DoubleUpGate()
            assertFalse(gate.tap(owner, 100))
            assertTrue(gate.tap(owner, 200))
            assertFalse(gate.tap(owner, 300))
            assertFalse(gate.up(owner, up, 300, 1, false))
        }
    }

    @Test fun intervalMeasuredBetweenCompletedClicksAndBoundedAt500ms() {
        for (gap in listOf(499L, 500L, 501L)) {
            val gate = DoubleUpGate()
            gate.down("tile", up, 100, 1, 0)
            assertFalse(gate.up("tile", up, 100, 1, false, 120))
            gate.down("tile", up, 120 + gap - 20, 1, 0)
            val result = gate.up("tile", up, 120 + gap - 20, 1, false, 120 + gap)
            if (gap <= 500) assertTrue(result) else {
                assertFalse(result)
                assertTrue(gate.tap("tile", 120 + gap + 100))
            }
        }
    }

    @Test fun heldKeyCannotArmOrTrigger() {
        val gate = DoubleUpGate()
        gate.down("tile", up, 100, 1, 0)
        gate.down("tile", up, 100, 1, 1)
        assertFalse(gate.up("tile", up, 100, 1, false))
        assertFalse(gate.tap("tile", 200))
        gate.down("tile", up, 300, 1, 0)
        gate.down("tile", up, 300, 1, 5)
        assertFalse(gate.up("tile", up, 300, 1, false))
        assertFalse(gate.tap("tile", 400))
        assertTrue(gate.tap("tile", 500))
    }

    @Test fun changedFocusDirectionOrDeviceResetsSequence() {
        val gate = DoubleUpGate()
        assertFalse(gate.tap("left", 100))
        gate.cancel("left")
        assertFalse(gate.tap("right", 200))
        gate.clear() // another direction or navigation
        assertFalse(gate.tap("right", 300))
        assertFalse(gate.tap("right", 400, 2))
        assertTrue(gate.tap("right", 500, 2))
    }

    @Test fun cancelledAndOrphanedReleaseCannotOpenToolbar() {
        val gate = DoubleUpGate()
        assertFalse(gate.tap("tile", 100))
        gate.down("tile", up, 200, 1, 0)
        assertFalse(gate.up("tile", up, 200, 1, true))
        assertFalse(gate.tap("tile", 300))
        assertFalse(gate.up("tile", up, 400, 1, false))
        assertFalse(gate.tap("tile", 500))
        assertTrue(gate.tap("tile", 600))
    }
}
