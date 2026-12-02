package io.nova.controller

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import io.nova.controller.domain.GamepadState
import org.junit.Assert.*
import org.junit.Test

class GamepadSurfaceTest {
    @Test fun rightStickStartsNeutralUnderTheThumbAndReleasesImmediately() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=GamepadSurface(InstrumentationRegistry.getInstrumentation().targetContext)
            view.layout(0,0,1000,500);view.live=true
            val states=mutableListOf<GamepadState>();view.onState={states.add(it)}
            val time=SystemClock.uptimeMillis()
            fun touch(action: Int,x: Float,y: Float){
                val event=MotionEvent.obtain(time,SystemClock.uptimeMillis(),action,x,y,0)
                view.onTouchEvent(event);event.recycle()
            }
            // Landing away from the drawn center must not jerk the camera.
            touch(MotionEvent.ACTION_DOWN,675f,385f)
            assertTrue(states.isEmpty())
            touch(MotionEvent.ACTION_MOVE,695f,385f)
            assertTrue(states.last().rx in 5000..10000);assertEquals(0,states.last().ry)
            // Leaving the ring retains ownership and the original direction.
            SystemClock.sleep(12);touch(MotionEvent.ACTION_MOVE,1075f,585f)
            assertEquals(2.0,states.last().rx.toDouble() / -states.last().ry,0.002)
            touch(MotionEvent.ACTION_UP,1075f,585f)
            assertEquals(GamepadState(),states.last())
        }
    }
    @Test fun circularStickRejectsTheInvisibleRectangleCorners() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=GamepadSurface(InstrumentationRegistry.getInstrumentation().targetContext)
            view.layout(0,0,1000,500);view.live=true
            val states=mutableListOf<GamepadState>();view.onState={states.add(it)}
            val time=SystemClock.uptimeMillis()
            for((action,x,y) in listOf(Triple(MotionEvent.ACTION_DOWN,720f,470f),Triple(MotionEvent.ACTION_MOVE,800f,470f),Triple(MotionEvent.ACTION_UP,800f,470f))){
                val event=MotionEvent.obtain(time,SystemClock.uptimeMillis(),action,x,y,0);view.onTouchEvent(event);event.recycle()
            }
            assertTrue(states.isEmpty())
        }
    }
    @Test fun simultaneousStickMovementSubmitsBothFreshPositionsTogether() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=GamepadSurface(InstrumentationRegistry.getInstrumentation().targetContext)
            view.layout(0,0,1000,500);view.live=true
            val states=mutableListOf<GamepadState>();view.onState={states.add(it)}
            val time=SystemClock.uptimeMillis()
            fun event(action: Int,count: Int,offset: Float){
                val properties=Array(count){i->MotionEvent.PointerProperties().apply {id=7+i;toolType=MotionEvent.TOOL_TYPE_FINGER}}
                val positions=Array(count){i->MotionEvent.PointerCoords().apply {x=(if(i==0)410f else 630f)+offset;y=367.5f;pressure=1f;size=1f}}
                val event=MotionEvent.obtain(time,SystemClock.uptimeMillis(),action,count,properties,positions,0,0,1f,1f,0,0,InputDevice.SOURCE_TOUCHSCREEN,0)
                view.onTouchEvent(event);event.recycle()
            }
            event(MotionEvent.ACTION_DOWN,1,0f)
            event(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),2,0f)
            assertTrue(states.isEmpty())
            event(MotionEvent.ACTION_MOVE,2,40f)
            assertEquals(1,states.size);assertTrue(states.first().lx>0);assertTrue(states.first().rx>0)
            event(MotionEvent.ACTION_CANCEL,2,40f)
            assertEquals(GamepadState(),states.last())
        }
    }
    @Test fun resizedRightStickDropsItsOldTouchOrigin() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=GamepadSurface(InstrumentationRegistry.getInstrumentation().targetContext)
            view.layout(0,0,1000,500);view.live=true
            val states=mutableListOf<GamepadState>();view.onState={states.add(it)}
            val time=SystemClock.uptimeMillis()
            fun touch(action: Int,x: Float){val event=MotionEvent.obtain(time,SystemClock.uptimeMillis(),action,x,367.5f,0);view.onTouchEvent(event);event.recycle()}
            touch(MotionEvent.ACTION_DOWN,630f);touch(MotionEvent.ACTION_MOVE,670f);assertTrue(states.last().rx>0)
            view.layout(0,0,800,500);assertEquals(GamepadState(),states.last())
            val count=states.size;touch(MotionEvent.ACTION_MOVE,700f);assertEquals(count,states.size)
        }
    }
    @Test fun nativePadCanvasDoesNotCoverItsComposeToolbar() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=GamepadSurface(InstrumentationRegistry.getInstrumentation().targetContext);view.layout(0,0,1000,500)
            val bitmap=Bitmap.createBitmap(1000,700,Bitmap.Config.ARGB_8888);bitmap.eraseColor(Color.MAGENTA)
            val canvas=Canvas(bitmap);canvas.translate(0f,100f);view.draw(canvas)
            assertEquals(Color.MAGENTA,bitmap.getPixel(10,20));assertEquals(Color.MAGENTA,bitmap.getPixel(10,650))
            assertNotEquals(Color.MAGENTA,bitmap.getPixel(10,200));bitmap.recycle()
        }
    }
    @Test fun simultaneousAnalogAndButtonPointersReleaseIndependentlyAndCancelNeutralizes() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=GamepadSurface(InstrumentationRegistry.getInstrumentation().targetContext)
            view.layout(0,0,1000,500);view.live=true
            val states=mutableListOf<GamepadState>();view.onState={states.add(it)}
            val time=SystemClock.uptimeMillis()
            fun event(action: Int,count: Int) {
                val properties=Array(count){i->MotionEvent.PointerProperties().apply {id=7+i;toolType=MotionEvent.TOOL_TYPE_FINGER}}
                val positions=Array(count){i->MotionEvent.PointerCoords().apply {x=when(i){0->770f;1->50f;else->490f};y=when(i){0->290f;1->200f;else->367.5f};pressure=1f;size=1f}}
                val e=MotionEvent.obtain(time,SystemClock.uptimeMillis(),action,count,properties,positions,0,0,1f,1f,0,0,InputDevice.SOURCE_TOUCHSCREEN,0)
                view.onTouchEvent(e);e.recycle()
            }
            event(MotionEvent.ACTION_DOWN,1)
            assertEquals(4096,states.last().buttons)
            event(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),2)
            event(MotionEvent.ACTION_POINTER_DOWN or (2 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),3)
            // A release flushes pending analog values immediately, independently of the view's 100Hz limiter.
            event(MotionEvent.ACTION_POINTER_UP or (0 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),3)
            assertEquals(0,states.last().buttons);assertTrue(states.last().lx in 25000..26000);assertTrue(states.last().lt in 90..95)
            event(MotionEvent.ACTION_CANCEL,2)
            assertEquals(GamepadState(),states.last())
        }
    }
    @Test fun focusLossAndDisarmingNeutralizeAndRequireAFreshTouch() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=GamepadSurface(InstrumentationRegistry.getInstrumentation().targetContext)
            view.layout(0,0,1000,500);view.live=true
            val states=mutableListOf<GamepadState>();view.onState={states.add(it)}
            val time=SystemClock.uptimeMillis()
            fun touch(action: Int) {val e=MotionEvent.obtain(time,SystemClock.uptimeMillis(),action,770f,290f,0);view.onTouchEvent(e);e.recycle()}
            touch(MotionEvent.ACTION_DOWN);assertEquals(4096,states.last().buttons)
            view.onWindowFocusChanged(false);assertEquals(GamepadState(),states.last())
            touch(MotionEvent.ACTION_DOWN);view.live=false;assertEquals(GamepadState(),states.last())
            val stopped=states.size;touch(MotionEvent.ACTION_MOVE);view.live=true;touch(MotionEvent.ACTION_MOVE)
            assertEquals(stopped,states.size)
            view.releaseAll()
        }
    }
}
