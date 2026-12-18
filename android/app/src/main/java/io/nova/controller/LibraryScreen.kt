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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.nova.controller.domain.*
import io.nova.controller.data.*

@Composable fun LibraryScreen(
    profiles: List<Profile>,selected: String,net: ConnectionState,sensitivity: Float,
    onConnect: ()->Unit,onSelect: (Profile,Boolean)->Unit,onCreate: ()->Unit,
    onSensitivity: (Float)->Unit,onLabels: ()->Unit,labels: Boolean,onImport: ()->Unit,onSteering: ()->Unit,onDelete: (Profile)->Unit,onInstallPreset: suspend (PresetEntry,Profile)->Unit,rememberedPc: Boolean=false,onGamepad: ()->Unit={},onDriving: ()->Unit={},onDesktop: ()->Unit={}
) {
    var page by remember {mutableStateOf("Layouts")}
    val settings=page=="Settings"
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val compact=maxWidth<600.dp
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f)) {
                if(!compact) Column(Modifier.width(120.dp).fillMaxHeight().background(NovaPalette.Surface).padding(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    NovaWordmark()
                    Spacer(Modifier.height(12.dp))
                    NavigationChoice("Layouts",page=="Layouts") {page="Layouts"}
                    NavigationChoice("Presets",page=="Presets") {page="Presets"}
                    NavigationChoice("Settings",settings) {page="Settings"}
                    TextButton(onClick=onSteering,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Motion")}
                    Spacer(Modifier.weight(1f))
                    ConnectionLabel(net)
                }
                Column(Modifier.weight(1f).padding(horizontal=if(compact)20.dp else 24.dp,vertical=16.dp)) {
                    if(compact) {NovaWordmark();Spacer(Modifier.height(20.dp))}
                    Text(if(settings)"Make it yours" else if(page=="Presets")"Find your setup." else "Your controls.",style=MaterialTheme.typography.headlineMedium)
                    Text(if(settings)"Tune NOVA to the way you play." else if(page=="Presets")"Preview, install and customize." else "Pick a layout. Make it your own.",style=MaterialTheme.typography.bodyMedium,color=NovaPalette.Muted)
                    Spacer(Modifier.height(16.dp))
                    Surface(color=NovaPalette.Surface,shape=MaterialTheme.shapes.large,border=androidx.compose.foundation.BorderStroke(1.dp,NovaPalette.Border)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f)) {
                                ConnectionLabel(net)
                                Text(net.message,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
                            }
                            FilledTonalButton(onClick=onConnect,modifier=Modifier.heightIn(min=48.dp)) {Text(if(net.connected)"Manage" else "Connect PC")}
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    if(page=="Layouts" && net.output=="gamepad") {
                        OutlinedCard(colors=CardDefaults.outlinedCardColors(containerColor=NovaPalette.Surface),modifier=Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                Text("Xbox-compatible controller",style=MaterialTheme.typography.titleLarge)
                                Text(if(net.gamepadV1)"Analog sticks, separate triggers and controller buttons. Your keyboard layouts are available when you switch PC output back." else "Xbox support is off on PC. Start it in the Xbox controller page there.",color=NovaPalette.Muted,style=MaterialTheme.typography.bodySmall)
                                Button(enabled=net.gamepadV1,onClick=onGamepad,colors=novaButtonColors(),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Open Xbox controller")}
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    if(page=="Layouts")AppUpdates(false)
                    if(page=="Presets")PresetLibrary(profiles,onInstallPreset,{onSelect(it,false)},onDelete,Modifier.weight(1f))
                    else if(settings) Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        Text("Feel & response",style=MaterialTheme.typography.titleLarge)
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                            Text("Pointer sensitivity",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                            Text(String.format(java.util.Locale.getDefault(),"%.2f×",sensitivity),color=NovaPalette.Muted)
                        }
                        Slider(value=sensitivity,onValueChange=onSensitivity,valueRange=.2f..4f)
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {Text("Controller labels",Modifier.weight(1f));Switch(checked=labels,onCheckedChange={onLabels()})}
                        HorizontalDivider(color=NovaPalette.Border)
                        Text("Motion controls",style=MaterialTheme.typography.titleLarge)
                        Text("Preview and calibrate your phone before enabling motion in a game.",style=MaterialTheme.typography.bodyMedium,color=NovaPalette.Muted)
                        OutlinedButton(onClick=onSteering,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Set up motion controls")}
                        HorizontalDivider(color=NovaPalette.Border)
                        Text("Your layouts stay on this device. Input goes to the focused PC game only after you enable it on PC.",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
                        TextButton(onClick=onImport,modifier=Modifier.heightIn(min=48.dp)) {Text("Import a layout")}
                        AppUpdates(true)
                        HorizontalDivider(color=NovaPalette.Border)
                        HelpDiagnostics(net,profiles.size,rememberedPc)
                        Spacer(Modifier.height(8.dp))
                    } else LazyVerticalGrid(columns=GridCells.Adaptive(if(compact)280.dp else 240.dp),horizontalArrangement=Arrangement.spacedBy(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp),contentPadding=PaddingValues(bottom=24.dp),modifier=Modifier.weight(1f)) {
                        item(span={GridItemSpan(maxLineSpan)}){Text("Quick layouts",style=MaterialTheme.typography.titleMedium)}
                        item(key="extra-driving"){ExtraLayoutCard(ExtraLayout.DRIVING,onDriving)}
                        item(key="extra-desktop"){ExtraLayoutCard(ExtraLayout.DESKTOP,onDesktop)}
                        item(span={GridItemSpan(maxLineSpan)}) {
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                                Text("${profiles.size} layouts",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                                TextButton(onClick=onCreate,modifier=Modifier.heightIn(min=48.dp)) {Text("+ Create")}
                                TextButton(onClick=onImport,modifier=Modifier.heightIn(min=48.dp)) {Text("Import")}
                            }
                        }
                        items(profiles,key={it.id}) {p->
                            LayoutCard(p,p.id==selected,{onSelect(p,false)},{onSelect(p,true)},if(canDeleteLayout(p.id))({onDelete(p)})else null,net.output!="gamepad")
                        }
                    }
                }
            }
            if(compact) NavigationBar(containerColor=NovaPalette.Surface,tonalElevation=0.dp) {
                NavigationBarItem(selected=page=="Layouts",onClick={page="Layouts"},icon={Text("▦",Modifier.clearAndSetSemantics {},style=MaterialTheme.typography.titleLarge)},label={Text("Layouts")})
                NavigationBarItem(selected=page=="Presets",onClick={page="Presets"},icon={Text("+",Modifier.clearAndSetSemantics {},style=MaterialTheme.typography.titleLarge)},label={Text("Presets")})
                NavigationBarItem(selected=settings,onClick={page="Settings"},icon={Text("☷",Modifier.clearAndSetSemantics {},style=MaterialTheme.typography.titleLarge)},label={Text("Settings")})
            }
        }
    }
}
@Composable private fun NovaWordmark() {
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Image(painterResource(R.drawable.ic_nova_mark),contentDescription=null,modifier=Modifier.width(32.dp).height(24.dp))
        Text("NOVA",style=MaterialTheme.typography.titleLarge)
    }
}
@Composable private fun NavigationChoice(title: String,selected: Boolean,onClick: ()->Unit) {
    FilledTonalButton(onClick=onClick,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=MaterialTheme.shapes.medium,
        colors=ButtonDefaults.filledTonalButtonColors(containerColor=if(selected)NovaPalette.Selection else NovaPalette.Surface,contentColor=if(selected)NovaPalette.AccentHover else NovaPalette.Muted)) {Text(title)}
}
@Composable private fun ConnectionLabel(net: ConnectionState) {
    Text(if(net.armed)"● Live input" else if(net.connected)"● Connected · test" else "○ Not connected",
        style=MaterialTheme.typography.labelMedium,color=if(net.armed)NovaPalette.Waiting else if(net.connected)NovaPalette.Connected else NovaPalette.Muted)
}
@Composable private fun LayoutCard(profile: Profile,selected: Boolean,onPlay: ()->Unit,onEdit: ()->Unit,onDelete: (()->Unit)?,playEnabled: Boolean=true) {
    var actions by remember {mutableStateOf(false)}
    OutlinedCard(shape=MaterialTheme.shapes.extraLarge,colors=CardDefaults.outlinedCardColors(containerColor=NovaPalette.Surface),border=androidx.compose.foundation.BorderStroke(1.dp,if(selected)NovaPalette.Accent else NovaPalette.Border)) {
        LayoutThumbnail(profile,Modifier.fillMaxWidth().height(144.dp).padding(16.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text(profile.name,Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleLarge)
                if(onDelete!=null) Box {
                    IconButton(onClick={actions=true},modifier=Modifier.semantics {contentDescription="Actions for layout ${profile.name}"}) {Text("•••")}
                    DropdownMenu(expanded=actions,onDismissRequest={actions=false}) {
                        DropdownMenuItem(text={Text("Delete layout",color=NovaPalette.Danger)},onClick={actions=false;onDelete()})
                    }
                }
            }
            Text("${if(selected)"Selected · " else ""}${profile.layers.sumOf {it.controls.size}} controls · ${profile.layers.size} context${if(profile.layers.size==1)"" else "s"}",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick=onEdit,modifier=Modifier.weight(1f).heightIn(min=48.dp)) {Text("Edit")}
                Button(enabled=playEnabled,onClick=onPlay,colors=novaButtonColors(),modifier=Modifier.weight(1f).heightIn(min=48.dp)) {Text(if(playEnabled)"Play  →" else "Keyboard mode")}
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
