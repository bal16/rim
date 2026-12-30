package dev.blly.rim.overlay

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import dev.blly.rim.data.PanelStyle
import kotlin.math.roundToInt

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
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val noisePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        shader = GlassNoise.shader()
    }

    private val containerRect = RectF()
    private val trackRect = RectF()
    private val fillRect = RectF()

    private var liquidGlassRim = false
    private var rimGradientHeight = 0
    private var sheenGradientHeight = 0

    /** Updates the shown value; [percent] is clamped into 0..100. */
    fun updateVolume(percent: Int, isMuted: Boolean) {
        this.volumePercent = percent.coerceIn(0, 100)
        this.isMuted = isMuted
        volumeLabel = if (isMuted) "Mute" else "$volumePercent%"
        invalidate()
    }

    /**
     * Recolors the pill to match the floating panel's [PanelStyle].
     *
     * Colors come from the Material You system palettes, which are read on
     * every call so a live dark-mode or wallpaper change is picked up the next
     * time the pill is shown.
     */
    fun applyStyle(panelStyle: PanelStyle) {
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        // minSdk 31 guarantees the Material You system color resources exist.
        val accentOnDark = ContextCompat.getColor(
            context,
            android.R.color.system_accent1_200,
        )
        val accent = ContextCompat.getColor(
            context,
            if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600,
        )
        val surface = ContextCompat.getColor(
            context,
            if (dark) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_50,
        )
        val onSurface = ContextCompat.getColor(
            context,
            if (dark) android.R.color.system_neutral1_50 else android.R.color.system_neutral1_900,
        )
        val accentContainer = ContextCompat.getColor(
            context,
            if (dark) android.R.color.system_accent1_800 else android.R.color.system_accent1_100,
        )
        val onAccentContainer = ContextCompat.getColor(
            context,
            if (dark) android.R.color.system_accent1_100 else android.R.color.system_accent1_800,
        )
        val accentAlt = ContextCompat.getColor(
            context,
            if (dark) android.R.color.system_accent2_100 else android.R.color.system_accent2_800,
        )

        when (panelStyle) {
            PanelStyle.SOLID -> {
                containerPaint.color = surface
                borderPaint.color = onSurface.withAlpha(0.12f)
                trackPaint.color = onSurface.withAlpha(0.18f)
                fillPaint.color = accent
                textPaint.color = onSurface
            }

            PanelStyle.LIQUID_GLASS -> {
                containerPaint.color = surface.withAlpha(LiquidGlassTones.CONTAINER_ALPHA)
                borderPaint.color = Color.WHITE.withAlpha(LiquidGlassTones.RIM_TOP_ALPHA)
                trackPaint.color = onSurface.withAlpha(0.20f)
                fillPaint.color = accent
                textPaint.color = onSurface
            }

            PanelStyle.TRANSPARENT -> {
                containerPaint.color = surface.withAlpha(0.32f)
                borderPaint.color = onSurface.withAlpha(0.20f)
                trackPaint.color = onSurface.withAlpha(0.20f)
                fillPaint.color = accent
                textPaint.color = onSurface
            }

            PanelStyle.AMOLED_DARK -> {
                // The container is always black, so keep the light accent even
                // in light mode to preserve contrast.
                containerPaint.color = Color.BLACK
                borderPaint.color = Color.WHITE.withAlpha(0.16f)
                trackPaint.color = Color.WHITE.withAlpha(0.14f)
                fillPaint.color = accentOnDark
                textPaint.color = Color.WHITE
            }

            PanelStyle.TINTED -> {
                containerPaint.color = accentContainer
                borderPaint.color = onAccentContainer.withAlpha(0.16f)
                trackPaint.color = onAccentContainer.withAlpha(0.20f)
                fillPaint.color = accentAlt
                textPaint.color = onAccentContainer
            }
        }
        // The lit rim is a shader rebuilt in onDraw, so clear any stale one.
        liquidGlassRim = panelStyle == PanelStyle.LIQUID_GLASS
        borderPaint.shader = null
        sheenPaint.shader = null
        rimGradientHeight = 0
        sheenGradientHeight = 0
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

        if (liquidGlassRim && rimGradientHeight != height) {
            rimGradientHeight = height
            borderPaint.shader = LinearGradient(
                0f,
                0f,
                0f,
                height.toFloat(),
                intArrayOf(
                    Color.WHITE.withAlpha(LiquidGlassTones.RIM_TOP_ALPHA),
                    Color.WHITE.withAlpha(LiquidGlassTones.RIM_MID_ALPHA),
                    Color.WHITE.withAlpha(LiquidGlassTones.RIM_BOTTOM_ALPHA),
                ),
                floatArrayOf(0f, LiquidGlassTones.RIM_MID_STOP, 1f),
                Shader.TileMode.CLAMP,
            )
        }

        if (liquidGlassRim && sheenGradientHeight != height) {
            sheenGradientHeight = height
            sheenPaint.shader = LinearGradient(
                0f,
                0f,
                0f,
                height.toFloat(),
                intArrayOf(
                    Color.WHITE.withAlpha(LiquidGlassTones.SHEEN_TOP_ALPHA),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, LiquidGlassTones.SHEEN_END_STOP),
                Shader.TileMode.CLAMP,
            )
        }

        val edgeInset = dp(1f)
        containerRect.set(edgeInset, edgeInset, width - edgeInset, height - edgeInset)
        val containerRadius = dp(CORNER_RADIUS_DP)
        canvas.drawRoundRect(containerRect, containerRadius, containerRadius, containerPaint)
        if (liquidGlassRim) {
            canvas.drawRoundRect(containerRect, containerRadius, containerRadius, sheenPaint)
            canvas.drawRoundRect(containerRect, containerRadius, containerRadius, noisePaint)
        }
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

    /** Returns [this] color with [alpha] in 0..1 applied, without allocating. */
    private fun Int.withAlpha(alpha: Float): Int = Color.argb(
        (alpha.coerceIn(0f, 1f) * 255f).roundToInt(),
        Color.red(this),
        Color.green(this),
        Color.blue(this),
    )

    companion object {
        /** Rounded pill corner radius, shared with the sheen and rim gradients. */
        const val CORNER_RADIUS_DP = 24f

        private const val DEFAULT_WIDTH_DP = 52f
        private const val DEFAULT_HEIGHT_DP = 144f
        private val CONTAINER_COLOR: Int = Color.argb(242, 28, 27, 31)
        private val BORDER_COLOR: Int = Color.argb(51, 255, 255, 255)
        private val TRACK_COLOR: Int = Color.argb(36, 255, 255, 255)
        private val FILL_COLOR: Int = Color.WHITE
        private val TEXT_COLOR: Int = Color.WHITE
    }
}
