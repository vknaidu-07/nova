package io.nova.controller

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.SystemClock
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.nova.controller.domain.Control
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ControllerSurfaceTest {
    @Test fun historicalTrackpadReversalIsNotLostWhenFinalPositionMatchesStart() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=ControllerSurface(InstrumentationRegistry.getInstrumentation().targetContext);view.layout(0,0,1000,500)
            view.sensitivity=1f;view.controls=listOf(Control("pad","LOOK","mouse:left",0f,0f,1f,1f,kind="trackpad"))
            val xs=mutableListOf<Int>();view.onInput={type,_,_,x,_->if(type=="move")xs.add(x)}
            val time=SystemClock.uptimeMillis()
            val down=MotionEvent.obtain(time,time,MotionEvent.ACTION_DOWN,100f,100f,0);view.onTouchEvent(down);down.recycle()
            val move=MotionEvent.obtain(time,time+6,MotionEvent.ACTION_MOVE,130f,100f,0)
            move.addBatch(time+12,100f,100f,1f,1f,0);assertEquals(1,move.historySize)
            view.onTouchEvent(move);move.recycle();view.releaseTouches()
            assertEquals(listOf(30,-30),xs)
        }
    }
    @Test fun trackpadKeepsSlowMovementAndFinalLiftSample() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=ControllerSurface(InstrumentationRegistry.getInstrumentation().targetContext);view.layout(0,0,1000,500)
            view.sensitivity=1f
            view.controls=listOf(Control("pad","LOOK","mouse:left",0f,0f,1f,1f,kind="trackpad"))
            var dx=0;var dy=0;view.onInput={type,_,_,x,y->if(type=="move"){dx+=x;dy+=y}}
            val time=SystemClock.uptimeMillis()
            fun touch(action: Int,x: Float,y: Float) {val e=MotionEvent.obtain(time,SystemClock.uptimeMillis(),action,x,y,0);view.onTouchEvent(e);e.recycle()}
            touch(MotionEvent.ACTION_DOWN,100f,100f)
            repeat(20) {i->touch(MotionEvent.ACTION_MOVE,100f+(i+1)*.125f,100f-(i+1)*.125f)}
            assertEquals(2,dx);assertEquals(-2,dy)
            touch(MotionEvent.ACTION_UP,104f,96f)
            assertEquals(4,dx);assertEquals(-4,dy)
        }
    }
    @Test fun cancellationDiscardsTrackpadFractionBeforeNextGesture() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=ControllerSurface(InstrumentationRegistry.getInstrumentation().targetContext);view.layout(0,0,1000,500)
            view.sensitivity=1f;view.controls=listOf(Control("pad","LOOK","mouse:left",0f,0f,1f,1f,kind="trackpad"))
            val events=mutableListOf<String>();view.onInput={type,_,_,_,_->events.add(type)}
            val time=SystemClock.uptimeMillis()
            fun touch(action: Int,x: Float) {val e=MotionEvent.obtain(time,SystemClock.uptimeMillis(),action,x,100f,0);view.onTouchEvent(e);e.recycle()}
            touch(MotionEvent.ACTION_DOWN,100f);touch(MotionEvent.ACTION_MOVE,100.75f);touch(MotionEvent.ACTION_CANCEL,100.75f)
            touch(MotionEvent.ACTION_DOWN,100f);touch(MotionEvent.ACTION_MOVE,100.5f);touch(MotionEvent.ACTION_UP,100.5f)
            assertTrue(events.isEmpty())
        }
    }
    @Test fun independentPointersAndCancellationReleaseAll() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=ControllerSurface(InstrumentationRegistry.getInstrumentation().targetContext)
            view.layout(0,0,1000,500)
            view.controls=listOf(Control("a","A","key:65",.1f,.1f,.2f,.4f),Control("b","B","key:66",.6f,.1f,.2f,.4f))
            val events=mutableListOf<String>()
            view.onInput={type,id,_,_,_->events.add("$type:$id")}
            val time=SystemClock.uptimeMillis()
            fun event(action: Int,count: Int) {
                val properties=Array(count){i->MotionEvent.PointerProperties().apply {id=if(i==0)7 else 9;toolType=MotionEvent.TOOL_TYPE_FINGER}}
                val positions=Array(count){i->MotionEvent.PointerCoords().apply {x=if(i==0)150f else 650f;y=100f;pressure=1f;size=1f}}
                val e=MotionEvent.obtain(time,SystemClock.uptimeMillis(),action,count,properties,positions,0,0,1f,1f,0,0,android.view.InputDevice.SOURCE_TOUCHSCREEN,0)
                view.onTouchEvent(e);e.recycle()
            }
            event(MotionEvent.ACTION_DOWN,1)
            event(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),2)
            assertEquals(listOf("press:a:7","press:b:9"),events)
            event(MotionEvent.ACTION_CANCEL,2)
            assertEquals(listOf("press:a:7","press:b:9","release:a:7","release:b:9"),events)
        }
    }
    @Test fun removingAControlReleasesCapturedPointer() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=ControllerSurface(InstrumentationRegistry.getInstrumentation().targetContext);view.layout(0,0,1000,500)
            view.controls=listOf(Control("a","A","key:65",.1f,.1f,.2f,.4f))
            val events=mutableListOf<String>();view.onInput={type,id,_,_,_->events.add("$type:$id")}
            val time=SystemClock.uptimeMillis();val e=MotionEvent.obtain(time,time,MotionEvent.ACTION_DOWN,150f,100f,0)
            view.onTouchEvent(e);e.recycle();view.controls=emptyList()
            assertEquals(listOf("press:a:0","release:a:0"),events)
        }
    }
    @Test fun nativeCanvasCannotPaintOverComposeToolbar() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=ControllerSurface(InstrumentationRegistry.getInstrumentation().targetContext);view.layout(0,0,1000,500)
            val image=Bitmap.createBitmap(1100,800,Bitmap.Config.ARGB_8888);val canvas=Canvas(image)
            canvas.drawColor(Color.MAGENTA);canvas.translate(0f,100f);view.draw(canvas)
            assertEquals(Color.MAGENTA,image.getPixel(10,10));assertEquals(Color.MAGENTA,image.getPixel(10,700))
            assertEquals(Color.rgb(11,11,12),image.getPixel(10,150));image.recycle()
        }
    }
    @Test fun movementStickReleasesDiagonalOnCancel() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=ControllerSurface(InstrumentationRegistry.getInstrumentation().targetContext);view.layout(0,0,1000,500)
            view.controls=listOf(Control("stick","MOVE","key:87",.1f,.1f,.3f,.6f,shape="circle",kind="moveStick"))
            val events=mutableListOf<String>();view.onInput={type,id,action,_,_->events.add("$type:$id:$action")}
            val time=SystemClock.uptimeMillis()
            fun touch(action: Int,x: Float,y: Float) {val e=MotionEvent.obtain(time,SystemClock.uptimeMillis(),action,x,y,0);view.onTouchEvent(e);e.recycle()}
            touch(MotionEvent.ACTION_DOWN,250f,200f)
            assertTrue(events.isEmpty())
            touch(MotionEvent.ACTION_MOVE,350f,100f)
            assertEquals(2,events.count {it.startsWith("press:")})
            assertTrue(events.any {it.endsWith(":key:87")});assertTrue(events.any {it.endsWith(":key:68")})
            touch(MotionEvent.ACTION_CANCEL,350f,100f)
            assertEquals(2,events.count {it.startsWith("release:")})
            val count=events.size;view.releaseTouches();assertEquals(count,events.size)
        }
    }
    @Test fun circularButtonRejectsBoundingBoxCorner() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=ControllerSurface(InstrumentationRegistry.getInstrumentation().targetContext);view.layout(0,0,1000,500)
            view.controls=listOf(Control("cross","X","key:32",.1f,.1f,.2f,.4f,shape="circle"))
            val events=mutableListOf<String>();view.onInput={type,_,_,_,_->events.add(type)}
            val time=SystemClock.uptimeMillis();val e=MotionEvent.obtain(time,time,MotionEvent.ACTION_DOWN,105f,55f,0)
            view.onTouchEvent(e);e.recycle();view.releaseTouches();assertTrue(events.isEmpty())
        }
    }
}
