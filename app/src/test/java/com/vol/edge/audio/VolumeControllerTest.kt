package com.vol.edge.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeControllerTest {

    private class FakeVolumeBackend : VolumeBackend {
        val volumes = mutableMapOf<AudioStreamType, Int>()
        val minVolumes = mutableMapOf<AudioStreamType, Int>()
        val maxVolumes = mutableMapOf<AudioStreamType, Int>()
        val mutedStreams = mutableSetOf<AudioStreamType>()
        val setCalls = mutableListOf<Triple<AudioStreamType, Int, Boolean>>()

        var securityExceptionOnSet = false

        override fun getStreamVolume(stream: AudioStreamType): Int = volumes[stream] ?: 0

        override fun getStreamMinVolume(stream: AudioStreamType): Int = minVolumes[stream] ?: 0

        override fun getStreamMaxVolume(stream: AudioStreamType): Int = maxVolumes[stream] ?: 10

        override fun setStreamVolume(stream: AudioStreamType, index: Int, showSystemUi: Boolean) {
            if (securityExceptionOnSet) throw SecurityException("Do Not Disturb blocks this stream")
            setCalls += Triple(stream, index, showSystemUi)
            volumes[stream] = index
        }

        override fun isStreamMute(stream: AudioStreamType): Boolean = stream in mutedStreams
    }

    private val backend = FakeVolumeBackend()
    private val controller = VolumeController(backend)

    @Test
    fun percent_isZeroWhenStreamHasNoVolumeWindow() {
        val state = StreamVolumeState(
            stream = AudioStreamType.MEDIA,
            current = 5,
            min = 5,
            max = 5,
            isMuted = false,
        )

        assertEquals(0, state.percent)
    }

    @Test
    fun percent_scalesLevelAcrossWindowAndClamps() {
        assertEquals(50, StreamVolumeState(AudioStreamType.MEDIA, 5, 0, 10, false).percent)
        assertEquals(30, StreamVolumeState(AudioStreamType.MEDIA, 3, 0, 10, false).percent)
        assertEquals(100, StreamVolumeState(AudioStreamType.MEDIA, 15, 0, 10, false).percent)
        assertEquals(0, StreamVolumeState(AudioStreamType.MEDIA, -2, 0, 10, false).percent)
    }

    @Test
    fun setStreamVolume_clampsLevelIntoStreamWindow() {
        val tooHigh = controller.setStreamVolume(AudioStreamType.MEDIA, 99)
        assertEquals(10, tooHigh.current)
        assertEquals(10, backend.volumes[AudioStreamType.MEDIA])

        val tooLow = controller.setStreamVolume(AudioStreamType.MEDIA, -5)
        assertEquals(0, tooLow.current)
        assertEquals(0, backend.volumes[AudioStreamType.MEDIA])
    }

    @Test
    fun setStreamVolume_forwardsShowSystemUiFlag() {
        controller.setStreamVolume(AudioStreamType.MEDIA, 4, showSystemUi = true)

        assertEquals(Triple(AudioStreamType.MEDIA, 4, true), backend.setCalls.single())
    }

    @Test
    fun adjustStreamBySteps_movesByDeltaAndClamps() {
        backend.volumes[AudioStreamType.MEDIA] = 5

        assertEquals(8, controller.adjustStreamBySteps(AudioStreamType.MEDIA, 3).current)
        assertEquals(10, controller.adjustStreamBySteps(AudioStreamType.MEDIA, 99).current)
        assertEquals(4, controller.adjustStreamBySteps(AudioStreamType.MEDIA, -6).current)
    }

    @Test
    fun toggleMute_mutesAndRestoresRememberedLevel() {
        backend.volumes[AudioStreamType.MEDIA] = 7

        val muted = controller.toggleMute(AudioStreamType.MEDIA)
        assertEquals(0, muted.current)
        assertTrue(muted.isMuted)

        val restored = controller.toggleMute(AudioStreamType.MEDIA)
        assertEquals(7, restored.current)
        assertFalse(restored.isMuted)
    }

    @Test
    fun toggleMute_fallsBackToThirdOfWindowWhenNothingWasRemembered() {
        backend.maxVolumes[AudioStreamType.ALARM] = 12
        backend.volumes[AudioStreamType.ALARM] = 0

        val restored = controller.toggleMute(AudioStreamType.ALARM)

        assertEquals(4, restored.current)
    }

    @Test
    fun toggleMute_fallbackNeverRestoresToMinimum() {
        backend.maxVolumes[AudioStreamType.RING] = 1
        backend.volumes[AudioStreamType.RING] = 0

        val restored = controller.toggleMute(AudioStreamType.RING)

        assertEquals(1, restored.current)
    }

    @Test
    fun setStreamVolume_survivesSecurityExceptionFromDnd() {
        backend.volumes[AudioStreamType.RING] = 3
        backend.securityExceptionOnSet = true

        val state = controller.setStreamVolume(AudioStreamType.RING, 7)

        assertEquals(3, state.current)
        assertTrue(backend.setCalls.isEmpty())
    }

    @Test
    fun toggleMute_survivesSecurityExceptionFromDnd() {
        backend.volumes[AudioStreamType.RING] = 3
        backend.securityExceptionOnSet = true

        val state = controller.toggleMute(AudioStreamType.RING)

        assertEquals(3, state.current)
    }

    @Test
    fun getAllStreamStates_coversEverySupportedStream() {
        val states = controller.getAllStreamStates()

        assertEquals(AudioStreamType.entries.toSet(), states.keys)
    }
}
