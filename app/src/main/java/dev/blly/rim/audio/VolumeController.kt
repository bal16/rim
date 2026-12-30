package dev.blly.rim.audio

import android.media.AudioManager
import android.util.Log

/** Narrow seam over [AudioManager] so volume logic can be unit-tested without an Android runtime. */
internal interface VolumeBackend {
    fun getStreamVolume(stream: AudioStreamType): Int
    fun getStreamMinVolume(stream: AudioStreamType): Int
    fun getStreamMaxVolume(stream: AudioStreamType): Int
    fun setStreamVolume(stream: AudioStreamType, index: Int, showSystemUi: Boolean)
    fun isStreamMute(stream: AudioStreamType): Boolean
}

/** Production [VolumeBackend] that forwards every call to the platform [AudioManager]. */
private class AndroidVolumeBackend(private val audioManager: AudioManager) : VolumeBackend {

    override fun getStreamVolume(stream: AudioStreamType): Int =
        audioManager.getStreamVolume(stream.androidStream)

    override fun getStreamMinVolume(stream: AudioStreamType): Int =
        audioManager.getStreamMinVolume(stream.androidStream)

    override fun getStreamMaxVolume(stream: AudioStreamType): Int =
        audioManager.getStreamMaxVolume(stream.androidStream)

    override fun setStreamVolume(stream: AudioStreamType, index: Int, showSystemUi: Boolean) {
        audioManager.setStreamVolume(
            stream.androidStream,
            index,
            if (showSystemUi) AudioManager.FLAG_SHOW_UI else 0,
        )
    }

    override fun isStreamMute(stream: AudioStreamType): Boolean =
        audioManager.isStreamMute(stream.androidStream)
}

/**
 * Volume read/write logic for the overlay.
 *
 * Remembers the last audible level per stream so unmuting restores what the user had,
 * and swallows [SecurityException] because Do Not Disturb may forbid ringer or
 * notification changes even for a foreground app.
 */
class VolumeController internal constructor(private val backend: VolumeBackend) {

    /** Convenience constructor for production use. */
    constructor(audioManager: AudioManager) : this(AndroidVolumeBackend(audioManager))

    private val lastAudibleLevels = mutableMapOf<AudioStreamType, Int>()

    /** Reads the current window and mute state of [stream]. */
    fun getStreamState(stream: AudioStreamType): StreamVolumeState {
        val min = backend.getStreamMinVolume(stream)
        val max = backend.getStreamMaxVolume(stream)
        val current = backend.getStreamVolume(stream)
        return StreamVolumeState(
            stream = stream,
            current = current,
            min = min,
            max = max,
            isMuted = backend.isStreamMute(stream) || current <= min,
        )
    }

    /** Snapshot of every supported stream, keyed by [AudioStreamType]. */
    fun getAllStreamStates(): Map<AudioStreamType, StreamVolumeState> =
        AudioStreamType.entries.associateWith { stream -> getStreamState(stream) }

    /**
     * Sets [stream] to [level], clamped into the stream's window.
     *
     * A rejected write (Do Not Disturb) is ignored and the actual state is returned,
     * so callers always render what the device really did.
     */
    fun setStreamVolume(
        stream: AudioStreamType,
        level: Int,
        showSystemUi: Boolean = false,
    ): StreamVolumeState {
        val min = backend.getStreamMinVolume(stream)
        val max = backend.getStreamMaxVolume(stream)
        val target = level.coerceIn(min, max)
        try {
            backend.setStreamVolume(stream, target, showSystemUi)
            if (target > min) lastAudibleLevels[stream] = target
        } catch (e: SecurityException) {
            // DND can block ringer/notification writes; report the unchanged state instead of crashing.
            runCatching { Log.w(TAG, "DND blocked volume write for $stream", e) }
        }
        return getStreamState(stream)
    }

    /** Moves [stream] by [stepDelta] volume steps, clamped by [setStreamVolume]. */
    fun adjustStreamBySteps(
        stream: AudioStreamType,
        stepDelta: Int,
        showSystemUi: Boolean = false,
    ): StreamVolumeState =
        setStreamVolume(stream, getStreamState(stream).current + stepDelta, showSystemUi)

    /**
     * Mutes [stream], or restores the last audible level when it is already muted.
     *
     * Without a remembered level the restore lands at roughly a third of the window,
     * always at least one step above the minimum so "unmute" is never silent.
     */
    fun toggleMute(stream: AudioStreamType): StreamVolumeState {
        val state = getStreamState(stream)
        if (state.isMuted || state.current <= state.min) {
            if (state.max <= state.min) return state
            val remembered = lastAudibleLevels[stream]
                ?: ((state.max - state.min) / 3 + state.min)
            return setStreamVolume(stream, remembered.coerceIn(state.min + 1, state.max))
        }
        lastAudibleLevels[stream] = state.current
        return setStreamVolume(stream, state.min)
    }

    private companion object {
        private const val TAG = "VolumeController"
    }
}
