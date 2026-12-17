package com.vol.edge.overlay

import com.vol.edge.overlay.EdgeGestureTracker.GestureEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeGestureTrackerTest {

    private val tracker = EdgeGestureTracker(touchSlopPx = 10f, stepDistancePx = 20f)

    @Test
    fun shortTap_emitsTap() {
        tracker.onDown(0f, 0f, eventTimeMs = 0L)

        assertEquals(GestureEvent.Tap, tracker.onUp(eventTimeMs = 120L))
    }

    @Test
    fun longPress_doesNotEmitTap() {
        tracker.onDown(0f, 0f, eventTimeMs = 0L)

        assertNull(tracker.onUp(eventTimeMs = 301L))
    }

    @Test
    fun horizontalSwipe_isIgnoredAndNeverBecomesATap() {
        tracker.onDown(0f, 0f, eventTimeMs = 0L)

        assertTrue(tracker.onMove(40f, 4f).isEmpty())
        // Once released to the Back gesture, a later vertical move must not start a drag.
        assertTrue(tracker.onMove(40f, 80f).isEmpty())
        assertNull(tracker.onUp(eventTimeMs = 100L))
    }

    @Test
    fun dragUp_emitsPositiveSteps() {
        tracker.onDown(0f, 100f, eventTimeMs = 0L)

        assertEquals(listOf(GestureEvent.DragStarted), tracker.onMove(0f, 90f))
        assertEquals(listOf(GestureEvent.VolumeStep(1)), tracker.onMove(0f, 75f))
        assertEquals(listOf(GestureEvent.VolumeStep(1)), tracker.onMove(0f, 60f))
        assertEquals(GestureEvent.DragEnded, tracker.onUp(eventTimeMs = 200L))
    }

    @Test
    fun dragDown_emitsNegativeSteps() {
        tracker.onDown(0f, 100f, eventTimeMs = 0L)

        assertEquals(listOf(GestureEvent.DragStarted), tracker.onMove(0f, 110f))
        assertEquals(listOf(GestureEvent.VolumeStep(-1)), tracker.onMove(0f, 125f))
        assertEquals(listOf(GestureEvent.VolumeStep(-1)), tracker.onMove(0f, 140f))
        assertEquals(GestureEvent.DragEnded, tracker.onUp(eventTimeMs = 200L))
    }

    @Test
    fun fractionalMovement_accumulatesIntoWholeSteps() {
        val fineTracker = EdgeGestureTracker(touchSlopPx = 2f, stepDistancePx = 10f)
        fineTracker.onDown(0f, 100f, eventTimeMs = 0L)

        // Crossing slop starts the drag; the 2px remainder must survive.
        assertEquals(listOf(GestureEvent.DragStarted), fineTracker.onMove(0f, 98f))
        assertEquals(emptyList<GestureEvent>(), fineTracker.onMove(0f, 94f))
        assertEquals(listOf(GestureEvent.VolumeStep(1)), fineTracker.onMove(0f, 90f))
        assertEquals(emptyList<GestureEvent>(), fineTracker.onMove(0f, 87f))
        assertEquals(emptyList<GestureEvent>(), fineTracker.onMove(0f, 84f))
        assertEquals(emptyList<GestureEvent>(), fineTracker.onMove(0f, 81f))
        assertEquals(listOf(GestureEvent.VolumeStep(1)), fineTracker.onMove(0f, 78f))
    }

    @Test
    fun cancel_endsActiveDrag() {
        tracker.onDown(0f, 100f, eventTimeMs = 0L)
        tracker.onMove(0f, 80f)

        assertEquals(GestureEvent.DragEnded, tracker.onCancel())
        assertNull(tracker.onCancel())
    }
}
