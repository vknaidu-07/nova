package io.nova.controller.domain

import kotlin.math.*

data class DesktopContact(val id: Int,val x: Float,val y: Float)

/** Utility-touchpad gestures only. No event-rate Compose state, inertia or delayed cursor movement. */
class DesktopGestures(private val slop: Float,private val scrollStep: Float,private val input: (String,String,String,Int,Int)->Unit,private val scroll: (Int)->Unit) {
    private data class Finger(val start: DesktopContact,var point: DesktopContact,var travel: Float=0f)
    private val fingers=linkedMapOf<Int,Finger>()
    private val motion=LookMotion()
    private var started=0L
    private var multi=false
    private var suppressed=false
    private var dragCandidate=false
    private var dragging=false
    private var mode=""
    private var startY=0f
    private var lastY=0f
    private var startDistance=1f
    private var lastDistance=1f
    private var wheel=0f
    private var zoom=0f
    private var lastTap: DesktopContact?=null
    private var lastTapTime=Long.MIN_VALUE
    val contacts: List<DesktopContact> get()=fingers.values.map{it.point}
    val feedback: String get()=when{dragging->"Dragging";mode=="scroll"->"Scrolling";mode=="zoom"->"Zooming";multi->"Two fingers";else->"TOUCHPAD"}

    fun down(point: DesktopContact,now: Long) {
        if(fingers.isEmpty()) {
            started=now;multi=false;suppressed=false;mode="";wheel=0f;zoom=0f;motion.clear()
            dragCandidate=lastTap?.let{now-lastTapTime in 0..300 && distance(it,point)<=slop*3}?:false
            lastTap=null
        }
        fingers[point.id]=Finger(point,point)
        if(fingers.size==2) {
            releaseDrag();multi=true;dragCandidate=false
            startY=centerY();lastY=startY;startDistance=span();lastDistance=startDistance
        } else if(fingers.size>2){releaseDrag();releaseZoom();suppressed=true}
    }
    /** Each snapshot updates both fingers together, including historical Android samples. */
    fun move(points: List<DesktopContact>,sensitivity: Float) {
        val previous=fingers.values.firstOrNull()?.point
        points.forEach{p->fingers[p.id]?.let{it.point=p;it.travel=max(it.travel,distance(it.start,p))}}
        if(suppressed || fingers.isEmpty())return
        if(fingers.size==1 && !multi) {
            val finger=fingers.values.first();val p=finger.point
            if(dragCandidate && !dragging && finger.travel>slop){dragging=true;input("press",DRAG,"mouse:left",0,0)}
            if(previous!=null){val (dx,dy)=motion.drag(p.x-previous.x,p.y-previous.y,sensitivity);if(dx!=0 || dy!=0)input("move","","",dx.coerceIn(-2000,2000),dy.coerceIn(-2000,2000))}
        } else if(fingers.size==2) {
            val y=centerY();val distance=span()
            if(mode.isEmpty()) {
                val pinch=abs(ln(distance/startDistance))/.08f
                val pan=abs(y-startY)/slop
                if(pinch>=1 && pinch>pan){mode="zoom";input("press",ZOOM,"key:17",0,0)}
                else if(pan>=1)mode="scroll"
            }
            if(mode=="scroll") {wheel+=(y-lastY)/scrollStep;val amount=wheel.toInt();wheel-=amount;if(amount!=0)scroll(amount.coerceIn(-8,8))}
            if(mode=="zoom") {zoom+=ln(distance/lastDistance)/.10f;val amount=zoom.toInt();zoom-=amount;if(amount!=0)scroll(amount.coerceIn(-8,8))}
            lastY=y;lastDistance=distance
        }
    }
    fun up(id: Int,now: Long) {
        val finger=fingers[id]?:return
        val short=now-started in 0..280
        if(!multi && !suppressed && !dragging && short && finger.travel<=slop) {
            click("mouse:left");lastTap=finger.point;lastTapTime=now
        }
        if(multi && !suppressed && fingers.size==2 && mode.isEmpty() && short && fingers.values.all{it.travel<=slop})click("mouse:right")
        if(multi){suppressed=true;releaseZoom()}
        releaseDrag();fingers.remove(id)
        if(fingers.isEmpty()){motion.clear();wheel=0f;zoom=0f}
    }
    fun cancel() {releaseDrag();releaseZoom();fingers.clear();motion.clear();lastTap=null;wheel=0f;zoom=0f;dragCandidate=false;mode="";multi=false;suppressed=false}
    private fun click(action: String){input("press",TAP,action,0,0);input("release",TAP,"",0,0)}
    private fun releaseDrag(){if(dragging)input("release",DRAG,"",0,0);dragging=false}
    private fun releaseZoom(){if(mode=="zoom"){input("release",ZOOM,"",0,0);mode=""}}
    private fun centerY()=fingers.values.map{it.point.y}.average().toFloat()
    private fun span(): Float {val p=contacts;return distance(p[0],p[1]).coerceAtLeast(1f)}
    private fun distance(a: DesktopContact,b: DesktopContact)=hypot(a.x-b.x,a.y-b.y)
    companion object {private const val TAP="desktop-pad-tap";private const val DRAG="desktop-pad-drag";private const val ZOOM="desktop-pad-zoom"}
}
