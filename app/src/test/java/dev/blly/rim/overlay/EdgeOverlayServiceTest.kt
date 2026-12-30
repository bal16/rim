package dev.blly.rim.overlay

import android.content.Intent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import dev.blly.rim.data.EdgeSettings
import dev.blly.rim.data.EdgeSide
import dev.blly.rim.data.SettingsRepository
import dev.blly.rim.ui.MainActivity
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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

@RunWith(RobolectricTestRunner::class)
@LooperMode(LooperMode.Mode.PAUSED)
class EdgeOverlayServiceTest {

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

    private fun findSemanticsNode(
        node: SemanticsNode,
        contentDescription: String,
    ): SemanticsNode? {
        val description = node.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }
        if (description?.contains(contentDescription) == true) return node
        return node.children.firstNotNullOfOrNull { findSemanticsNode(it, contentDescription) }
    }

    /** Drives a Compose button inside the service's overlay without a ComposeTestRule. */
    private fun clickOverlayAction(
        composeView: ComposeView,
        contentDescription: String,
    ): Boolean {
        val root = (0 until composeView.childCount)
            .map { composeView.getChildAt(it) }
            .filterIsInstance<ViewRootForTest>()
            .singleOrNull()
            ?.semanticsOwner?.rootSemanticsNode ?: return false
        val node = findSemanticsNode(root, contentDescription) ?: return false
        return node.config.getOrElseNullable(SemanticsActions.OnClick) { null }
            ?.action?.invoke() == true
    }

    @Test
    fun create_withoutOverlayPermission_stopsSelf() {
        val controller = Robolectric.buildService(EdgeOverlayService::class.java).create()
        val service = controller.get()

        assertTrue(shadowOf(service).isStoppedBySelf)
        controller.destroy()
    }

    @Test
    fun create_withPermissionButDisabled_stopsSelfAfterSettingsEmission() {
        ShadowSettings.setCanDrawOverlays(true)
        // The process-wide DataStore survives across test methods in one
        // sandbox, so set the precondition explicitly instead of assuming
        // the default that another test may have overwritten.
        runBlocking {
            SettingsRepository.create(RuntimeEnvironment.getApplication()).updateEnabled(false)
        }
        val controller = Robolectric.buildService(EdgeOverlayService::class.java).create()
        val service = controller.get()

        assertTrue(
            "service did not stop itself after disabled settings emission",
            awaitCondition { shadowOf(service).isStoppedBySelf },
        )
        controller.destroy()
    }

    @Test
    fun create_withPermissionAndEnabled_addsHandlesAndDestroyRemovesThem() {
        ShadowSettings.setCanDrawOverlays(true)
        runBlocking {
            SettingsRepository.create(RuntimeEnvironment.getApplication()).updateEnabled(true)
        }
        val controller = Robolectric.buildService(EdgeOverlayService::class.java).create()
        val service = controller.get()
        val windowManager = service.getSystemService(WindowManager::class.java)

        assertTrue(
            "no handle view was added to the window manager",
            awaitCondition { addedViews(windowManager).any { it is EdgeHandleView } },
        )
        controller.destroy()
        assertTrue(
            "handle views remained after onDestroy",
            addedViews(windowManager).none { it is EdgeHandleView },
        )
    }

    @Test
    fun settingsUpdate_updatesExistingHandleInPlace() {
        ShadowSettings.setCanDrawOverlays(true)
        val repository = SettingsRepository.create(RuntimeEnvironment.getApplication())
        runBlocking {
            repository.updateEnabled(true)
            repository.updateEdgeSide(EdgeSide.RIGHT)
            repository.updateHandleWidthDp(EdgeSettings.HANDLE_WIDTH_DP_MIN)
        }
        val controller = Robolectric.buildService(EdgeOverlayService::class.java).create()
        val service = controller.get()
        val windowManager = service.getSystemService(WindowManager::class.java)

        assertTrue(
            "no handle view was added to the window manager",
            awaitCondition { addedViews(windowManager).any { it is EdgeHandleView } },
        )
        val handle = addedViews(windowManager).filterIsInstance<EdgeHandleView>().single()
        val expectedWidth =
            (EdgeSettings.HANDLE_WIDTH_DP_MAX * service.resources.displayMetrics.density)
                .roundToInt()

        runBlocking { repository.updateHandleWidthDp(EdgeSettings.HANDLE_WIDTH_DP_MAX) }

        assertTrue(
            "settings update did not reach the live handle",
            awaitCondition { handle.layoutParams.width == expectedWidth },
        )
        assertTrue(
            "the handle window was rebuilt instead of updated in place",
            addedViews(windowManager).filterIsInstance<EdgeHandleView>().single() === handle,
        )
        controller.destroy()
    }

    @Test
    fun expandedPanel_openSettings_startsMainActivityAndDismissesPanel() {
        ShadowSettings.setCanDrawOverlays(true)
        runBlocking {
            SettingsRepository.create(RuntimeEnvironment.getApplication()).updateEnabled(true)
        }
        val controller = Robolectric.buildService(EdgeOverlayService::class.java).create()
        val service = controller.get()
        val windowManager = service.getSystemService(WindowManager::class.java)

        assertTrue(
            "no handle view was added to the window manager",
            awaitCondition { addedViews(windowManager).any { it is EdgeHandleView } },
        )
        // Robolectric starts uptime near zero, so bump the clock past the
        // outside-touch debounce that guards the first handle tap.
        ShadowSystemClock.advanceBy(1_000L, TimeUnit.MILLISECONDS)
        tapHandle(addedViews(windowManager).filterIsInstance<EdgeHandleView>().single())
        assertTrue(
            "tapping the handle did not open the panel",
            awaitCondition { addedViews(windowManager).any { it is FrameLayout } },
        )
        val panelContainer = addedViews(windowManager).filterIsInstance<FrameLayout>().single()
        val composeView = (0 until panelContainer.childCount)
            .map { panelContainer.getChildAt(it) }
            .filterIsInstance<ComposeView>()
            .single()

        assertTrue(
            "expand button was not found in the panel",
            awaitCondition { clickOverlayAction(composeView, "Expand volume panel") },
        )
        assertTrue(
            "settings button was not found in the expanded panel",
            awaitCondition { clickOverlayAction(composeView, "Open settings") },
        )

        val started = shadowOf(service).nextStartedActivity
        assertEquals(MainActivity::class.java.name, started?.component?.className)
        val expectedFlags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        assertEquals(expectedFlags, started?.flags?.and(expectedFlags))
        assertTrue(
            "panel remained after opening settings",
            awaitCondition { addedViews(windowManager).none { it is FrameLayout } },
        )
        controller.destroy()
    }

    @Test
    fun handleTap_withPanelDisabled_doesNotOpenPanel() {
        ShadowSettings.setCanDrawOverlays(true)
        val repository = SettingsRepository.create(RuntimeEnvironment.getApplication())
        runBlocking {
            repository.updateEnabled(true)
            repository.updatePanelEnabled(false)
        }
        val controller = Robolectric.buildService(EdgeOverlayService::class.java).create()
        val service = controller.get()
        val windowManager = service.getSystemService(WindowManager::class.java)

        assertTrue(
            "no handle view was added to the window manager",
            awaitCondition { addedViews(windowManager).any { it is EdgeHandleView } },
        )
        ShadowSystemClock.advanceBy(1_000L, TimeUnit.MILLISECONDS)
        val handle = addedViews(windowManager).filterIsInstance<EdgeHandleView>().single()
        tapHandle(handle)
        ShadowLooper.idleMainLooper()
        assertTrue(
            "panel opened even though panelEnabled was false",
            addedViews(windowManager).none { it is FrameLayout },
        )

        runBlocking { repository.updatePanelEnabled(true) }
        ShadowSystemClock.advanceBy(1_000L, TimeUnit.MILLISECONDS)
        assertTrue(
            "tapping the handle after re-enabling did not open the panel",
            awaitCondition {
                tapHandle(handle)
                addedViews(windowManager).any { it is FrameLayout }
            },
        )
        controller.destroy()
    }

    @Test
    fun settingsUpdate_panelDisabled_dismissesOpenPanel() {
        ShadowSettings.setCanDrawOverlays(true)
        val repository = SettingsRepository.create(RuntimeEnvironment.getApplication())
        runBlocking {
            repository.updateEnabled(true)
            repository.updatePanelEnabled(true)
        }
        val controller = Robolectric.buildService(EdgeOverlayService::class.java).create()
        val service = controller.get()
        val windowManager = service.getSystemService(WindowManager::class.java)

        assertTrue(
            "no handle view was added to the window manager",
            awaitCondition { addedViews(windowManager).any { it is EdgeHandleView } },
        )
        ShadowSystemClock.advanceBy(1_000L, TimeUnit.MILLISECONDS)
        tapHandle(addedViews(windowManager).filterIsInstance<EdgeHandleView>().single())
        assertTrue(
            "tapping the handle did not open the panel",
            awaitCondition { addedViews(windowManager).any { it is FrameLayout } },
        )

        runBlocking { repository.updatePanelEnabled(false) }

        assertTrue(
            "open panel remained after panelEnabled flipped to false",
            awaitCondition { addedViews(windowManager).none { it is FrameLayout } },
        )
        controller.destroy()
    }
}
