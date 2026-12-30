package dev.blly.rim.ui.screens.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.blly.rim.data.EdgeSettings
import dev.blly.rim.data.EdgeSide
import dev.blly.rim.data.HandleStyle
import dev.blly.rim.data.PanelStyle
import kotlin.math.roundToInt

@Composable
internal fun PermissionSection(
    hasOverlayPermission: Boolean,
    onRequestOverlayPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionCard(
        title = "Permissions & Quick Guide",
        modifier = modifier,
    ) {
        PermissionRow(
            title = "Display Over Other Apps",
            granted = hasOverlayPermission,
            onRequest = onRequestOverlayPermission,
        )
        HorizontalDivider()
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            GuideLine("Drag vertically on the edge handle to adjust Media volume.")
            GuideLine("Tap the handle to open the floating panel.")
            GuideLine("Long-press the handle to move it up, down, or across edges.")
        }
    }
}

@Composable
internal fun EdgeVolumeSection(
    isEffectivelyActive: Boolean,
    hasOverlayPermission: Boolean,
    panelEnabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onPanelEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionCard(
        title = "Edge Volume",
        modifier = modifier,
    ) {
        SwitchRow(
            title = "Enable Edge Volume",
            checked = isEffectivelyActive,
            onCheckedChange = onToggleEnabled,
            enabled = hasOverlayPermission,
        )
        SwitchRow(
            title = "Floating Volume Panel",
            checked = panelEnabled,
            onCheckedChange = onPanelEnabledChange,
            supportingText = "Show the panel when tapping the edge handle",
        )
        if (!hasOverlayPermission) {
            Text(
                text = "Display Over Other Apps must be granted before the edge handle can run.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
internal fun HandleCustomizationSection(
    settings: EdgeSettings,
    onSelectEdgeSide: (EdgeSide) -> Unit,
    onSelectHandleStyle: (HandleStyle) -> Unit,
    onSelectPanelStyle: (PanelStyle) -> Unit,
    onVerticalPositionChange: (Float) -> Unit,
    onHandleHeightChange: (Int) -> Unit,
    onHandleWidthChange: (Int) -> Unit,
    onHandleOpacityChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionCard(
        title = "Handle Customization",
        modifier = modifier,
    ) {
        EdgeSideSelector(
            selected = settings.edgeSide,
            onSelect = onSelectEdgeSide,
        )
        HandleStyleSelector(
            selected = settings.handleStyle,
            onSelect = onSelectHandleStyle,
        )
        PanelStyleSelector(
            selected = settings.panelStyle,
            onSelect = onSelectPanelStyle,
        )
        LabeledSlider(
            label = "Vertical Position",
            valueText = "${(settings.verticalPositionPercent * 100).roundToInt()}%",
            value = settings.verticalPositionPercent,
            onValueChange = onVerticalPositionChange,
            valueRange = EdgeSettings.VERTICAL_POSITION_PERCENT_MIN..
                EdgeSettings.VERTICAL_POSITION_PERCENT_MAX,
        )
        LabeledSlider(
            label = "Handle Height",
            valueText = "${settings.handleHeightDp} dp",
            value = settings.handleHeightDp.toFloat(),
            onValueChange = { onHandleHeightChange(it.roundToInt()) },
            valueRange = EdgeSettings.HANDLE_HEIGHT_DP_MIN.toFloat()..
                EdgeSettings.HANDLE_HEIGHT_DP_MAX.toFloat(),
            supportingText = "Stays under Android's 200dp Back-gesture limit",
        )
        LabeledSlider(
            label = "Handle Width",
            valueText = "${settings.handleWidthDp} dp",
            value = settings.handleWidthDp.toFloat(),
            onValueChange = { onHandleWidthChange(it.roundToInt()) },
            valueRange = EdgeSettings.HANDLE_WIDTH_DP_MIN.toFloat()..
                EdgeSettings.HANDLE_WIDTH_DP_MAX.toFloat(),
        )
        LabeledSlider(
            label = "Handle Opacity",
            valueText = (settings.handleOpacity * 100).roundToInt().let { percent ->
                if (percent == 0) "0% (Hidden)" else "$percent%"
            },
            value = settings.handleOpacity,
            onValueChange = onHandleOpacityChange,
            valueRange = 0f..1f,
        )
    }
}

@Composable
internal fun BehaviorSection(
    settings: EdgeSettings,
    onDragSensitivityChange: (Int) -> Unit,
    onAutoDismissChange: (Long) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onAutoHideLandscapeChange: (Boolean) -> Unit,
    onStartOnBootChange: (Boolean) -> Unit,
    onOpenNotificationChannelSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionCard(
        title = "Behavior",
        modifier = modifier,
    ) {
        LabeledSlider(
            label = "Drag Sensitivity",
            valueText = "${settings.dragSensitivityDpPerStep} dp/step",
            value = settings.dragSensitivityDpPerStep.toFloat(),
            onValueChange = { onDragSensitivityChange(it.roundToInt()) },
            valueRange = EdgeSettings.DRAG_SENSITIVITY_DP_PER_STEP_MIN.toFloat()..
                EdgeSettings.DRAG_SENSITIVITY_DP_PER_STEP_MAX.toFloat(),
        )
        LabeledSlider(
            label = "Auto-Dismiss Timeout",
            valueText = "${settings.autoDismissMs / 1000f} s",
            value = settings.autoDismissMs.toFloat(),
            onValueChange = { onAutoDismissChange((it / 500f).roundToInt() * 500L) },
            valueRange = EdgeSettings.AUTO_DISMISS_MS_MIN.toFloat()..
                EdgeSettings.AUTO_DISMISS_MS_MAX.toFloat(),
            steps = 6, // 500 ms increments between 1.5 s and 5 s.
        )
        SwitchRow(
            title = "Haptic Feedback",
            checked = settings.hapticsEnabled,
            onCheckedChange = onHapticsChange,
        )
        SwitchRow(
            title = "Auto-Hide in Landscape",
            checked = settings.autoHideInLandscape,
            onCheckedChange = onAutoHideLandscapeChange,
        )
        SwitchRow(
            title = "Start on Boot",
            checked = settings.startOnBoot,
            onCheckedChange = onStartOnBootChange,
        )
        NotificationChannelRow(onOpenNotificationChannelSettings)
    }
}
