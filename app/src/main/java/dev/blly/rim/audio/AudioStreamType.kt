package dev.blly.rim.audio

import android.media.AudioManager
import kotlin.math.roundToInt

/** Audio streams EdgeVol can control, each mapped to its [AudioManager] constant. */
enum class AudioStreamType(val androidStream: Int) {
    MEDIA(AudioManager.STREAM_MUSIC),
    RING(AudioManager.STREAM_RING),
    ALARM(AudioManager.STREAM_ALARM),
    NOTIFICATION(AudioManager.STREAM_NOTIFICATION),
}

/** Snapshot of one stream's volume window and mute state. */
data class StreamVolumeState(
    val stream: AudioStreamType,
    val current: Int,
    val min: Int,
    val max: Int,
    val isMuted: Boolean,
) {
    /** Current level as 0..100; a stream without a usable window reports 0 instead of dividing by zero. */
    val percent: Int
        get() {
            if (max <= min) return 0
            return ((current - min) * 100f / (max - min)).roundToInt().coerceIn(0, 100)
        }
}
