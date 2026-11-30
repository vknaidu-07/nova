package io.nova.controller.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.*
import java.util.UUID

// A reply supplies an address only. The connection still checks the saved TLS pin.
class PcDiscovery(private val context: Context) {
    suspend fun find(pc: TrustedPc): List<String> = withContext(Dispatchers.IO) {
        val found=linkedSetOf<String>()
        try {
            val cm=context.getSystemService(ConnectivityManager::class.java)
            val network=cm.allNetworks.firstOrNull {n->cm.getNetworkCapabilities(n)?.let {it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)}==true}
            val nonce=UUID.randomUUID().toString().replace("-","")
            val request=JSONObject().put("v",1).put("type","nova-discover").put("pin",pc.pin).put("nonce",nonce).toString().toByteArray()
            DatagramSocket(null).use {socket->
                network?.bindSocket(socket)
                socket.bind(InetSocketAddress(0));socket.broadcast=true;socket.soTimeout=200
                val destinations=linkedSetOf(InetAddress.getByName("255.255.255.255"))
                NetworkInterface.getNetworkInterfaces()?.toList()?.filter {it.isUp && !it.isLoopback}?.flatMap {it.interfaceAddresses}?.mapNotNull {it.broadcast}?.let(destinations::addAll)
                destinations.take(8).forEach {ip->try {socket.send(DatagramPacket(request,request.size,ip,47778))} catch(_: Exception) {}}
                val end=System.nanoTime()+800_000_000L
                var received=0
                while(System.nanoTime()<end && received<16) {
                    val p=DatagramPacket(ByteArray(513),513)
                    try {
                        socket.receive(p);received++
                        if(p.length>512 || p.address !is Inet4Address || !p.address.isSiteLocalAddress)continue
                        val m=JSONObject(String(p.data,0,p.length,Charsets.UTF_8));val port=m.optInt("port")
                        if(m.optInt("v")==1 && m.optString("type")=="nova-found" && m.optString("pin")==pc.pin && m.optString("nonce")==nonce && port in 1..65535)
                            found.add("${p.address.hostAddress}:$port")
                    } catch(_: SocketTimeoutException) {} catch(_: Exception) {break}
                }
            }
        } catch(_: Exception) { /* The remembered address remains a fallback when discovery is blocked. */ }
        (found.take(4)+pc.host).distinct()
    }
}
