package io.nova.controller.domain

data class BindingChoice(val action: String,val label: String,val group: String)
val bindingChoices: List<BindingChoice> = buildList {
    addAll(listOf(32 to "Space",13 to "Enter",27 to "Escape",9 to "Tab",8 to "Backspace",16 to "Shift",17 to "Ctrl",18 to "Alt",
        37 to "← Left",38 to "↑ Up",39 to "→ Right",40 to "↓ Down",20 to "Caps Lock",46 to "Delete",45 to "Insert",36 to "Home",35 to "End",33 to "Page Up",34 to "Page Down")
        .map {(code,name)->BindingChoice("key:$code",name,"Keys")})
    for(letter in 'A'..'Z')add(BindingChoice("key:${letter.code}",letter.toString(),"Keys"))
    for(number in 0..9)add(BindingChoice("key:${48+number}",number.toString(),"Keys"))
    for(number in 1..12)add(BindingChoice("key:${111+number}","F$number","Keys"))
    addAll(listOf(BindingChoice("mouse:left","Left click","Mouse"),BindingChoice("mouse:right","Right click","Mouse"),BindingChoice("mouse:middle","Middle click","Mouse")))
}
fun bindingLabel(action: String)=bindingChoices.firstOrNull {it.action==action}?.label ?: "Key ${action.removePrefix("key:")}"
