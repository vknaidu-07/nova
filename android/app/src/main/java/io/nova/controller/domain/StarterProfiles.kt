package io.nova.controller.domain

/** The only layouts seeded on a fresh public installation. No game-specific assets. */
fun starterProfiles(): List<Profile> = listOf(defaultProfile(),joystickProfile())

/** Starter layouts stay available; created, duplicated and imported layouts can be removed. */
fun canDeleteLayout(id: String): Boolean = id != "default" && id != "nova-joystick"

fun touchpadKeyboardProfile(): Profile {
    val mouse=Layer("touchpad","Touchpad",listOf(
        Control("touchpad","TOUCHPAD","mouse:left",.02f,.02f,.96f,.72f,kind="trackpad"),
        Control("left-click","Left click","mouse:left",.02f,.78f,.30f,.19f),
        Control("middle-click","Middle click","mouse:middle",.34f,.78f,.32f,.19f),
        Control("right-click","Right click","mouse:right",.68f,.78f,.30f,.19f)
    ))
    data class Key(val text: String,val code: Int,val weight: Float=1f)
    fun letters(text: String)=text.map {Key(it.toString(),it.code)}
    val rows=listOf(
        listOf(Key("Esc",27))+"1234567890".map {Key(it.toString(),it.code)}+Key("⌫",8,1.5f),
        listOf(Key("Tab",9,1.3f))+letters("QWERTYUIOP")+Key("\\",220),
        listOf(Key("Caps",20,1.4f))+letters("ASDFGHJKL")+Key("Enter",13,1.8f),
        listOf(Key("Shift",16,1.8f))+letters("ZXCVBNM")+listOf(Key(",",188),Key(".",190),Key("/",191)),
        listOf(Key("Ctrl",17),Key("Alt",18),Key("Space",32,4f),Key("←",37),Key("↑",38),Key("↓",40),Key("→",39),Key("Mouse",0,2f))
    )
    val keys=rows.flatMapIndexed {row,items->
        val unit=(.96f-.006f*(items.size-1))/items.sumOf {it.weight.toDouble()}.toFloat()
        var x=.02f
        items.mapIndexed {column,key->
            val width=key.weight*unit
            Control("key-$row-$column",key.text,if(key.code==0)"mouse:left" else "key:${key.code}",x,.02f+row*.19f,width,.17f,
                kind=if(key.code==0)"trackpad" else "button").also {x+=width+.006f}
        }
    }
    return Profile(id="default",name="Touchpad + Keyboard",layers=listOf(mouse,Layer("keyboard","Keyboard",keys))).validate()
}

fun joystickProfile(): Profile = Profile(id="nova-joystick",name="Joystick controller",layers=listOf(Layer("controller","Controller",listOf(
    Control("lt","LT · RMB","mouse:right",.02f,.02f,.14f,.14f),
    Control("lb","LB · Q","key:81",.18f,.02f,.14f,.14f),
    Control("pad","TOUCHPAD","mouse:left",.38f,.02f,.24f,.20f,kind="trackpad"),
    Control("rb","RB · E","key:69",.68f,.02f,.14f,.14f),
    Control("rt","RT · LMB","mouse:left",.84f,.02f,.14f,.14f),
    Control("up","↑","key:38",.13f,.23f,.08f,.14f),
    Control("left","←","key:37",.05f,.37f,.08f,.14f),
    Control("right","→","key:39",.21f,.37f,.08f,.14f),
    Control("down","↓","key:40",.13f,.51f,.08f,.14f),
    Control("y","Y · R","key:82",.83f,.23f,.09f,.16f,shape="circle"),
    Control("x","X · E","key:69",.74f,.40f,.09f,.16f,shape="circle"),
    Control("b","B · Esc","key:27",.91f,.40f,.09f,.16f,shape="circle"),
    Control("a","A · Space","key:32",.83f,.57f,.09f,.16f,shape="circle"),
    Control("move","MOVE","key:87",.25f,.57f,.18f,.32f,shape="circle",kind="moveStick"),
    Control("look","LOOK","mouse:left",.57f,.57f,.18f,.32f,shape="circle",kind="lookStick"),
    Control("l3","L3 · Shift","key:16",.06f,.84f,.16f,.12f),
    Control("r3","R3 · Ctrl","key:17",.78f,.84f,.16f,.12f),
    Control("view","Tab","key:9",.35f,.31f,.10f,.12f),
    Control("menu","Esc","key:27",.46f,.31f,.08f,.12f),
    Control("start","Enter","key:13",.55f,.31f,.10f,.12f)
)))).validate()

fun newCustomProfile(id: String)=Profile(id=id,name="My layout",layers=listOf(Layer("controls","Controls",listOf(
    Control("button","Button","key:32",.78f,.64f,.16f,.24f)
)))).validate()
