package dev.blly.rim.overlay

import android.app.Service
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import dev.blly.rim.audio.AudioStreamType
import dev.blly.rim.audio.VolumeController
import dev.blly.rim.data.EdgeSettings
import dev.blly.rim.data.EdgeSide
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
    private val ops: OverlayWindowOps by lazy {
        OverlayWindowOps(
            context = this,
            windowManager = windowManager,
            imeBottomInsetPx = { imeBottomInsetPx },
            onAddFailure = ::stopSelf,
        )
    }
    private val panelHost: OverlayPanelHost by lazy {
        OverlayPanelHost(
            context = this,
            ops = ops,
            volumeController = volumeController,
            mainHandler = mainHandler,
            settings = { settings },
            onOpenSettings = ::openSettings,
            onBeforeShow = ::removePill,
        )
    }

    // Compose state so a live panelStyle change also recomposes the open panel,
    // keeping its glass appearance in sync with the window dim below.
    private var settings by mutableStateOf(EdgeSettings())
    private var rightHandle: EdgeHandleView? = null
    private var leftHandle: EdgeHandleView? = null
    private var miniPill: MiniVolumePillView? = null

    /** Current IME inset in px, mirrored from the handle's window insets. */
    private var imeBottomInsetPx: Int = 0

    private val pillRemovalRunnable = Runnable { removePill() }

    override fun onCreate() {
        super.onCreate()
        OverlayNotification.ensureChannel(this)
        OverlayNotification.startForeground(this)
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
        panelHost.dismiss()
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
        panelHost.dismiss()
        removePill()
        removeHandles()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun applySettings(settings: EdgeSettings) {
        // A live settings flip to disabled must close an already-open panel;
        // the handle and drag pill stay available.
        if (!settings.panelEnabled) panelHost.dismiss()
        if (isLandscape() && settings.autoHideInLandscape) {
            removeHandles()
            removePill()
            panelHost.dismiss()
            return
        }
        if (handlesMatch(settings)) {
            updateHandlesInPlace(settings)
        } else {
            rebuildHandles(settings)
        }
        miniPill?.applyStyle(settings.panelStyle)
        panelHost.syncDimForCurrentStyle()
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
                stepDistancePx = ops.dp(settings.dragSensitivityDpPerStep.toFloat()).toFloat(),
                handleStyle = settings.handleStyle,
            )
            try {
                windowManager.updateViewLayout(handle, handleLayoutParams(isRight, settings))
            } catch (e: IllegalArgumentException) {
                // The window may have been removed between settings emission and this update.
                runCatching { Log.w(TAG, "handle settings update on a removed window", e) }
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
            stepDistancePx = ops.dp(settings.dragSensitivityDpPerStep.toFloat()).toFloat(),
            handleStyle = settings.handleStyle,
        )
        handle.onDragStart = { showPill(handle, isRight) }
        handle.onVolumeStep = { stepDelta -> adjustMediaVolume(stepDelta) }
        handle.onDragEnd = { schedulePillRemoval() }
        handle.onTap = { panelHost.toggle(handle, isRight) }
        handle.onRepositionStart = {
            // The slider and pill would lag behind a handle that jumps sides.
            panelHost.dismiss()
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
        if (!ops.addOverlayView(handle, handleLayoutParams(isRight, settings))) return handle
        return handle
    }

    private fun handleLayoutParams(
        isRight: Boolean,
        settings: EdgeSettings,
    ): WindowManager.LayoutParams {
        val safe = ops.safeBounds()
        val width = ops.dp(settings.handleWidthDp)
        val height = ops.dp(settings.handleHeightDp)
        val maxTop = (safe.bottom - height).coerceAtLeast(safe.top)
        val top = (safe.top + (safe.height - height) * settings.verticalPositionPercent)
            .roundToInt()
            .coerceIn(safe.top, maxTop)
        return ops.overlayParams(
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
        val safe = ops.safeBounds()
        val height = ops.dp(settings.handleHeightDp)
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
            } catch (e: IllegalArgumentException) {
                // The window may have been removed between inset delivery and this update.
                runCatching { Log.w(TAG, "handle IME reposition on a removed window", e) }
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
        val safe = ops.safeBounds()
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
        } catch (e: IllegalArgumentException) {
            // The window may have been removed between the touch and this update.
            runCatching { Log.w(TAG, "handle move update on a removed window", e) }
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
        val safe = ops.safeBounds()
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
        val safe = ops.safeBounds()
        val gap = ops.dp(PANEL_GAP_DP)
        val handleWidth = ops.dp(settings.handleWidthDp)
        val anchorTop = (handle.layoutParams as? WindowManager.LayoutParams)?.y ?: safe.top
        val pill = MiniVolumePillView(this)
        pill.applyStyle(settings.panelStyle)
        val params = ops.overlayParams(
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
        if (!ops.addOverlayView(pill, params)) return
        miniPill = pill
        pill.updateVolume(state.percent, state.isMuted)
        pill.doOnLayout { ops.clampOverlayVertically(pill, safe) }
    }

    private fun schedulePillRemoval() {
        mainHandler.removeCallbacks(pillRemovalRunnable)
        mainHandler.postDelayed(pillRemovalRunnable, PILL_AUTO_HIDE_MS)
    }

    private fun removePill() {
        mainHandler.removeCallbacks(pillRemovalRunnable)
        ops.removeViewSafe(miniPill)
        miniPill = null
    }

    private fun adjustMediaVolume(stepDelta: Int) {
        val state = volumeController.adjustStreamBySteps(AudioStreamType.MEDIA, stepDelta)
        miniPill?.updateVolume(state.percent, state.isMuted)
    }

    private fun openSettings() {
        // Dismiss before launching so neither the overlay window nor its pending
        // auto-dismiss callback can linger over the Settings screen.
        panelHost.dismiss()
        try {
            // Starting an activity from a foreground service after an overlay
            // user interaction falls under the Android 12+ background-start
            // exemption, but the launch is guarded in case restrictions apply.
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
            )
        } catch (e: ActivityNotFoundException) {
            // MainActivity is unavailable; the panel is already dismissed.
            runCatching { Log.w(TAG, "openSettings: MainActivity not resolvable", e) }
        } catch (e: SecurityException) {
            // Background-start restriction denied the launch.
            runCatching { Log.w(TAG, "openSettings: background activity start denied", e) }
        }
    }

    private fun removeHandles() {
        ops.removeViewSafe(rightHandle)
        ops.removeViewSafe(leftHandle)
        rightHandle = null
        leftHandle = null
        // No handle left to receive IME insets; drop the stale value so the pill
        // and panel are not positioned as if the keyboard were still open.
        imeBottomInsetPx = 0
    }

    companion object {
        private const val TAG = "EdgeOverlayService"
        const val NOTIFICATION_CHANNEL_ID = OverlayNotification.CHANNEL_ID
        private const val PILL_AUTO_HIDE_MS = 1000L
        private const val PANEL_GAP_DP = 8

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
            OverlayNotification.ensureChannel(context)
        }
    }
}
