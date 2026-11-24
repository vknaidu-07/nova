package io.nova.controller

import android.os.Debug
import androidx.test.platform.app.InstrumentationRegistry
import io.nova.controller.data.InputPacketEncoder
import io.nova.controller.data.LowLatencySocketFactory
import okhttp3.*
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.net.ssl.*

/** Opt-in, repeatable input benchmarks. Does not inject Windows input or alter pairing UI. */
class InputPerformanceTest {
    private val args=InstrumentationRegistry.getArguments()
    private fun stats(values: List<Double>): JSONObject {
        val sorted=values.sorted();val mean=sorted.average()
        fun p(q: Double)=sorted[(kotlin.math.ceil(sorted.size*q).toInt()-1).coerceIn(sorted.indices)]
        return JSONObject().put("count",sorted.size).put("p50",p(.5)).put("p95",p(.95)).put("p99",p(.99)).put("max",sorted.last()).put("mean",mean)
            .put("jitterStdDev",kotlin.math.sqrt(sorted.sumOf {(it-mean)*(it-mean)}/sorted.size))
    }
    private fun report(name: String,result: JSONObject) {
        val bundle=android.os.Bundle();bundle.putString("NOVA_PERF_$name",result.toString())
        InstrumentationRegistry.getInstrumentation().sendStatus(0,bundle)
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        context.openFileOutput("input-perf-$name.json",0).use {it.write(result.toString(2).toByteArray())}
    }
    @Test fun physicalTouchSamplingCapture() {
        assumeTrue(args.getString("novaTouch")=="1")
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val intent=android.content.Intent().setClassName(instrumentation.targetContext.packageName,"io.nova.controller.MainActivity").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        val activity=instrumentation.startActivitySync(intent)
        val samples=java.util.Collections.synchronizedList(mutableListOf<Long>())
        val ages=java.util.Collections.synchronizedList(mutableListOf<Double>())
        var historical=0;var delivered=0;var observed:ControllerSurface?=null
        val unbuffered=args.getString("novaUnbuffered")=="1"
        fun find(view:android.view.View):ControllerSurface? {
            if(view is ControllerSurface)return view
            if(view is android.view.ViewGroup)for(i in 0 until view.childCount){find(view.getChildAt(i))?.let{return it}}
            return null
        }
        val until=android.os.SystemClock.uptimeMillis()+45_000
        try {
            while(android.os.SystemClock.uptimeMillis()<until) {
                instrumentation.runOnMainSync {
                    val surface=find(activity.window.decorView)
                    surface?.unbufferedInput=unbuffered
                    if(surface!==observed){observed?.sampleObserver=null;observed=surface
                        surface?.sampleObserver=InputSampleObserver {sample,received,history->samples.add(sample);ages.add((received-sample).toDouble());if(history)historical++ else delivered++}
                    }
                }
                Thread.sleep(100)
            }
        } finally {instrumentation.runOnMainSync {observed?.sampleObserver=null}}
        val ordered=samples.distinct().sorted();val intervals=ordered.zipWithNext {a,b->(b-a).toDouble()}.filter {it>0&&it<100}
        check(intervals.size>=30){"Not enough physical touch samples; no sampling-rate claim is possible"}
        report("touch",JSONObject().put("unbufferedRequested",unbuffered).put("source","physical MotionEvents, no synthesized touch").put("samples",samples.size).put("deliveredBatches",delivered).put("historicalSamples",historical)
            .put("sampleIntervalsMs",stats(intervals)).put("deliveryAgeMs",stats(ages.toList())).put("timestampResolutionMs",1))
    }
    @Test fun serializationBenchmark() {
        assumeTrue(args.getString("novaPerf")=="1")
        val session="0123456789abcdef0123456789abcdef"
        fun original(seq: Long)=JSONObject().put("v",1).put("seq",seq).put("session",session).put("type","move").put("dx",3).put("dy",-2).toString()
        fun optimized(seq: Long)=InputPacketEncoder.encode(seq,session,"move",dx=3,dy=-2)
        val variants=listOf("JSONObject" to ::original,"direct_json" to ::optimized)
        val results=JSONObject()
        // Alternate rounds to reduce warm-up / thermal / ordering bias.
        for((name,fn) in variants){repeat(3000){fn(it.toLong())}}
        for(round in 0..3)for((name,fn) in if(round%2==0)variants else variants.reversed()) {
            val times=ArrayList<Double>(10000);val cpu=Debug.threadCpuTimeNanos();val start=System.nanoTime()
            val before=Debug.getRuntimeStat("art.gc.bytes-allocated")?.toLongOrNull()
            repeat(10000){val t=System.nanoTime();fn(it.toLong());times.add((System.nanoTime()-t)/1000.0)}
            val after=Debug.getRuntimeStat("art.gc.bytes-allocated")?.toLongOrNull()
            results.put("${name}_$round",JSONObject().put("latencyUs",stats(times)).put("cpuMs",(Debug.threadCpuTimeNanos()-cpu)/1e6)
                .put("wallMs",(System.nanoTime()-start)/1e6).put("allocatedBytesPerOp",if(before!=null&&after!=null)(after-before)/10000.0 else JSONObject.NULL))
        }
        report("serialization",results)
    }
    @Test fun isolatedTransportFloorProbes() {
        val host=args.getString("novaProbeHost");assumeTrue(host!=null)
        val pin=args.getString("novaProbePin")!!
        val trust=object:X509TrustManager {
            override fun getAcceptedIssuers()=emptyArray<X509Certificate>()
            override fun checkClientTrusted(chain:Array<X509Certificate>,authType:String){throw java.security.cert.CertificateException()}
            override fun checkServerTrusted(chain:Array<X509Certificate>,authType:String){
                require(chain.isNotEmpty());chain[0].checkValidity()
                require(MessageDigest.getInstance("SHA-256").digest(chain[0].encoded).joinToString(""){"%02X".format(it)}==pin)
            }
        }
        val tls=SSLContext.getInstance("TLS").apply {init(null,arrayOf(trust),SecureRandom())}
        val output=JSONObject().put("kind","isolated transport floors; excludes production validation, pairing and input execution")
        val tcpTimes=ArrayList<Double>()
        (tls.socketFactory.createSocket() as SSLSocket).use {socket->
            socket.tcpNoDelay=true;socket.soTimeout=3000;socket.connect(java.net.InetSocketAddress(host,47779),5000);socket.startHandshake()
            val reader=java.io.DataInputStream(socket.inputStream);val writer=socket.outputStream;val payload=ByteArray(32);val response=ByteArray(32)
            for(i in 0 until 330){java.nio.ByteBuffer.wrap(payload).putInt(i);val start=System.nanoTime();writer.write(payload);writer.flush();reader.readFully(response)
                check(payload.contentEquals(response));if(i>=30)tcpTimes.add((System.nanoTime()-start)/1e6);Thread.sleep(8)
            }
        }
        output.put("raw_pinned_tls_binary_rttMs",stats(tcpTimes))
        val keyText=args.getString("novaUdpKey")!!;val key=ByteArray(keyText.length/2){keyText.substring(it*2,it*2+2).toInt(16).toByte()}
        val secret=javax.crypto.spec.SecretKeySpec(key,"AES");val encrypt=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");val decrypt=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        val udpTimes=ArrayList<Double>();var lost=0;var stale=0;val examples=org.json.JSONArray()
        java.net.DatagramSocket().use {socket->
            socket.connect(java.net.InetAddress.getByName(host),47780);socket.soTimeout=500
            val nonce=ByteArray(12).apply {SecureRandom().nextBytes(this)};val plain=ByteArray(32);val incoming=ByteArray(60)
            for(i in 0 until 330){
                java.nio.ByteBuffer.wrap(nonce,4,8).putLong(i.toLong());java.nio.ByteBuffer.wrap(plain).putInt(i)
                val start=System.nanoTime();encrypt.init(javax.crypto.Cipher.ENCRYPT_MODE,secret,javax.crypto.spec.GCMParameterSpec(128,nonce))
                val bytes=nonce+encrypt.doFinal(plain);socket.send(java.net.DatagramPacket(bytes,bytes.size))
                try {
                    val deadline=System.nanoTime()+500_000_000L
                    while(true){
                        socket.soTimeout=((deadline-System.nanoTime())/1_000_000).coerceIn(1,500).toInt()
                        val packet=java.net.DatagramPacket(incoming,incoming.size);socket.receive(packet)
                        decrypt.init(javax.crypto.Cipher.DECRYPT_MODE,secret,javax.crypto.spec.GCMParameterSpec(128,incoming.copyOfRange(0,12)))
                        val reply=decrypt.doFinal(incoming,12,packet.length-12)
                        val echoed=java.nio.ByteBuffer.wrap(reply).getInt(0)
                        if(echoed!=i){stale++;if(examples.length()<8)examples.put(JSONObject().put("sent",i).put("echoed",echoed));if(System.nanoTime()>=deadline)throw java.net.SocketTimeoutException();continue}
                        if(i>=30)udpTimes.add((System.nanoTime()-start)/1e6)
                        break
                    }
                }catch(_:java.net.SocketTimeoutException){lost++;if(lost>=10)break}
                Thread.sleep(8)
            }
        }
        output.put("aes_gcm_udp_rttMs",if(udpTimes.isEmpty())JSONObject.NULL else stats(udpTimes)).put("udpTimeouts",lost).put("udpStaleReplies",stale).put("staleExamples",examples)
        key.fill(0);report("transport-probes",output)
    }
    @Test fun wifiProductionPipelineBenchmark() {
        val host=args.getString("novaHost");assumeTrue(host!=null)
        val pin=args.getString("novaPin")!!;val code=args.getString("novaCode")!!
        val trust=object:X509TrustManager {
            override fun getAcceptedIssuers()=emptyArray<X509Certificate>()
            override fun checkClientTrusted(chain: Array<X509Certificate>,authType: String){throw java.security.cert.CertificateException()}
            override fun checkServerTrusted(chain: Array<X509Certificate>,authType: String){
                require(chain.isNotEmpty());chain[0].checkValidity()
                val actual=MessageDigest.getInstance("SHA-256").digest(chain[0].encoded).joinToString(""){"%02X".format(it)}
                require(actual==pin){"Benchmark certificate mismatch"}
            }
        }
        val tls=SSLContext.getInstance("TLS").apply {init(null,arrayOf(trust),SecureRandom())}
        val queue=LinkedBlockingQueue<String>()
        val client=OkHttpClient.Builder().socketFactory(if(args.getString("novaNoDelay")=="1")LowLatencySocketFactory() else javax.net.SocketFactory.getDefault()).sslSocketFactory(tls.socketFactory,trust).hostnameVerifier {_,s->
            (s.peerCertificates.firstOrNull() as? X509Certificate)?.let {MessageDigest.getInstance("SHA-256").digest(it.encoded).joinToString(""){b->"%02X".format(b)}==pin}==true
        }.connectTimeout(5,TimeUnit.SECONDS).build()
        val ws=client.newWebSocket(Request.Builder().url("wss://$host/controller").build(),object:WebSocketListener(){
            override fun onOpen(ws:WebSocket,response:Response){ws.send(JSONObject().put("v",1).put("type","pair").put("name","NOVA input benchmark sink").put("code",code).toString())}
            override fun onMessage(ws:WebSocket,text:String){queue.offer(text)}
            override fun onFailure(ws:WebSocket,t:Throwable,response:Response?){queue.offer(JSONObject().put("error",t.toString()).toString())}
        })
        try {
            val hello=JSONObject(queue.poll(10,TimeUnit.SECONDS)?:error("Benchmark host unreachable"));val session=hello.getString("session")
            Thread.sleep(30) // The test host arms its sink after connection. No OS backend exists.
            fun packet(seq: Long,type: String): String {
                if(args.getString("novaEncoding")=="original") {
                    val m=JSONObject().put("v",1).put("seq",seq).put("session",session).put("type",type)
                    if(type=="move")m.put("dx",1).put("dy",-1)
                    return m.toString()
                }
                return InputPacketEncoder.encode(seq,session,type,dx=1,dy=-1)
            }
            if(args.getString("novaStream")=="1") {
                val count=args.getString("novaCount")?.toInt()?:900
                val latencies=ArrayList<Double>();val enqueue=ArrayList<Double>();val gaps=ArrayList<Double>();val pending=mutableMapOf<Long,Long>()
                var seq=0L;var last=0L;var maxQueue=0L;val wall=System.nanoTime();val cpu=Debug.threadCpuTimeNanos()
                check(ws.send(InputPacketEncoder.encode(++seq,session,"press","benchmark-held","mouse:left")))
                fun drain(){while(true){val text=queue.poll()?:break;val reply=JSONObject(text);val started=pending.remove(reply.getLong("seq"))?:error("Unexpected barrier")
                    latencies.add((System.nanoTime()-started)/1e6)}}
                for(i in 0 until count){
                    val start=System.nanoTime();if(last!=0L)gaps.add((start-last)/1e6);last=start
                    // Deterministic slow/fast/reversal/circular-like delta mix, not synthetic OS input.
                    check(ws.send(InputPacketEncoder.encode(++seq,session,"move",dx=(i%17)-8,dy=((i/17)%17)-8)))
                    enqueue.add((System.nanoTime()-start)/1000.0)
                    if(i%90==0){val ping=++seq;pending[ping]=System.nanoTime();check(ws.send(InputPacketEncoder.encode(ping,session,"heartbeat")))}
                    maxQueue=maxOf(maxQueue,ws.queueSize());drain();Thread.sleep(11)
                }
                check(ws.send(InputPacketEncoder.encode(++seq,session,"release","benchmark-held")))
                val final=++seq;pending[final]=System.nanoTime();check(ws.send(InputPacketEncoder.encode(final,session,"heartbeat")))
                val until=System.nanoTime()+5_000_000_000L
                while(pending.isNotEmpty()){check(System.nanoTime()<until){"Streaming barriers timed out"};drain();Thread.sleep(1)}
                report("wifi",JSONObject().put("kind","90Hz paced streaming to production sink, periodic barrier RTT").put("rttMs",stats(latencies)).put("enqueueUs",stats(enqueue))
                    .put("sampleGapsMs",stats(gaps)).put("sentMoves",count).put("maxQueuedBytes",maxQueue).put("wallSeconds",(System.nanoTime()-wall)/1e9)
                    .put("threadCpuMs",(Debug.threadCpuTimeNanos()-cpu)/1e6).put("timeoutCount",0))
                return
            }
            var seq=0L;val rtt=ArrayList<Double>();val sends=ArrayList<Double>();val gaps=ArrayList<Double>();var last=0L;var maxQueue=0L
            val count=args.getString("novaCount")?.toInt()?:600
            val interval=args.getString("novaIntervalMs")?.toLong()?:8L
            val wall=System.nanoTime();val cpu=Debug.threadCpuTimeNanos()
            for(i in -50 until count) {
                val start=System.nanoTime();if(last!=0L&&i>=0)gaps.add((start-last)/1e6);last=start
                val s=System.nanoTime();check(ws.send(packet(++seq,"move")))
                check(ws.send(packet(++seq,"heartbeat")));if(i>=0)sends.add((System.nanoTime()-s)/1000.0)
                val pong=JSONObject(queue.poll(5,TimeUnit.SECONDS)?:error("Benchmark pong timed out"));check(pong.getLong("seq")==seq)
                if(i>=0)rtt.add((System.nanoTime()-start)/1e6)
                maxQueue=maxOf(maxQueue,ws.queueSize());if(interval>0)Thread.sleep(interval)
            }
            report("wifi",JSONObject().put("kind","move_plus_heartbeat_barrier_RTT_not_one_way_latency").put("rttMs",stats(rtt)).put("enqueueUs",stats(sends))
                .put("sampleGapsMs",stats(gaps)).put("maxQueuedBytes",maxQueue).put("completed",count).put("timeoutCount",0)
                .put("wallSeconds",(System.nanoTime()-wall)/1e9).put("threadCpuMs",(Debug.threadCpuTimeNanos()-cpu)/1e6))
        }finally{ws.cancel();client.connectionPool.evictAll();client.dispatcher.executorService.shutdown()}
    }
}
