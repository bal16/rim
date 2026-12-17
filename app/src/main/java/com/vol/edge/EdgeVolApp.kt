package com.vol.edge

import android.app.Application

/**
 * Application entry point.
 *
 * Kept intentionally empty for now; process-wide singletons (settings repository,
 * volume controller) will be wired here as later phases land.
 */
class EdgeVolApp : Application()
