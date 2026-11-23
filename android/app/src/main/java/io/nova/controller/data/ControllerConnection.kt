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

data class ConnectionState(val connected: Boolean=false,val message: String="Disconnected",val rttMs: Long?=null,val armed: Boolean=false)

class ControllerConnection(private val scope: CoroutineScope) {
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

    @Synchronized fun connect(host: String,fingerprint: String,code: String) {
        disconnect()
        try {
            val uri=URI("wss://${host.trim()}/controller")
            require(uri.host != null && uri.userInfo == null && uri.path == "/controller" && uri.query == null && uri.fragment == null) {"Enter only the PC address and port shown by NOVA"}
            require(uri.port == -1 || uri.port in 1..65535) {"PC port must be between 1 and 65535"}
            val pin=fingerprint.filterNot { it.isWhitespace() || it == ':' }.uppercase()
            require(pin.matches(Regex("[0-9A-F]{64}"))) { "Copy the full 64-character certificate fingerprint from your PC" }
            require(code.matches(Regex("[0-9]{8}"))) { "Enter the PC's eight-digit code" }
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
            client=OkHttpClient.Builder().sslSocketFactory(ssl.socketFactory,trust)
                .hostnameVerifier { hostname, sslSession -> hostname == uri.host && (sslSession.peerCertificates.firstOrNull() as? X509Certificate)?.let(::matches) == true }
                .connectTimeout(10,TimeUnit.SECONDS).readTimeout(0,TimeUnit.MILLISECONDS).build()
            mutable.value=ConnectionState(message="Connecting securely… approve the phone on your PC")
            socket=client!!.newWebSocket(Request.Builder().url(uri.toString()).build(),object: WebSocketListener() {
                override fun onOpen(ws: WebSocket,response: Response) {
                    synchronized(this@ControllerConnection) {
                        if(current != generation) {ws.cancel();return}
                        if(!ws.send(JSONObject().put("v",1).put("type","pair").put("code",code).put("name",android.os.Build.MODEL.take(64)).toString())) disconnect("Pairing send failed")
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
                                    seq=0; lastPong=System.nanoTime(); mutable.value=ConnectionState(true,"Connected · arm input on PC when ready")
                                    heartbeat=scope.launch {
                                        while(isActive) {
                                            delay(1000)
                                            synchronized(this@ControllerConnection) {
                                                if(current != generation) return@launch
                                                if(System.nanoTime()-lastPong > 5_000_000_000L) {disconnect("PC heartbeat timed out");return@launch}
                                                pingAt=System.nanoTime(); pingSeq=seq+1; send("heartbeat")
                                            }
                                        }
                                    }
                                }
                                "pong" -> if(m.getLong("seq")==pingSeq) {
                                    lastPong=System.nanoTime();val live=m.optBoolean("armed",false)
                                    mutable.value=mutable.value.copy(rttMs=(lastPong-pingAt)/1_000_000,armed=live,message=if(live)"Live · controlling the focused PC game" else "Connected · enable real input on PC to play")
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
                        } catch(e: Exception) {disconnect("Invalid server response")}
                    }
                }
                override fun onFailure(ws: WebSocket,t: Throwable,response: Response?) {synchronized(this@ControllerConnection) {if(current==generation) disconnect("Connection failed: ${t.message ?: "network error"}")}}
                override fun onClosing(ws: WebSocket,code: Int,reason: String) {synchronized(this@ControllerConnection) {if(current==generation) disconnect("PC disconnected")}}
                override fun onClosed(ws: WebSocket,code: Int,reason: String) {synchronized(this@ControllerConnection) {if(current==generation) disconnect("Disconnected")}}
            })
            scope.launch {delay(40000); synchronized(this@ControllerConnection) {if(current==generation && session.isEmpty()) disconnect("Pairing timed out")}}
        } catch(e: Exception) {disconnect(e.message ?: "Unable to connect")}
    }
    @Synchronized fun send(type: String,control: String="",action: String="",dx: Int=0,dy: Int=0,amount: Int=0) {
        if(session.isEmpty()) return
        if((socket?.queueSize() ?: 0)>65536) {disconnect("Connection overloaded; input stopped");return}
        val m=JSONObject().put("v",1).put("seq",++seq).put("session",session).put("type",type)
        if(control.isNotEmpty()) m.put("control",control)
        if(action.isNotEmpty()) m.put("action",action)
        if(type=="move") m.put("dx",dx.coerceIn(-2000,2000)).put("dy",dy.coerceIn(-2000,2000))
        if(type=="scroll") m.put("amount",amount)
        if(socket?.send(m.toString()) != true) disconnect("Input send failed")
    }
    @Synchronized fun disconnect(message: String="Disconnected") {
        generation++; heartbeat?.cancel(); heartbeat=null; session=""; seq=0
        socket?.cancel(); socket=null
        client?.connectionPool?.evictAll(); client?.dispatcher?.executorService?.shutdown(); client=null
        mutable.value=ConnectionState(message=message)
    }
}
