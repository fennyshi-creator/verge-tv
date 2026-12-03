package com.xxxx.emby_tv.ui.player

/**
 * A rebuild during a seek, or an audio-mode switch, must not open at 0
 * when the player has already accepted a later position.
 */
object PlaybackResume {
    fun startMs(
        requestedMs: Long,
        stableMs: Long,
        acceptedSeekMs: Long,
        sameItem: Boolean,
    ): Long {
        if (!sameItem) return requestedMs.coerceAtLeast(0L)
        val ask = requestedMs.coerceAtLeast(0L)
        if (acceptedSeekMs >= 1_000L && ask + 2_000L < acceptedSeekMs) return acceptedSeekMs
        if (ask < 1_000L && stableMs >= 1_000L) return stableMs
        return ask
    }
}
