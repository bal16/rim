package dev.blly.rim.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import dev.blly.rim.ui.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Launches the real [MainActivity] hosting the stateful [SettingsScreen]:
 * covers activity creation, theme wiring, and the route's initial rendering
 * (overlay permission is denied in the sandbox by default).
 */
@RunWith(RobolectricTestRunner::class)
class SettingsScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun showsSettingsWithEnableSwitchDisabledWithoutPermission() {
        composeRule.onNodeWithText("rim").assertIsDisplayed()
        composeRule.onNodeWithText("Inactive").assertExists()
        composeRule.onNodeWithText("Not granted").assertExists()
        // First toggleable in composition order is the Enable switch.
        composeRule.onAllNodes(isToggleable())[0].assertIsNotEnabled()
    }
}
