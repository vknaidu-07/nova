package io.nova.controller

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.nova.controller.domain.*

@Composable fun BindingPicker(current: String,onChoose: (String)->Unit,onClose: ()->Unit) {
    var search by remember {mutableStateOf("")}
    var group by remember {mutableStateOf(if(current.startsWith("mouse:"))"Mouse" else "Keys")}
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(16.dp),contentAlignment=Alignment.Center) {
            Surface(Modifier.widthIn(max=720.dp).fillMaxWidth().fillMaxHeight(),shape=MaterialTheme.shapes.extraLarge,color=NovaPalette.Surface) {
                Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Text("Choose a binding",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                        TextButton(onClick=onClose,modifier=Modifier.heightIn(min=48.dp)) {Text("Close")}
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
                        listOf("Keys","Mouse").forEach {name->FilterChip(selected=group==name,onClick={group=name},label={Text(name)})}
                        OutlinedTextField(value=search,onValueChange={search=it.take(60)},label={Text("Find a key")},singleLine=true,modifier=Modifier.weight(1f))
                    }
                    LazyVerticalGrid(columns=GridCells.Adaptive(100.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.weight(1f)) {
                        items(bindingChoices.filter {it.group==group && (it.label.contains(search,true)||it.action.contains(search,true))},key={it.action}) {choice->
                            OutlinedButton(onClick={onChoose(choice.action)},modifier=Modifier.heightIn(min=48.dp),border=BorderStroke(1.dp,if(choice.action==current)NovaPalette.Accent else NovaPalette.Outline),contentPadding=PaddingValues(8.dp)) {Text(choice.label)}
                        }
                    }
                }
            }
        }
    }
}
