package io.nova.controller.data

import java.net.InetAddress
import java.net.Socket
import javax.net.SocketFactory

/** Disable small-write TCP batching before OkHttp connects; TLS/pinning stay unchanged. */
internal class LowLatencySocketFactory: SocketFactory() {
    private val delegate=SocketFactory.getDefault()
    private fun tune(socket: Socket)=socket.apply {tcpNoDelay=true}
    override fun createSocket(): Socket=tune(delegate.createSocket())
    override fun createSocket(host: String,port: Int): Socket=tune(delegate.createSocket(host,port))
    override fun createSocket(host: String,port: Int,localHost: InetAddress,localPort: Int): Socket=tune(delegate.createSocket(host,port,localHost,localPort))
    override fun createSocket(host: InetAddress,port: Int): Socket=tune(delegate.createSocket(host,port))
    override fun createSocket(host: InetAddress,port: Int,localHost: InetAddress,localPort: Int): Socket=tune(delegate.createSocket(host,port,localHost,localPort))
}
