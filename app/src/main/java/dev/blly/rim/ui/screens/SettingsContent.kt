package dev.blly.rim.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.blly.rim.data.EdgeSettings
import dev.blly.rim.data.EdgeSide
import dev.blly.rim.data.HandleStyle
import dev.blly.rim.data.PanelStyle
import dev.blly.rim.ui.screens.components.BehaviorSection
import dev.blly.rim.ui.screens.components.EdgeVolumeSection
import dev.blly.rim.ui.screens.components.HandleCustomizationSection
import dev.blly.rim.ui.screens.components.PermissionSection
import dev.blly.rim.ui.screens.components.SettingsHeader
import dev.blly.rim.ui.theme.EdgeVolTheme

/**
 * Stateless settings content: every interaction is forwarded to a callback so
 * the content can be previewed and tested without DataStore or Android
 * services. [SettingsScreen] is the stateful entry point that wires these.
 */
@Composable
fun SettingsContent(
    settings: EdgeSettings,
    hasOverlayPermission: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onPanelEnabledChange: (Boolean) -> Unit,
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
            PermissionSection(
                hasOverlayPermission = hasOverlayPermission,
                onRequestOverlayPermission = onRequestOverlayPermission,
            )
            EdgeVolumeSection(
                isEffectivelyActive = isEffectivelyActive,
                hasOverlayPermission = hasOverlayPermission,
                panelEnabled = settings.panelEnabled,
                onToggleEnabled = onToggleEnabled,
                onPanelEnabledChange = onPanelEnabledChange,
            )
            HandleCustomizationSection(
                settings = settings,
                onSelectEdgeSide = onSelectEdgeSide,
                onSelectHandleStyle = onSelectHandleStyle,
                onSelectPanelStyle = onSelectPanelStyle,
                onVerticalPositionChange = onVerticalPositionChange,
                onHandleHeightChange = onHandleHeightChange,
                onHandleWidthChange = onHandleWidthChange,
                onHandleOpacityChange = onHandleOpacityChange,
            )
            BehaviorSection(
                settings = settings,
                onDragSensitivityChange = onDragSensitivityChange,
                onAutoDismissChange = onAutoDismissChange,
                onHapticsChange = onHapticsChange,
                onAutoHideLandscapeChange = onAutoHideLandscapeChange,
                onStartOnBootChange = onStartOnBootChange,
                onOpenNotificationChannelSettings = onOpenNotificationChannelSettings,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsContentPreview() {
    EdgeVolTheme {
        SettingsContent(
            settings = EdgeSettings(),
            hasOverlayPermission = true,
            onRequestOverlayPermission = {},
            onToggleEnabled = {},
            onPanelEnabledChange = {},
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
