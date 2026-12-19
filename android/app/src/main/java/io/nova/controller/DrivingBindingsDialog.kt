package io.nova.controller

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.nova.controller.domain.*

@Composable fun DrivingBindingsDialog(current: DrivingControls,onSave: (DrivingControls)->Unit,onClose: ()->Unit) {
    var draft by remember{mutableStateOf(current)}
    var bank by remember{mutableStateOf(DrivingBank.MAIN)}
    var picking by remember{mutableStateOf<DrivingAction?>(null)}
    var cameraHold by remember{mutableStateOf(false)}
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(10.dp),shape=MaterialTheme.shapes.extraLarge,color=NovaPalette.Surface) {
            Column(Modifier.padding(horizontal=16.dp,vertical=8.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("Driving bindings",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                    TextButton(onClick={draft=DrivingControls()}){Text("Defaults")}
                    TextButton(onClick=onClose){Text("Cancel")}
                    Button(onClick={onSave(draft.validate())}){Text("Save")}
                }
                LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {items(DrivingBank.entries){item->FilterChip(selected=bank==item,onClick={bank=item},label={Text(item.title)})}}
                Text("General starting bindings. Match your game’s controls; tap toggles, hold continuous actions.",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
                LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(vertical=10.dp)) {
                    items(DrivingAction.entries.filter{it.bank==bank},key={it.id}) {action->
                        Row(Modifier.fillMaxWidth().heightIn(min=52.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                            if(action.bank==DrivingBank.CUSTOM)OutlinedTextField(value=draft.names[action]?:action.title,onValueChange={draft=draft.copy(names=draft.names+(action to it.filterNot{char->char.isISOControl()}.take(18)))},label={Text(action.title)},singleLine=true,modifier=Modifier.weight(1f))
                            else Text(action.title,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
                            OutlinedButton(onClick={picking=action},modifier=Modifier.widthIn(min=110.dp).semantics{contentDescription="Keyboard binding for ${action.title}"}){Text(drivingKeyLabel(draft.binding(action).key))}
                            if(action in drivingFixedAxes)Text(when(action){DrivingAction.GAS->"RT";DrivingAction.BRAKE->"LT";else->"Left stick X"},Modifier.width(108.dp),style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
                            else DrivingPadBinding(draft.binding(action).button,action.title){button->draft=draft.copy(bindings=draft.bindings+(action to draft.binding(action).copy(button=button)))}
                        }
                    }
                    if(bank==DrivingBank.CAMERA){
                        item {Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Camera pad hold",style=MaterialTheme.typography.bodyMedium);Text("Optional key or mouse button held while dragging LOOK.",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)};OutlinedButton(onClick={cameraHold=true}){Text(if(draft.cameraHold.isEmpty())"Free look"else drivingKeyLabel(draft.cameraHold))}}}
                        item {Text("Mouse camera sensitivity · ${"%.1f".format(draft.cameraSensitivity)}",style=MaterialTheme.typography.bodySmall);Slider(draft.cameraSensitivity,{draft=draft.copy(cameraSensitivity=it)},valueRange=.2f..4f,modifier=Modifier.semantics{contentDescription="Driving camera sensitivity"})}
                    }
                    item {Text("Right column: optional gamepad button. Steering uses left stick X, pedals RT/LT, LOOK the right stick. PC output mode is chosen on the companion.",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)}
                }
            }
        }
    }
    picking?.let{action->DrivingKeyPicker(draft.binding(action).key,onChoose={key->draft=draft.copy(bindings=draft.bindings+(action to draft.binding(action).copy(key=key)));picking=null},onClose={picking=null})}
    if(cameraHold)DrivingKeyPicker(draft.cameraHold,onChoose={draft=draft.copy(cameraHold=it);cameraHold=false},onClose={cameraHold=false})
}

@Composable private fun DrivingPadBinding(value: Int,label: String,onChoose: (Int)->Unit){
    var menu by remember{mutableStateOf(false)}
    Box {OutlinedButton(onClick={menu=true},modifier=Modifier.width(108.dp).semantics{contentDescription="Gamepad binding for $label"}){Text(drivingPadButtons[value]?:"Unassigned")}
        DropdownMenu(menu,{menu=false},modifier=Modifier.heightIn(max=300.dp)){drivingPadButtons.forEach{(button,name)->DropdownMenuItem(text={Text(name)},onClick={onChoose(button);menu=false})}}
    }
}

/** Complete keyboard choices for this add-on; shared layout binding UI is untouched. */
@Composable private fun DrivingKeyPicker(current: String,onChoose: (String)->Unit,onClose: ()->Unit){
    var search by remember{mutableStateOf("")}
    val choices=drivingKeyChoices
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(10.dp),shape=MaterialTheme.shapes.extraLarge,color=NovaPalette.Surface){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){Text("Choose a driving binding",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);TextButton(onClick={onChoose("")}){Text("Unassign")};TextButton(onClick=onClose){Text("Close")}}
            OutlinedTextField(search,{search=it.take(40)},label={Text("Find a key or mouse button")},singleLine=true,modifier=Modifier.fillMaxWidth())
            LazyVerticalGrid(GridCells.Adaptive(110.dp),modifier=Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                items(choices.filter{it.label.contains(search,true)||it.group.contains(search,true)||it.action.contains(search,true)},key={it.action}){choice->OutlinedButton(onClick={onChoose(choice.action)},modifier=Modifier.heightIn(min=48.dp),border=BorderStroke(1.dp,if(choice.action==current)NovaPalette.Accent else NovaPalette.Outline)){Text(choice.label)}}
            }
        }}
    }
}
