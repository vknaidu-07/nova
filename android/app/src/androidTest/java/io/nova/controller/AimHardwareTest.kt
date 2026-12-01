package io.nova.controller

import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.test.platform.app.InstrumentationRegistry
import io.nova.controller.data.readAimSettings
import io.nova.controller.data.saveAimSettings
import io.nova.controller.domain.AimSettings
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.Collections
import java.util.UUID

class AimHardwareTest {
    @Test fun realGyroscopePreviewIsFreshAndNeverSendsMouseInput() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val manager=context.getSystemService(SensorManager::class.java)
        assumeTrue(manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)!=null)
        instrumentation.runOnMainSync {context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
        instrumentation.waitForIdleSync()
        val events=Collections.synchronizedList(mutableListOf<Pair<Int,Int>>())
        val aim=GyroAim(context,{1}){x,y->events.add(x to y)}
        try {
            aim.setMode(AimMode.PREVIEW)
            val deadline=android.os.SystemClock.elapsedRealtime()+3000
            while(aim.state.value.samples<10 && android.os.SystemClock.elapsedRealtime()<deadline)Thread.sleep(25)
            assertTrue("Gyroscope supplies fresh readings in foreground",aim.state.value.samples>=10)
            assertEquals(AimMode.PREVIEW,aim.state.value.mode)
            assertTrue(aim.state.value.x.isFinite() && aim.state.value.y.isFinite())
            assertTrue("Preview must not send mouse movement",events.isEmpty())
            aim.setMode(AimMode.OFF)
            val stopped=aim.state.value
            Thread.sleep(200)
            assertEquals(stopped,aim.state.value)
            assertTrue(events.isEmpty())
        } finally {aim.close()}
    }

    @Test fun aimSettingsPersistIndependentlyAndRejectCorruptValues() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val name="aim-test-${UUID.randomUUID()}"
        try {
            val preferences=context.getSharedPreferences(name,Context.MODE_PRIVATE)
            val chosen=AimSettings(18f,.7f,12f,true,false)
            preferences.saveAimSettings(chosen)
            assertEquals(chosen,preferences.readAimSettings())
            assertFalse(preferences.contains("steering-turn"))
            assertFalse(preferences.contains("aim-enabled"))
            preferences.edit().putFloat("aim-sensitivity",Float.NaN).commit()
            assertEquals(AimSettings(),preferences.readAimSettings())
            preferences.edit().putString("aim-sensitivity","corrupt").commit()
            assertEquals(AimSettings(),preferences.readAimSettings())
        } finally {context.deleteSharedPreferences(name)}
    }
}
