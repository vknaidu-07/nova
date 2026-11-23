package io.nova.controller

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import io.nova.controller.domain.Control
import kotlin.math.roundToInt

/** Native pointer IDs keep simultaneous presses independent from Compose recomposition. */
class ControllerSurface(context: Context): View(context) {
    var controls: List<Control> = emptyList()
        set(value) {if(field != value) {releaseTouches();field=value;invalidate()}}
    var editing=false
    var labels=true
    var selected: String?=null
    var sensitivity=1.5f
    var onInput: (String,String,String,Int,Int)->Unit = {_,_,_,_,_->}
    var onSelect: (String)->Unit = {}
    var onMove: (String,Float,Float)->Unit = {_,_,_->}
    var onDragStart: ()->Unit = {}
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private data class Touch(val control: String?,var x: Float,var y: Float)
    private val touches=mutableMapOf<Int,Touch>()
    private var editId: String?=null
    private var offsetX=0f
    private var offsetY=0f

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val checkpoint=canvas.save()
        canvas.clipRect(0,0,width,height)
        canvas.drawColor(Color.rgb(14,18,25))
        if(editing) {
            paint.color=Color.rgb(28,36,46);paint.strokeWidth=1f
            for(i in 1..19) canvas.drawLine(width*i/20f,0f,width*i/20f,height.toFloat(),paint)
            for(i in 1..9) canvas.drawLine(0f,height*i/10f,width.toFloat(),height*i/10f,paint)
        }
        paint.color=Color.rgb(23,31,43)
        canvas.drawRoundRect(width*.37f,height*.08f,width*.66f,height*.92f,24f,24f,paint)
        paint.color=Color.rgb(102,122,144);paint.textSize=height*.045f;paint.textAlign=Paint.Align.CENTER
        canvas.drawText("LOOK / TRACKPAD",width*.515f,height*.50f,paint)
        controls.forEach { c ->
            val held=touches.values.any {it.control==c.id}
            paint.color=if(held) Color.rgb(0,177,190) else Color.rgb(36,53,71);paint.alpha=(255*c.opacity).roundToInt()
            canvas.drawRoundRect(c.x*width,c.y*height,(c.x+c.w)*width,(c.y+c.h)*height,22f,22f,paint)
            paint.alpha=255
            if(c.id==selected && editing) {
                paint.color=Color.CYAN;paint.style=Paint.Style.STROKE;paint.strokeWidth=3f
                canvas.drawRoundRect(c.x*width,c.y*height,(c.x+c.w)*width,(c.y+c.h)*height,22f,22f,paint)
                paint.style=Paint.Style.FILL
            }
            if(labels || editing) {
                paint.color=Color.WHITE;paint.textSize=minOf(height*.06f,c.h*height*.30f,c.w*width/(c.label.length.coerceAtLeast(1)*.65f))
                canvas.drawText(c.label,(c.x+c.w/2)*width,(c.y+c.h/2)*height-(paint.ascent()+paint.descent())/2,paint)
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
                val c=controls.lastOrNull {x/width in it.x..(it.x+it.w) && y/height in it.y..(it.y+it.h)}
                if(editing) {
                    if(event.actionMasked==MotionEvent.ACTION_DOWN && c!=null) {onDragStart();editId=c.id;offsetX=x/width-c.x;offsetY=y/height-c.y;onSelect(c.id)}
                } else {
                    touches[id]=Touch(c?.id,x,y)
                    if(c!=null) {onInput("press","${c.id}:$id",c.action,0,0);performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)}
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
                    if(t.control==null && t.x/width in .37f.. .66f) {
                        val dx=((nx-t.x)*sensitivity).roundToInt();val dy=((ny-t.y)*sensitivity).roundToInt()
                        if(dx!=0 || dy!=0) onInput("move","","",dx,dy)
                    }
                    t.x=nx;t.y=ny
                }
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP -> {
                touches.remove(id)?.control?.let {onInput("release","$it:$id","",0,0)}
                if(event.actionMasked==MotionEvent.ACTION_UP) {editId=null;performClick()}
            }
            MotionEvent.ACTION_CANCEL -> {releaseTouches();editId=null}
        }
        invalidate();return true
    }
    fun releaseTouches() {touches.forEach {(id,t)->t.control?.let {onInput("release","$it:$id","",0,0)}};touches.clear();invalidate()}
    override fun onDetachedFromWindow() {releaseTouches();super.onDetachedFromWindow()}
    override fun performClick(): Boolean {super.performClick();return true}
}
