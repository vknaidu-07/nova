package io.nova.controller.domain

import io.nova.controller.data.ProfileJson
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.security.MessageDigest

class PresetCatalogTest {
    private val bytes=ProfileJson.encode(newCustomProfile("catalog-fixture")).toByteArray()
    private val hash=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {"%02x".format(it)}
    private fun entry()=JSONObject().put("id","example").put("title","Example layout").put("description","Optional controls")
        .put("output","keyboardMouse").put("minAppCode",8).put("bytes",bytes.size).put("sha256",hash)
        .put("url","https://nova-vknaidu-07s-projects.vercel.app/downloads/presets/example-$hash.nova.json")
    private fun catalog(vararg entries: JSONObject)=JSONObject().put("schemaVersion",1).put("presets",JSONArray(entries.toList())).toString()
    @Test fun verifiedPresetRoundTripsWithoutChangingItsSource() {
        val entry=PresetCatalog.decode(catalog(entry())).single()
        val profile=PresetCatalog.verify(entry,bytes)
        assertEquals("catalog-fixture",profile.id);assertEquals(1,profile.layers.single().controls.size)
        assertEquals("catalog-fixture",newCustomProfile("catalog-fixture").id)
    }
    @Test fun modifiedOrTruncatedPresetCannotBeInstalled() {
        val entry=PresetCatalog.decode(catalog(entry())).single()
        val changed=bytes.clone();changed[0]=(changed[0].toInt() xor 1).toByte()
        assertTrue(runCatching {PresetCatalog.verify(entry,changed)}.isFailure)
        assertTrue(runCatching {PresetCatalog.verify(entry,bytes.copyOf(bytes.size-1))}.isFailure)
    }
    @Test fun catalogRejectsForeignOriginsCredentialsAndMutablePaths() {
        val url=entry().getString("url")
        for(invalid in listOf(url.replace("https:","http:"),url.replace("nova-vknaidu-07s-projects.vercel.app","evil.example"),url+"?x=1",url+"#x",url.replace("https://","https://user@"),url.substringBeforeLast('/')+"/example.nova.json"))
            assertTrue(runCatching {PresetCatalog.decode(catalog(entry().put("url",invalid)))}.isFailure)
    }
    @Test fun duplicateIdsAndOversizedOrMalformedMetadataAreRejected() {
        assertTrue(runCatching {PresetCatalog.decode(catalog(entry(),entry()))}.isFailure)
        for(p in listOf(entry().put("bytes",0),entry().put("bytes",Long.MAX_VALUE),entry().put("sha256","bad"),entry().put("minAppCode",0)))
            assertTrue(runCatching {PresetCatalog.decode(catalog(p))}.isFailure)
        assertTrue(runCatching {PresetCatalog.decode(" ".repeat(32769))}.isFailure)
    }
    @Test fun actualPublishedCatalogAndProfileBytesMatchAndroidContract() {
        val directory=java.io.File(checkNotNull(System.getProperty("novaRepoRoot")),"website/public/downloads/presets")
        val entries=PresetCatalog.decode(java.io.File(directory,"catalog.json").readText())
        assertEquals(2,entries.size)
        entries.forEach {entry->
            val file=java.io.File(directory,java.net.URI(entry.url).path.substringAfterLast('/'))
            assertEquals(1,PresetCatalog.verify(entry,file.readBytes()).version)
        }
    }
}
