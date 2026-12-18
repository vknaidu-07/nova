package io.nova.controller

import androidx.compose.foundation.background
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
import io.nova.controller.domain.*

@Composable fun DesktopControlsScreen(net: ConnectionState,active: Boolean,sensitivity: Float,onInput: (String,String,String,Int,Int)->Unit,onScroll: (Int)->Unit,onRelease: ()->Unit,onBack: ()->Unit,onStop: ()->Unit) {
    val profile=remember{desktopControlsProfile()}
    var layer by remember{mutableIntStateOf(0)}
    val live=active && net.connected && net.armed && net.output=="keyboardMouse"
    val surfaces=remember{mutableSetOf<()->Unit>()}
    fun release(){surfaces.toList().forEach{it()};onRelease()}
    DisposableEffect(live,layer){onDispose{release()}}
    Column(Modifier.fillMaxSize().background(NovaPalette.Background).safeDrawingPadding().padding(8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            TextButton(onClick={release();onBack()}){Text("Layouts")}
            Column(Modifier.weight(1f)) {
                Text("Touchpad + Keyboard",style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(if(net.output!="keyboardMouse")"Select Keyboard + mouse output on PC" else if(live)"Desktop controls · live" else if(!net.connected)"Preview · connect your PC to use" else net.message,style=MaterialTheme.typography.labelSmall,color=if(live)NovaPalette.Connected else NovaPalette.Muted,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
            TextButton(onClick={release();onStop()}){Text("STOP",color=NovaPalette.Danger)}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            profile.layers.forEachIndexed {i,item->
                FilledTonalButton(onClick={release();layer=i},colors=ButtonDefaults.filledTonalButtonColors(containerColor=if(layer==i)NovaPalette.Selection else NovaPalette.Surface,contentColor=if(layer==i)NovaPalette.Text else NovaPalette.Muted),modifier=Modifier.heightIn(min=48.dp)){Text(item.name)}
            }
        }
        Text(if(layer==0)"Tap: click · 2 fingers: scroll / right click · Pinch: zoom · Double-tap & drag" else "Hold a key to repeat · Hold Shift / Ctrl / Alt with another key",style=MaterialTheme.typography.labelSmall,color=NovaPalette.Muted,modifier=Modifier.padding(vertical=6.dp))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val keyboardHeight=minOf(300.dp,maxHeight*.60f)
            if(layer!=0 && maxHeight>maxWidth)Column(Modifier.fillMaxSize()) {
                DesktopPane(profile.layers[0],live,sensitivity,onInput,onScroll,{surfaces.add(it)},{surfaces.remove(it)},Modifier.fillMaxWidth().weight(1f))
                Spacer(Modifier.height(8.dp))
                DesktopPane(profile.layers[layer],live,sensitivity,onInput,onScroll,{surfaces.add(it)},{surfaces.remove(it)},Modifier.fillMaxWidth().height(keyboardHeight))
            }
            else Row(Modifier.fillMaxSize()) {
                DesktopPane(profile.layers[layer],live,sensitivity,onInput,onScroll,{surfaces.add(it)},{surfaces.remove(it)},Modifier.weight(1f).fillMaxHeight())
                if(layer==0)Column(Modifier.width(66.dp).fillMaxHeight().padding(start=6.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
                    Text("Scroll",style=MaterialTheme.typography.labelSmall,color=NovaPalette.Muted)
                    FilledTonalButton(enabled=live,onClick={onScroll(1)},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp).semantics{contentDescription="Scroll up"}){Text("↑")}
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(enabled=live,onClick={onScroll(-1)},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp).semantics{contentDescription="Scroll down"}){Text("↓")}
                }
            }
        }
    }
}

@Composable private fun DesktopPane(layer: Layer,live: Boolean,sensitivity: Float,onInput: (String,String,String,Int,Int)->Unit,onScroll: (Int)->Unit,register: (()->Unit)->Unit,unregister: (()->Unit)->Unit,modifier: Modifier) {
    val context=LocalContext.current
    if(layer.id=="touchpad") {
        val pad=remember{DesktopTouchpadSurface(context)}
        val release=remember{{pad.releaseTouches()}}
        DisposableEffect(Unit){register(release);onDispose{release();unregister(release)}}
        AndroidView(factory={pad},update={it.onInput=onInput;it.onScroll=onScroll;it.configure(live,sensitivity);it.contentDescription="Desktop touchpad: tap click, two-finger scroll or tap for right click, pinch zoom, double-tap drag; left, middle and right mouse buttons"},modifier=modifier)
        return
    }
    val view=remember{ControllerSurface(context)}
    val send by rememberUpdatedState(onInput)
    val enabled by rememberUpdatedState(live)
    val repeat=remember{DesktopRepeater{type,id,action->if(enabled || type=="release")send(type,id,action,0,0)}}
    val release=remember{{view.releaseTouches();repeat.clear()}}
    DisposableEffect(Unit){register(release);onDispose{release();unregister(release)}}
    BoxWithConstraints(modifier) {
        val stamp=Triple(live,layer.id,maxWidth to maxHeight)
        AndroidView(factory={view},update={view->
            if(view.tag!=stamp){release();view.tag=stamp}
            view.controls=layer.controls;view.sensitivity=sensitivity;view.labels=true
            view.onInput={type,id,action,dx,dy->if(live || type=="release"){if(type=="move")onInput(type,id,action,dx,dy)else repeat.input(type,id,action)}}
            view.contentDescription="Desktop ${layer.name} controls"
        },modifier=Modifier.fillMaxSize())
    }
}
