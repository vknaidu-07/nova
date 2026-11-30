package io.nova.controller.data

import io.nova.controller.domain.AppRelease
import io.nova.controller.domain.secureUpdateUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class AppUpdateClient {
    private val client=OkHttpClient.Builder().callTimeout(15,TimeUnit.SECONDS)
        .connectTimeout(8,TimeUnit.SECONDS).readTimeout(8,TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()

    // Called on Dispatchers.IO, never on the controller/touch input path.
    fun check(source: String): AppRelease {
        val request=Request.Builder().url(secureUpdateUrl(source)).header("Accept","application/json").header("Cache-Control","no-cache").build()
        client.newCall(request).execute().use {response->
            check(response.isSuccessful) {"Update server unavailable (${response.code})"}
            val body=checkNotNull(response.body) {"Empty update response"}
            require(body.contentLength()<=32768) {"Update information is too large"}
            val bytes=body.byteStream().use {input->
                val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(4096)
                while(true) {
                    val count=input.read(buffer);if(count<0)break
                    require(output.size()+count<=32768) {"Update information is too large"}
                    output.write(buffer,0,count)
                }
                output.toByteArray()
            }
            require(bytes.size<=32768) {"Update information is too large"}
            return AppRelease.decode(bytes.toString(Charsets.UTF_8))
        }
    }
}
