package io.nova.controller.domain

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class SteeringTest {
    private class Rig(val model: SteeringModel = SteeringModel()) {
        var time = 1_000_000_000L
        fun sample(q: FloatArray, count: Int = 1) {repeat(count) {time += 10_000_000L; model.sample(q, time)}}
        fun center(q: FloatArray = twist(0.0)) {sample(q, 22); assertTrue(model.calibrated)}
        fun turn(degrees: Double) {sample(twist(degrees), 20)}
    }

    @Test fun stablePoseIsRequiredBeforeAnySteering() {
        val rig = Rig(); rig.sample(twist(0.0), 8)
        assertFalse(rig.model.calibrated); assertEquals(SteeringDirection.CENTER, rig.model.direction)
        rig.sample(twist(0.0), 14); assertTrue(rig.model.calibrated)
        val moving = Rig()
        for (i in 0..30) moving.sample(twist(i*8.0))
        assertFalse(moving.model.calibrated)
        assertEquals(SteeringDirection.CENTER, moving.model.direction)
    }

    @Test fun clockwiseTurnsRightAndCounterclockwiseTurnsLeft() {
        val rig = Rig(); rig.center(); rig.turn(25.0)
        assertEquals(SteeringDirection.RIGHT, rig.model.direction)
        assertEquals(25f, rig.model.angleDegrees, .01f)
        rig.turn(-25.0)
        assertEquals(SteeringDirection.LEFT, rig.model.direction)
        rig.turn(0.0); assertEquals(SteeringDirection.CENTER, rig.model.direction)
    }

    @Test fun neutralCanBeFlatUprightOrEitherLandscapeOrientation() {
        val baselines = listOf(axis(0, 70.0), axis(1, -40.0), axis(2, 90.0), axis(2, -90.0), multiply(axis(0, 45.0), axis(1, 35.0)))
        baselines.forEach {neutral ->
            val rig = Rig(); rig.center(neutral)
            rig.sample(multiply(neutral, twist(22.0)), 20)
            assertEquals(SteeringDirection.RIGHT, rig.model.direction)
            assertEquals(22f, rig.model.angleDegrees, .01f)
            rig.sample(multiply(neutral, twist(-22.0)), 20)
            assertEquals(SteeringDirection.LEFT, rig.model.direction)
        }
    }

    @Test fun PitchAndYawDoNotBecomeSteering() {
        val rig = Rig(); rig.center()
        rig.sample(axis(0, 40.0), 20)
        assertEquals(0f, rig.model.angleDegrees, .01f)
        rig.sample(axis(1, -40.0), 20)
        assertEquals(SteeringDirection.CENTER, rig.model.direction)
    }

    @Test fun equivalentQuaternionSignsAndNormalizationDoNotFlipSteering() {
        val rig = Rig(); rig.center()
        val q = twist(22.0)
        repeat(50) {i -> rig.sample(FloatArray(4) {q[it]*(if (i%2 == 0) 2f else -2f)})}
        assertEquals(SteeringDirection.RIGHT, rig.model.direction)
        assertEquals(22f, rig.model.angleDegrees, .01f)
    }

    @Test fun turnThresholdAndCenterDeadZonePreventChattering() {
        val rig = Rig(); rig.center(); rig.turn(8.0)
        assertEquals(SteeringDirection.CENTER, rig.model.direction)
        rig.turn(14.0); assertEquals(SteeringDirection.RIGHT, rig.model.direction)
        for (angle in listOf(11.9, 10.0, 8.0, 4.5)) {
            rig.turn(angle); assertEquals(SteeringDirection.RIGHT, rig.model.direction)
        }
        rig.turn(1.0); assertEquals(SteeringDirection.CENTER, rig.model.direction)
        rig.turn(-14.0); assertEquals(SteeringDirection.LEFT, rig.model.direction)
        rig.turn(14.0); assertEquals(SteeringDirection.RIGHT, rig.model.direction)
    }

    @Test fun inversionIsIndependentOfKeyboardBindings() {
        val rig = Rig(SteeringModel(SteeringSettings(inverted = true, keys = SteeringKeys.ARROWS)))
        rig.center(); rig.turn(22.0)
        assertEquals(SteeringDirection.LEFT, rig.model.direction)
    }

    @Test fun recenterAndSensorStallsReleaseDirectionAndRequireStableReadingsAgain() {
        val rig = Rig(); rig.center(); rig.turn(22.0)
        rig.time += 300_000_000L; rig.sample(twist(22.0))
        assertFalse(rig.model.calibrated)
        assertEquals(SteeringDirection.CENTER, rig.model.direction)
        rig.center(twist(22.0)); assertEquals(0f, rig.model.angleDegrees, .001f)
        rig.model.recenter(); assertFalse(rig.model.calibrated)
        assertEquals(SteeringDirection.CENTER, rig.model.direction)
    }

    @Test fun invalidOrOutOfOrderSamplesFailNeutral() {
        val invalid = listOf(floatArrayOf(Float.NaN,0f,0f,0f), floatArrayOf(0f,0f,0f,0f), floatArrayOf(1f), floatArrayOf(Float.POSITIVE_INFINITY,0f,0f,0f))
        invalid.forEach {q ->
            val rig = Rig(); rig.center(); rig.turn(22.0); rig.sample(q)
            assertFalse(rig.model.calibrated); assertEquals(SteeringDirection.CENTER, rig.model.direction)
        }
        val rig = Rig(); rig.center(); rig.turn(-22.0)
        rig.model.sample(twist(-22.0), rig.time - 1)
        assertFalse(rig.model.calibrated); assertEquals(SteeringDirection.CENTER, rig.model.direction)
    }

    @Test fun outputUsesTransitionsOnlyAndPreviewNeverSendsKeys() {
        val events = mutableListOf<String>()
        val output = SteeringOutput {type,id,action -> events.add("$type:$id:$action")}
        val settings = SteeringSettings()
        repeat(1000) {output.update(SteeringDirection.RIGHT, settings, false)}
        assertTrue(events.isEmpty())
        repeat(1000) {output.update(SteeringDirection.RIGHT, settings, true)}
        assertEquals(listOf("press:gyro-steering:key:68"), events)
        output.update(SteeringDirection.LEFT, settings, true)
        assertEquals(listOf("press:gyro-steering:key:68", "release:gyro-steering:", "press:gyro-steering:key:65"), events)
        output.update(SteeringDirection.LEFT, settings, false); output.release()
        assertEquals(4, events.size); assertEquals("release:gyro-steering:", events.last())
    }

    @Test fun rebindingReleasesOldSteeringOwnerBeforePressingTheNewBinding() {
        val events = mutableListOf<String>()
        val output = SteeringOutput {type,id,action -> events.add("$type:$id:$action")}
        output.update(SteeringDirection.LEFT, SteeringSettings(), true)
        output.update(SteeringDirection.LEFT, SteeringSettings(keys = SteeringKeys.ARROWS), true)
        output.release(); output.release()
        assertEquals(listOf("press:gyro-steering:key:65", "release:gyro-steering:", "press:gyro-steering:key:37", "release:gyro-steering:"), events)
    }

    @Test fun malformedPreferencesCannotCreateUnsafeThresholds() {
        SteeringSettings().validate()
        for (settings in listOf(SteeringSettings(turnDegrees = Float.NaN), SteeringSettings(turnDegrees = 0f), SteeringSettings(deadZoneDegrees = -1f), SteeringSettings(turnDegrees = 6f, deadZoneDegrees = 6f))) {
            assertTrue(runCatching {settings.validate()}.isFailure)
        }
    }

    companion object {
        private fun twist(clockwise: Double) = axis(2, -clockwise)
        private fun axis(axis: Int, degrees: Double): FloatArray {
            val radians = degrees*PI/360
            return floatArrayOf(cos(radians).toFloat(),0f,0f,0f).apply {this[axis+1] = sin(radians).toFloat()}
        }
        private fun multiply(a: FloatArray,b: FloatArray) = floatArrayOf(
            a[0]*b[0]-a[1]*b[1]-a[2]*b[2]-a[3]*b[3],
            a[0]*b[1]+a[1]*b[0]+a[2]*b[3]-a[3]*b[2],
            a[0]*b[2]-a[1]*b[3]+a[2]*b[0]+a[3]*b[1],
            a[0]*b[3]+a[1]*b[2]-a[2]*b[1]+a[3]*b[0],
        )
    }
}
