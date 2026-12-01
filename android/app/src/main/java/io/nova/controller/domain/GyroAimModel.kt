package io.nova.controller.domain

import kotlin.math.*

data class AimSettings(val sensitivity: Float=12f,val deadZoneDps: Float=.35f,val smoothingMs: Float=8f,val invertX: Boolean=false,val invertY: Boolean=false) {
    fun validate(): AimSettings {
        require(sensitivity.isFinite() && sensitivity in 2f..40f)
        require(deadZoneDps.isFinite() && deadZoneDps in 0f..3f)
        require(smoothingMs.isFinite() && smoothingMs in 0f..30f)
        return this
    }
}

/** Gyroscope rate integration, independent of display refresh and touchpad filtering. */
class GyroAimModel(settings: AimSettings=AimSettings()) {
    var settings=settings.validate();private set
    var calibrated=false;private set
    var previewX=0f;private set
    var previewY=0f;private set
    var yawDps=0f;private set
    var pitchDps=0f;private set
    private var previousAt=0L
    private var calibrationAt=0L
    private var count=0
    private val sum=DoubleArray(3)
    private val bias=DoubleArray(3)
    private var filteredX=0.0
    private var filteredY=0.0
    private var previousRotation=-1
    private val motion=LookMotion()
    fun configure(next: AimSettings) {settings=next.validate();filteredX=0.0;filteredY=0.0;motion.clear()}
    fun recenter() {
        calibrated=false;previousAt=0;calibrationAt=0;count=0;sum.fill(0.0);bias.fill(0.0)
        previewX=0f;previewY=0f;yawDps=0f;pitchDps=0f;filteredX=0.0;filteredY=0.0;previousRotation=-1;motion.clear()
    }
    /** Angular rates use rad/s; rotation is Android's 0/90/180/270 screen rotation index. */
    fun sample(x: Float,y: Float,z: Float,at: Long,rotation: Int): Pair<Int,Int> {
        if(!x.isFinite() || !y.isFinite() || !z.isFinite() || abs(x)>100f || abs(y)>100f || abs(z)>100f || at<=0 || rotation !in 0..3){recenter();return 0 to 0}
        if(previousAt!=0L && (at<=previousAt || at-previousAt>250_000_000L || rotation!=previousRotation))recenter()
        val elapsed=if(previousAt==0L)0L else at-previousAt
        previousAt=at;previousRotation=rotation
        if(!calibrated) {
            if(sqrt(x*x+y*y+z*z)>.15f){calibrationAt=0;count=0;sum.fill(0.0);return 0 to 0}
            if(count==0)calibrationAt=at
            sum[0]+=x;sum[1]+=y;sum[2]+=z;count++
            if(count>=12 && at-calibrationAt>=200_000_000L){for(i in 0..2)bias[i]=sum[i]/count;calibrated=true}
            return 0 to 0
        }
        val wx=x-bias[0];val wy=y-bias[1]
        val screenX=when(rotation){0->wx;1->wy;2->-wx;else->-wy}
        val screenY=when(rotation){0->wy;1->-wx;2->-wy;else->wx}
        fun deadZone(rate: Double): Double {val degrees=rate*180/PI;return sign(degrees)*(abs(degrees)-settings.deadZoneDps).coerceAtLeast(0.0)}
        val yaw=deadZone(screenY)*(if(settings.invertX)-1 else 1)
        val pitch=deadZone(screenX)*(if(settings.invertY)-1 else 1)
        val dt=elapsed.coerceIn(0,32_000_000)/1_000_000_000.0
        val alpha=if(settings.smoothingMs==0f)1.0 else dt/(settings.smoothingMs/1000+dt)
        filteredX+=(yaw-filteredX)*alpha;filteredY+=(pitch-filteredY)*alpha
        // Do not coast after motion stops or oscillate around stationary noise.
        if(yaw==0.0)filteredX=0.0
        if(pitch==0.0)filteredY=0.0
        yawDps=filteredX.toFloat();pitchDps=filteredY.toFloat()
        val delta=motion.drag((filteredX*dt).toFloat(),(filteredY*dt).toFloat(),settings.sensitivity)
        val dx=delta.first.coerceIn(-500,500);val dy=delta.second.coerceIn(-500,500)
        previewX=(previewX+dx).coerceIn(-800f,800f);previewY=(previewY+dy).coerceIn(-500f,500f)
        return dx to dy
    }
}
