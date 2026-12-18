package io.nova.controller

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.withClip
import io.nova.controller.domain.*

/** Dedicated desktop utility pad; the existing gaming touchpad and Xbox surface stay unchanged. */
class DesktopTouchpadSurface(context: Context): View(context) {
    var onInput: (String,String,String,Int,Int)->Unit={_,_,_,_,_->}
    var onScroll: (Int)->Unit={}
    var sensitivity=1.5f
    private var live=false
    private var focused=true
    private val scale=resources.displayMetrics.density
    private val controls=desktopControlsProfile().layers.first().controls
    private val owners=mutableMapOf<Int,Control>()
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{typeface=androidx.core.content.res.ResourcesCompat.getFont(context,R.font.inter_regular)}
    private val gestures=DesktopGestures(8*scale,36*scale,{type,id,action,dx,dy->emit(type,id,action,dx,dy)},{if(live && focused)onScroll(it)})
    fun configure(enabled: Boolean,nextSensitivity: Float) {if(live!=enabled){releaseTouches();live=enabled};sensitivity=nextSensitivity}
    private fun emit(type: String,id: String,action: String,dx: Int=0,dy: Int=0){if((live && focused) || type=="release")onInput(type,id,action,dx,dy)}
    fun releaseTouches(){gestures.cancel();owners.forEach{(id,c)->if(c.kind=="button")emit("release","${c.id}:$id","")};owners.clear();postInvalidateOnAnimation()}
    override fun onWindowFocusChanged(hasWindowFocus: Boolean){if(focused!=hasWindowFocus)releaseTouches();focused=hasWindowFocus;super.onWindowFocusChanged(hasWindowFocus)}
    override fun onDetachedFromWindow(){releaseTouches();focused=false;super.onDetachedFromWindow()}
    override fun onAttachedToWindow(){super.onAttachedToWindow();focused=hasWindowFocus()}
    override fun onSizeChanged(w: Int,h: Int,oldw: Int,oldh: Int){releaseTouches();super.onSizeChanged(w,h,oldw,oldh)}
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if(width<=0 || height<=0)return true
        if(!focused){releaseTouches();return true}
        val index=event.actionIndex;val id=event.getPointerId(index)
        fun points(history: Int?=null)=(0 until event.pointerCount).mapNotNull{i->
            val pointer=event.getPointerId(i)
            if(owners[pointer]?.kind!="trackpad")null else DesktopContact(pointer,if(history==null)event.getX(i)else event.getHistoricalX(i,history),if(history==null)event.getY(i)else event.getHistoricalY(i,history))
        }
        when(event.actionMasked) {
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{
                if(event.actionMasked==MotionEvent.ACTION_DOWN && owners.isNotEmpty())releaseTouches()
                gestures.move(points(),sensitivity)
                val c=controls.lastOrNull{controlContains(it,event.getX(index),event.getY(index),width.toFloat(),height.toFloat())}
                if(c!=null){owners[id]=c
                    if(c.kind=="trackpad"){requestUnbufferedDispatch(event);gestures.down(DesktopContact(id,event.getX(index),event.getY(index)),event.eventTime)}
                    else{emit("press","${c.id}:$id",c.action);performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)}
                }
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE->{for(h in 0 until event.historySize)gestures.move(points(h),sensitivity);gestures.move(points(),sensitivity)}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{
                gestures.move(points(),sensitivity)
                owners.remove(id)?.let{c->if(c.kind=="trackpad")gestures.up(id,event.eventTime)else emit("release","${c.id}:$id","")}
                if(event.actionMasked==MotionEvent.ACTION_UP){parent?.requestDisallowInterceptTouchEvent(false);performClick()}
            }
            MotionEvent.ACTION_CANCEL->{releaseTouches();parent?.requestDisallowInterceptTouchEvent(false)}
        }
        postInvalidateOnAnimation();return true
    }
    override fun performClick(): Boolean {super.performClick();return true}
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w=width.toFloat();val h=height.toFloat()
        canvas.withClip(0f,0f,w,h) {
            drawColor(NovaPalette.Background.toArgb())
            controls.forEach{c->
                val held=owners.values.any{it.id==c.id};val left=c.x*w;val top=c.y*h;val right=(c.x+c.w)*w;val bottom=(c.y+c.h)*h
                paint.style=Paint.Style.FILL;paint.color=(if(held && c.kind=="button")NovaPalette.ActionFill else NovaPalette.Raised).toArgb()
                drawRoundRect(left,top,right,bottom,16*scale,16*scale,paint)
                paint.style=Paint.Style.STROKE;paint.color=NovaPalette.Outline.toArgb();paint.strokeWidth=scale
                drawRoundRect(left,top,right,bottom,16*scale,16*scale,paint)
                paint.style=Paint.Style.FILL;paint.color=NovaPalette.Muted.toArgb();paint.textAlign=Paint.Align.CENTER
                val label=if(c.kind=="trackpad")gestures.feedback else c.label
                paint.textSize=minOf(15*scale,c.h*h*.24f,c.w*w/(label.length*.65f))
                drawText(label,(left+right)/2,(top+bottom)/2-(paint.ascent()+paint.descent())/2,paint)
            }
            paint.color=NovaPalette.AccentHover.toArgb()
            gestures.contacts.forEach{drawCircle(it.x,it.y,7*scale,paint)}
        }
    }
}
