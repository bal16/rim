package dev.blly.rim.overlay

import kotlin.math.abs

/**
 * Platform-free tap/vertical-drag state machine behind [EdgeHandleView].
 *
 * It consumes raw pointer coordinates instead of a platform MotionEvent so the
 * gesture rules stay unit-testable on the JVM: horizontal swipes are released to
 * Pixel's Back gesture, vertical movement becomes volume steps, and short presses
 * stay taps.
 */
class EdgeGestureTracker(
    touchSlopPx: Float,
    stepDistancePx: Float,
    private val maxTapDurationMs: Long = 300L,
) {

    /** Everything the handle view reacts to, in the order the tracker produced it. */
    sealed interface GestureEvent {
        data object DragStarted : GestureEvent
        data class VolumeStep(val stepDelta: Int) : GestureEvent
        data object DragEnded : GestureEvent
        data object Tap : GestureEvent
    }

    private enum class State { IDLE, PENDING, DRAGGING, IGNORED_HORIZONTAL }

    private var touchSlopPx = touchSlopPx.coerceAtLeast(0f)
    private var stepDistancePx = stepDistancePx.coerceAtLeast(MIN_STEP_DISTANCE_PX)

    private var state = State.IDLE
    private var downX = 0f
    private var downY = 0f
    private var lastY = 0f
    private var downTimeMs = 0L
    private var stepRemainderPx = 0f

    /** Starts a new gesture; any previous in-flight gesture is discarded. */
    fun onDown(x: Float, y: Float, eventTimeMs: Long) {
        state = State.PENDING
        downX = x
        downY = y
        lastY = y
        downTimeMs = eventTimeMs
        stepRemainderPx = 0f
    }

    /** Feeds a pointer move and returns the events it completed, if any. */
    fun onMove(x: Float, y: Float): List<GestureEvent> =
        when (state) {
            State.PENDING -> onPendingMove(x, y)
            State.DRAGGING -> consumeVertical(y)
            State.IGNORED_HORIZONTAL, State.IDLE -> emptyList()
        }

    /** Ends the gesture: [GestureEvent.DragEnded] for a drag, [GestureEvent.Tap] for a short press. */
    fun onUp(eventTimeMs: Long): GestureEvent? {
        val event = when (state) {
            State.DRAGGING -> GestureEvent.DragEnded
            State.PENDING ->
                if (eventTimeMs - downTimeMs <= maxTapDurationMs) GestureEvent.Tap else null
            State.IGNORED_HORIZONTAL, State.IDLE -> null
        }
        reset()
        return event
    }

    /** Ends an interrupted gesture; only an active drag reports [GestureEvent.DragEnded]. */
    fun onCancel(): GestureEvent? {
        val event = if (state == State.DRAGGING) GestureEvent.DragEnded else null
        reset()
        return event
    }

    /** Applies new slop/sensitivity values without disturbing an in-flight gesture. */
    fun updateConfig(touchSlopPx: Float, stepDistancePx: Float) {
        this.touchSlopPx = touchSlopPx.coerceAtLeast(0f)
        this.stepDistancePx = stepDistancePx.coerceAtLeast(MIN_STEP_DISTANCE_PX)
    }

    private fun onPendingMove(x: Float, y: Float): List<GestureEvent> {
        val dx = x - downX
        val dy = y - downY
        return when {
            // Horizontal wins only when it clearly dominates: a diagonal drift must
            // not swallow Pixel's edge Back gesture.
            abs(dx) > touchSlopPx && abs(dx) > abs(dy) -> {
                state = State.IGNORED_HORIZONTAL
                emptyList()
            }
            abs(dy) >= touchSlopPx && abs(dy) >= abs(dx) -> {
                state = State.DRAGGING
                listOf(GestureEvent.DragStarted) + consumeVertical(y)
            }
            else -> emptyList()
        }
    }

    /**
     * Converts vertical movement into volume steps.
     *
     * Dragging up (negative screen dy) raises volume, so the sign is flipped once
     * here. The sub-step remainder is kept so slow drags still advance smoothly
     * instead of being rounded away.
     */
    private fun consumeVertical(y: Float): List<GestureEvent> {
        stepRemainderPx += lastY - y
        lastY = y

        val events = mutableListOf<GestureEvent>()
        while (stepRemainderPx >= stepDistancePx) {
            stepRemainderPx -= stepDistancePx
            events += GestureEvent.VolumeStep(1)
        }
        while (stepRemainderPx <= -stepDistancePx) {
            stepRemainderPx += stepDistancePx
            events += GestureEvent.VolumeStep(-1)
        }
        return events
    }

    private fun reset() {
        state = State.IDLE
        stepRemainderPx = 0f
    }

    private companion object {
        // Guards the step loops against a zero/negative sensitivity coming from persisted settings.
        const val MIN_STEP_DISTANCE_PX = 1f
    }
}
