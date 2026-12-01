package io.nova.controller.data

import android.content.SharedPreferences
import io.nova.controller.domain.AimSettings

fun SharedPreferences.readAimSettings(): AimSettings=try {
    AimSettings(getFloat("aim-sensitivity",12f),getFloat("aim-dead-zone",.35f),getFloat("aim-smoothing",8f),getBoolean("aim-invert-x",false),getBoolean("aim-invert-y",false)).validate()
}catch(_: RuntimeException){AimSettings()}
fun SharedPreferences.saveAimSettings(value: AimSettings) {
    value.validate();edit().putFloat("aim-sensitivity",value.sensitivity).putFloat("aim-dead-zone",value.deadZoneDps).putFloat("aim-smoothing",value.smoothingMs).putBoolean("aim-invert-x",value.invertX).putBoolean("aim-invert-y",value.invertY).apply()
}
