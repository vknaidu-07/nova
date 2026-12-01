package io.nova.controller.domain

import kotlin.math.abs
import kotlin.math.round

enum class EditorGrid(val columns: Int,val rows: Int,val label: String) {
    OFF(0,0,"Off"),COARSE(20,10,"Coarse"),FINE(40,20,"Fine")
}
data class EditorOptions(val grid: EditorGrid=EditorGrid.FINE,val guides: Boolean=true)
data class AlignmentGuide(val vertical: Boolean,val position: Float)
data class EditorPlacement(val x: Float,val y: Float,val guides: List<AlignmentGuide>)

fun placeControl(control: Control,x: Float,y: Float,neighbors: List<Control>,options: EditorOptions,
                 toleranceX: Float,toleranceY: Float): EditorPlacement {
    require(x.isFinite() && y.isFinite() && toleranceX.isFinite() && toleranceY.isFinite())
    require(toleranceX in 0f.. .1f && toleranceY in 0f.. .1f)
    fun axis(raw: Float,size: Float,steps: Int,targets: List<Float>,tolerance: Float): Pair<Float,Float?> {
        val bounded=raw.coerceIn(0f,1f-size)
        val aligned=if(options.guides)targets.flatMap {target->listOf(0f,size/2,size).map {offset->Triple(target-offset,target,abs(target-offset-bounded))}}
            .filter {it.first>=0 && it.first+size<=1.0001f && it.third<=tolerance}.minByOrNull {it.third} else null
        if(aligned!=null)return aligned.first.coerceIn(0f,1f-size) to aligned.second
        return (if(steps>0)round(bounded*steps)/steps else bounded).coerceIn(0f,1f-size) to null
    }
    val others=neighbors.filter {it.id!=control.id}
    val horizontalTargets=listOf(0f,.5f,1f)+others.flatMap {listOf(it.x,it.x+it.w/2,it.x+it.w)}
    val verticalTargets=listOf(0f,.5f,1f)+others.flatMap {listOf(it.y,it.y+it.h/2,it.y+it.h)}
    val horizontal=axis(x,control.w,options.grid.columns,horizontalTargets,toleranceX)
    val vertical=axis(y,control.h,options.grid.rows,verticalTargets,toleranceY)
    return EditorPlacement(horizontal.first,vertical.first,buildList {
        horizontal.second?.let {add(AlignmentGuide(true,it))}
        vertical.second?.let {add(AlignmentGuide(false,it))}
    })
}

fun alignControl(control: Control,horizontal: Int?=null,vertical: Int?=null): Control {
    require(horizontal==null || horizontal in -1..1);require(vertical==null || vertical in -1..1)
    fun position(alignment: Int,size: Float)=when(alignment){-1->0f;0->(1f-size)/2;else->1f-size}
    return control.copy(x=horizontal?.let {position(it,control.w)} ?: control.x,y=vertical?.let {position(it,control.h)} ?: control.y)
}
