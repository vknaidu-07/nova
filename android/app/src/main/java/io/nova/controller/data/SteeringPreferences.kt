package io.nova.controller.data

import android.content.SharedPreferences
import io.nova.controller.domain.SteeringKeys
import io.nova.controller.domain.SteeringSettings

fun SharedPreferences.readSteeringSettings(): SteeringSettings = try {
    SteeringSettings(
        getFloat("steering-turn", 12f), getFloat("steering-dead-zone", 4f),
        getBoolean("steering-inverted", false),
        SteeringKeys.entries.firstOrNull {it.name == getString("steering-keys", "AD")} ?: SteeringKeys.AD,
    ).validate()
} catch (_: RuntimeException) {SteeringSettings()}

fun SharedPreferences.saveSteeringSettings(settings: SteeringSettings) {
    settings.validate()
    edit().putFloat("steering-turn", settings.turnDegrees).putFloat("steering-dead-zone", settings.deadZoneDegrees)
        .putBoolean("steering-inverted", settings.inverted).putString("steering-keys", settings.keys.name).apply()
}
