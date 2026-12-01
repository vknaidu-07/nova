package io.nova.controller

import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.nova.controller.data.ConnectionState
import io.nova.controller.domain.DiagnosticSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable fun HelpDiagnostics(net: ConnectionState,layoutCount: Int,rememberedPc: Boolean) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var report by remember {mutableStateOf<String?>(null)}
    var exporting by remember {mutableStateOf(false)}
    var message by remember {mutableStateOf("")}
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        val contents=report
        if(uri!=null && contents!=null)scope.launch {
            exporting=true
            try {withContext(Dispatchers.IO){context.contentResolver.openOutputStream(uri,"wt")?.use {it.write(contents.toByteArray(Charsets.UTF_8))}?:error("No output stream")};message="Diagnostics saved. Share the file only when you choose to."}
            catch(_: Exception){message="Could not save diagnostics. Choose a writable folder and try again."}
            finally {exporting=false}
        }
    }
    Text("Help & diagnostics",style=MaterialTheme.typography.titleLarge)
    Text("Pair once by QR. For reconnects, open NOVA on PC, use the same local network and tap Reconnect. PC STOP pauses reconnect until you choose Allow reconnect there.",color=NovaPalette.Muted,style=MaterialTheme.typography.bodyMedium)
    Text("If look feels wrong, focus the game and check its mouse sensitivity. Gyro aiming and touch look need a mouse-compatible game. A layout's appearance does not make it a native console controller.",color=NovaPalette.Muted,style=MaterialTheme.typography.bodyMedium)
    OutlinedButton(onClick={
        val hasGyro=context.getSystemService(SensorManager::class.java).getDefaultSensor(Sensor.TYPE_GYROSCOPE)!=null
        report=DiagnosticSummary(BuildConfig.VERSION_NAME,BuildConfig.VERSION_CODE,Build.VERSION.SDK_INT,net.connected,net.armed,net.rttMs,layoutCount,hasGyro,rememberedPc).json()
    },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Review diagnostics")}
    TextButton(onClick={try {context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://nova-vknaidu-07s-projects.vercel.app/help.html")))}catch(_: Exception){message="Open the NOVA download website for setup help."}},modifier=Modifier.heightIn(min=48.dp)){Text("Setup, privacy & compatibility")}
    if(message.isNotEmpty())Text(message,color=NovaPalette.Muted,style=MaterialTheme.typography.bodySmall)
    if(report!=null)AlertDialog(onDismissRequest={if(!exporting)report=null},title={Text("Review diagnostics")},text={
        Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text("This report excludes PC addresses, pairing credentials, layout contents and input events. Nothing is uploaded automatically.")
            SelectionContainer {Text(report!!,style=MaterialTheme.typography.bodySmall)}
        }
    },confirmButton={TextButton(enabled=!exporting,onClick={save.launch("NOVA-diagnostics.json")}){Text(if(exporting)"Saving…" else "Save file")}},dismissButton={TextButton(enabled=!exporting,onClick={report=null}){Text("Close")}})
}
