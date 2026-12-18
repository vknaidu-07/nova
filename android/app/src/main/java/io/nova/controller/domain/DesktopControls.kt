package io.nova.controller.domain

/** Separate utility layout; existing starter/saved profiles are never rewritten. */
fun desktopControlsProfile(): Profile {
    data class Key(val label: String,val code: Int,val weight: Float=1f)
    fun letters(text: String)=text.map {Key(it.toString(),it.code)}
    fun layer(id: String,name: String,rows: List<List<Key>>): Layer {
        val rowHeight=.96f/rows.size
        return Layer(id,name,rows.flatMapIndexed {row,keys->
            val unit=(.96f-.004f*(keys.size-1))/keys.sumOf {it.weight.toDouble()}.toFloat();var x=.02f
            keys.mapIndexed {column,key->
                val width=unit*key.weight
                Control("desktop-$id-$row-$column",key.label,"key:${key.code}",x,.02f+row*rowHeight,width,rowHeight-.014f)
                    .also{x+=width+.004f}
            }
        })
    }
    val keyboard=layer("keyboard","Keyboard",listOf(
        "1234567890".map {Key(it.toString(),it.code)}+listOf(Key("−",189),Key("=",187),Key("⌫",8,1.5f)),
        listOf(Key("Tab",9,1.4f))+letters("QWERTYUIOP")+listOf(Key("[",219),Key("]",221)),
        listOf(Key("Caps",20,1.5f))+letters("ASDFGHJKL")+listOf(Key(";",186),Key("'",222),Key("Enter",13,1.8f)),
        listOf(Key("Shift",16,1.8f))+letters("ZXCVBNM")+listOf(Key(",",188),Key(".",190),Key("/",191),Key("\\",220)),
        listOf(Key("Ctrl",17,1.3f),Key("Win",91),Key("Alt",18),Key("Space",32,4f),Key("←",37),Key("↑",38),Key("↓",40),Key("→",39))
    ))
    val functions=layer("functions","F-keys",listOf(
        listOf(Key("Esc",27))+(1..6).map {Key("F$it",111+it)},
        (7..12).map {Key("F$it",111+it)}+Key("Delete",46,1.2f),
        listOf(Key("Insert",45),Key("Home",36),Key("End",35),Key("Page ↑",33),Key("Page ↓",34)),
        listOf(Key("Ctrl",17),Key("Shift",16),Key("Alt",18),Key("Print",44),Key("`",192),Key("Enter",13))
    ))
    val mouse=touchpadKeyboardProfile().layers.first().copy(controls=touchpadKeyboardProfile().layers.first().controls.map {it.copy(id="desktop-${it.id}")})
    return Profile(id="nova-desktop-controls",name="Desktop controls",layers=listOf(mouse,keyboard,functions)).validate()
}
