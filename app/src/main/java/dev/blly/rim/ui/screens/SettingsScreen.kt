package dev.blly.rim.ui.screens

import android.app.ForegroundServiceStartNotAllowedException
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.blly.rim.data.EdgeSettings
import dev.blly.rim.data.SettingsRepository
import dev.blly.rim.overlay.EdgeOverlayService
import dev.blly.rim.overlay.EdgeTileService
import dev.blly.rim.ui.screens.components.OverlayPermissionDialog
import kotlinx.coroutines.launch

/**
 * Stateful settings entry point.
 *
 * Wires [SettingsRepository] and the overlay-permission state to the stateless
 * [SettingsContent]. Permission state is re-read on every ON_RESUME because
 * overlay access is granted in a separate Android Settings screen and can
 * change while this screen is in the background.
 */
@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repository = remember { SettingsRepository.create(context) }
    val scope = rememberCoroutineScope()
    val settings by repository.settings.collectAsStateWithLifecycle(initialValue = EdgeSettings())

    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var resumeCount by remember { mutableIntStateOf(0) }
    var showOverlayPermissionDialog by remember { mutableStateOf(false) }
    var pendingOverlayGrant by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, scope) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = Settings.canDrawOverlays(context)
                hasOverlayPermission = granted
                resumeCount++
                // Only a grant requested through our dialog auto-enables;
                // returning without granting clears the pending request so a
                // later external grant cannot flip the switch unexpectedly.
                if (pendingOverlayGrant) {
                    pendingOverlayGrant = false
                    if (granted) {
                        scope.launch {
                            repository.updateEnabled(true)
                            startOverlayService(context)
                            EdgeTileService.requestUpdate(context)
                        }
                    }
                }
                // Refresh on every resume so the tile also catches permission
                // changes made in Android Settings while the app was backgrounded.
                EdgeTileService.requestUpdate(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Restarts a service the OS killed while the app was backgrounded, and covers
    // the first DataStore emission after launch. start() is harmless when the
    // service is already running.
    LaunchedEffect(settings.enabled, hasOverlayPermission, resumeCount) {
        if (settings.enabled && hasOverlayPermission) {
            startOverlayService(context)
        }
    }

    SettingsContent(
        settings = settings,
        hasOverlayPermission = hasOverlayPermission,
        modifier = modifier,
        onRequestOverlayPermission = { showOverlayPermissionDialog = true },
        onToggleEnabled = { enabled ->
            scope.launch {
                repository.updateEnabled(enabled)
                if (enabled) startOverlayService(context) else EdgeOverlayService.stop(context)
                EdgeTileService.requestUpdate(context)
            }
        },
        onPanelEnabledChange = { enabled ->
            scope.launch { repository.updatePanelEnabled(enabled) }
        },
        onSelectEdgeSide = { side -> scope.launch { repository.updateEdgeSide(side) } },
        onSelectHandleStyle = { style -> scope.launch { repository.updateHandleStyle(style) } },
        onSelectPanelStyle = { style -> scope.launch { repository.updatePanelStyle(style) } },
        onVerticalPositionChange = { percent ->
            scope.launch { repository.updateVerticalPositionPercent(percent) }
        },
        onHandleHeightChange = { heightDp ->
            scope.launch { repository.updateHandleHeightDp(heightDp) }
        },
        onHandleWidthChange = { widthDp ->
            scope.launch { repository.updateHandleWidthDp(widthDp) }
        },
        onHandleOpacityChange = { opacity ->
            scope.launch { repository.updateHandleOpacity(opacity) }
        },
        onDragSensitivityChange = { dpPerStep ->
            scope.launch { repository.updateDragSensitivityDpPerStep(dpPerStep) }
        },
        onAutoDismissChange = { dismissMs ->
            scope.launch { repository.updateAutoDismissMs(dismissMs) }
        },
        onHapticsChange = { enabled ->
            scope.launch { repository.updateHapticsEnabled(enabled) }
        },
        onAutoHideLandscapeChange = { enabled ->
            scope.launch { repository.updateAutoHideInLandscape(enabled) }
        },
        onStartOnBootChange = { enabled ->
            scope.launch { repository.updateStartOnBoot(enabled) }
        },
        onOpenNotificationChannelSettings = {
            openNotificationChannelSettings(context)
        },
    )

    if (showOverlayPermissionDialog) {
        OverlayPermissionDialog(
            onConfirm = {
                showOverlayPermissionDialog = false
                pendingOverlayGrant = openOverlayPermissionSettings(context)
            },
            onDismiss = { showOverlayPermissionDialog = false },
        )
    }
}

/**
 * Opens Android's overlay-permission screen, falling back through progressively
 * more generic Settings screens because some Pixel/OEM builds reject the
 * package-URI variant of [Settings.ACTION_MANAGE_OVERLAY_PERMISSION].
 *
 * Returns whether a Settings screen was launched so a failed launch cannot
 * leave a pending auto-enable behind.
 */
internal fun openOverlayPermissionSettings(
    context: Context,
    launch: (Intent) -> Unit = { context.startActivity(it) },
): Boolean {
    val packageUri = Uri.parse("package:${context.packageName}")
    val candidates = listOf(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri),
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri),
    )
    for (intent in candidates) {
        try {
            launch(intent)
            return true
        } catch (e: ActivityNotFoundException) {
            // Android Settings actions differ across OEM builds; try the next one.
            Log.w(TAG, "Settings intent not resolvable: ${intent.action}", e)
        }
    }
    return false
}

/**
 * Opens the EdgeVol notification channel. Some OEM builds drop the
 * channel-specific screen, so fall back to the app notification settings.
 */
private fun openNotificationChannelSettings(context: Context) {
    val channelIntent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        putExtra(Settings.EXTRA_CHANNEL_ID, EdgeOverlayService.NOTIFICATION_CHANNEL_ID)
    }
    try {
        EdgeOverlayService.ensureNotificationChannel(context)
        context.startActivity(channelIntent)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            },
        )
    }
}

private fun startOverlayService(context: Context) {
    try {
        EdgeOverlayService.start(context)
    } catch (e: ForegroundServiceStartNotAllowedException) {
        // Android 12+ can refuse a foreground-service start from the background;
        // the next ON_RESUME retries.
        Log.w(TAG, "Foreground overlay service start not allowed from settings", e)
    } catch (e: SecurityException) {
        // Overlay permission was revoked between the check and the start.
        Log.w(TAG, "Overlay permission revoked before overlay service start", e)
    }
}

private const val TAG = "SettingsScreen"
