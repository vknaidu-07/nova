package io.nova.controller.domain

data class Control(
    val id: String, val label: String, val action: String,
    val x: Float, val y: Float, val w: Float = .12f, val h: Float = .22f,
    val opacity: Float = .85f,
    val shape: String = "rounded", val kind: String = "button",
)
data class Layer(val id: String, val name: String, val controls: List<Control>)
data class Profile(val version: Int = 1, val id: String, val name: String, val executable: String = "", val layers: List<Layer>) {
    fun validate(): Profile {
        require(version == 1) { "Unsupported profile version" }
        require(id.isNotBlank() && id.length <= 64 && name.isNotBlank() && name.length <= 80)
        require(executable.length <= 1024 && layers.size in 1..16 && layers.map { it.id }.distinct().size == layers.size)
        layers.forEach { layer ->
            require(layer.id.isNotBlank() && layer.id.length <= 64 && layer.name.length in 1..80)
            require(layer.controls.size in 1..64 && layer.controls.map { it.id }.distinct().size == layer.controls.size)
            layer.controls.forEach { c ->
                require(c.id.isNotBlank() && c.id.length <= 64 && c.label.length <= 40 && validAction(c.action))
                require(c.shape in setOf("rounded","circle") && c.kind in setOf("button","moveStick","lookStick","trackpad"))
                require(listOf(c.x,c.y,c.w,c.h,c.opacity).all { it.isFinite() })
                require(c.x >= 0 && c.y >= 0 && c.w in .04f..1f && c.h in .04f..1f && c.x+c.w <= 1.0001f && c.y+c.h <= 1.0001f && c.opacity in .1f..1f)
            }
        }
        return this
    }
}
fun validAction(action: String): Boolean = action in setOf("mouse:left","mouse:right","mouse:middle") ||
    (action.startsWith("key:") && action.drop(4).toIntOrNull()?.let { it in 8..254 } == true)

fun defaultProfile(): Profile = touchpadKeyboardProfile()
