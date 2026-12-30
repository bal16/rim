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
        // panel. Glass is emulated with translucency, subtle grain and a lit rim
        // instead; translucent styles get a light window dim for contrast.
        PanelStyle.LIQUID_GLASS -> PanelAppearance(
            containerColor = MaterialTheme.colorScheme.surface.copy(
                alpha = LiquidGlassTones.CONTAINER_ALPHA,
            ),
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = null,
            // A uniformly bright stroke reads as a flat 1dp outline; letting the
            // highlight fall off sharply down the sides makes light appear to
            // catch the top edge of glass rather than trace its perimeter.
            rimBrush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = LiquidGlassTones.RIM_TOP_ALPHA),
                LiquidGlassTones.RIM_MID_STOP to Color.White.copy(
                    alpha = LiquidGlassTones.RIM_MID_ALPHA,
                ),
                1f to Color.White.copy(alpha = LiquidGlassTones.RIM_BOTTOM_ALPHA),
            ),
            sheenBrush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = LiquidGlassTones.SHEEN_TOP_ALPHA),
                LiquidGlassTones.SHEEN_END_STOP to Color.White.copy(alpha = 0f),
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
