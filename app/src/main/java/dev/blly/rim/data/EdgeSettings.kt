package dev.blly.rim.data

/**
 * Immutable snapshot of every user-tunable EdgeVol setting.
 *
 * Defaults and bounds mirror `docs/design.md` §5. [clamped] is the single guard
 * that keeps persisted or UI-supplied values inside their documented ranges.
 */
data class EdgeSettings(
    val enabled: Boolean = DEFAULT_ENABLED,
    val edgeSide: EdgeSide = DEFAULT_EDGE_SIDE,
    val handleStyle: HandleStyle = DEFAULT_HANDLE_STYLE,
    val panelStyle: PanelStyle = DEFAULT_PANEL_STYLE,
    val verticalPositionPercent: Float = DEFAULT_VERTICAL_POSITION_PERCENT,
    val handleHeightDp: Int = DEFAULT_HANDLE_HEIGHT_DP,
    val handleWidthDp: Int = DEFAULT_HANDLE_WIDTH_DP,
    val handleOpacity: Float = DEFAULT_HANDLE_OPACITY,
    val dragSensitivityDpPerStep: Int = DEFAULT_DRAG_SENSITIVITY_DP_PER_STEP,
    val hapticsEnabled: Boolean = DEFAULT_HAPTICS_ENABLED,
    val panelEnabled: Boolean = DEFAULT_PANEL_ENABLED,
    val autoDismissMs: Long = DEFAULT_AUTO_DISMISS_MS,
    val autoHideInLandscape: Boolean = DEFAULT_AUTO_HIDE_IN_LANDSCAPE,
    val startOnBoot: Boolean = DEFAULT_START_ON_BOOT,
) {

    /** Returns a copy with every numeric field coerced into its documented range. */
    fun clamped(): EdgeSettings = copy(
        verticalPositionPercent = verticalPositionPercent.coerceIn(
            VERTICAL_POSITION_PERCENT_MIN,
            VERTICAL_POSITION_PERCENT_MAX,
        ),
        handleHeightDp = handleHeightDp.coerceIn(HANDLE_HEIGHT_DP_MIN, HANDLE_HEIGHT_DP_MAX),
        handleWidthDp = handleWidthDp.coerceIn(HANDLE_WIDTH_DP_MIN, HANDLE_WIDTH_DP_MAX),
        handleOpacity = handleOpacity.coerceIn(HANDLE_OPACITY_MIN, HANDLE_OPACITY_MAX),
        dragSensitivityDpPerStep = dragSensitivityDpPerStep.coerceIn(
            DRAG_SENSITIVITY_DP_PER_STEP_MIN,
            DRAG_SENSITIVITY_DP_PER_STEP_MAX,
        ),
        autoDismissMs = autoDismissMs.coerceIn(AUTO_DISMISS_MS_MIN, AUTO_DISMISS_MS_MAX),
    )

    companion object {
        const val VERTICAL_POSITION_PERCENT_MIN = 0.15f
        const val VERTICAL_POSITION_PERCENT_MAX = 0.80f
        const val HANDLE_HEIGHT_DP_MIN = 60
        const val HANDLE_HEIGHT_DP_MAX = 160
        const val HANDLE_WIDTH_DP_MIN = 12
        const val HANDLE_WIDTH_DP_MAX = 28
        const val HANDLE_OPACITY_MIN = 0.0f
        const val HANDLE_OPACITY_MAX = 1.0f
        const val DRAG_SENSITIVITY_DP_PER_STEP_MIN = 8
        const val DRAG_SENSITIVITY_DP_PER_STEP_MAX = 32
        const val AUTO_DISMISS_MS_MIN = 1500L
        const val AUTO_DISMISS_MS_MAX = 5000L

        const val DEFAULT_ENABLED = false
        val DEFAULT_EDGE_SIDE = EdgeSide.RIGHT
        val DEFAULT_HANDLE_STYLE = HandleStyle.PILL
        val DEFAULT_PANEL_STYLE = PanelStyle.SOLID
        const val DEFAULT_VERTICAL_POSITION_PERCENT = 0.45f
        const val DEFAULT_HANDLE_HEIGHT_DP = 96
        const val DEFAULT_HANDLE_WIDTH_DP = 18
        const val DEFAULT_HANDLE_OPACITY = 0.20f
        const val DEFAULT_DRAG_SENSITIVITY_DP_PER_STEP = 16
        const val DEFAULT_HAPTICS_ENABLED = true
        const val DEFAULT_PANEL_ENABLED = true
        const val DEFAULT_AUTO_DISMISS_MS = 2500L
        const val DEFAULT_AUTO_HIDE_IN_LANDSCAPE = true
        const val DEFAULT_START_ON_BOOT = false
    }
}
