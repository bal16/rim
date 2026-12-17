package com.vol.edge.overlay

import android.app.Service
import android.content.Intent
import android.os.IBinder

/**
 * Foreground service that hosts the always-on edge overlay views and the on-demand
 * volume panel.
 *
 * Scaffold only: the overlay lifecycle, notification and view wiring arrive in a
 * later phase. A bound client is not part of the design, hence the null binder.
 */
class EdgeOverlayService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null
}
