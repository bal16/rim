package dev.blly.rim.overlay

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Color
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.random.Random

/**
 * Fine grain shared by the Liquid Glass panel and drag pill.
 *
 * Real glass is never perfectly smooth: at a few percent alpha the grain stops
 * the translucent fill from reading as a flat colour wash. The tile is
 * generated instead of shipped as a PNG so the look cannot drift away from the
 * code that uses it.
 */
internal object GlassNoise {

    /** Per-pixel alpha ceiling; the average lands near 4% once tiled. */
    private const val MAX_ALPHA = 22

    private const val TILE = 96

    private val tile: Bitmap by lazy {
        // Fixed seed: the same grain every launch, so nothing seems to flicker
        // between panel openings.
        val random = Random(0xB1A55)
        val pixels = IntArray(TILE * TILE) {
            Color.argb(random.nextInt(MAX_ALPHA + 1), 255, 255, 255)
        }
        Bitmap.createBitmap(pixels, TILE, TILE, Bitmap.Config.ARGB_8888)
    }

    /** Canvas-side grain for [MiniVolumePillView]. */
    fun shader(): BitmapShader =
        BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)

    /** Compose-side grain for the floating panel. */
    fun brush(): ShaderBrush = ShaderBrush(
        ImageShader(tile.asImageBitmap(), TileMode.Repeated, TileMode.Repeated),
    )
}
