package dev.blly.rim.overlay

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.blly.rim.audio.AudioStreamType
import dev.blly.rim.audio.StreamVolumeState
import dev.blly.rim.data.PanelStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    private fun streams(mediaMuted: Boolean = false): Map<AudioStreamType, StreamVolumeState> =
        AudioStreamType.entries.associateWith { stream ->
            StreamVolumeState(
                stream = stream,
                current = 5,
                min = 0,
                max = 10,
                isMuted = mediaMuted && stream == AudioStreamType.MEDIA,
            )
        }

    private fun setPanel(
        streams: Map<AudioStreamType, StreamVolumeState>,
        panelStyle: PanelStyle = PanelStyle.SOLID,
        crossWindowBlurEnabled: Boolean = false,
        onToggleMute: (AudioStreamType) -> Unit = {},
        onDismiss: () -> Unit = {},
    ) {
        composeRule.setContent {
            FloatingVolumePanel(
                streams = streams,
                onVolumeChange = { _, _ -> },
                onToggleMute = onToggleMute,
                onUserInteraction = {},
                onDismiss = onDismiss,
                panelStyle = panelStyle,
                crossWindowBlurEnabled = crossWindowBlurEnabled,
            )
        }
    }

    @Test
    fun compactPanelShowsPercentMuteUsesCallbackAndExpandShowsAllStreams() {
        var mutedStream: AudioStreamType? = null
        setPanel(streams(), onToggleMute = { mutedStream = it })

        composeRule.onNodeWithText("50%").assertExists()
        composeRule.onNodeWithContentDescription("Mute media").performClick()
        assertEquals(AudioStreamType.MEDIA, mutedStream)

        composeRule.onNodeWithContentDescription("Expand volume panel").performClick()
        composeRule.onNodeWithText("Volume").assertExists()
        composeRule.onNodeWithContentDescription("Collapse volume panel").assertExists()
        composeRule.onNodeWithContentDescription("Dismiss volume panel").assertExists()
    }

    @Test
    fun mutedMedia_showsUnmuteAndUsesCallback() {
        var mutedStream: AudioStreamType? = null
        setPanel(streams(mediaMuted = true), onToggleMute = { mutedStream = it })

        composeRule.onNodeWithContentDescription("Mute media").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Unmute media").performClick()
        assertEquals(AudioStreamType.MEDIA, mutedStream)
    }

    @Test
    fun collapseReturnsToCompactAndDismissUsesCallback() {
        var dismissed = false
        setPanel(streams(), onDismiss = { dismissed = true })

        composeRule.onNodeWithContentDescription("Expand volume panel").performClick()
        composeRule.onNodeWithContentDescription("Collapse volume panel").performClick()
        composeRule.onNodeWithContentDescription("Mute media").assertExists()
        composeRule.onNodeWithText("Volume").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Expand volume panel").performClick()
        composeRule.onNodeWithContentDescription("Dismiss volume panel").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun missingMediaStream_rendersNothing() {
        setPanel(emptyMap())
        composeRule.onNodeWithText("50%").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Mute media").assertDoesNotExist()
    }

    @Test
    fun liquidGlassStyle_withBlur_renders() = assertStyleRenders(PanelStyle.LIQUID_GLASS, true)

    @Test
    fun liquidGlassStyle_withoutBlur_renders() = assertStyleRenders(PanelStyle.LIQUID_GLASS, false)

    @Test
    fun transparentStyle_renders() = assertStyleRenders(PanelStyle.TRANSPARENT, false)

    @Test
    fun amoledDarkStyle_renders() = assertStyleRenders(PanelStyle.AMOLED_DARK, false)

    @Test
    fun tintedStyle_renders() = assertStyleRenders(PanelStyle.TINTED, false)

    private fun assertStyleRenders(style: PanelStyle, blurEnabled: Boolean) {
        setPanel(streams(), panelStyle = style, crossWindowBlurEnabled = blurEnabled)
        composeRule.onNodeWithText("50%").assertExists()
        composeRule.onNodeWithContentDescription("Expand volume panel").assertExists()
    }
}
