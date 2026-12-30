package dev.blly.rim.overlay

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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
        onToggleMute: (AudioStreamType) -> Unit = {},
        onDismiss: () -> Unit = {},
        onUserInteraction: () -> Unit = {},
        onOpenSettings: () -> Unit = {},
    ) {
        composeRule.setContent {
            FloatingVolumePanel(
                streams = streams,
                onVolumeChange = { _, _ -> },
                onToggleMute = onToggleMute,
                onUserInteraction = onUserInteraction,
                onDismiss = onDismiss,
                panelStyle = panelStyle,
                onOpenSettings = onOpenSettings,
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
        composeRule.onAllNodesWithText("50%").assertCountEquals(AudioStreamType.entries.size)
        composeRule.onNodeWithContentDescription("Open settings").assertExists()
        composeRule.onNodeWithContentDescription("Collapse volume panel").assertExists()
        composeRule.onNodeWithContentDescription("Dismiss volume panel").assertExists()
    }

    @Test
    fun expandedPanel_openSettingsUsesCallbackAndReportsInteraction() {
        var settingsOpened = false
        var interactions = 0
        setPanel(
            streams(),
            onUserInteraction = { interactions++ },
            onOpenSettings = { settingsOpened = true },
        )

        composeRule.onNodeWithContentDescription("Open settings").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Expand volume panel").performClick()
        interactions = 0
        composeRule.onNodeWithContentDescription("Open settings").performClick()

        assertTrue(settingsOpened)
        assertEquals(1, interactions)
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
    fun liquidGlassStyle_renders() = assertStyleRenders(PanelStyle.LIQUID_GLASS)

    @Test
    fun transparentStyle_renders() = assertStyleRenders(PanelStyle.TRANSPARENT)

    @Test
    fun amoledDarkStyle_renders() = assertStyleRenders(PanelStyle.AMOLED_DARK)

    @Test
    fun tintedStyle_renders() = assertStyleRenders(PanelStyle.TINTED)

    @Test
    fun liquidGlassAppearance_topLitRimSubtleGrainAndLegibleFill() {
        var appearance: PanelAppearance? = null
        composeRule.setContent {
            appearance = PanelStyle.LIQUID_GLASS.appearance()
        }
        composeRule.waitForIdle()

        val glass = requireNotNull(appearance)
        // Color stores 8-bit premultiplied alpha, so 0.68f reads back as ~0.678f.
        assertTrue("glass fill must stay legible in light mode", glass.containerColor.alpha >= 0.67f)
        assertEquals(LiquidGlassTones.CONTAINER_ALPHA, glass.containerColor.alpha, 0.01f)
        assertEquals(0.55f, LiquidGlassTones.RIM_TOP_ALPHA, 0.001f)
        assertEquals(0.04f, LiquidGlassTones.RIM_MID_ALPHA, 0.001f)
        assertEquals(0.18f, LiquidGlassTones.RIM_BOTTOM_ALPHA, 0.001f)
        assertTrue(glass.rimBrush != null)
        assertTrue(glass.sheenBrush != null)
        assertTrue(glass.noiseBrush != null)
    }

    @Test
    fun solidAppearance_hasNoGlassLayers() {
        var appearance: PanelAppearance? = null
        composeRule.setContent {
            appearance = PanelStyle.SOLID.appearance()
        }
        composeRule.waitForIdle()

        val solid = requireNotNull(appearance)
        assertEquals(null, solid.rimBrush)
        assertEquals(null, solid.sheenBrush)
        assertEquals(null, solid.noiseBrush)
    }

    private fun assertStyleRenders(style: PanelStyle) {
        setPanel(streams(), panelStyle = style)
        composeRule.onNodeWithText("50%").assertExists()
        composeRule.onNodeWithContentDescription("Expand volume panel").assertExists()
    }
}
