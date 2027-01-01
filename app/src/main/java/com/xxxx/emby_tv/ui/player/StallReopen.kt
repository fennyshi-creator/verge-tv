package com.xxxx.emby_tv.ui.player

/** Elapsed time since seekTo, until the displayed-frame count changes. */
data class SeekPictureWait(
    val waiting: Boolean,
    val elapsedMs: Long,
)

/**
 * A frozen playback clock is not enough to tear the player down while
 * the display is still receiving frames. Mid-play freezes and a seek
 * that never shows a new picture both wait [WAIT_MS] before one reopen.
 */
object StallReopen {
    const val WAIT_MS = 6_000L
    /** Picture stuck while the audio clock still moves. Shorter than a reopen. */
    const val PICTURE_HOLD_MS = 700L

    /**
     * A hold pauses the engine, so the frame counter cannot advance.
     * End the hold after [PICTURE_HOLD_MS] and let playback show whether
     * the picture can continue. Do not wait for a new frame while paused.
     */
    fun pictureHoldCanResume(heldMs: Long): Boolean = heldMs >= PICTURE_HOLD_MS

    /**
     * Audio clock moved and the picture did not. Hold both in the existing
     * pause path. This is not a reopen, and it does not run during seek,
     * user pause, or an ordinary buffer wait.
     */
    fun pictureHold(
        framesAdvanced: Boolean,
        clockAdvanced: Boolean,
        frozenLongEnough: Boolean,
        playRequested: Boolean,
        userPaused: Boolean,
        seeking: Boolean,
        buffering: Boolean,
        hasPicture: Boolean,
    ): Boolean {
        if (!playRequested || userPaused || seeking || buffering || !hasPicture) return false
        if (framesAdvanced || !clockAdvanced) return false
        return frozenLongEnough
    }

    fun shouldReopen(
        clockAdvanced: Boolean,
        framesAdvanced: Boolean,
        stalledLongEnough: Boolean,
        retriesRemaining: Boolean,
        waitingForData: Boolean = false,
    ): Boolean = !waitingForData && stalledLongEnough && retriesRemaining && !clockAdvanced && !framesAdvanced

    /** After a seek, reopen only when 6 seconds pass with no new picture. */
    fun seekWaitReopens(
        elapsedMs: Long,
        newPicture: Boolean,
        retriesRemaining: Boolean,
        playRequested: Boolean,
        userPaused: Boolean,
    ): Boolean {
        if (!playRequested || userPaused || newPicture) return false
        return elapsedMs >= WAIT_MS && retriesRemaining
    }
}
