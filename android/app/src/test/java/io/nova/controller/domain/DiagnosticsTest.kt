package io.nova.controller.domain

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class DiagnosticsTest {
    @Test fun exportedReportContainsOnlyTheReviewedSupportFields() {
        val report=JSONObject(DiagnosticSummary("0.4.0-beta.1",9,35,true,false,15,3,true,true).json())
        assertEquals(setOf("schemaVersion","platform","appVersion","releaseCode","androidApi","connected","inputEnabledOnPc","roundTripMs","savedLayoutCount","gyroscopeAvailable","remembersPc"),report.keys().asSequence().toSet())
        assertEquals(15,report.getInt("roundTripMs"));assertFalse(report.getBoolean("inputEnabledOnPc"))
        assertTrue(JSONObject(DiagnosticSummary("0.4.0-beta.1",9,35,false,false,null,0,false,false).json()).isNull("roundTripMs"))
        assertTrue(runCatching {DiagnosticSummary("untrusted\"content",9,35,false,false,null,0,false,false).json()}.isFailure)
    }
}
