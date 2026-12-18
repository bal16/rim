package dev.blly.rim.overlay

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.blly.rim.audio.AudioStreamType
import dev.blly.rim.audio.StreamVolumeState

@Composable
internal fun CompactVolumePanel(
    mediaState: StreamVolumeState,
    onVolumeChange: (AudioStreamType, Int) -> Unit,
    onToggleMute: (AudioStreamType) -> Unit,
    onUserInteraction: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 16.dp),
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
