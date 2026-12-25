package dev.blly.rim.ui.screens.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/**
 * Prepares the user for Android's overlay-permission screen.
 *
 * On Pixel and OEM builds, "Rim" is not always visible at the top of the
 * "Display over other apps" list, so dismissing this dialog without launching
 * Settings avoids sending the user to a confusing screen by accident.
 */
@Composable
internal fun OverlayPermissionDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Display Over Other Apps") },
        text = {
            Text(
                "Rim needs this permission to draw the edge volume handle and " +
                    "floating panel over other apps. In the next screen, you may " +
                    "need to scroll the \"Display over other apps\" list to find \"Rim\".",
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Open Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
