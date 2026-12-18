package dev.blly.rim.overlay

import android.view.View
import android.view.WindowManager
import dev.blly.rim.data.SettingsRepository
import kotlinx.coroutines.runBlocking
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
}
