package io.nova.controller

import androidx.test.platform.app.InstrumentationRegistry
import io.nova.controller.data.ProfileStore
import io.nova.controller.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class PublicInstallTest {
    @Test fun firstRunSeedsOnlyGenericLayoutsAndPreservesUserChangesOnNextRun() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val database="nova-install-test-${UUID.randomUUID()}.db"
        try {
            ProfileStore(context,database).use {store->
                assertEquals(0,store.list().size)
                assertEquals(listOf("Touchpad + Keyboard","Joystick controller"),store.initializeIfEmpty(starterProfiles()).map {it.name})
                val custom=newCustomProfile("my-custom");store.save(custom)
                val renamed=defaultProfile().copy(name="My keyboard");store.save(renamed)
                val reopened=store.initializeIfEmpty(starterProfiles())
                assertEquals(3,reopened.size);assertEquals("My keyboard",reopened.first {it.id=="default"}.name)
                assertTrue(reopened.any {it.id=="my-custom"})
            }
        } finally {context.deleteDatabase(database)}
    }
    @Test fun existingInstallationKeepsItsProfilesInsteadOfBeingReseeded() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val database="nova-existing-test-${UUID.randomUUID()}.db"
        try {ProfileStore(context,database).use {store->
            store.save(newCustomProfile("existing-layout"))
            assertEquals(listOf("existing-layout"),store.initializeIfEmpty(starterProfiles()).map {it.id})
        }} finally {context.deleteDatabase(database)}
    }
    @Test fun productionAssetsContainNoDevelopmentPresets() {
        val assets=InstrumentationRegistry.getInstrumentation().targetContext.assets.list("")!!.toList()
        assertFalse(assets.any {it.endsWith(".nova.json")||it=="profile-v1.sample.json"})
        assertFalse(assets.any {it.contains("minecraft",true)||it.contains("2048")||it.contains("dualsense",true)||it.contains("breakout",true)})
    }
}
