package io.nova.controller.domain

import io.nova.controller.data.ProfileJson
import org.junit.Assert.*
import org.junit.Test

class ProfileContractTest {
    @Test fun readsDesktopFixture() {
        val text=javaClass.classLoader!!.getResourceAsStream("profile-v1.sample.json")!!.bufferedReader().use {it.readText()}
        val p=ProfileJson.decode(text)
        assertEquals("default",p.id);assertEquals(2,p.layers.size);assertEquals("key:87",p.layers[0].controls[0].action)
        assertEquals(p,ProfileJson.decode(ProfileJson.encode(p)))
    }
    @Test fun androidDefaultRoundTrips() {val p=defaultProfile();assertEquals(p,ProfileJson.decode(ProfileJson.encode(p)))}
    @Test fun rejectsOversizedImport() {assertThrows(IllegalArgumentException::class.java){ProfileJson.decode(" ".repeat(262145))}}
    @Test fun rejectsDeepJsonBeforeParsing() {assertThrows(IllegalArgumentException::class.java){ProfileJson.decode("[".repeat(50)+"]".repeat(50))}}
}
