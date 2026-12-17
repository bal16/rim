package com.vol.edge.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeSettingsTest {

    @Test
    fun defaults_matchDesignSpec() {
        val settings = EdgeSettings()

        assertEquals(false, settings.enabled)
        assertEquals(EdgeSide.RIGHT, settings.edgeSide)
        assertEquals(0.45f, settings.verticalPositionPercent, 0.0001f)
        assertEquals(96, settings.handleHeightDp)
        assertEquals(18, settings.handleWidthDp)
        assertEquals(0.20f, settings.handleOpacity, 0.0001f)
        assertEquals(16, settings.dragSensitivityDpPerStep)
        assertEquals(true, settings.hapticsEnabled)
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
            verticalPositionPercent = 0.5f,
            handleHeightDp = 120,
            handleWidthDp = 20,
            handleOpacity = 0.4f,
            dragSensitivityDpPerStep = 24,
            hapticsEnabled = false,
            autoDismissMs = 3000L,
            autoHideInLandscape = false,
            startOnBoot = true,
        )

        assertEquals(settings, settings.clamped())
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
}
