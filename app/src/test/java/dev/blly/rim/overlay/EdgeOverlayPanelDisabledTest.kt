package dev.blly.rim.overlay

import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import dev.blly.rim.data.SettingsRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.shadows.ShadowWindowManagerImpl

/** Covers the "disable panel only" mode: drag and handle stay active, tap does nothing. */
@RunWith(RobolectricTestRunner::class)
@LooperMode(LooperMode.Mode.PAUSED)
class EdgeOverlayPanelDisabledTest {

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

    private fun dispatch(handle: EdgeHandleView, action: Int, x: Float, y: Float, timeMs: Long) {
        val event = MotionEvent.obtain(timeMs, timeMs, action, x, y, 0)
        try {
            handle.onTouchEvent(event)
        } finally {
            event.recycle()
        }
    }

    private fun tapHandle(handle: EdgeHandleView) {
        dispatch(handle, MotionEvent.ACTION_DOWN, 50f, 100f, 1_000L)
        dispatch(handle, MotionEvent.ACTION_UP, 50f, 100f, 1_100L)
    }

    private data class StartedService(
        val controller: ServiceController<EdgeOverlayService>,
        val windowManager: WindowManager,
    )

    private fun startService(panelEnabled: Boolean): StartedService {
        ShadowSettings.setCanDrawOverlays(true)
        runBlocking {
            SettingsRepository.create(RuntimeEnvironment.getApplication()).apply {
                updateEnabled(true)
                updatePanelEnabled(panelEnabled)
            }
        }
        val controller = Robolectric.buildService(EdgeOverlayService::class.java).create()
        val windowManager = controller.get().getSystemService(WindowManager::class.java)
        assertTrue(
            "no handle view was added to the window manager",
            awaitCondition { addedViews(windowManager).any { it is EdgeHandleView } },
        )
        // Robolectric starts uptime near zero; clear the outside-touch debounce
        // so a tap can actually reach the panel-open path.
        ShadowSystemClock.advanceBy(1_000L, TimeUnit.MILLISECONDS)
        return StartedService(controller, windowManager)
    }

    @Test
    fun panelDisabled_tapDoesNotOpenPanelButDragStillShowsPill() {
        val started = startService(panelEnabled = false)
        val (_, windowManager) = started
        val handle = addedViews(windowManager).filterIsInstance<EdgeHandleView>().single()

        tapHandle(handle)
        ShadowLooper.idleMainLooper()
        assertTrue(
            "tap opened a panel even though panelEnabled was false",
            addedViews(windowManager).none { it is FrameLayout },
        )
        assertTrue(
            "handle disappeared when the panel was disabled",
            addedViews(windowManager).any { it === handle },
        )

        dispatch(handle, MotionEvent.ACTION_DOWN, 50f, 100f, 2_000L)
        dispatch(handle, MotionEvent.ACTION_MOVE, 50f, 200f, 2_100L)
        dispatch(handle, MotionEvent.ACTION_UP, 50f, 200f, 2_200L)
        assertTrue(
            "drag did not show the mini volume pill",
            awaitCondition { addedViews(windowManager).any { it is MiniVolumePillView } },
        )
        started.controller.destroy()
    }

    @Test
    fun panelDisabledLive_dismissesAlreadyOpenPanel() {
        val started = startService(panelEnabled = true)
        val (_, windowManager) = started
        val handle = addedViews(windowManager).filterIsInstance<EdgeHandleView>().single()

        tapHandle(handle)
        assertTrue(
            "tapping the handle did not open the panel",
            awaitCondition { addedViews(windowManager).any { it is FrameLayout } },
        )

        runBlocking {
            SettingsRepository.create(RuntimeEnvironment.getApplication())
                .updatePanelEnabled(false)
        }
        assertTrue(
            "open panel was not dismissed when panelEnabled flipped to false",
            awaitCondition { addedViews(windowManager).none { it is FrameLayout } },
        )
        assertTrue(
            "handle should stay available when only the panel is disabled",
            addedViews(windowManager).any { it === handle },
        )
        started.controller.destroy()
    }
}
