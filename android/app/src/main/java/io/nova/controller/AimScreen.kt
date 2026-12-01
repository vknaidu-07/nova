package io.nova.controller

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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.nova.controller.domain.AimSettings
import kotlin.math.roundToInt

@Composable fun MotionHub(onSteering: ()->Unit,onAim: ()->Unit,onClose: ()->Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Motion controls",Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall)
            TextButton(onClick=onClose,modifier=Modifier.heightIn(min=48.dp)) {Text("Back")}
        }
        Text("Preview first. Motion starts off and stops when NOVA loses focus.",style=MaterialTheme.typography.bodyMedium,color=NovaPalette.Muted)
        OutlinedCard(shape=MaterialTheme.shapes.extraLarge,colors=CardDefaults.outlinedCardColors(containerColor=NovaPalette.Surface)) {
            Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text("Steering",style=MaterialTheme.typography.titleLarge)
                Text("Turn your phone like a wheel to hold your game's left/right keys.",color=NovaPalette.Muted)
                Button(onClick=onSteering,colors=novaButtonColors(),modifier=Modifier.heightIn(min=48.dp)) {Text("Preview steering")}
            }
        }
        OutlinedCard(shape=MaterialTheme.shapes.extraLarge,colors=CardDefaults.outlinedCardColors(containerColor=NovaPalette.Surface)) {
            Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text("Gyro aiming",style=MaterialTheme.typography.titleLarge)
                Text("Turn and tilt to look around. Tune sensitivity, stability and direction separately from the touchpad.",color=NovaPalette.Muted)
                Button(onClick=onAim,colors=novaButtonColors(),modifier=Modifier.heightIn(min=48.dp)) {Text("Preview gyro aiming")}
            }
        }
    }
}

@Composable fun AimScreen(aim: GyroAim,settings: AimSettings,connected: Boolean,armed: Boolean,onSettings: (AimSettings)->Unit,onClose: ()->Unit,onStart: ()->Unit,onConnect: ()->Unit) {
    val status by aim.state.collectAsState()
    Column(Modifier.fillMaxSize().background(NovaPalette.Background).safeDrawingPadding().padding(16.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {Text("Gyro aiming",style=MaterialTheme.typography.headlineSmall);Text("Turn and tilt to move the preview reticle",color=NovaPalette.Muted,style=MaterialTheme.typography.bodySmall)}
            TextButton(onClick=onClose,modifier=Modifier.heightIn(min=48.dp)) {Text("Close")}
        }
        Row(Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Canvas(Modifier.fillMaxWidth().height(160.dp).semantics {contentDescription="Gyro aiming preview, no PC input"}) {
                    drawCircle(NovaPalette.Raised,size.minDimension*.4f)
                    drawCircle(if(status.calibrated)NovaPalette.Connected else NovaPalette.Outline,size.minDimension*.4f,style=Stroke(2.dp.toPx()))
                    val reticle=Offset(center.x+status.x/800f*size.width*.35f,center.y+status.y/500f*size.height*.35f)
                    drawLine(NovaPalette.AccentHover,reticle-Offset(12.dp.toPx(),0f),reticle+Offset(12.dp.toPx(),0f),2.dp.toPx())
                    drawLine(NovaPalette.AccentHover,reticle-Offset(0f,12.dp.toPx()),reticle+Offset(0f,12.dp.toPx()),2.dp.toPx())
                }
                Text(if(status.available)status.message else "No gyroscope available",color=NovaPalette.Muted,style=MaterialTheme.typography.bodyMedium)
                OutlinedButton(enabled=status.available,onClick={aim.recenter()},modifier=Modifier.heightIn(min=48.dp)) {Text("Calibrate & center")}
                Text("Hold still briefly to measure sensor bias. This preview never sends input to your PC.",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
            }
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Sensitivity · ${settings.sensitivity.roundToInt()}",style=MaterialTheme.typography.titleSmall)
                Slider(settings.sensitivity,{onSettings(settings.copy(sensitivity=it))},valueRange=2f..40f,modifier=Modifier.semantics {contentDescription="Gyro aim sensitivity"})
                Text("Stationary dead zone · ${String.format(java.util.Locale.getDefault(),"%.2f",settings.deadZoneDps)}°/s",style=MaterialTheme.typography.titleSmall)
                Slider(settings.deadZoneDps,{onSettings(settings.copy(deadZoneDps=it))},valueRange=0f..3f,modifier=Modifier.semantics {contentDescription="Gyro aim dead zone"})
                Text("Stability · ${settings.smoothingMs.roundToInt()} ms",style=MaterialTheme.typography.titleSmall)
                Slider(settings.smoothingMs,{onSettings(settings.copy(smoothingMs=it))},valueRange=0f..30f,modifier=Modifier.semantics {contentDescription="Gyro aim stability"})
                Text("Lower stability reacts faster. Higher values reduce sensor jitter.",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
                Row(verticalAlignment=Alignment.CenterVertically){Text("Reverse horizontal",Modifier.weight(1f));Switch(settings.invertX,{onSettings(settings.copy(invertX=it))})}
                Row(verticalAlignment=Alignment.CenterVertically){Text("Reverse vertical",Modifier.weight(1f));Switch(settings.invertY,{onSettings(settings.copy(invertY=it))})}
                TextButton(onClick={onSettings(AimSettings());aim.recenter()}) {Text("Reset aiming settings")}
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
            Text(if(!connected)"Connect your PC after trying the preview." else if(!armed)"Enable input on PC when ready. The touchpad still works." else "Aiming uses relative mouse movement in the focused game.",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
            Button(enabled=status.available && (!connected || status.calibrated),onClick=if(connected)onStart else onConnect,colors=novaButtonColors(),modifier=Modifier.heightIn(min=48.dp)) {Text(if(connected)"Enable gyro aiming" else "Connect PC")}
        }
    }
}

@Composable fun AimQuickControls(aim: GyroAim,onOpen: ()->Unit,onDisable: ()->Unit) {
    val status by aim.state.collectAsState()
    TextButton(onClick=onDisable,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),contentPadding=PaddingValues(0.dp)) {Text("Aim off",style=MaterialTheme.typography.labelSmall)}
    Text(if(status.mode==AimMode.PLAY)"Aiming" else "Ready",style=MaterialTheme.typography.labelSmall,color=NovaPalette.AccentHover)
    TextButton(onClick={aim.recenter()},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),contentPadding=PaddingValues(0.dp)) {Text("Center",style=MaterialTheme.typography.labelSmall)}
    TextButton(onClick=onOpen,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),contentPadding=PaddingValues(0.dp)) {Text("Settings",style=MaterialTheme.typography.labelSmall)}
}
