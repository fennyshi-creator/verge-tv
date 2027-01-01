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

    @Test
    fun posterOpenCutsStraightToDetailAndOtherPagesKeepTheFade() {
        assertTrue(DetailOpening.cutsFade("home", "media/{mediaId}"))
        assertTrue(DetailOpening.cutsFade("home", "series/{seriesId}"))
        assertTrue(DetailOpening.cutsFade("library/{libraryId}?libraryName={libraryName}&type={type}&filter={filter}", "media/{mediaId}"))
        assertTrue(DetailOpening.cutsFade("browse/{libraryId}?libraryName={libraryName}&type={type}", "series/{seriesId}"))
        assertTrue(DetailOpening.cutsFade("favorites", "media/{mediaId}"))
        assertTrue(DetailOpening.cutsFade("search", "series/{seriesId}"))
        assertTrue(DetailOpening.cutsFade("collection/{boxId}", "media/{mediaId}"))
        assertTrue(DetailOpening.cutsFade("person/{personId}", "series/{seriesId}"))

        assertFalse(DetailOpening.cutsFade("home", "library/{libraryId}?libraryName={libraryName}&type={type}&filter={filter}"))
        assertFalse(DetailOpening.cutsFade("home", "search"))
        assertFalse(DetailOpening.cutsFade("home", "player/{mediaId}?position={position}&source={source}"))
        assertFalse(DetailOpening.cutsFade("media/{mediaId}", "player/{mediaId}?position={position}&source={source}"))
        assertFalse(DetailOpening.cutsFade("collections/{libraryId}?libraryName={libraryName}", "collection/{boxId}"))
        assertFalse(DetailOpening.cutsFade("loading", "home"))

        val activity = projectFile("app/src/main/java/com/xxxx/emby_tv/MainActivity.kt").readText()
        val enter = activity.substringAfter("enterTransition = {").substringBefore("exitTransition")
        val exit = activity.substringAfter("exitTransition = {").substringBefore("popEnterTransition")
        assertTrue(enter.contains("DetailOpening.cutsFade"))
        assertTrue(enter.contains("EnterTransition.None"))
        assertTrue(enter.contains("ScreenTransition.enter()"))
        assertTrue(exit.contains("DetailOpening.cutsFade"))
        assertTrue(exit.contains("ExitTransition.None"))
        assertTrue(exit.contains("ScreenTransition.exit()"))
        val popEnter = activity.substringAfter("popEnterTransition = {").substringBefore("popExitTransition")
        val popExit = activity.substringAfter("popExitTransition = {").substringBefore("composable(\"loading\")")
        assertTrue(popEnter.contains("DetailOpening.cutsPopFade"))
        assertTrue(popEnter.contains("EnterTransition.None"))
        assertTrue(popEnter.contains("ScreenTransition.popEnter()"))
        assertTrue(popExit.contains("DetailOpening.cutsPopFade"))
        assertTrue(popExit.contains("ExitTransition.None"))
        assertTrue(popExit.contains("ScreenTransition.popExit()"))
    }

    @Test
    fun detailToDetailCutsForwardAndOnPop() {
        val media = "media/{mediaId}"
        val series = "series/{seriesId}"
        assertTrue(DetailOpening.cutsFade(media, media))
        assertTrue(DetailOpening.cutsFade(media, series))
        assertTrue(DetailOpening.cutsFade(series, media))
        assertTrue(DetailOpening.cutsFade(series, series))

        assertTrue(DetailOpening.cutsPopFade(media, media))
        assertTrue(DetailOpening.cutsPopFade(media, series))
        assertTrue(DetailOpening.cutsPopFade(series, media))
        assertTrue(DetailOpening.cutsPopFade(series, series))
    }

    @Test
    fun poppingDetailBackToAListKeepsTheFade() {
        val media = "media/{mediaId}"
        val series = "series/{seriesId}"
        assertFalse(DetailOpening.cutsPopFade(media, "home"))
        assertFalse(DetailOpening.cutsPopFade(series, "home"))
        assertFalse(DetailOpening.cutsPopFade(media, "library/{libraryId}?libraryName={libraryName}&type={type}&filter={filter}"))
        assertFalse(DetailOpening.cutsPopFade(series, "browse/{libraryId}?libraryName={libraryName}&type={type}"))
        assertFalse(DetailOpening.cutsPopFade(media, "favorites"))
        assertFalse(DetailOpening.cutsPopFade(series, "search"))
        assertFalse(DetailOpening.cutsPopFade(media, "collection/{boxId}"))
        assertFalse(DetailOpening.cutsPopFade(series, "person/{personId}"))
        assertFalse(DetailOpening.cutsPopFade("player/{mediaId}?position={position}&source={source}", media))
        assertFalse(DetailOpening.cutsFade("home", "library/{libraryId}?libraryName={libraryName}&type={type}&filter={filter}"))
        assertTrue(DetailOpening.cutsFade("home", media))
    }
}
