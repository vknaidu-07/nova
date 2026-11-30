package io.nova.controller

import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.test.platform.app.InstrumentationRegistry
import io.nova.controller.data.readSteeringSettings
import io.nova.controller.data.saveSteeringSettings
import io.nova.controller.domain.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.Collections
import java.util.UUID

class SteeringHardwareTest {
    @Test fun realSensorPreviewReceivesFreshReadingsAndNeverSendsPCInput() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        assumeTrue(manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) != null || manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null)
        instrumentation.runOnMainSync {context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
        instrumentation.waitForIdleSync()
        val events = Collections.synchronizedList(mutableListOf<String>())
        val steering = GyroSteering(context) {type,_,_ -> events.add(type)}
        try {
            steering.setMode(SteeringMode.PREVIEW)
            val deadline = android.os.SystemClock.elapsedRealtime() + 3000
            while (steering.state.value.samples < 10 && android.os.SystemClock.elapsedRealtime() < deadline) Thread.sleep(25)
            val state = steering.state.value
            assertTrue("Motion sensor must supply fresh readings in foreground", state.samples >= 10)
            assertTrue(state.angle.isFinite())
            assertEquals(SteeringMode.PREVIEW, state.mode)
            assertTrue("Preview must never send any key", events.isEmpty())
            steering.setMode(SteeringMode.OFF)
            val stopped = steering.state.value
            Thread.sleep(200)
            assertEquals(stopped, steering.state.value)
            assertEquals(SteeringMode.OFF, stopped.mode)
            assertTrue(events.isEmpty())
        } finally {steering.close()}
    }

    @Test fun settingsPersistAndCorruptPreferencesFallBackToSafeDefaults() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "steering-test-${UUID.randomUUID()}"
        try {
            val preferences = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            assertEquals(SteeringSettings(), preferences.readSteeringSettings())
            val chosen = SteeringSettings(18f, 6f, true, SteeringKeys.ARROWS)
            preferences.saveSteeringSettings(chosen)
            assertEquals(chosen, preferences.readSteeringSettings())
            preferences.edit().putFloat("steering-turn", Float.NaN).commit()
            assertEquals(SteeringSettings(), preferences.readSteeringSettings())
            preferences.edit().putString("steering-turn", "corrupt").commit()
            assertEquals(SteeringSettings(), preferences.readSteeringSettings())
            assertFalse(preferences.contains("steering-enabled"))
        } finally {context.deleteSharedPreferences(name)}
    }
}
