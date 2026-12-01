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
    /** Opt-in timing observer; null in normal use. Captures no coordinates or bindings. */
    internal var sampleObserver: InputSampleObserver?=null
    internal var unbufferedInput=true
    var controls: List<Control> = emptyList()
        set(value) {if(field != value) {releaseTouches();field=value;invalidate()}}
    var editing=false
        set(value) {if(field!=value){releaseTouches();alignmentLines=emptyList()};field=value}
    var editorOptions=EditorOptions()
    private var alignmentLines: List<AlignmentGuide> = emptyList()
    var labels=true
    var selected: String?=null
    var sensitivity=1.5f
    var onInput: (String,String,String,Int,Int)->Unit = {_,_,_,_,_->}
    var onSelect: (String)->Unit = {}
    var onMove: (String,Float,Float)->Unit = {_,_,_->}
    var onDragStart: ()->Unit = {}
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {typeface=androidx.core.content.res.ResourcesCompat.getFont(context,R.font.inter_regular)}
    private data class Touch(val control: String?,var x: Float,var y: Float,var vx: Float=0f,var vy: Float=0f,val actions: MutableSet<String> = mutableSetOf(),val motion: LookMotion=LookMotion(),var lookAt: Long=System.nanoTime())
    private val touches=mutableMapOf<Int,Touch>()
    private var editId: String?=null
    private var offsetX=0f
    private var offsetY=0f
    private var tickerRunning=false
    private val ticker=object: Runnable {
        override fun run() {
            if(!tickerRunning)return
            val now=System.nanoTime()
            touches.values.forEach {t->
                if(controls.firstOrNull {it.id==t.control}?.kind=="lookStick") {
                    val (dx,dy)=t.motion.stick(t.vx,t.vy,sensitivity,now-t.lookAt);t.lookAt=now
                    if(dx!=0 || dy!=0)onInput("move","","",dx,dy)
                }
            }
            if(touches.values.any {t->controls.firstOrNull {it.id==t.control}?.kind=="lookStick"}) {invalidate();postOnAnimation(this)} else tickerRunning=false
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
    private fun moveTrackpad(t: Touch,c: Control?,x: Float,y: Float) {
        if(c?.kind=="trackpad" || (c==null && controls.none {it.kind!="button"} && t.x/width in .37f.. .66f)) {
            val (dx,dy)=t.motion.drag(x-t.x,y-t.y,sensitivity)
            if(dx!=0 || dy!=0)onInput("move","","",dx,dy)
        }
        t.x=x;t.y=y
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val checkpoint=canvas.save()
        canvas.clipRect(0,0,width,height)
        canvas.drawColor(NovaPalette.Background.toArgb())
        if(editing) {
            paint.color=NovaPalette.Raised.toArgb();paint.strokeWidth=1f
            for(i in 1 until editorOptions.grid.columns)canvas.drawLine(width*i/editorOptions.grid.columns.toFloat(),0f,width*i/editorOptions.grid.columns.toFloat(),height.toFloat(),paint)
            for(i in 1 until editorOptions.grid.rows)canvas.drawLine(0f,height*i/editorOptions.grid.rows.toFloat(),width.toFloat(),height*i/editorOptions.grid.rows.toFloat(),paint)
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
        if(editing) {
            paint.color=NovaPalette.Connected.toArgb();paint.strokeWidth=resources.displayMetrics.density
            alignmentLines.forEach {guide->
                if(guide.vertical)canvas.drawLine(guide.position*width,0f,guide.position*width,height.toFloat(),paint)
                else canvas.drawLine(0f,guide.position*height,width.toFloat(),guide.position*height,paint)
            }
        }
        canvas.restoreToCount(checkpoint)
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if(width==0 || height==0) return true
        if(event.actionMasked==MotionEvent.ACTION_MOVE)sampleObserver?.let {observer->
            val received=android.os.SystemClock.uptimeMillis()
            for(h in 0 until event.historySize)observer.sample(event.getHistoricalEventTime(h),received,true)
            observer.sample(event.eventTime,received,false)
        }
        val index=event.actionIndex; val id=event.getPointerId(index)
        val x=event.getX(index);val y=event.getY(index)
        when(event.actionMasked) {
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN -> {
                val c=controls.lastOrNull {controlContains(it,x,y,width.toFloat(),height.toFloat())}
                if(editing) {
                    if(event.actionMasked==MotionEvent.ACTION_DOWN && c!=null) {onDragStart();editId=c.id;offsetX=x/width-c.x;offsetY=y/height-c.y;onSelect(c.id)}
                } else {
                    if(unbufferedInput && (c?.kind=="lookStick" || c?.kind=="trackpad" || (c==null && controls.none {it.kind!="button"} && x/width in .37f.. .66f)))requestUnbufferedDispatch(event)
                    touches[id]=Touch(c?.id,x,y)
                    if(c?.kind=="button") {onInput("press","${c.id}:$id",c.action,0,0);performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)}
                    if(c?.kind in setOf("moveStick","lookStick"))updateStick(touches.getValue(id),c!!,id,x,y)
                    if(c?.kind=="lookStick" && !tickerRunning) {tickerRunning=true;postOnAnimation(ticker)}
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if(editing) {
                    editId?.let { target -> controls.firstOrNull {it.id==target}?.let { c ->
                        val threshold=6*resources.displayMetrics.density
                        val placement=placeControl(c,event.getX(0)/width-offsetX,event.getY(0)/height-offsetY,controls,editorOptions,(threshold/width).coerceAtMost(.1f),(threshold/height).coerceAtMost(.1f))
                        alignmentLines=placement.guides
                        if(c.x!=placement.x || c.y!=placement.y)onMove(target,placement.x,placement.y)
                    }}
                } else for(i in 0 until event.pointerCount) {
                    val pointer=event.getPointerId(i);val t=touches[pointer] ?: continue
                    val nx=event.getX(i);val ny=event.getY(i)
                    val c=controls.firstOrNull {it.id==t.control}
                    if(c?.kind in setOf("moveStick","lookStick"))updateStick(t,c!!,pointer,nx,ny)
                    // Absolute samples may reverse direction inside a batch. Retain that path
                    // instead of reducing the whole batch to its final endpoint.
                    for(h in 0 until event.historySize)moveTrackpad(t,c,event.getHistoricalX(i,h),event.getHistoricalY(i,h))
                    moveTrackpad(t,c,nx,ny)
                }
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP -> {
                touches.remove(id)?.let {
                    if(!editing)moveTrackpad(it,controls.firstOrNull {c->c.id==it.control},x,y)
                    release(id,it)
                }
                if(touches.values.none {t->controls.firstOrNull {it.id==t.control}?.kind=="lookStick"}) {tickerRunning=false;removeCallbacks(ticker)}
                if(event.actionMasked==MotionEvent.ACTION_UP) {editId=null;alignmentLines=emptyList();performClick()}
            }
            MotionEvent.ACTION_CANCEL -> {releaseTouches();editId=null;alignmentLines=emptyList()}
        }
        invalidate();return true
    }
    fun releaseTouches() {touches.forEach {(id,t)->release(id,t)};touches.clear();tickerRunning=false;removeCallbacks(ticker);invalidate()}
    override fun onWindowFocusChanged(hasWindowFocus: Boolean){if(!hasWindowFocus)releaseTouches();super.onWindowFocusChanged(hasWindowFocus)}
    override fun onDetachedFromWindow() {releaseTouches();super.onDetachedFromWindow()}
    override fun performClick(): Boolean {super.performClick();return true}
}

internal fun interface InputSampleObserver {
    fun sample(eventUptimeMillis: Long,receivedUptimeMillis: Long,historical: Boolean)
}
