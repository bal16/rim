package dev.blly.rim.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeSettingsTest {

    @Test
    fun defaults_matchDesignSpec() {
        val settings = EdgeSettings()

        assertEquals(false, settings.enabled)
        assertEquals(EdgeSide.RIGHT, settings.edgeSide)
        assertEquals(HandleStyle.PILL, settings.handleStyle)
        assertEquals(PanelStyle.SOLID, settings.panelStyle)
        assertEquals(0.45f, settings.verticalPositionPercent, 0.0001f)
        assertEquals(96, settings.handleHeightDp)
        assertEquals(18, settings.handleWidthDp)
        assertEquals(0.20f, settings.handleOpacity, 0.0001f)
        assertEquals(16, settings.dragSensitivityDpPerStep)
        assertEquals(true, settings.hapticsEnabled)
        assertEquals(true, settings.panelEnabled)
        assertEquals(2500L, settings.autoDismissMs)
        assertEquals(true, settings.autoHideInLandscape)
        assertEquals(false, settings.startOnBoot)
    }

    @Test
    fun clamped_coercesOutOfRangeValuesToBounds() {
        val clamped = EdgeSettings(
            verticalPositionPercent = 0.99f,
            handleHeightDp = 999,
            handleWidthDp = 0,
            handleOpacity = -0.5f,
            dragSensitivityDpPerStep = 99,
            autoDismissMs = 1L,
        ).clamped()

        assertEquals(
            EdgeSettings.VERTICAL_POSITION_PERCENT_MAX,
            clamped.verticalPositionPercent,
            0.0001f,
        )
        assertEquals(EdgeSettings.HANDLE_HEIGHT_DP_MAX, clamped.handleHeightDp)
        assertEquals(EdgeSettings.HANDLE_WIDTH_DP_MIN, clamped.handleWidthDp)
        assertEquals(EdgeSettings.HANDLE_OPACITY_MIN, clamped.handleOpacity, 0.0001f)
        assertEquals(EdgeSettings.DRAG_SENSITIVITY_DP_PER_STEP_MAX, clamped.dragSensitivityDpPerStep)
        assertEquals(EdgeSettings.AUTO_DISMISS_MS_MIN, clamped.autoDismissMs)
    }

    @Test
    fun clamped_keepsInRangeValuesUntouched() {
        val settings = EdgeSettings(
            enabled = true,
            edgeSide = EdgeSide.BOTH,
            handleStyle = HandleStyle.GHOST,
            verticalPositionPercent = 0.5f,
            handleHeightDp = 120,
            handleWidthDp = 20,
            handleOpacity = 0.4f,
            dragSensitivityDpPerStep = 24,
            hapticsEnabled = false,
            panelEnabled = false,
            autoDismissMs = 3000L,
            autoHideInLandscape = false,
            startOnBoot = true,
        )

        assertEquals(settings, settings.clamped())
    }

    @Test
    fun clamped_allowsFullOpacityUpToOne() {
        assertEquals(1.0f, EdgeSettings.HANDLE_OPACITY_MAX, 0.0001f)
        assertEquals(1.0f, EdgeSettings(handleOpacity = 1.0f).clamped().handleOpacity, 0.0001f)
        assertEquals(1.0f, EdgeSettings(handleOpacity = 1.5f).clamped().handleOpacity, 0.0001f)
    }

    @Test
    fun handleHeightBounds_stayUnderSystemGestureExclusionCap() {
        assertTrue(EdgeSettings.HANDLE_HEIGHT_DP_MAX < 200)
    }

    @Test
    fun edgeSideFromName_parsesKnownNamesAndFallsBackToRight() {
        assertEquals(EdgeSide.RIGHT, EdgeSide.fromName("RIGHT"))
        assertEquals(EdgeSide.LEFT, EdgeSide.fromName("left"))
        assertEquals(EdgeSide.BOTH, EdgeSide.fromName("BOTH"))
        assertEquals(EdgeSide.RIGHT, EdgeSide.fromName(null))
        assertEquals(EdgeSide.RIGHT, EdgeSide.fromName("UNKNOWN"))
    }

    @Test
    fun handleStyleFromName_parsesKnownNamesAndFallsBackToPill() {
        assertEquals(HandleStyle.PILL, HandleStyle.fromName("PILL"))
        assertEquals(HandleStyle.THIN_LINE, HandleStyle.fromName("thin_line"))
        assertEquals(HandleStyle.EDGE_TAB, HandleStyle.fromName("EDGE_TAB"))
        assertEquals(HandleStyle.GHOST, HandleStyle.fromName("GHOST"))
        assertEquals(HandleStyle.PILL, HandleStyle.fromName(null))
        assertEquals(HandleStyle.PILL, HandleStyle.fromName("UNKNOWN"))
    }

    @Test
    fun panelStyleFromName_parsesKnownNamesAndFallsBackToSolid() {
        assertEquals(PanelStyle.SOLID, PanelStyle.fromName("SOLID"))
        assertEquals(PanelStyle.LIQUID_GLASS, PanelStyle.fromName("liquid_glass"))
        assertEquals(PanelStyle.TRANSPARENT, PanelStyle.fromName("TRANSPARENT"))
        assertEquals(PanelStyle.AMOLED_DARK, PanelStyle.fromName("AMOLED_DARK"))
        assertEquals(PanelStyle.TINTED, PanelStyle.fromName("TINTED"))
        assertEquals(PanelStyle.SOLID, PanelStyle.fromName(null))
        assertEquals(PanelStyle.SOLID, PanelStyle.fromName("UNKNOWN"))
    }
}
