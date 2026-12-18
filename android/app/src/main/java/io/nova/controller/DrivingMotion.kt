package io.nova.controller

import android.content.Context
import android.hardware.*
import android.os.*
import io.nova.controller.domain.DrivingPose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DrivingMotionStatus(val available: Boolean,val calibrated: Boolean=false,val message: String="Touch wheel",val samples: Long=0)

/** Add-on-only sensor reader. Existing steering, gyro aim and Xbox sources are unchanged. */
class DrivingMotion(context: Context,private val sample: (Float?)->Unit): SensorEventListener {
    private val manager=context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor=manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)?:manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val model=DrivingPose()
    private val quaternion=FloatArray(4)
    private var thread: HandlerThread?=null
    private var handler: Handler?=null
    private var running=false
    private var last=0L
    private var published=0L
    private var samples=0L
    /** Timing only; no orientation/coordinates recorded. Null in normal use. */
    internal var sampleAge: ((Long)->Unit)?=null
    private val mutable=MutableStateFlow(DrivingMotionStatus(sensor!=null))
    val state=mutable.asStateFlow()
    private val watchdog=object: Runnable {
        override fun run()=synchronized(this@DrivingMotion){
            if(running){
                if(SystemClock.elapsedRealtimeNanos()-last>200_000_000L){model.reset();sample(null);publish("Motion paused · hold still to center",true)}
                handler?.postDelayed(this,50)
            };Unit
        }
    }
    @Synchronized fun start(){
        if(running || sensor==null)return
        if(thread==null){thread=HandlerThread("NOVA-driving",android.os.Process.THREAD_PRIORITY_DISPLAY).apply{start()};handler=Handler(thread!!.looper)}
        model.reset();samples=0;published=0;last=SystemClock.elapsedRealtimeNanos();running=true
        try {
            // 200Hz request, no batching. The device decides the actual supported rate.
            if(!manager.registerListener(this,sensor,maxOf(5_000,sensor.minDelay),0,handler)){stop();mutable.value=DrivingMotionStatus(false,message="Motion sensor unavailable");return}
            handler?.postDelayed(watchdog,50);publish("Hold still to set center",true)
        }catch(_: RuntimeException){stop();mutable.value=DrivingMotionStatus(false,message="Motion sensor unavailable")}
    }
    @Synchronized fun recenter(){model.reset();sample(null);publish("Hold still to set center",true)}
    @Synchronized override fun onSensorChanged(event: SensorEvent){
        if(!running || event.sensor.type!=sensor?.type)return
        val now=SystemClock.elapsedRealtimeNanos();val age=now-event.timestamp
        if(age< -5_000_000L || age>100_000_000L || event.values.size<3){model.reset();sample(null);publish("Waiting for fresh motion",true);return}
        last=now;samples++;sampleAge?.invoke(age.coerceAtLeast(0))
        SensorManager.getQuaternionFromVector(quaternion,event.values)
        val ready=model.sample(quaternion,event.timestamp)
        sample(if(ready)model.angle else null)
        publish(if(ready)"Gyro steering ready" else "Hold still to set center")
    }
    private fun publish(message: String,force: Boolean=false){
        val now=SystemClock.elapsedRealtimeNanos();if(!force && now-published<16_000_000L)return;published=now
        if(force || mutable.value.message!=message || mutable.value.calibrated!=model.calibrated)
            mutable.value=DrivingMotionStatus(sensor!=null,model.calibrated,message,samples)
    }
    @Synchronized fun stop(){
        running=false;handler?.removeCallbacks(watchdog);manager.unregisterListener(this);model.reset();sample(null)
        mutable.value=DrivingMotionStatus(sensor!=null)
    }
    @Synchronized fun close(){stop();thread?.quitSafely();thread=null;handler=null}
    override fun onAccuracyChanged(sensor: Sensor?,accuracy: Int)=Unit
}
