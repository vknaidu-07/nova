package io.nova.controller.domain

import org.junit.Assert.*
import org.junit.Test

class DesktopKeyRepeatTest {
    private val events=mutableListOf<Triple<String,String,String>>()
    private val repeat=DesktopKeyRepeat{type,id,action->events.add(Triple(type,id,action))}
    @Test fun backspaceRepeatsAfterDelayAndStopsOnUp(){
        repeat.input("press","delete","key:8",0);repeat.tick(399);assertEquals(1,events.size)
        repeat.tick(400);assertEquals(listOf("press","release","press"),events.map{it.first})
        repeat.tick(449);assertEquals(3,events.size);repeat.tick(450);assertEquals(5,events.size)
        repeat.input("release","delete","",451);repeat.tick(1000);assertEquals(6,events.size);assertNull(repeat.delay(1000))
    }
    @Test fun repeatDoesNotLiftHeldModifiers(){
        repeat.input("press","ctrl","key:17",0);repeat.input("press","letter","key:67",1);repeat.tick(401)
        assertEquals(listOf("key:17","key:67","","key:67"),events.map{it.third})
        assertFalse(events.any{it.first=="release" && it.second=="ctrl"})
        repeat.clear();assertEquals(setOf("ctrl","letter"),events.takeLast(2).map{it.second}.toSet());assertNull(repeat.delay(999))
    }
    @Test fun modifiersLocksMouseAndFunctionKeysNeverRepeat(){
        listOf("key:16","key:17","key:18","key:20","key:91","key:112","key:144","mouse:left").forEachIndexed{i,a->repeat.input("press","id$i",a,0)}
        repeat.tick(2000);assertEquals(8,events.size);assertNull(repeat.delay(2000));repeat.clear();assertEquals(16,events.size)
    }
    @Test fun delayedFramesNeverReplayRepeatBacklogAndOnlyLatestKeyRepeats(){
        repeat.input("press","first","key:65",0);repeat.input("press","second","key:8",50)
        repeat.tick(5000);assertEquals(4,events.size);assertEquals("second",events.last().second);assertEquals(50L,repeat.delay(5000))
        repeat.input("release","second","",5001);repeat.tick(5400);assertEquals(5,events.size);repeat.tick(5401);assertEquals("first",events.last().second)
        repeat.clear();val size=events.size;repeat.tick(9000);assertEquals(size,events.size)
    }
    @Test fun duplicateDownCannotRestartDelay(){
        repeat.input("press","b","key:8",0);repeat.input("press","b","key:8",399);repeat.tick(400);assertEquals(3,events.size)
    }
}
