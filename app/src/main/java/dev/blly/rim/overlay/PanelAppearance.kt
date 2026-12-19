package dev.blly.rim.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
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
    /** Gradient rim drawn over the surface edge; takes precedence over [border]. */
    val rimBrush: Brush? = null,
    /** Soft top-lit veil drawn over the fill; sells the glass without a real blur. */
    val sheenBrush: Brush? = null,
    /** Fine grain over the fill so the surface does not read as flat colour. */
    val noiseBrush: Brush? = null,
)

@Composable
internal fun PanelStyle.appearance(): PanelAppearance =
    when (this) {
        PanelStyle.SOLID -> PanelAppearance(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
            border = null,
        )

        // Cross-window blur (FLAG_BLUR_BEHIND) is deliberately not used: Android
        // implements it as a screen-sized layer behind the window, so it blurs
        // the whole display and on some devices swallows touch outside the
        // panel. Glass is emulated with translucency and a lit rim instead.
        PanelStyle.LIQUID_GLASS -> PanelAppearance(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.68f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = null,
            // A flat stroke reads as a plain outline; a top-lit gradient reads
            // as light catching the edge of glass.
            rimBrush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.65f),
                0.45f to Color.White.copy(alpha = 0.08f),
                1f to Color.White.copy(alpha = 0.28f),
            ),
            sheenBrush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.18f),
                0.55f to Color.White.copy(alpha = 0f),
            ),
            noiseBrush = remember { GlassNoise.brush() },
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
