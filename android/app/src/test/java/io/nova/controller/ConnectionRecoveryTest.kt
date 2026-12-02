package io.nova.controller

import io.nova.controller.data.*
import kotlinx.coroutines.*
import okhttp3.*
import okio.ByteString
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class ConnectionRecoveryTest {
    private class Credentials: PcCredentials {
        override val clientId="a".repeat(32)
        var pc: TrustedPc?=TrustedPc("127.0.0.1:47777","AB".repeat(32),"PC","b".repeat(32),"CD".repeat(32),clientId)
        override fun load()=pc
        override fun save(pc: TrustedPc) {this.pc=pc}
        override fun forget() {pc=null}
    }
    private class Wire(val request: Request,val listener: WebSocketListener): WebSocket {
        val messages=mutableListOf<JSONObject>();var cancelled=false
        override fun request()=request
        override fun queueSize()=0L
        override fun send(text: String): Boolean {messages.add(JSONObject(text));return true}
        override fun send(bytes: ByteString)=false
        override fun close(code: Int,reason: String?)=true
        override fun cancel() {cancelled=true}
        fun open() {listener.onOpen(this,Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(101).message("Switching").build())}
        fun message(type: String,extra: JSONObject=JSONObject()) {extra.put("v",1).put("type",type);listener.onMessage(this,extra.toString())}
        fun welcome(id: String="e".repeat(32))=message("welcome",JSONObject().put("session",id))
    }
    private fun exercise(block: suspend (ControllerConnection,MutableList<Wire>,Credentials)->Unit)=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined);val credentials=Credentials();val wires=mutableListOf<Wire>()
        val connection=ControllerConnection(scope,credentials,{"Test phone"},{_,request,listener->Wire(request,listener).also {wires.add(it)}})
        try {block(connection,wires,credentials)} finally {connection.disconnect();scope.cancel()}
    }
    @Test fun foregroundResumeUsesSavedCredentialsAndBackgroundReleasesSession()=exercise {connection,wires,_->
        connection.setForeground(true);yield();val first=wires.single();first.open()
        assertEquals("resume",first.messages.single().getString("type"));assertFalse(first.messages.single().has("code"))
        first.welcome();assertTrue(connection.state.value.connected);assertFalse(connection.state.value.armed)
        connection.send("press","move","key:87");assertEquals(1,first.messages.last().getLong("seq"))
        connection.setForeground(false);assertTrue(first.cancelled);assertFalse(connection.state.value.connected)
        connection.setForeground(true);yield();val second=wires.last();assertNotSame(first,second);second.open();second.welcome("f".repeat(32))
        connection.send("reset");assertEquals(1,second.messages.last().getLong("seq"));assertFalse(connection.state.value.armed)
    }
    @Test fun explicitStopPreventsAutomaticReconnectUntilUserRequestsIt()=exercise {connection,wires,_->
        connection.setForeground(true);yield();wires.last().open();wires.last().welcome()
        connection.disconnect("Emergency disconnect");connection.setForeground(false);connection.setForeground(true);delay(1100)
        assertEquals(1,wires.size);assertFalse(connection.state.value.connected)
        connection.reconnect();yield();assertEquals(2,wires.size)
    }
    @Test fun lostNetworkRetriesButNeverReusesOldSessionOrArmState()=exercise {connection,wires,_->
        connection.setForeground(true);yield();val old=wires.single();old.open();old.welcome()
        old.listener.onFailure(old,IOException("offline"),null)
        assertFalse(connection.state.value.connected);delay(2200)
        val fresh=wires.last();assertNotSame(old,fresh);fresh.open();fresh.welcome("f".repeat(32))
        old.message("pong",JSONObject().put("seq",0).put("armed",true))
        assertFalse(connection.state.value.armed);assertTrue(connection.state.value.connected)
    }
    @Test fun gamepadSnapshotsRequireBothCapabilityAndSelectedOutput()=exercise {connection,wires,_->
        connection.setForeground(true);yield();val wire=wires.single();wire.open()
        wire.message("welcome",JSONObject().put("session","e".repeat(32)).put("gamepadV1",true))
        val before=wire.messages.size
        connection.sendGamepad(io.nova.controller.domain.GamepadState(buttons=4096));assertEquals(before,wire.messages.size)
        delay(1100)
        val seq=wire.messages.last().getLong("seq")
        wire.message("pong",JSONObject().put("seq",seq).put("armed",false).put("output","gamepad"))
        assertEquals("gamepad",connection.state.value.output)
        connection.sendGamepad(io.nova.controller.domain.GamepadState(lx=16000,lt=40))
        assertEquals("gamepad",wire.messages.last().getString("type"));assertEquals(16000,wire.messages.last().getInt("lx"))
        connection.setForeground(false);assertFalse(connection.state.value.gamepadV1);assertEquals("gamepad",connection.state.value.output);assertFalse(connection.state.value.armed)
    }
    @Test fun xboxWelcomeRestoresOnlyTheModeAndBackgroundReturnKeepsItPaused()=exercise {connection,wires,_->
        connection.setForeground(true);yield();val first=wires.single();first.open()
        first.message("welcome",JSONObject().put("session","e".repeat(32)).put("output","gamepad").put("gamepadV1",true).put("armed",true))
        assertEquals("gamepad",connection.state.value.output);assertTrue(connection.state.value.connected);assertFalse(connection.state.value.armed)
        connection.setForeground(false)
        assertEquals("gamepad",connection.state.value.output);assertFalse(connection.state.value.connected);assertFalse(connection.state.value.gamepadV1)
        connection.setForeground(true);yield();val fresh=wires.last();assertNotSame(first,fresh)
        assertEquals("gamepad",connection.state.value.output)
        fresh.open();fresh.message("welcome",JSONObject().put("session","f".repeat(32)).put("output","gamepad").put("gamepadV1",true))
        assertEquals("gamepad",connection.state.value.output);assertFalse(connection.state.value.armed)
        first.message("pong",JSONObject().put("seq",0).put("output","keyboardMouse").put("armed",true))
        assertEquals("gamepad",connection.state.value.output);assertFalse(connection.state.value.armed)
        connection.disconnect("Emergency disconnect");assertEquals("gamepad",connection.state.value.output);assertFalse(connection.state.value.connected)
        connection.setForeground(false);connection.setForeground(true);delay(1100);assertEquals(2,wires.size)
    }
    @Test fun droppedNetworkKeepsXboxScreenButClearsSessionCapabilityAndInput()=exercise {connection,wires,_->
        connection.setForeground(true);yield();val first=wires.single();first.open()
        first.message("welcome",JSONObject().put("session","e".repeat(32)).put("output","gamepad").put("gamepadV1",true))
        first.listener.onFailure(first,IOException("offline"),null)
        assertEquals("gamepad",connection.state.value.output);assertFalse(connection.state.value.connected);assertFalse(connection.state.value.armed);assertFalse(connection.state.value.gamepadV1)
        delay(2200);val fresh=wires.last();assertNotSame(first,fresh);assertEquals("gamepad",connection.state.value.output)
        fresh.open();fresh.message("welcome",JSONObject().put("session","f".repeat(32)).put("output","gamepad").put("gamepadV1",false))
        assertEquals("gamepad",connection.state.value.output);assertFalse(connection.state.value.armed);assertTrue(connection.state.value.message.contains("Xbox support stopped"))
    }
    @Test fun newPairingAndForgettingDoNotInheritThePreviousPCsXboxMode()=exercise {connection,wires,_->
        connection.setForeground(true);yield();val first=wires.single();first.open()
        first.message("welcome",JSONObject().put("session","e".repeat(32)).put("output","gamepad").put("gamepadV1",true))
        connection.connect("127.0.0.1:47778","EF".repeat(32),"12345678")
        assertEquals("keyboardMouse",connection.state.value.output);assertFalse(connection.state.value.armed)
        val fresh=wires.last();fresh.open();fresh.message("welcome",JSONObject().put("session","f".repeat(32)).put("output","gamepad").put("gamepadV1",true))
        connection.forgetPc();assertEquals("keyboardMouse",connection.state.value.output);assertFalse(connection.state.value.connected)
    }
    @Test fun oldHostsKeepKeyboardMouseAndCannotAccidentallyReceivePadSnapshots()=exercise {connection,wires,_->
        connection.setForeground(true);yield();val wire=wires.single();wire.open();wire.welcome()
        val before=wire.messages.size
        connection.sendGamepad(io.nova.controller.domain.GamepadState(buttons=4096));assertEquals(before,wire.messages.size)
        assertFalse(connection.state.value.gamepadV1);assertEquals("keyboardMouse",connection.state.value.output)
    }
    @Test fun helperLossKeepsXboxSelectedButCannotAdvertiseOrSendLiveInput()=exercise {connection,wires,_->
        connection.setForeground(true);yield();val wire=wires.single();wire.open()
        wire.message("welcome",JSONObject().put("session","e".repeat(32)).put("output","gamepad").put("gamepadV1",true))
        delay(1100);val seq=wire.messages.last().getLong("seq")
        wire.message("pong",JSONObject().put("seq",seq).put("output","gamepad").put("gamepadV1",false).put("armed",true))
        assertEquals("gamepad",connection.state.value.output);assertFalse(connection.state.value.armed);assertFalse(connection.state.value.gamepadV1)
        assertTrue(connection.state.value.message.contains("Xbox support stopped"))
        val before=wire.messages.size;connection.sendGamepad(io.nova.controller.domain.GamepadState(rx=16000));assertEquals(before,wire.messages.size)
    }
    @Test fun pcStopAndRemovedCredentialsStopRetrying()=exercise {connection,wires,_->
        connection.setForeground(true);yield();wires.last().open();wires.last().message("reconnect-denied",JSONObject().put("reason","paused"))
        delay(1100);assertEquals(1,wires.size);assertTrue(connection.state.value.message.contains("paused"))
        connection.reconnect();yield();wires.last().open();wires.last().message("reconnect-denied",JSONObject().put("reason","pair-again"))
        delay(1100);assertEquals(2,wires.size);assertTrue(connection.state.value.message.contains("removed"))
    }
    @Test fun openingPairingPausesRetryAndForgettingRemovesAutomaticConnection()=exercise {connection,wires,credentials->
        connection.pairingScreen(true);connection.setForeground(true);yield();assertTrue(wires.isEmpty())
        connection.pairingScreen(false);yield();assertEquals(1,wires.size)
        connection.forgetPc();assertNull(credentials.pc);assertNull(connection.trustedPc.value)
        connection.setForeground(false);connection.setForeground(true);delay(1100);assertEquals(1,wires.size)
    }
}
