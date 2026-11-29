package com.xxxx.emby_tv.ui.player

/**
 * An engine-create failure means the video output never existed.
 * Reopening for PCM or software decode calls the same native setup and spins.
 */
object PlaybackErrorPolicy {
    const val ENGINE_CREATE = "engine-create"
    const val VIDEO_DECODE = "video-decode"
    const val AUDIO_RELEASE = "audio-release"
    const val AUDIO_PASSTHROUGH = "audio-passthrough"

    fun stopsWithoutReopen(message: String): Boolean =
        message.startsWith(ENGINE_CREATE) ||
            message.startsWith(VIDEO_DECODE) ||
            message.startsWith(AUDIO_RELEASE) ||
            message.startsWith(AUDIO_PASSTHROUGH)

    /**
     * The device rejected the audio output. A read, timeout, or buffer
     * stall is not one of these, and must not flip passthrough off.
     */
    fun isAudioDeviceFailure(message: String): Boolean {
        if (message.startsWith(AUDIO_PASSTHROUGH)) return true
        val lower = message.lowercase()
        return lower.contains("audio-device") ||
            lower.contains("audiotrack") ||
            lower.contains("dead_object") ||
            lower.contains("audio open failed") ||
            lower.contains("audio-open")
    }

    /** Network, read, and buffer failures reopen in the audio mode already playing. */
    fun resumesSameAudioMode(message: String): Boolean =
        !stopsWithoutReopen(message) && !isAudioDeviceFailure(message)

    /** Milliseconds the engine thread actually waited, when the message recorded it. */
    fun waitedMs(message: String): Long? {
        val marker = "waitedMs="
        val start = message.indexOf(marker)
        if (start < 0) return null
        val digits = message.substring(start + marker.length).takeWhile { it.isDigit() }
        return digits.toLongOrNull()
    }
}
