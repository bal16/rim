package dev.blly.rim.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.view.ViewCompat
import dev.blly.rim.data.HandleStyle
import dev.blly.rim.overlay.EdgeGestureTracker.GestureEvent
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Always-on edge handle that owns the 24/7 overlay surface.
 *
 * Deliberately a plain [View]: it stays attached day and night, so it must not
 * carry Compose's composition and recomposition overhead. It only draws a
 * lightweight handle template and forwards gestures from [EdgeGestureTracker].
 */
class EdgeHandleView(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var onDragStart: (() -> Unit)? = null
    var onVolumeStep: ((Int) -> Unit)? = null
    var onDragEnd: (() -> Unit)? = null
    var onTap: (() -> Unit)? = null
    var onRepositionStart: (() -> Unit)? = null
    var onRepositionMove: ((rawX: Float, rawY: Float) -> Unit)? = null
    var onRepositionEnd: ((rawX: Float, rawY: Float) -> Unit)? = null

    private val touchSlopPx = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val gestureTracker = EdgeGestureTracker(
        touchSlopPx = touchSlopPx,
        stepDistancePx = dp(DEFAULT_STEP_DISTANCE_DP),
    )

    private val maxExclusionHeightPx = (MAX_EXCLUSION_HEIGHT_DP * resources.displayMetrics.density).toInt()
    private val accentColor = resolveThemeColor(android.R.attr.colorAccent, Color.LTGRAY)

    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val gripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val cornerRadii = FloatArray(8)
    // Reused across frames so onDraw never allocates.
    private val pillPath = Path()
    private val pillRect = RectF()

    private val thinLineWidthPx = dp(THIN_LINE_WIDTH_DP)
    private val edgeTabWidthPx = dp(EDGE_TAB_WIDTH_DP)
    private val gripStrokeWidthPx = dp(GRIP_STROKE_WIDTH_DP)
    private val gripLengthPx = dp(GRIP_LENGTH_DP)
    private val gripSpacingPx = dp(GRIP_SPACING_DP)

    private var isRightEdge = true
    private var handleStyle = HandleStyle.PILL
    private var handleOpacity = 0f
    private var hapticsEnabled = true

    private var isRepositioning = false
    private var downX = 0f
    private var downY = 0f
    private val longPressRunnable = Runnable {
        if (!isPressed) return@Runnable
        isRepositioning = true
        gestureTracker.onCancel()
        if (hapticsEnabled) {
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
        onRepositionStart?.invoke()
        invalidate()
    }

    /**
     * Applies user settings without rebuilding the view.
     *
     * [opacity] is clamped to the documented 0..1 window; [handleStyle] picks the
     * template drawn by [onDraw].
     */
    fun applyAppearance(
        isRightEdge: Boolean,
        opacity: Float,
        hapticsEnabled: Boolean,
        stepDistancePx: Float,
        handleStyle: HandleStyle = HandleStyle.PILL,
    ) {
        this.isRightEdge = isRightEdge
        this.handleOpacity = opacity.coerceIn(0f, MAX_HANDLE_OPACITY)
        this.hapticsEnabled = hapticsEnabled
        this.handleStyle = handleStyle
        gestureTracker.updateConfig(touchSlopPx, stepDistancePx)
        invalidate()
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        updateExclusionRects()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        val pressedOpacity =
            if (isPressed) handleOpacity + PRESSED_OPACITY_BOOST else handleOpacity
        // GHOST is invisible at idle and only glows while the user interacts.
        val styleOpacity = if (handleStyle == HandleStyle.GHOST) {
            if (isPressed || isRepositioning) {
                maxOf(pressedOpacity, PRESSED_OPACITY_BOOST)
            } else {
                0f
            }
        } else {
            pressedOpacity
        }
        // Repositioning must stay visible even at 0% opacity or in GHOST mode.
        val drawOpacity =
            if (isRepositioning) maxOf(styleOpacity, REPOSITION_HIGHLIGHT_OPACITY) else styleOpacity
        val alpha = (drawOpacity * 255).roundToInt().coerceIn(0, 255)
        if (alpha == 0) return

        when (handleStyle) {
            HandleStyle.THIN_LINE -> drawThinLine(canvas, alpha)
            HandleStyle.EDGE_TAB -> drawEdgeTab(canvas, alpha)
            HandleStyle.PILL, HandleStyle.GHOST -> drawPill(canvas, alpha)
        }
    }

    /** Edge-attached rounded pill: the original handle look. */
    private fun drawPill(canvas: Canvas, alpha: Int) {
        setCornerRadii(min(width, height) / 2f)
        handlePaint.color = accentColor
        handlePaint.alpha = alpha
        pillPath.reset()
        pillRect.set(0f, 0f, width.toFloat(), height.toFloat())
        pillPath.addRoundRect(pillRect, cornerRadii, Path.Direction.CW)
        canvas.drawPath(pillPath, handlePaint)
    }

    /**
     * Sleek bar flush with the screen edge. The window keeps its full width as
     * the touch target; only the painted part shrinks.
     */
    private fun drawThinLine(canvas: Canvas, alpha: Int) {
        val lineWidth = min(width.toFloat(), thinLineWidthPx)
        val left = if (isRightEdge) width - lineWidth else 0f
        setCornerRadii(lineWidth / 2f)
        handlePaint.color = accentColor
        handlePaint.alpha = alpha
        pillPath.reset()
        pillRect.set(left, 0f, left + lineWidth, height.toFloat())
        pillPath.addRoundRect(pillRect, cornerRadii, Path.Direction.CW)
        canvas.drawPath(pillPath, handlePaint)
    }

    /** Samsung Edge Panel-style tab with three grip lines, no per-frame allocation. */
    private fun drawEdgeTab(canvas: Canvas, alpha: Int) {
        val tabWidth = min(width.toFloat(), edgeTabWidthPx)
        val left = if (isRightEdge) width - tabWidth else 0f
        setCornerRadii(tabWidth / 2f)

        handlePaint.color = accentColor
        handlePaint.alpha = (alpha * EDGE_TAB_FILL_ALPHA).roundToInt().coerceIn(0, 255)
        pillPath.reset()
        pillRect.set(left, 0f, left + tabWidth, height.toFloat())
        pillPath.addRoundRect(pillRect, cornerRadii, Path.Direction.CW)
        canvas.drawPath(pillPath, handlePaint)

        gripPaint.color = accentColor
        gripPaint.alpha = alpha
        gripPaint.strokeWidth = gripStrokeWidthPx
        val centerX = left + tabWidth / 2f
        val centerY = height / 2f
        val half = gripLengthPx / 2f
        if (height >= width) {
            canvas.drawLine(centerX - half, centerY - gripSpacingPx, centerX + half, centerY - gripSpacingPx, gripPaint)
            canvas.drawLine(centerX - half, centerY, centerX + half, centerY, gripPaint)
            canvas.drawLine(centerX - half, centerY + gripSpacingPx, centerX + half, centerY + gripSpacingPx, gripPaint)
        } else {
            canvas.drawLine(centerX - gripSpacingPx, centerY - half, centerX - gripSpacingPx, centerY + half, gripPaint)
            canvas.drawLine(centerX, centerY - half, centerX, centerY + half, gripPaint)
            canvas.drawLine(centerX + gripSpacingPx, centerY - half, centerX + gripSpacingPx, centerY + half, gripPaint)
        }
    }

    /**
     * Rounds only the inner side so the handle reads as attached to the screen
     * edge instead of floating next to it.
     */
    private fun setCornerRadii(innerRadius: Float) {
        if (isRightEdge) {
            cornerRadii[0] = innerRadius; cornerRadii[1] = innerRadius
            cornerRadii[2] = 0f; cornerRadii[3] = 0f
            cornerRadii[4] = 0f; cornerRadii[5] = 0f
            cornerRadii[6] = innerRadius; cornerRadii[7] = innerRadius
        } else {
            cornerRadii[0] = 0f; cornerRadii[1] = 0f
            cornerRadii[2] = innerRadius; cornerRadii[3] = innerRadius
            cornerRadii[4] = innerRadius; cornerRadii[5] = innerRadius
            cornerRadii[6] = 0f; cornerRadii[7] = 0f
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isPressed = true
                downX = event.x
                downY = event.y
                postDelayed(longPressRunnable, REPOSITION_LONG_PRESS_MS)
                invalidate()
                gestureTracker.onDown(event.x, event.y, event.eventTime)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (isRepositioning) {
                    onRepositionMove?.invoke(event.rawX, event.rawY)
                    return true
                }
                // Once the finger travels past touch slop this is a drag, not a
                // long press, so the pending reposition must be cancelled.
                if (hypot(event.x - downX, event.y - downY) > touchSlopPx) {
                    removeCallbacks(longPressRunnable)
                }
                dispatchEvents(gestureTracker.onMove(event.x, event.y))
                return true
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPressRunnable)
                if (isRepositioning) {
                    isRepositioning = false
                    isPressed = false
                    invalidate()
                    onRepositionEnd?.invoke(event.rawX, event.rawY)
                    return true
                }
                isPressed = false
                invalidate()
                gestureTracker.onUp(event.eventTime)?.let(::dispatchEvent)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longPressRunnable)
                if (isRepositioning) {
                    isRepositioning = false
                    isPressed = false
                    invalidate()
                    onRepositionEnd?.invoke(event.rawX, event.rawY)
                    return true
                }
                isPressed = false
                invalidate()
                gestureTracker.onCancel()?.let(::dispatchEvent)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDetachedFromWindow() {
        // A pending long press would otherwise fire against a dead window.
        removeCallbacks(longPressRunnable)
        super.onDetachedFromWindow()
    }

    override fun performClick(): Boolean {
        super.performClick()
        onTap?.invoke()
        return true
    }

    /**
     * Publishes the gesture-exclusion area for the handle.
     *
     * Android honours at most 200dp of exclusion per screen edge, so a taller
     * handle would silently lose its protection against the Back gesture. The
     * rect intentionally covers only the handle, never the bottom navigation bar.
     */
    private fun updateExclusionRects() {
        if (width == 0 || height == 0) return
        val clampedHeight = min(height, maxExclusionHeightPx)
        ViewCompat.setSystemGestureExclusionRects(
            this,
            listOf(Rect(0, 0, width, clampedHeight)),
        )
    }

    private fun dispatchEvents(events: List<GestureEvent>) = events.forEach(::dispatchEvent)

    private fun dispatchEvent(event: GestureEvent) {
        when (event) {
            GestureEvent.DragStarted -> onDragStart?.invoke()
            is GestureEvent.VolumeStep -> {
                if (hapticsEnabled) {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                onVolumeStep?.invoke(event.stepDelta)
            }
            GestureEvent.DragEnded -> onDragEnd?.invoke()
            GestureEvent.Tap -> performClick()
        }
    }

    private fun resolveThemeColor(attrRes: Int, fallback: Int): Int {
        val typedArray = context.obtainStyledAttributes(intArrayOf(attrRes))
        return try {
            typedArray.getColor(0, fallback)
        } finally {
            typedArray.recycle()
        }
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    private companion object {
        // Android caps per-edge gesture exclusion at 200dp; asking for more is pointless.
        const val MAX_EXCLUSION_HEIGHT_DP = 200f
        const val MAX_HANDLE_OPACITY = 1.0f
        const val PRESSED_OPACITY_BOOST = 0.2f
        const val DEFAULT_STEP_DISTANCE_DP = 16f
        const val REPOSITION_LONG_PRESS_MS = 450L
        const val REPOSITION_HIGHLIGHT_OPACITY = 0.55f
        const val THIN_LINE_WIDTH_DP = 3.5f
        const val EDGE_TAB_WIDTH_DP = 10f
        const val GRIP_STROKE_WIDTH_DP = 1f
        const val GRIP_LENGTH_DP = 5f
        const val GRIP_SPACING_DP = 3f
        const val EDGE_TAB_FILL_ALPHA = 0.45f
    }
}
