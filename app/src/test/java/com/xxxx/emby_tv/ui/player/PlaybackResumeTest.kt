package com.xxxx.emby_tv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PlaybackResumeTest {
    private val twoHours = 2L * 60L * 60L * 1000L
    private val twelveMinutes = 12L * 60L * 1000L

    @Test
    fun longTitleShortPlayheadResumesAtTheSavedPosition() {
        val saved = PlaybackResume.rememberAdvanced(0L, twelveMinutes)
        assertEquals(twelveMinutes, saved)
        assertEquals(twelveMinutes, PlaybackResume.rememberAdvanced(saved, 0L))
        assertTrue(PlaybackResume.fellToOpening(saved, 0L))

        val playlist = 40_000L
        assertFalse(
            PlaybackResume.shouldStartAtZero(
                resumeMs = saved,
                reportedDurationMs = playlist,
                titleRuntimeMs = twoHours,
                partialPlaylist = true,
            ),
        )
        assertEquals(
            saved,
            PlaybackResume.prepareStartMs(saved, playlist, twoHours, partialPlaylist = true),
        )

        val transcode = "https://emby.example/emby/videos/1/master.m3u8?PlaySessionId=abc&VideoCodec=h264"
        assertFalse(PlaybackResume.urlCanSeek(transcode))
        val plan = PlaybackResume.openPlan(saved, transcode)
        assertEquals(0L, plan.startMs)
        assertEquals(saved, plan.contentOriginMs)
        assertTrue(plan.partialPlaylist)
        assertEquals(saved, PlaybackResume.moviePosition(plan.contentOriginMs, 0L))
        assertFalse(
            PlaybackResume.isNaturalEnd(
                positionMs = saved,
                reportedDurationMs = playlist,
                titleRuntimeMs = twoHours,
                partialPlaylist = true,
            ),
        )
    }

    @Test
    fun shortReportedStreamLengthDoesNotStartAtZero() {
        assertFalse(PlaybackResume.reportedLengthIsFullTitle(20_000L, twoHours, partialPlaylist = false))
        assertFalse(PlaybackResume.reportedLengthIsFullTitle(twelveMinutes, twoHours, partialPlaylist = true))
        assertFalse(
            PlaybackResume.shouldStartAtZero(
                resumeMs = twelveMinutes,
                reportedDurationMs = 20_000L,
                titleRuntimeMs = twoHours,
                partialPlaylist = false,
            ),
        )
        assertEquals(
            twelveMinutes,
            PlaybackResume.prepareStartMs(twelveMinutes, 20_000L, twoHours, partialPlaylist = false),
        )
        assertEquals(twoHours, PlaybackResume.barDurationMs(20_000L, twoHours, partialPlaylist = true, currentBarMs = 0L))
    }

    @Test
    fun resumePastTheRealFileStillStartsAtZero() {
        assertTrue(PlaybackResume.reportedLengthIsFullTitle(115_000L, 149_500L, partialPlaylist = false))
        assertTrue(
            PlaybackResume.shouldStartAtZero(
                resumeMs = 120_000L,
                reportedDurationMs = 115_000L,
                titleRuntimeMs = 149_500L,
                partialPlaylist = false,
            ),
        )
        assertEquals(0L, PlaybackResume.prepareStartMs(120_000L, 115_000L, 149_500L, partialPlaylist = false))
        assertEquals(115_000L, PlaybackResume.barDurationMs(115_000L, 149_500L, partialPlaylist = false, currentBarMs = 0L))
        assertTrue(
            PlaybackResume.isNaturalEnd(
                positionMs = 114_000L,
                reportedDurationMs = 115_000L,
                titleRuntimeMs = 149_500L,
                partialPlaylist = false,
            ),
        )
    }

    @Test
    fun directFileSeeksAndAPublishedPlaylistIsNotATranscode() {
        val file = "https://emby.example/emby/videos/1/stream.mkv?Static=true"
        assertTrue(PlaybackResume.urlCanSeek(file))
        val plan = PlaybackResume.openPlan(twelveMinutes, file)
        assertEquals(twelveMinutes, plan.startMs)
        assertEquals(0L, plan.contentOriginMs)
        assertFalse(plan.partialPlaylist)
        assertEquals(
            twelveMinutes,
            PlaybackResume.prepareStartMs(plan.startMs, twoHours, twoHours, plan.partialPlaylist),
        )
        assertTrue(PlaybackResume.urlCanSeek("https://cdn.example/show/index.m3u8"))
        assertFalse(PlaybackResume.urlCanSeek(null))
        assertFalse(
            PlaybackResume.urlCanSeek(
                "https://emby.example/emby/videos/1/live.m3u8?PlaySessionId=abc&AudioCodec=aac&SegmentContainer=ts",
            ),
        )
    }

    @Test
    fun playerSeeksTheSavedPositionAndDoesNotTreatAReadErrorAsPcm() {
        val playback = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/player/FsPlayback.kt").readText()
        assertTrue(playback.contains("PlaybackResume.prepareStartMs"))
        assertFalse(playback.contains("startMs >= mediaDuration - 1_500L"))
        val screen = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/PlayerScreen.kt").readText()
        assertTrue(screen.contains("PlaybackResume"))
        assertTrue(screen.contains("resumesSameAudioMode"))
        assertTrue(screen.contains("requestStreamAt"))
        assertFalse(screen.contains("player.forcePcm(player.currentPosition"))
    }

    private fun projectFile(relative: String): File {
        val direct = File(relative)
        if (direct.isFile) return direct
        val fromModule = File("../$relative")
        if (fromModule.isFile) return fromModule
        return direct
    }
}
