package io.nova.controller.domain

/** Per-pointer fractional movement. No filter, delayed output queue or movement after release. */
class LookMotion {
    private var remainderX=0.0
    private var remainderY=0.0

    fun drag(dx: Float,dy: Float,sensitivity: Float): Pair<Int,Int> =
        accumulate(dx.toDouble()*sensitivity,dy.toDouble()*sensitivity)

    fun stick(vx: Float,vy: Float,sensitivity: Float,elapsedNanos: Long): Pair<Int,Int> {
        if(vx==0f && vy==0f) {clear();return 0 to 0}
        // Preserve the original 18 units / 16 ms speed, independent of display refresh.
        // A stalled UI must not replay a large backlog of camera movement on recovery.
        val seconds=elapsedNanos.coerceIn(0,32_000_000)/1_000_000_000.0
        return accumulate(vx*1125.0*sensitivity*seconds,vy*1125.0*sensitivity*seconds)
    }

    fun clear() {remainderX=0.0;remainderY=0.0}

    private fun accumulate(dx: Double,dy: Double): Pair<Int,Int> {
        remainderX+=dx;remainderY+=dy
        val x=remainderX.toInt();val y=remainderY.toInt()
        remainderX-=x;remainderY-=y
        return x to y
    }
}
