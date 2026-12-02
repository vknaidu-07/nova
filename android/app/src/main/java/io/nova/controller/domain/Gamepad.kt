package io.nova.controller.domain

import kotlin.math.*

/** Matches contracts/gamepad-v1.schema.json. Positive stick Y points up. */
data class GamepadState(val buttons: Int=0,val lx: Int=0,val ly: Int=0,val rx: Int=0,val ry: Int=0,val lt: Int=0,val rt: Int=0) {
    fun validate(): GamepadState {
        require(buttons>=0 && buttons and 0xF3FF.inv()==0)
        require(lx in -32768..32767 && ly in -32768..32767 && rx in -32768..32767 && ry in -32768..32767)
        require(lt in 0..255 && rt in 0..255)
        return this
    }
}

/** Independent pointer owners prevent releasing another finger's button/stick/trigger. */
class GamepadTouches {
    private data class Held(val control: String,val a: Float,val b: Float)
    private val held=mutableMapOf<Int,Held>()
    fun update(pointer: Int,control: String,a: Float=0f,b: Float=0f): GamepadState {
        require(pointer>=0 && a.isFinite() && b.isFinite())
        require(control in buttons || control in setOf("ls","rs","lt","rt"))
        // One owner per analog control, multiple owners for a button.
        if(control in setOf("ls","rs","lt","rt") && held.any {it.key!=pointer && it.value.control==control})return state()
        // Clamp radial travel after preserving direction. Clipping each component
        // first rotates an overshooting 2:1 diagonal into a 1:1 diagonal.
        held[pointer]=Held(control,a,b)
        return state()
    }
    fun release(pointer: Int): GamepadState {held.remove(pointer);return state()}
    fun reset(): GamepadState {held.clear();return GamepadState()}
    fun state(): GamepadState {
        fun analog(name: String)=held.values.firstOrNull {it.control==name}
        fun axis(value: Float)=if(value<0)(value*32768).roundToInt() else (value*32767).roundToInt()
        fun stick(name: String): Pair<Int,Int> {
            val t=analog(name)?:return 0 to 0
            val length=hypot(t.a.toDouble(),t.b.toDouble())
            if(length<=.12)return 0 to 0
            val scale=((length.coerceAtMost(1.0)-.12)/.88)/length
            return axis((t.a*scale).toFloat()) to axis((t.b*scale).toFloat())
        }
        var mask=0
        held.values.forEach {mask=mask or (buttons[it.control]?:0)}
        // Contradictory D-pad directions neutralize each axis.
        if(mask and 3==3)mask=mask and 3.inv()
        if(mask and 12==12)mask=mask and 12.inv()
        val left=stick("ls");val right=stick("rs")
        return GamepadState(mask,left.first,left.second,right.first,right.second,
            ((analog("lt")?.a?:0f).coerceIn(0f,1f)*255).roundToInt(),((analog("rt")?.a?:0f).coerceIn(0f,1f)*255).roundToInt())
    }
    companion object {
        val buttons=mapOf("up" to 1,"down" to 2,"left" to 4,"right" to 8,"menu" to 16,"view" to 32,"l3" to 64,"r3" to 128,
            "lb" to 256,"rb" to 512,"a" to 4096,"b" to 8192,"x" to 16384,"y" to 32768)
    }
}
