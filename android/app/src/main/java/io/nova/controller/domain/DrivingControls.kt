package io.nova.controller.domain

enum class DrivingBank(val title: String) {MAIN("Main"),RACE("Race"),CAMERA("Camera"),VEHICLE("Vehicle"),ASSISTS("Assists"),CUSTOM("Custom")}

/** General starting bindings, not a claim about any game's controls. Empty means unassigned. */
enum class DrivingAction(val id: String,val title: String,val bank: DrivingBank,val defaultKey: String="",val defaultButton: Int=0) {
    LEFT("left","Steer left",DrivingBank.MAIN,"key:65"),RIGHT("right","Steer right",DrivingBank.MAIN,"key:68"),
    GAS("gas","Accelerator",DrivingBank.MAIN,"key:87"),BRAKE("brake","Brake / reverse",DrivingBank.MAIN,"key:83"),
    HANDBRAKE("handbrake","Handbrake",DrivingBank.MAIN,"key:32",256),BOOST("boost","Boost",DrivingBank.MAIN,"key:16",4096),
    GEAR_UP("gear-up","Gear +",DrivingBank.RACE,"key:69",512),GEAR_DOWN("gear-down","Gear −",DrivingBank.RACE,"key:81",8192),
    CLUTCH("clutch","Clutch",DrivingBank.RACE,"key:17",16384),REVERSE("reverse","Reverse gear",DrivingBank.RACE),
    RESET("reset","Reset car",DrivingBank.RACE,"key:82",32),PAUSE("pause","Pause",DrivingBank.RACE,"key:27",16),
    CAMERA("camera","Change view",DrivingBank.CAMERA,"key:67",32768),LOOK_LEFT("look-left","Look left",DrivingBank.CAMERA,"key:37"),
    LOOK_RIGHT("look-right","Look right",DrivingBank.CAMERA,"key:39"),LOOK_BACK("look-back","Look back",DrivingBank.CAMERA,"key:66",128),
    LOOK_UP("look-up","Look up",DrivingBank.CAMERA,"key:38"),LOOK_DOWN("look-down","Look down",DrivingBank.CAMERA,"key:40"),MAP("map","Map",DrivingBank.CAMERA,"key:77"),
    HORN("horn","Horn",DrivingBank.VEHICLE,"key:72"),LIGHTS("lights","Lights",DrivingBank.VEHICLE,"key:76"),
    WIPERS("wipers","Wipers",DrivingBank.VEHICLE,"key:75"),IGNITION("ignition","Engine",DrivingBank.VEHICLE,"key:73"),
    INDICATOR_LEFT("indicator-left","Signal left",DrivingBank.VEHICLE,"key:90"),INDICATOR_RIGHT("indicator-right","Signal right",DrivingBank.VEHICLE,"key:88"),
    HAZARDS("hazards","Hazards",DrivingBank.VEHICLE,"key:86"),CRUISE("cruise","Cruise",DrivingBank.ASSISTS),
    PIT_LIMITER("pit-limiter","Pit limiter",DrivingBank.ASSISTS),DRS("drs","DRS / push",DrivingBank.ASSISTS),
    TRACTION("traction","Traction",DrivingBank.ASSISTS),ABS("abs","ABS",DrivingBank.ASSISTS),
    AUX1("aux-1","Custom 1",DrivingBank.CUSTOM),AUX2("aux-2","Custom 2",DrivingBank.CUSTOM),
    AUX3("aux-3","Custom 3",DrivingBank.CUSTOM),AUX4("aux-4","Custom 4",DrivingBank.CUSTOM)
}

val drivingPadButtons: Map<Int,String> = linkedMapOf(0 to "Unassigned",4096 to "A",8192 to "B",16384 to "X",32768 to "Y",256 to "LB",512 to "RB",64 to "L3",128 to "R3",1 to "D-pad ↑",2 to "D-pad ↓",4 to "D-pad ←",8 to "D-pad →",16 to "Menu",32 to "View")
val drivingFixedAxes=setOf(DrivingAction.LEFT,DrivingAction.RIGHT,DrivingAction.GAS,DrivingAction.BRAKE)
fun drivingBankActions(bank: DrivingBank): List<DrivingAction> = if(bank==DrivingBank.RACE)listOf(DrivingAction.GEAR_UP,DrivingAction.GEAR_DOWN,DrivingAction.CLUTCH,DrivingAction.CAMERA,DrivingAction.LOOK_BACK,DrivingAction.REVERSE,DrivingAction.RESET,DrivingAction.PAUSE)else DrivingAction.entries.filter{it.bank==bank}
val drivingKeyChoices: List<BindingChoice> = bindingChoices+(listOf(91 to "Windows",186 to "; :",187 to "= +",188 to ", <",189 to "− _",190 to ". >",191 to "/ ?",192 to "` ~",219 to "[ {",220 to "Backslash",221 to "] }",222 to "Apostrophe")+(0..9).map{96+it to "Numpad $it"}+listOf(106 to "Numpad ×",107 to "Numpad +",109 to "Numpad −",110 to "Numpad .",111 to "Numpad ÷")).map{(code,label)->BindingChoice("key:$code",label,"Keys")}
private val drivingKeyNames=drivingKeyChoices.associate{it.action to it.label}
data class DrivingBinding(val key: String="",val button: Int=0)
fun validDrivingKey(key: String)=key.isEmpty() || key in setOf("mouse:left","mouse:right","mouse:middle") || (key.startsWith("key:") && key.removePrefix("key:").toIntOrNull()?.let{it in 8..254}==true)
fun drivingKeyLabel(key: String)=if(key.isEmpty())"Unassigned" else drivingKeyNames[key]?:bindingLabel(key)

data class DrivingControls(
    val bindings: Map<DrivingAction,DrivingBinding> = emptyMap(),
    val names: Map<DrivingAction,String> = emptyMap(),
    val cameraHold: String="",
    val cameraSensitivity: Float=1.5f,
) {
    fun binding(action: DrivingAction)=bindings[action]?:DrivingBinding(action.defaultKey,action.defaultButton)
    fun label(action: DrivingAction)=names[action]?.takeIf{it.isNotBlank()}?:action.title
    fun enabled(action: DrivingAction,native: Boolean)=binding(action).let{if(native)it.button!=0 else it.key.isNotEmpty()}
    fun validate(): DrivingControls {
        require(validDrivingKey(cameraHold) && cameraSensitivity.isFinite() && cameraSensitivity in .2f..4f)
        bindings.values.forEach{require(validDrivingKey(it.key) && it.button in drivingPadButtons)}
        names.forEach{(action,name)->require(action.bank==DrivingBank.CUSTOM && name.length<=18 && name.none{it.isISOControl()})}
        return this
    }
}
