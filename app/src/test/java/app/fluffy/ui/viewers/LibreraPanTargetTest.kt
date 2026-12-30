package app.fluffy.ui.viewers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    @Test fun holdAcceleratesWithoutJumpAndKeepsExistingSteadyVelocity() {
        val distance=600;val step=54
        val curve=LibreraHoldCurve.create(distance,step)
        fun x(ms:Int)=distance*curve.progress(ms.toFloat()/curve.durationMs)
        assertEquals(0f,x(0),.001f)
        assertEquals(distance.toFloat(),curve.progress(1f)*distance,.001f)
        val initial=x(16)-x(0)
        val second=x(32)-x(16)
        val steady=x(180)-x(164)
        assertTrue(initial in 0f..second && second<steady)
        assertEquals(step*16f/120f,steady,.1f)
        for(i in 0 until curve.durationMs) assertTrue(x(i+1)>=x(i))
    }
    @Test fun shortHeldDistanceRemainsBounded() {
        val curve=LibreraHoldCurve.create(2,140)
        assertEquals(0f,curve.progress(0f),.001f)
        assertEquals(1f,curve.progress(1f),.001f)
        assertTrue(curve.progress(.5f) in 0f..1f)
    }
    @Test fun scrollSpeedUsesExactApprovedStepsAndDefault(){
        assertEquals(100,LibreraScrollSpeed.DEFAULT)
        assertEquals(50,LibreraScrollSpeed.normalize(1))
        assertEquals(250,LibreraScrollSpeed.normalize(300))
        assertEquals(125,LibreraScrollSpeed.normalize(119))
        assertEquals(120,LibreraScrollSpeed.stepDurationMs(100))
        assertEquals(60,LibreraScrollSpeed.stepDurationMs(200))
        assertEquals(240,LibreraScrollSpeed.stepDurationMs(50))
        assertEquals(48,LibreraScrollSpeed.stepDurationMs(250))
    }
    @Test fun fixedPageAdvanceOnlyFreshVerticalKeyAtReachedEdge(){
        assertEquals(1,LibreraFixedPaging.atEdge(LibreraPanPoint(0,-600),bounds,-70,false))
        assertEquals(-1,LibreraFixedPaging.atEdge(LibreraPanPoint(0,600),bounds,70,false))
        assertEquals(0,LibreraFixedPaging.atEdge(LibreraPanPoint(0,-599),bounds,-70,false))
        assertEquals(0,LibreraFixedPaging.atEdge(LibreraPanPoint(0,-600),bounds,-70,true))
        assertEquals(0,LibreraFixedPaging.atEdge(LibreraPanPoint(0,600),bounds,70,true))
        assertEquals(0,LibreraFixedPaging.atEdge(LibreraPanPoint(0,600),bounds,0,false))
        assertEquals(600,LibreraFixedPaging.entryY(bounds,1))
        assertEquals(-600,LibreraFixedPaging.entryY(bounds,-1))
    }
    @Test fun disablingPageExperimentNeverChangesBookOrOff(){
        assertEquals(LibreraReflowMode.OFF,LibreraPageWrapFeature.effective(LibreraReflowMode.PAGE,false))
        assertEquals(LibreraReflowMode.BOOK,LibreraPageWrapFeature.effective(LibreraReflowMode.BOOK,false))
        assertEquals(LibreraReflowMode.OFF,LibreraPageWrapFeature.effective(LibreraReflowMode.OFF,false))
        assertEquals(LibreraReflowMode.PAGE,LibreraPageWrapFeature.effective(LibreraReflowMode.PAGE,true))
    }
}
