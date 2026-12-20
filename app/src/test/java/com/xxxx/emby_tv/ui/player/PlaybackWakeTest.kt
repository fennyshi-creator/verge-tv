package com.xxxx.emby_tv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PlaybackWakeTest {
    @Test
    fun enterKeepsOtherFlagsAndLeaveRestoresThePreviousKeepScreenBit() {
        val bit = 0x80
        val other = 0x200
        val before = other
        assertFalse(PlaybackWake.hadFlag(before, bit))
        val entered = PlaybackWake.flagsOnEnter(before, bit)
        assertEquals(other or bit, entered)
        val left = PlaybackWake.flagsOnLeave(entered or 0x400, bit, hadFlag = false)
        assertEquals(other or 0x400, left)
        assertFalse(PlaybackWake.hadFlag(left, bit))
        val alreadyOn = PlaybackWake.flagsOnLeave(entered, bit, hadFlag = true)
        assertEquals(other or bit, alreadyOn)
        assertTrue(PlaybackWake.hadFlag(alreadyOn, bit))
    }

    @Test
    fun playerPageHoldsTheWindowAndTheVideoSurfaceIncludingWhilePaused() {
        val player = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/PlayerScreen.kt").readText()
        val wake = player.substringAfter("// 即使暂停播放也不会熄屏").substringBefore("LaunchedEffect(subtitleTimeOffsetMs)")
        assertTrue(wake.contains("view.keepScreenOn = true"))
        assertTrue(wake.contains("PlaybackWake.flagsOnEnter"))
        assertTrue(wake.contains("PlaybackWake.flagsOnLeave"))
        assertTrue(wake.contains("FLAG_KEEP_SCREEN_ON"))
        assertFalse(wake.contains("isPlaying"))
        assertFalse(wake.contains("userPaused"))
        val surface = player.substringAfter("val surface = SurfaceView(ctx)").substringBefore("surface.holder.addCallback")
        assertTrue(surface.contains("videoSurfaceKeep.attach(surface)"))
        assertTrue(player.contains("videoSurfaceKeep.detach()"))
        assertTrue(player.contains("onRelease"))
        assertTrue(player.contains("PlaybackDiag.start"))
    }

    private fun projectFile(relative: String): File {
        val direct = File(relative)
        if (direct.isFile) return direct
        val fromModule = File("../$relative")
        if (fromModule.isFile) return fromModule
        return direct
    }
}
