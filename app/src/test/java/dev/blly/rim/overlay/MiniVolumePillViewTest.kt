package dev.blly.rim.overlay

import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import dev.blly.rim.data.PanelStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class MiniVolumePillViewTest {

    private val context: android.content.Context
        get() = RuntimeEnvironment.getApplication()

    private fun laidOutPill(): MiniVolumePillView {
        val view = MiniVolumePillView(context)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, 100, 300)
        return view
    }

    private fun drawnTexts(view: MiniVolumePillView): List<String> {
        val canvas = Canvas()
        view.draw(canvas)
        val shadow = shadowOf(canvas)
        return (0 until shadow.textHistoryCount).map { shadow.getDrawnTextEvent(it).text }
    }

    @Test
    fun measure_unspecified_usesDefaultSize() {
        val view = MiniVolumePillView(context)
        val density = context.resources.displayMetrics.density

        view.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )

        assertEquals((52f * density).toInt(), view.measuredWidth)
        assertEquals((144f * density).toInt(), view.measuredHeight)
    }

    @Test
    fun updateVolume_clampsPercentIntoLabel() {
        val view = laidOutPill()

        view.updateVolume(150, isMuted = false)
        assertTrue("150% must clamp to 100%, drew ${drawnTexts(view)}", drawnTexts(view).contains("100%"))

        view.updateVolume(-20, isMuted = false)
        assertTrue("-20 must clamp to 0%, drew ${drawnTexts(view)}", drawnTexts(view).contains("0%"))
    }

    @Test
    fun updateVolume_mutedShowsMuteLabel() {
        val view = laidOutPill()

        view.updateVolume(50, isMuted = true)

        assertTrue("muted pill must draw Mute, drew ${drawnTexts(view)}", drawnTexts(view).contains("Mute"))
    }

    @Test
    fun applyStyle_allStyles_drawWithoutThrowing() {
        val view = laidOutPill()
        for (style in PanelStyle.entries) {
            view.applyStyle(style)
            view.draw(Canvas())
        }
    }

    @Test
    fun glassNoise_isDeterministicLowAlphaAndNeutralGrain() {
        val tile = GlassNoise.tile
        assertEquals(96, tile.width)
        assertEquals(96, tile.height)
        assertEquals(13, GlassNoise.MAX_ALPHA)

        var hasLightGrain = false
        var hasDarkGrain = false
        for (y in 0 until tile.height) {
            for (x in 0 until tile.width) {
                val pixel = tile.getPixel(x, y)
                val alpha = Color.alpha(pixel)
                val shade = Color.red(pixel)
                assertTrue("grain alpha $alpha exceeded ${GlassNoise.MAX_ALPHA}", alpha <= GlassNoise.MAX_ALPHA)
                assertEquals(shade, Color.green(pixel))
                assertEquals(shade, Color.blue(pixel))
                assertTrue("unexpected grain shade $shade", shade == 0 || shade == 255)
                if (shade == 255) hasLightGrain = true else hasDarkGrain = true
            }
        }
        assertTrue("white-only grain would read as fog on dark surfaces", hasLightGrain && hasDarkGrain)
        assertEquals(tile.getPixel(0, 0), GlassNoise.tile.getPixel(0, 0))
    }

    @Test
    fun applyStyle_liquidGlass_sharesRimTonesWithComposePanel() {
        assertEquals(0.68f, LiquidGlassTones.CONTAINER_ALPHA, 0.001f)
        assertEquals(0.55f, LiquidGlassTones.RIM_TOP_ALPHA, 0.001f)
        assertEquals(0.04f, LiquidGlassTones.RIM_MID_ALPHA, 0.001f)
        assertEquals(0.18f, LiquidGlassTones.RIM_BOTTOM_ALPHA, 0.001f)

        val view = laidOutPill()
        view.applyStyle(PanelStyle.LIQUID_GLASS)
        assertTrue("liquid glass pill must draw its label", drawnTexts(view).contains("0%"))
    }
}
