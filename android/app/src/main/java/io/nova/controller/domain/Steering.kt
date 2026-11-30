package io.nova.controller.domain

import kotlin.math.*

enum class SteeringDirection { CENTER, LEFT, RIGHT }
enum class SteeringKeys(val left: String, val right: String, val label: String) {
    AD("key:65", "key:68", "A / D"),
    ARROWS("key:37", "key:39", "← / →"),
}

data class SteeringSettings(
    val turnDegrees: Float = 12f,
    val deadZoneDegrees: Float = 4f,
    val inverted: Boolean = false,
    val keys: SteeringKeys = SteeringKeys.AD,
) {
    fun validate(): SteeringSettings {
        require(turnDegrees.isFinite() && turnDegrees in 6f..30f)
        require(deadZoneDegrees.isFinite() && deadZoneDegrees in 1f..10f && deadZoneDegrees <= turnDegrees - 2f)
        return this
    }
}

/** Device-local Z twist relative to a stable neutral pose. No world heading or screen orientation is needed. */
class SteeringModel(settings: SteeringSettings = SteeringSettings()) {
    var settings = settings.validate()
        private set
    var angleDegrees = 0f
        private set
    var direction = SteeringDirection.CENTER
        private set
    var calibrated = false
        private set
    private val reference = DoubleArray(4)
    private val anchor = DoubleArray(4)
    private val sum = DoubleArray(4)
    private var calibrationStart = 0L
    private var calibrationSamples = 0
    private var previousAt = 0L

    fun configure(next: SteeringSettings) {
        settings = next.validate()
        direction = SteeringDirection.CENTER
    }

    fun recenter() {
        calibrated = false
        angleDegrees = 0f
        direction = SteeringDirection.CENTER
        calibrationStart = 0L
        calibrationSamples = 0
        previousAt = 0L
        sum.fill(0.0)
    }

    /** Quaternion order is Android's [w,x,y,z]; timestamps use the sensor monotonic clock. */
    fun sample(q: FloatArray, at: Long) {
        if (q.size < 4 || at <= 0L) {recenter(); return}
        for (i in 0..3) if (!q[i].isFinite()) {recenter(); return}
        val norm = sqrt(q[0].toDouble()*q[0] + q[1].toDouble()*q[1] + q[2].toDouble()*q[2] + q[3].toDouble()*q[3])
        if (norm < .1 || norm > 10.0) {recenter(); return}
        if (previousAt != 0L && (at <= previousAt || at - previousAt > 250_000_000L)) recenter()
        val elapsed = if (previousAt == 0L) 0L else at - previousAt
        previousAt = at
        val w = q[0]/norm; val x = q[1]/norm; val y = q[2]/norm; val z = q[3]/norm
        if (!calibrated) {
            if (calibrationSamples == 0 || abs(anchor[0]*w + anchor[1]*x + anchor[2]*y + anchor[3]*z) < cos(3.0*PI/180.0)) {
                anchor[0] = w; anchor[1] = x; anchor[2] = y; anchor[3] = z
                sum.fill(0.0); calibrationSamples = 0; calibrationStart = at
            }
            val sign = if (anchor[0]*w + anchor[1]*x + anchor[2]*y + anchor[3]*z < 0.0) -1.0 else 1.0
            sum[0] += w*sign; sum[1] += x*sign; sum[2] += y*sign; sum[3] += z*sign
            calibrationSamples++
            if (at - calibrationStart >= 180_000_000L && calibrationSamples >= 8) {
                val length = sqrt(sum.sumOf {it*it})
                for (i in 0..3) reference[i] = sum[i]/length
                calibrated = true
            }
            return
        }
        // Swing/twist decomposition discards pitch/yaw instead of treating them as steering.
        val rw = reference[0]*w + reference[1]*x + reference[2]*y + reference[3]*z
        val rz = reference[0]*z - reference[1]*y + reference[2]*x - reference[3]*w
        if (rw*rw + rz*rz < .001) {recenter(); return}
        var degrees = -2.0*atan2(rz, rw)*180.0/PI
        while (degrees > 180) degrees -= 360
        while (degrees < -180) degrees += 360
        if (settings.inverted) degrees = -degrees
        val dt = elapsed.coerceIn(0, 50_000_000L)/1_000_000_000.0
        val alpha = dt/(.012 + dt)
        angleDegrees += ((degrees-angleDegrees)*alpha).toFloat()
        val turn = settings.turnDegrees
        val dead = settings.deadZoneDegrees
        direction = when {
            angleDegrees <= -turn -> SteeringDirection.LEFT
            angleDegrees >= turn -> SteeringDirection.RIGHT
            direction == SteeringDirection.LEFT && angleDegrees < -dead -> SteeringDirection.LEFT
            direction == SteeringDirection.RIGHT && angleDegrees > dead -> SteeringDirection.RIGHT
            else -> SteeringDirection.CENTER
        }
    }
}

/** Owns one independent input ID, so releasing steering never releases a finger-held key. */
class SteeringOutput(private val send: (String, String, String) -> Unit) {
    private var held: String? = null
    fun update(direction: SteeringDirection, settings: SteeringSettings, enabled: Boolean) {
        val next = if (!enabled) null else when (direction) {
            SteeringDirection.CENTER -> null
            SteeringDirection.LEFT -> settings.keys.left
            SteeringDirection.RIGHT -> settings.keys.right
        }
        if (next == held) return
        release()
        if (next != null) {held = next; send("press", CONTROL_ID, next)}
    }
    fun release() {
        if (held != null) {held = null; send("release", CONTROL_ID, "")}
    }
    companion object { const val CONTROL_ID = "gyro-steering" }
}
