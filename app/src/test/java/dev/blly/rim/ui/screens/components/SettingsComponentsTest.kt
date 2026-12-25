package dev.blly.rim.ui.screens.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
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
 * Direct tests for the stateless settings components: each one is rendered
 * with plain parameters and its callbacks are verified, no Screen needed.
 */
@RunWith(RobolectricTestRunner::class)
class SettingsComponentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(content: @Composable () -> Unit) {
        composeRule.setContent { EdgeVolTheme(content = content) }
    }

    @Test
    fun permissionRow_grantedShowsGrantedAndNoGrantButton() {
        setContent {
            PermissionRow(title = "Display Over Other Apps", granted = true, onRequest = {})
        }
        composeRule.onNodeWithText("Granted").assertExists()
        composeRule.onNodeWithText("Grant").assertDoesNotExist()
    }

    @Test
    fun permissionRow_notGrantedGrantUsesCallback() {
        var requested = false
        setContent {
            PermissionRow(
                title = "Display Over Other Apps",
                granted = false,
                onRequest = { requested = true },
            )
        }
        composeRule.onNodeWithText("Grant").performClick()
        assertTrue(requested)
    }

    @Test
    fun switchRow_clickFlipsValue() {
        var changedTo: Boolean? = null
        setContent {
            SwitchRow(title = "Haptic Feedback", checked = false, onCheckedChange = { changedTo = it })
        }
        composeRule.onNode(isToggleable()).assertExists().performClick()
        assertEquals(true, changedTo)
    }

    @Test
    fun switchRow_disabledIsNotEnabled() {
        setContent {
            SwitchRow(
                title = "Enable Edge Volume",
                checked = false,
                onCheckedChange = {},
                enabled = false,
            )
        }
        composeRule.onNode(isToggleable()).assertIsNotEnabled()
    }

    @Test
    fun switchRow_checkedStateIsExposed() {
        setContent {
            SwitchRow(title = "Start on Boot", checked = true, onCheckedChange = {})
        }
        composeRule.onNode(isToggleable()).assertIsOn()
    }

    @Test
    fun edgeSideSelector_clickUsesCallback() {
        var selected: EdgeSide? = null
        setContent {
            EdgeSideSelector(selected = EdgeSide.RIGHT, onSelect = { selected = it })
        }
        composeRule.onNodeWithText("Left").performClick()
        assertEquals(EdgeSide.LEFT, selected)
    }

    @Test
    fun handleStyleSelector_clickUsesCallback() {
        var selected: HandleStyle? = null
        setContent {
            HandleStyleSelector(selected = HandleStyle.PILL, onSelect = { selected = it })
        }
        composeRule.onNodeWithText("Ghost").performClick()
        assertEquals(HandleStyle.GHOST, selected)
    }

    @Test
    fun panelStyleSelector_clickUsesCallback() {
        var selected: PanelStyle? = null
        setContent {
            PanelStyleSelector(selected = PanelStyle.SOLID, onSelect = { selected = it })
        }
        composeRule.onNodeWithText("Liquid Glass").performClick()
        assertEquals(PanelStyle.LIQUID_GLASS, selected)
    }

    @Test
    fun labeledSlider_showsTextsAndDragUsesCallback() {
        val values = mutableListOf<Float>()
        setContent {
            LabeledSlider(
                label = "Handle Height",
                valueText = "96 dp",
                value = 96f,
                onValueChange = { values += it },
                valueRange = 60f..160f,
                modifier = Modifier.testTag("labeled-slider").fillMaxWidth(),
                supportingText = "Stays under Android's 200dp Back-gesture limit",
            )
        }
        composeRule.onNodeWithText("Handle Height").assertExists()
        composeRule.onNodeWithText("96 dp").assertExists()
        composeRule.onNodeWithText("Stays under Android's 200dp Back-gesture limit").assertExists()

        val bounds = composeRule.onNodeWithTag("labeled-slider").fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag("labeled-slider").performTouchInput {
            swipe(
                start = Offset(bounds.width * 0.2f, bounds.height * 0.55f),
                end = Offset(bounds.width * 0.8f, bounds.height * 0.55f),
            )
        }
        assertTrue(values.isNotEmpty())
        assertTrue("expected drag to increase value beyond 96, was $values", values.last() > 96f)
    }

    @Test
    fun overlayPermissionDialog_explainsPermissionAndRoutesButtons() {
        var confirmed = false
        var dismissed = false
        setContent {
            OverlayPermissionDialog(
                onConfirm = { confirmed = true },
                onDismiss = { dismissed = true },
            )
        }
        composeRule.onNodeWithText("Display Over Other Apps").assertExists()
        composeRule.onNodeWithText(
            "Rim needs this permission to draw the edge volume handle and floating panel over other apps. " +
                "In the next screen, you may need to scroll the \"Display over other apps\" list to find \"Rim\".",
        ).assertExists()

        composeRule.onNodeWithText("Cancel").performClick()
        assertTrue(dismissed)
        assertEquals(false, confirmed)

        composeRule.onNodeWithText("Open Settings").performClick()
        assertTrue(confirmed)
    }

    @Test
    fun notificationChannelRow_clickUsesCallback() {
        var requested = false
        setContent {
            NotificationChannelRow(onOpenNotificationChannelSettings = { requested = true })
        }
        composeRule.onNodeWithText("Hide / Manage").performClick()
        assertTrue(requested)
    }

    @Test
    fun headerAndBadge_showActiveState() {
        setContent { SettingsHeader(active = true) }
        composeRule.onNodeWithText("rim").assertExists()
        composeRule.onNodeWithText("Active").assertExists()
    }

    @Test
    fun sectionCard_showsTitleAndSlotContent_andGuideLinePrefixesBullet() {
        setContent {
            SectionCard(title = "Permissions & Quick Guide") {
                GuideLine("Tap the handle to open the floating panel.")
            }
        }
        composeRule.onNodeWithText("Permissions & Quick Guide").assertExists()
        composeRule.onNodeWithText("• Tap the handle to open the floating panel.").assertExists()
    }
}
