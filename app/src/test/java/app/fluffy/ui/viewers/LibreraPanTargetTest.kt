package app.fluffy.ui.viewers

import org.junit.Assert.assertEquals
import org.junit.Test

class LibreraPanTargetTest {
    private val bounds = LibreraPanBounds(600, 600)
    private val point = LibreraPanPoint(0, 0)
    @Test fun classicSmallStepAtTvResolution() {
        assertEquals(70, LibreraPanBounds.step(1920, 1080))
        assertEquals(140, LibreraPanBounds.step(3840, 2160))
    }
    @Test fun repeatsAccumulateButCannotQueueUnboundedDistance() {
        var target = point
        repeat(20) { target = LibreraPanTarget.next(point, target, 0, -70, bounds) }
        assertEquals(LibreraPanPoint(0, -210), target)
    }
    @Test fun reverseDiscardsOldDirectionDebt() {
        val visible = LibreraPanPoint(0, -30)
        assertEquals(LibreraPanPoint(0, 40), LibreraPanTarget.next(visible, LibreraPanPoint(0, -210), 0, 70, bounds))
    }
    @Test fun orthogonalKeyDoesNotDriftOnOldAxis() {
        assertEquals(LibreraPanPoint(70, -30), LibreraPanTarget.next(LibreraPanPoint(0, -30), LibreraPanPoint(0, -210), 70, 0, bounds))
    }
    @Test fun pageBoundsExcludeLetterboxAndPreventOvershoot() {
        val fitted = LibreraPanBounds.from(1920f, 700f, 1920, 1080, 2f)
        assertEquals(LibreraPanBounds(960, 160), fitted)
        assertEquals(LibreraPanPoint(0, -160), LibreraPanTarget.next(LibreraPanPoint(0,-150), null,0,-70,fitted))
        assertEquals(LibreraPanBounds(0,0), LibreraPanBounds.from(1000f,700f,1920,1080,1f))
    }
}
