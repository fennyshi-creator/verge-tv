package com.xxxx.emby_tv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackResumeTest {
    @Test
    fun rebuildDuringSeekKeepsTheAcceptedTarget() {
        assertEquals(
            930_563L,
            PlaybackResume.startMs(
                requestedMs = 0L,
                stableMs = 929_122L,
                acceptedSeekMs = 930_563L,
                sameItem = true,
            ),
        )
        assertEquals(
            1_115_116L,
            PlaybackResume.startMs(
                requestedMs = 800_000L,
                stableMs = 800_000L,
                acceptedSeekMs = 1_115_116L,
                sameItem = true,
            ),
        )
    }

    @Test
    fun audioModeSwitchKeepsThePlayingPosition() {
        assertEquals(
            1_147_000L,
            PlaybackResume.startMs(
                requestedMs = 0L,
                stableMs = 1_147_000L,
                acceptedSeekMs = -1L,
                sameItem = true,
            ),
        )
    }

    @Test
    fun aNewItemStartsWhereItWasAsked() {
        assertEquals(
            0L,
            PlaybackResume.startMs(
                requestedMs = 0L,
                stableMs = 1_147_000L,
                acceptedSeekMs = 930_563L,
                sameItem = false,
            ),
        )
    }

    @Test
    fun stallDoesNotRebuildDuringSeek() {
        assertFalse(
            StallReopen.shouldReopen(
                clockAdvanced = false,
                framesAdvanced = false,
                stalledLongEnough = true,
                retriesRemaining = true,
                seekOrOpen = true,
            ),
        )
        assertTrue(
            StallReopen.shouldReopen(
                clockAdvanced = false,
                framesAdvanced = false,
                stalledLongEnough = true,
                retriesRemaining = true,
                seekOrOpen = false,
            ),
        )
    }
}
