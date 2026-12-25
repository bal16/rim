package dev.blly.rim.overlay

import android.content.BroadcastReceiver
import android.content.Intent
import android.provider.Settings
import dev.blly.rim.data.SettingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSettings
import org.robolectric.util.ReflectionHelpers

/**
 * BootReceiver reads settings asynchronously on IO, so the negative cases
 * poll briefly for the (absent) service start instead of asserting instantly.
 */
@RunWith(RobolectricTestRunner::class)
class BootReceiverTest {

    private val context: android.content.Context
        get() = RuntimeEnvironment.getApplication()


    private val receiver = BootReceiver()

    @Before
    fun attachPendingResult() {
        // Calling onReceive directly leaves mPendingResult null, so goAsync()
        // returns null and BootReceiver's IO coroutine NPEs on finish() after the
        // test, poisoning the next Compose test's uncaught-exception handler.
        val pendingResult = BroadcastReceiver.PendingResult::class.java
            .getDeclaredConstructor()
            .apply { isAccessible = true }
            .newInstance()
        ReflectionHelpers.setField(receiver, "mPendingResult", pendingResult)
    }

    private fun grantOverlayPermission() {
        // Robolectric shadows Settings.canDrawOverlays() itself; the AppOps
        // mode for the hidden OP_SYSTEM_ALERT_WINDOW is not consulted.
        ShadowSettings.setCanDrawOverlays(true)
    }

    private fun nextStartedServiceComponent(): String? =
        shadowOf(RuntimeEnvironment.getApplication()).nextStartedService?.component?.className

    private fun awaitServiceStart(timeoutMs: Long = 10_000): String? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            nextStartedServiceComponent()?.let { return it }
            Thread.sleep(50)
        }
        return null
    }

    @Test
    fun unknownAction_isIgnoredSynchronously() {
        receiver.onReceive(context, Intent("com.example.SOMETHING_ELSE"))

        assertNull(nextStartedServiceComponent())
    }

    @Test
    fun bootCompleted_withDefaultDisabledSettings_doesNotStartService() {
        // Explicit precondition: the shared DataStore may carry writes from
        // sibling tests in the same sandbox.
        runBlocking {
            val repository = SettingsRepository.create(context)
            repository.updateEnabled(false)
            repository.updateStartOnBoot(false)
        }
        receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))

        assertNull(awaitServiceStart(timeoutMs = 3_000))
    }

    @Test
    fun bootCompleted_whenEnabledOptedInAndPermitted_startsOverlayService() {
        // Writing through the production repository exercises the same
        // process-wide DataStore the receiver reads.
        runBlocking {
            val repository = SettingsRepository.create(context)
            repository.updateEnabled(true)
            repository.updateStartOnBoot(true)
        }
        grantOverlayPermission()
        assertTrue(Settings.canDrawOverlays(context))

        receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))

        val started = awaitServiceStart()
        assertNotNull("overlay service was not started", started)
        assertEquals(EdgeOverlayService::class.java.name, started)
    }

    @Test
    fun bootCompleted_whenEnabledButNotOptedIn_doesNotStartService() {
        runBlocking {
            val repository = SettingsRepository.create(context)
            repository.updateEnabled(true)
            repository.updateStartOnBoot(false)
        }
        grantOverlayPermission()

        receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))

        assertNull(awaitServiceStart(timeoutMs = 3_000))
    }
}
