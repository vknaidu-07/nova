package io.nova.controller.domain

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import io.nova.controller.data.checkJsonDepth

// Migrate only NOVA's former default. Keep an explicitly configured custom source.
fun effectiveUpdateSource(saved: String?,defaultSource: String): String =
    saved?.takeIf {it.isNotBlank() && it!="https://nova-vknaidu-07s-projects.vercel.app/downloads/latest.json"} ?: defaultSource

fun secureUpdateUrl(value: String): String {
    val url=value.toHttpUrlOrNull()
    require(value.length<=2048 && url!=null && url.isHttps && url.username.isEmpty() && url.password.isEmpty() && url.fragment==null) {"Enter a valid HTTPS update address"}
    return url.toString()
}

data class AppRelease(val versionCode: Int,val versionName: String,val apkUrl: String,val minSdk: Int,val notes: String) {
    fun isUpdateFor(installedCode: Int,sdk: Int)=versionCode>installedCode && minSdk<=sdk
    fun encode(): String=JSONObject().put("schemaVersion",1).put("packageId","io.nova.controller")
        .put("versionCode",versionCode).put("versionName",versionName).put("apkUrl",apkUrl)
        .put("minSdk",minSdk).put("notes",notes).toString()
    companion object {
        fun decode(text: String): AppRelease {
            require(text.toByteArray().size<=32768) {"Update information is too large"}
            checkJsonDepth(text)
            val json=JSONObject(text)
            require(json.getInt("schemaVersion")==1 && json.getString("packageId")=="io.nova.controller") {"This update is not for NOVA"}
            val code=json.getLong("versionCode")
            require(code in 1..Int.MAX_VALUE.toLong()) {"Invalid release version"}
            val name=json.getString("versionName");require(name.isNotBlank() && name.length<=80)
            val sdk=json.getInt("minSdk");require(sdk in 26..1000)
            val notes=json.optString("notes","");require(notes.length<=4000)
            return AppRelease(code.toInt(),name,secureUpdateUrl(json.getString("apkUrl")),sdk,notes)
        }
    }
}
