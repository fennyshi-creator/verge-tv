package com.xxxx.emby_tv.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerRemoteTest {
    private fun hidden(playing: Boolean, seeking: Boolean = false) = RemoteContext(
        controlsVisible = false,
        playing = playing,
        sheetOpen = false,
        episodeStrip = false,
        resumePrompt = false,
        seeking = seeking,
    )

    @Test
    fun hiddenOkArmsOnDownAndPausesOnlyOnTheMatchingUp() {
        val down = decideRemote(hidden(playing = true), PlayerKey.Ok, KeyPhase.Down)
        val repeat = decideRemote(hidden(playing = true), PlayerKey.Ok, KeyPhase.Repeat)
        val up = decideRemote(hidden(playing = true), PlayerKey.Ok, KeyPhase.Up)
        assertEquals(RemoteCommand.Ignore, down.command)
        assertTrue(down.consume)
        assertEquals(RemoteCommand.Ignore, repeat.command)
        assertTrue(repeat.consume)
        assertEquals(RemoteCommand.Pause, up.command)
        assertTrue(up.consume)
    }

    @Test
    fun onePressFiresOnceEvenWithRepeats() {
        val latch = OkLatch()
        assertFalse(latch.consume(KeyPhase.Down))
        assertFalse(latch.consume(KeyPhase.Repeat))
        assertFalse(latch.consume(KeyPhase.Repeat))
        assertTrue(latch.consume(KeyPhase.Up))
        assertFalse(latch.consume(KeyPhase.Up))
        assertFalse(latch.consume(KeyPhase.Down))
        latch.cancel()
        assertFalse(latch.consume(KeyPhase.Up))
        assertFalse(latch.consume(KeyPhase.Down))
        assertTrue(latch.consume(KeyPhase.Up))
    }

    @Test
    fun hiddenOkWhilePausedResumesAndLeavesThePictureClean() {
        val decision = decideRemote(hidden(playing = false), PlayerKey.Ok, KeyPhase.Up)
        assertEquals(RemoteCommand.Resume, decision.command)
        assertEquals(CenterGlyph.None, centerGlyph(chromeVisible = false, playing = false, seeking = false))
    }

    @Test
    fun visibleOkTogglesWithoutTimelineFocusUnlessAMenuHasFocus() {
        val playing = hidden(playing = true).copy(controlsVisible = true)
        val paused = playing.copy(playing = false)
        assertEquals(RemoteCommand.Pause, decideRemote(playing, PlayerKey.Ok, KeyPhase.Up).command)
        assertEquals(RemoteCommand.Resume, decideRemote(paused, PlayerKey.Ok, KeyPhase.Up).command)
        val menu = playing.copy(menuFocused = true)
        val decision = decideRemote(menu, PlayerKey.Ok, KeyPhase.Up)
        assertEquals(RemoteCommand.Ignore, decision.command)
        assertFalse(decision.consume)
    }

    @Test
    fun hiddenLeftAndRightSeekOnDownAndRepeatButNotOnUp() {
        assertEquals(
            RemoteCommand.SeekBackward,
            decideRemote(hidden(playing = true), PlayerKey.Left, KeyPhase.Down).command,
        )
        assertEquals(
            RemoteCommand.SeekForward,
            decideRemote(hidden(playing = true), PlayerKey.Right, KeyPhase.Repeat).command,
        )
        val up = decideRemote(hidden(playing = true), PlayerKey.Left, KeyPhase.Up)
        assertEquals(RemoteCommand.Ignore, up.command)
        assertTrue(up.consume)
    }

    @Test
    fun visibleArrowsSeekUnlessAMenuIconHasFocus() {
        val visible = hidden(playing = true).copy(controlsVisible = true)
        assertEquals(RemoteCommand.SeekForward, decideRemote(visible, PlayerKey.Right, KeyPhase.Down).command)
        val menu = visible.copy(menuFocused = true)
        val decision = decideRemote(menu, PlayerKey.Left, KeyPhase.Down)
        assertFalse(decision.consume)
        assertEquals(RemoteCommand.Ignore, decision.command)
    }

    @Test
    fun nextEpisodeOkConfirmsAndSkipIntroOkSkips() {
        val next = hidden(playing = true).copy(nextEpisodePrompt = true)
        val down = decideRemote(next, PlayerKey.Ok, KeyPhase.Down)
        val up = decideRemote(next, PlayerKey.Ok, KeyPhase.Up)
        assertEquals(RemoteCommand.Ignore, down.command)
        assertTrue(down.consume)
        assertEquals(RemoteCommand.PlayNextEpisode, up.command)
        assertTrue(up.consume)
        assertEquals(RemoteCommand.SeekBackward, decideRemote(next, PlayerKey.Left, KeyPhase.Down).command)
        val skip = hidden(playing = true).copy(skipIntro = true)
        assertEquals(RemoteCommand.SkipIntro, decideRemote(skip, PlayerKey.Ok, KeyPhase.Up).command)
        assertEquals(RemoteCommand.Pause, decideRemote(hidden(playing = true), PlayerKey.Ok, KeyPhase.Up).command)
    }

    @Test
    fun dialogsEpisodeStripAndResumePromptPassArrowsThrough() {
        val sheet = hidden(playing = true).copy(sheetOpen = true)
        val strip = hidden(playing = true).copy(episodeStrip = true, controlsVisible = true)
        val resume = hidden(playing = false).copy(resumePrompt = true)
        assertFalse(decideRemote(sheet, PlayerKey.Left, KeyPhase.Down).consume)
        assertFalse(decideRemote(strip, PlayerKey.Down, KeyPhase.Down).consume)
        assertFalse(decideRemote(resume, PlayerKey.Ok, KeyPhase.Up).consume)
    }

    @Test
    fun hiddenDownRevealsTheTimelineAndDoesNotPause() {
        val decision = decideRemote(hidden(playing = true), PlayerKey.Down, KeyPhase.Down)
        assertEquals(RemoteCommand.RevealBar, decision.command)
        val repeat = decideRemote(hidden(playing = true), PlayerKey.Down, KeyPhase.Repeat)
        assertEquals(RemoteCommand.Ignore, repeat.command)
        assertTrue(repeat.consume)
    }

    @Test
    fun backHidesAVisibleBarOrSeekReadoutThenLetsTheNextBackThrough() {
        val bar = hidden(playing = true).copy(controlsVisible = true)
        assertEquals(RemoteCommand.HideOverlay, decideRemote(bar, PlayerKey.Back, KeyPhase.Down).command)
        val readout = hidden(playing = true, seeking = true)
        assertEquals(RemoteCommand.HideOverlay, decideRemote(readout, PlayerKey.Back, KeyPhase.Down).command)
        val clear = hidden(playing = true)
        assertFalse(decideRemote(clear, PlayerKey.Back, KeyPhase.Down).consume)
    }

    @Test
    fun mediaKeysAreNeverConsumed() {
        val hiddenPlaying = hidden(playing = true)
        val visible = hiddenPlaying.copy(controlsVisible = true)
        listOf(PlayerKey.MediaPlay, PlayerKey.MediaPause, PlayerKey.MediaPlayPause).forEach { key ->
            assertFalse(decideRemote(hiddenPlaying, key, KeyPhase.Down).consume)
            assertFalse(decideRemote(visible, key, KeyPhase.Up).consume)
        }
    }

    @Test
    fun repeatsShareOnePendingTargetAndClampAtTheEnds() {
        var pending: Long? = null
        var hold = 0L
        var direction = 0
        var last: SeekGesture? = null
        listOf(1_000L, 1_040L, 1_080L, 1_120L, 1_400L).forEach { now ->
            last = nextSeek(
                pendingTargetMs = pending,
                positionMs = 60_000L,
                originMs = 60_000L,
                durationMs = 600_000L,
                direction = 1,
                nowMs = now,
                holdStartMs = hold,
                previousDirection = direction,
            )
            pending = last!!.targetMs
            hold = last!!.holdStartMs
            direction = last!!.direction
        }
        assertEquals(110_000L, last!!.targetMs)
        assertEquals(60_000L, last!!.originMs)
        assertEquals(1_000L, last!!.holdStartMs)

        val start = nextSeek(5_000L, 5_000L, 5_000L, 600_000L, -1, 0L, 0L, -1)
        assertEquals(0L, start.targetMs)
        val end = nextSeek(595_000L, 595_000L, 500_000L, 600_000L, 1, 0L, 0L, 1)
        assertEquals(600_000L, end.targetMs)
    }

    @Test
    fun reversingDirectionStartsAFreshTapSizedStep() {
        val held = nextSeek(90_000L, 60_000L, 60_000L, 600_000L, 1, 200L, 0L, 1)
        assertEquals(100_000L, held.targetMs)
        assertEquals(60_000L, held.originMs)
        val reversed = nextSeek(held.targetMs, 60_000L, held.originMs, 600_000L, -1, 400L, held.holdStartMs, held.direction)
        assertEquals(90_000L, reversed.targetMs)
        assertEquals(400L, reversed.holdStartMs)
        assertEquals(60_000L, reversed.originMs)
        val longHold = nextSeek(90_000L, 60_000L, 60_000L, 600_000L, 1, 3_000L, 0L, 1)
        assertEquals(210_000L, longHold.targetMs)
    }

    @Test
    fun readoutShowsDirectionTargetAndDuration() {
        val forward = seekReadout(12 * 60_000L + 40_000L, 102 * 60_000L, 1)
        assertEquals("▶▶  快进", forward.direction)
        assertEquals("0:12:40", forward.target)
        assertEquals("1:42:00", forward.total)
        val backward = seekReadout(5_000L, 60_000L, -1)
        assertEquals("◀◀  快退", backward.direction)
        assertEquals("0:00:05", backward.target)
    }

    @Test
    fun thirdOkPausesEvenIfThePlayerHasNotReportedResumeYet() {
        assertFalse(remoteIsPlaying(userPaused = true, reportedPlaying = false, hasStarted = true))
        assertTrue(remoteIsPlaying(userPaused = false, reportedPlaying = false, hasStarted = true))
        assertTrue(remoteIsPlaying(userPaused = false, reportedPlaying = true, hasStarted = true))
        assertFalse(remoteIsPlaying(userPaused = false, reportedPlaying = false, hasStarted = false))
    }

    @Test
    fun centerStaysEmptyWhilePlayingAndAfterTheBarHides() {
        assertEquals(CenterGlyph.None, centerGlyph(chromeVisible = true, playing = true, seeking = false))
        assertEquals(CenterGlyph.None, centerGlyph(chromeVisible = false, playing = true, seeking = false))
        assertEquals(CenterGlyph.None, centerGlyph(chromeVisible = false, playing = false, seeking = false))
        assertEquals(CenterGlyph.Pause, centerGlyph(chromeVisible = true, playing = false, seeking = false))
        assertEquals(CenterGlyph.None, centerGlyph(chromeVisible = true, playing = false, seeking = true))
        assertEquals(CHROME_RESUME_MS, chromeHoldMs(resumed = true))
        assertTrue(chromeHoldMs(resumed = true) < chromeHoldMs(resumed = false))
        assertTrue(SEEK_READOUT_TARGET_SP <= 28)
        assertTrue(SEEK_READOUT_CUE_SP < SEEK_READOUT_TARGET_SP)
    }

    @Test
    fun latchHoldsTheTargetUntilThePlayerCatchesUp() {
        val latch = PositionLatch(targetMs = 110_000L, untilMs = 10_000L)
        assertEquals(110_000L, latchedDisplayMs(playerMs = 60_000L, latch, nowMs = 8_000L))
        assertNull(latchedDisplayMs(playerMs = 110_400L, latch, nowMs = 8_000L))
        assertNull(latchedDisplayMs(playerMs = 60_000L, latch, nowMs = 10_000L))
    }

    @Test
    fun clearBackShowsAHintAndTheNextPressInsideTheWindowExits() {
        val first = PlayerBack.step(KeyPhase.Down, overlayVisible = false, hintAtMs = null, nowMs = 1_000L)
        assertEquals(PlayerBackAction.ShowHint, first.action)
        assertEquals(1_000L, first.hintAtMs)
        val repeat = PlayerBack.step(KeyPhase.Repeat, overlayVisible = false, hintAtMs = 1_000L, nowMs = 1_100L)
        assertEquals(PlayerBackAction.Ignore, repeat.action)
        assertEquals(1_000L, repeat.hintAtMs)
        val up = PlayerBack.step(KeyPhase.Up, overlayVisible = false, hintAtMs = 1_000L, nowMs = 1_200L)
        assertEquals(PlayerBackAction.Ignore, up.action)
        val exit = PlayerBack.step(KeyPhase.Down, overlayVisible = false, hintAtMs = 1_000L, nowMs = 2_500L)
        assertEquals(PlayerBackAction.ExitPlayer, exit.action)
        val expired = PlayerBack.step(KeyPhase.Down, overlayVisible = false, hintAtMs = 1_000L, nowMs = 3_500L)
        assertEquals(PlayerBackAction.ShowHint, expired.action)
        assertEquals(3_500L, expired.hintAtMs)
        val overlay = PlayerBack.step(KeyPhase.Down, overlayVisible = true, hintAtMs = 1_000L, nowMs = 1_200L)
        assertEquals(PlayerBackAction.DismissOverlay, overlay.action)
        assertNull(overlay.hintAtMs)
        assertEquals("再按返回退出", PlayerBack.HINT)
    }

    @Test
    fun resumePromptMapsLeftToStartOverAndRightToContinue() {
        assertEquals(ResumeChoice.FromStart, resumeChoice(PlayerKey.Left, KeyPhase.Down))
        assertEquals(ResumeChoice.Continue, resumeChoice(PlayerKey.Right, KeyPhase.Down))
        assertNull(resumeChoice(PlayerKey.Left, KeyPhase.Up))
        assertNull(resumeChoice(PlayerKey.Right, KeyPhase.Repeat))
        assertNull(resumeChoice(PlayerKey.Ok, KeyPhase.Down))
    }

    @Test
    fun seekHoldSilencesAPlayingTrackAndReleaseRestoresIt() {
        assertEquals(0f, seekAudible(holding = true, wasPaused = false, forcedSilent = false))
        assertEquals(1f, seekAudible(holding = false, wasPaused = false, forcedSilent = false))
    }

    @Test
    fun seekWhilePausedDoesNotChangeVolumeOrResume() {
        assertNull(seekAudible(holding = true, wasPaused = true, forcedSilent = false))
        assertNull(seekAudible(holding = false, wasPaused = true, forcedSilent = false))
    }

    @Test
    fun finishedPlaybackLeavesExceptSingleLoop() {
        assertTrue(leavesPlayerWhenFinished(0))
        assertFalse(leavesPlayerWhenFinished(1))
        assertTrue(leavesPlayerWhenFinished(2))
    }
}
