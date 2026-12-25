package dev.blly.rim.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Verifies the ordered Settings intent fallbacks and crash-free failure path. */
@RunWith(RobolectricTestRunner::class)
class OverlayPermissionSettingsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val packageUri get() = "package:${context.packageName}"

    @Test
    fun firstIntent_usesPackageUriOverlayAction() {
        val launched = mutableListOf<Intent>()

        val opened = openOverlayPermissionSettings(context, launched::add)

        assertTrue(opened)
        assertEquals(1, launched.size)
        assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, launched[0].action)
        assertEquals(packageUri, launched[0].dataString)
    }

    @Test
    fun packageUriRejected_fallsBackToBareOverlayAction() {
        val launched = mutableListOf<Intent>()
        var attempts = 0

        val opened = openOverlayPermissionSettings(context) { intent ->
            attempts++
            if (attempts == 1) throw ActivityNotFoundException()
            launched += intent
        }

        assertTrue(opened)
        assertEquals(1, launched.size)
        assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, launched[0].action)
        assertNull(launched[0].data)
    }

    @Test
    fun bareOverlayActionRejected_fallsBackToAppDetails() {
        val launched = mutableListOf<Intent>()
        var attempts = 0

        val opened = openOverlayPermissionSettings(context) { intent ->
            attempts++
            if (attempts <= 2) throw ActivityNotFoundException()
            launched += intent
        }

        assertTrue(opened)
        assertEquals(1, launched.size)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, launched[0].action)
        assertEquals(packageUri, launched[0].dataString)
    }

    @Test
    fun allIntentsRejected_returnsFalseWithoutCrashing() {
        var attempts = 0

        val opened = openOverlayPermissionSettings(context) {
            attempts++
            throw ActivityNotFoundException()
        }

        assertFalse(opened)
        assertEquals(3, attempts)
    }
}
