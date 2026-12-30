package dev.blly.rim.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import kotlin.math.roundToInt

/** Usable screen rectangle in full-screen coordinates. */
internal data class SafeBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val rightInset: Int,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * Shared WindowManager helpers for overlay windows.
 *
 * Overlay windows with FLAG_LAYOUT_NO_LIMITS are positioned in display space,
 * so safe bounds subtract status/navigation/cutout insets explicitly. IME inset
 * is tracked separately because [android.view.WindowManager.getCurrentWindowMetrics]
 * does not report the keyboard.
 */
internal class OverlayWindowOps(
    private val context: Context,
    val windowManager: WindowManager,
    private val imeBottomInsetPx: () -> Int,
    private val onAddFailure: () -> Unit,
) {
    fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).roundToInt()

    fun dp(value: Float): Int =
        (value * context.resources.displayMetrics.density).roundToInt()

    fun overlayParams(
        width: Int,
        height: Int,
        flags: Int,
    ): WindowManager.LayoutParams = WindowManager.LayoutParams(
        width,
        height,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        flags,
        PixelFormat.TRANSLUCENT,
    )

    /**
     * Usable screen rectangle in full-screen coordinates.
     *
     * Status bar, navigation/gesture bar and display cutout insets must be
     * subtracted explicitly; otherwise the handle would sit under the bottom
     * gesture bar and steal Back/Home swipes, or overlap the camera cutout in
     * landscape.
     */
    fun safeBounds(): SafeBounds {
        val metrics = windowManager.currentWindowMetrics
        val bounds = metrics.bounds
        val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.statusBars() or
                WindowInsets.Type.navigationBars() or
                WindowInsets.Type.displayCutout(),
        )
        return SafeBounds(
            left = insets.left,
            top = insets.top,
            right = bounds.width() - insets.right,
            // The IME inset is mirrored from the handle window because
            // currentWindowMetrics does not report the keyboard; clamping keeps
            // the rectangle valid if the keyboard is taller than the screen area.
            bottom = (bounds.height() - maxOf(insets.bottom, imeBottomInsetPx()))
                .coerceAtLeast(insets.top),
            rightInset = insets.right,
        )
    }

    fun addOverlayView(view: View, params: WindowManager.LayoutParams): Boolean =
        try {
            windowManager.addView(view, params)
            true
        } catch (_: WindowManager.BadTokenException) {
            onAddFailure()
            false
        } catch (_: SecurityException) {
            onAddFailure()
            false
        }

    fun removeViewSafe(view: View?) {
        if (view == null) return
        try {
            windowManager.removeView(view)
        } catch (_: IllegalArgumentException) {
            // The window may already be gone, e.g. after the overlay permission was revoked.
        }
    }

    fun clampOverlayVertically(view: View, safe: SafeBounds) {
        val params = view.layoutParams as? WindowManager.LayoutParams ?: return
        val maxTop = (safe.bottom - view.height).coerceAtLeast(safe.top)
        val clampedTop = params.y.coerceIn(safe.top, maxTop)
        if (clampedTop == params.y) return
        params.y = clampedTop
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: IllegalArgumentException) {
            // The window was removed between layout and this callback.
        }
    }
}
