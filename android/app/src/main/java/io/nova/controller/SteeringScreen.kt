package io.nova.controller

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import io.nova.controller.domain.*
import kotlin.math.roundToInt

@Composable fun SteeringScreen(
    steering: GyroSteering, settings: SteeringSettings, connected: Boolean,
    onSettings: (SteeringSettings) -> Unit, onClose: () -> Unit, onStart: () -> Unit, onConnect: () -> Unit,
) {
    val status by steering.state.collectAsState()
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(NovaPalette.Background).safeDrawingPadding().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Motion steering", style = MaterialTheme.typography.headlineSmall)
                Text("Turn your phone like a steering wheel", style = MaterialTheme.typography.bodySmall, color = NovaPalette.Muted)
            }
            TextButton(onClick = onClose) {Text("Close")}
        }
        Row(Modifier.weight(1f).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(.9f).fillMaxHeight().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                SteeringWheel(status, Modifier.size(160.dp))
                Text(if (status.available) "${status.angle.roundToInt()}° · ${directionLabel(status.direction)}" else "Sensor unavailable", style = MaterialTheme.typography.titleMedium)
                Text(status.message, style = MaterialTheme.typography.bodySmall, color = NovaPalette.Muted)
                TextButton(enabled = status.available, onClick = {steering.recenter()}) {Text("Set center")}
                Text("Hold your phone comfortably and still. This position becomes straight ahead.", style = MaterialTheme.typography.bodySmall, color = NovaPalette.Muted)
                if (!status.available) Text("Your phone does not provide a supported motion sensor. Your touch controls still work.", style = MaterialTheme.typography.bodySmall, color = NovaPalette.Waiting)
            }
            Column(Modifier.weight(1.1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Steering keys", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SteeringKeys.entries.forEach {keys ->
                        FilledTonalButton(onClick = {onSettings(settings.copy(keys = keys))}, modifier = Modifier.semantics {selected = settings.keys == keys}, colors = ButtonDefaults.filledTonalButtonColors(containerColor = if (settings.keys == keys) NovaPalette.Selection else NovaPalette.Raised, contentColor = if (settings.keys == keys) NovaPalette.Text else NovaPalette.Muted)) {Text(keys.label)}
                    }
                }
                Text("Turn at ${settings.turnDegrees.roundToInt()}°", style = MaterialTheme.typography.titleSmall)
                Text("Lower angles make steering more sensitive.", style = MaterialTheme.typography.bodySmall, color = NovaPalette.Muted)
                Slider(value = settings.turnDegrees, onValueChange = {onSettings(settings.copy(turnDegrees = it, deadZoneDegrees = settings.deadZoneDegrees.coerceAtMost(it - 2f)))}, valueRange = 6f..30f, modifier = Modifier.semantics {contentDescription = "Steering turn angle"})
                Text("Center dead zone · ${settings.deadZoneDegrees.roundToInt()}°", style = MaterialTheme.typography.titleSmall)
                Text("Return inside this angle to release steering.", style = MaterialTheme.typography.bodySmall, color = NovaPalette.Muted)
                Slider(value = settings.deadZoneDegrees, onValueChange = {onSettings(settings.copy(deadZoneDegrees = it))}, valueRange = 1f..minOf(10f, settings.turnDegrees - 2f), modifier = Modifier.semantics {contentDescription = "Steering center dead zone"})
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Reverse steering", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = settings.inverted, onCheckedChange = {onSettings(settings.copy(inverted = it))}, modifier = Modifier.semantics {contentDescription = "Reverse steering direction"})
                }
                Text("Steering holds left/right keyboard keys. It does not send an analog gamepad axis. Match these keys to your game's steering bindings.", style = MaterialTheme.typography.bodySmall, color = NovaPalette.Muted)
                Text("Preview never sends PC input. Steering starts off each time you open NOVA.", style = MaterialTheme.typography.bodySmall, color = NovaPalette.Muted)
                TextButton(onClick = {onSettings(SteeringSettings()); steering.recenter()}) {Text("Reset steering settings")}
            }
        }
        HorizontalDivider(color = NovaPalette.Border)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (connected) "Hold at center before enabling. Your touch controls stay available." else "Try the preview, then connect to your PC to use steering.", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = NovaPalette.Muted)
            Button(enabled = status.available && (!connected || status.calibrated), onClick = if (connected) onStart else onConnect, colors = novaButtonColors(), modifier = Modifier.heightIn(min = 48.dp)) {Text(if (connected) "Center and enable steering" else "Connect PC")}
        }
    }
}

@Composable private fun SteeringWheel(status: SteeringStatus, modifier: Modifier) {
    val rim = if (!status.calibrated) NovaPalette.Outline else if (status.direction == SteeringDirection.CENTER) NovaPalette.Connected else NovaPalette.AccentHover
    Canvas(modifier.semantics {contentDescription = "Steering preview, ${status.angle.roundToInt()} degrees, ${directionLabel(status.direction)}"}) {
        val radius = size.minDimension*.36f
        drawCircle(NovaPalette.Raised, radius + 9.dp.toPx())
        drawLine(NovaPalette.Muted, Offset(center.x, center.y-radius-18.dp.toPx()), Offset(center.x, center.y-radius-11.dp.toPx()), 2.dp.toPx())
        rotate(status.angle) {
            drawCircle(rim, radius, style = Stroke(5.dp.toPx()))
            drawLine(rim, Offset(center.x-radius+4.dp.toPx(), center.y), Offset(center.x+radius-4.dp.toPx(), center.y), 4.dp.toPx())
            drawLine(rim, center, Offset(center.x, center.y+radius-4.dp.toPx()), 4.dp.toPx())
            drawCircle(NovaPalette.Surface, radius*.32f)
            drawCircle(rim, radius*.32f, style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable fun SteeringQuickControls(steering: GyroSteering, enabled: Boolean, onOpen: () -> Unit, onDisable: () -> Unit) {
    val status by steering.state.collectAsState()
    TextButton(onClick = if (enabled) onDisable else onOpen, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) {Text(if (enabled) "Gyro off" else "Gyro", style = MaterialTheme.typography.labelSmall)}
    if (enabled) {
        Text(if (status.calibrated) "${status.angle.roundToInt()}°" else "Center…", style = MaterialTheme.typography.labelSmall, color = NovaPalette.AccentHover)
        TextButton(onClick = {steering.recenter()}, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) {Text("Center", style = MaterialTheme.typography.labelSmall)}
    }
}

private fun directionLabel(direction: SteeringDirection) = when (direction) {
    SteeringDirection.CENTER -> "Center"
    SteeringDirection.LEFT -> "Left"
    SteeringDirection.RIGHT -> "Right"
}
