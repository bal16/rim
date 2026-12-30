package dev.blly.rim.overlay

import android.annotation.SuppressLint
import android.app.ForegroundServiceStartNotAllowedException
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import dev.blly.rim.R
import dev.blly.rim.data.SettingsRepository
import dev.blly.rim.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Quick Settings toggle for the overlay handle.
 *
 * The tile mirrors both the persisted [dev.blly.rim.data.EdgeSettings.enabled]
 * and the live SYSTEM_ALERT_WINDOW grant, so revoking the permission shows the
 * tile inactive even while the stored switch is still on. Changes made from the
 * settings screen call [requestUpdate] to refresh it.
 */
open class EdgeTileService : TileService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val repository by lazy { SettingsRepository.create(applicationContext) }

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        serviceScope.launch {
            val current = repository.settings.first()
            when (resolveTileClickAction(current.enabled, Settings.canDrawOverlays(this@EdgeTileService))) {
                TileClickAction.OPEN_PERMISSIONS -> openPermissionSettings()
                TileClickAction.ENABLE -> setEnabled(true)
                TileClickAction.DISABLE -> setEnabled(false)
            }
        }
    }

    override fun onDestroy() {
        // TileService may be destroyed while a DataStore read is still in flight.
        serviceScope.cancel()
        super.onDestroy()
    }

    private suspend fun setEnabled(enabled: Boolean) {
        repository.updateEnabled(enabled)
        if (enabled) {
            var startFailed = false
            try {
                EdgeOverlayService.start(this)
            } catch (e: ForegroundServiceStartNotAllowedException) {
                // Android 12+ can refuse an FGS start from a background QS tile.
                runCatching {
                    Log.w(TAG, "Foreground overlay service start not allowed; tile stays inactive", e)
                }
                startFailed = true
            } catch (e: SecurityException) {
                // Overlay permission was revoked between the check and the start.
                runCatching { Log.w(TAG, "Overlay permission revoked before overlay service start", e) }
                startFailed = true
            }
            if (startFailed) {
                // Roll back the optimistic write so the tile and stored switch don't
                // claim the overlay is running when no service was started.
                repository.updateEnabled(false)
            }
        } else {
            EdgeOverlayService.stop(this)
        }
        refreshTile()
    }

    private fun refreshTile() {
        serviceScope.launch {
            val settings = repository.settings.first()
            applyTileState(isTileActive(settings.enabled, Settings.canDrawOverlays(this@EdgeTileService)))
        }
    }

    /** Builds the tile appearance separately from the SystemUI binder call. */
    internal fun applyTileState(active: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.qs_tile_label)
        tile.contentDescription = getString(R.string.qs_tile_content_description)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_rim)
        commitTile(tile)
    }

    /**
     * Pushes the tile to SystemUI. Kept overridable so headless tests can inspect
     * the tile without SystemUI's IQSService binder.
     */
    protected open fun commitTile(tile: Tile) {
        tile.updateTile()
    }

    internal fun permissionIntent(): Intent =
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    internal fun permissionPendingIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        permissionIntent(),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Opens MainActivity, where the overlay-permission request flow lives. */
    protected open fun openPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Android 14+ requires a PendingIntent when launching from a collapsed QS tile.
            startActivityAndCollapse(permissionPendingIntent())
        } else {
            startActivityAndCollapseLegacy(permissionIntent())
        }
    }

    // Android 14+ removed the Intent overload; keep it only for API 31-33 where
    // the PendingIntent overload does not exist yet.
    @Suppress("DEPRECATION")
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun startActivityAndCollapseLegacy(intent: Intent) {
        startActivityAndCollapse(intent)
    }

    companion object {
        private const val TAG = "EdgeTileService"

        /** Asks SystemUI to call onStartListening() so the tile re-reads settings. */
        fun requestUpdate(context: Context) {
            TileService.requestListeningState(
                context,
                ComponentName(context, EdgeTileService::class.java),
            )
        }
    }
}

/** Pure tap decisions, kept separate from SystemUI and DataStore bindings. */
internal enum class TileClickAction { ENABLE, DISABLE, OPEN_PERMISSIONS }

internal fun isTileActive(enabled: Boolean, hasOverlayPermission: Boolean): Boolean =
    enabled && hasOverlayPermission

internal fun resolveTileClickAction(enabled: Boolean, hasOverlayPermission: Boolean): TileClickAction =
    when {
        !hasOverlayPermission -> TileClickAction.OPEN_PERMISSIONS
        enabled -> TileClickAction.DISABLE
        else -> TileClickAction.ENABLE
    }
