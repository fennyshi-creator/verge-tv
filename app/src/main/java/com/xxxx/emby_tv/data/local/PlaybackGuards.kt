package com.xxxx.emby_tv.data.local

/**
 * Playback correction used to force a server transcode. Servers that return
 * no TranscodingUrl then left playback spinning. The control is hidden, and
 * any previously saved transcode choice is turned off the next time
 * preferences are opened.
 */
object PlaybackGuards {
    const val CORRECTION_OFF = 0

    fun correctionOnStartup(stored: Int): Int = CORRECTION_OFF
}
