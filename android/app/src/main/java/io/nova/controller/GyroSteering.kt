package io.nova.controller

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import io.nova.controller.domain.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SteeringMode { OFF, PREVIEW, PLAY }
data class SteeringStatus(
    val available: Boolean,
    val mode: SteeringMode = SteeringMode.OFF,
    val calibrated: Boolean = false,
    val angle: Float = 0f,
    val direction: SteeringDirection = SteeringDirection.CENTER,
    val message: String = "Steering is off",
    val samples: Long = 0,
)

/** Sensors and transitions run off the UI thread; only direction changes become network packets. */
class GyroSteering(context: Context, send: (String, String, String) -> Unit): SensorEventListener {
    private val manager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor = manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        ?: manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val model = SteeringModel()
    private val output = SteeringOutput(send)
    private val quaternion = FloatArray(4)
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var mode = SteeringMode.OFF
    private var lastArrival = 0L
    private var lastPublished = 0L
    private var samples = 0L
    private var closed = false
    private val mutable = MutableStateFlow(SteeringStatus(available = sensor != null))
    val state = mutable.asStateFlow()

    private val watchdog = object: Runnable {
        override fun run() = synchronized(this@GyroSteering) {
            if (mode != SteeringMode.OFF) {
                val now = SystemClock.elapsedRealtimeNanos()
                if (now - lastArrival > 250_000_000L) {
                    output.release(); model.recenter()
                    publish(now, true, "Motion readings paused · hold still to re-center")
                }
                handler?.postDelayed(this, 100)
            }
            Unit
        }
    }

    @Synchronized fun configure(settings: SteeringSettings) {
        if (settings == model.settings) return
        output.release(); model.configure(settings)
    }

    @Synchronized fun setMode(next: SteeringMode) {
        if (closed || next == mode) return
        stop()
        if (next == SteeringMode.OFF || sensor == null) return
        if (thread == null) {
            val sensorThread = HandlerThread("NOVA-steering").apply {start()}
            thread = sensorThread
            handler = Handler(sensorThread.looper)
        }
        mode = next
        lastArrival = SystemClock.elapsedRealtimeNanos()
        lastPublished = 0L; samples = 0L
        try {
            if (!manager.registerListener(this, sensor, 10_000, 0, handler)) {
                mode = SteeringMode.OFF
                mutable.value = SteeringStatus(false, message = "Motion sensor could not start")
                return
            }
            publish(lastArrival, true)
            handler?.postDelayed(watchdog, 100)
        } catch (_: RuntimeException) {
            stop()
            mutable.value = SteeringStatus(false, message = "Motion sensor is unavailable")
        }
    }

    @Synchronized fun recenter() {
        output.release(); model.recenter()
        if (mode != SteeringMode.OFF) publish(SystemClock.elapsedRealtimeNanos(), true)
    }

    @Synchronized override fun onSensorChanged(event: SensorEvent) {
        if (mode == SteeringMode.OFF || event.sensor.type != sensor?.type) return
        val now = SystemClock.elapsedRealtimeNanos()
        // Never replay batched old poses into a current steering command.
        if (now - event.timestamp > 100_000_000L || event.timestamp > now + 5_000_000L || event.values.size < 3) {
            output.release(); model.recenter(); publish(now, true, "Waiting for fresh motion readings")
            return
        }
        SensorManager.getQuaternionFromVector(quaternion, event.values)
        acceptSample(quaternion, event.timestamp, now)
    }

    private fun acceptSample(q: FloatArray, timestamp: Long, now: Long) {
        lastArrival = now; samples++
        val oldDirection = model.direction
        val wasCalibrated = model.calibrated
        model.sample(q, timestamp)
        output.update(model.direction, model.settings, mode == SteeringMode.PLAY && model.calibrated)
        publish(now, oldDirection != model.direction || wasCalibrated != model.calibrated)
    }

    private fun publish(now: Long, force: Boolean = false, message: String? = null) {
        if (!force && now - lastPublished < 50_000_000L) return
        lastPublished = now
        mutable.value = SteeringStatus(
            sensor != null, mode, model.calibrated, model.angleDegrees, model.direction,
            message ?: when {
                !model.calibrated -> "Hold still to set your center"
                mode == SteeringMode.PREVIEW -> "Preview only · no PC input"
                else -> "Steering active"
            }, samples,
        )
    }

    private fun stop() {
        mode = SteeringMode.OFF
        handler?.removeCallbacks(watchdog)
        manager.unregisterListener(this)
        output.release(); model.recenter()
        mutable.value = SteeringStatus(sensor != null)
    }

    @Synchronized fun close() {
        stop(); closed = true
        thread?.quitSafely(); thread = null; handler = null
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
