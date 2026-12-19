package io.nova.controller.domain

import org.junit.Assert.*
import org.junit.Test

class DrivingControlsTest {
    private data class Key(val type: String,val owner: String,val action: String)
    private val keys=mutableListOf<Key>()
    private val pads=mutableListOf<GamepadState>()
    private val output=DrivingOutput({type,owner,action->keys.add(Key(type,owner,action))},{pads.add(it)})
    @Test fun everyActionHasAStableUniqueOwnerAndPartialMappingsRetainDefaults(){
        assertEquals(DrivingAction.entries.size,DrivingAction.entries.map{it.id}.toSet().size)
        assertTrue(DrivingBank.entries.filter{it!=DrivingBank.MAIN}.all{bank->drivingBankActions(bank).size in 1..8})
        assertTrue(DrivingAction.CAMERA in drivingBankActions(DrivingBank.RACE));assertTrue(DrivingAction.LOOK_BACK in drivingBankActions(DrivingBank.RACE))
        val config=DrivingControls(bindings=mapOf(DrivingAction.BOOST to DrivingBinding("key:70",8192))).validate()
        assertEquals("key:70",config.binding(DrivingAction.BOOST).key);assertEquals("key:87",config.binding(DrivingAction.GAS).key)
        assertTrue(DrivingAction.entries.all{it.id.length+6<=64})
        assertEquals(drivingKeyChoices.size,drivingKeyChoices.map{it.action}.toSet().size)
        assertEquals(", <",drivingKeyLabel("key:188"));assertEquals("Numpad +",drivingKeyLabel("key:107"))
    }
    @Test fun configurableSteeringPedalsBoostAndCameraHoldUseIndependentOwners(){
        val config=DrivingControls(bindings=mapOf(DrivingAction.LEFT to DrivingBinding("key:37"),DrivingAction.GAS to DrivingBinding("key:38"),DrivingAction.BOOST to DrivingBinding("key:66")),cameraHold="mouse:right")
        output.configure("keyboardMouse",true,config)
        output.submit(DrivingFrame(-.4f,gas=true,actions=setOf(DrivingAction.BOOST),cameraDragging=true))
        assertEquals(setOf("key:37","key:38","key:66","mouse:right"),keys.filter{it.type=="press"}.map{it.action}.toSet())
        output.submit(DrivingFrame(-.4f,gas=true))
        assertEquals(setOf("drive-boost","drive-camera-hold"),keys.filter{it.type=="release"}.map{it.owner}.toSet())
        output.release();assertEquals(setOf("drive-left","drive-gas","drive-boost","drive-camera-hold"),keys.filter{it.type=="release"}.map{it.owner}.toSet())
    }
    @Test fun twoActionsBoundToSameKeyRetainSeparateOwners(){
        output.configure("keyboardMouse",true,DrivingControls(bindings=mapOf(DrivingAction.BOOST to DrivingBinding("key:87"))))
        output.submit(DrivingFrame(gas=true,actions=setOf(DrivingAction.BOOST)))
        assertEquals(2,keys.count{it.type=="press" && it.action=="key:87"})
        output.submit(DrivingFrame(gas=true));assertEquals("drive-boost",keys.last().owner);assertEquals("release",keys.last().type)
        assertFalse(keys.any{it.type=="release" && it.owner=="drive-gas"})
    }
    @Test fun bindingChangesReleaseOldControlsAndNeverReplayHeldState(){
        output.configure("keyboardMouse",true);output.submit(DrivingFrame(gas=true,actions=setOf(DrivingAction.BOOST)))
        output.configure("keyboardMouse",true,DrivingControls(bindings=mapOf(DrivingAction.BOOST to DrivingBinding("key:70"))))
        assertEquals(listOf("release","release"),keys.takeLast(2).map{it.type});val count=keys.size
        output.configure("keyboardMouse",false);output.configure("keyboardMouse",true);assertEquals(count,keys.size)
        output.submit(DrivingFrame(actions=setOf(DrivingAction.BOOST)));assertEquals("key:70",keys.last().action)
    }
    @Test fun nativeSteeringCameraPedalsAndActionsShareOneCoherentSnapshot(){
        output.configure("gamepad",true)
        output.submit(DrivingFrame(.5f,gas=true,brake=true,handbrake=true,actions=setOf(DrivingAction.BOOST,DrivingAction.GEAR_UP),cameraX=-.5f,cameraY=.25f,cameraDragging=true))
        val state=pads.last();assertEquals(4096 or 512 or 256,state.buttons);assertEquals(255,state.rt);assertEquals(255,state.lt)
        assertEquals(16384,state.lx);assertEquals(-16384,state.rx);assertEquals(8192,state.ry)
        output.submit(DrivingFrame(.5f,gas=true));assertEquals(0,pads.last().rx);assertEquals(0,pads.last().buttons);assertEquals(255,pads.last().rt)
        output.release();assertEquals(GamepadState(),pads.last())
    }
    @Test fun customizedNativeButtonsAndOpposingDpadMappingsAreBounded(){
        val config=DrivingControls(bindings=mapOf(DrivingAction.HANDBRAKE to DrivingBinding("key:32",8192),DrivingAction.AUX1 to DrivingBinding("",1),DrivingAction.AUX2 to DrivingBinding("",2)))
        output.configure("gamepad",true,config);output.submit(DrivingFrame(handbrake=true,actions=setOf(DrivingAction.AUX1,DrivingAction.AUX2)))
        assertEquals(8192,pads.last().buttons)
    }
    @Test fun unassignedActionsNeverCreateKeyboardOrNativePresses(){
        val config=DrivingControls(bindings=mapOf(DrivingAction.GAS to DrivingBinding(),DrivingAction.BOOST to DrivingBinding()))
        output.configure("keyboardMouse",true,config);output.submit(DrivingFrame(gas=true,actions=setOf(DrivingAction.BOOST,DrivingAction.AUX1)));assertTrue(keys.isEmpty())
        output.configure("gamepad",true,config);output.submit(DrivingFrame(actions=setOf(DrivingAction.BOOST,DrivingAction.AUX1)));assertTrue(pads.isEmpty())
    }
    @Test fun mappingsRejectInvalidKeysNativeBitsLabelsAndNonfiniteSensitivity(){
        val invalid=listOf(DrivingControls(cameraHold="key:999"),DrivingControls(cameraSensitivity=Float.NaN),DrivingControls(bindings=mapOf(DrivingAction.BOOST to DrivingBinding("mouse:extra",1024))),DrivingControls(names=mapOf(DrivingAction.AUX1 to "a\nb")),DrivingControls(names=mapOf(DrivingAction.GAS to "Renamed")))
        invalid.forEach{try{it.validate();fail("Expected invalid driving controls")}catch(_: IllegalArgumentException){}}
        assertTrue(validDrivingKey("key:254"));assertFalse(validDrivingKey("key:7"));assertEquals("My boost",DrivingControls(names=mapOf(DrivingAction.AUX1 to "My boost")).label(DrivingAction.AUX1))
    }
}
