package dev.blly.rim.overlay

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.blly.rim.audio.AudioStreamType
import dev.blly.rim.audio.StreamVolumeState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Characterization tests for the floating panel: they lock the compact ->
 * expanded flow and mute wiring so splitting the panel into component files
 * cannot silently change behavior.
 */
@RunWith(RobolectricTestRunner::class)
class FloatingVolumePanelTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun compactPanelShowsPercentMuteUsesCallbackAndExpandShowsAllStreams() {
        val streams = AudioStreamType.entries.associateWith { stream ->
            StreamVolumeState(stream = stream, current = 5, min = 0, max = 10, isMuted = false)
        }
        var mutedStream: AudioStreamType? = null
        composeRule.setContent {
            FloatingVolumePanel(
                streams = streams,
                onVolumeChange = { _, _ -> },
                onToggleMute = { mutedStream = it },
                onUserInteraction = {},
                onDismiss = {},
            )
        }

        composeRule.onNodeWithText("50%").assertExists()
        composeRule.onNodeWithContentDescription("Mute media").performClick()
        assertEquals(AudioStreamType.MEDIA, mutedStream)

        composeRule.onNodeWithContentDescription("Expand volume panel").performClick()
        composeRule.onNodeWithText("Volume").assertExists()
        composeRule.onNodeWithContentDescription("Collapse volume panel").assertExists()
        composeRule.onNodeWithContentDescription("Dismiss volume panel").assertExists()
    }
}
