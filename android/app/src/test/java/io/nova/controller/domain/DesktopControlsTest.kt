package io.nova.controller.domain

import io.nova.controller.data.ProfileJson
import org.junit.Assert.*
import org.junit.Test

class DesktopControlsTest {
    @Test fun utilityKeyboardContainsTypingModifiersNavigationAndAllFunctionKeys(){
        val profile=desktopControlsProfile();assertEquals(profile,ProfileJson.decode(ProfileJson.encode(profile)))
        val actions=profile.layers.flatMap{it.controls}.map{it.action}.toSet()
        for(code in (65..90)+(48..57)+(112..123)+listOf(8,9,13,16,17,18,20,27,32,33,34,35,36,37,38,39,40,45,46,91,186,187,188,189,190,191,192,219,220,221,222))assertTrue("Missing key $code","key:$code" in actions)
        assertTrue("mouse:left" in actions);assertTrue("mouse:right" in actions);assertTrue("mouse:middle" in actions)
        assertTrue(profile.layers.all{it.controls.size<=64})
    }
    @Test fun utilityViewDoesNotSeedOrOverwriteAnExistingSavedLayout(){
        val before=starterProfiles();desktopControlsProfile()
        assertEquals(before,starterProfiles());assertEquals(listOf("default","nova-joystick"),before.map{it.id})
        assertTrue(desktopControlsProfile().layers.flatMap{it.controls}.all{it.id.startsWith("desktop-")})
    }
}
