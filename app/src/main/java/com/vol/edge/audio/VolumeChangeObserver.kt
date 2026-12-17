package com.vol.edge.audio

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings

/**
 * Reports system volume changes by watching [Settings.System].
 *
 * The `VOLUME_CHANGED_ACTION` broadcast would be the direct signal, but it is hidden
 * platform API that apps cannot rely on across releases; the Settings provider is the
 * stable public surface. Descendant notifications are required because each stream
 * lives in its own `volume_<stream>` row.
 */
class VolumeChangeObserver(
    context: Context,
    private val onVolumeChanged: () -> Unit,
) {

    private val contentResolver = context.applicationContext.contentResolver
    private var started = false

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            onVolumeChanged()
        }
    }

    /** Starts watching; safe to call repeatedly. */
    fun start() {
        if (started) return
        contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        started = true
    }

    /** Stops watching; safe to call repeatedly. */
    fun stop() {
        if (!started) return
        contentResolver.unregisterContentObserver(observer)
        started = false
    }
}
