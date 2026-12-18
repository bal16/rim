package dev.blly.rim.overlay

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import dev.blly.rim.audio.AudioStreamType
import dev.blly.rim.audio.StreamVolumeState
import dev.blly.rim.ui.theme.EdgeVolTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Gesture tests for the Canvas slider: vertical position must map to volume
 * level (top = max, bottom = min) and a degenerate range must never emit.
 */
@RunWith(RobolectricTestRunner::class)
class VerticalVolumeSliderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val density: Float
        get() = RuntimeEnvironment.getApplication().resources.displayMetrics.density

    private fun setSlider(state: StreamVolumeState, values: MutableList<Int>) {
        composeRule.setContent {
            EdgeVolTheme {
                VerticalVolumeSlider(
                    state = state,
                    onValueChange = { values += it },
                    onUserInteraction = {},
                    modifier = Modifier.size(48.dp, 160.dp),
                )
            }
        }
    }

    @Test
    fun swipeUpReachesNearMaxAndSwipeDownReturnsNearMin() {
        val values = mutableListOf<Int>()
        val state = StreamVolumeState(AudioStreamType.MEDIA, current = 5, min = 0, max = 10, isMuted = false)
        setSlider(state, values)
        val x = 24f * density

        composeRule.onRoot().performTouchInput {
            swipe(start = Offset(x, 150f * density), end = Offset(x, 8f * density))
        }
        assertTrue("expected swipe up to reach near max, was $values", values.last() >= 9)

        values.clear()
        composeRule.onRoot().performTouchInput {
            swipe(start = Offset(x, 8f * density), end = Offset(x, 150f * density))
        }
        assertTrue("expected swipe down to return near min, was $values", values.last() <= 1)
    }

    @Test
    fun zeroRangeSlider_swipeEmitsNothing() {
        val values = mutableListOf<Int>()
        val state = StreamVolumeState(AudioStreamType.MEDIA, current = 10, min = 10, max = 10, isMuted = false)
        setSlider(state, values)
        val x = 24f * density

        composeRule.onRoot().performTouchInput {
            swipe(start = Offset(x, 150f * density), end = Offset(x, 8f * density))
        }
        assertTrue("expected no emissions for degenerate range, was $values", values.isEmpty())
    }
}
