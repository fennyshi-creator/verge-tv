package com.xxxx.emby_tv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackResumeTest {
    @Test
    fun midPlayStallWaitsSixSeconds() {
        assertEquals(6_000L, StallReopen.WAIT_MS)
        assertFalse(
            StallReopen.shouldReopen(
                clockAdvanced = false,
                framesAdvanced = false,
                stalledLongEnough = 5_999L >= StallReopen.WAIT_MS,
                retriesRemaining = true,
            ),
        )
        assertTrue(
            StallReopen.shouldReopen(
                clockAdvanced = false,
                framesAdvanced = false,
                stalledLongEnough = 6_000L >= StallReopen.WAIT_MS,
                retriesRemaining = true,
            ),
        )
        assertFalse(
            StallReopen.shouldReopen(
                clockAdvanced = false,
                framesAdvanced = false,
                stalledLongEnough = true,
                retriesRemaining = false,
            ),
        )
    }

    @Test
    fun seekWaitsSixSecondsForAPicture() {
        assertFalse(
            StallReopen.seekWaitReopens(
                elapsedMs = 5_999L,
                newPicture = false,
                retriesRemaining = true,
                playRequested = true,
                userPaused = false,
            ),
        )
        assertTrue(
            StallReopen.seekWaitReopens(
                elapsedMs = 6_000L,
                newPicture = false,
                retriesRemaining = true,
                playRequested = true,
                userPaused = false,
            ),
        )
        assertFalse(
            StallReopen.seekWaitReopens(
                elapsedMs = 50L,
                newPicture = true,
                retriesRemaining = true,
                playRequested = true,
                userPaused = false,
            ),
        )
        assertFalse(
            StallReopen.seekWaitReopens(
                elapsedMs = 6_000L,
                newPicture = false,
                retriesRemaining = false,
                playRequested = true,
                userPaused = false,
            ),
        )
    }

    @Test
    fun seekAndBufferingDoNotRebuildThePlayer() {
        assertFalse(
            StallReopen.shouldReopen(
                clockAdvanced = false,
                framesAdvanced = false,
                stalledLongEnough = true,
                retriesRemaining = true,
                waitingForData = true,
            ),
        )
        assertTrue(
            StallReopen.shouldReopen(
                clockAdvanced = false,
                framesAdvanced = false,
                stalledLongEnough = true,
                retriesRemaining = true,
                waitingForData = false,
            ),
        )
    }
}
