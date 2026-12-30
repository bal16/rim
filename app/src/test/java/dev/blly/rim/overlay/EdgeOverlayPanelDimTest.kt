package dev.blly.rim.overlay

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import dev.blly.rim.data.PanelStyle
import dev.blly.rim.data.SettingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.shadows.ShadowWindowManagerImpl
import java.util.concurrent.TimeUnit

/** Verifies the panel's contrast dim and that it never breaks outside-touch dismissal. */
@RunWith(RobolectricTestRunner::class)
@LooperMode(LooperMode.Mode.PAUSED)
class EdgeOverlayPanelDimTest {

    private fun addedViews(windowManager: WindowManager): List<View> =
        (shadowOf(windowManager) as ShadowWindowManagerImpl).views

    private fun awaitCondition(timeoutMs: Long = 10_000, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            if (condition()) return true
            Thread.sleep(50)
        }
        return condition()
    }

    private fun tapHandle(handle: EdgeHandleView) {
        val down = MotionEvent.obtain(1_000L, 1_000L, MotionEvent.ACTION_DOWN, 50f, 100f, 0)
        val up = MotionEvent.obtain(1_000L, 1_100L, MotionEvent.ACTION_UP, 50f, 100f, 0)
        try {
            handle.onTouchEvent(down)
            handle.onTouchEvent(up)
        } finally {
            down.recycle()
            up.recycle()
        }
    }

    private fun openPanel(windowManager: WindowManager): FrameLayout {
        assertTrue(
            "no handle view was added to the window manager",
            awaitCondition { addedViews(windowManager).any { it is EdgeHandleView } },
        )
        ShadowLooper.idleMainLooper()
        // Robolectric starts uptime near zero, which would trip the tap-to-toggle
        // debounce against its 0L initial outside-dismiss timestamp.
        ShadowSystemClock.advanceBy(1_000L, TimeUnit.MILLISECONDS)
        assertTrue("system clock did not advance", SystemClock.uptimeMillis() >= 1_000L)
        tapHandle(addedViews(windowManager).filterIsInstance<EdgeHandleView>().single())
        assertTrue(
            "tapping the handle did not open the panel; views=${addedViews(windowManager)}",
            awaitCondition { addedViews(windowManager).any { it is FrameLayout } },
        )
        return addedViews(windowManager).filterIsInstance<FrameLayout>().single()
    }

    private fun prepareSettings(panelStyle: PanelStyle) = runBlocking {
        SettingsRepository.create(RuntimeEnvironment.getApplication()).apply {
            updateEnabled(true)
            updatePanelEnabled(true)
            updatePanelStyle(panelStyle)
        }
    }

    @Test
    fun liquidGlassPanel_dimsBehindAndStillDismissesOnOutsideTouch() {
        ShadowSettings.setCanDrawOverlays(true)
        prepareSettings(PanelStyle.LIQUID_GLASS)
        val controller = Robolectric.buildService(EdgeOverlayService::class.java).create()
        val service = controller.get()
        val windowManager = service.getSystemService(WindowManager::class.java)
        val panel = openPanel(windowManager)
        val params = panel.layoutParams as WindowManager.LayoutParams

        val dimFlag = WindowManager.LayoutParams.FLAG_DIM_BEHIND
        assertTrue("liquid glass panel must dim behind", params.flags and dimFlag != 0)
        assertEquals(0.18f, params.dimAmount, 0.001f)
        assertTrue(
            "outside-touch dismissal requires FLAG_NOT_FOCUSABLE",
            params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE != 0,
        )
        assertTrue(
            "outside-touch dismissal requires FLAG_WATCH_OUTSIDE_TOUCH",
            params.flags and WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH != 0,
        )

        val outside = MotionEvent.obtain(
            2_000L, 2_000L, MotionEvent.ACTION_OUTSIDE, 0f, 0f, 0,
        )
        try {
            panel.dispatchTouchEvent(outside)
        } finally {
            outside.recycle()
        }
        assertTrue(
            "dimmed panel did not dismiss on ACTION_OUTSIDE",
            awaitCondition { addedViews(windowManager).none { it is FrameLayout } },
        )
        controller.destroy()
    }

    @Test
    fun solidPanel_doesNotDimBehind() {
        ShadowSettings.setCanDrawOverlays(true)
        prepareSettings(PanelStyle.SOLID)
        val controller = Robolectric.buildService(EdgeOverlayService::class.java).create()
        val service = controller.get()
        val windowManager = service.getSystemService(WindowManager::class.java)
        val panel = openPanel(windowManager)
        val params = panel.layoutParams as WindowManager.LayoutParams

        assertFalse(
            "opaque styles must not dim behind (the default 1f dimAmount is inert)",
            params.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0,
        )
        controller.destroy()
    }

    @Test
    fun panelStyleChangeWhileOpen_updatesDimInPlace() {
        ShadowSettings.setCanDrawOverlays(true)
        prepareSettings(PanelStyle.SOLID)
        val repository = SettingsRepository.create(RuntimeEnvironment.getApplication())
        val controller = Robolectric.buildService(EdgeOverlayService::class.java).create()
        val service = controller.get()
        val windowManager = service.getSystemService(WindowManager::class.java)
        val panel = openPanel(windowManager)
        val dimFlag = WindowManager.LayoutParams.FLAG_DIM_BEHIND

        runBlocking { repository.updatePanelStyle(PanelStyle.LIQUID_GLASS) }
        assertTrue(
            "dim was not enabled on the live panel",
            awaitCondition {
                val params = panel.layoutParams as? WindowManager.LayoutParams
                params?.flags?.and(dimFlag) != 0 && params?.dimAmount == 0.18f
            },
        )
        assertTrue(
            "panel window was rebuilt instead of updated in place",
            addedViews(windowManager).filterIsInstance<FrameLayout>().single() === panel,
        )

        runBlocking { repository.updatePanelStyle(PanelStyle.TRANSPARENT) }
        assertTrue(
            "transparent panel should also dim behind",
            awaitCondition {
                val params = panel.layoutParams as? WindowManager.LayoutParams
                params?.flags?.and(dimFlag) != 0 && params?.dimAmount == 0.18f
            },
        )

        runBlocking { repository.updatePanelStyle(PanelStyle.SOLID) }
        assertTrue(
            "dim was not removed when switching back to an opaque style",
            awaitCondition {
                val params = panel.layoutParams as? WindowManager.LayoutParams
                params?.flags?.and(dimFlag) == 0 && params?.dimAmount == 0f
            },
        )
        controller.destroy()
    }
}
