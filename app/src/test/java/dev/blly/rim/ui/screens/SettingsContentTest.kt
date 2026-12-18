package dev.blly.rim.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.blly.rim.data.EdgeSettings
import dev.blly.rim.ui.theme.EdgeVolTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Characterization tests for the stateless settings content: they lock the
 * current texts and callback wiring so the Screen/Content/component split
 * cannot silently change behavior.
 */
@RunWith(RobolectricTestRunner::class)
class SettingsContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun showsInactiveStatusAndPermissionRequestUsesCallback() {
        var grantRequested = false
        composeRule.setContent {
            EdgeVolTheme {
                SettingsContent(
                    settings = EdgeSettings(),
                    hasOverlayPermission = false,
                    onRequestOverlayPermission = { grantRequested = true },
                    onToggleEnabled = {},
                    onSelectEdgeSide = {},
                    onSelectHandleStyle = {},
                    onSelectPanelStyle = {},
                    onVerticalPositionChange = {},
                    onHandleHeightChange = {},
                    onHandleWidthChange = {},
                    onHandleOpacityChange = {},
                    onDragSensitivityChange = {},
                    onAutoDismissChange = {},
                    onHapticsChange = {},
                    onAutoHideLandscapeChange = {},
                    onStartOnBootChange = {},
                    onOpenNotificationChannelSettings = {},
                )
            }
        }

        composeRule.onNodeWithText("rim").assertIsDisplayed()
        composeRule.onNodeWithText("Inactive").assertExists()
        composeRule.onNodeWithText("Display Over Other Apps").assertExists()
        composeRule.onNodeWithText("Not granted").assertExists()
        composeRule.onNodeWithText("Enable Edge Volume").assertExists()
        composeRule.onNodeWithText("Grant").performClick()
        assertTrue(grantRequested)
    }
}
