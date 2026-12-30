package dev.blly.rim.ui.screens

import android.provider.Settings
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import dev.blly.rim.data.EdgeSettings
import dev.blly.rim.data.SettingsRepository
import dev.blly.rim.overlay.EdgeOverlayService
import dev.blly.rim.ui.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSettings

/**
 * Launches the real [MainActivity] hosting the stateful [SettingsScreen]:
 * covers activity creation, theme wiring, the route's initial rendering, the
 * overlay-permission explanation dialog, and auto-enable after a requested grant.
 */
@RunWith(RobolectricTestRunner::class)
class SettingsScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val explanation =
        "Rim needs this permission to draw the edge volume handle and floating panel over other apps. " +
            "In the next screen, you may need to scroll the \"Display over other apps\" list to find \"Rim\"."

    @Before
    fun setUp() {
        resetPermissionAndEnabled()
        shadowOf(composeRule.activity).clearNextStartedActivities()
    }

    @After
    fun tearDown() {
        resetPermissionAndEnabled()
    }

    private fun resetPermissionAndEnabled() {
        ShadowSettings.setCanDrawOverlays(false)
        runBlocking {
            SettingsRepository.create(RuntimeEnvironment.getApplication()).apply {
                updateEnabled(false)
                updatePanelEnabled(EdgeSettings.DEFAULT_PANEL_ENABLED)
            }
        }
    }

    private fun settingsInDataStore(): EdgeSettings = runBlocking {
        SettingsRepository.create(composeRule.activity.applicationContext).settings.first()
    }

    private fun enabledInDataStore(): Boolean = settingsInDataStore().enabled

    private fun awaitEnabled(expected: Boolean, timeoutMs: Long = 5000): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            composeRule.waitForIdle()
            if (enabledInDataStore() == expected) return true
            Thread.sleep(25)
        }
        return enabledInDataStore() == expected
    }

    private fun simulateReturnFromSettings() {
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        composeRule.waitForIdle()
    }

    @Test
    fun showsSettingsWithEnableSwitchDisabledWithoutPermission() {
        composeRule.onNodeWithText("rim").assertIsDisplayed()
        composeRule.onNodeWithText("Inactive").assertExists()
        composeRule.onNodeWithText("Not granted").assertExists()
        // First toggleable in composition order is the Enable switch.
        composeRule.onAllNodes(isToggleable())[0].assertIsNotEnabled()
    }

    @Test
    fun grantButton_showsDialog_andCancelLeavesEverythingUnchanged() {
        composeRule.onNodeWithText("Grant").performClick()
        // The permission row and the dialog share this title while the dialog is up.
        composeRule.onAllNodesWithText("Display Over Other Apps").assertCountEquals(2)
        composeRule.onNodeWithText(explanation).assertIsDisplayed()

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Open Settings").assertDoesNotExist()
        assertNull(shadowOf(composeRule.activity).nextStartedActivity)

        ShadowSettings.setCanDrawOverlays(true)
        simulateReturnFromSettings()
        composeRule.onNodeWithText("Granted").assertExists()
        composeRule.onNodeWithText("Inactive").assertExists()
        assertFalse(enabledInDataStore())
    }

    @Test
    fun grantButton_confirmOpensOverlaySettings_andAutoEnablesOnGrant() {
        composeRule.onNodeWithText("Grant").performClick()
        composeRule.onNodeWithText("Open Settings").performClick()
        composeRule.onNodeWithText("Open Settings").assertDoesNotExist()

        val started = shadowOf(composeRule.activity).nextStartedActivity
        assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, started?.action)
        assertEquals("package:${composeRule.activity.packageName}", started?.dataString)

        ShadowSettings.setCanDrawOverlays(true)
        simulateReturnFromSettings()

        assertTrue("enabled was not persisted after the requested grant", awaitEnabled(true))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Active").assertExists()
        composeRule.onNodeWithText("Granted").assertExists()
        assertEquals(
            EdgeOverlayService::class.java.name,
            shadowOf(composeRule.activity).nextStartedService?.component?.className,
        )
    }

    @Test
    fun confirmThenDeny_doesNotAutoEnableOnLaterExternalGrant() {
        composeRule.onNodeWithText("Grant").performClick()
        composeRule.onNodeWithText("Open Settings").performClick()
        shadowOf(composeRule.activity).clearNextStartedActivities()

        simulateReturnFromSettings() // Returned without granting.
        composeRule.onNodeWithText("Inactive").assertExists()

        ShadowSettings.setCanDrawOverlays(true)
        simulateReturnFromSettings()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Inactive").assertExists()
        assertFalse(enabledInDataStore())
    }

    @Test
    fun externalGrantWithoutDialog_doesNotAutoEnable() {
        ShadowSettings.setCanDrawOverlays(true)
        simulateReturnFromSettings()

        composeRule.onNodeWithText("Granted").assertExists()
        composeRule.onNodeWithText("Inactive").assertExists()
        assertFalse(enabledInDataStore())
    }

    @Test
    fun floatingVolumePanelSwitch_reflectsPersistedSetting() {
        composeRule.onNodeWithText("Floating Volume Panel").assertExists()
        // Second toggleable in composition order is the Floating Volume Panel switch.
        composeRule.onAllNodes(isToggleable())[1].assertIsOn()

        runBlocking {
            SettingsRepository.create(composeRule.activity.applicationContext)
                .updatePanelEnabled(false)
        }
        composeRule.waitForIdle()
        composeRule.onAllNodes(isToggleable())[1].assertIsOff()
        assertFalse(settingsInDataStore().panelEnabled)
    }
}
