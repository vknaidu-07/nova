package io.nova.controller

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.nova.controller.data.ConnectionState

@Composable fun ConnectionPanel(
    net: ConnectionState,pcName: String?,remember: Boolean,invitation: String,error: String,
    onRemember: (Boolean)->Unit,onInvitation: (String)->Unit,onScan: ()->Unit,onSubmit: ()->Unit,
    onReconnect: ()->Unit,onForget: ()->Unit,onClose: ()->Unit
) {
    var paste by remember {mutableStateOf(false)}
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize().safeDrawingPadding().imePadding(),color=NovaPalette.Background) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val compact=maxWidth<600.dp
                Column(Modifier.fillMaxSize().padding(if(compact)20.dp else 28.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Text("Your PC, connected.",Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall)
                        TextButton(onClick=onClose,modifier=Modifier.heightIn(min=48.dp)) {Text("Close")}
                    }
                    Column(Modifier.weight(1f).widthIn(max=640.dp).align(Alignment.CenterHorizontally).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        Text(net.message,style=MaterialTheme.typography.bodyMedium,color=if(net.connected)NovaPalette.Connected else NovaPalette.Muted)
                        if(pcName!=null) Surface(shape=MaterialTheme.shapes.large,color=NovaPalette.Surface,border=BorderStroke(1.dp,NovaPalette.Border)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                                Text(pcName,style=MaterialTheme.typography.titleLarge)
                                Text("NOVA remembers this PC. Open both apps on the same Wi-Fi to reconnect.",style=MaterialTheme.typography.bodyMedium,color=NovaPalette.Muted)
                                Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                    Button(enabled=!net.connected,onClick=onReconnect,colors=novaButtonColors(),modifier=Modifier.heightIn(min=48.dp)) {Text("Reconnect")}
                                    TextButton(onClick=onForget,modifier=Modifier.heightIn(min=48.dp)) {Text("Forget PC")}
                                }
                            }
                        }
                        Text(if(pcName==null)"Connect in a moment." else "Pair another PC",style=MaterialTheme.typography.titleLarge)
                        Text("Use the same Wi-Fi, open NOVA on your PC, then scan its QR. Approve the request on that PC.",style=MaterialTheme.typography.bodyLarge,color=NovaPalette.Muted)
                        Button(onClick=onScan,colors=novaButtonColors(),modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)) {Text("Scan PC QR")}
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                            Checkbox(checked=remember,onCheckedChange=onRemember)
                            Text("Remember this PC",style=MaterialTheme.typography.bodyMedium)
                        }
                        Text("Real input stays off until you enable it on PC.",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
                        TextButton(onClick={paste=!paste},modifier=Modifier.heightIn(min=48.dp)) {Text(if(paste)"Hide invitation field" else "Use a copied invitation instead")}
                        if(paste) {
                            Text("Choose Copy invitation on PC and paste it here.",style=MaterialTheme.typography.bodyMedium,color=NovaPalette.Muted)
                            OutlinedTextField(value=invitation,onValueChange={if(it.length<=2048)onInvitation(it)},modifier=Modifier.fillMaxWidth(),label={Text("Pairing invitation")},minLines=3,maxLines=5)
                            Button(enabled=invitation.isNotBlank(),onClick=onSubmit,colors=novaButtonColors(),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Connect with invitation")}
                        }
                        if(error.isNotEmpty())Text(error,color=MaterialTheme.colorScheme.error)
                        Text("QR invitations expire after two minutes. Only scan a PC you trust.",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}
