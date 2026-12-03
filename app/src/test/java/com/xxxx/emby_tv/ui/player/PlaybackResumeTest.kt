package com.xxxx.emby_tv.ui.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackResumeTest {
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
