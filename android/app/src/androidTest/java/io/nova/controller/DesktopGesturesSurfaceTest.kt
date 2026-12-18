package io.nova.controller

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import io.nova.controller.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class DesktopGesturesSurfaceTest {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private data class Sent(val type: String,val id: String,val action: String,val dx: Int)
    private class Pad {
        val view=DesktopTouchpadSurface(InstrumentationRegistry.getInstrumentation().targetContext)
        val sent=mutableListOf<Sent>();val wheel=mutableListOf<Int>()
        var clock=SystemClock.uptimeMillis()
        init{view.layout(0,0,1000,600);view.onInput={t,id,a,dx,_->sent.add(Sent(t,id,a,dx))};view.onScroll={wheel.add(it)};view.configure(true,1f)}
        fun event(action: Int,vararg points: DesktopContact){
            clock+=16
            val props=points.map{p->MotionEvent.PointerProperties().apply{id=p.id;toolType=MotionEvent.TOOL_TYPE_FINGER}}.toTypedArray()
            val coords=points.map{p->MotionEvent.PointerCoords().apply{x=p.x;y=p.y;pressure=1f;size=1f}}.toTypedArray()
            val e=MotionEvent.obtain(clock-16,clock,action,points.size,props,coords,0,0,1f,1f,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);view.onTouchEvent(e);e.recycle()
        }
    }
    private fun p(id: Int,x: Float,y: Float)=DesktopContact(id,x,y)
    private val secondDown=MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
    private val secondUp=MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
    @Test fun tapsAndTwoFingerRightClickWorkOnRealNativeSurface(){instrumentation.runOnMainSync{
        val pad=Pad();pad.event(MotionEvent.ACTION_DOWN,p(1,100f,100f));pad.event(MotionEvent.ACTION_UP,p(1,100f,100f))
        assertEquals("mouse:left",pad.sent.first().action);assertEquals("release",pad.sent.last().type)
        pad.event(MotionEvent.ACTION_DOWN,p(1,100f,100f));pad.event(secondDown,p(1,100f,100f),p(2,200f,100f))
        pad.event(secondUp,p(1,100f,100f),p(2,200f,100f));pad.event(MotionEvent.ACTION_UP,p(1,100f,100f))
        assertEquals(listOf("mouse:left","mouse:right"),pad.sent.filter{it.type=="press"}.map{it.action})
    }}
    @Test fun scrollProcessesWholePointerSnapshotsAndRemainingFingerCannotJump(){instrumentation.runOnMainSync{
        val pad=Pad();pad.event(MotionEvent.ACTION_DOWN,p(1,100f,200f));pad.event(secondDown,p(1,100f,200f),p(2,200f,200f))
        pad.event(MotionEvent.ACTION_MOVE,p(1,100f,30f),p(2,200f,30f));assertTrue(pad.wheel.sum()<0);assertTrue(pad.sent.isEmpty())
        pad.event(secondUp,p(1,100f,30f),p(2,200f,30f));pad.event(MotionEvent.ACTION_MOVE,p(1,800f,300f));pad.event(MotionEvent.ACTION_UP,p(1,800f,300f))
        assertTrue(pad.sent.isEmpty())
    }}
    @Test fun mouseButtonAndPadHaveIndependentOwnersAndFocusReleasesBoth(){instrumentation.runOnMainSync{
        val pad=Pad();pad.event(MotionEvent.ACTION_DOWN,p(1,150f,520f));pad.event(secondDown,p(1,150f,520f),p(2,200f,150f))
        pad.event(MotionEvent.ACTION_MOVE,p(1,150f,520f),p(2,250f,150f))
        assertEquals("mouse:left",pad.sent.first().action);assertEquals(50,pad.sent.last().dx)
        pad.view.onWindowFocusChanged(false);assertEquals("release",pad.sent.last().type)
        val size=pad.sent.size;pad.event(MotionEvent.ACTION_MOVE,p(1,150f,520f),p(2,500f,150f));assertEquals(size,pad.sent.size)
        pad.view.onWindowFocusChanged(true);pad.event(MotionEvent.ACTION_MOVE,p(2,700f,150f));assertEquals(size,pad.sent.size)
    }}
    @Test fun zoomReleasesCtrlOnDisableAndPreviewCannotReplayContacts(){instrumentation.runOnMainSync{
        val pad=Pad();pad.event(MotionEvent.ACTION_DOWN,p(1,200f,150f));pad.event(secondDown,p(1,200f,150f),p(2,400f,150f))
        pad.event(MotionEvent.ACTION_MOVE,p(1,100f,150f),p(2,500f,150f));assertEquals("key:17",pad.sent.first().action);assertTrue(pad.wheel.sum()>0)
        pad.view.configure(false,1f);assertEquals("release",pad.sent.last().type)
        pad.event(MotionEvent.ACTION_DOWN,p(1,150f,520f));val before=pad.sent.size
        pad.view.configure(true,1f);pad.event(MotionEvent.ACTION_MOVE,p(1,200f,520f));pad.event(MotionEvent.ACTION_UP,p(1,200f,520f))
        assertEquals(before+1,pad.sent.size) // Preview owner's harmless release; never a live press.
        assertEquals(1,pad.sent.count{it.type=="press"})
    }}
    @Test fun doubleTapDragReleasesOnCancel(){instrumentation.runOnMainSync{
        val pad=Pad();pad.event(MotionEvent.ACTION_DOWN,p(1,100f,150f));pad.event(MotionEvent.ACTION_UP,p(1,100f,150f))
        pad.event(MotionEvent.ACTION_DOWN,p(1,100f,150f));pad.event(MotionEvent.ACTION_MOVE,p(1,200f,150f))
        assertEquals(2,pad.sent.count{it.type=="press"});assertEquals("move",pad.sent.last().type)
        pad.event(MotionEvent.ACTION_CANCEL,p(1,200f,150f));assertEquals("release",pad.sent.last().type)
    }}
    @Test fun realKeyboardSurfaceAndHandlerRepeatBackspaceThenStopOnFocusLoss(){
        val latch=CountDownLatch(3);val sent=mutableListOf<String>()
        lateinit var view: ControllerSurface;lateinit var repeater: DesktopRepeater
        instrumentation.runOnMainSync {
            view=ControllerSurface(instrumentation.targetContext);view.layout(0,0,1000,500);view.controls=desktopControlsProfile().layers.first{it.id=="keyboard"}.controls
            repeater=DesktopRepeater{type,_,action->sent.add(type+action);if(type=="press")latch.countDown()}
            view.onInput={type,id,action,_,_->repeater.input(type,id,action)}
            val key=view.controls.first{it.action=="key:8"};val e=MotionEvent.obtain(0,SystemClock.uptimeMillis(),MotionEvent.ACTION_DOWN,(key.x+key.w/2)*1000,(key.y+key.h/2)*500,0);view.onTouchEvent(e);e.recycle()
        }
        try{assertTrue("Backspace must repeat on main-loop hold",latch.await(2,TimeUnit.SECONDS))}
        finally{instrumentation.runOnMainSync{view.onWindowFocusChanged(false);repeater.clear()}}
        var size=0;instrumentation.runOnMainSync{size=sent.size;assertEquals("release",sent.last())}
        SystemClock.sleep(120);instrumentation.runOnMainSync{assertEquals(size,sent.size)}
    }
}
