package io.nova.controller.data

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.*
import org.json.JSONObject
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.*

data class ConnectionState(val connected: Boolean=false,val message: String="Disconnected",val rttMs: Long?=null,val armed: Boolean=false,val gamepadV1: Boolean=false,val output: String="keyboardMouse")

class ControllerConnection(
    private val scope: CoroutineScope,
    credentials: PcCredentials?=null,
    private val nameProvider: ()->String = {android.os.Build.MODEL.take(64)},
    private val openSocket: (OkHttpClient,Request,WebSocketListener)->WebSocket = {client,request,listener->client.newWebSocket(request,listener)}
) {
    var onProfile: (io.nova.controller.domain.Profile)->Unit = {}
    private val mutable=MutableStateFlow(ConnectionState())
    val state=mutable.asStateFlow()
    private var socket: WebSocket?=null
    private var client: OkHttpClient?=null
    private var session=""
    private var seq=0L
    private var generation=0L
    private var heartbeat: Job?=null
    private var pingSeq=0L
    private var pingAt=0L
    private var lastPong=0L

    private var vault: PcCredentials?=credentials
    private var discovery: PcDiscovery?=null
    private val saved=MutableStateFlow<TrustedPc?>(credentials?.load())
    val trustedPc=saved.asStateFlow()
    private var foreground=false
    private var manual=false
    private var stopped=false
    private var retry: Job?=null
    private var retries=0
    private var endpointIndex=0
    @Synchronized fun configure(context: android.content.Context) {
        vault=TrustedPcStore(context.applicationContext);discovery=PcDiscovery(context.applicationContext)
        saved.value=vault!!.load()
    }
    @Synchronized fun setForeground(value: Boolean) {
        foreground=value
        if(!value) {retry?.cancel();retry=null;clearConnection("App paused · reconnects when you return",true)}
        else if(socket==null && !manual && !stopped)scheduleReconnect(0)
    }
    @Synchronized fun pairingScreen(value: Boolean) {
        manual=value
        if(value) {retry?.cancel();retry=null}
        else if(foreground && socket==null && !stopped)scheduleReconnect(0)
    }
    @Synchronized fun reconnect() {
        stopped=false;manual=false;retries=0
        retry?.cancel();clearConnection("Looking for your saved PC…",true);scheduleReconnect(0)
    }
    @Synchronized fun forgetPc() {
        disconnect("PC forgotten · scan a QR to pair again",false)
        vault?.forget();saved.value=null
    }
    private fun scheduleReconnect(wait: Long=longArrayOf(1000,2000,4000,8000,15000)[retries.coerceAtMost(4)]) {
        val pc=saved.value ?: return
        if(!foreground || stopped || manual)return
        retry?.cancel()
        mutable.value=ConnectionState(message=if(wait==0L)"Finding ${pc.name}…" else "Waiting for ${pc.name} · retrying automatically",output=mutable.value.output)
        retry=scope.launch {
            delay(wait)
            val endpoints=discovery?.find(pc) ?: listOf(pc.host)
            synchronized(this@ControllerConnection) {
                if(!foreground || stopped || manual || saved.value!==pc)return@launch
                retries++;val endpoint=endpoints[endpointIndex++ % endpoints.size]
                open(endpoint,pc.pin,"",false,pc)
            }
        }
    }
    @Synchronized fun connect(host: String,fingerprint: String,code: String,remember: Boolean=true) {
        retry?.cancel();stopped=false
        open(host,fingerprint,code,remember,null)
    }
    private fun open(host: String,fingerprint: String,code: String,remember: Boolean,resume: TrustedPc?) {
        clearConnection("Connecting…",resume!=null)
        try {
            val uri=URI("wss://${host.trim()}/controller")
            require(uri.host != null && uri.userInfo == null && uri.path == "/controller" && uri.query == null && uri.fragment == null) {"Enter only the PC address and port shown by NOVA"}
            require(uri.port == -1 || uri.port in 1..65535) {"PC port must be between 1 and 65535"}
            val pin=fingerprint.filterNot { it.isWhitespace() || it == ':' }.uppercase()
            require(pin.matches(Regex("[0-9A-F]{64}"))) { "Copy the full 64-character certificate fingerprint from your PC" }
            if(resume==null)require(code.matches(Regex("[0-9]{8}"))) { "Enter the PC's eight-digit code" }
            fun matches(cert: X509Certificate) = MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString("") { "%02X".format(it) } == pin
            val trust=object: X509TrustManager {
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
                override fun checkClientTrusted(chain: Array<X509Certificate>,authType: String) { throw java.security.cert.CertificateException("Client certificates unsupported") }
                override fun checkServerTrusted(chain: Array<X509Certificate>,authType: String) {
                    if(chain.isEmpty() || !matches(chain[0])) throw java.security.cert.CertificateException("PC certificate fingerprint mismatch")
                    chain[0].checkValidity()
                }
            }
            val ssl=SSLContext.getInstance("TLS").apply { init(null,arrayOf(trust),SecureRandom()) }
            val current=++generation
            client=OkHttpClient.Builder().socketFactory(LowLatencySocketFactory()).sslSocketFactory(ssl.socketFactory,trust)
                .hostnameVerifier { hostname, sslSession -> hostname == uri.host && (sslSession.peerCertificates.firstOrNull() as? X509Certificate)?.let(::matches) == true }
                .connectTimeout(10,TimeUnit.SECONDS).readTimeout(0,TimeUnit.MILLISECONDS).build()
            mutable.value=ConnectionState(message=if(resume==null)"Connecting securely… approve the phone on your PC" else "Reconnecting to ${resume.name}…",output=mutable.value.output)
            fun failed(message: String) {
                val hadSession=session.isNotEmpty()
                clearConnection(message,resume!=null || hadSession)
                if(resume==null && (!hadSession || saved.value?.pin!=pin))stopped=true
                scheduleReconnect()
            }
            socket=openSocket(client!!,Request.Builder().url(uri.toString()).build(),object: WebSocketListener() {
                override fun onOpen(ws: WebSocket,response: Response) {
                    synchronized(this@ControllerConnection) {
                        if(current != generation) {ws.cancel();return}
                        val hello=JSONObject().put("v",1).put("name",nameProvider()).put("clientId",vault?.clientId).put("gamepadV1",true)
                        if(resume==null)hello.put("type","pair").put("code",code).put("remember",remember && vault!=null)
                        else hello.put("type","resume").put("credentialId",resume.credentialId).put("token",resume.token)
                        if(!ws.send(hello.toString()))failed("Connection send failed")
                    }
                }
                override fun onMessage(ws: WebSocket,text: String) {
                    synchronized(this@ControllerConnection) {
                        if(current != generation) return
                        try {
                            require(text.toByteArray().size <= 270336)
                            checkJsonDepth(text)
                            val m=JSONObject(text); require(m.getInt("v")==1)
                            when(m.getString("type")) {
                                "welcome" -> {
                                    require(session.isEmpty()); session=m.getString("session"); require(session.matches(Regex("[0-9a-f]{32}")))
                                    if(resume==null && !m.isNull("token") && remember) {
                                        val id=m.getString("credentialId");val token=m.getString("token")
                                        require(id.matches(Regex("[0-9a-f]{32}")) && token.matches(Regex("[0-9A-Fa-f]{64}")))
                                        val pc=TrustedPc(host.trim(),pin,m.optString("pcName","My PC").take(64),id,token,vault!!.clientId)
                                        try {vault!!.save(pc);saved.value=pc} catch(_: Exception) { /* This session still works; pairing will be needed next time. */ }
                                    } else if(resume!=null && host!=resume.host) {
                                        val pc=resume.at(host)
                                        try {vault?.save(pc);saved.value=pc} catch(_: Exception) {}
                                    }
                                    if(resume==null && (!remember || saved.value?.pin!=pin))stopped=true
                                    retries=0;endpointIndex=0
                                    val output=m.optString("output","keyboardMouse")
                                    require(output=="keyboardMouse" || output=="gamepad")
                                    val pad=m.optBoolean("gamepadV1",false)
                                    seq=0; lastPong=System.nanoTime(); mutable.value=ConnectionState(true,
                                        if(output=="gamepad" && !pad)"Xbox support stopped on PC · restart it there" else "Connected · enable input on PC when ready",
                                        gamepadV1=pad,output=output)
                                    heartbeat=scope.launch {
                                        while(isActive) {
                                            delay(1000)
                                            synchronized(this@ControllerConnection) {
                                                if(current != generation) return@launch
                                                if(System.nanoTime()-lastPong > 5_000_000_000L) {failed("PC heartbeat timed out");return@launch}
                                                pingAt=System.nanoTime(); pingSeq=seq+1; send("heartbeat")
                                            }
                                        }
                                    }
                                }
                                "reconnect-denied" -> {
                                    stopped=true
                                    clearConnection(if(m.optString("reason")=="paused")"Reconnection paused on PC · choose Allow reconnect there, then Reconnect here" else "Saved pairing was removed · scan the PC QR again")
                                }
                                "pong" -> if(m.getLong("seq")==pingSeq) {
                                    lastPong=System.nanoTime();val live=m.optBoolean("armed",false)
                                    val output=m.optString("output","keyboardMouse")
                                    val pad=m.optBoolean("gamepadV1",mutable.value.gamepadV1)
                                    require(output=="keyboardMouse" || output=="gamepad")
                                    val enabled=live && (output!="gamepad" || pad)
                                    mutable.value=mutable.value.copy(rttMs=(lastPong-pingAt)/1_000_000,armed=enabled,gamepadV1=pad,output=output,
                                        message=if(output=="gamepad" && !pad)"Xbox support stopped on PC · restart it there" else if(enabled)"Live · controlling the focused PC game" else "Connected · enable input on PC to play")
                                }
                                "profile" -> {
                                    require(session.isNotEmpty() && m.getString("session")==session)
                                    val profile=ProfileJson.decode(m.getJSONObject("profile").toString())
                                    mutable.value=mutable.value.copy(armed=false,message="Layout received · input disarmed on PC")
                                    send("reset")
                                    scope.launch {onProfile(profile)}
                                }
                                else -> error("Unknown server message")
                            }
                        } catch(e: Exception) {stopped=true;clearConnection("Invalid server response · scan your PC QR again")}
                    }
                }
                override fun onFailure(ws: WebSocket,t: Throwable,response: Response?) {synchronized(this@ControllerConnection) {if(current==generation) failed("PC unavailable · check the same Wi-Fi and open NOVA on PC")}}
                override fun onClosing(ws: WebSocket,code: Int,reason: String) {synchronized(this@ControllerConnection) {if(current==generation) failed("PC disconnected")}}
                override fun onClosed(ws: WebSocket,code: Int,reason: String) {synchronized(this@ControllerConnection) {if(current==generation) failed("Disconnected")}}
            })
            scope.launch {delay(40000); synchronized(this@ControllerConnection) {if(current==generation && session.isEmpty()) failed("Connection timed out")}}
        } catch(e: Exception) {stopped=true;clearConnection(e.message ?: "Unable to connect")}
    }
    @Synchronized fun send(type: String,control: String="",action: String="",dx: Int=0,dy: Int=0,amount: Int=0) {
        if(session.isEmpty()) return
        if((socket?.queueSize() ?: 0)>65536) {disconnect("Connection overloaded; input stopped",true);return}
        val packet=InputPacketEncoder.encode(++seq,session,type,control,action,dx,dy,amount)
        if(socket?.send(packet) != true) disconnect("Input send failed",true)
    }
    @Synchronized fun disconnect(message: String="Disconnected",preserveOutput: Boolean=true) {
        stopped=true;retry?.cancel();retry=null;clearConnection(message,preserveOutput)
    }
    @Synchronized fun sendGamepad(state: io.nova.controller.domain.GamepadState) {
        if(session.isEmpty() || !mutable.value.gamepadV1 || mutable.value.output!="gamepad")return
        if((socket?.queueSize()?:0)>65536){disconnect("Connection overloaded; input stopped",true);return}
        if(socket?.send(InputPacketEncoder.gamepad(++seq,session,state))!=true)disconnect("Input send failed",true)
    }
    private fun clearConnection(message: String,preserveOutput: Boolean=true) {
        generation++; heartbeat?.cancel(); heartbeat=null; session=""; seq=0
        socket?.cancel(); socket=null
        client?.connectionPool?.evictAll(); client?.dispatcher?.executorService?.shutdown(); client=null
        // Preserve only the screen choice during a retry. Capability, session,
        // input permission and queued touches never survive a disconnect.
        mutable.value=ConnectionState(message=message,output=if(preserveOutput)mutable.value.output else "keyboardMouse")
    }
}
