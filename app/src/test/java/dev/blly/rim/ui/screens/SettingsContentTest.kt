package dev.blly.rim.ui.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import dev.blly.rim.data.EdgeSettings
import dev.blly.rim.data.EdgeSide
import dev.blly.rim.data.HandleStyle
import dev.blly.rim.data.PanelStyle
import dev.blly.rim.ui.theme.EdgeVolTheme
import org.junit.Assert.assertEquals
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

    private class Captures {
        var grantRequested = false
        var enabled: Boolean? = null
        var panelEnabled: Boolean? = null
        var edgeSide: EdgeSide? = null
        var handleStyle: HandleStyle? = null
        var panelStyle: PanelStyle? = null
        var handleHeightDp: Int? = null
        var handleOpacity: Float? = null
        var autoDismissMs: Long? = null
        var haptics: Boolean? = null
        var autoHideLandscape: Boolean? = null
        var startOnBoot: Boolean? = null
        var notificationSettingsOpened = false
    }

    private fun setContent(
        settings: EdgeSettings,
        hasOverlayPermission: Boolean,
        captures: Captures,
    ) {
        composeRule.setContent {
            EdgeVolTheme {
                SettingsContent(
                    settings = settings,
                    hasOverlayPermission = hasOverlayPermission,
                    onRequestOverlayPermission = { captures.grantRequested = true },
                    onToggleEnabled = { captures.enabled = it },
                    onPanelEnabledChange = { captures.panelEnabled = it },
                    onSelectEdgeSide = { captures.edgeSide = it },
                    onSelectHandleStyle = { captures.handleStyle = it },
                    onSelectPanelStyle = { captures.panelStyle = it },
                    onVerticalPositionChange = {},
                    onHandleHeightChange = { captures.handleHeightDp = it },
                    onHandleWidthChange = {},
                    onHandleOpacityChange = { captures.handleOpacity = it },
                    onDragSensitivityChange = {},
                    onAutoDismissChange = { captures.autoDismissMs = it },
                    onHapticsChange = { captures.haptics = it },
                    onAutoHideLandscapeChange = { captures.autoHideLandscape = it },
                    onStartOnBootChange = { captures.startOnBoot = it },
                    onOpenNotificationChannelSettings = { captures.notificationSettingsOpened = true },
                )
            }
        }
    }

    @Test
    fun showsInactiveStatusAndPermissionRequestUsesCallback() {
        val captures = Captures()
        setContent(EdgeSettings(), hasOverlayPermission = false, captures)

        composeRule.onNodeWithText("rim").assertIsDisplayed()
        composeRule.onNodeWithText("Inactive").assertExists()
        composeRule.onNodeWithText("Display Over Other Apps").assertExists()
        composeRule.onNodeWithText("Not granted").assertExists()
        composeRule.onNodeWithText("Enable Edge Volume").assertExists()
        composeRule.onNodeWithText("Grant").performClick()
        assertTrue(captures.grantRequested)
    }

    @Test
    fun grantedAndEnabled_showsActiveGrantedAndNoErrorOrGrantButton() {
        val captures = Captures()
        setContent(EdgeSettings(enabled = true), hasOverlayPermission = true, captures)

        composeRule.onNodeWithText("Active").assertExists()
        composeRule.onNodeWithText("Granted").assertExists()
        composeRule.onNodeWithText("Grant").assertDoesNotExist()
        composeRule.onNodeWithText(
            "Display Over Other Apps must be granted before the edge handle can run.",
        ).assertDoesNotExist()
    }

    @Test
    fun controls_forwardCallbacksWithValueMapping() {
        val captures = Captures()
        setContent(EdgeSettings(), hasOverlayPermission = true, captures)
        val scrollable = composeRule.onNode(hasScrollAction())

        // The only toggleable nodes are the 5 switches, in composition
        // order: Enable, Floating Volume Panel, Haptics, Auto-Hide, Start-on-Boot.
        // (Segmented buttons are selectable, not toggleable.)
        scrollable.performScrollToNode(hasText("Enable Edge Volume"))
        composeRule.onAllNodes(isToggleable())[0].performClick()
        assertEquals(true, captures.enabled)

        scrollable.performScrollToNode(hasText("Floating Volume Panel"))
        composeRule.onNodeWithText("Show the panel when tapping the edge handle").assertExists()
        composeRule.onAllNodes(isToggleable())[1].performClick()
        assertEquals(false, captures.panelEnabled)

        scrollable.performScrollToNode(hasText("Haptic Feedback"))
        composeRule.onAllNodes(isToggleable())[2].performClick()
        assertEquals(false, captures.haptics)

        scrollable.performScrollToNode(hasText("Auto-Hide in Landscape"))
        composeRule.onAllNodes(isToggleable())[3].performClick()
        assertEquals(false, captures.autoHideLandscape)

        scrollable.performScrollToNode(hasText("Start on Boot"))
        composeRule.onAllNodes(isToggleable())[4].performClick()
        assertEquals(true, captures.startOnBoot)

        // Click via the OnClick semantics action of the merged label node
        // (the button/chip itself): a touch click after scrolling can land
        // outside the window when the row sits at the viewport edge.
        scrollable.performScrollToNode(hasText("Both"))
        composeRule.onNodeWithText("Both")
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(EdgeSide.BOTH, captures.edgeSide)

        scrollable.performScrollToNode(hasText("Ghost"))
        composeRule.onNodeWithText("Ghost")
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(HandleStyle.GHOST, captures.handleStyle)

        scrollable.performScrollToNode(hasText("Liquid Glass"))
        composeRule.onNodeWithText("Liquid Glass")
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(PanelStyle.LIQUID_GLASS, captures.panelStyle)

        scrollable.performScrollToNode(hasText("Status Bar Notification"))
        composeRule.onNodeWithText("Hide / Manage")
            .performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(captures.notificationSettingsOpened)

        // Sliders in composition order: VerticalPosition, Height, Width,
        // Opacity, DragSensitivity, AutoDismiss.
        // SetProgress takes an absolute value within each slider's range.
        val sliders = composeRule.onAllNodes(IsSlider)
        sliders[1].performSemanticsAction(SemanticsActions.SetProgress) { it(110f) }
        assertEquals(110, captures.handleHeightDp)

        sliders[3].performSemanticsAction(SemanticsActions.SetProgress) { it(0.25f) }
        assertEquals(0.25f, captures.handleOpacity!!, 0.001f)

        // 3000 ms is one of the slider's 500 ms steps; the inverse mapping
        // must snap back to whole 500 ms increments.
        sliders[5].performSemanticsAction(SemanticsActions.SetProgress) { it(3000f) }
        assertEquals(3000L, captures.autoDismissMs)
    }

    @Test
    fun floatingVolumePanelSwitch_reflectsPersistedState() {
        setContent(EdgeSettings(panelEnabled = false), hasOverlayPermission = true, Captures())

        composeRule.onNodeWithText("Floating Volume Panel").assertExists()
        composeRule.onAllNodes(isToggleable())[1].assertIsOff()
    }

    private companion object {
        val IsSlider = SemanticsMatcher("slider with SetProgress action") { node ->
            node.config.contains(SemanticsActions.SetProgress)
        }
    }
}
