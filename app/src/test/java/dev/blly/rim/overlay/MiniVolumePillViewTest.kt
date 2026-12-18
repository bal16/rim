package dev.blly.rim.overlay

import android.graphics.Canvas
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
    fun applyStyle_allStylesWithAndWithoutBlur_drawWithoutThrowing() {
        val view = laidOutPill()
        for (style in PanelStyle.entries) {
            for (blurEnabled in listOf(true, false)) {
                view.applyStyle(style, crossWindowBlurEnabled = blurEnabled)
                view.draw(Canvas())
            }
        }
    }
}
