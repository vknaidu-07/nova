package io.nova.controller.domain

import org.junit.Assert.*
import org.junit.Test

class AppReleaseTest {
    @Test fun formerDefaultMigratesButCustomSourcesStayIntact() {
        val current="https://novacontroller.vercel.app/downloads/latest.json"
        assertEquals(current,effectiveUpdateSource(null,current))
        assertEquals(current,effectiveUpdateSource("",current))
        assertEquals(current,effectiveUpdateSource("https://nova-vknaidu-07s-projects.vercel.app/downloads/latest.json",current))
        val custom="https://updates.example.com/nova.json"
        assertEquals(custom,effectiveUpdateSource(custom,current))
    }
    private val valid=AppRelease(5,"0.3.1","https://downloads.example.com/NOVA-0.3.1.apk",26,"Smoother controls")
    @Test fun validReleaseRoundTripsAndOnlyOffersNewCompatibleVersions() {
        assertEquals(valid,AppRelease.decode(valid.encode()))
        assertTrue(valid.isUpdateFor(4,35))
        assertFalse(valid.isUpdateFor(5,35));assertFalse(valid.isUpdateFor(6,35))
        assertFalse(valid.copy(minSdk=36).isUpdateFor(4,35))
    }
    @Test fun rejectsUnsafeDownloadAddresses() {
        listOf("http://example.com/a.apk","file:///data/a.apk","intent://a","https://user:password@example.com/a.apk","https://example.com/a#fragment").forEach {url->
            assertThrows(IllegalArgumentException::class.java){secureUpdateUrl(url)}
        }
    }
    @Test fun rejectsWrongPackageUnknownSchemaAndInvalidFields() {
        listOf(valid.encode().replace("io.nova.controller","another.app"),valid.encode().replace("\"schemaVersion\":1","\"schemaVersion\":2"),
            valid.copy(versionCode=0).encode(),valid.copy(versionName="").encode(),valid.copy(minSdk=0).encode(),valid.copy(notes="a".repeat(4001)).encode()
        ).forEach {json->assertThrows(IllegalArgumentException::class.java){AppRelease.decode(json)}}
    }
    @Test fun rejectsOversizedResponses() {
        assertThrows(IllegalArgumentException::class.java){AppRelease.decode(" ".repeat(32769))}
    }
    @Test fun rejectsExcessivelyNestedJsonBeforeParsing() {
        assertThrows(IllegalArgumentException::class.java){AppRelease.decode("{\"nested\":"+"[".repeat(100)+"0"+"]".repeat(100)+"}")}
    }
}
