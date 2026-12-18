package io.nova.controller.domain

import org.junit.Assert.*
import org.junit.Test

class DesktopGesturesTest {
    private data class Event(val type: String,val id: String,val action: String,val x: Int,val y: Int)
    private val events=mutableListOf<Event>()
    private val wheel=mutableListOf<Int>()
    private val pad=DesktopGestures(8f,36f,{t,id,a,x,y->events.add(Event(t,id,a,x,y))},{wheel.add(it)})
    private fun p(id: Int,x: Float,y: Float)=DesktopContact(id,x,y)
    private fun two(){pad.down(p(1,100f,100f),0);pad.down(p(2,200f,100f),10)}
    @Test fun singleFingerMovesImmediatelyAndRetainsFractionalMotion(){
        pad.down(p(1,0f,0f),0);pad.move(listOf(p(1,.5f,0f)),1f);assertTrue(events.isEmpty())
        pad.move(listOf(p(1,1f,0f)),1f);assertEquals(1,events.single().x)
        pad.move(listOf(p(1,20f,4f)),1f);pad.up(1,100);assertEquals(20,events.sumOf{it.x});assertFalse(events.any{it.type=="press"})
    }
    @Test fun tapClicksAndLongHoldDoesNot(){
        pad.down(p(1,0f,0f),0);pad.up(1,100);assertEquals(listOf("press","release"),events.map{it.type});assertEquals("mouse:left",events.first().action)
        pad.down(p(1,0f,0f),500);pad.up(1,1500);assertEquals(2,events.size)
    }
    @Test fun twoFingerTapIsOneRightClickWithoutLeftClick(){
        two();pad.up(1,100);pad.up(2,110)
        assertEquals(listOf("mouse:right"),events.filter{it.type=="press"}.map{it.action});assertEquals(2,events.size)
    }
    @Test fun doubleTapDragHoldsLeftUntilRelease(){
        pad.down(p(1,100f,100f),0);pad.up(1,80);pad.down(p(1,100f,100f),180)
        pad.move(listOf(p(1,120f,100f)),1f)
        assertEquals("press",events[2].type);assertEquals("mouse:left",events[2].action);assertEquals("move",events[3].type)
        pad.up(1,700);assertEquals("release",events.last().type);assertEquals(events[2].id,events.last().id)
    }
    @Test fun secondTapWithoutDraggingProducesSecondClick(){
        pad.down(p(1,0f,0f),0);pad.up(1,80);pad.down(p(1,0f,0f),180);pad.up(1,250)
        assertEquals(2,events.count{it.type=="press"});assertTrue(events.filter{it.type=="press"}.all{it.action=="mouse:left"})
    }
    @Test fun twoFingerScrollUsesNaturalDirectionAndDoesNotMoveCursorOrClick(){
        two();pad.move(listOf(p(1,100f,64f),p(2,200f,64f)),1f);assertEquals(listOf(-1),wheel)
        pad.move(listOf(p(1,100f,136f),p(2,200f,136f)),1f);assertEquals(listOf(-1,2),wheel)
        pad.up(2,200);pad.move(listOf(p(1,800f,800f)),1f);pad.up(1,220);assertTrue(events.isEmpty())
    }
    @Test fun pinchZoomUsesIndependentCtrlOwnerAndReleasesOnFirstFingerUp(){
        two();pad.move(listOf(p(1,80f,100f),p(2,220f,100f)),1f)
        assertEquals("key:17",events.single().action);assertTrue(wheel.sum()>0)
        pad.up(1,100);assertEquals("release",events.last().type);assertEquals(events.first().id,events.last().id)
        val count=events.size;pad.move(listOf(p(2,400f,400f)),1f);pad.up(2,150);assertEquals(count,events.size)
    }
    @Test fun scrollCannotTurnIntoZoomMidGesture(){
        two();pad.move(listOf(p(1,100f,64f),p(2,200f,64f)),1f);pad.move(listOf(p(1,20f,64f),p(2,280f,64f)),1f)
        assertFalse(events.any{it.action=="key:17"});pad.cancel();assertEquals(listOf(-1),wheel)
    }
    @Test fun cancelAndThirdFingerReleaseZoomWithoutLateOutput(){
        two();pad.move(listOf(p(1,80f,100f),p(2,220f,100f)),1f);pad.down(p(3,300f,100f),50)
        assertEquals("release",events.last().type);val size=events.size;pad.cancel();pad.move(listOf(p(1,500f,100f)),1f);pad.up(1,100)
        assertEquals(size,events.size);assertTrue(pad.contacts.isEmpty())
    }
    @Test fun cancelClearsDoubleTapHistoryAndDragging(){
        pad.down(p(1,0f,0f),0);pad.up(1,80);pad.cancel();pad.down(p(1,0f,0f),180);pad.move(listOf(p(1,30f,0f)),1f)
        assertEquals(1,events.count{it.type=="press"});pad.cancel();assertTrue(pad.contacts.isEmpty())
    }
}
