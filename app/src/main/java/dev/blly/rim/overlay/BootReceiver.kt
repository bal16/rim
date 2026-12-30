package dev.blly.rim.overlay

import android.app.ForegroundServiceStartNotAllowedException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import dev.blly.rim.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Restarts the overlay after a boot or an app update when the user opted in.
 *
 * The settings read is asynchronous, so [goAsync] keeps the broadcast alive
 * until the short-lived IO coroutine finishes.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> Unit
            else -> return
        }
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsRepository.create(context).settings.first()
                if (!settings.enabled ||
                    !settings.startOnBoot ||
                    !Settings.canDrawOverlays(context)
                ) {
                    return@launch
                }
                try {
                    EdgeOverlayService.start(context)
                } catch (e: ForegroundServiceStartNotAllowedException) {
                    // Android 12+ can still refuse a background FGS start; the
                    // user simply gets no handle until the app is opened again.
                    Log.w(TAG, "Boot overlay service start not allowed", e)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        private const val TAG = "BootReceiver"
    }
}
