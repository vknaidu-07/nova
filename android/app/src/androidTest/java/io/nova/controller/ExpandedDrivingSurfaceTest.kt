package io.nova.controller

import android.content.Context
import android.os.SystemClock
import android.view.*
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry
import io.nova.controller.data.*
import io.nova.controller.domain.*
import org.junit.Assert.*
import org.junit.Test

class ExpandedDrivingSurfaceTest {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private data class Point(val id: Int,val x: Float,val y: Float)
    private fun event(view: View,action: Int,vararg points: Point){
        val properties=points.map{p->MotionEvent.PointerProperties().apply{id=p.id;toolType=MotionEvent.TOOL_TYPE_FINGER}}.toTypedArray()
        val coords=points.map{p->MotionEvent.PointerCoords().apply{x=p.x;y=p.y;pressure=1f;size=1f}}.toTypedArray()
        val now=SystemClock.uptimeMillis();val e=MotionEvent.obtain(now,now,action,points.size,properties,coords,0,0,1f,1f,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);view.onTouchEvent(e);e.recycle()
    }
    @Test fun acceleratorBoostAndCameraStayIndependentInNativeSnapshots(){instrumentation.runOnMainSync{
        val view=DrivingSurface(instrumentation.targetContext);view.layout(0,0,1000,500)
        val frames=mutableListOf<GamepadState>();view.onPad={frames.add(it)};view.configure(DrivingSettings(),"gamepad",true,false)
        event(view,MotionEvent.ACTION_DOWN,Point(1,885f,300f))
        event(view,MotionEvent.ACTION_POINTER_DOWN or (1 shl 8),Point(1,885f,300f),Point(2,550f,100f))
        assertEquals(255,frames.last().rt);assertEquals(4096,frames.last().buttons)
        event(view,MotionEvent.ACTION_POINTER_DOWN or (2 shl 8),Point(1,885f,300f),Point(2,550f,100f),Point(3,550f,250f))
        assertEquals(0,frames.last().rx)
        SystemClock.sleep(12);event(view,MotionEvent.ACTION_MOVE,Point(1,885f,300f),Point(2,550f,100f),Point(3,595f,220f))
        assertTrue(frames.last().rx>0);assertTrue(frames.last().ry>0);assertEquals(255,frames.last().rt);assertEquals(4096,frames.last().buttons)
        event(view,MotionEvent.ACTION_POINTER_UP or (2 shl 8),Point(1,885f,300f),Point(2,550f,100f),Point(3,595f,220f))
        assertEquals(0,frames.last().rx);assertEquals(0,frames.last().ry);assertEquals(255,frames.last().rt);assertEquals(4096,frames.last().buttons)
        event(view,MotionEvent.ACTION_CANCEL,Point(1,885f,300f),Point(2,550f,100f));assertEquals(GamepadState(),frames.last())
    }}
    @Test fun mouseLookHoldsItsActivationBeforeHistoricalMovementAndReleasesOnCancel(){instrumentation.runOnMainSync{
        val view=DrivingSurface(instrumentation.targetContext);view.layout(0,0,1000,500)
        val sequence=mutableListOf<String>();view.onKey={type,id,action->sequence.add("$type:$id:$action")};view.onMove={dx,_->sequence.add("move:$dx")}
        view.configure(DrivingSettings(),"keyboardMouse",true,false,DrivingControls(cameraHold="mouse:right"))
        event(view,MotionEvent.ACTION_DOWN,Point(0,550f,250f));assertEquals("press:drive-camera-hold:mouse:right",sequence.single())
        val now=SystemClock.uptimeMillis();val move=MotionEvent.obtain(now,now,MotionEvent.ACTION_MOVE,570f,250f,0);move.addBatch(now+5,560f,250f,1f,1f,0);view.onTouchEvent(move);move.recycle()
        assertEquals(listOf("move:30","move:-15"),sequence.drop(1))
        event(view,MotionEvent.ACTION_CANCEL,Point(0,560f,250f));assertEquals("release:drive-camera-hold:",sequence.last())
        val before=sequence.size;view.onWindowFocusChanged(false);event(view,MotionEvent.ACTION_MOVE,Point(0,900f,250f));assertEquals(before,sequence.size)
    }}
    @Test fun duplicateAuxOwnersAndPreviewCannotResurrectHeldButtons(){instrumentation.runOnMainSync{
        val view=DrivingSurface(instrumentation.targetContext);view.layout(0,0,1000,500)
        val frames=mutableListOf<GamepadState>();view.onPad={frames.add(it)};view.configure(DrivingSettings(),"gamepad",true,false)
        view.setAuxiliary("one",DrivingAction.BOOST,true);view.setAuxiliary("two",DrivingAction.BOOST,true);assertEquals(4096,frames.last().buttons)
        view.setAuxiliary("one",DrivingAction.BOOST,false);assertEquals(1,frames.size)
        view.setAuxiliary("two",DrivingAction.BOOST,false);assertEquals(GamepadState(),frames.last())
        view.configure(DrivingSettings(),"gamepad",false,false);view.setAuxiliary("preview",DrivingAction.BOOST,true);val before=frames.size
        event(view,MotionEvent.ACTION_DOWN,Point(1,550f,250f));view.configure(DrivingSettings(),"gamepad",true,false)
        event(view,MotionEvent.ACTION_MOVE,Point(1,900f,250f));assertEquals(before,frames.size)
        view.pauseInput();view.setAuxiliary("background",DrivingAction.BOOST,true);assertEquals(before,frames.size)
    }}
    @Test fun actionRowDoesNotSlideAcrossButtonsAndBankChangesReleaseOldOwners(){instrumentation.runOnMainSync{
        val view=DrivingActionsSurface(instrumentation.targetContext);view.layout(0,0,1200,180)
        val calls=mutableListOf<Pair<DrivingAction,Boolean>>();view.onAction={_,action,down->calls.add(action to down)};view.configure(DrivingBank.RACE,DrivingControls(),true,false)
        event(view,MotionEvent.ACTION_DOWN,Point(4,50f,90f));event(view,MotionEvent.ACTION_MOVE,Point(4,250f,90f))
        assertEquals(listOf(DrivingAction.GEAR_UP to true),calls)
        view.configure(DrivingBank.CAMERA,DrivingControls(),true,false);assertEquals(DrivingAction.GEAR_UP to false,calls.last())
        val before=calls.size;event(view,MotionEvent.ACTION_MOVE,Point(4,500f,90f));event(view,MotionEvent.ACTION_UP,Point(4,500f,90f));assertEquals(before,calls.size)
    }}
    @Test fun actionRowHasAccessibleNamedBindingsAndPreviewClicksCannotSend(){instrumentation.runOnMainSync{
        val view=DrivingActionsSurface(instrumentation.targetContext);view.layout(0,0,1200,180)
        val calls=mutableListOf<Boolean>();view.onAction={_,_,down->calls.add(down)};view.configure(DrivingBank.RACE,DrivingControls(),true,false)
        val provider=view.accessibilityNodeProvider;val node=provider.createAccessibilityNodeInfo(0)!!
        assertEquals("Gear +",node.text);assertTrue(node.contentDescription.toString().contains("E"));assertTrue(node.isEnabled)
        assertTrue(provider.performAction(0,AccessibilityNodeInfo.ACTION_CLICK,null));assertEquals(listOf(true,false),calls)
        view.configure(DrivingBank.RACE,DrivingControls(),false,false);assertFalse(provider.performAction(0,AccessibilityNodeInfo.ACTION_CLICK,null));assertEquals(2,calls.size)
        val root=provider.createAccessibilityNodeInfo(-1)!!;assertEquals(8,root.childCount)
        val bounds=android.graphics.Rect();root.getBoundsInScreen(bounds);assertEquals(1200,bounds.width());assertEquals(180,bounds.height())
    }}
    @Test fun preferencesRoundTripResetAndMalformedFallbackPreserveOldWheelSettings(){
        val prefs=instrumentation.targetContext.getSharedPreferences("nova-expanded-driving-test",Context.MODE_PRIVATE)
        try{
            prefs.edit().clear().putFloat("wheel-range",185f).commit()
            val config=DrivingControls(bindings=mapOf(DrivingAction.BOOST to DrivingBinding("key:70",8192)),names=mapOf(DrivingAction.AUX1 to "Pit request"),cameraHold="mouse:right",cameraSensitivity=2f)
            saveDrivingControls(prefs,config);val restored=readDrivingControls(prefs)
            assertEquals(config.binding(DrivingAction.BOOST),restored.binding(DrivingAction.BOOST));assertEquals("Pit request",restored.label(DrivingAction.AUX1));assertEquals(185f,prefs.getFloat("wheel-range",0f),0f)
            assertEquals("mouse:right",restored.cameraHold);assertEquals(2f,restored.cameraSensitivity,0f)
            saveDrivingControls(prefs,DrivingControls());assertEquals("Custom 1",readDrivingControls(prefs).label(DrivingAction.AUX1))
            prefs.edit().putString("binding-boost","key:999").putInt("pad-boost",1024).putString("camera-sensitivity","wrong-type").commit()
            assertEquals(DrivingBinding("key:16",4096),readDrivingControls(prefs).binding(DrivingAction.BOOST));assertEquals(1.5f,readDrivingControls(prefs).cameraSensitivity,0f)
        }finally{prefs.edit().clear().commit()}
    }
}
