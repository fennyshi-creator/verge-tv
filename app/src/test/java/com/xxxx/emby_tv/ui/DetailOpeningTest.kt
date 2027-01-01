package com.xxxx.emby_tv.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import com.xxxx.emby_tv.ui.detail.DetailConfirmGate
import com.xxxx.emby_tv.ui.detail.DetailOpening
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DetailOpeningTest {
    private fun projectFile(relative: String): File {
        val direct = File(relative)
        if (direct.isFile) return direct
        return File("../$relative")
    }

    @Test
    fun firstDetailFrameStaysOnPlaceholdersEvenWhenASeedExists() {
        assertTrue(DetailOpening.showsPlaceholder(placeholderDrawn = false, itemReady = true))
        assertTrue(DetailOpening.showsPlaceholder(placeholderDrawn = false, itemReady = false))
        assertTrue(DetailOpening.showsPlaceholder(placeholderDrawn = true, itemReady = false))
        assertFalse(DetailOpening.showsPlaceholder(placeholderDrawn = true, itemReady = true))

        val screen = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/MediaDetailScreen.kt").readText()
        assertTrue(screen.contains("DetailOpening.showsPlaceholder"))
        assertTrue(screen.contains("DetailOpeningFrame"))
        assertTrue(screen.contains("withFrameNanos"))
        assertTrue(screen.contains("confirmGate.consume"))
        val opening = screen.substringAfter("if (showPlaceholder").substringBefore("SeriesDetailConnected")
        assertTrue(opening.contains("DetailOpeningFrame"))
        assertFalse(opening.contains("MovieDetailConnected"))
    }

    @Test
    fun secondOkBeforeTheDetailPageIsDrawnDoesNotPlay() {
        val gate = DetailConfirmGate()
        assertTrue(gate.blocksPlay())
        assertTrue(gate.consume(KeyEventType.KeyDown, Key.DirectionCenter))
        assertTrue(gate.consume(KeyEventType.KeyUp, Key.DirectionCenter))

        gate.markContentDrawn()
        assertFalse(gate.blocksPlay())
        assertFalse(gate.consume(KeyEventType.KeyDown, Key.DirectionCenter))
        assertFalse(gate.consume(KeyEventType.KeyUp, Key.DirectionCenter))
        assertFalse(gate.consume(KeyEventType.KeyDown, Key.DirectionLeft))
    }

    @Test
    fun releaseOfThePosterOkDoesNotReachPlay() {
        val gate = DetailConfirmGate()
        gate.markContentDrawn()
        assertTrue(gate.consume(KeyEventType.KeyUp, Key.Enter))
        assertFalse(gate.consume(KeyEventType.KeyDown, Key.Enter))
        assertFalse(gate.consume(KeyEventType.KeyUp, Key.Enter))
    }

    @Test
    fun homeAndLibraryStillOpenDetailFromThePoster() {
        val fade = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/motion/Motion.kt").readText()
        assertTrue(fade.contains("fadeMs = 280"))
        val home = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/viewmodel/HomeViewModel.kt").readText()
        val load = home.substringAfter("private suspend fun loadHomeContent").substringBefore("fun playNextUp")
        val keep = load.substringAfter("} else {").substringBefore("}")
        assertFalse(keep.contains("getLatestItems"))
    }
}
