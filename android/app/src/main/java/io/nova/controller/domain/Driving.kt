package io.nova.controller.domain

import kotlin.math.*

data class DrivingSettings(val wheelRange: Float=135f,val tiltRange: Float=30f,val deadZone: Float=.025f) {
    fun validate(): DrivingSettings {
        require(wheelRange.isFinite() && wheelRange in 60f..270f)
        require(tiltRange.isFinite() && tiltRange in 10f..60f)
        require(deadZone.isFinite() && deadZone in 0f.. .15f)
        return this
    }
}

data class DrivingFrame(val steer: Float=0f,val gas: Boolean=false,val brake: Boolean=false,val handbrake: Boolean=false) {
    fun gamepad(): GamepadState {
        require(steer.isFinite() && steer in -1f..1f)
        val axis=if(steer<0)(steer*32768).roundToInt() else (steer*32767).roundToInt()
        return GamepadState(buttons=if(handbrake)256 else 0,lx=axis,lt=if(brake)255 else 0,rt=if(gas)255 else 0)
    }
}

/** Touch wheel angles unwrap across north/south. A new grip never changes the angle. */
class WheelGesture {
    var degrees=0f;private set
    private var previous: Float?=null
    fun grab(angle: Float) {require(angle.isFinite());previous=angle}
    fun drag(angle: Float,range: Float): Float {
        require(angle.isFinite() && range.isFinite() && range>0)
        val old=previous ?: return degrees
        var delta=(angle-old)%360f
        if(delta>180)delta-=360f else if(delta< -180)delta+=360f
        previous=angle;degrees=(degrees+delta).coerceIn(-range,range)
        return degrees
    }
    fun reset(){degrees=0f;previous=null}
}

fun drivingAxis(degrees: Float,range: Float,deadZone: Float): Float {
    require(degrees.isFinite() && range.isFinite() && range>0 && deadZone.isFinite() && deadZone in 0f.. .15f)
    val value=(degrees/range).coerceIn(-1f,1f)
    return if(abs(value)<=deadZone)0f else sign(value)*(abs(value)-deadZone)/(1f-deadZone)
}

/** No protocol changes: the add-on owns its own keyboard IDs or a standard pad snapshot. */
class DrivingOutput(
    private val key: (String,String,String)->Unit,
    private val pad: (GamepadState)->Unit,
) {
    private var output="keyboardMouse"
    private var enabled=false
    private var lastPad=GamepadState()
    private val held=mutableMapOf<String,String>()
    private var direction=0
    @Synchronized fun configure(next: String,live: Boolean) {
        require(next=="keyboardMouse" || next=="gamepad")
        if(output!=next || enabled!=live){release();output=next;enabled=live}
    }
    @Synchronized fun submit(frame: DrivingFrame) {
        frame.gamepad() // Validate even preview frames.
        if(!enabled)return
        if(output=="gamepad") {
            val state=frame.gamepad();if(state!=lastPad){lastPad=state;pad(state)}
            return
        }
        direction=when {
            frame.steer<=-.05f -> -1
            frame.steer>=.05f -> 1
            direction<0 && frame.steer<-.02f -> -1
            direction>0 && frame.steer>.02f -> 1
            else -> 0
        }
        val desired=buildMap {
            if(direction<0)put("drive-left","key:65")
            if(direction>0)put("drive-right","key:68")
            if(frame.gas)put("drive-gas","key:87")
            if(frame.brake)put("drive-brake","key:83")
            if(frame.handbrake)put("drive-handbrake","key:32")
        }
        held.keys.toList().filter {it !in desired}.forEach {id->key("release",id,"");held.remove(id)}
        desired.forEach {(id,action)->if(id !in held){held[id]=action;key("press",id,action)}}
    }
    @Synchronized fun release() {
        held.keys.toList().forEach {key("release",it,"")};held.clear();direction=0
        if(lastPad!=GamepadState()){lastPad=GamepadState();pad(lastPad)}
    }
}

/** Independent driving pose filter; the existing gyro steering/aiming models are untouched. */
class DrivingPose {
    var calibrated=false;private set
    var angle=0f;private set
    private val reference=DoubleArray(4)
    private val sum=DoubleArray(4)
    private val anchor=DoubleArray(4)
    private var start=0L;private var previous=0L;private var count=0
    fun reset(){calibrated=false;angle=0f;start=0;previous=0;count=0;sum.fill(0.0)}
    fun sample(q: FloatArray,at: Long): Boolean {
        if(q.size<4 || at<=0){reset();return false}
        for(i in 0..3)if(!q[i].isFinite()){reset();return false}
        val norm=sqrt((0..3).sumOf {q[it].toDouble()*q[it]})
        if(norm<.1 || norm>10){reset();return false}
        if(previous!=0L && (at<=previous || at-previous>250_000_000L))reset()
        val dt=if(previous==0L)0.0 else (at-previous).coerceAtMost(50_000_000L)/1e9
        previous=at
        val w=q[0]/norm;val x=q[1]/norm;val y=q[2]/norm;val z=q[3]/norm
        if(!calibrated){
            if(count==0 || abs(anchor[0]*w+anchor[1]*x+anchor[2]*y+anchor[3]*z)<cos(3*PI/180)){
                anchor[0]=w;anchor[1]=x;anchor[2]=y;anchor[3]=z;sum.fill(0.0);count=0;start=at
            }
            val polarity=if(anchor[0]*w+anchor[1]*x+anchor[2]*y+anchor[3]*z<0)-1 else 1
            sum[0]+=w*polarity;sum[1]+=x*polarity;sum[2]+=y*polarity;sum[3]+=z*polarity;count++
            if(at-start>=180_000_000L && count>=8){val length=sqrt(sum.sumOf {it*it});for(i in 0..3)reference[i]=sum[i]/length;calibrated=true}
            return calibrated
        }
        val rw=reference[0]*w+reference[1]*x+reference[2]*y+reference[3]*z
        val rz=reference[0]*z-reference[1]*y+reference[2]*x-reference[3]*w
        if(rw*rw+rz*rz<.001){reset();return false}
        var degrees=-2*atan2(rz,rw)*180/PI
        while(degrees>180)degrees-=360;while(degrees< -180)degrees+=360
        // 4ms time constant rejects sensor noise without the old 12-degree activation step.
        val alpha=dt/(.004+dt);angle+=((degrees-angle)*alpha).toFloat()
        return true
    }
}
