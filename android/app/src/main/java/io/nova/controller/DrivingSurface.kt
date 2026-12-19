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
    var onMove: (Int,Int)->Unit={_,_->}
    var onRecenter: ()->Unit={}
    private val output=DrivingOutput({type,id,action->onKey(type,id,action)},{onPad(it)})
    private val wheel=WheelGesture()
    private val owners=mutableMapOf<Int,String>()
    private var settings=DrivingSettings()
    private var controls=DrivingControls()
    private val auxiliary=mutableMapOf<String,DrivingAction>()
    private data class CameraTouch(val pointer: Int,val originX: Float,val originY: Float,var x: Float,var y: Float,val motion: LookMotion=LookMotion(),var vx: Float=0f,var vy: Float=0f)
    private var camera: CameraTouch?=null
    private var native=false
    private var live=false
    private var gyro=false
    private var steer=0f
    private var lastSent=0L
    private var scheduled=false
    private val gasBounds=RectF();private val brakeBounds=RectF();private val handbrakeBounds=RectF();private val boostBounds=RectF();private val lookBounds=RectF()
    private val flush=Runnable{synchronized(this){scheduled=false;output.submit(frame());lastSent=SystemClock.uptimeMillis()}}
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{typeface=androidx.core.content.res.ResourcesCompat.getFont(context,R.font.inter_regular)}
    private val wheelX get()=width*.28f
    private val wheelY get()=height*.50f
    private val radius get()=min(width*.235f,height*.40f)
    private fun position(rect: RectF,left: Float,top: Float,right: Float,bottom: Float): RectF {rect.set(width*left,height*top,width*right,height*bottom);return rect}
    private fun pedal(which: String)=if(which=="gas")position(gasBounds,.82f,.16f,.95f,.88f)else position(brakeBounds,.64f,.32f,.77f,.88f)
    private fun handbrake()=position(handbrakeBounds,.50f,.76f,.62f,.96f)
    private fun boost()=position(boostBounds,.50f,.10f,.62f,.30f)
    private fun lookPad()=position(lookBounds,.50f,.36f,.62f,.69f)
    private fun frame()=DrivingFrame(steer,owners.values.any{it=="gas"},owners.values.any{it=="brake"},owners.values.any{it=="handbrake"},
        auxiliary.values.toSet()+if("boost" in owners.values)setOf(DrivingAction.BOOST)else emptySet(),camera?.vx?:0f,camera?.vy?:0f,camera!=null)
    @Synchronized fun configure(next: DrivingSettings,outputMode: String,enabled: Boolean,useGyro: Boolean,mapping: DrivingControls=controls){
        next.validate();mapping.validate();val changed=settings!=next || controls!=mapping || native!=(outputMode=="gamepad") || live!=enabled || gyro!=useGyro
        if(changed){releaseAll();settings=next;controls=mapping;native=outputMode=="gamepad";live=enabled;gyro=useGyro;output.configure(outputMode,enabled,mapping)}
    }
    @Synchronized fun setAuxiliary(owner: String,action: DrivingAction,down: Boolean){
        if(down)auxiliary[owner]=action else auxiliary.remove(owner)
        emit(true);postInvalidateOnAnimation()
    }
    private fun moveCamera(pointer: Int,x: Float,y: Float){
        val touch=camera?.takeIf{it.pointer==pointer}?:return
        if(native){
            val r=minOf(lookPad().width(),lookPad().height())*.45f
            val dx=(x-touch.originX)/r.coerceAtLeast(1f);val dy=(touch.originY-y)/r.coerceAtLeast(1f);val length=hypot(dx,dy)
            val scale=if(length<=.12f)0f else (length.coerceAtMost(1f)-.12f)/(.88f*length)
            touch.vx=(dx*scale).coerceIn(-1f,1f);touch.vy=(dy*scale).coerceIn(-1f,1f)
        }else{
            val (dx,dy)=touch.motion.drag(x-touch.x,y-touch.y,controls.cameraSensitivity)
            if(live && (dx!=0 || dy!=0))onMove(dx.coerceIn(-2000,2000),dy.coerceIn(-2000,2000))
        }
        touch.x=x;touch.y=y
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
                    boost().contains(x,y)->"boost"
                    lookPad().contains(x,y)->"look"
                    !gyro && hypot(x-wheelX,y-wheelY) in radius*.20f..radius*1.08f ->"wheel"
                    else->null
                }
                if(control!=null && (control !in setOf("wheel","look") || control !in owners.values)){
                    owners[id]=control;if(control=="wheel")wheel.grab(wheelAngle(x,y))
                    if(control=="look")camera=CameraTouch(id,x,y,x,y)
                    emit(true);requestUnbufferedDispatch(event)
                }
            }
            MotionEvent.ACTION_MOVE->{
                for(i in 0 until event.pointerCount)if(owners[event.getPointerId(i)]=="wheel"){
                    val angle=wheel.drag(wheelAngle(event.getX(i),event.getY(i)),settings.wheelRange)
                    steer=drivingAxis(angle,settings.wheelRange,settings.deadZone)
                }
                for(i in 0 until event.pointerCount)if(owners[event.getPointerId(i)]=="look"){
                    for(h in 0 until event.historySize)moveCamera(event.getPointerId(i),event.getHistoricalX(i,h),event.getHistoricalY(i,h))
                    moveCamera(event.getPointerId(i),event.getX(i),event.getY(i))
                }
                emit(false)
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{
                if(owners[id]=="look")moveCamera(id,x,y)
                when(owners.remove(id)){"wheel"->{wheel.reset();steer=0f};"look"->camera=null}
                emit(true)
                if(event.actionMasked==MotionEvent.ACTION_UP)performClick()
            }
            MotionEvent.ACTION_CANCEL->releaseAll()
        }
        postInvalidateOnAnimation();return true
    }
    @Synchronized fun releaseAll(){owners.clear();auxiliary.clear();camera=null;wheel.reset();steer=0f;removeCallbacks(flush);scheduled=false;output.release();postInvalidateOnAnimation()}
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
        drawAuxiliary(canvas,boost(),"BOOST","boost" in owners.values)
        drawAuxiliary(canvas,lookPad(),"LOOK",camera!=null)
        canvas.restoreToCount(clip)
    }
    private fun drawAuxiliary(canvas: Canvas,rect: RectF,label: String,held: Boolean){
        paint.color=(if(held)NovaPalette.ActionFill else NovaPalette.Raised).toArgb();canvas.drawRoundRect(rect,14f,14f,paint)
        paint.style=Paint.Style.STROKE;paint.strokeWidth=1.5f;paint.color=(if(held)NovaPalette.Accent else NovaPalette.Outline).toArgb();canvas.drawRoundRect(rect,14f,14f,paint);paint.style=Paint.Style.FILL
        paint.color=NovaPalette.Text.toArgb();paint.textSize=minOf(height*.048f,rect.width()*.16f)
        canvas.drawText(label,rect.centerX(),rect.centerY()-(paint.ascent()+paint.descent())/2,paint)
        if(label=="LOOK"){paint.color=NovaPalette.Muted.toArgb();paint.textSize=height*.026f;canvas.drawText(if(native)"DRAG / HOLD" else "DRAG",rect.centerX(),rect.bottom-rect.height()*.10f,paint)}
    }
}
