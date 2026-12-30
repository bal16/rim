package dev.blly.rim.overlay

import android.content.Context
import android.os.Handler
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.doOnLayout
import dev.blly.rim.audio.AudioStreamType
import dev.blly.rim.audio.StreamVolumeState
import dev.blly.rim.audio.VolumeChangeObserver
import dev.blly.rim.audio.VolumeController
import dev.blly.rim.data.EdgeSettings
import dev.blly.rim.data.PanelStyle

/**
 * Owns the on-demand Compose volume panel window.
 *
 * The panel is created on show and destroyed on dismiss so it does not keep a
 * Compose tree or volume observer alive while hidden.
 */
internal class OverlayPanelHost(
    private val context: Context,
    private val ops: OverlayWindowOps,
    private val volumeController: VolumeController,
    private val mainHandler: Handler,
    private val settings: () -> EdgeSettings,
    private val onOpenSettings: () -> Unit,
    private val onBeforeShow: () -> Unit = {},
) {
    private var panelOwner: OverlayLifecycleOwner? = null
    private var panelContainer: FrameLayout? = null
    private var panelComposeView: ComposeView? = null
    private var volumeChangeObserver: VolumeChangeObserver? = null
    private var panelStreams by mutableStateOf<Map<AudioStreamType, StreamVolumeState>>(emptyMap())

    /**
     * Uptime of the last ACTION_OUTSIDE dismissal. A tap on the handle while
     * the panel is open also produces ACTION_OUTSIDE, so the tap handler must
     * not immediately reopen the panel it just dismissed.
     */
    private var lastOutsideDismissUptimeMs: Long = 0L

    private val panelDismissRunnable = Runnable { dismiss() }

    val isShowing: Boolean get() = panelContainer != null

    fun toggle(handle: EdgeHandleView, isRight: Boolean) {
        if (isShowing) {
            dismiss()
            return
        }
        // Panel visibility is optional while the edge handle and drag gesture
        // remain active, so a tap is a no-op when the panel is turned off.
        val current = settings()
        if (!current.panelEnabled) return
        // The ACTION_OUTSIDE that just dismissed the panel came from this very
        // tap, so reopening within the debounce window would make it a no-op.
        if (SystemClock.uptimeMillis() - lastOutsideDismissUptimeMs <= TAP_TOGGLE_DEBOUNCE_MS) {
            return
        }
        show(handle, isRight)
    }

    fun show(handle: EdgeHandleView, isRight: Boolean) {
        dismiss()
        // A drag pill left behind would peek out from under the panel.
        onBeforeShow()
        val owner = OverlayLifecycleOwner().apply { onCreate() }
        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        }
        panelStreams = volumeController.getAllStreamStates()
        composeView.setContent {
            FloatingVolumePanel(
                streams = panelStreams,
                onVolumeChange = ::changeStreamVolume,
                onToggleMute = ::toggleStreamMute,
                onUserInteraction = ::scheduleDismiss,
                onDismiss = ::requestDismiss,
                panelStyle = settings().panelStyle,
                onOpenSettings = onOpenSettings,
            )
        }
        val container = FrameLayout(context).apply {
            addView(
                composeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
            // FLAG_WATCH_OUTSIDE_TOUCH delivers ACTION_OUTSIDE here; Compose
            // itself never sees that event, so the container handles dismissal.
            setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                    lastOutsideDismissUptimeMs = SystemClock.uptimeMillis()
                    requestDismiss()
                    true
                } else {
                    false
                }
            }
        }
        val safe = ops.safeBounds()
        val params = panelWindowParams(handle, isRight, safe)
        // Attach to the root container rather than the ComposeView itself:
        // Compose's WindowRecomposer walks up to the root ViewGroup to look up
        // ViewTreeLifecycleOwner, so the owner must be published there.
        owner.attachToView(container)
        if (!ops.addOverlayView(container, params)) {
            owner.onDestroy()
            return
        }
        panelOwner = owner
        panelContainer = container
        panelComposeView = composeView
        // The panel grows when expanded, so re-clamp whenever its height changes.
        container.addOnLayoutChangeListener { view, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) {
                ops.clampOverlayVertically(view, safe)
            }
        }
        volumeChangeObserver = VolumeChangeObserver(context) {
            refreshStreams()
            scheduleDismiss()
        }.also { it.start() }
        scheduleDismiss()
    }

    /**
     * Builds panel window params for the current [PanelStyle].
     *
     * dimAmount is ignored by WindowManager unless FLAG_DIM_BEHIND is set, and
     * only translucent styles get it: a light dim adds contrast behind the
     * glass without a real blur. FLAG_NOT_FOCUSABLE stays set together with
     * FLAG_WATCH_OUTSIDE_TOUCH so taps outside still reach the underlying app
     * and dismiss the panel via ACTION_OUTSIDE.
     */
    private fun panelWindowParams(
        handle: EdgeHandleView,
        isRight: Boolean,
        safe: SafeBounds,
    ): WindowManager.LayoutParams {
        val current = settings()
        val dimBehind = current.panelStyle in DIMMED_PANEL_STYLES
        val flags = (WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_SPLIT_TOUCH or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED).let {
            if (dimBehind) it or WindowManager.LayoutParams.FLAG_DIM_BEHIND else it
        }
        val gap = ops.dp(PANEL_GAP_DP)
        val handleWidth = ops.dp(current.handleWidthDp)
        val anchorTop = (handle.layoutParams as? WindowManager.LayoutParams)?.y ?: safe.top
        return ops.overlayParams(
            width = WindowManager.LayoutParams.WRAP_CONTENT,
            height = WindowManager.LayoutParams.WRAP_CONTENT,
            flags = flags,
        ).apply {
            if (dimBehind) dimAmount = PANEL_DIM_AMOUNT
            gravity = Gravity.TOP or if (isRight) Gravity.RIGHT else Gravity.LEFT
            x = if (isRight) {
                safe.rightInset + handleWidth + gap
            } else {
                safe.left + handleWidth + gap
            }
            y = anchorTop
        }
    }

    /**
     * Syncs the live panel's dim when panelStyle changes while the panel is open.
     *
     * dimAmount is ignored unless FLAG_DIM_BEHIND is toggled on the same
     * LayoutParams, so both must be updated through updateViewLayout together.
     */
    fun syncDimForCurrentStyle() {
        val container = panelContainer ?: return
        val params = container.layoutParams as? WindowManager.LayoutParams ?: return
        val dimBehind = settings().panelStyle in DIMMED_PANEL_STYLES
        val flags = if (dimBehind) {
            params.flags or WindowManager.LayoutParams.FLAG_DIM_BEHIND
        } else {
            params.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND.inv()
        }
        val dimAmount = if (dimBehind) PANEL_DIM_AMOUNT else 0f
        if (flags == params.flags && params.dimAmount == dimAmount) return
        params.flags = flags
        params.dimAmount = dimAmount
        try {
            ops.windowManager.updateViewLayout(container, params)
        } catch (e: IllegalArgumentException) {
            // The panel window may have been dismissed between settings emission and update.
            runCatching { Log.w(TAG, "panel dim update on a dismissed window", e) }
        }
    }

    fun dismiss() {
        mainHandler.removeCallbacks(panelDismissRunnable)
        volumeChangeObserver?.stop()
        volumeChangeObserver = null

        val composeView = panelComposeView
        val container = panelContainer
        val owner = panelOwner
        panelComposeView = null
        panelContainer = null
        panelOwner = null

        if (composeView != null && container != null) {
            container.removeView(composeView)
        }
        ops.removeViewSafe(container)
        owner?.onDestroy()
        panelStreams = emptyMap()
    }

    private fun refreshStreams() {
        if (panelContainer == null) return
        panelStreams = volumeController.getAllStreamStates()
    }

    private fun changeStreamVolume(stream: AudioStreamType, level: Int) {
        val state = volumeController.setStreamVolume(stream, level)
        panelStreams = panelStreams + (stream to state)
    }

    private fun toggleStreamMute(stream: AudioStreamType) {
        val state = volumeController.toggleMute(stream)
        panelStreams = panelStreams + (stream to state)
    }

    private fun scheduleDismiss() {
        mainHandler.removeCallbacks(panelDismissRunnable)
        if (panelContainer != null) {
            mainHandler.postDelayed(panelDismissRunnable, settings().autoDismissMs)
        }
    }

    /**
     * Dismisses on the next main-loop turn so the window is never removed from
     * inside its own input dispatch, and only if the same panel is still shown
     * (an outside touch may race with a handle tap that opens a new panel).
     */
    private fun requestDismiss() {
        val target = panelContainer ?: return
        mainHandler.post {
            if (panelContainer === target) dismiss()
        }
    }

    private companion object {
        private const val TAG = "OverlayPanelHost"
        private const val PANEL_GAP_DP = 8
        private const val TAP_TOGGLE_DEBOUNCE_MS = 350L

        /** Subtle contrast boost for glass styles; no cross-window blur involved. */
        private const val PANEL_DIM_AMOUNT = 0.18f
        private val DIMMED_PANEL_STYLES = setOf(PanelStyle.LIQUID_GLASS, PanelStyle.TRANSPARENT)
    }
}
