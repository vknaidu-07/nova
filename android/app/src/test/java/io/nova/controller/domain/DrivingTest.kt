package io.nova.controller.domain

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class DrivingTest {
    @Test fun wheelGripDoesNotJumpAndCrossingTheAngleSeamDoesNotReverse(){
        val wheel=WheelGesture();wheel.grab(170f);assertEquals(0f,wheel.degrees,0f)
        assertEquals(20f,wheel.drag(-170f,135f),.001f)
        assertEquals(30f,wheel.drag(-160f,135f),.001f)
        assertEquals(135f,wheel.drag(0f,135f),.001f)
        assertEquals(125f,wheel.drag(-10f,135f),.001f)
        wheel.reset();assertEquals(0f,wheel.degrees,0f)
    }
    @Test fun steeringRangeHasAContinuousDeadZoneAndRejectsBadSettings(){
        assertEquals(0f,drivingAxis(.5f,30f,.025f),0f)
        assertEquals(1f,drivingAxis(90f,30f,.025f),0f)
        assertEquals(-1f,drivingAxis(-90f,30f,.025f),0f)
        assertTrue(drivingAxis(2f,30f,.025f)>0)
        assertThrows(IllegalArgumentException::class.java){DrivingSettings(tiltRange=Float.NaN).validate()}
        assertThrows(IllegalArgumentException::class.java){drivingAxis(Float.NaN,30f,.025f)}
    }
    @Test fun nativeWheelAndPedalsRemainIndependentAndBounded(){
        val state=DrivingFrame(-1f,gas=true,brake=true,handbrake=true).gamepad().validate()
        assertEquals(-32768,state.lx);assertEquals(0,state.rx);assertEquals(0,state.ly)
        assertEquals(255,state.lt);assertEquals(255,state.rt);assertEquals(256,state.buttons)
        assertEquals(GamepadState(),DrivingFrame().gamepad())
    }
    @Test fun keyboardPedalReleaseDoesNotReleaseSteeringAndDirectionChangesReleaseFirst(){
        val events=mutableListOf<String>();val output=DrivingOutput({type,id,_->events.add("$type:$id")},{error("Wrong output")})
        output.configure("keyboardMouse",true);output.submit(DrivingFrame(.5f,gas=true))
        output.submit(DrivingFrame(.5f,gas=false));assertTrue("release:drive-gas" in events);assertFalse("release:drive-right" in events)
        output.submit(DrivingFrame(-.5f));assertTrue(events.indexOf("release:drive-right")<events.indexOf("press:drive-left"))
        output.release();assertEquals("release:drive-left",events.last())
    }
    @Test fun changingOutputOrDisablingNeverReplaysHeldPedals(){
        val keys=mutableListOf<String>();val pads=mutableListOf<GamepadState>()
        val output=DrivingOutput({type,id,_->keys.add("$type:$id")},{pads.add(it)})
        output.configure("keyboardMouse",true);output.submit(DrivingFrame(gas=true))
        output.configure("gamepad",true);assertEquals(listOf("press:drive-gas","release:drive-gas"),keys)
        output.submit(DrivingFrame(.2f,gas=true));assertTrue(pads.last().lx>0);assertEquals(255,pads.last().rt)
        output.configure("gamepad",false);assertEquals(GamepadState(),pads.last())
        val count=pads.size;output.submit(DrivingFrame(1f,gas=true));output.configure("gamepad",true);assertEquals(count,pads.size)
    }
    private fun q(degrees: Double)=floatArrayOf(cos(-degrees*PI/360).toFloat(),0f,0f,sin(-degrees*PI/360).toFloat())
    private fun calibrated(): DrivingPose=DrivingPose().also{pose->for(i in 1..41)pose.sample(q(0.0),i*5_000_000L);assertTrue(pose.calibrated)}
    @Test fun smallTiltsProduceProportionalSteeringWithoutTheOldActivationStep(){
        val pose=calibrated();assertTrue(pose.sample(q(2.0),210_000_000L))
        assertTrue(drivingAxis(pose.angle,30f,.025f)>0)
        for(i in 43..50)pose.sample(q(2.0),i*5_000_000L)
        assertEquals(2f,pose.angle,.01f)
    }
    @Test fun staleOrInvalidPoseReturnsToCalibrationInsteadOfHoldingSteering(){
        val pose=calibrated();pose.sample(q(15.0),210_000_000L);assertTrue(pose.angle>0)
        assertFalse(pose.sample(q(15.0),1_000_000_000L));assertEquals(0f,pose.angle,0f)
        assertFalse(pose.sample(floatArrayOf(Float.NaN,0f,0f,1f),1_005_000_000L));assertFalse(pose.calibrated)
    }
    @Test fun pitchDoesNotBecomeAnUnwantedSteeringCommand(){
        val pose=calibrated();val half=20*PI/360
        pose.sample(floatArrayOf(cos(half).toFloat(),sin(half).toFloat(),0f,0f),210_000_000L)
        assertEquals(0f,pose.angle,.001f)
    }
}
