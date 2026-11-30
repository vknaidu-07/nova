package io.nova.controller.domain

import io.nova.controller.data.ProfileJson
import org.junit.Assert.*
import org.junit.Test

class StarterProfilesTest {
    @Test fun optionalDownloadsRemainValidImportableProfiles() {
        for(file in listOf("minecraft.nova.json","ps5-style.nova.json")) {
            val text=javaClass.classLoader!!.getResourceAsStream(file)!!.bufferedReader().use {it.readText()}
            val profile=ProfileJson.decode(text);profile.validate()
            assertEquals(profile,ProfileJson.decode(ProfileJson.encode(profile)))
        }
    }
    @Test fun publicInstallStartsWithExactlyTwoGenericLayouts() {
        val profiles=starterProfiles()
        assertEquals(listOf("Touchpad + Keyboard","Joystick controller"),profiles.map {it.name})
        assertEquals(2,profiles.map {it.id}.distinct().size)
        profiles.forEach {it.validate();assertEquals(it,ProfileJson.decode(ProfileJson.encode(it)))}
    }
    @Test fun keyboardContainsLettersNumbersModifiersAndMousePad() {
        val controls=defaultProfile().layers.first {it.id=="keyboard"}.controls
        for(key in ('A'..'Z')+('0'..'9'))assertTrue(controls.any {it.action=="key:${key.code}"})
        for(code in listOf(8,9,13,16,17,18,20,27,32,37,38,39,40))assertTrue(controls.any {it.action=="key:$code"})
        assertTrue(controls.any {it.kind=="trackpad"});assertTrue(controls.size<=64)
    }
    @Test fun defaultJoystickUsesExistingInputKindsAndNoBrandedButtons() {
        val controls=joystickProfile().layers.single().controls
        assertTrue(controls.any {it.kind=="moveStick"});assertTrue(controls.any {it.kind=="lookStick"});assertTrue(controls.any {it.kind=="trackpad"})
        assertTrue(controls.any {it.action=="mouse:left"});assertTrue(controls.any {it.action=="mouse:right"})
    }
    @Test fun customLayoutIsEditableAndDoesNotReplaceAStarter() {
        val custom=newCustomProfile("user-created")
        custom.validate();assertEquals("My layout",custom.name);assertEquals(1,custom.layers.single().controls.size)
        assertFalse(starterProfiles().any {it.id==custom.id})
    }
}
