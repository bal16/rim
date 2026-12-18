package dev.blly.rim.overlay

import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import androidx.core.view.ViewCompat
import dev.blly.rim.data.HandleStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class EdgeHandleViewTest {

    private val context: android.content.Context
        get() = RuntimeEnvironment.getApplication()

    private fun dispatch(
        view: EdgeHandleView,
        action: Int,
        x: Float,
        y: Float,
        downTime: Long,
        eventTime: Long,
    ): Boolean {
        val event = MotionEvent.obtain(downTime, eventTime, action, x, y, 0)
        return try {
            view.onTouchEvent(event)
        } finally {
            event.recycle()
        }
    }

    private fun laidOutHandle(): EdgeHandleView {
        val view = EdgeHandleView(context)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, 100, 500)
        return view
    }

    @Test
    fun tap_invokesTapCallback() {
        val view = laidOutHandle()
        var taps = 0
        view.onTap = { taps++ }

        assertTrue(dispatch(view, MotionEvent.ACTION_DOWN, 50f, 100f, 1_000, 1_000))
        assertTrue(dispatch(view, MotionEvent.ACTION_UP, 50f, 100f, 1_000, 1_100))

        assertEquals(1, taps)
    }

    @Test
    fun dragUp_emitsDragStartPositiveStepsAndEnd() {
        val view = laidOutHandle()
        var starts = 0
        var ends = 0
        val steps = mutableListOf<Int>()
        view.onDragStart = { starts++ }
        view.onVolumeStep = { steps += it }
        view.onDragEnd = { ends++ }

        dispatch(view, MotionEvent.ACTION_DOWN, 10f, 200f, 0, 0)
        dispatch(view, MotionEvent.ACTION_MOVE, 10f, 140f, 0, 100)
        dispatch(view, MotionEvent.ACTION_UP, 10f, 140f, 0, 200)

        assertEquals(1, starts)
        assertTrue("expected positive volume steps, was $steps", steps.all { it > 0 } && steps.isNotEmpty())
        assertEquals(1, ends)
    }

    @Test
    fun dragDown_emitsNegativeSteps() {
        val view = laidOutHandle()
        val steps = mutableListOf<Int>()
        view.onVolumeStep = { steps += it }

        dispatch(view, MotionEvent.ACTION_DOWN, 10f, 100f, 0, 0)
        dispatch(view, MotionEvent.ACTION_MOVE, 10f, 160f, 0, 100)
        dispatch(view, MotionEvent.ACTION_UP, 10f, 160f, 0, 200)

        assertTrue("expected negative volume steps, was $steps", steps.all { it < 0 } && steps.isNotEmpty())
    }

    @Test
    fun horizontalMove_isYieldedWithoutDragOrTap() {
        val view = laidOutHandle()
        var starts = 0
        var taps = 0
        view.onDragStart = { starts++ }
        view.onTap = { taps++ }

        dispatch(view, MotionEvent.ACTION_DOWN, 50f, 100f, 0, 0)
        dispatch(view, MotionEvent.ACTION_MOVE, 150f, 105f, 0, 100)
        dispatch(view, MotionEvent.ACTION_UP, 150f, 105f, 0, 200)

        assertEquals(0, starts)
        assertEquals(0, taps)
    }

    @Test
    fun exclusionRects_areCappedAtAndroids200dpLimit() {
        val view = laidOutHandle()
        val density = context.resources.displayMetrics.density
        val expectedHeight = minOf(500, (200f * density).toInt())

        val rects = ViewCompat.getSystemGestureExclusionRects(view)

        assertEquals(1, rects.size)
        assertEquals(expectedHeight, rects.single().height())
        assertEquals(100, rects.single().width())
    }

    @Test
    fun draw_allStylesOnBothEdges_doesNotThrow() {
        val view = laidOutHandle()
        for (style in HandleStyle.entries) {
            for (isRightEdge in listOf(true, false)) {
                view.applyAppearance(
                    isRightEdge = isRightEdge,
                    opacity = 0.5f,
                    hapticsEnabled = false,
                    stepDistancePx = 10f,
                    handleStyle = style,
                )
                view.draw(Canvas())
            }
        }
        // Invisible at idle must also be safe.
        view.applyAppearance(
            isRightEdge = true,
            opacity = 0f,
            hapticsEnabled = false,
            stepDistancePx = 10f,
            handleStyle = HandleStyle.GHOST,
        )
        view.draw(Canvas())
    }
}
