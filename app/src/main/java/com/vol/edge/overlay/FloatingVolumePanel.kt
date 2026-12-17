package com.vol.edge.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RingVolume
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vol.edge.audio.AudioStreamType
import com.vol.edge.audio.StreamVolumeState
import com.vol.edge.data.PanelStyle
import com.vol.edge.ui.theme.EdgeVolTheme
import kotlin.math.roundToInt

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
    panelStyle: PanelStyle = PanelStyle.SOLID,
    crossWindowBlurEnabled: Boolean = false,
) {
    EdgeVolTheme {
        var expanded by remember { mutableStateOf(false) }
        val mediaState = streams[AudioStreamType.MEDIA] ?: return@EdgeVolTheme
        val appearance = panelStyle.appearance(crossWindowBlurEnabled)
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = appearance.containerColor,
            contentColor = appearance.contentColor,
            tonalElevation = appearance.tonalElevation,
            shadowElevation = appearance.shadowElevation,
            border = appearance.border,
        ) {
            if (expanded) {
                ExpandedPanel(
                    streams = streams,
                    onVolumeChange = onVolumeChange,
                    onUserInteraction = onUserInteraction,
                    onCollapse = { expanded = false },
                    onDismiss = onDismiss,
                )
            } else {
                CompactPanel(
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

private data class PanelAppearance(
    val containerColor: Color,
    val contentColor: Color,
    val tonalElevation: Dp,
    val shadowElevation: Dp,
    val border: BorderStroke?,
)

@Composable
private fun PanelStyle.appearance(crossWindowBlurEnabled: Boolean): PanelAppearance =
    when (this) {
        PanelStyle.SOLID -> PanelAppearance(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
            border = null,
        )

        PanelStyle.LIQUID_GLASS -> PanelAppearance(
            containerColor = MaterialTheme.colorScheme.surface.copy(
                alpha = if (crossWindowBlurEnabled) 0.42f else 0.80f,
            ),
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
        )

        PanelStyle.TRANSPARENT -> PanelAppearance(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.32f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            ),
        )

        PanelStyle.AMOLED_DARK -> PanelAppearance(
            containerColor = Color.Black,
            contentColor = Color.White,
            tonalElevation = 0.dp,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        )

        PanelStyle.TINTED -> PanelAppearance(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
            border = null,
        )
    }

@Composable
private fun CompactPanel(
    mediaState: StreamVolumeState,
    onVolumeChange: (AudioStreamType, Int) -> Unit,
    onToggleMute: (AudioStreamType) -> Unit,
    onUserInteraction: () -> Unit,
    onExpand: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "${mediaState.percent}%",
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(Modifier.height(8.dp))
        VerticalVolumeSlider(
            state = mediaState,
            onValueChange = { level -> onVolumeChange(AudioStreamType.MEDIA, level) },
            onUserInteraction = onUserInteraction,
            modifier = Modifier
                .width(36.dp)
                .height(132.dp),
        )
        Spacer(Modifier.height(4.dp))
        Row {
            IconButton(
                onClick = {
                    onUserInteraction()
                    onToggleMute(AudioStreamType.MEDIA)
                },
            ) {
                Icon(
                    imageVector = if (mediaState.isMuted) {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = if (mediaState.isMuted) "Unmute media" else "Mute media",
                )
            }
            IconButton(
                onClick = {
                    onUserInteraction()
                    onExpand()
                },
            ) {
                Icon(Icons.Rounded.ExpandMore, contentDescription = "Expand volume panel")
            }
        }
    }
}

@Composable
private fun ExpandedPanel(
    streams: Map<AudioStreamType, StreamVolumeState>,
    onVolumeChange: (AudioStreamType, Int) -> Unit,
    onUserInteraction: () -> Unit,
    onCollapse: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Volume",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp),
            )
            IconButton(
                onClick = {
                    onUserInteraction()
                    onCollapse()
                },
            ) {
                Icon(Icons.Rounded.ExpandLess, contentDescription = "Collapse volume panel")
            }
            IconButton(
                onClick = {
                    onUserInteraction()
                    onDismiss()
                },
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Dismiss volume panel")
            }
        }
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AudioStreamType.entries.forEach { stream ->
                val state = streams[stream] ?: return@forEach
                Column(
                    modifier = Modifier.width(52.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = stream.icon,
                        contentDescription = stream.displayName,
                        modifier = Modifier.size(20.dp),
                        tint = LocalContentColor.current.copy(alpha = 0.78f),
                    )
                    Spacer(Modifier.height(4.dp))
                    VerticalVolumeSlider(
                        state = state,
                        onValueChange = { level -> onVolumeChange(stream, level) },
                        onUserInteraction = onUserInteraction,
                        modifier = Modifier
                            .width(32.dp)
                            .height(120.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${state.percent}%",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalVolumeSlider(
    state: StreamVolumeState,
    onValueChange: (Int) -> Unit,
    onUserInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = MaterialTheme.colorScheme.primary
    val trackColor = LocalContentColor.current.copy(alpha = 0.16f)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnUserInteraction by rememberUpdatedState(onUserInteraction)
    val min = state.min
    val max = state.max

    Canvas(
        modifier = modifier.pointerInput(min, max) {
            awaitEachGesture {
                val down = awaitFirstDown()
                currentOnUserInteraction()
                emitVolume(down.position.y, size.height, min, max, currentOnValueChange)
                down.consume()
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    currentOnUserInteraction()
                    emitVolume(change.position.y, size.height, min, max, currentOnValueChange)
                    change.consume()
                }
            }
        },
    ) {
        val trackWidth = 8.dp.toPx()
        val thumbRadius = 7.dp.toPx()
        val centerX = size.width / 2f
        val trackTop = thumbRadius
        val trackBottom = size.height - thumbRadius
        val trackHeight = trackBottom - trackTop
        if (trackHeight <= 0f) return@Canvas

        val fraction = state.percent / 100f
        val fillTop = trackBottom - trackHeight * fraction
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(centerX - trackWidth / 2f, trackTop),
            size = Size(trackWidth, trackHeight),
            cornerRadius = CornerRadius(trackWidth / 2f),
        )
        drawRoundRect(
            color = accentColor,
            topLeft = Offset(centerX - trackWidth / 2f, fillTop),
            size = Size(trackWidth, trackBottom - fillTop),
            cornerRadius = CornerRadius(trackWidth / 2f),
        )
        drawCircle(
            color = accentColor,
            radius = thumbRadius,
            center = Offset(centerX, fillTop),
        )
    }
}

private fun emitVolume(
    y: Float,
    height: Int,
    min: Int,
    max: Int,
    onValueChange: (Int) -> Unit,
) {
    if (height <= 0 || max <= min) return
    val fraction = (1f - y / height).coerceIn(0f, 1f)
    onValueChange((min + fraction * (max - min)).roundToInt().coerceIn(min, max))
}

private val AudioStreamType.icon: ImageVector
    get() = when (this) {
        AudioStreamType.MEDIA -> Icons.Rounded.MusicNote
        AudioStreamType.RING -> Icons.Rounded.RingVolume
        AudioStreamType.ALARM -> Icons.Rounded.Alarm
        AudioStreamType.NOTIFICATION -> Icons.Rounded.Notifications
    }

private val AudioStreamType.displayName: String
    get() = when (this) {
        AudioStreamType.MEDIA -> "Media"
        AudioStreamType.RING -> "Ring"
        AudioStreamType.ALARM -> "Alarm"
        AudioStreamType.NOTIFICATION -> "Notification"
    }
