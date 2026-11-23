package io.nova.controller.domain

import org.junit.Assert.*
import org.junit.Test

class LayoutTest {
    @Test fun defaultIsValid() { assertEquals(2,defaultProfile().validate().layers.size) }
    @Test fun rejectsUnknownVersion() { assertThrows(IllegalArgumentException::class.java) {defaultProfile().copy(version=2).validate()} }
    @Test fun rejectsInvalidBinding() {assertFalse(validAction("key:999"));assertFalse(validAction("shell:run"));assertTrue(validAction("key:87"))}
    @Test fun rejectsDuplicateControls() {
        val p=defaultProfile(); val l=p.layers.first()
        assertThrows(IllegalArgumentException::class.java) {p.copy(layers=listOf(l.copy(controls=listOf(l.controls.first(),l.controls.first())))).validate()}
    }
    @Test fun rejectsOffScreenAndNan() {
        val p=defaultProfile(); val l=p.layers.first(); val c=l.controls.first()
        for(x in listOf(Float.NaN,-1f,2f)) assertThrows(IllegalArgumentException::class.java) {p.copy(layers=listOf(l.copy(controls=listOf(c.copy(x=x))))).validate()}
    }
}
