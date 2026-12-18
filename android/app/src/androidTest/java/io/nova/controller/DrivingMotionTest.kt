package io.nova.controller

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class DrivingMotionTest {
    @Test fun foregroundDrivingSensorDeliversFreshUnbatchedSamples(){
        val instrument=InstrumentationRegistry.getInstrumentation();val context=instrument.targetContext
        assumeFalse("Unlock phone for the actual sensor check",(context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isDeviceLocked)
        val motion=DrivingMotion(context){};assumeTrue("No rotation sensor",motion.state.value.available)
        val activity=instrument.startActivitySync(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val ages=Collections.synchronizedList(mutableListOf<Long>());val samples=CountDownLatch(120)
        motion.sampleAge={ages.add(it);samples.countDown()}
        try {
            motion.start();assertTrue("No timely sensor stream",samples.await(5,TimeUnit.SECONDS))
            val sorted=synchronized(ages){ages.toList().sorted()};val p50=sorted[sorted.size/2]/1e6;val p95=sorted[(sorted.size*.95).toInt().coerceAtMost(sorted.lastIndex)]/1e6
            Log.i("NOVA-DrivingTiming","samples=${sorted.size} sensorDeliveryP50Ms=$p50 sensorDeliveryP95Ms=$p95")
            assertTrue("Sensor delivery p95 was $p95 ms",p95<=30.0)
        }finally{motion.close();instrument.runOnMainSync{activity.finish()}}
    }
}
