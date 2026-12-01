package io.nova.controller

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.nova.controller.data.PresetClient
import io.nova.controller.domain.*
import kotlinx.coroutines.*

@Composable fun PresetLibrary(profiles: List<Profile>,onInstall: suspend (PresetEntry,Profile)->Unit,onPlay: (Profile)->Unit,onDelete: (Profile)->Unit,modifier: Modifier=Modifier) {
    val context=LocalContext.current
    val preferences=remember {context.getSharedPreferences("nova-presets",android.content.Context.MODE_PRIVATE)}
    val client=remember {PresetClient(context)}
    val scope=rememberCoroutineScope()
    var entries by remember {mutableStateOf(emptyList<PresetEntry>())}
    var loading by remember {mutableStateOf(false)}
    var message by remember {mutableStateOf("")}
    var preview by remember {mutableStateOf<PresetEntry?>(null)}
    var downloaded by remember {mutableStateOf<Profile?>(null)}
    var previewError by remember {mutableStateOf("")}
    var previewJob by remember {mutableStateOf<Job?>(null)}
    var generation by remember {mutableIntStateOf(0)}
    var installing by remember {mutableStateOf(false)}
    fun installed(entry: PresetEntry)=profiles.firstOrNull {it.id==preferences.getString("${entry.id}-profile",null)}
    fun refresh() {
        if(loading)return
        loading=true;message=""
        scope.launch {
            try {
                if(entries.isEmpty())entries=withContext(Dispatchers.IO){client.cachedCatalog()}.orEmpty()
                entries=withContext(Dispatchers.IO){client.catalog()}
            }catch(e: CancellationException){throw e}
            catch(_: Exception){message=if(entries.isEmpty())"Connect to the internet to browse optional presets. Your saved layouts still work offline." else "Offline · showing the last saved catalog. Previously previewed layouts may be available."}
            finally {loading=false}
        }
    }
    fun closePreview() {if(!installing){generation++;previewJob?.cancel();preview=null;downloaded=null}}
    fun open(entry: PresetEntry) {
        generation++;val current=generation;previewJob?.cancel();preview=entry;downloaded=null;previewError=""
        previewJob=scope.launch {
            try {val loaded=withContext(Dispatchers.IO){client.profile(entry)};if(generation==current)downloaded=loaded}
            catch(e: CancellationException){throw e}
            catch(_: Exception){if(generation==current)previewError="Couldn't verify or download this preset. Refresh the catalog and try again."}
        }
    }
    LaunchedEffect(Unit){refresh()}
    Column(modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text("Optional downloads",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
            TextButton(enabled=!loading,onClick={refresh()},modifier=Modifier.heightIn(min=48.dp)) {Text(if(loading)"Refreshing…" else "Refresh")}
        }
        if(message.isNotEmpty())Text(message,style=MaterialTheme.typography.bodyMedium,color=NovaPalette.Muted)
        if(loading && entries.isEmpty())CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
        LazyVerticalGrid(columns=GridCells.Adaptive(260.dp),horizontalArrangement=Arrangement.spacedBy(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp),modifier=Modifier.weight(1f),contentPadding=PaddingValues(bottom=20.dp)) {
            items(entries,key={it.id}) {entry->
                val local=installed(entry)
                val current=local!=null && preferences.getString("${entry.id}-hash",null)==entry.sha256
                OutlinedCard(shape=MaterialTheme.shapes.extraLarge,colors=CardDefaults.outlinedCardColors(containerColor=NovaPalette.Surface),border=BorderStroke(1.dp,NovaPalette.Border)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Text(entry.title,style=MaterialTheme.typography.titleLarge)
                        Text(entry.description,style=MaterialTheme.typography.bodyMedium,color=NovaPalette.Muted)
                        Text(if(current)"Installed · editable on this device" else "Keyboard + mouse · ${(entry.bytes/1024.0).toInt().coerceAtLeast(1)} KB",style=MaterialTheme.typography.bodySmall,color=if(current)NovaPalette.Connected else NovaPalette.Muted)
                        if(local!=null)OutlinedButton(onClick={onPlay(local)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Open installed layout")}
                        Button(enabled=entry.minAppCode<=BuildConfig.VERSION_CODE,onClick={open(entry)},colors=novaButtonColors(),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text(if(entry.minAppCode>BuildConfig.VERSION_CODE)"App update required" else if(current)"Preview" else if(local!=null)"Preview new copy" else "Preview & install")}
                        if(local!=null)TextButton(onClick={onDelete(local)},modifier=Modifier.heightIn(min=48.dp)) {Text("Remove installed layout",color=NovaPalette.Danger)}
                    }
                }
            }
        }
    }
    preview?.let {entry->
        Dialog(onDismissRequest={closePreview()},properties=DialogProperties(usePlatformDefaultWidth=false)) {
            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),contentAlignment=Alignment.Center) {
                Surface(Modifier.widthIn(max=760.dp).fillMaxWidth().fillMaxHeight(.95f),shape=MaterialTheme.shapes.extraLarge,color=NovaPalette.Surface) {
                    Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Text(entry.title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                            TextButton(enabled=!installing,onClick={closePreview()},modifier=Modifier.heightIn(min=48.dp)) {Text("Close")}
                        }
                        if(downloaded==null && previewError.isEmpty())Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){CircularProgressIndicator()}
                        downloaded?.let {profile->
                            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center) {
                                val previewHeight=minOf(maxHeight,maxWidth/2.2f)
                                LayoutThumbnail(profile,Modifier.width(previewHeight*2.2f).height(previewHeight))
                            }
                            Text("${profile.layers.sumOf {it.controls.size}} controls · keyboard and mouse",style=MaterialTheme.typography.bodyMedium)
                            Text("Installs as a new editable layout. Your existing controls and customizations stay saved.",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
                        }
                        if(previewError.isNotEmpty())Text(previewError,color=NovaPalette.Danger)
                        Button(enabled=downloaded!=null && !installing,colors=novaButtonColors(),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),onClick={
                            val profile=downloaded ?: return@Button
                            if(installing)return@Button
                            installing=true
                            scope.launch {
                                try {onInstall(entry,profile);installing=false;closePreview();message="Installed · choose Open installed layout to play."}
                                catch(e: CancellationException){throw e}
                                catch(_: Exception){previewError="Could not save the preset. Your existing layouts are unchanged."}
                                finally {installing=false}
                            }
                        }) {Text(if(installing)"Installing…" else if(installed(entry)!=null)"Install another copy" else "Install layout")}
                    }
                }
            }
        }
    }
}
