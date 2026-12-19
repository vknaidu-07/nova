package io.nova.controller

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.nova.controller.data.ConnectionState
import io.nova.controller.data.readDrivingControls
import io.nova.controller.data.saveDrivingControls
import io.nova.controller.domain.*
import android.content.Context
import androidx.core.content.edit

@Composable fun DrivingScreen(net: ConnectionState,active: Boolean,onKey: (String,String,String)->Unit,onPad: (GamepadState)->Unit,onBack: ()->Unit,onStop: ()->Unit,onMove: (Int,Int)->Unit={_,_->}) {
    val context=LocalContext.current
    val prefs=remember{context.getSharedPreferences("nova-driving",Context.MODE_PRIVATE)}
    var settings by remember{mutableStateOf(try{DrivingSettings(prefs.getFloat("wheel-range",135f),prefs.getFloat("tilt-range",30f),prefs.getFloat("dead-zone",.025f)).validate()}catch(_: Exception){DrivingSettings()})}
    var controls by remember{mutableStateOf(readDrivingControls(prefs))}
    val surface=remember{DrivingSurface(context)}
    val actions=remember{DrivingActionsSurface(context)}
    val motion=remember{DrivingMotion(context){surface.gyroAngle(it)}}
    val status by motion.state.collectAsState()
    var gyro by remember{mutableStateOf(false)}
    var menu by remember{mutableStateOf(false)}
    var tuning by remember{mutableStateOf(false)}
    var bindings by remember{mutableStateOf(false)}
    var bank by remember{mutableStateOf(DrivingBank.RACE)}
    var bankMenu by remember{mutableStateOf(false)}
    val interactive=active && !tuning && !bindings && !menu && !bankMenu
    val live=interactive && net.connected && net.armed && (net.output!="gamepad" || net.gamepadV1)
    surface.onKey=onKey;surface.onPad=onPad;surface.onMove=onMove;surface.onRecenter={motion.recenter()}
    actions.onAction={owner,action,down->surface.setAuxiliary(owner,action,down)}
    DisposableEffect(settings,controls,net.output,live,gyro,interactive){
        surface.pauseInput();motion.stop()
        surface.configure(settings,net.output,live,gyro,controls)
        if(gyro && interactive)motion.start()
        onDispose {surface.pauseInput();actions.releaseTouches();motion.stop()}
    }
    // Keep the selected control type across driving menus. The interactive gate
    // stops output/sampling while unfocused and restarts with fresh calibration.
    DisposableEffect(Unit){onDispose{surface.pauseInput();actions.releaseTouches();motion.close()}}
    Column(Modifier.fillMaxSize().background(NovaPalette.Background).safeDrawingPadding().padding(8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            TextButton(onClick={surface.pauseInput();onBack()}){Text("Layouts")}
            Column(Modifier.weight(1f)) {
                Text("Driving Wheel",style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(if(gyro && !status.calibrated)status.message else if(live)if(net.output=="gamepad")"Analog driving · live" else "Keyboard driving · live" else if(!net.connected)"Preview · connect your PC to drive" else net.message,style=MaterialTheme.typography.labelSmall,color=if(live)NovaPalette.Connected else NovaPalette.Muted,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            Box {
                FilledTonalButton(onClick={menu=true}){Text(if(gyro)"Gyro ▾" else "Touch ▾")}
                DropdownMenu(expanded=menu,onDismissRequest={menu=false}) {
                    DropdownMenuItem(text={Text("Touch wheel")},onClick={surface.releaseAll();gyro=false;menu=false})
                    DropdownMenuItem(enabled=status.available,text={Text("Gyro steering")},onClick={surface.releaseAll();gyro=true;menu=false})
                }
            }
            TextButton(onClick={surface.releaseAll();motion.recenter()},enabled=gyro){Text("Center")}
            OutlinedButton(onClick={bindings=true}){Text("Bindings")}
            IconButton(onClick={tuning=true},modifier=Modifier.semantics{contentDescription="Driving settings"}){Text("⚙")}
            TextButton(onClick={surface.pauseInput();motion.stop();onStop()}){Text("STOP",color=NovaPalette.Danger)}
        }
        AndroidView(factory={surface.apply{contentDescription="Steering wheel, boost, camera look pad, brake, accelerator and handbrake"}},modifier=Modifier.fillMaxWidth().weight(1f))
        Row(Modifier.fillMaxWidth().height(64.dp),verticalAlignment=Alignment.CenterVertically){
            Box {
                TextButton(onClick={bankMenu=true},modifier=Modifier.width(88.dp)){Text("${bank.title} ▾")}
                DropdownMenu(bankMenu,{bankMenu=false}){DrivingBank.entries.filter{it!=DrivingBank.MAIN}.forEach{item->DropdownMenuItem(text={Text(item.title)},onClick={bank=item;bankMenu=false})}}
            }
            AndroidView(factory={actions},update={it.configure(bank,controls,live,net.output=="gamepad");it.contentDescription="${bank.title} driving actions"},modifier=Modifier.weight(1f).fillMaxHeight())
        }
    }
    if(tuning)AlertDialog(onDismissRequest={tuning=false},title={Text("Driving feel")},text={
        Column(Modifier.heightIn(max=240.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text("Wheel range · ±${settings.wheelRange.toInt()}°")
            Slider(value=settings.wheelRange,onValueChange={settings=settings.copy(wheelRange=it)},valueRange=60f..270f,modifier=Modifier.semantics{contentDescription="Touch wheel range"})
            Text("Full steering at ${settings.tiltRange.toInt()}° tilt")
            Slider(value=settings.tiltRange,onValueChange={settings=settings.copy(tiltRange=it)},valueRange=10f..60f,modifier=Modifier.semantics{contentDescription="Driving tilt range"})
            Text("Center dead zone · ${(settings.deadZone*100).toInt()}%")
            Slider(value=settings.deadZone,onValueChange={settings=settings.copy(deadZone=it)},valueRange=0f.. .15f,modifier=Modifier.semantics{contentDescription="Driving center dead zone"})
            Text("Use Bindings to configure steering, pedals, boost, camera and action buttons. Hold LOOK to move the camera; gamepad output uses the right stick. Match each action to controls supported by your game.",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
        }
    },confirmButton={TextButton(onClick={prefs.edit{putFloat("wheel-range",settings.wheelRange);putFloat("tilt-range",settings.tiltRange);putFloat("dead-zone",settings.deadZone)};tuning=false}){Text("Done")}})
    if(bindings)DrivingBindingsDialog(controls,onSave={next->saveDrivingControls(prefs,next);controls=next;bindings=false},onClose={bindings=false})
}
