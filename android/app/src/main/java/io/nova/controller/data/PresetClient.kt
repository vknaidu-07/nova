package io.nova.controller.data

import android.content.Context
import io.nova.controller.domain.*
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

class PresetClient(context: Context) {
    private val directory=File(context.cacheDir,"nova-presets")
    private val http=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).callTimeout(15,TimeUnit.SECONDS).connectTimeout(8,TimeUnit.SECONDS).readTimeout(8,TimeUnit.SECONDS).build()
    fun cachedCatalog(): List<PresetEntry>? = runCatching {
        val file=File(directory,"catalog.json");require(file.length() in 1..32768);PresetCatalog.decode(file.readText())
    }.getOrNull()
    fun catalog(): List<PresetEntry> {
        val data=fetch(PresetCatalog.URL,32768);val entries=PresetCatalog.decode(data.toString(Charsets.UTF_8))
        cache("catalog.json",data)
        directory.listFiles()?.filter {it.name.matches(Regex("[0-9a-f]{64}\\.json")) && entries.none {p->it.name==p.sha256+".json"}}?.forEach {it.delete()}
        return entries
    }
    fun profile(entry: PresetEntry): Profile {
        entry.validate()
        val file=File(directory,entry.sha256+".json")
        if(file.exists() && file.length()==entry.bytes.toLong())runCatching {PresetCatalog.verify(entry,file.readBytes())}.getOrNull()?.let {return it}
        val data=fetch(entry.url,262144);val profile=PresetCatalog.verify(entry,data);cache(file.name,data);return profile
    }
    private fun fetch(url: String,limit: Int): ByteArray {
        http.newCall(Request.Builder().url(url).header("Cache-Control","no-cache").build()).execute().use {response->
            check(response.code==200) {"Preset service unavailable · try again later"}
            val body=checkNotNull(response.body);require(body.contentLength()<=limit)
            return body.byteStream().use {input->
                val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(4096)
                while(true){val count=input.read(buffer);if(count<0)break;require(output.size()+count<=limit) {"Preset download is too large"};output.write(buffer,0,count)}
                output.toByteArray()
            }
        }
    }
    private fun cache(name: String,bytes: ByteArray) {
        runCatching {directory.mkdirs();val temporary=File(directory,"$name.tmp");temporary.writeBytes(bytes);temporary.renameTo(File(directory,name))}
    }
}
