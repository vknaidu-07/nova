package io.nova.controller.domain

import io.nova.controller.data.InputPacketEncoder
import io.nova.controller.data.LowLatencySocketFactory
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class InputPacketEncoderTest {
    @Test fun noDelayIsConfiguredBeforeConnectWithoutOpeningANetworkConnection() {
        LowLatencySocketFactory().createSocket().use {assertTrue(it.tcpNoDelay);assertFalse(it.isConnected)}
    }
    @Test fun preservesV1MovementRangesAndOptionalFields() {
        val m=JSONObject(InputPacketEncoder.encode(17,"session","move","a","key:87",9000,-9000))
        assertEquals(1,m.getInt("v"));assertEquals(17L,m.getLong("seq"));assertEquals(-2000,m.getInt("dy"));assertEquals(2000,m.getInt("dx"))
        assertEquals("a",m.getString("control"));assertEquals("key:87",m.getString("action"))
        val heartbeat=JSONObject(InputPacketEncoder.encode(18,"session","heartbeat"))
        assertFalse(heartbeat.has("dx"));assertFalse(heartbeat.has("action"));assertFalse(heartbeat.has("control"))
        assertEquals(120,JSONObject(InputPacketEncoder.encode(19,"session","scroll",amount=120)).getInt("amount"))
    }
    @Test fun escapesAllControlCharactersQuotesSlashesAndUnicode() {
        val values=listOf("quote\"slash\\line\n\r\t",(0..31).map {it.toChar()}.joinToString(""),"NOVA 🎮 日本語 \u2028")
        for(value in values){val m=JSONObject(InputPacketEncoder.encode(1,value,value,value,value));for(key in listOf("session","type","control","action"))assertEquals(value,m.getString(key))}
    }
    @Test fun randomizedStringsRoundTripWithoutInjectingFields() {
        val random=kotlin.random.Random(13)
        repeat(1000){val text=CharArray(40){random.nextInt(0,0xD800).toChar()}.concatToString()
            val m=JSONObject(InputPacketEncoder.encode(1,"a","press",text,"mouse:left"))
            assertEquals(text,m.getString("control"));assertEquals(6,m.length())
        }
    }
}
