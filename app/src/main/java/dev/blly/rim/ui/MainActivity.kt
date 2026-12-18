package dev.blly.rim.ui

import android.app.ForegroundServiceStartNotAllowedException
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.blly.rim.data.EdgeSettings
import dev.blly.rim.data.SettingsRepository
import dev.blly.rim.overlay.EdgeOverlayService
import dev.blly.rim.ui.screens.SettingsScreen
import dev.blly.rim.ui.theme.EdgeVolTheme
import kotlinx.coroutines.launch

/**
 * Launcher activity.
 *
 * Hosts the settings and permission onboarding UI. Permission state is re-read on
 * every ON_RESUME because overlay access is granted in a separate Android Settings
 * screen and can change while this activity is in the background.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EdgeVolTheme {
                SettingsRoute()
            }
        }
    }
}

@Composable
private fun SettingsRoute() {
    val context = LocalContext.current
    val repository = remember { SettingsRepository.create(context) }
    val scope = rememberCoroutineScope()
    val settings by repository.settings.collectAsState(initial = EdgeSettings())

    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var resumeCount by remember { mutableIntStateOf(0) }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { hasOverlayPermission = Settings.canDrawOverlays(context) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
                resumeCount++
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

    SettingsScreen(
        settings = settings,
        hasOverlayPermission = hasOverlayPermission,
        onRequestOverlayPermission = {
            overlayPermissionLauncher.launch(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}"),
                ),
            )
        },
        onToggleEnabled = { enabled ->
            scope.launch {
                repository.updateEnabled(enabled)
                if (enabled) startOverlayService(context) else EdgeOverlayService.stop(context)
            }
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
    } catch (_: ForegroundServiceStartNotAllowedException) {
        // Android 12+ can refuse a foreground-service start from the background;
        // the next ON_RESUME retries.
    } catch (_: SecurityException) {
        // Overlay permission was revoked between the check and the start.
    }
}
