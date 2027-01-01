package com.xxxx.emby_tv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackBackgroundTest {
    @Test
    fun resumeUsesTheSavedPositionRatherThanZero() {
        assertEquals(125_000L, PlaybackBackground.resumePositionMs(125_000L, 0L))
        assertEquals(40_000L, PlaybackBackground.resumePositionMs(0L, 40_000L))
        assertEquals(0L, PlaybackBackground.resumePositionMs(0L, 0L))
        assertEquals(90_000L, PlaybackBackground.rememberPositionMs(90_000L, 10_000L))
        assertEquals(10_000L, PlaybackBackground.rememberPositionMs(0L, 10_000L))
    }

    @Test
    fun pictureHoldWaitsForAFrozenPictureWhileTheClockMoves() {
        assertTrue(
            StallReopen.pictureHold(
                framesAdvanced = false,
                clockAdvanced = true,
                frozenLongEnough = true,
                playRequested = true,
                userPaused = false,
                seeking = false,
                buffering = false,
                hasPicture = true,
            ),
        )
        assertFalse(
            StallReopen.pictureHold(
                framesAdvanced = true,
                clockAdvanced = true,
                frozenLongEnough = true,
                playRequested = true,
                userPaused = false,
                seeking = false,
                buffering = false,
                hasPicture = true,
            ),
        )
        assertFalse(
            StallReopen.pictureHold(
                framesAdvanced = false,
                clockAdvanced = true,
                frozenLongEnough = true,
                playRequested = true,
                userPaused = false,
                seeking = true,
                buffering = false,
                hasPicture = true,
            ),
        )
        assertFalse(
            StallReopen.shouldReopen(
                clockAdvanced = true,
                framesAdvanced = false,
                stalledLongEnough = true,
                retriesRemaining = true,
            ),
        )
        assertFalse(StallReopen.pictureHoldCanResume(699L))
        assertTrue(StallReopen.pictureHoldCanResume(700L))
    }
}
