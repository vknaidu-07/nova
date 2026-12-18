package io.nova.controller

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.*
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.withRotation
import io.nova.controller.domain.*
import kotlin.math.*

/** Own multi-touch/sensor state; never changes the existing Xbox surface. */
class DrivingSurface(context: Context): View(context) {
    var onKey: (String,String,String)->Unit={_,_,_->}
    var onPad: (GamepadState)->Unit={}
    var onRecenter: ()->Unit={}
    private val output=DrivingOutput({type,id,action->onKey(type,id,action)},{onPad(it)})
    private val wheel=WheelGesture()
    private val owners=mutableMapOf<Int,String>()
    private var settings=DrivingSettings()
    private var native=false
    private var live=false
    private var gyro=false
    private var steer=0f
    private var lastSent=0L
    private var scheduled=false
    private val flush=Runnable{synchronized(this){scheduled=false;output.submit(frame());lastSent=SystemClock.uptimeMillis()}}
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{typeface=androidx.core.content.res.ResourcesCompat.getFont(context,R.font.inter_regular)}
    private val wheelX get()=width*.28f
    private val wheelY get()=height*.50f
    private val radius get()=min(width*.235f,height*.40f)
    private fun pedal(which: String)=if(which=="gas")RectF(width*.82f,height*.16f,width*.95f,height*.88f) else RectF(width*.64f,height*.32f,width*.77f,height*.88f)
    private fun handbrake()=RectF(width*.50f,height*.76f,width*.62f,height*.96f)
    private fun frame()=DrivingFrame(steer,owners.values.any{it=="gas"},owners.values.any{it=="brake"},owners.values.any{it=="handbrake"})
    @Synchronized fun configure(next: DrivingSettings,outputMode: String,enabled: Boolean,useGyro: Boolean){
        next.validate();val changed=settings!=next || native!=(outputMode=="gamepad") || live!=enabled || gyro!=useGyro
        if(changed){releaseAll();settings=next;native=outputMode=="gamepad";live=enabled;gyro=useGyro;output.configure(outputMode,enabled)}
    }
    @Synchronized fun gyroAngle(degrees: Float?){
        if(!gyro)return
        if(degrees==null){releaseAll();return}
        steer=drivingAxis(degrees,settings.tiltRange,settings.deadZone);emit(false);postInvalidateOnAnimation()
    }
    private fun emit(immediate: Boolean){
        if(!live)return
        val now=SystemClock.uptimeMillis()
        if(native && !immediate && now-lastSent<10){if(!scheduled){scheduled=true;postDelayed(flush,10-(now-lastSent))};return}
        removeCallbacks(flush);scheduled=false;output.submit(frame());lastSent=now
    }
    private fun wheelAngle(x: Float,y: Float)=(atan2(y-wheelY,x-wheelX)*180/PI).toFloat()
    @Synchronized override fun onTouchEvent(event: MotionEvent): Boolean {
        if(width==0 || height==0)return true
        val index=event.actionIndex;val id=event.getPointerId(index);val x=event.getX(index);val y=event.getY(index)
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{
                if(event.actionMasked==MotionEvent.ACTION_DOWN && owners.isNotEmpty())releaseAll()
                val control=when{
                    pedal("gas").contains(x,y)->"gas"
                    pedal("brake").contains(x,y)->"brake"
                    handbrake().contains(x,y)->"handbrake"
                    !gyro && hypot(x-wheelX,y-wheelY) in radius*.20f..radius*1.08f ->"wheel"
                    else->null
                }
                if(control!=null && (control!="wheel" || "wheel" !in owners.values)){
                    owners[id]=control;if(control=="wheel")wheel.grab(wheelAngle(x,y))
                    emit(true);requestUnbufferedDispatch(event)
                }
            }
            MotionEvent.ACTION_MOVE->{
                for(i in 0 until event.pointerCount)if(owners[event.getPointerId(i)]=="wheel"){
                    val angle=wheel.drag(wheelAngle(event.getX(i),event.getY(i)),settings.wheelRange)
                    steer=drivingAxis(angle,settings.wheelRange,settings.deadZone)
                }
                emit(false)
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{
                if(owners.remove(id)=="wheel"){wheel.reset();steer=0f};emit(true)
                if(event.actionMasked==MotionEvent.ACTION_UP)performClick()
            }
            MotionEvent.ACTION_CANCEL->releaseAll()
        }
        postInvalidateOnAnimation();return true
    }
    @Synchronized fun releaseAll(){owners.clear();wheel.reset();steer=0f;removeCallbacks(flush);scheduled=false;output.release();postInvalidateOnAnimation()}
    @Synchronized fun pauseInput(){live=false;releaseAll();output.configure(if(native)"gamepad" else "keyboardMouse",false)}
    override fun onWindowFocusChanged(hasWindowFocus: Boolean){if(!hasWindowFocus){pauseInput();onRecenter()};super.onWindowFocusChanged(hasWindowFocus)}
    override fun onSizeChanged(w: Int,h: Int,oldw: Int,oldh: Int){if(oldw>0 || oldh>0){releaseAll();onRecenter()};super.onSizeChanged(w,h,oldw,oldh)}
    override fun onDetachedFromWindow(){pauseInput();super.onDetachedFromWindow()}
    override fun performClick(): Boolean {super.performClick();return true}
    @Synchronized override fun onDraw(canvas: Canvas){
        super.onDraw(canvas);val clip=canvas.save();canvas.clipRect(0,0,width,height);canvas.drawColor(NovaPalette.Background.toArgb())
        val r=radius;val cx=wheelX;val cy=wheelY
        fun stroke(color: Int,width: Float){paint.color=color;paint.style=Paint.Style.STROKE;paint.strokeWidth=width;paint.strokeCap=Paint.Cap.ROUND}
        paint.style=Paint.Style.FILL;paint.color=NovaPalette.Surface.toArgb();canvas.drawCircle(cx,cy,r*1.08f,paint)
        stroke(NovaPalette.Border.toArgb(),r*.14f);canvas.drawCircle(cx,cy,r*.92f,paint)
        stroke(NovaPalette.Raised.toArgb(),r*.10f);canvas.drawCircle(cx,cy,r*.91f,paint)
        stroke(NovaPalette.Outline.toArgb(),1.5f);canvas.drawCircle(cx,cy,r,paint)
        val rotation=if(gyro)steer*settings.wheelRange else wheel.degrees
        canvas.withRotation(rotation,cx,cy){
        stroke(NovaPalette.Outline.toArgb(),r*.095f)
        canvas.drawLine(cx-r*.82f,cy,cx-r*.20f,cy+r*.05f,paint);canvas.drawLine(cx+r*.20f,cy+r*.05f,cx+r*.82f,cy,paint);canvas.drawLine(cx,cy+r*.18f,cx,cy+r*.82f,paint)
        stroke(NovaPalette.Accent.toArgb(),r*.035f);canvas.drawLine(cx,cy-r*.99f,cx,cy-r*.84f,paint)
        paint.style=Paint.Style.FILL;paint.color=NovaPalette.Raised.toArgb();canvas.drawCircle(cx,cy,r*.29f,paint)
        stroke(NovaPalette.Accent.toArgb(),2f);canvas.drawCircle(cx,cy,r*.29f,paint)
        paint.style=Paint.Style.FILL;paint.color=NovaPalette.Text.toArgb();paint.textAlign=Paint.Align.CENTER;paint.textSize=r*.14f
        canvas.drawText("NOVA",cx,cy-(paint.ascent()+paint.descent())/2,paint)
        }
        paint.color=NovaPalette.Muted.toArgb();paint.textSize=min(height*.055f,36f)
        canvas.drawText(if(gyro)"TILT TO STEER" else "DRAG THE RIM",cx,cy+r*1.22f,paint)
        for(control in listOf("brake","gas")){
            val rect=pedal(control);val held=control in owners.values
            paint.style=Paint.Style.FILL;paint.color=(if(held)NovaPalette.ActionFill else NovaPalette.Surface).toArgb();canvas.drawRoundRect(rect,18f,18f,paint)
            stroke((if(held)NovaPalette.AccentHover else NovaPalette.Outline).toArgb(),if(held)3f else 1.5f);canvas.drawRoundRect(rect,18f,18f,paint)
            for(i in 1..5){val yy=rect.top+rect.height()*i/7;canvas.drawLine(rect.left+rect.width()*.22f,yy,rect.right-rect.width()*.22f,yy,paint)}
            paint.style=Paint.Style.FILL;paint.color=NovaPalette.Text.toArgb();paint.textSize=min(height*.052f,rect.width()*.2f)
            canvas.drawText(if(control=="gas")"GAS" else "BRAKE",rect.centerX(),rect.bottom-rect.height()*.08f,paint)
        }
        val hb=handbrake();paint.style=Paint.Style.FILL;paint.color=(if("handbrake" in owners.values)NovaPalette.ActionFill else NovaPalette.Raised).toArgb();canvas.drawRoundRect(hb,14f,14f,paint)
        paint.color=NovaPalette.Muted.toArgb();paint.textSize=height*.055f
        val handbrakeWidth=paint.measureText("HANDBRAKE");val allowed=hb.width()*.82f
        if(handbrakeWidth>allowed)paint.textSize*=allowed/handbrakeWidth
        canvas.drawText("HANDBRAKE",hb.centerX(),hb.centerY()-(paint.ascent()+paint.descent())/2,paint)
        canvas.restoreToCount(clip)
    }
}
