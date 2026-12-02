package io.nova.controller

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.nova.controller.domain.*
import kotlin.math.*

/** Generic native pad, independent of existing keyboard/mouse layout v1. */
@Composable fun GamepadScreen(live: Boolean,onState: (GamepadState)->Unit,onBack: ()->Unit,onStop: ()->Unit,status: String="Enable input on PC") {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(16.dp)) {
            TextButton(onClick=onBack,modifier=Modifier.heightIn(min=48.dp)){Text("Layouts")}
            Text(if(live)"Xbox-compatible gamepad · live" else "Xbox pad · $status",Modifier.weight(1f).padding(top=16.dp),style=MaterialTheme.typography.labelMedium,color=NovaPalette.Muted)
            TextButton(onClick=onStop,modifier=Modifier.heightIn(min=48.dp)){Text("STOP",color=NovaPalette.Danger)}
        }
        AndroidView(factory={GamepadSurface(it).apply {contentDescription="Native gamepad controls"}},update={view->view.onState=onState;view.live=live},modifier=Modifier.weight(1f).fillMaxWidth())
    }
}

class GamepadSurface(context: Context): View(context) {
    var onState: (GamepadState)->Unit={}
    var live=false
        set(value){if(field!=value){releaseAll();field=value}}
    private data class PadControl(val id: String,val label: String,val x: Float,val y: Float,val w: Float,val h: Float,val kind: String="button")
    private data class PadTouch(val control: PadControl,val originX: Float,val originY: Float,var x: Float,var y: Float)
    private val controls=listOf(
        PadControl("lt","LT",.01f,.03f,.09f,.58f,"trigger"),PadControl("rt","RT",.90f,.03f,.09f,.58f,"trigger"),
        PadControl("lb","LB",.12f,.03f,.15f,.16f),PadControl("rb","RB",.73f,.03f,.15f,.16f),
        PadControl("view","VIEW",.40f,.05f,.09f,.14f),PadControl("menu","MENU",.51f,.05f,.09f,.14f),
        PadControl("up","↑",.21f,.23f,.08f,.14f),PadControl("down","↓",.21f,.51f,.08f,.14f),
        PadControl("left","←",.13f,.37f,.08f,.14f),PadControl("right","→",.29f,.37f,.08f,.14f),
        PadControl("y","Y",.73f,.23f,.08f,.14f),PadControl("a","A",.73f,.51f,.08f,.14f),
        PadControl("x","X",.65f,.37f,.08f,.14f),PadControl("b","B",.81f,.37f,.08f,.14f),
        PadControl("ls","L",.31f,.51f,.20f,.45f,"stick"),PadControl("rs","R",.53f,.51f,.20f,.45f,"stick"),
        PadControl("l3","L3",.12f,.80f,.12f,.17f),PadControl("r3","R3",.77f,.80f,.12f,.17f))
    private val touches=GamepadTouches()
    private val pointers=mutableMapOf<Int,PadTouch>()
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {typeface=androidx.core.content.res.ResourcesCompat.getFont(context,R.font.inter_regular)}
    private var submitted=GamepadState()
    private var pending=GamepadState()
    private var scheduled=false
    private var lastSent=0L
    private val flush=Runnable {scheduled=false;emit(pending,true)}
    private fun emit(state: GamepadState,immediate: Boolean=false) {
        pending=state
        if(state==submitted)return
        val now=android.os.SystemClock.uptimeMillis()
        if(!immediate && now-lastSent<10){if(!scheduled){scheduled=true;postDelayed(flush,10-(now-lastSent))};return}
        removeCallbacks(flush);scheduled=false;submitted=state;lastSent=now
        if(live)onState(state)
    }
    private fun update(pointer: Int,t: PadTouch,x: Float,y: Float) {
        t.x=x;t.y=y
        val c=t.control
        val r=min(c.w*width,c.h*height)/2
        // R starts neutral wherever the thumb lands. Its cap tracks that thumb
        // directly within the ring; no easing or moving origin during a hold.
        val travel=if(c.id=="rs")r*.62f else r
        when(c.kind){
            "stick"->touches.update(pointer,c.id,(x-t.originX)/travel,-(y-t.originY)/travel)
            "trigger"->touches.update(pointer,c.id,(1-(y/height-c.y)/c.h).coerceIn(0f,1f))
            else->touches.update(pointer,c.id)
        }
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if(width==0||height==0)return true
        val i=event.actionIndex;val id=event.getPointerId(i)
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{
                val x=event.getX(i);val y=event.getY(i)
                val c=controls.lastOrNull {
                    if(it.kind=="stick")hypot(x-(it.x+it.w/2)*width,y-(it.y+it.h/2)*height)<=min(it.w*width,it.h*height)/2
                    else x>=it.x*width && x<=(it.x+it.w)*width && y>=it.y*height && y<=(it.y+it.h)*height
                }
                if(c!=null && live && (c.kind=="button" || pointers.values.none {it.control.id==c.id})){
                    val cx=if(c.id=="rs")x else (c.x+c.w/2)*width
                    val cy=if(c.id=="rs")y else (c.y+c.h/2)*height
                    val touch=PadTouch(c,cx,cy,x,y);pointers[id]=touch
                    update(id,touch,x,y);emit(touches.state(),c.kind=="button");requestUnbufferedDispatch(event)
                }
            }
            MotionEvent.ACTION_MOVE->{
                // One absolute snapshot per event: never send fresh L with stale R.
                for(index in 0 until event.pointerCount){val pointer=event.getPointerId(index);pointers[pointer]?.let {update(pointer,it,event.getX(index),event.getY(index))}}
                emit(touches.state())
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{
                for(index in 0 until event.pointerCount){val pointer=event.getPointerId(index);if(pointer!=id)pointers[pointer]?.let {update(pointer,it,event.getX(index),event.getY(index))}}
                pointers.remove(id);emit(touches.release(id),true);if(event.actionMasked==MotionEvent.ACTION_UP)performClick()
            }
            MotionEvent.ACTION_CANCEL->releaseAll()
        }
        invalidate();return true
    }
    fun releaseAll(){pointers.clear();emit(touches.reset(),true);removeCallbacks(flush);scheduled=false;invalidate()}
    override fun onWindowFocusChanged(hasWindowFocus: Boolean){if(!hasWindowFocus)releaseAll();super.onWindowFocusChanged(hasWindowFocus)}
    override fun onDetachedFromWindow(){releaseAll();super.onDetachedFromWindow()}
    override fun onSizeChanged(w: Int,h: Int,oldw: Int,oldh: Int){if(w!=oldw || h!=oldh)releaseAll();super.onSizeChanged(w,h,oldw,oldh)}
    override fun performClick(): Boolean {super.performClick();return true}
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val checkpoint=canvas.save();canvas.clipRect(0,0,width,height)
        canvas.drawColor(NovaPalette.Background.toArgb())
        val state=touches.state()
        controls.forEach {c->
            val x=c.x*width;val y=c.y*height;val w=c.w*width;val h=c.h*height;val r=min(w,h)/2
            val held=pointers.values.firstOrNull {it.control.id==c.id}
            val active=held!=null
            val cx=if(c.id=="rs" && held!=null)held.originX else x+w/2
            val cy=if(c.id=="rs" && held!=null)held.originY else y+h/2
            paint.style=Paint.Style.FILL;paint.color=(if(active)NovaPalette.ActionFill else NovaPalette.Raised).toArgb()
            if(c.kind=="trigger")canvas.drawRoundRect(x,y,x+w,y+h,20f,20f,paint)else canvas.drawCircle(cx,cy,r,paint)
            paint.color=(if(active)NovaPalette.AccentHover else NovaPalette.Outline).toArgb();paint.style=Paint.Style.STROKE;paint.strokeWidth=2f
            if(c.kind=="trigger")canvas.drawRoundRect(x,y,x+w,y+h,20f,20f,paint)else canvas.drawCircle(cx,cy,r,paint)
            paint.style=Paint.Style.FILL
            if(c.kind=="stick"){
                paint.color=NovaPalette.StickCap.toArgb()
                if(c.id=="rs"){
                    val dx=if(held!=null)held.x-cx else 0f;val dy=if(held!=null)held.y-cy else 0f
                    val length=hypot(dx,dy);val scale=if(length>r*.62f)r*.62f/length else 1f
                    canvas.drawCircle(cx+dx*scale,cy+dy*scale,r*.38f,paint)
                }else canvas.drawCircle(cx+state.lx/32768f*r*.42f,cy-state.ly/32768f*r*.42f,r*.5f,paint)
            }else if(c.kind=="trigger"){
                val amount=if(c.id=="lt")state.lt else state.rt
                paint.color=NovaPalette.ActionFill.toArgb();canvas.drawRoundRect(x+4,y+h-(h-8)*amount/255f,x+w-4,y+h-4,16f,16f,paint)
            }
            paint.color=NovaPalette.Text.toArgb();paint.textSize=min(height*.055f,w/(c.label.length.coerceAtLeast(1)*.7f));paint.textAlign=Paint.Align.CENTER
            canvas.drawText(c.label,cx,cy-(paint.ascent()+paint.descent())/2,paint)
        }
        canvas.restoreToCount(checkpoint)
    }
}
