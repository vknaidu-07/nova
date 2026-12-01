package io.nova.controller.domain

import io.nova.controller.data.ProfileJson
import io.nova.controller.data.checkJsonDepth
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import java.security.MessageDigest

data class PresetEntry(val id: String,val title: String,val description: String,val url: String,val sha256: String,val bytes: Int,val minAppCode: Int) {
    fun validate(): PresetEntry {
        require(id.matches(Regex("[a-z0-9-]{1,64}")))
        require(title.isNotBlank() && title.length<=80 && title.none {it.isISOControl()})
        require(description.length<=600 && description.none {it.isISOControl() && it!='\n'})
        require(sha256.matches(Regex("[0-9a-f]{64}")) && bytes in 1..262144 && minAppCode>0)
        val parsed=url.toHttpUrlOrNull()
        require(url.length<=2048 && parsed!=null && parsed.isHttps && parsed.host=="nova-vknaidu-07s-projects.vercel.app" && parsed.port==443 && parsed.username.isEmpty() && parsed.password.isEmpty() && parsed.query==null && parsed.fragment==null)
        require(parsed.encodedPath.matches(Regex("/downloads/presets/[a-z0-9-]+-[0-9a-f]{64}\\.nova\\.json")))
        require(parsed.encodedPath.endsWith("-$sha256.nova.json"))
        return this
    }
}
object PresetCatalog {
    const val URL="https://nova-vknaidu-07s-projects.vercel.app/downloads/presets/catalog.json"
    fun decode(text: String): List<PresetEntry> {
        require(text.toByteArray().size<=32768) {"Preset catalog is too large"};checkJsonDepth(text)
        val root=JSONObject(text);require(root.getInt("schemaVersion")==1)
        val entries=root.getJSONArray("presets");require(entries.length() in 0..64)
        return (0 until entries.length()).map {i->
            val p=entries.getJSONObject(i);require(p.getString("output")=="keyboardMouse") {"This preset needs a newer input mode"}
            val bytes=p.getLong("bytes");val code=p.getLong("minAppCode")
            require(bytes in 1..262144 && code in 1..Int.MAX_VALUE.toLong())
            PresetEntry(p.getString("id"),p.getString("title"),p.getString("description"),p.getString("url"),p.getString("sha256"),bytes.toInt(),code.toInt()).validate()
        }.also {require(it.map {p->p.id}.distinct().size==it.size) {"Duplicate preset IDs"}}
    }
    fun verify(entry: PresetEntry,bytes: ByteArray): Profile {
        entry.validate();require(bytes.size==entry.bytes) {"Preset size does not match its catalog"}
        val hash=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {"%02x".format(it)}
        require(hash==entry.sha256) {"Preset verification failed · refresh the catalog"}
        return ProfileJson.decode(bytes.toString(Charsets.UTF_8))
    }
}
