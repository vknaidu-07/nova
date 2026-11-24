package io.nova.controller

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.nova.controller.data.*
import io.nova.controller.domain.*
import kotlinx.coroutines.*
import java.util.UUID

class MainActivity: ComponentActivity() {
    private val work=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val connection=ControllerConnection(work)
    private lateinit var store: ProfileStore
    private val preferences by lazy {getSharedPreferences("nova-preferences",MODE_PRIVATE)}
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        store=ProfileStore(this)
        setContent {NovaTheme {
            Surface(color=MaterialTheme.colorScheme.background,contentColor=MaterialTheme.colorScheme.onBackground) {NovaApp()}
        }}
    }
    override fun onStop() {connection.disconnect("App paused · reconnect to resume");super.onStop()}
    override fun onDestroy() {connection.disconnect();work.cancel();store.close();super.onDestroy()}

    @Composable private fun NovaApp() {
        val net by connection.state.collectAsState()
        var profiles by remember {mutableStateOf(listOf(defaultProfile()))}
        var profile by remember {mutableStateOf(defaultProfile())}
        var layerIndex by remember {mutableIntStateOf(0)}
        var editing by remember {mutableStateOf(false)}
        var fullscreen by remember {mutableStateOf(false)}
        var library by remember {mutableStateOf(true)}
        var labels by remember {mutableStateOf(true)}
        var pairing by remember {mutableStateOf(false)}
        var presetMenu by remember {mutableStateOf(false)}
        var mappingHelp by remember {mutableStateOf(false)}
        var invitationText by remember {mutableStateOf("")}
        var pairingError by remember {mutableStateOf("")}
        var selected by remember {mutableStateOf<String?>(null)}
        var message by remember {mutableStateOf("")}
        var sensitivity by remember {mutableFloatStateOf(1.5f)}
        var host by remember {mutableStateOf(preferences.getString("host","").orEmpty())}
        var fingerprint by remember {mutableStateOf(preferences.getString("fingerprint","").orEmpty())}
        var code by remember {mutableStateOf("")}
        val undo=remember {mutableStateListOf<Profile>()}
        val redo=remember {mutableStateListOf<Profile>()}
        val layer=profile.layers[layerIndex.coerceIn(profile.layers.indices)]
        fun replace(next: Profile,rememberUndo: Boolean=true) {
            if(!editing || rememberUndo) connection.send("reset")
            if(rememberUndo) {if(undo.size>=50)undo.removeAt(0);undo.add(profile);redo.clear()}
            profile=next;layerIndex=layerIndex.coerceIn(next.layers.indices)
            preferences.edit().putString("last-profile",next.id).apply()
        }
        fun updateControl(id: String,rememberUndo: Boolean=true,change: (Control)->Control) {
            replace(profile.copy(layers=profile.layers.mapIndexed {i,l->if(i==layerIndex) l.copy(controls=l.controls.map {if(it.id==id)change(it) else it}) else l}),rememberUndo)
        }
        DisposableEffect(fullscreen) {
            val bars=WindowCompat.getInsetsController(window,window.decorView)
            if(fullscreen) {bars.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE;bars.hide(WindowInsetsCompat.Type.systemBars())}
            else bars.show(WindowInsetsCompat.Type.systemBars())
            onDispose { }
        }
        suspend fun persist(p: Profile) {
            withContext(Dispatchers.IO) {store.save(p)}
            profiles=(profiles.filterNot {it.id==p.id}+p).sortedBy {it.name};message="Saved locally"
        }
        SideEffect {connection.onProfile={received->work.launch {
            try {val local=received.copy(id=UUID.randomUUID().toString());replace(local);layerIndex=0;persist(local);message="Received PC layout · saved as a new local profile"}
            catch(e: Exception){message="Layout transfer failed: ${e.message}"}
        }}}
        LaunchedEffect(Unit) {
            try {
                val saved=withContext(Dispatchers.IO){store.list()}
                if(saved.isNotEmpty()){profiles=saved;profile=saved.firstOrNull {it.id==preferences.getString("last-profile",null)} ?: saved.first()}
                else {
                    val preset=withContext(Dispatchers.IO){assets.open("dualsense-desktop.nova.json").bufferedReader().use {ProfileJson.decode(it.readText())}.also {store.save(it)}}
                    profile=preset;profiles=listOf(preset)
                }
            }
            catch(e: Exception){message="Could not load profiles: ${e.message}"}
        }
        fun connectInvitation(text: String) {
            try {
                val invite=PairingInvitation.decode(text)
                host=invite.host;fingerprint=invite.fingerprint;code=invite.code
                preferences.edit().putString("host",host).putString("fingerprint",fingerprint).apply()
                connection.connect(host,fingerprint,code)
                code="";invitationText="";pairingError="";pairing=false
            } catch(e: Exception) {pairingError=e.message ?: "This QR is not a NOVA invitation"}
        }
        val scanner=rememberLauncherForActivityResult(ScanContract()) {result->
            if(result.contents!=null)connectInvitation(result.contents)
            else {pairingError="Scan cancelled. Try again or paste the invitation from your PC.";pairing=true}
        }
        fun loadPreset(asset: String) {work.launch {
            try {
                val preset=withContext(Dispatchers.IO){assets.open(asset).bufferedReader().use {ProfileJson.decode(it.readText())}}
                val local=preset.copy(id=UUID.randomUUID().toString());replace(local);layerIndex=0;persist(local);editing=false;library=false
                mappingHelp=preset.layers.any {l->l.controls.any {it.kind=="moveStick"}}
            } catch(e: Exception){message="Preset could not load: ${e.message}"}
        }}
        val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {uri ->
            if(uri!=null) work.launch {try {val text=ProfileJson.encode(profile);withContext(Dispatchers.IO){contentResolver.openOutputStream(uri,"wt")!!.use {it.write(text.toByteArray())}};message="Profile exported"}catch(e: Exception){message="Export failed: ${e.message}"}}
        }
        val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri ->
            if(uri!=null) work.launch {try {
                val loaded=withContext(Dispatchers.IO){
                    val bytes=contentResolver.openInputStream(uri)!!.use {input->
                        val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(4096)
                        while(true){val count=input.read(buffer);if(count<0)break;require(output.size()+count<=262144){"Profile too large"};output.write(buffer,0,count)}
                        output.toByteArray()
                    }
                    ProfileJson.decode(bytes.toString(Charsets.UTF_8))
                }
                val imported=loaded.copy(id=UUID.randomUUID().toString());replace(imported);persist(imported);message="Imported as a new local profile"
            }catch(e: Exception){message="Import rejected: ${e.message}"}}
        }
        Box(Modifier.fillMaxSize()) {
        if(library) LibraryScreen(profiles,profile.id,net,sensitivity,
            onConnect={pairing=true;pairingError=""},
            onSelect={p,edit->connection.send("reset");replace(p);layerIndex=0;editing=edit;library=false;fullscreen=false;selected=null},
            onPreset={asset->loadPreset(asset)},
            onSensitivity={sensitivity=it},onLabels={labels=!labels},labels=labels,
            onImport={importer.launch(arrayOf("application/json","text/plain","application/octet-stream"))})
        else Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(if(fullscreen)0.dp else 8.dp)) {
            if(!fullscreen) {
            Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                TextButton(shape=MaterialTheme.shapes.small,onClick={connection.send("reset");library=true;editing=false}) {Text("Library")}
                Column(Modifier.weight(1f).padding(start=8.dp)) {
                    Text(if(net.armed) "● LIVE INPUT" else if(net.connected) "● CONNECTED · TEST" else "○ OFFLINE",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelMedium)
                    if(net.connected)Text("RTT ${net.rttMs ?: "—"} ms",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box {
                    TextButton(shape=MaterialTheme.shapes.small,onClick={presetMenu=true},modifier=Modifier.widthIn(max=170.dp)) {Text(profile.name,maxLines=1,overflow=TextOverflow.Ellipsis)}
                    DropdownMenu(expanded=presetMenu,onDismissRequest={presetMenu=false}) {
                        profiles.forEach {p->DropdownMenuItem(text={Text(p.name)},onClick={replace(p);layerIndex=0;undo.clear();redo.clear();presetMenu=false})}
                        HorizontalDivider()
                        DropdownMenuItem(text={Text("+ DualSense-style preset")},onClick={presetMenu=false;loadPreset("dualsense-desktop.nova.json")})
                        DropdownMenuItem(text={Text("+ Browser 2048 preset")},onClick={presetMenu=false;loadPreset("browser-2048.nova.json")})
                    }
                }
                TextButton(shape=MaterialTheme.shapes.small,onClick={pairing=true;pairingError=""}) {Text("Connect")}
                TextButton(shape=MaterialTheme.shapes.small,onClick={connection.send("reset");editing=!editing;selected=null}) {Text(if(editing) "Play" else "Edit")}
                TextButton(shape=MaterialTheme.shapes.small,onClick={connection.send("reset");editing=false;fullscreen=true}) {Text("Full")}
                FilledTonalButton(shape=MaterialTheme.shapes.small,onClick={connection.disconnect("Emergency disconnect")},colors=ButtonDefaults.filledTonalButtonColors(containerColor=NovaPalette.Raised,contentColor=NovaPalette.Danger)) {Text("STOP")}
            }
            if(editing || profile.layers.size>1) Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                profile.layers.forEachIndexed {i,l->TextButton(shape=MaterialTheme.shapes.small,onClick={connection.send("reset");layerIndex=i;selected=null}) {Text(if(i==layerIndex) "[${l.name}]" else l.name)}}
                if(editing) {
                    TextButton(shape=MaterialTheme.shapes.small,onClick={work.launch {try {persist(profile.validate())}catch(e:Exception){message="Save failed: ${e.message}"}}}) {Text("Save")}
                    TextButton(shape=MaterialTheme.shapes.small,onClick={exporter.launch("${profile.name}.nova.json")}) {Text("Export")}
                    TextButton(shape=MaterialTheme.shapes.small,onClick={importer.launch(arrayOf("application/json","text/plain","application/octet-stream"))}) {Text("Import")}
                    TextButton(shape=MaterialTheme.shapes.small,onClick={work.launch {
                        try {
                            val preset=withContext(Dispatchers.IO){assets.open("browser-2048.nova.json").bufferedReader().use {ProfileJson.decode(it.readText())}}
                            val local=preset.copy(id=UUID.randomUUID().toString());replace(local);layerIndex=0;persist(local);editing=false
                        } catch(e: Exception){message="Preset could not load: ${e.message}"}
                    }}) {Text("2048")}
                }
            }
            }
            Row(Modifier.weight(1f)) {
                if(fullscreen) Column(Modifier.width(72.dp).fillMaxHeight().background(NovaPalette.Surface).padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    TextButton(shape=MaterialTheme.shapes.small,onClick={connection.send("reset");fullscreen=false},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),contentPadding=PaddingValues(0.dp)) {Text("Menu",style=MaterialTheme.typography.labelSmall)}
                    Spacer(Modifier.weight(1f))
                    TextButton(shape=MaterialTheme.shapes.small,onClick={connection.disconnect("Emergency disconnect");fullscreen=false},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),contentPadding=PaddingValues(0.dp)) {Text("STOP",color=NovaPalette.Danger,style=MaterialTheme.typography.labelSmall)}
                }
                AndroidView(factory={ctx->ControllerSurface(ctx).apply {contentDescription="Controller surface"}},modifier=Modifier.weight(1f).fillMaxHeight(),update={surface ->
                    surface.controls=layer.controls;surface.editing=editing;surface.labels=labels;surface.selected=selected;surface.sensitivity=sensitivity
                    surface.onInput={type,control,action,dx,dy->if(!editing)connection.send(type,control,action,dx,dy)}
                    surface.onSelect={selected=it}
                    surface.onDragStart={if(undo.size>=50)undo.removeAt(0);undo.add(profile);redo.clear()}
                    surface.onMove={id,x,y->updateControl(id,false){it.copy(x=x,y=y)}}
                    surface.invalidate()
                })
                if(editing) Column(Modifier.width(240.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(8.dp)) {
                    Text("LAYOUT EDITOR",color=MaterialTheme.colorScheme.primary)
                    Text("Drag a button · snapped to grid")
                    Row {
                        TextButton(shape=MaterialTheme.shapes.small,enabled=undo.isNotEmpty(),onClick={redo.add(profile);replace(undo.removeAt(undo.lastIndex),false)}) {Text("Undo")}
                        TextButton(shape=MaterialTheme.shapes.small,enabled=redo.isNotEmpty(),onClick={undo.add(profile);replace(redo.removeAt(redo.lastIndex),false)}) {Text("Redo")}
                    }
                    OutlinedTextField(value=profile.name,onValueChange={if(it.length<=80)replace(profile.copy(name=it))},label={Text("Profile name")})
                    Row {
                        TextButton(shape=MaterialTheme.shapes.small,onClick={work.launch {val copy=profile.copy(id=UUID.randomUUID().toString(),name=(profile.name+" copy").take(80));replace(copy);persist(copy)}}) {Text("Duplicate")}
                        TextButton(shape=MaterialTheme.shapes.small,enabled=profiles.size>1,onClick={work.launch {withContext(Dispatchers.IO){store.delete(profile.id)};profiles=profiles.filterNot {it.id==profile.id};replace(profiles.first());layerIndex=0}}) {Text("Delete profile")}
                    }
                    val c=layer.controls.firstOrNull {it.id==selected}
                    if(c!=null) {
                        key(c.id) {
                            var action by remember(c.action) {mutableStateOf(c.action)}
                            OutlinedTextField(value=c.label,onValueChange={if(it.length<=40)updateControl(c.id){old->old.copy(label=it)}},label={Text("Button label")})
                            OutlinedTextField(value=action,onValueChange={action=it},label={Text("key:87 / mouse:left")},isError=!validAction(action))
                            TextButton(shape=MaterialTheme.shapes.small,enabled=validAction(action),onClick={updateControl(c.id){it.copy(action=action)}}) {Text("Apply binding")}
                            Row {
                                FilterChip(selected=c.shape=="rounded",onClick={updateControl(c.id){it.copy(shape="rounded")}},label={Text("Rounded")})
                                Spacer(Modifier.width(6.dp))
                                FilterChip(selected=c.shape=="circle",onClick={updateControl(c.id){it.copy(shape="circle")}},label={Text("Circle")})
                            }
                            if(c.kind!="button")Text(when(c.kind){"moveStick"->"Movement stick · WASD · diagonal + dead zone";"lookStick"->"Camera stick · hold to look";else->"Touchpad · drag to look"},style=MaterialTheme.typography.bodySmall)
                            Text("Width");Slider(value=c.w,onValueChange={v->updateControl(c.id){it.copy(w=v,x=it.x.coerceAtMost(1-v))}},valueRange=.06f.. .5f)
                            Text("Height");Slider(value=c.h,onValueChange={v->updateControl(c.id){it.copy(h=v,y=it.y.coerceAtMost(1-v))}},valueRange=.08f.. .7f)
                            Text("Opacity");Slider(value=c.opacity,onValueChange={v->updateControl(c.id){it.copy(opacity=v)}},valueRange=.1f..1f)
                            Row {
                                TextButton(shape=MaterialTheme.shapes.small,enabled=layer.controls.size<64,onClick={val duplicate=c.copy(id=UUID.randomUUID().toString());replace(profile.copy(layers=profile.layers.mapIndexed {i,l->if(i==layerIndex)l.copy(controls=l.controls+duplicate)else l}));selected=duplicate.id}) {Text("Copy")}
                                TextButton(shape=MaterialTheme.shapes.small,enabled=layer.controls.size>1,onClick={replace(profile.copy(layers=profile.layers.mapIndexed {i,l->if(i==layerIndex)l.copy(controls=l.controls.filterNot {it.id==c.id})else l}));selected=null}) {Text("Delete")}
                            }
                        }
                    }
                    TextButton(shape=MaterialTheme.shapes.small,enabled=layer.controls.size<64,onClick={val c=Control(UUID.randomUUID().toString(),"NEW","key:32",.4f,.4f);replace(profile.copy(layers=profile.layers.mapIndexed {i,l->if(i==layerIndex)l.copy(controls=l.controls+c)else l}));selected=c.id}) {Text("Add button")}
                    TextButton(shape=MaterialTheme.shapes.small,onClick={replace(defaultProfile().copy(id=profile.id,name=profile.name));selected=null}) {Text("Reset layout")}
                    TextButton(shape=MaterialTheme.shapes.small,onClick={labels=!labels}) {Text(if(labels)"Hide labels" else "Show labels")}
                    Text("Pointer sensitivity");Slider(value=sensitivity,onValueChange={sensitivity=it},valueRange=.2f..4f)
                }
            }
            if(!fullscreen) Row(verticalAlignment=Alignment.CenterVertically) {
                Text(if(message.isNotEmpty())message else net.message,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                if(layer.controls.any {it.kind=="moveStick"}) TextButton(shape=MaterialTheme.shapes.small,onClick={mappingHelp=true}) {Text("Bindings",style=MaterialTheme.typography.labelSmall)}
            }
        }
        }
        if(mappingHelp) AlertDialog(onDismissRequest={mappingHelp=false},title={Text("DualSense-style · PC bindings")},text={
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("A familiar controller layout, mapped to keyboard + mouse. Adjust each button in Edit for your game's bindings.")
                Spacer(Modifier.height(12.dp))
                Text("Left stick: WASD · Right stick / touchpad: mouse look\nD-pad: arrows · ×: Space · ○: C · □: R · △: F\nL1: Q · L2: right click · R1: E · R2: left click\nL3: Ctrl · R3: Shift · Create: Tab · Options: Esc\nPad click: middle click · Home: I · M position: M (map)")
                Spacer(Modifier.height(12.dp))
                Text("Sticks and triggers currently produce keyboard/mouse input. Native gamepad axes, adaptive triggers, PS audio and microphone/mute integration are not available. The M button sends the M key; it does not mute your microphone.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },confirmButton={TextButton(shape=MaterialTheme.shapes.small,onClick={mappingHelp=false}) {Text("Play")}})
        if(pairing) Dialog(onDismissRequest={pairing=false},properties=DialogProperties(usePlatformDefaultWidth=false)) {
            Surface(Modifier.fillMaxSize().safeDrawingPadding(),color=MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(20.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Text("Connect to your PC",Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall)
                        TextButton(shape=MaterialTheme.shapes.small,onClick={pairing=false}) {Text("Close")}
                    }
                    Row(Modifier.weight(1f).padding(top=12.dp),horizontalArrangement=Arrangement.spacedBy(28.dp)) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                            Text("01  Same Wi-Fi",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.titleMedium)
                            Text("Open the NOVA companion on your trusted PC.")
                            Text("02  Scan its QR",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.titleMedium)
                            Text("Your camera reads the connection details. Nothing to type.")
                            Button(shape=MaterialTheme.shapes.small,colors=novaButtonColors(),onClick={pairingError="";connection.send("reset");scanner.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("Scan the QR in your NOVA PC companion").setBeepEnabled(false).setOrientationLocked(false))},modifier=Modifier.fillMaxWidth()) {Text("Scan PC QR")}
                            Text("03  Approve on PC",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.titleMedium)
                            Text("Then enable real input on the PC when you're ready to play.")
                        }
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                            Text("Can't use the camera?",style=MaterialTheme.typography.titleMedium)
                            Text("On PC, choose Copy pairing invitation. Paste that single invitation here.",style=MaterialTheme.typography.bodyMedium)
                            OutlinedTextField(value=invitationText,onValueChange={if(it.length<=2048)invitationText=it},modifier=Modifier.fillMaxWidth(),label={Text("Pairing invitation")},minLines=2,maxLines=3)
                            Button(shape=MaterialTheme.shapes.small,colors=novaButtonColors(),enabled=invitationText.isNotBlank(),onClick={connectInvitation(invitationText)}) {Text("Connect with invitation")}
                            if(pairingError.isNotEmpty()) Text(pairingError,color=MaterialTheme.colorScheme.error)
                            Text(net.message,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("QR invitations expire in 2 minutes. Refresh on PC if needed. Only scan your own PC's QR.",style=MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
