package ru.sk48.poster.ui
import org.junit.Assert.*
import org.junit.Test

class GalleryTest {
    @Test fun sortChoice() {
        val items = listOf(GalleryPhoto(1,10000,90),GalleryPhoto(2,50000,55))
        assertEquals(PhotoSort.TAKEN, PhotoSort.from(null))
        assertEquals(PhotoSort.TAKEN, PhotoSort.from("unknown"))
        assertEquals(1L,items.sortedWith(PhotoSort.from(PhotoSort.ADDED.name).order).first().id)
        assertEquals(2L,items.sortedWith(PhotoSort.from(null).order).first().id)
    }
    @Test fun newestCaptureFirst() {
        val photos = listOf(GalleryPhoto(1,10000,90), GalleryPhoto(2,50000,55), GalleryPhoto(3,50000,54))
        assertEquals(listOf(3L,2L,1L), photos.sortedWith(captureOrder).map { it.id })
    }
    @Test fun missingCaptureUsesAddedSeconds() {
        val photos = listOf(GalleryPhoto(1,0,20),GalleryPhoto(2,null,30),GalleryPhoto(3,25000,50))
        assertEquals(listOf(2L,3L,1L), photos.sortedWith(captureOrder).map { it.id })
    }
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