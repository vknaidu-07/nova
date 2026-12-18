package io.nova.controller

import android.graphics.*
import android.os.SystemClock
import android.view.*
import androidx.test.platform.app.InstrumentationRegistry
import io.nova.controller.domain.*
import org.junit.Assert.*
import org.junit.Test

class ExtraLayoutsSurfaceTest {
    @Test fun utilityKeyboardModifierAndLetterHaveIndependentPressAndReleaseEvents(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=ControllerSurface(InstrumentationRegistry.getInstrumentation().targetContext);view.layout(0,0,1000,500)
            val keys=desktopControlsProfile().layers.first{it.id=="keyboard"}.controls;view.controls=keys
            val ctrl=keys.first{it.action=="key:17"};val letter=keys.first{it.action=="key:67"}
            val events=mutableListOf<Triple<String,String,String>>();view.onInput={type,id,action,_,_->events.add(Triple(type,id,action))}
            val now=SystemClock.uptimeMillis()
            fun event(action: Int,count: Int){
                val properties=Array(count){i->MotionEvent.PointerProperties().apply{id=7+i;toolType=MotionEvent.TOOL_TYPE_FINGER}}
                val coords=Array(count){i->val c=if(i==0)ctrl else letter;MotionEvent.PointerCoords().apply{x=(c.x+c.w/2)*1000;y=(c.y+c.h/2)*500;pressure=1f;size=1f}}
                val e=MotionEvent.obtain(now,SystemClock.uptimeMillis(),action,count,properties,coords,0,0,1f,1f,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);view.onTouchEvent(e);e.recycle()
            }
            event(MotionEvent.ACTION_DOWN,1);event(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),2)
            assertEquals(listOf("key:17","key:67"),events.filter{it.first=="press"}.map{it.third})
            val ctrlId=events.first().second;val letterId=events.last().second
            event(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),2)
            assertEquals("release",events.last().first);assertEquals(letterId,events.last().second)
            assertFalse(events.any{it.first=="release" && it.second==ctrlId})
            event(MotionEvent.ACTION_UP,1);assertEquals(ctrlId,events.last().second)
        }
    }
    @Test fun nativeWheelAndGasHaveIndependentPointersAndCancelNeutralizes(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=DrivingSurface(InstrumentationRegistry.getInstrumentation().targetContext);view.layout(0,0,1000,500)
            val frames=mutableListOf<GamepadState>();view.onPad={frames.add(it)};view.configure(DrivingSettings(),"gamepad",true,false)
            val now=SystemClock.uptimeMillis()
            fun event(action: Int,count: Int,turn: Boolean){
                val properties=Array(count){i->MotionEvent.PointerProperties().apply{id=5+i;toolType=MotionEvent.TOOL_TYPE_FINGER}}
                val coords=Array(count){i->MotionEvent.PointerCoords().apply{x=if(i==0){if(turn)280f else 480f}else 885f;y=if(i==0){if(turn)450f else 250f}else 300f;pressure=1f;size=1f}}
                val e=MotionEvent.obtain(now,SystemClock.uptimeMillis(),action,count,properties,coords,0,0,1f,1f,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);view.onTouchEvent(e);e.recycle()
            }
            event(MotionEvent.ACTION_DOWN,1,false);assertTrue(frames.isEmpty())
            event(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),2,false);assertEquals(255,frames.last().rt)
            SystemClock.sleep(12);event(MotionEvent.ACTION_MOVE,2,true);assertTrue(frames.last().lx>16000);assertEquals(255,frames.last().rt)
            event(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),2,true);assertEquals(0,frames.last().rt);assertTrue(frames.last().lx>16000)
            event(MotionEvent.ACTION_CANCEL,1,true);assertEquals(GamepadState(),frames.last())
        }
    }
    @Test fun previewCannotSendAndEnablingRequiresFreshTouches(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=DrivingSurface(InstrumentationRegistry.getInstrumentation().targetContext);view.layout(0,0,1000,500)
            val frames=mutableListOf<GamepadState>();view.onPad={frames.add(it)};view.configure(DrivingSettings(),"gamepad",false,false)
            fun touch(action: Int){val e=MotionEvent.obtain(0,SystemClock.uptimeMillis(),action,885f,300f,0);view.onTouchEvent(e);e.recycle()}
            touch(MotionEvent.ACTION_DOWN);assertTrue(frames.isEmpty());view.configure(DrivingSettings(),"gamepad",true,false)
            touch(MotionEvent.ACTION_MOVE);assertTrue(frames.isEmpty());touch(MotionEvent.ACTION_UP)
            touch(MotionEvent.ACTION_DOWN);assertEquals(255,frames.last().rt)
            view.onWindowFocusChanged(false);assertEquals(GamepadState(),frames.last())
        }
    }
    @Test fun gyroLossReleasesPedalsAndCanvasDoesNotCoverItsToolbar(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=DrivingSurface(InstrumentationRegistry.getInstrumentation().targetContext);view.layout(0,0,1000,500)
            val frames=mutableListOf<GamepadState>();view.onPad={frames.add(it)};view.configure(DrivingSettings(),"gamepad",true,true)
            val e=MotionEvent.obtain(0,SystemClock.uptimeMillis(),MotionEvent.ACTION_DOWN,885f,300f,0);view.onTouchEvent(e);e.recycle()
            SystemClock.sleep(12);view.gyroAngle(10f);assertTrue(frames.last().lx>0);assertEquals(255,frames.last().rt)
            view.gyroAngle(null);assertEquals(GamepadState(),frames.last())
            view.onWindowFocusChanged(false);val before=frames.size;SystemClock.sleep(12);view.gyroAngle(15f);assertEquals(before,frames.size)
            val bitmap=Bitmap.createBitmap(1000,700,Bitmap.Config.ARGB_8888);bitmap.eraseColor(Color.MAGENTA)
            val canvas=Canvas(bitmap);canvas.translate(0f,100f);view.draw(canvas)
            assertEquals(Color.MAGENTA,bitmap.getPixel(20,20));assertEquals(Color.MAGENTA,bitmap.getPixel(20,650));assertNotEquals(Color.MAGENTA,bitmap.getPixel(20,200));bitmap.recycle()
        }
    }
}
