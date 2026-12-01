package io.nova.controller

import android.content.Context
import android.hardware.*
import android.os.*
import io.nova.controller.domain.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AimMode {OFF,PREVIEW,PLAY}
data class AimStatus(val available: Boolean,val mode: AimMode=AimMode.OFF,val calibrated: Boolean=false,val x: Float=0f,val y: Float=0f,val message: String="Gyro aiming is off",val samples: Long=0)

class GyroAim(context: Context,private val rotation: ()->Int,private val send: (Int,Int)->Unit): SensorEventListener {
    private val manager=context.applicationContext.getSystemService(SensorManager::class.java)
    private val sensor=manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val model=GyroAimModel()
    private val mutable=MutableStateFlow(AimStatus(sensor!=null))
    val state=mutable.asStateFlow()
    private var thread: HandlerThread?=null
    private var handler: Handler?=null
    private var mode=AimMode.OFF
    private var lastArrival=0L
    private var lastPublished=0L
    private var samples=0L
    private var closed=false
    private val watchdog=object: Runnable {
        override fun run()=synchronized(this@GyroAim) {
            if(mode!=AimMode.OFF) {
                val now=SystemClock.elapsedRealtimeNanos()
                if(now-lastArrival>250_000_000L){model.recenter();publish(now,true,"Motion readings paused · hold still to calibrate")}
                handler?.postDelayed(this,100)
            }
            Unit
        }
    }
    @Synchronized fun configure(settings: AimSettings){if(settings!=model.settings)model.configure(settings)}
    @Synchronized fun setMode(next: AimMode) {
        if(closed||next==mode)return
        stop();if(next==AimMode.OFF||sensor==null)return
        if(thread==null){thread=HandlerThread("NOVA-aim").apply {start()};handler=Handler(thread!!.looper)}
        mode=next;lastArrival=SystemClock.elapsedRealtimeNanos();lastPublished=0;samples=0
        try {
            if(!manager.registerListener(this,sensor,10_000,0,handler)){stop();mutable.value=AimStatus(false,message="Gyroscope could not start");return}
            publish(lastArrival,true);handler?.postDelayed(watchdog,100)
        }catch(_: RuntimeException){stop();mutable.value=AimStatus(false,message="Gyroscope unavailable")}
    }
    @Synchronized fun recenter(){model.recenter();if(mode!=AimMode.OFF)publish(SystemClock.elapsedRealtimeNanos(),true)}
    @Synchronized override fun onSensorChanged(event: SensorEvent) {
        if(mode==AimMode.OFF||event.sensor.type!=Sensor.TYPE_GYROSCOPE)return
        val now=SystemClock.elapsedRealtimeNanos()
        if(event.values.size<3||now-event.timestamp>100_000_000L||event.timestamp>now+5_000_000L){model.recenter();publish(now,true,"Waiting for fresh motion readings");return}
        lastArrival=now;samples++
        val calibrated=model.calibrated
        val delta=model.sample(event.values[0],event.values[1],event.values[2],event.timestamp,rotation())
        if(mode==AimMode.PLAY && model.calibrated && (delta.first!=0||delta.second!=0))send(delta.first,delta.second)
        publish(now,calibrated!=model.calibrated)
    }
    private fun publish(now: Long,force: Boolean=false,message: String?=null) {
        if(!force&&now-lastPublished<50_000_000L)return
        lastPublished=now
        mutable.value=AimStatus(sensor!=null,mode,model.calibrated,model.previewX,model.previewY,message?:when {
            !model.calibrated->"Hold still to calibrate the gyroscope"
            mode==AimMode.PREVIEW->"Preview only · no PC input"
            else->"Gyro aiming active"
        },samples)
    }
    private fun stop(){mode=AimMode.OFF;manager.unregisterListener(this);handler?.removeCallbacks(watchdog);model.recenter();mutable.value=AimStatus(sensor!=null)}
    @Synchronized fun close(){stop();closed=true;thread?.quitSafely();thread=null;handler=null}
    override fun onAccuracyChanged(sensor: Sensor?,accuracy: Int)=Unit
}
