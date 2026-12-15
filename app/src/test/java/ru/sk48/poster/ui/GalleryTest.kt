package ru.sk48.poster.ui
import org.junit.Assert.*
import org.junit.Test

class GalleryTest {
    @Test fun orderedSelection() {
        val a = togglePick(listOf(5, 1), 3, 3)
        assertEquals(listOf(5,1,3),a)
        assertEquals(a,togglePick(a,7,3))
        assertEquals(listOf(5,3),togglePick(a,1,3))
        assertEquals(emptyList<Int>(),togglePick(emptyList(),1,0))
    }
    @Test fun originalRotation() {
        assertEquals(90,photoAngle(6))
        assertEquals(180,photoAngle(3))
        assertEquals(270,photoAngle(8))
        assertEquals(0,photoAngle(1))
    }
}