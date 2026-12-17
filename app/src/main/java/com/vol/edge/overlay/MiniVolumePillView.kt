package com.vol.edge.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View

/**
 * Compact volume readout shown only while the edge handle is being dragged.
 *
 * A plain [View] on purpose: it exists for a few seconds at a time, so Canvas
 * drawing is cheaper than inflating a Compose hierarchy just to show a bar.
 */
class MiniVolumePillView(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private var volumePercent = 0
    private var isMuted = false
    // Cached so onDraw never allocates a new string each frame.
    private var volumeLabel = "0%"

    private val containerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = CONTAINER_COLOR
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
        color = BORDER_COLOR
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = TRACK_COLOR
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = FILL_COLOR
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = TEXT_COLOR
        textAlign = Paint.Align.CENTER
        textSize = sp(13f)
    }

    private val containerRect = RectF()
    private val trackRect = RectF()
    private val fillRect = RectF()

    /** Updates the shown value; [percent] is clamped into 0..100. */
    fun updateVolume(percent: Int, isMuted: Boolean) {
        this.volumePercent = percent.coerceIn(0, 100)
        this.isMuted = isMuted
        volumeLabel = if (isMuted) "Mute" else "$volumePercent%"
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            View.resolveSize(dp(DEFAULT_WIDTH_DP).toInt(), widthMeasureSpec),
            View.resolveSize(dp(DEFAULT_HEIGHT_DP).toInt(), heightMeasureSpec),
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        val edgeInset = dp(1f)
        containerRect.set(edgeInset, edgeInset, width - edgeInset, height - edgeInset)
        val containerRadius = minOf(containerRect.width(), containerRect.height()) / 2f
        canvas.drawRoundRect(containerRect, containerRadius, containerRadius, containerPaint)
        canvas.drawRoundRect(containerRect, containerRadius, containerRadius, borderPaint)

        val trackHalfWidth = dp(4f)
        val trackTop = dp(32f)
        val trackBottom = height - dp(10f)
        if (trackBottom > trackTop) {
            val centerX = width / 2f
            trackRect.set(
                centerX - trackHalfWidth,
                trackTop,
                centerX + trackHalfWidth,
                trackBottom,
            )
            canvas.drawRoundRect(trackRect, trackHalfWidth, trackHalfWidth, trackPaint)

            if (!isMuted && volumePercent > 0) {
                val fillTop = trackRect.bottom - trackRect.height() * volumePercent / 100f
                fillRect.set(trackRect.left, fillTop, trackRect.right, trackRect.bottom)
                canvas.drawRoundRect(fillRect, trackHalfWidth, trackHalfWidth, fillPaint)
            }
        }

        canvas.drawText(volumeLabel, width / 2f, dp(22f), textPaint)
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    private fun sp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

    private companion object {
        const val DEFAULT_WIDTH_DP = 52f
        const val DEFAULT_HEIGHT_DP = 144f
        val CONTAINER_COLOR: Int = Color.argb(242, 28, 27, 31)
        val BORDER_COLOR: Int = Color.argb(51, 255, 255, 255)
        val TRACK_COLOR: Int = Color.argb(36, 255, 255, 255)
        val FILL_COLOR: Int = Color.WHITE
        val TEXT_COLOR: Int = Color.WHITE
    }
}
