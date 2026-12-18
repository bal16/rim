package dev.blly.rim.overlay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dev.blly.rim.audio.StreamVolumeState
import kotlin.math.roundToInt

@Composable
internal fun VerticalVolumeSlider(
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
