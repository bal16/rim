package dev.blly.rim

import android.app.Application

/**
 * Application entry point.
 *
 * State is owned by [dev.blly.rim.data.SettingsRepository]'s app-wide DataStore
 * delegate and by the components that need it, so there is nothing to wire here.
 */
class EdgeVolApp : Application()
