package io.nova.controller.domain

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

class LookMotionTest {
    @Test fun subpixelDragIsPreservedInsteadOfRoundedAway() {
        val motion=LookMotion();var x=0;var y=0
        repeat(80) {val step=motion.drag(.125f,-.125f,1f);x+=step.first;y+=step.second}
        assertEquals(10,x);assertEquals(-10,y)
    }
    @Test fun dragDistanceDoesNotDependOnEventBatchSize() {
        val fine=LookMotion();var fineX=0
        repeat(80) {fineX+=fine.drag(.125f,0f,1.5f).first}
        assertEquals(LookMotion().drag(10f,0f,1.5f).first,fineX)
    }
    @Test fun reversalsAndIndependentPointersDoNotLeakFractions() {
        val first=LookMotion();val second=LookMotion()
        assertEquals(0 to 0,first.drag(.75f,0f,1f))
        assertEquals(0 to 0,second.drag(.5f,0f,1f))
        assertEquals(0 to 0,first.drag(-.75f,0f,1f))
        first.clear();assertEquals(0 to 0,first.drag(.5f,0f,1f))
    }
    @Test fun stickSpeedIsStableAt60_90And120Hz() {
        for(hz in listOf(60,90,120)) {
            val motion=LookMotion();var x=0
            repeat(hz) {frame->
                val from=frame*1_000_000_000L/hz;val to=(frame+1)*1_000_000_000L/hz
                x+=motion.stick(.375f,0f,1.5f,to-from).first
            }
            assertTrue("$hz Hz: $x",abs(x-632.8125)<1)
        }
    }
    @Test fun unevenFrameIntervalsPreserveDistance() {
        val motion=LookMotion();var x=0
        repeat(25) {for(ms in listOf(8L,24L,12L,20L))x+=motion.stick(.25f,0f,1f,ms*1_000_000).first}
        assertEquals(450,x)
    }
    @Test fun tinyStickDeflectionStillMovesAndNeutralStopsImmediately() {
        val motion=LookMotion();var x=0
        repeat(100) {x+=motion.stick(.01f,0f,1f,16_000_000).first}
        assertTrue(x in 17..18)
        assertEquals(0 to 0,motion.stick(0f,0f,1f,16_000_000))
        assertEquals(0 to 0,motion.stick(0f,0f,1f,32_000_000))
    }
    @Test fun aUiStallCannotReplaySecondsOfCameraMovement() {
        assertEquals(36 to -36,LookMotion().stick(1f,-1f,1f,2_000_000_000))
        assertEquals(0 to 0,LookMotion().stick(1f,1f,1f,-1))
    }
    @Test fun syntheticSlowSweepShowsOldAndNewDistanceError() {
        val motion=LookMotion();var old=0;var updated=0
        repeat(200) {old+=(.125f*1.5f).roundToInt();updated+=motion.drag(.125f,0f,1.5f).first}
        assertEquals(0,old);assertEquals(37,updated)
        assertTrue(abs(updated-37.5)<1)
    }
}
