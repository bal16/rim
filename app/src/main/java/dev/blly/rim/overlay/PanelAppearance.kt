package dev.blly.rim.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.blly.rim.data.PanelStyle

internal data class PanelAppearance(
    val containerColor: Color,
    val contentColor: Color,
    val tonalElevation: Dp,
    val shadowElevation: Dp,
    val border: BorderStroke?,
)

@Composable
internal fun PanelStyle.appearance(crossWindowBlurEnabled: Boolean): PanelAppearance =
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
