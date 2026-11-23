package io.nova.controller.domain

import kotlin.math.*

/** Same physical radius for drawing and hit testing, regardless of aspect ratio. */
fun controlRadius(c: Control, width: Float, height: Float) = min(c.w*width,c.h*height)/2f
fun controlContains(c: Control,x: Float,y: Float,width: Float,height: Float): Boolean {
    val cx=(c.x+c.w/2)*width;val cy=(c.y+c.h/2)*height
    return if(c.shape=="circle") hypot(x-cx,y-cy)<=controlRadius(c,width,height)
    else x>=c.x*width && x<=(c.x+c.w)*width && y>=c.y*height && y<=(c.y+c.h)*height
}
fun stickVector(x: Float,y: Float): Pair<Float,Float> {
    val distance=hypot(x,y)
    if(distance<=.20f) return 0f to 0f
    val scale=((distance.coerceAtMost(1f)-.20f)/.80f)/distance
    return x*scale to y*scale
}
fun movementKeys(x: Float,y: Float): Set<String> = buildSet {
    if(x<-.30f)add("key:65");if(x>.30f)add("key:68")
    if(y<-.30f)add("key:87");if(y>.30f)add("key:83")
}
