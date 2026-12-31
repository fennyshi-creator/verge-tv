package com.xxxx.emby_tv.ui.player

/**
 * Position kept when playback leaves the screen. A saved point wins.
 * Zero is used only when nothing was playing yet.
 */
object PlaybackBackground {
    fun resumePositionMs(savedMs: Long, fallbackMs: Long): Long {
        val saved = savedMs.coerceAtLeast(0L)
        if (saved > 0L) return saved
        return fallbackMs.coerceAtLeast(0L)
    }

    fun rememberPositionMs(playerMs: Long, shownMs: Long): Long {
        val player = playerMs.coerceAtLeast(0L)
        if (player > 0L) return player
        return shownMs.coerceAtLeast(0L)
    }
}
