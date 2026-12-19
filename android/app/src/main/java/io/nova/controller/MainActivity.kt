package io.nova.controller

import android.os.Bundle
import android.content.res.Configuration
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import android.content.pm.ActivityInfo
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
    private val steering by lazy {GyroSteering(this) {type,control,action->connection.send(type,control,action)}}
    @Suppress("DEPRECATION") private fun sensorRotation()=windowManager.defaultDisplay.rotation
    private val aim by lazy {GyroAim(this,{sensorRotation()}){dx,dy->connection.send("move",dx=dx,dy=dy)}}
    private var aimEnabled by mutableStateOf(false)
    private var steeringEnabled by mutableStateOf(false)
    private var controllerFocused by mutableStateOf(false)
    private var extraLayoutResumed by mutableStateOf(false)
    private lateinit var store: ProfileStore
    private val preferences by lazy {getSharedPreferences("nova-preferences",MODE_PRIVATE)}
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        store=ProfileStore(this)
        connection.configure(this)
        setContent {NovaTheme {
            Surface(color=MaterialTheme.colorScheme.background,contentColor=MaterialTheme.colorScheme.onBackground) {NovaApp()}
        }}
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus);controllerFocused=hasFocus
        if(!hasFocus) {steeringEnabled=false;aimEnabled=false;steering.setMode(SteeringMode.OFF);aim.setMode(AimMode.OFF);connection.send("reset")}
    }
    override fun onStart() {super.onStart();connection.setForeground(true)}
    override fun onResume(){super.onResume();extraLayoutResumed=true}
    override fun onPause() {extraLayoutResumed=false;steeringEnabled=false;aimEnabled=false;steering.setMode(SteeringMode.OFF);aim.setMode(AimMode.OFF);super.onPause()}
    override fun onConfigurationChanged(newConfig: Configuration) {super.onConfigurationChanged(newConfig);resetController()}
    override fun onStop() {steering.setMode(SteeringMode.OFF);aim.setMode(AimMode.OFF);connection.setForeground(false);super.onStop()}
    override fun onDestroy() {steering.close();aim.close();connection.disconnect();work.cancel();store.close();super.onDestroy()}
    private fun resetController(keepSteering: Boolean=false) {
        if(!keepSteering){steeringEnabled=false;aimEnabled=false;aim.setMode(AimMode.OFF)}
        steering.recenter();aim.recenter();connection.send("reset")
    }

    @Composable private fun NovaApp() {
        val net by connection.state.collectAsState()
        val savedPc by connection.trustedPc.collectAsState()
        var rememberPc by remember {mutableStateOf(true)}
        var forgetPc by remember {mutableStateOf(false)}
        var profiles by remember {mutableStateOf(listOf(defaultProfile()))}
        var profile by remember {mutableStateOf(defaultProfile())}
        var layerIndex by remember {mutableIntStateOf(0)}
        var editing by remember {mutableStateOf(false)}
        var previewing by remember {mutableStateOf(false)}
        var editorOptions by remember {mutableStateOf(EditorOptions())}
        var inspectorCanvas by remember {mutableStateOf(true)}
        var bindingTarget by remember {mutableStateOf<String?>(null)}
        var fullscreen by remember {mutableStateOf(false)}
        var library by remember {mutableStateOf(true)}
        var extraLayout by remember {mutableStateOf<ExtraLayout?>(null)}
        var labels by remember {mutableStateOf(preferences.getBoolean("controller-labels",true))}
        var pairing by remember {mutableStateOf(false)}
        DisposableEffect(pairing) {connection.pairingScreen(pairing);onDispose {}}
        var presetMenu by remember {mutableStateOf(false)}
        var mappingHelp by remember {mutableStateOf(false)}
        var deletionCandidate by remember {mutableStateOf<Profile?>(null)}
        var deleting by remember {mutableStateOf(false)}
        var deletionError by remember {mutableStateOf("")}
        var motionHub by remember {mutableStateOf(false)}
        var aimPanel by remember {mutableStateOf(false)}
        var aimSettings by remember {mutableStateOf(preferences.readAimSettings())}
        var steeringPanel by remember {mutableStateOf(false)}
        var steeringSettings by remember {mutableStateOf(preferences.readSteeringSettings())}
        var invitationText by remember {mutableStateOf("")}
        var pairingError by remember {mutableStateOf("")}
        var selected by remember {mutableStateOf<String?>(null)}
        var message by remember {mutableStateOf("")}
        var sensitivity by remember {mutableFloatStateOf(preferences.getFloat("pointer-sensitivity",1.5f).let {if(it.isFinite())it.coerceIn(.2f,4f) else 1.5f})}
        var host by remember {mutableStateOf(preferences.getString("host","").orEmpty())}
        var fingerprint by remember {mutableStateOf(preferences.getString("fingerprint","").orEmpty())}
        var code by remember {mutableStateOf("")}
        val undo=remember {mutableStateListOf<Profile>()}
        val redo=remember {mutableStateListOf<Profile>()}
        val layer=profile.layers[layerIndex.coerceIn(profile.layers.indices)]
        fun openSteering() {resetController();motionHub=true}
        fun openAim() {resetController();motionHub=false;aimPanel=true}
        fun closeAim() {preferences.saveAimSettings(aimSettings);aimPanel=false}
        fun closeSteering() {preferences.saveSteeringSettings(steeringSettings);steeringPanel=false}
        val browsing=library && !steeringPanel && !aimPanel && extraLayout==null
        val orientation=if(extraLayout==ExtraLayout.DESKTOP)ActivityInfo.SCREEN_ORIENTATION_FULL_USER
            else if(!browsing)ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else if(resources.configuration.smallestScreenWidthDp>=600)ActivityInfo.SCREEN_ORIENTATION_FULL_USER
            else ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
        SideEffect {if(requestedOrientation!=orientation)requestedOrientation=orientation}
        BackHandler(enabled=extraLayout!=null || steeringPanel || aimPanel || motionHub || !library) {
            if(extraLayout!=null){resetController();extraLayout=null;library=true}
            else if(aimPanel)closeAim()
            else if(motionHub)motionHub=false
            else if(steeringPanel)closeSteering()
            else if(fullscreen){resetController(keepSteering=true);fullscreen=false}
            else if(previewing){resetController();previewing=false;editing=true}
            else {resetController();library=true;editing=false}
        }
        SideEffect {steering.configure(steeringSettings);aim.configure(aimSettings)}
        LaunchedEffect(net.connected) {if(!net.connected){steeringEnabled=false;aimEnabled=false}}
        LaunchedEffect(net.output) {resetController()}
        DisposableEffect(controllerFocused,steeringPanel,library,editing,pairing,previewing,steeringEnabled,motionHub,aimPanel,aimEnabled,net.connected,net.armed,net.output,profile.id,layerIndex) {
            val mode=when {
                !controllerFocused || pairing || motionHub || aimPanel || aimEnabled || net.output!="keyboardMouse" -> SteeringMode.OFF
                steeringPanel -> SteeringMode.PREVIEW
                steeringEnabled && net.connected && !library && !editing && !previewing -> if(net.armed)SteeringMode.PLAY else SteeringMode.PREVIEW
                else -> SteeringMode.OFF
            }
            steering.setMode(mode)
            val aimMode=when {
                !controllerFocused || pairing || motionHub || steeringPanel || net.output!="keyboardMouse" -> AimMode.OFF
                aimPanel -> AimMode.PREVIEW
                aimEnabled && net.connected && !library && !editing && !previewing -> if(net.armed)AimMode.PLAY else AimMode.PREVIEW
                else -> AimMode.OFF
            }
            aim.setMode(aimMode)
            onDispose {steering.setMode(SteeringMode.OFF);aim.setMode(AimMode.OFF)}
        }
        fun replace(next: Profile,rememberUndo: Boolean=true) {
            if(!editing || rememberUndo) resetController()
            if(rememberUndo) {if(undo.size>=50)undo.removeAt(0);undo.add(profile);redo.clear()}
            profile=next;layerIndex=layerIndex.coerceIn(next.layers.indices)
            preferences.edit().putString("last-profile",next.id).apply()
        }
        fun updateControl(id: String,rememberUndo: Boolean=true,change: (Control)->Control) {
            replace(profile.copy(layers=profile.layers.mapIndexed {i,l->if(i==layerIndex) l.copy(controls=l.controls.map {if(it.id==id)change(it) else it}) else l}),rememberUndo)
        }
        DisposableEffect(fullscreen,extraLayout) {
            val bars=WindowCompat.getInsetsController(window,window.decorView)
            if(fullscreen || extraLayout==ExtraLayout.DRIVING) {bars.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE;bars.hide(WindowInsetsCompat.Type.systemBars())}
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
                val saved=withContext(Dispatchers.IO){store.initializeIfEmpty(starterProfiles())}
                profiles=saved;profile=saved.firstOrNull {it.id==preferences.getString("last-profile",null)} ?: saved.first()
            }
            catch(e: Exception){message="Could not load profiles: ${e.message}"}
        }
        fun connectInvitation(text: String) {
            try {
                val invite=PairingInvitation.decode(text)
                host=invite.host;fingerprint=invite.fingerprint;code=invite.code
                preferences.edit().putString("host",host).putString("fingerprint",fingerprint).apply()
                connection.connect(host,fingerprint,code,rememberPc)
                code="";invitationText="";pairingError="";pairing=false
            } catch(e: Exception) {pairingError=e.message ?: "This QR is not a NOVA invitation"}
        }
        val scanner=rememberLauncherForActivityResult(ScanContract()) {result->
            if(result.contents!=null)connectInvitation(result.contents)
            else {pairingError="Scan cancelled. Try again or paste the invitation from your PC.";pairing=true}
        }
        fun createLayout() {work.launch {
            try {
                val custom=newCustomProfile(UUID.randomUUID().toString());replace(custom);layerIndex=0;persist(custom)
                selected=null;inspectorCanvas=true;previewing=false;editing=true;library=false;fullscreen=false
            }catch(e: Exception){message="Could not create layout: ${e.message}"}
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
        if(extraLayout==ExtraLayout.DRIVING)DrivingScreen(net,controllerFocused && extraLayoutResumed && !pairing,
            onKey={type,id,action->connection.send(type,id,action)},onPad={connection.sendGamepad(it)},
            onMove={dx,dy->connection.send("move",dx=dx,dy=dy)},
            onBack={resetController();extraLayout=null;library=true},onStop={connection.disconnect("Emergency disconnect");extraLayout=null;library=true})
        else if(extraLayout==ExtraLayout.DESKTOP)DesktopControlsScreen(net,controllerFocused && extraLayoutResumed && !pairing,sensitivity,
            onInput={type,id,action,dx,dy->connection.send(type,id,action,dx,dy)},onScroll={connection.send("scroll",amount=it.coerceIn(-8,8)*120)},
            onRelease={connection.send("reset")},onBack={resetController();extraLayout=null;library=true},onStop={connection.disconnect("Emergency disconnect");extraLayout=null;library=true})
        else if(net.output=="gamepad" && !library && !editing && !previewing && !motionHub && !aimPanel && !steeringPanel)GamepadScreen(net.armed && controllerFocused,
            onState={connection.sendGamepad(it)},onBack={resetController();library=true},onStop={connection.disconnect("Emergency disconnect");library=true},status=net.message)
        else if(motionHub)MotionHub(onSteering={motionHub=false;steeringPanel=true},onAim={openAim()},onClose={motionHub=false})
        else if(aimPanel)AimScreen(aim,aimSettings,net.connected,net.armed,onSettings={aimSettings=it},onClose={closeAim()},
            onStart={closeAim();steeringEnabled=false;previewing=false;library=false;editing=false;aimEnabled=true},onConnect={pairing=true;pairingError=""})
        else if(steeringPanel) SteeringScreen(steering,steeringSettings,net.connected,
            onSettings={steeringSettings=it},onClose={closeSteering()},
            onStart={closeSteering();aimEnabled=false;previewing=false;library=false;editing=false;steeringEnabled=true},onConnect={pairing=true;pairingError=""})
        else if(library) LibraryScreen(profiles,profile.id,net,sensitivity,
            onConnect={pairing=true;pairingError=""},
            onSelect={p,edit->resetController();previewing=false;inspectorCanvas=true;replace(p);layerIndex=0;editing=edit;library=false;fullscreen=false;selected=null},
            onCreate={createLayout()},
            onSensitivity={sensitivity=it;preferences.edit().putFloat("pointer-sensitivity",it).apply()},onLabels={labels=!labels;preferences.edit().putBoolean("controller-labels",labels).apply()},labels=labels,
            onImport={importer.launch(arrayOf("application/json","text/plain","application/octet-stream"))},onSteering={openSteering()},
            onDelete={deletionError="";deletionCandidate=it},
            onInstallPreset={entry,downloaded->
                val local=downloaded.copy(id=UUID.randomUUID().toString(),name=entry.title)
                persist(local)
                getSharedPreferences("nova-presets",MODE_PRIVATE).edit().putString("${entry.id}-profile",local.id).putString("${entry.id}-hash",entry.sha256).apply()
            },rememberedPc=savedPc!=null,onGamepad={resetController();previewing=false;editing=false;library=false;fullscreen=false},
            onDriving={resetController();extraLayout=ExtraLayout.DRIVING},onDesktop={resetController();extraLayout=ExtraLayout.DESKTOP})
        else Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .then(if(fullscreen)Modifier else Modifier.safeDrawingPadding()).padding(if(fullscreen)0.dp else 8.dp)) {
            if(!fullscreen) {
            Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                FilledTonalButton(shape=MaterialTheme.shapes.small,onClick={resetController();if(previewing){previewing=false;editing=true}else{library=true;editing=false}}) {Text(if(previewing)"Back to editor" else "Library")}
                Column(Modifier.weight(1f).padding(start=8.dp)) {
                    Text(
                        if(previewing) "Preview · no PC input" else if(editing) "Editing · no PC input" else if(net.armed) "Live input" else if(net.connected) "Connected · test" else "Offline",
                        color=if(previewing || editing) NovaPalette.Muted else if(net.armed) NovaPalette.Waiting else if(net.connected) NovaPalette.Connected else NovaPalette.Muted,
                        style=MaterialTheme.typography.labelMedium,
                        maxLines=1,
                        overflow=TextOverflow.Ellipsis
                    )
                    if(net.connected) net.rttMs?.let {
                        Text("RTT $it ms",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Box {
                    TextButton(shape=MaterialTheme.shapes.small,onClick={presetMenu=true},modifier=Modifier.widthIn(max=170.dp)) {Text(profile.name,maxLines=1,overflow=TextOverflow.Ellipsis)}
                    DropdownMenu(expanded=presetMenu,onDismissRequest={presetMenu=false}) {
                        profiles.forEach {p->DropdownMenuItem(text={Text(p.name)},onClick={replace(p);layerIndex=0;undo.clear();redo.clear();presetMenu=false})}
                        HorizontalDivider()
                        DropdownMenuItem(text={Text("+ New layout")},onClick={presetMenu=false;createLayout()})
                    }
                }
                TextButton(shape=MaterialTheme.shapes.small,onClick={pairing=true;pairingError=""}) {Text("Connect PC")}
                TextButton(shape=MaterialTheme.shapes.small,onClick={resetController();if(previewing){previewing=false;editing=true}else editing=!editing;selected=null}) {Text(if(previewing) "Editor" else if(editing) "Play" else "Edit")}
                TextButton(shape=MaterialTheme.shapes.small,onClick={resetController(keepSteering=true);editing=false;fullscreen=true}) {Text("Full")}
                FilledTonalButton(shape=MaterialTheme.shapes.small,onClick={connection.disconnect("Emergency disconnect")},colors=ButtonDefaults.filledTonalButtonColors(containerColor=NovaPalette.StopSurface,contentColor=NovaPalette.Danger)) {Text("STOP")}
            }
            if(editing || profile.layers.size>1) Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                profile.layers.forEachIndexed {i,l->TextButton(shape=MaterialTheme.shapes.small,onClick={resetController();layerIndex=i;selected=null}) {Text(if(i==layerIndex) "[${l.name}]" else l.name)}}
                if(editing) {
                    TextButton(shape=MaterialTheme.shapes.small,onClick={work.launch {try {persist(profile.validate())}catch(e:Exception){message="Save failed: ${e.message}"}}}) {Text("Save")}
                    TextButton(onClick={resetController();previewing=true;editing=false}) {Text("Preview")}
                    TextButton(shape=MaterialTheme.shapes.small,onClick={exporter.launch("${profile.name}.nova.json")}) {Text("Export")}
                    TextButton(shape=MaterialTheme.shapes.small,onClick={importer.launch(arrayOf("application/json","text/plain","application/octet-stream"))}) {Text("Import")}

                }
            }
            }
            Row(Modifier.weight(1f)) {
                // Paint the safety rail through the cutout area; inset its actions, not the fullscreen surface.
                if(fullscreen) Column(Modifier.fillMaxHeight().background(NovaPalette.Surface)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start+WindowInsetsSides.Vertical))
                    .width(72.dp).padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    TextButton(shape=MaterialTheme.shapes.small,onClick={resetController(keepSteering=true);fullscreen=false},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),contentPadding=PaddingValues(0.dp)) {Text("Menu",style=MaterialTheme.typography.labelSmall)}
                    if(aimEnabled)AimQuickControls(aim,onOpen={openAim()},onDisable={aimEnabled=false;aim.setMode(AimMode.OFF)})
                    else SteeringQuickControls(steering,steeringEnabled,onOpen={openSteering()},onDisable={steeringEnabled=false;steering.setMode(SteeringMode.OFF)})
                    Spacer(Modifier.weight(1f))
                    TextButton(shape=MaterialTheme.shapes.small,onClick={connection.disconnect("Emergency disconnect");fullscreen=false},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),contentPadding=PaddingValues(0.dp)) {Text("STOP",color=NovaPalette.Danger,style=MaterialTheme.typography.labelSmall)}
                }
                AndroidView(factory={ctx->ControllerSurface(ctx).apply {contentDescription="Controller surface"}},modifier=Modifier.weight(1f).fillMaxHeight()
                    .then(if(fullscreen)Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End+WindowInsetsSides.Vertical)) else Modifier),update={surface ->
                    surface.controls=layer.controls;surface.editing=editing;surface.editorOptions=editorOptions;surface.labels=labels;surface.selected=selected;surface.sensitivity=sensitivity
                    surface.onInput={type,control,action,dx,dy->if(!editing && !previewing)connection.send(type,control,action,dx,dy)}
                    surface.onSelect={selected=it;inspectorCanvas=false}
                    surface.onDragStart={if(undo.size>=50)undo.removeAt(0);undo.add(profile);redo.clear()}
                    surface.onMove={id,x,y->updateControl(id,false){it.copy(x=x,y=y)}}
                    surface.invalidate()
                })
                if(editing) Column(Modifier.width(240.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(8.dp)) {
                    Text("Layout editor",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected=!inspectorCanvas,onClick={inspectorCanvas=false},label={Text("Control")})
                        FilterChip(selected=inspectorCanvas,onClick={inspectorCanvas=true},label={Text("Canvas")})
                    }
                    Row {
                        TextButton(shape=MaterialTheme.shapes.small,enabled=undo.isNotEmpty(),onClick={redo.add(profile);replace(undo.removeAt(undo.lastIndex),false)}) {Text("Undo")}
                        TextButton(shape=MaterialTheme.shapes.small,enabled=redo.isNotEmpty(),onClick={undo.add(profile);replace(redo.removeAt(redo.lastIndex),false)}) {Text("Redo")}
                    }
                    if(inspectorCanvas) {
                    Text("Drag to arrange. Green lines align controls.",style=MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                        EditorGrid.entries.forEach {grid->FilterChip(selected=editorOptions.grid==grid,onClick={editorOptions=editorOptions.copy(grid=grid)},label={Text(grid.label)})}
                    }
                    Row(verticalAlignment=Alignment.CenterVertically) {Text("Alignment guides",Modifier.weight(1f));Switch(checked=editorOptions.guides,onCheckedChange={editorOptions=editorOptions.copy(guides=it)})}
                    OutlinedTextField(value=profile.name,onValueChange={if(it.length<=80)replace(profile.copy(name=it))},label={Text("Profile name")})
                    Row {
                        TextButton(shape=MaterialTheme.shapes.small,onClick={work.launch {val copy=profile.copy(id=UUID.randomUUID().toString(),name=(profile.name+" copy").take(80));replace(copy);persist(copy)}}) {Text("Duplicate")}
                        if(canDeleteLayout(profile.id))TextButton(shape=MaterialTheme.shapes.small,onClick={deletionError="";deletionCandidate=profile}) {Text("Delete layout",color=NovaPalette.Danger)}
                    }
                    TextButton(shape=MaterialTheme.shapes.small,enabled=layer.controls.size<64,onClick={val c=Control(UUID.randomUUID().toString(),"NEW","key:32",.4f,.4f);replace(profile.copy(layers=profile.layers.mapIndexed {i,l->if(i==layerIndex)l.copy(controls=l.controls+c)else l}));selected=c.id;inspectorCanvas=false}) {Text("Add button")}
                    TextButton(shape=MaterialTheme.shapes.small,onClick={replace(defaultProfile().copy(id=profile.id,name=profile.name));selected=null}) {Text("Reset layout")}
                    TextButton(shape=MaterialTheme.shapes.small,onClick={labels=!labels}) {Text(if(labels)"Hide labels" else "Show labels")}
                    Text("Pointer sensitivity");Slider(value=sensitivity,onValueChange={sensitivity=it},valueRange=.2f..4f)
                    } else {
                    val c=layer.controls.firstOrNull {it.id==selected}
                    if(c!=null) {
                        key(c.id) {
                            var action by remember(c.action) {mutableStateOf(c.action)}
                            var advanced by remember {mutableStateOf(false)}
                            var sliderGesture by remember {mutableStateOf(false)}
                            fun beginSlider() {if(!sliderGesture){if(undo.size>=50)undo.removeAt(0);undo.add(profile);redo.clear();sliderGesture=true}}
                            OutlinedTextField(value=c.label,onValueChange={if(it.length<=40)updateControl(c.id){old->old.copy(label=it)}},label={Text("Button label")})
                            Text("Binding: ${bindingLabel(c.action)}",style=MaterialTheme.typography.titleSmall)
                            OutlinedButton(onClick={bindingTarget=c.id},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Choose binding")}
                            TextButton(onClick={advanced=!advanced}) {Text(if(advanced)"Hide binding code" else "Advanced binding code")}
                            if(advanced) {
                                OutlinedTextField(value=action,onValueChange={action=it.take(24)},label={Text("key:87 / mouse:left")},isError=!validAction(action))
                                TextButton(enabled=validAction(action),onClick={updateControl(c.id){it.copy(action=action)}}) {Text("Apply binding")}
                            }
                            Text("Align to canvas",style=MaterialTheme.typography.labelLarge)
                            Row {
                                listOf(-1 to "Left",0 to "Center",1 to "Right").forEach {(position,label)->TextButton(onClick={updateControl(c.id){alignControl(it,horizontal=position)}}) {Text(label)}}
                            }
                            Row {
                                listOf(-1 to "Top",0 to "Middle",1 to "Bottom").forEach {(position,label)->TextButton(onClick={updateControl(c.id){alignControl(it,vertical=position)}}) {Text(label)}}
                            }
                            Row {
                                FilterChip(selected=c.shape=="rounded",onClick={updateControl(c.id){it.copy(shape="rounded")}},label={Text("Rounded")})
                                Spacer(Modifier.width(6.dp))
                                FilterChip(selected=c.shape=="circle",onClick={updateControl(c.id){it.copy(shape="circle")}},label={Text("Circle")})
                            }
                            var kindMenu by remember {mutableStateOf(false)}
                            Box {
                                TextButton(shape=MaterialTheme.shapes.small,onClick={kindMenu=true}) {Text(when(c.kind){"moveStick"->"Type: Movement stick";"lookStick"->"Type: Look stick";"trackpad"->"Type: Touchpad";else->"Type: Button"})}
                                DropdownMenu(expanded=kindMenu,onDismissRequest={kindMenu=false}) {
                                    listOf("button" to "Button","moveStick" to "Movement stick","lookStick" to "Look stick","trackpad" to "Touchpad").forEach {(kind,title)->
                                        DropdownMenuItem(text={Text(title)},onClick={updateControl(c.id){it.copy(kind=kind,shape=if(kind.endsWith("Stick"))"circle" else it.shape)};kindMenu=false})
                                    }
                                }
                            }
                            if(c.kind!="button")Text(when(c.kind){"moveStick"->"Movement stick · WASD · diagonal + dead zone";"lookStick"->"Camera stick · hold to look";else->"Touchpad · drag to look"},style=MaterialTheme.typography.bodySmall)
                            Text("Width");Slider(value=c.w,onValueChange={v->beginSlider();updateControl(c.id,false){it.copy(w=v,x=it.x.coerceAtMost(1-v))}},onValueChangeFinished={sliderGesture=false},valueRange=.04f..1f)
                            Text("Height");Slider(value=c.h,onValueChange={v->beginSlider();updateControl(c.id,false){it.copy(h=v,y=it.y.coerceAtMost(1-v))}},onValueChangeFinished={sliderGesture=false},valueRange=.04f..1f)
                            Text("Opacity");Slider(value=c.opacity,onValueChange={v->beginSlider();updateControl(c.id,false){it.copy(opacity=v)}},onValueChangeFinished={sliderGesture=false},valueRange=.1f..1f)
                            Row {
                                TextButton(shape=MaterialTheme.shapes.small,enabled=layer.controls.size<64,onClick={val duplicate=c.copy(id=UUID.randomUUID().toString());replace(profile.copy(layers=profile.layers.mapIndexed {i,l->if(i==layerIndex)l.copy(controls=l.controls+duplicate)else l}));selected=duplicate.id}) {Text("Copy")}
                                TextButton(shape=MaterialTheme.shapes.small,enabled=layer.controls.size>1,onClick={replace(profile.copy(layers=profile.layers.mapIndexed {i,l->if(i==layerIndex)l.copy(controls=l.controls.filterNot {it.id==c.id})else l}));selected=null}) {Text("Delete")}
                            }
                        }
                    }
                        if(c==null)Text("Tap a control on the canvas to edit its label, binding and size.",style=MaterialTheme.typography.bodyMedium,color=NovaPalette.Muted)
                    }
                }
            }
            if(!fullscreen) Row(verticalAlignment=Alignment.CenterVertically) {
                Text(if(previewing)"Preview only · controls send no PC input" else if(editing)"Editing · controls send no PC input" else if(message.isNotEmpty())message else net.message,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                if(steeringEnabled)TextButton(onClick={steering.recenter()}) {Text("Center",style=MaterialTheme.typography.labelSmall)}
                TextButton(onClick={openSteering()}) {Text(if(aimEnabled) "Gyro aim · Settings" else if(steeringEnabled) "Gyro · Settings" else "Motion controls",style=MaterialTheme.typography.labelSmall)}
                if(layer.controls.any {it.kind=="moveStick"}) TextButton(shape=MaterialTheme.shapes.small,onClick={mappingHelp=true}) {Text("Bindings",style=MaterialTheme.typography.labelSmall)}
            }
        }
        }
        bindingTarget?.let {id->
            layer.controls.firstOrNull {it.id==id}?.let {control->BindingPicker(control.action,onChoose={value->updateControl(id){it.copy(action=value)};bindingTarget=null},onClose={bindingTarget=null})}
        }
        deletionCandidate?.let {candidate ->
            AlertDialog(onDismissRequest={if(!deleting)deletionCandidate=null},title={Text("Delete layout?")},text={
                Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text("Delete “${candidate.name}” from this phone? Export a copy first if you want to keep it.")
                    if(deletionError.isNotEmpty())Text(deletionError,color=MaterialTheme.colorScheme.error)
                }
            },confirmButton={TextButton(enabled=!deleting,onClick={work.launch {
                if(deleting)return@launch
                deleting=true;deletionError=""
                try {
                    if(profile.id==candidate.id)resetController()
                    val remaining=withContext(Dispatchers.IO){store.delete(candidate.id)}
                    profiles=remaining.sortedBy {it.name}
                    undo.removeAll {it.id==candidate.id};redo.removeAll {it.id==candidate.id}
                    if(profile.id==candidate.id) {
                        replace(remaining.firstOrNull {it.id=="default"} ?: remaining.first(),false)
                        layerIndex=0;selected=null;editing=false;fullscreen=false;library=true;undo.clear();redo.clear()
                    }
                    message="Layout deleted";deletionCandidate=null
                } catch(e: CancellationException) {throw e}
                catch(e: Exception) {deletionError="Could not delete layout: ${e.message ?: "Try again"}"}
                finally {deleting=false}
            }}) {Text(if(deleting)"Deleting…" else "Delete",color=NovaPalette.Danger)}},
                dismissButton={TextButton(enabled=!deleting,onClick={deletionCandidate=null}) {Text("Cancel")}})
        }
        if(mappingHelp) AlertDialog(onDismissRequest={mappingHelp=false},title={Text("Controller bindings")},text={
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("A familiar controller layout, mapped to keyboard + mouse. Adjust each button in Edit for your game's bindings.")
                Spacer(Modifier.height(12.dp))
                Text("The movement stick sends WASD. The Look stick and touchpad move the mouse. Each button uses the binding shown in Edit. Imported layouts can use different bindings.")
                Spacer(Modifier.height(12.dp))
                Text("The joystick layout sends keyboard and mouse input. It is not a native gamepad. Hold Shift, Ctrl or Alt with another finger while pressing a keyboard key to use a modifier.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },confirmButton={TextButton(shape=MaterialTheme.shapes.small,onClick={mappingHelp=false}) {Text("Play")}})
        if(forgetPc) AlertDialog(onDismissRequest={forgetPc=false},title={Text("Forget this PC?")},text={Text("NOVA will stop connecting to this PC automatically. Scan its QR to pair again.")},confirmButton={TextButton(onClick={try {connection.forgetPc();forgetPc=false} catch(_: Exception) {pairingError="Could not forget this PC. Try again.";forgetPc=false}}) {Text("Forget")}},dismissButton={TextButton(onClick={forgetPc=false}) {Text("Cancel")}})
        if(pairing) ConnectionPanel(net,savedPc?.name,rememberPc,invitationText,pairingError,
            onRemember={rememberPc=it},onInvitation={invitationText=it},
            onScan={pairingError="";resetController();scanner.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("Scan the QR in your NOVA PC companion").setBeepEnabled(false).setOrientationLocked(false))},
            onSubmit={connectInvitation(invitationText)},onReconnect={connection.reconnect();pairing=false},
            onForget={forgetPc=true},onClose={pairing=false})
    }
}
