package dev.blly.rim.overlay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RingVolume
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.blly.rim.audio.AudioStreamType
import dev.blly.rim.audio.StreamVolumeState

@Composable
internal fun ExpandedVolumePanel(
    streams: Map<AudioStreamType, StreamVolumeState>,
    onVolumeChange: (AudioStreamType, Int) -> Unit,
    onUserInteraction: () -> Unit,
    onCollapse: () -> Unit,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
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
                    onOpenSettings()
                },
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = "Open settings")
            }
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
                        tint = LocalContentColor.current.copy(alpha = 0.9f),
                    )
                    Spacer(Modifier.height(2.dp))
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
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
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
