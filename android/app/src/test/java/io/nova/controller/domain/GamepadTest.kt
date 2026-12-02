package io.nova.controller.domain

import io.nova.controller.data.InputPacketEncoder
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class GamepadTest {
    @Test fun packetMatchesTheSharedCrossPlatformFixtureExactly() {
        val expected=File(System.getProperty("novaRepoRoot"),"contracts/gamepad-v1.sample.json").readText().trim()
        assertEquals(expected,InputPacketEncoder.gamepad(1,"test-session",GamepadState(4097,-32768,32767,12345,-23456,64,255)))
    }
    @Test fun separateFingersHoldButtonsAndAnalogValuesIndependently() {
        val touches=GamepadTouches()
        touches.update(1,"a");touches.update(2,"a");touches.update(3,"ls",1f,0f);touches.update(4,"rt",.5f)
        val after=touches.release(1)
        assertEquals(4096,after.buttons);assertEquals(32767,after.lx);assertEquals(128,after.rt)
        assertEquals(0,touches.release(2).buttons)
        assertEquals(0,touches.release(3).lx);assertEquals(128,touches.state().rt)
        assertEquals(GamepadState(),touches.reset())
    }
    @Test fun stickHasRadialDeadZoneAndDiagonalMagnitudeStaysBounded() {
        val touches=GamepadTouches()
        assertEquals(0,touches.update(1,"ls",.05f,.05f).lx)
        val state=touches.update(1,"ls",1f,1f)
        assertTrue(state.lx in 23000..23200);assertEquals(state.lx,state.ly)
        assertEquals(-32768,touches.update(1,"ls",-1f,0f).lx)
    }
    @Test fun secondFingerCannotStealAnAnalogOwnerAndDpadOppositesNeutralize() {
        val touches=GamepadTouches()
        touches.update(1,"ls",1f,0f)
        assertEquals(32767,touches.update(2,"ls",-1f,0f).lx)
        assertEquals(32767,touches.release(2).lx)
        touches.update(3,"up");assertEquals(0,touches.update(4,"down").buttons)
        assertEquals(1,touches.release(4).buttons)
    }
    @Test fun reservedBitsNonFiniteRatesAndOutOfRangeValuesAreRejected() {
        assertTrue(runCatching {GamepadState(buttons=1024).validate()}.isFailure)
        assertTrue(runCatching {GamepadState(lt=256).validate()}.isFailure)
        assertTrue(runCatching {GamepadState(lx=-32769).validate()}.isFailure)
        assertTrue(runCatching {GamepadTouches().update(1,"ls",Float.NaN,0f)}.isFailure)
    }
    @Test fun draggingPastTheRingPreservesDiagonalDirectionAndFullRange() {
        val touches=GamepadTouches()
        val right=touches.update(1,"rs",4f,2f)
        assertTrue(right.rx in 29200..29400);assertTrue(right.ry in 14600..14700)
        assertEquals(2.0,right.rx.toDouble()/right.ry,0.001)
        val left=touches.update(1,"rs",-4f,2f)
        assertEquals(-2.0,left.rx.toDouble()/left.ry,0.001)
        assertEquals(0,left.lx);assertEquals(0,left.ly)
    }
    @Test fun veryLargeFiniteTouchOffsetsStillProduceABoundedDirection() {
        val state=GamepadTouches().update(1,"rs",Float.MAX_VALUE,Float.MAX_VALUE)
        state.validate();assertTrue(state.rx in 23169..23171);assertEquals(state.rx,state.ry)
    }
}
