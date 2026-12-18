package dev.blly.rim.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.blly.rim.ui.screens.SettingsScreen
import dev.blly.rim.ui.theme.EdgeVolTheme

/**
 * Launcher activity. Hosts the settings screen; all state wiring lives in
 * [SettingsScreen], the stateless rendering in `SettingsContent`.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EdgeVolTheme {
                SettingsScreen()
            }
        }
    }
}
