package dev.blly.rim.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import dev.blly.rim.R
import dev.blly.rim.audio.AudioStreamType
import dev.blly.rim.audio.StreamVolumeState
import dev.blly.rim.audio.VolumeChangeObserver
import dev.blly.rim.audio.VolumeController
import dev.blly.rim.data.EdgeSettings
import dev.blly.rim.data.EdgeSide
import dev.blly.rim.data.PanelStyle
import dev.blly.rim.data.SettingsRepository
import dev.blly.rim.ui.MainActivity
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * Foreground service that hosts the always-on edge handles, the drag pill and
 * the on-demand Compose volume panel.
 *
 * Everything is driven by [SettingsRepository] so the service reacts live to
 * settings changes instead of needing a restart. Overlay windows are added with
 * [WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY], which banking apps can
 * hide via `setHideOverlayWindows(true)` without any AccessibilityService.
 */
class EdgeOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager: WindowManager by lazy { getSystemService(WindowManager::class.java) }
    private val volumeController: VolumeController by lazy {
        VolumeController(getSystemService(AudioManager::class.java))
    }
    private val settingsRepository: SettingsRepository by lazy {
        SettingsRepository.create(applicationContext)
    }

    // Compose state so a live panelStyle change also recomposes the open panel,
    // keeping its glass appearance in sync with the window dim below.
    private var settings by mutableStateOf(EdgeSettings())
    private var rightHandle: EdgeHandleView? = null
    private var leftHandle: EdgeHandleView? = null
    private var miniPill: MiniVolumePillView? = null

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

    /** Current IME inset in px, mirrored from the handle's window insets. */
    private var imeBottomInsetPx: Int = 0

    private val pillRemovalRunnable = Runnable { removePill() }
    private val panelDismissRunnable = Runnable { dismissPanel() }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForegroundWithType()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        serviceScope.launch {
            settingsRepository.settings.collect { newSettings ->
                settings = newSettings
                if (!newSettings.enabled) {
                    stopSelf()
                    return@collect
                }
                applySettings(newSettings)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!settings.enabled) return
        // Panel and pill are anchored to the previous orientation's coordinates.
        dismissPanel()
        removePill()
        if (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE &&
            settings.autoHideInLandscape
        ) {
            removeHandles()
        } else {
            rebuildHandles(settings)
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
        dismissPanel()
        removePill()
        removeHandles()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun applySettings(settings: EdgeSettings) {
        // A live settings flip to disabled must close an already-open panel;
        // the handle and drag pill stay available.
        if (!settings.panelEnabled) dismissPanel()
        if (isLandscape() && settings.autoHideInLandscape) {
            removeHandles()
            removePill()
            dismissPanel()
            return
        }
        if (handlesMatch(settings)) {
            updateHandlesInPlace(settings)
        } else {
            rebuildHandles(settings)
        }
        miniPill?.applyStyle(settings.panelStyle)
        panelContainer?.let(::updatePanelDim)
    }

    private fun handlesMatch(settings: EdgeSettings): Boolean {
        val wantsLeft = settings.edgeSide != EdgeSide.RIGHT
        val wantsRight = settings.edgeSide != EdgeSide.LEFT
        return (leftHandle != null) == wantsLeft && (rightHandle != null) == wantsRight
    }

    /**
     * Applies slider changes without removing the overlay windows, so dragging
     * Settings controls cannot interrupt an in-flight gesture on the handle.
     */
    private fun updateHandlesInPlace(settings: EdgeSettings) {
        listOfNotNull(
            rightHandle?.let { it to true },
            leftHandle?.let { it to false },
        ).forEach { (handle, isRight) ->
            handle.applyAppearance(
                isRightEdge = isRight,
                opacity = settings.handleOpacity,
                hapticsEnabled = settings.hapticsEnabled,
                stepDistancePx = dp(settings.dragSensitivityDpPerStep.toFloat()).toFloat(),
                handleStyle = settings.handleStyle,
            )
            try {
                windowManager.updateViewLayout(handle, handleLayoutParams(isRight, settings))
            } catch (_: IllegalArgumentException) {
                // The window may have been removed between settings emission and this update.
            }
        }
    }

    private fun isLandscape(): Boolean =
        resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    private fun rebuildHandles(settings: EdgeSettings) {
        removeHandles()
        when (settings.edgeSide) {
            EdgeSide.RIGHT -> rightHandle = createHandle(isRight = true, settings)
            EdgeSide.LEFT -> leftHandle = createHandle(isRight = false, settings)
            EdgeSide.BOTH -> {
                leftHandle = createHandle(isRight = false, settings)
                rightHandle = createHandle(isRight = true, settings)
            }
        }
    }

    private fun createHandle(isRight: Boolean, settings: EdgeSettings): EdgeHandleView {
        val handle = EdgeHandleView(this)
        handle.applyAppearance(
            isRightEdge = isRight,
            opacity = settings.handleOpacity,
            hapticsEnabled = settings.hapticsEnabled,
            stepDistancePx = dp(settings.dragSensitivityDpPerStep.toFloat()).toFloat(),
            handleStyle = settings.handleStyle,
        )
        handle.onDragStart = { showPill(handle, isRight) }
        handle.onVolumeStep = { stepDelta -> adjustMediaVolume(stepDelta) }
        handle.onDragEnd = { schedulePillRemoval() }
        handle.onTap = { togglePanel(handle, isRight) }
        handle.onRepositionStart = {
            // The slider and pill would lag behind a handle that jumps sides.
            dismissPanel()
            removePill()
        }
        handle.onRepositionMove = { rawX, rawY -> moveHandleLive(handle, isRight, rawX, rawY) }
        handle.onRepositionEnd = { rawX, rawY ->
            finishHandleReposition(handle, isRight, rawX, rawY)
        }
        // Overlay windows do not track the IME by default; mirroring the inset
        // here lets the handle move above the keyboard instead of hiding under it.
        ViewCompat.setOnApplyWindowInsetsListener(handle) { _, insets ->
            val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            if (imeBottom != imeBottomInsetPx) {
                imeBottomInsetPx = imeBottom
                repositionHandlesInPlace()
            }
            insets
        }
        addOverlayView(handle, handleLayoutParams(isRight, settings))
        return handle
    }

    private fun handleLayoutParams(
        isRight: Boolean,
        settings: EdgeSettings,
    ): WindowManager.LayoutParams {
        val safe = safeBounds()
        val width = dp(settings.handleWidthDp)
        val height = dp(settings.handleHeightDp)
        val maxTop = (safe.bottom - height).coerceAtLeast(safe.top)
        val top = (safe.top + (safe.height - height) * settings.verticalPositionPercent)
            .roundToInt()
            .coerceIn(safe.top, maxTop)
        return overlayParams(
            width = width,
            height = height,
            // FLAG_LAYOUT_NO_LIMITS is deliberately omitted: it stops the
            // window from receiving window insets, and the handle needs the
            // IME inset to dodge the keyboard. FLAG_LAYOUT_IN_SCREEN still
            // keeps it positioned in full-screen coordinates like safeBounds().
            // FLAG_SPLIT_TOUCH lets a finger that lands on an app window keep
            // being delivered there while another finger uses this handle;
            // without it the first pointer owns every later pointer until all
            // fingers lift, freezing touch in the app underneath.
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = if (isRight) safe.right - width else safe.left
            y = top
        }
    }

    /**
     * Re-applies the vertical position to the live handles after the IME inset
     * changed, without rebuilding the views (a rebuild would drop their state).
     */
    private fun repositionHandlesInPlace() {
        val safe = safeBounds()
        val height = dp(settings.handleHeightDp)
        val maxTop = (safe.bottom - height).coerceAtLeast(safe.top)
        val top = (safe.top + (safe.height - height) * settings.verticalPositionPercent)
            .roundToInt()
            .coerceIn(safe.top, maxTop)
        listOfNotNull(leftHandle, rightHandle).forEach { handle ->
            val params = handle.layoutParams as? WindowManager.LayoutParams ?: return@forEach
            if (params.y == top) return@forEach
            params.y = top
            try {
                windowManager.updateViewLayout(handle, params)
            } catch (_: IllegalArgumentException) {
                // The window may have been removed between inset delivery and this update.
            }
        }
    }

    /**
     * Moves the handle with the finger during a long-press reposition, clamping
     * it to the safe area and snapping it to the nearest edge when only one
     * handle is configured.
     */
    private fun moveHandleLive(
        handle: EdgeHandleView,
        defaultIsRight: Boolean,
        rawX: Float,
        rawY: Float,
    ) {
        val safe = safeBounds()
        val params = handle.layoutParams as? WindowManager.LayoutParams ?: return
        // Match the persisted 0.15..0.80 window so a drag cannot park the handle
        // outside the range that handleLayoutParams() would restore it to.
        val availableRange = (safe.bottom - safe.top - handle.height).coerceAtLeast(0)
        val minTop = safe.top +
            (availableRange * EdgeSettings.VERTICAL_POSITION_PERCENT_MIN).roundToInt()
        val maxTop = safe.top +
            (availableRange * EdgeSettings.VERTICAL_POSITION_PERCENT_MAX).roundToInt()
        val newY = (rawY - handle.height / 2f).roundToInt().coerceIn(minTop, maxTop)
        if (settings.edgeSide != EdgeSide.BOTH) {
            val targetRight = rawX >= windowManager.currentWindowMetrics.bounds.width() / 2f
            params.gravity = Gravity.TOP or (if (targetRight) Gravity.RIGHT else Gravity.LEFT)
            // With RIGHT gravity x is measured from the right edge, so the
            // system inset (not the usable right edge) is the anchor.
            params.x = if (targetRight) safe.rightInset else safe.left
        }
        params.y = newY
        try {
            windowManager.updateViewLayout(handle, params)
        } catch (_: IllegalArgumentException) {
            // The window may have been removed between the touch and this update.
        }
    }

    /**
     * Persists the position reached at the end of a long-press reposition so
     * the handle stays where the user dropped it after the next rebuild.
     */
    private fun finishHandleReposition(
        handle: EdgeHandleView,
        defaultIsRight: Boolean,
        rawX: Float,
        rawY: Float,
    ) {
        // Re-run the move so the stored value comes from the clamped position.
        moveHandleLive(handle, defaultIsRight, rawX, rawY)
        val safe = safeBounds()
        val finalY = (handle.layoutParams as? WindowManager.LayoutParams)?.y ?: return
        val availableRange = (safe.bottom - safe.top - handle.height).coerceAtLeast(1)
        val newPercent = ((finalY - safe.top).toFloat() / availableRange)
            .coerceIn(
                EdgeSettings.VERTICAL_POSITION_PERCENT_MIN,
                EdgeSettings.VERTICAL_POSITION_PERCENT_MAX,
            )
        serviceScope.launch {
            settingsRepository.updateVerticalPositionPercent(newPercent)
            if (settings.edgeSide != EdgeSide.BOTH) {
                val targetSide =
                    if (rawX >= windowManager.currentWindowMetrics.bounds.width() / 2f) {
                        EdgeSide.RIGHT
                    } else {
                        EdgeSide.LEFT
                    }
                if (settings.edgeSide != targetSide) {
                    settingsRepository.updateEdgeSide(targetSide)
                }
            }
        }
    }

    private fun showPill(handle: EdgeHandleView, isRight: Boolean) {
        mainHandler.removeCallbacks(pillRemovalRunnable)
        val state = volumeController.getStreamState(AudioStreamType.MEDIA)
        miniPill?.let { existing ->
            existing.applyStyle(settings.panelStyle)
            existing.updateVolume(state.percent, state.isMuted)
            return
        }
        val safe = safeBounds()
        val gap = dp(PANEL_GAP_DP)
        val handleWidth = dp(settings.handleWidthDp)
        val anchorTop = (handle.layoutParams as? WindowManager.LayoutParams)?.y ?: safe.top
        val pill = MiniVolumePillView(this)
        pill.applyStyle(settings.panelStyle)
        val params = overlayParams(
            width = WindowManager.LayoutParams.WRAP_CONTENT,
            height = WindowManager.LayoutParams.WRAP_CONTENT,
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        ).apply {
            gravity = Gravity.TOP or if (isRight) Gravity.RIGHT else Gravity.LEFT
            x = if (isRight) {
                safe.rightInset + handleWidth + gap
            } else {
                safe.left + handleWidth + gap
            }
            y = anchorTop
        }
        if (!addOverlayView(pill, params)) return
        miniPill = pill
        pill.updateVolume(state.percent, state.isMuted)
        pill.doOnLayout { clampOverlayVertically(pill, safe) }
    }

    private fun schedulePillRemoval() {
        mainHandler.removeCallbacks(pillRemovalRunnable)
        mainHandler.postDelayed(pillRemovalRunnable, PILL_AUTO_HIDE_MS)
    }

    private fun removePill() {
        mainHandler.removeCallbacks(pillRemovalRunnable)
        removeViewSafe(miniPill)
        miniPill = null
    }

    private fun adjustMediaVolume(stepDelta: Int) {
        val state = volumeController.adjustStreamBySteps(AudioStreamType.MEDIA, stepDelta)
        miniPill?.updateVolume(state.percent, state.isMuted)
    }

    private fun togglePanel(handle: EdgeHandleView, isRight: Boolean) {
        if (panelContainer != null) {
            dismissPanel()
            return
        }
        // Panel visibility is optional while the edge handle and drag gesture
        // remain active, so a tap is a no-op when the panel is turned off.
        if (!settings.panelEnabled) return
        // The ACTION_OUTSIDE that just dismissed the panel came from this very
        // tap, so reopening within the debounce window would make it a no-op.
        if (SystemClock.uptimeMillis() - lastOutsideDismissUptimeMs <= TAP_TOGGLE_DEBOUNCE_MS) {
            return
        }
        showPanel(handle, isRight)
    }

    private fun showPanel(handle: EdgeHandleView, isRight: Boolean) {
        dismissPanel()
        // A drag pill left behind would peek out from under the panel.
        removePill()
        val owner = OverlayLifecycleOwner().apply { onCreate() }
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        }
        panelStreams = volumeController.getAllStreamStates()
        composeView.setContent {
            FloatingVolumePanel(
                streams = panelStreams,
                onVolumeChange = ::changeStreamVolume,
                onToggleMute = ::toggleStreamMute,
                onUserInteraction = ::schedulePanelDismiss,
                onDismiss = ::requestPanelDismiss,
                panelStyle = settings.panelStyle,
                onOpenSettings = ::openSettings,
            )
        }
        val container = FrameLayout(this).apply {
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
                    requestPanelDismiss()
                    true
                } else {
                    false
                }
            }
        }
        val safe = safeBounds()
        val params = panelWindowParams(handle, isRight, safe)
        // Attach to the root container rather than the ComposeView itself:
        // Compose's WindowRecomposer walks up to the root ViewGroup to look up
        // ViewTreeLifecycleOwner, so the owner must be published there.
        owner.attachToView(container)
        if (!addOverlayView(container, params)) {
            owner.onDestroy()
            return
        }
        panelOwner = owner
        panelContainer = container
        panelComposeView = composeView
        // The panel grows when expanded, so re-clamp whenever its height changes.
        container.addOnLayoutChangeListener { view, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) {
                clampOverlayVertically(view, safe)
            }
        }
        volumeChangeObserver = VolumeChangeObserver(this) {
            refreshPanelStreams()
            schedulePanelDismiss()
        }.also { it.start() }
        schedulePanelDismiss()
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
        val dimBehind = settings.panelStyle in DIMMED_PANEL_STYLES
        val flags = (WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_SPLIT_TOUCH or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED).let {
            if (dimBehind) it or WindowManager.LayoutParams.FLAG_DIM_BEHIND else it
        }
        val gap = dp(PANEL_GAP_DP)
        val handleWidth = dp(settings.handleWidthDp)
        val anchorTop = (handle.layoutParams as? WindowManager.LayoutParams)?.y ?: safe.top
        return overlayParams(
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
    private fun updatePanelDim(container: FrameLayout) {
        val params = container.layoutParams as? WindowManager.LayoutParams ?: return
        val dimBehind = settings.panelStyle in DIMMED_PANEL_STYLES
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
            windowManager.updateViewLayout(container, params)
        } catch (_: IllegalArgumentException) {
            // The panel window may have been dismissed between settings emission and update.
        }
    }

    private fun dismissPanel() {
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
        removeViewSafe(container)
        owner?.onDestroy()
        panelStreams = emptyMap()
    }

    private fun refreshPanelStreams() {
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

    private fun schedulePanelDismiss() {
        mainHandler.removeCallbacks(panelDismissRunnable)
        if (panelContainer != null) {
            mainHandler.postDelayed(panelDismissRunnable, settings.autoDismissMs)
        }
    }

    /**
     * Dismisses on the next main-loop turn so the window is never removed from
     * inside its own input dispatch, and only if the same panel is still shown
     * (an outside touch may race with a handle tap that opens a new panel).
     */
    private fun requestPanelDismiss() {
        val target = panelContainer ?: return
        mainHandler.post {
            if (panelContainer === target) dismissPanel()
        }
    }

    private fun openSettings() {
        // Dismiss before launching so neither the overlay window nor its pending
        // auto-dismiss callback can linger over the Settings screen.
        dismissPanel()
        try {
            // Starting an activity from a foreground service after an overlay
            // user interaction falls under the Android 12+ background-start
            // exemption, but the launch is guarded in case restrictions apply.
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
            )
        } catch (_: ActivityNotFoundException) {
            // MainActivity is unavailable; the panel is already dismissed.
        } catch (_: SecurityException) {
            // Background-start restriction denied the launch.
        }
    }

    private fun removeHandles() {
        removeViewSafe(rightHandle)
        removeViewSafe(leftHandle)
        rightHandle = null
        leftHandle = null
        // No handle left to receive IME insets; drop the stale value so the pill
        // and panel are not positioned as if the keyboard were still open.
        imeBottomInsetPx = 0
    }

    private fun removeViewSafe(view: View?) {
        if (view == null) return
        try {
            windowManager.removeView(view)
        } catch (_: IllegalArgumentException) {
            // The window may already be gone, e.g. after the overlay permission was revoked.
        }
    }

    private fun addOverlayView(view: View, params: WindowManager.LayoutParams): Boolean =
        try {
            windowManager.addView(view, params)
            true
        } catch (_: WindowManager.BadTokenException) {
            stopSelf()
            false
        } catch (_: SecurityException) {
            stopSelf()
            false
        }

    private fun clampOverlayVertically(view: View, safe: SafeBounds) {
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

    private fun overlayParams(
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
     * Overlay windows with FLAG_LAYOUT_NO_LIMITS are positioned in display
     * space, so the status bar, navigation/gesture bar and display cutout
     * insets must be subtracted explicitly; otherwise the handle would sit
     * under the bottom gesture bar and steal Back/Home swipes, or overlap the
     * camera cutout in landscape.
     */
    private fun safeBounds(): SafeBounds {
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
            bottom = (bounds.height() - maxOf(insets.bottom, imeBottomInsetPx))
                .coerceAtLeast(insets.top),
            rightInset = insets.right,
        )
    }

    private fun createNotificationChannel() = ensureNotificationChannel(this)

    private fun startForegroundWithType() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Volume handle active")
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).roundToInt()

    private fun dp(value: Float): Int =
        (value * resources.displayMetrics.density).roundToInt()

    private data class SafeBounds(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
        val rightInset: Int,
    ) {
        val width: Int get() = right - left
        val height: Int get() = bottom - top
    }

    companion object {
        const val NOTIFICATION_CHANNEL_ID = "edge_volume_overlay"
        private const val NOTIFICATION_ID = 1
        private const val PILL_AUTO_HIDE_MS = 1000L
        private const val PANEL_GAP_DP = 8
        private const val TAP_TOGGLE_DEBOUNCE_MS = 350L

        /** Subtle contrast boost for glass styles; no cross-window blur involved. */
        private const val PANEL_DIM_AMOUNT = 0.18f
        private val DIMMED_PANEL_STYLES = setOf(PanelStyle.LIQUID_GLASS, PanelStyle.TRANSPARENT)

        /** Starts the overlay foreground service. */
        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, EdgeOverlayService::class.java),
            )
        }

        /** Stops the overlay foreground service. */
        fun stop(context: Context) {
            context.stopService(Intent(context, EdgeOverlayService::class.java))
        }

        /**
         * Creates the foreground-service channel if it does not exist yet.
         *
         * Shared with MainActivity because the channel settings screen needs the
         * channel to exist before it can be opened.
         */
        fun ensureNotificationChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Edge volume overlay",
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                description = "Keeps the edge volume handle running."
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }
    }
}
