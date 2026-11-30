package io.nova.controller

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import io.nova.controller.data.*
import org.junit.Assert.*
import org.junit.Test
import java.security.KeyStore
import java.util.UUID

class TrustedPcTest {
    @Test fun credentialIsEncryptedPersistsAndCanBeForgotten() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val name="nova-trust-test-${UUID.randomUUID()}"
        try {
            val store=TrustedPcStore(context,name)
            val token="AB".repeat(32)
            val pc=TrustedPc("192.168.1.2:47777","CD".repeat(32),"Test PC","a".repeat(32),token,store.clientId)
            store.save(pc)
            val disk=context.getSharedPreferences(name,Context.MODE_PRIVATE).all.toString()
            assertFalse(disk.contains(token));assertFalse(pc.toString().contains(token))
            val reopened=TrustedPcStore(context,name)
            assertEquals(store.clientId,reopened.clientId);assertEquals(token,reopened.load()!!.token)
            assertEquals(pc.pin,reopened.load()!!.pin)
            reopened.forget();assertNull(reopened.load())
        } finally {
            context.deleteSharedPreferences(name)
            KeyStore.getInstance("AndroidKeyStore").apply {load(null);deleteEntry("$name-credential-v1")}
        }
    }
    @Test fun damagedCredentialNeverFallsBackToAnUnpinnedConnection() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val name="nova-trust-test-${UUID.randomUUID()}"
        try {
            context.getSharedPreferences(name,Context.MODE_PRIVATE).edit().putString("pc","damaged").commit()
            assertNull(TrustedPcStore(context,name).load())
        } finally {context.deleteSharedPreferences(name)}
    }
}
