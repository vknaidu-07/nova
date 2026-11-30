package io.nova.controller

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.nova.controller.domain.*
import io.nova.controller.data.*

@Composable fun LibraryScreen(
    profiles: List<Profile>,selected: String,net: ConnectionState,sensitivity: Float,
    onConnect: ()->Unit,onSelect: (Profile,Boolean)->Unit,onCreate: ()->Unit,
    onSensitivity: (Float)->Unit,onLabels: ()->Unit,labels: Boolean,onImport: ()->Unit,onSteering: ()->Unit,onDelete: (Profile)->Unit
) {
    var settings by remember {mutableStateOf(false)}
    Row(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(Modifier.width(112.dp).fillMaxHeight().background(NovaPalette.Surface).padding(8.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                Image(painterResource(R.drawable.ic_nova_mark),contentDescription="NOVA controller logo",modifier=Modifier.width(30.dp).height(22.dp))
                Text("NOVA",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,maxLines=1)
            }
            Spacer(Modifier.height(16.dp))
            FilledTonalButton(onClick={settings=false},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(8.dp),colors=ButtonDefaults.filledTonalButtonColors(containerColor=if(!settings)NovaPalette.Selection else NovaPalette.Surface,contentColor=if(!settings)NovaPalette.AccentHover else NovaPalette.Muted)) {Text("Layouts")}
            TextButton(shape=MaterialTheme.shapes.small,onClick={settings=true},modifier=Modifier.fillMaxWidth()) {Text("Settings",color=if(settings)NovaPalette.AccentHover else NovaPalette.Muted)}
            TextButton(shape=MaterialTheme.shapes.small,onClick=onSteering,modifier=Modifier.fillMaxWidth()) {Text("Steering")}
            Spacer(Modifier.weight(1f))
            Text(if(net.armed)"Live input" else if(net.connected)"Connected · test" else "Offline",style=MaterialTheme.typography.labelMedium,color=if(net.armed) NovaPalette.Waiting else if(net.connected) NovaPalette.Connected else NovaPalette.Muted)
            if(net.connected)Text("RTT ${net.rttMs ?: "—"} ms",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
        }
        Column(Modifier.weight(1f).padding(horizontal=24.dp,vertical=16.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if(settings)"Make it yours" else "Choose your layout",style=MaterialTheme.typography.headlineSmall)
                    Text(if(settings)"Preferences for this phone" else "Play a starter layout, create your own, or import a downloaded preset",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
                }
                Button(colors=novaButtonColors(),onClick=onConnect,shape=RoundedCornerShape(8.dp)) {Text("Connect PC")}
            }
            Spacer(Modifier.height(16.dp))
            if(!settings)AppUpdates(false)
            if(settings) Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text("Pointer sensitivity",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                    Text(String.format(java.util.Locale.getDefault(), "%.2f×", sensitivity),color=NovaPalette.Muted)
                }
                Slider(value=sensitivity,onValueChange=onSensitivity,valueRange=.2f..4f)
                Row(verticalAlignment=Alignment.CenterVertically) {Text("Controller labels",Modifier.weight(1f));Switch(checked=labels,onCheckedChange={onLabels()})}
                HorizontalDivider(color=NovaPalette.Raised)
                Text("Motion steering",style=MaterialTheme.typography.titleMedium)
                Text("Use your phone like a steering wheel. Preview, calibrate and choose your game's left/right keys.",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
                FilledTonalButton(onClick=onSteering) {Text("Set up gyro steering")}
                HorizontalDivider(color=NovaPalette.Raised)
                Text("Connection",style=MaterialTheme.typography.titleMedium)
                Text(net.message,style=MaterialTheme.typography.bodyMedium,color=NovaPalette.Muted)
                Text("Layouts stay on your device. Keyboard and mouse output uses the focused PC game.",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
                TextButton(shape=MaterialTheme.shapes.small,onClick=onImport) {Text("Import a layout")}
                AppUpdates(true)
            } else LazyVerticalGrid(columns=GridCells.Adaptive(224.dp),horizontalArrangement=Arrangement.spacedBy(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp),contentPadding=PaddingValues(bottom=24.dp)) {
                item(span={GridItemSpan(maxLineSpan)}) {Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("Your layouts",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                    TextButton(shape=MaterialTheme.shapes.small,onClick=onCreate) {Text("+ New layout")}
                    TextButton(shape=MaterialTheme.shapes.small,onClick=onImport) {Text("Import preset")}
                }}
                items(profiles,key={it.id}) {p->LayoutCard(p,p.name,"${p.layers.size} context${if(p.layers.size==1)"" else "s"} · ${p.layers.sumOf {it.controls.size}} controls",p.id==selected,{onSelect(p,false)},{onSelect(p,true)},if(canDeleteLayout(p.id))({onDelete(p)})else null)}
            }
        }
    }
}

@Composable private fun LayoutCard(profile: Profile,title: String,description: String,selected: Boolean,onPlay: ()->Unit,onEdit: (()->Unit)?=null,onDelete: (()->Unit)?=null) {
    OutlinedCard(onClick=onPlay,shape=RoundedCornerShape(16.dp),colors=CardDefaults.outlinedCardColors(containerColor=NovaPalette.Surface),border=androidx.compose.foundation.BorderStroke(1.dp,if(selected)NovaPalette.Accent else NovaPalette.Border)) {
        LayoutThumbnail(profile,Modifier.fillMaxWidth().height(112.dp).padding(12.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=12.dp)) {
            Text(title,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleMedium)
            Text(if(selected) "Active · $description" else description,style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                if(onDelete!=null)TextButton(onClick=onDelete,contentPadding=PaddingValues(horizontal=8.dp),modifier=Modifier.semantics {contentDescription="Delete layout $title"}) {Text("Delete",color=NovaPalette.Danger)}
                if(onEdit!=null)TextButton(shape=MaterialTheme.shapes.small,onClick=onEdit,contentPadding=PaddingValues(horizontal=8.dp)) {Text("Edit")}
                TextButton(shape=MaterialTheme.shapes.small,onClick=onPlay,contentPadding=PaddingValues(horizontal=8.dp)) {Text("Play  →")}
            }
        }
    }
}
@Composable fun LayoutThumbnail(profile: Profile,modifier: Modifier=Modifier) {
    Canvas(modifier.background(NovaPalette.Background,RoundedCornerShape(8.dp))) {
        profile.layers.first().controls.forEach {c->
            val r=controlRadius(c,size.width,size.height)
            val center=Offset((c.x+c.w/2)*size.width,(c.y+c.h/2)*size.height)
            if(c.shape=="circle") {
                drawCircle(NovaPalette.Raised,r,center);drawCircle(NovaPalette.Border,r,center,style=Stroke(1f))
                if(c.kind.endsWith("Stick"))drawCircle(NovaPalette.StickCap,r*.45f,center)
            } else {
                val origin=Offset(c.x*size.width,c.y*size.height);val bounds=Size(c.w*size.width,c.h*size.height)
                drawRoundRect(NovaPalette.Raised,origin,bounds,CornerRadius(4f));drawRoundRect(NovaPalette.Border,origin,bounds,CornerRadius(4f),style=Stroke(1f))
            }
        }
    }
}
