package dev.blly.rim.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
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
    onOpenSettings: () -> Unit = {},
) {
    EdgeVolTheme {
        var expanded by remember { mutableStateOf(false) }
        val mediaState = streams[AudioStreamType.MEDIA] ?: return@EdgeVolTheme
        val appearance = panelStyle.appearance()
        val shape = RoundedCornerShape(28.dp)
        val rimBrush = appearance.rimBrush
        val sheenBrush = appearance.sheenBrush
        val noiseBrush = appearance.noiseBrush
        Surface(
            modifier = if (rimBrush != null) modifier.border(1.dp, rimBrush, shape) else modifier,
            shape = shape,
            color = appearance.containerColor,
            contentColor = appearance.contentColor,
            tonalElevation = appearance.tonalElevation,
            shadowElevation = appearance.shadowElevation,
            border = appearance.border,
        ) {
            // The sheen sits between the fill and the content, so the sliders
            // stay legible while the surface still catches light at the top.
            Box(
                modifier = Modifier
                    .then(if (sheenBrush != null) Modifier.background(sheenBrush) else Modifier)
                    .then(if (noiseBrush != null) Modifier.background(noiseBrush) else Modifier),
            ) {
                if (expanded) {
                    ExpandedVolumePanel(
                        streams = streams,
                        onVolumeChange = onVolumeChange,
                        onUserInteraction = onUserInteraction,
                        onCollapse = { expanded = false },
                        onDismiss = onDismiss,
                        onOpenSettings = onOpenSettings,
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
}
