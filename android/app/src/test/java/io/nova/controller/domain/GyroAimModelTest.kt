package io.nova.controller.domain

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class GyroAimModelTest {
    private fun calibrated(settings: AimSettings=AimSettings(),rotation: Int=0): Pair<GyroAimModel,Long> {
        val model=GyroAimModel(settings);var at=1_000_000_000L
        repeat(30){model.sample(0f,0f,0f,at,rotation);at+=10_000_000L}
        assertTrue(model.calibrated);return model to at
    }
    @Test fun calibrationAndStationaryNoiseNeverMoveTheMouse() {
        val (model,start)=calibrated();var at=start
        repeat(100){val delta=model.sample(.001f,-.001f,0f,at,0);assertEquals(0 to 0,delta);at+=10_000_000L}
    }
    @Test fun landscapeRotationMapsYawConsistentlyInBothDirections() {
        for(rotation in listOf(1,3)) {
            val (model,start)=calibrated(rotation=rotation);var at=start;var x=0
            repeat(20){x+=model.sample(if(rotation==1)-1f else 1f,0f,0f,at,rotation).first;at+=10_000_000L}
            assertTrue(x>0)
        }
    }
    @Test fun horizontalAndVerticalReversalAreIndependent() {
        val (normal,start)=calibrated(AimSettings(smoothingMs=0f,deadZoneDps=0f))
        val (reverse,_)=calibrated(AimSettings(smoothingMs=0f,deadZoneDps=0f,invertX=true))
        val a=normal.sample(1f,1f,0f,start,0);val b=reverse.sample(1f,1f,0f,start,0)
        assertEquals(-a.first,b.first);assertEquals(a.second,b.second)
    }
    @Test fun outputSpeedDoesNotDependOnSensorSampleFrequency() {
        fun integrate(interval: Long): Int {
            val (model,start)=calibrated(AimSettings(smoothingMs=0f,deadZoneDps=0f));var at=start;var sum=0
            repeat((1_000_000_000L/interval).toInt()){sum+=model.sample(0f,1f,0f,at,0).first;at+=interval}
            return sum
        }
        assertTrue(abs(integrate(10_000_000)-integrate(5_000_000))<6)
    }
    @Test fun staleGapBackwardsTimeAndInvalidRatesClearMotion() {
        val (model,start)=calibrated();model.sample(0f,1f,0f,start,0)
        assertEquals(0 to 0,model.sample(0f,1f,0f,start+500_000_000L,0));assertFalse(model.calibrated)
        assertEquals(0 to 0,model.sample(Float.NaN,0f,0f,start,0));assertFalse(model.calibrated)
    }
    @Test fun rollIsIgnoredAndNoMovementCoastsAfterStopping() {
        val (model,start)=calibrated();var at=start
        repeat(20){assertEquals(0 to 0,model.sample(0f,0f,1f,at,0));at+=10_000_000L}
        model.sample(0f,1f,0f,at,0);at+=10_000_000L
        repeat(20){assertEquals(0 to 0,model.sample(0f,0f,0f,at,0));at+=10_000_000L}
    }
    @Test fun screenRotationChangeRequiresFreshCalibration() {
        val (model,start)=calibrated();assertEquals(0 to 0,model.sample(0f,1f,0f,start,1));assertFalse(model.calibrated)
    }
    @Test fun invalidSettingsAreRejected() {
        assertTrue(runCatching {AimSettings(sensitivity=Float.NaN).validate()}.isFailure)
        assertTrue(runCatching {AimSettings(deadZoneDps=-1f).validate()}.isFailure)
        assertTrue(runCatching {AimSettings(smoothingMs=100f).validate()}.isFailure)
    }
}
