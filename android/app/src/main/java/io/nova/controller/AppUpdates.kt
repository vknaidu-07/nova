package io.nova.controller

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.nova.controller.data.AppUpdateClient
import io.nova.controller.domain.*
import kotlinx.coroutines.*

@Composable fun AppUpdates(settings: Boolean) {
    val context=LocalContext.current
    val prefs=remember {context.getSharedPreferences("nova-updates",Context.MODE_PRIVATE)}
    var source by remember {mutableStateOf(prefs.getString("source",null)?.takeIf {it.isNotBlank()} ?: BuildConfig.UPDATE_MANIFEST_URL)}
    var release by remember {mutableStateOf(runCatching {AppRelease.decode(prefs.getString("latest","").orEmpty())}
        .getOrNull()?.takeIf {it.isUpdateFor(BuildConfig.VERSION_CODE,Build.VERSION.SDK_INT)})}
    var checking by remember {mutableStateOf(false)}
    var status by remember {mutableStateOf("")}
    var configure by remember {mutableStateOf(false)}
    var draft by remember {mutableStateOf(source)}
    var sourceError by remember {mutableStateOf("")}
    val client=remember {AppUpdateClient()}
    val scope=rememberCoroutineScope()
    suspend fun check() {
        if(checking || source.isBlank())return
        checking=true;status="Checking for updates…"
        try {
            val found=withContext(Dispatchers.IO){client.check(source)}
            release=found.takeIf {it.isUpdateFor(BuildConfig.VERSION_CODE,Build.VERSION.SDK_INT)}
            status=if(found.versionCode>BuildConfig.VERSION_CODE && found.minSdk>Build.VERSION.SDK_INT)"The next version requires a newer Android version."
                else if(release!=null)"NOVA ${found.versionName} is available" else "You're up to date"
            prefs.edit().putLong("last-check",System.currentTimeMillis()).putString("latest",found.encode()).apply()
        }catch(e: CancellationException){throw e}
        catch(e: Exception){status="Couldn't check for updates. Check your internet connection and try again."}
        finally {checking=false}
    }
    LaunchedEffect(source) {
        if(source.isNotBlank() && System.currentTimeMillis()-prefs.getLong("last-check",0)>24*60*60*1000L)check()
    }
    if(settings || release!=null) OutlinedCard(Modifier.fillMaxWidth().padding(bottom=8.dp)) {
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(if(release!=null)"Update available" else "App updates",style=MaterialTheme.typography.titleMedium)
            if(settings)Text("Installed: ${BuildConfig.VERSION_NAME}",style=MaterialTheme.typography.bodySmall)
            Text(if(source.isBlank())"Online updates will be available once NOVA's download service is connected." else status.ifBlank {"Check for a newer version over the internet."},style=MaterialTheme.typography.bodySmall)
            release?.let {next->
                if(next.notes.isNotBlank())Text(next.notes,style=MaterialTheme.typography.bodySmall,maxLines=3)
                Button(onClick={
                    try {context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(next.apkUrl)))}
                    catch(e: Exception){status="No browser available. Install a browser to download the update."}
                }) {Text("Download ${next.versionName}")}
                Text("Open the downloaded APK and approve Update. Your saved layouts stay on this phone.",style=MaterialTheme.typography.bodySmall)
                if(!settings)TextButton(onClick={release=null}) {Text("Later")}
            }
            if(settings)Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                TextButton(enabled=source.isNotBlank() && !checking,onClick={scope.launch {check()}}) {Text(if(checking)"Checking…" else "Check for updates")}
                TextButton(enabled=!checking,onClick={draft=source;sourceError="";configure=true}) {Text("Update source")}
            }
        }
    }
    if(configure)AlertDialog(onDismissRequest={configure=false},title={Text("Update source")},text={Column {
        Text("Use the update address provided by NOVA. Only use a source you trust.")
        OutlinedTextField(value=draft,onValueChange={draft=it;sourceError=""},label={Text("HTTPS update manifest URL")},singleLine=true,isError=sourceError.isNotEmpty())
        if(sourceError.isNotEmpty())Text(sourceError,color=MaterialTheme.colorScheme.error)
    }},confirmButton={TextButton(onClick={
        try {
            val next=if(draft.isBlank())"" else secureUpdateUrl(draft.trim())
            prefs.edit().putString("source",next).remove("last-check").remove("latest").apply()
            source=next;release=null;status="";configure=false
        }catch(e: Exception){sourceError=e.message ?: "Invalid update address"}
    }) {Text("Save")}},dismissButton={TextButton(onClick={configure=false}) {Text("Cancel")}})
}
