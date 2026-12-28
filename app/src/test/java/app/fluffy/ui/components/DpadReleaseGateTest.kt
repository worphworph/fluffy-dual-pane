package app.fluffy.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DpadReleaseGateTest {
    private val left = 21
    private val right = 22
    private val remote = 1

    @Test fun rightQuickAccessToLeftListConsumesHandoffBeforeSelection() {
        val quickAccess = DpadReleaseGate()
        val leftRow = DpadReleaseGate()
        quickAccess.down("right-quick-tile", left, 100, remote, 0)
        // A release, even if incorrectly forwarded after focus switches, cannot select.
        assertTrue(quickAccess.up("right-quick-tile", left, 100, remote, false))
        assertFalse(leftRow.up("left-file", left, 100, remote, false))
    }

    @Test fun leftQuickAccessToRightListAlsoConsumesHandoff() {
        val quickAccess = DpadReleaseGate()
        val rightRow = DpadReleaseGate()
        quickAccess.down("left-quick-tile", right, 200, remote, 0)
        assertTrue(quickAccess.up("left-quick-tile", right, 200, remote, false))
        assertFalse(rightRow.up("right-file", right, 200, remote, false))
    }

    @Test fun listToQuickAccessDoesNotTriggerAnotherHandoff() {
        val list = DpadReleaseGate()
        val quickAccess = DpadReleaseGate()
        list.down("left-pane", right, 250, remote, 0)
        assertTrue(list.up("left-pane", right, 250, remote, false))
        assertFalse(quickAccess.up("right-tile", right, 250, remote, false))
    }

    @Test fun normalWithinPaneSelectionStillTogglesOncePerPhysicalPress() {
        val row = DpadReleaseGate()
        row.down("left-file", left, 300, remote, 0)
        row.down("left-file", left, 300, remote, 1)
        assertTrue(row.up("left-file", left, 300, remote, false))
        assertFalse(row.up("left-file", left, 300, remote, false))
        row.down("right-file", right, 400, remote, 0)
        assertTrue(row.up("right-file", right, 400, remote, false))
    }

    @Test fun focusLossAndCancelledOrMismatchedReleaseNeverToggle() {
        val gate = DpadReleaseGate()
        gate.down("fileA", left, 500, remote, 0)
        gate.cancel("fileA")
        assertFalse(gate.up("fileB", left, 500, remote, false))
        gate.down("fileA", left, 600, remote, 0)
        assertFalse(gate.up("fileA", left, 600, remote, true))
        gate.down("fileA", left, 700, remote, 0)
        assertFalse(gate.up("fileA", left, 701, remote, false))
    }
}
