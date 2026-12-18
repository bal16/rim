package dev.blly.rim.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.blly.rim.data.EdgeSettings
import dev.blly.rim.data.EdgeSide
import dev.blly.rim.data.HandleStyle
import dev.blly.rim.data.PanelStyle
import dev.blly.rim.ui.theme.EdgeVolTheme
import kotlin.math.roundToInt

/**
 * Scrollable settings and onboarding UI.
 *
 * Stateless on purpose: every interaction is forwarded to a callback so the
 * screen can be previewed and tested without DataStore or Android services.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: EdgeSettings,
    hasOverlayPermission: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectEdgeSide: (EdgeSide) -> Unit,
    onSelectHandleStyle: (HandleStyle) -> Unit,
    onSelectPanelStyle: (PanelStyle) -> Unit,
    onVerticalPositionChange: (Float) -> Unit,
    onHandleHeightChange: (Int) -> Unit,
    onHandleWidthChange: (Int) -> Unit,
    onHandleOpacityChange: (Float) -> Unit,
    onDragSensitivityChange: (Int) -> Unit,
    onAutoDismissChange: (Long) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onAutoHideLandscapeChange: (Boolean) -> Unit,
    onStartOnBootChange: (Boolean) -> Unit,
    onOpenNotificationChannelSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val isEffectivelyActive = settings.enabled && hasOverlayPermission
            SettingsHeader(active = isEffectivelyActive)

            SectionCard(title = "Permissions & Quick Guide") {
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

            SectionCard(title = "Edge Volume") {
                SwitchRow(
                    title = "Enable Edge Volume",
                    checked = isEffectivelyActive,
                    onCheckedChange = onToggleEnabled,
                    enabled = hasOverlayPermission,
                )
                if (!hasOverlayPermission) {
                    Text(
                        text = "Display Over Other Apps must be granted before the edge handle can run.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            SectionCard(title = "Handle Customization") {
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

            SectionCard(title = "Behavior") {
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
    }
}

@Composable
private fun SettingsHeader(active: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Rim pill brand mark: the edge handle reduced to one shape (docs/branding/).
            Box(
                modifier = Modifier
                    .size(width = 10.dp, height = 30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
            Text(text = "rim", style = MaterialTheme.typography.headlineMedium)
            StatusBadge(active = active)
        }
        Text(
            text = "Offline • No Accessibility • Banking-safe",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatusBadge(active: Boolean) {
    Surface(
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        contentColor = if (active) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = if (active) "Active" else "Inactive",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    onRequest: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = if (granted) "Granted" else "Not granted",
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        }
        if (!granted) {
            Button(onClick = onRequest) {
                Text("Grant")
            }
        }
    }
}

@Composable
private fun GuideLine(text: String) {
    Text(
        text = "• $text",
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EdgeSideSelector(
    selected: EdgeSide,
    onSelect: (EdgeSide) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = "Edge Side", style = MaterialTheme.typography.bodyLarge)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            EdgeSide.entries.forEachIndexed { index, side ->
                SegmentedButton(
                    selected = selected == side,
                    onClick = { onSelect(side) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = EdgeSide.entries.size,
                    ),
                    icon = {},
                ) {
                    Text(side.label())
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HandleStyleSelector(
    selected: HandleStyle,
    onSelect: (HandleStyle) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = "Handle Style", style = MaterialTheme.typography.bodyLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HandleStyle.entries.forEach { style ->
                FilterChip(
                    selected = selected == style,
                    onClick = { onSelect(style) },
                    label = { Text(style.label()) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PanelStyleSelector(
    selected: PanelStyle,
    onSelect: (PanelStyle) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = "Floating Panel Style", style = MaterialTheme.typography.bodyLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PanelStyle.entries.forEach { style ->
                FilterChip(
                    selected = selected == style,
                    onClick = { onSelect(style) },
                    label = { Text(style.label()) },
                )
            }
        }
    }
}

@Composable
private fun NotificationChannelRow(onOpenNotificationChannelSettings: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Status Bar Notification",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = onOpenNotificationChannelSettings) {
                Text("Hide / Manage")
            }
        }
        Text(
            text = "Keep the status bar clean — turning off the notification channel will not stop Rim.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    supportingText: String? = null,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
        )
        if (supportingText != null) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun EdgeSide.label(): String = when (this) {
    EdgeSide.LEFT -> "Left"
    EdgeSide.RIGHT -> "Right"
    EdgeSide.BOTH -> "Both"
}

private fun HandleStyle.label(): String = when (this) {
    HandleStyle.PILL -> "Pill"
    HandleStyle.THIN_LINE -> "Thin Line"
    HandleStyle.EDGE_TAB -> "Edge Tab"
    HandleStyle.GHOST -> "Ghost"
}

private fun PanelStyle.label(): String = when (this) {
    PanelStyle.SOLID -> "Solid"
    PanelStyle.LIQUID_GLASS -> "Liquid Glass"
    PanelStyle.TRANSPARENT -> "Transparent"
    PanelStyle.AMOLED_DARK -> "AMOLED Dark"
    PanelStyle.TINTED -> "Tinted"
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    EdgeVolTheme {
        SettingsScreen(
            settings = EdgeSettings(),
            hasOverlayPermission = true,
            onRequestOverlayPermission = {},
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
