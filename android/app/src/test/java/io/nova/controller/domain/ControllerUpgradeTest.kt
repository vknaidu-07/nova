package io.nova.controller.domain

import io.nova.controller.data.PairingInvitation
import io.nova.controller.data.ProfileJson
import org.junit.Assert.*
import org.junit.Test

class ControllerUpgradeTest {
    private fun invitation(expires: Long=1120,host: String="192.168.1.2:47777",pin: String="A".repeat(64),code: String="12345678") =
        """{"type":"nova-pair","v":1,"host":"$host","pin":"$pin","code":"$code","expires":$expires}"""
    @Test fun invitationAcceptsFreshPinnedEndpoint() {
        val p=PairingInvitation.decode(invitation(),1000)
        assertEquals("192.168.1.2:47777",p.host);assertEquals("A".repeat(64),p.fingerprint);assertEquals("12345678",p.code)
    }
    @Test fun invitationRejectsExpiredMalformedAndRedirectedAddresses() {
        listOf(invitation(1000),invitation(2000),invitation(host="user@192.168.1.2:47777"),invitation(host="192.168.1.2:47777/other"),invitation(pin=""),invitation(code="123"),"https://example.com","x".repeat(2049)).forEach {text->
            assertThrows(Exception::class.java){PairingInvitation.decode(text,1000)}
        }
    }
    @Test fun circleHitAreaMatchesPhysicalCircleOnWideScreens() {
        val c=Control("x","X","key:32",.1f,.1f,.2f,.4f,shape="circle")
        assertTrue(controlContains(c,400f,150f,2000f,500f))
        assertFalse(controlContains(c,210f,55f,2000f,500f))
    }
    @Test fun sticksHaveDeadZoneClampAndIndependentDiagonalKeys() {
        assertEquals(0f to 0f,stickVector(.1f,.1f))
        val diagonal=stickVector(2f,-2f)
        assertEquals(setOf("key:68","key:87"),movementKeys(diagonal.first,diagonal.second))
        assertEquals(1f,kotlin.math.hypot(diagonal.first,diagonal.second),.0001f)
        assertEquals(emptySet<String>(),movementKeys(0f,0f))
    }
    @Test fun dualSenseFixtureRoundTripsWithAllControls() {
        val text=javaClass.classLoader!!.getResourceAsStream("dualsense-desktop.nova.json")!!.bufferedReader().use {it.readText()}
        val p=ProfileJson.decode(text)
        assertEquals(p,ProfileJson.decode(ProfileJson.encode(p)))
        val controls=p.layers.single().controls
        assertEquals(22,controls.size)
        assertEquals(setOf("moveStick","lookStick","trackpad"),controls.filter {it.kind!="button"}.map {it.kind}.toSet())
        assertTrue(controls.any {it.id=="r2" && it.action=="mouse:left"})
        assertTrue(controls.any {it.id=="l2" && it.action=="mouse:right"})
        assertEquals(4,controls.count {it.id.startsWith("dpad-")})
    }
}
