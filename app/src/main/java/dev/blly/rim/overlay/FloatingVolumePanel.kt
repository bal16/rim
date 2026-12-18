package dev.blly.rim.overlay

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.blly.rim.audio.AudioStreamType
import dev.blly.rim.audio.StreamVolumeState
import dev.blly.rim.data.PanelStyle
import dev.blly.rim.ui.theme.EdgeVolTheme

/**
 * On-demand volume panel hosted by the overlay service's ComposeView.
 *
 * Sliders are drawn and handled manually instead of using Material's Slider:
 * a Canvas with pointerInput keeps the vertical hit area and value mapping
 * stable across rotation, where a horizontal Slider would need a rotation
 * hack and an extra layout pass.
 */
@Composable
fun FloatingVolumePanel(
    streams: Map<AudioStreamType, StreamVolumeState>,
    onVolumeChange: (AudioStreamType, Int) -> Unit,
    onToggleMute: (AudioStreamType) -> Unit,
    onUserInteraction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    panelStyle: PanelStyle = PanelStyle.SOLID,
    crossWindowBlurEnabled: Boolean = false,
) {
    EdgeVolTheme {
        var expanded by remember { mutableStateOf(false) }
        val mediaState = streams[AudioStreamType.MEDIA] ?: return@EdgeVolTheme
        val appearance = panelStyle.appearance(crossWindowBlurEnabled)
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(28.dp),
            color = appearance.containerColor,
            contentColor = appearance.contentColor,
            tonalElevation = appearance.tonalElevation,
            shadowElevation = appearance.shadowElevation,
            border = appearance.border,
        ) {
            if (expanded) {
                ExpandedVolumePanel(
                    streams = streams,
                    onVolumeChange = onVolumeChange,
                    onUserInteraction = onUserInteraction,
                    onCollapse = { expanded = false },
                    onDismiss = onDismiss,
                )
            } else {
                CompactVolumePanel(
                    mediaState = mediaState,
                    onVolumeChange = onVolumeChange,
                    onToggleMute = onToggleMute,
                    onUserInteraction = onUserInteraction,
                    onExpand = { expanded = true },
                )
            }
        }
    }
}
