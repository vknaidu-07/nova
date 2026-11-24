package io.nova.controller

import android.content.Context
import android.graphics.Canvas
import androidx.compose.ui.graphics.toArgb
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import io.nova.controller.domain.*
import kotlin.math.*
import kotlin.math.roundToInt

/** Native pointer IDs keep simultaneous presses independent from Compose recomposition. */
class ControllerSurface(context: Context): View(context) {
    var controls: List<Control> = emptyList()
        set(value) {if(field != value) {releaseTouches();field=value;invalidate()}}
    var editing=false
        set(value) {if(field!=value)releaseTouches();field=value}
    var labels=true
    var selected: String?=null
    var sensitivity=1.5f
    var onInput: (String,String,String,Int,Int)->Unit = {_,_,_,_,_->}
    var onSelect: (String)->Unit = {}
    var onMove: (String,Float,Float)->Unit = {_,_,_->}
    var onDragStart: ()->Unit = {}
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {typeface=androidx.core.content.res.ResourcesCompat.getFont(context,R.font.inter_regular)}
    private data class Touch(val control: String?,var x: Float,var y: Float,var vx: Float=0f,var vy: Float=0f,val actions: MutableSet<String> = mutableSetOf())
    private val touches=mutableMapOf<Int,Touch>()
    private var editId: String?=null
    private var offsetX=0f
    private var offsetY=0f
    private var tickerRunning=false
    private val ticker=object: Runnable {
        override fun run() {
            if(!tickerRunning)return
            touches.values.forEach {t->
                if(controls.firstOrNull {it.id==t.control}?.kind=="lookStick") {
                    val dx=(t.vx*18*sensitivity).roundToInt();val dy=(t.vy*18*sensitivity).roundToInt()
                    if(dx!=0 || dy!=0)onInput("move","","",dx,dy)
                }
            }
            if(touches.values.any {t->controls.firstOrNull {it.id==t.control}?.kind=="lookStick"}) {invalidate();postDelayed(this,16)} else tickerRunning=false
        }
    }
    private fun updateStick(t: Touch,c: Control,pointer: Int,x: Float,y: Float) {
        val r=controlRadius(c,width.toFloat(),height.toFloat()).coerceAtLeast(1f)
        val vector=stickVector((x-(c.x+c.w/2)*width)/r,(y-(c.y+c.h/2)*height)/r)
        t.vx=vector.first;t.vy=vector.second
        if(c.kind=="moveStick") {
            val next=movementKeys(t.vx,t.vy)
            (t.actions-next).forEach {onInput("release","${c.id}:$pointer:$it","",0,0)}
            (next-t.actions).forEach {onInput("press","${c.id}:$pointer:$it",it,0,0)}
            t.actions.clear();t.actions.addAll(next)
        }
    }
    private fun release(pointer: Int,t: Touch) {
        t.actions.forEach {onInput("release","${t.control}:$pointer:$it","",0,0)}
        val c=controls.firstOrNull {it.id==t.control}
        if(c?.kind=="button")onInput("release","${c.id}:$pointer","",0,0)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val checkpoint=canvas.save()
        canvas.clipRect(0,0,width,height)
        canvas.drawColor(NovaPalette.Background.toArgb())
        if(editing) {
            paint.color=NovaPalette.Raised.toArgb();paint.strokeWidth=1f
            for(i in 1..19) canvas.drawLine(width*i/20f,0f,width*i/20f,height.toFloat(),paint)
            for(i in 1..9) canvas.drawLine(0f,height*i/10f,width.toFloat(),height*i/10f,paint)
        }
        val explicitPad=controls.any {it.kind!="button"}
        if(!explicitPad) {
            paint.color=NovaPalette.Surface.toArgb()
            canvas.drawRoundRect(width*.37f,height*.08f,width*.66f,height*.92f,24f,24f,paint)
            paint.color=NovaPalette.Muted.toArgb();paint.textSize=height*.045f;paint.textAlign=Paint.Align.CENTER
            canvas.drawText("LOOK / TRACKPAD",width*.515f,height*.50f,paint)
        }
        controls.forEach { c ->
            val held=touches.values.firstOrNull {it.control==c.id}
            val cx=(c.x+c.w/2)*width;val cy=(c.y+c.h/2)*height
            val radius=controlRadius(c,width.toFloat(),height.toFloat())
            paint.color=if(held!=null) NovaPalette.ActionFill.toArgb() else NovaPalette.Raised.toArgb()
            paint.alpha=(255*c.opacity).roundToInt()
            fun outline() {
                if(c.shape=="circle")canvas.drawCircle(cx,cy,radius,paint)
                else canvas.drawRoundRect(c.x*width,c.y*height,(c.x+c.w)*width,(c.y+c.h)*height,22f,22f,paint)
            }
            outline();paint.alpha=255
            paint.color=if(c.id==selected && editing) NovaPalette.AccentHover.toArgb() else NovaPalette.Outline.toArgb()
            paint.style=Paint.Style.STROKE;paint.strokeWidth=if(c.id==selected && editing)3f else 2f;outline();paint.style=Paint.Style.FILL
            if(c.kind=="moveStick" || c.kind=="lookStick") {
                paint.color=NovaPalette.StickCap.toArgb()
                canvas.drawCircle(cx+(held?.vx ?: 0f)*radius*.42f,cy+(held?.vy ?: 0f)*radius*.42f,radius*.50f,paint)
            }
            if(labels || editing) {
                paint.color=NovaPalette.Text.toArgb()
                val visualWidth=if(c.shape=="circle")radius*2 else c.w*width
                paint.textSize=minOf(height*.065f,c.h*height*.30f,visualWidth/(c.label.length.coerceAtLeast(1)*.65f));paint.textAlign=Paint.Align.CENTER
                canvas.drawText(c.label,cx,cy-(paint.ascent()+paint.descent())/2,paint)
            }
        }
        canvas.restoreToCount(checkpoint)
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if(width==0 || height==0) return true
        val index=event.actionIndex; val id=event.getPointerId(index)
        val x=event.getX(index);val y=event.getY(index)
        when(event.actionMasked) {
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN -> {
                val c=controls.lastOrNull {controlContains(it,x,y,width.toFloat(),height.toFloat())}
                if(editing) {
                    if(event.actionMasked==MotionEvent.ACTION_DOWN && c!=null) {onDragStart();editId=c.id;offsetX=x/width-c.x;offsetY=y/height-c.y;onSelect(c.id)}
                } else {
                    touches[id]=Touch(c?.id,x,y)
                    if(c?.kind=="button") {onInput("press","${c.id}:$id",c.action,0,0);performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)}
                    if(c?.kind in setOf("moveStick","lookStick"))updateStick(touches.getValue(id),c!!,id,x,y)
                    if(c?.kind=="lookStick" && !tickerRunning) {tickerRunning=true;post(ticker)}
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if(editing) {
                    editId?.let { target -> controls.firstOrNull {it.id==target}?.let { c ->
                        val nx=((event.getX(0)/width-offsetX)*40).roundToInt()/40f
                        val ny=((event.getY(0)/height-offsetY)*20).roundToInt()/20f
                        onMove(target,nx.coerceIn(0f,1-c.w),ny.coerceIn(0f,1-c.h))
                    }}
                } else for(i in 0 until event.pointerCount) {
                    val pointer=event.getPointerId(i);val t=touches[pointer] ?: continue
                    val nx=event.getX(i);val ny=event.getY(i)
                    val c=controls.firstOrNull {it.id==t.control}
                    if(c?.kind in setOf("moveStick","lookStick"))updateStick(t,c!!,pointer,nx,ny)
                    if(c?.kind=="trackpad" || (c==null && controls.none {it.kind!="button"} && t.x/width in .37f.. .66f)) {
                        val dx=((nx-t.x)*sensitivity).roundToInt();val dy=((ny-t.y)*sensitivity).roundToInt()
                        if(dx!=0 || dy!=0) onInput("move","","",dx,dy)
                    }
                    t.x=nx;t.y=ny
                }
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP -> {
                touches.remove(id)?.let {release(id,it)}
                if(event.actionMasked==MotionEvent.ACTION_UP) {editId=null;performClick()}
            }
            MotionEvent.ACTION_CANCEL -> {releaseTouches();editId=null}
        }
        invalidate();return true
    }
    fun releaseTouches() {touches.forEach {(id,t)->release(id,t)};touches.clear();tickerRunning=false;removeCallbacks(ticker);invalidate()}
    override fun onDetachedFromWindow() {releaseTouches();super.onDetachedFromWindow()}
    override fun performClick(): Boolean {super.performClick();return true}
}
