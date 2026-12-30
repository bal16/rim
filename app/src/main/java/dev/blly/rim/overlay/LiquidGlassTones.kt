package dev.blly.rim.overlay

/**
 * Shared Liquid Glass tone values for the Compose panel and the Canvas drag pill.
 *
 * Keeping these in one place prevents the two renderers from drifting apart:
 * the pill appears immediately before the panel, so a different rim or fill
 * would read as a visual jump on tap.
 */
internal object LiquidGlassTones {
    /** Kept >= 0.68 so sliders and labels stay legible in light mode without a blur. */
    const val CONTAINER_ALPHA = 0.68f

    /** Top-lit rim: bright at the top, dim along the sides, subtle catch-light at the bottom. */
    const val RIM_TOP_ALPHA = 0.55f
    const val RIM_MID_ALPHA = 0.04f
    const val RIM_MID_STOP = 0.45f
    const val RIM_BOTTOM_ALPHA = 0.18f

    const val SHEEN_TOP_ALPHA = 0.18f
    const val SHEEN_END_STOP = 0.55f
}
