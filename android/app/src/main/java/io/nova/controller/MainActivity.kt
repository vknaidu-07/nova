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
        setContent {MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xFF44DDE0),background=Color(0xFF10151D),surface=Color(0xFF18212E))) {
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
        var labels by remember {mutableStateOf(true)}
        var pairing by remember {mutableStateOf(false)}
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
            try {val saved=withContext(Dispatchers.IO){store.list()}; if(saved.isNotEmpty()){profiles=saved;profile=saved.firstOrNull {it.id==preferences.getString("last-profile",null)} ?: saved.first()}}
            catch(e: Exception){message="Could not load profiles: ${e.message}"}
        }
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
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(if(fullscreen)0.dp else 8.dp)) {
            if(!fullscreen) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("N O V A",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.titleLarge)
                Text(if(net.connected) "CONNECTED · RTT ${net.rttMs ?: "—"} ms" else "OFFLINE",Modifier.weight(1f))
                TextButton(onClick={pairing=true}) {Text("Pair PC")}
                TextButton(onClick={connection.send("reset");editing=!editing;selected=null}) {Text(if(editing) "Play" else "Edit")}
                TextButton(onClick={labels=!labels}) {Text(if(labels) "Hide labels" else "Labels")}
                TextButton(onClick={connection.send("reset");editing=false;fullscreen=true}) {Text("Full")}
                Button(onClick={connection.disconnect("Emergency disconnect")},colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF9B2337),contentColor=Color.White)) {Text("STOP")}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                TextButton(onClick={val i=profiles.indexOfFirst {it.id==profile.id};replace(profiles[(i+1).mod(profiles.size)]);layerIndex=0;undo.clear();redo.clear()}) {Text(profile.name)}
                profile.layers.forEachIndexed {i,l->TextButton(onClick={connection.send("reset");layerIndex=i;selected=null}) {Text(if(i==layerIndex) "[${l.name}]" else l.name)}}
                if(editing) {
                    TextButton(onClick={work.launch {try {persist(profile.validate())}catch(e:Exception){message="Save failed: ${e.message}"}}}) {Text("Save")}
                    TextButton(onClick={exporter.launch("${profile.name}.nova.json")}) {Text("Export")}
                    TextButton(onClick={importer.launch(arrayOf("application/json","text/plain","application/octet-stream"))}) {Text("Import")}
                    TextButton(onClick={work.launch {
                        try {
                            val preset=withContext(Dispatchers.IO){assets.open("browser-2048.nova.json").bufferedReader().use {ProfileJson.decode(it.readText())}}
                            val local=preset.copy(id=UUID.randomUUID().toString());replace(local);layerIndex=0;persist(local);editing=false
                        } catch(e: Exception){message="Preset could not load: ${e.message}"}
                    }}) {Text("2048")}
                }
            }
            }
            Row(Modifier.weight(1f)) {
                AndroidView(factory={ctx->ControllerSurface(ctx)},modifier=Modifier.weight(1f).fillMaxHeight(),update={surface ->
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
                        TextButton(enabled=undo.isNotEmpty(),onClick={redo.add(profile);replace(undo.removeAt(undo.lastIndex),false)}) {Text("Undo")}
                        TextButton(enabled=redo.isNotEmpty(),onClick={undo.add(profile);replace(redo.removeAt(redo.lastIndex),false)}) {Text("Redo")}
                    }
                    OutlinedTextField(value=profile.name,onValueChange={if(it.length<=80)replace(profile.copy(name=it))},label={Text("Profile name")})
                    Row {
                        TextButton(onClick={work.launch {val copy=profile.copy(id=UUID.randomUUID().toString(),name=(profile.name+" copy").take(80));replace(copy);persist(copy)}}) {Text("Duplicate")}
                        TextButton(enabled=profiles.size>1,onClick={work.launch {withContext(Dispatchers.IO){store.delete(profile.id)};profiles=profiles.filterNot {it.id==profile.id};replace(profiles.first());layerIndex=0}}) {Text("Delete profile")}
                    }
                    val c=layer.controls.firstOrNull {it.id==selected}
                    if(c!=null) {
                        key(c.id) {
                            var action by remember(c.action) {mutableStateOf(c.action)}
                            OutlinedTextField(value=c.label,onValueChange={if(it.length<=40)updateControl(c.id){old->old.copy(label=it)}},label={Text("Button label")})
                            OutlinedTextField(value=action,onValueChange={action=it},label={Text("key:87 / mouse:left")},isError=!validAction(action))
                            TextButton(enabled=validAction(action),onClick={updateControl(c.id){it.copy(action=action)}}) {Text("Apply binding")}
                            Text("Width");Slider(value=c.w,onValueChange={v->updateControl(c.id){it.copy(w=v,x=it.x.coerceAtMost(1-v))}},valueRange=.06f.. .5f)
                            Text("Height");Slider(value=c.h,onValueChange={v->updateControl(c.id){it.copy(h=v,y=it.y.coerceAtMost(1-v))}},valueRange=.08f.. .7f)
                            Text("Opacity");Slider(value=c.opacity,onValueChange={v->updateControl(c.id){it.copy(opacity=v)}},valueRange=.1f..1f)
                            Row {
                                TextButton(enabled=layer.controls.size<64,onClick={val duplicate=c.copy(id=UUID.randomUUID().toString());replace(profile.copy(layers=profile.layers.mapIndexed {i,l->if(i==layerIndex)l.copy(controls=l.controls+duplicate)else l}));selected=duplicate.id}) {Text("Copy")}
                                TextButton(enabled=layer.controls.size>1,onClick={replace(profile.copy(layers=profile.layers.mapIndexed {i,l->if(i==layerIndex)l.copy(controls=l.controls.filterNot {it.id==c.id})else l}));selected=null}) {Text("Delete")}
                            }
                        }
                    }
                    TextButton(enabled=layer.controls.size<64,onClick={val c=Control(UUID.randomUUID().toString(),"NEW","key:32",.4f,.4f);replace(profile.copy(layers=profile.layers.mapIndexed {i,l->if(i==layerIndex)l.copy(controls=l.controls+c)else l}));selected=c.id}) {Text("Add button")}
                    TextButton(onClick={replace(defaultProfile().copy(id=profile.id,name=profile.name));selected=null}) {Text("Reset layout")}
                    Text("Pointer sensitivity");Slider(value=sensitivity,onValueChange={sensitivity=it},valueRange=.2f..4f)
                }
            }
            if(!fullscreen) Text(net.message + if(message.isNotEmpty()) " · $message" else "",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.primary)
        }
        if(fullscreen) Row(Modifier.align(Alignment.TopEnd).background(MaterialTheme.colorScheme.surface.copy(alpha=.85f))) {
            TextButton(onClick={connection.send("reset");fullscreen=false}) {Text("Menu")}
            TextButton(onClick={connection.disconnect("Emergency disconnect");fullscreen=false}) {Text("STOP",color=Color(0xFFFF8F9A))}
        }
        }
        if(pairing) Dialog(onDismissRequest={pairing=false},properties=DialogProperties(usePlatformDefaultWidth=false)) {
            Surface(Modifier.fillMaxSize().safeDrawingPadding(),color=MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(16.dp)) {
                    Text("Secure PC pairing",style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.primary)
                    Row(Modifier.weight(1f).padding(top=8.dp),horizontalArrangement=Arrangement.spacedBy(24.dp)) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                            Text("1. Use the same private Wi-Fi.\n\n2. Copy the address and fingerprint from your trusted PC.\n\n3. Generate a fresh code and approve the phone on PC.")
                            Text(net.message,color=MaterialTheme.colorScheme.primary)
                        }
                        Column(Modifier.weight(2f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                            OutlinedTextField(value=host,onValueChange={host=it},modifier=Modifier.fillMaxWidth(),label={Text("PC address, e.g. 192.168.1.5:47777")},singleLine=true)
                            OutlinedTextField(value=fingerprint,onValueChange={fingerprint=it},modifier=Modifier.fillMaxWidth(),label={Text("SHA-256 certificate fingerprint")},singleLine=true)
                            OutlinedTextField(value=code,onValueChange={code=it},modifier=Modifier.fillMaxWidth(),label={Text("Eight-digit pairing code")},singleLine=true)
                        }
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) {
                        TextButton(onClick={pairing=false}) {Text("Cancel")}
                        Button(onClick={preferences.edit().putString("host",host).putString("fingerprint",fingerprint).apply();message="";connection.connect(host,fingerprint,code);pairing=false}) {Text("Connect")}
                    }
                }
            }
        }
    }
}
