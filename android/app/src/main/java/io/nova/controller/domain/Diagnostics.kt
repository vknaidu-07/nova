package io.nova.controller.domain

/** Deliberately excludes names, addresses, credentials, layouts, bindings and input events. */
data class DiagnosticSummary(val version: String,val releaseCode: Int,val apiLevel: Int,val connected: Boolean,val armed: Boolean,val rttMs: Long?,val layoutCount: Int,val gyroAvailable: Boolean,val rememberedPc: Boolean) {
    fun json(): String {
        require(version.matches(Regex("[A-Za-z0-9.+-]{1,80}")))
        require(releaseCode>0 && apiLevel>0 && layoutCount>=0)
        return """
            {
              "schemaVersion": 1,
              "platform": "android",
              "appVersion": "$version",
              "releaseCode": $releaseCode,
              "androidApi": $apiLevel,
              "connected": $connected,
              "inputEnabledOnPc": $armed,
              "roundTripMs": ${rttMs?.coerceIn(0,60000) ?: "null"},
              "savedLayoutCount": $layoutCount,
              "gyroscopeAvailable": $gyroAvailable,
              "remembersPc": $rememberedPc
            }
        """.trimIndent()
    }
}
