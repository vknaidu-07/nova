package io.nova.controller.domain

import org.junit.Assert.*
import org.junit.Test

class EditorGeometryTest {
    private val button=Control("moving","A","key:65",.1f,.1f,.2f,.2f)
    @Test fun gridCanBeDisabledAndDoesNotPushControlsOutsideCanvas() {
        val free=placeControl(button,.133f,.177f,emptyList(),EditorOptions(EditorGrid.OFF,false),.01f,.01f)
        assertEquals(.133f,free.x,.0001f);assertEquals(.177f,free.y,.0001f)
        val edge=placeControl(button,5f,-4f,emptyList(),EditorOptions(),.01f,.01f)
        assertEquals(.8f,edge.x,.0001f);assertEquals(0f,edge.y,.0001f)
    }
    @Test fun fineAndCoarseGridsProduceDifferentPlacements() {
        val fine=placeControl(button,.133f,.177f,emptyList(),EditorOptions(EditorGrid.FINE,false),0f,0f)
        val coarse=placeControl(button,.133f,.177f,emptyList(),EditorOptions(EditorGrid.COARSE,false),0f,0f)
        assertEquals(.125f,fine.x,.0001f);assertEquals(.15f,coarse.x,.0001f)
        assertEquals(.2f,fine.y,.0001f);assertEquals(.2f,coarse.y,.0001f)
    }
    @Test fun neighboringEdgesAndCentersTakePriorityWithinTolerance() {
        val neighbor=button.copy(id="fixed",x=.63f,y=.63f)
        val aligned=placeControl(button,.427f,.428f,listOf(button,neighbor),EditorOptions(),.01f,.01f)
        assertEquals(.43f,aligned.x,.0001f);assertEquals(.43f,aligned.y,.0001f)
        assertTrue(aligned.guides.any {it.vertical && kotlin.math.abs(it.position-.63f)<.0001f})
    }
    @Test fun alignmentButtonsPreserveSizeAndStayInsideBounds() {
        val centered=alignControl(button,0,0)
        assertEquals(.4f,centered.x,.0001f);assertEquals(.4f,centered.y,.0001f)
        assertEquals(button.w,centered.w);assertEquals(button.h,centered.h)
        assertEquals(.8f,alignControl(button,1,1).y,.0001f)
    }
    @Test fun invalidPlacementNeverProducesNonFiniteLayoutCoordinates() {
        assertTrue(runCatching {placeControl(button,Float.NaN,0f,emptyList(),EditorOptions(),.01f,.01f)}.isFailure)
    }
    @Test fun bindingCatalogHasUniqueValidActionsAndReadableMouseKeys() {
        assertEquals(bindingChoices.size,bindingChoices.map {it.action}.distinct().size)
        assertTrue(bindingChoices.all {validAction(it.action)})
        assertEquals("Space",bindingLabel("key:32"));assertEquals("Right click",bindingLabel("mouse:right"))
    }
}
