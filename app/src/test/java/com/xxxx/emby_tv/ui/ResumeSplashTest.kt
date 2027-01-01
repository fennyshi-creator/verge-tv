package com.xxxx.emby_tv.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import com.google.gson.Gson
import com.xxxx.emby_tv.UpdateProgress
import com.xxxx.emby_tv.data.model.BaseItemDto
import com.xxxx.emby_tv.data.remote.ResumeWatch
import com.xxxx.emby_tv.ui.components.StartupCover
import com.xxxx.emby_tv.ui.components.StartupMark
import com.xxxx.emby_tv.ui.connect.LoginQrMark
import com.xxxx.emby_tv.ui.home.ConfirmHold
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

class ResumeSplashTest {
    private fun projectFile(relative: String): File {
        val direct = File(relative)
        if (direct.isFile) return direct
        val fromModule = File("../$relative")
        if (fromModule.isFile) return fromModule
        return direct
    }

    @Test
    fun clearResumeWritesPositionAndUnplayedForThatItem() {
        val episode = BaseItemDto(id = "ep-9", type = "Episode", seriesId = "series-1", name = "Pilot")
        assertEquals("ep-9", ResumeWatch.targetId(episode))
        assertEquals("/Users/user-1/Items/ep-9/UserData", ResumeWatch.path("user-1", "ep-9"))

        val json = Gson().toJson(ResumeWatch.Body())
        assertTrue(json.contains("\"PlaybackPositionTicks\":0"))
        assertTrue(json.contains("\"Played\":false"))
        assertTrue(json.contains("\"PlayCount\":0"))
        assertFalse(json.contains("IsFavorite"))
        assertFalse(json.contains("PlayedItems"))

        val api = projectFile("app/src/main/java/com/xxxx/emby_tv/data/remote/EmbyApi.kt").readText()
        val clear = api.substringAfter("suspend fun clearResume(").substringBefore("private fun parseRecommendations")
        assertTrue(clear.contains("ResumeWatch.path"))
        assertTrue(clear.contains("ResumeWatch.Body()"))
        assertFalse(clear.contains("PlayedItems"))
    }

    @Test
    fun focusLandsOnTheNeighborAfterARemovedCard() {
        assertEquals(0, ResumeWatch.nextFocus(0, 3))
        assertEquals(1, ResumeWatch.nextFocus(1, 3))
        assertEquals(1, ResumeWatch.nextFocus(2, 3))
        assertEquals(3, ResumeWatch.nextFocus(4, 5))
        assertEquals(-1, ResumeWatch.nextFocus(0, 1))
        assertEquals(-1, ResumeWatch.nextFocus(-1, 4))
    }

    @Test
    fun holdOkOpensOnceAndATapStillActivates() {
        val hold = ConfirmHold(holdMs = 500)
        assertEquals(
            ConfirmHold.Action.Ignore,
            hold.onEvent(KeyEventType.KeyDown, Key.DirectionDown, repeat = false, nowMs = 0),
        )
        assertEquals(
            ConfirmHold.Action.Consume,
            hold.onEvent(KeyEventType.KeyDown, Key.DirectionCenter, repeat = false, nowMs = 1_000),
        )
        assertEquals(
            ConfirmHold.Action.Consume,
            hold.onEvent(KeyEventType.KeyDown, Key.Enter, repeat = true, nowMs = 1_200),
        )
        assertEquals(
            ConfirmHold.Action.Activate,
            hold.onEvent(KeyEventType.KeyUp, Key.DirectionCenter, repeat = false, nowMs = 1_300),
        )

        val held = ConfirmHold(holdMs = 500)
        held.onEvent(KeyEventType.KeyDown, Key.NumPadEnter, repeat = false, nowMs = 0)
        assertEquals(
            ConfirmHold.Action.Hold,
            held.onEvent(KeyEventType.KeyDown, Key.NumPadEnter, repeat = true, nowMs = 500),
        )
        assertEquals(
            ConfirmHold.Action.Consume,
            held.onEvent(KeyEventType.KeyDown, Key.NumPadEnter, repeat = true, nowMs = 700),
        )
        assertEquals(
            ConfirmHold.Action.Consume,
            held.onEvent(KeyEventType.KeyUp, Key.NumPadEnter, repeat = false, nowMs = 800),
        )

        val quiet = ConfirmHold(holdMs = 500)
        quiet.onEvent(KeyEventType.KeyDown, Key.Enter, repeat = false, nowMs = 0)
        assertEquals(
            ConfirmHold.Action.Hold,
            quiet.onEvent(KeyEventType.KeyUp, Key.Enter, repeat = false, nowMs = 600),
        )
    }

    @Test
    fun startupMarkIsTheSmallerBreathingLockup() {
        assertEquals(1800, StartupMark.CYCLE_MS)
        assertEquals(StartupMark.CYCLE_MS, StartupMark.HALF_MS * 2)
        assertTrue(StartupMark.SCALE_MAX - StartupMark.SCALE_MIN <= 0.04f)
        assertTrue(StartupMark.SCALE_MIN < StartupMark.SCALE_MAX)
        assertEquals(0xFF0E0E0EL, StartupMark.BACKGROUND)
        val mark = ImageIO.read(projectFile("app/src/main/res/drawable-nodpi/verge_mark.png"))
        assertEquals(StartupMark.BITMAP_W, mark.width)
        assertEquals(StartupMark.BITMAP_H, mark.height)
        assertTrue(mark.width >= 512)
        var minX = mark.width
        var minY = mark.height
        var maxX = 0
        var maxY = 0
        for (y in 0 until mark.height) {
            for (x in 0 until mark.width) {
                if ((mark.getRGB(x, y) ushr 24) > 8) {
                    if (x < minX) minX = x
                    if (y < minY) minY = y
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y
                }
            }
        }
        assertEquals(StartupMark.GLYPH_LEFT_PX, minX)
        assertEquals(StartupMark.GLYPH_TOP_PX, minY)
        assertEquals(StartupMark.GLYPH_WIDTH_PX, maxX - minX + 1)
        assertEquals(StartupMark.GLYPH_HEIGHT_PX, maxY - minY + 1)
        assertEquals(0, mark.getRGB(0, 0) ushr 24)
        val glyphWidth = StartupMark.imageWidthDp() * StartupMark.glyphWidthFraction()
        val glyphHeight = StartupMark.imageHeightDp() * StartupMark.glyphHeightFraction()
        assertEquals(92f, glyphWidth, 0.2f)
        assertTrue(glyphHeight in 76f..84f)
        val launcher = ImageIO.read(
            projectFile("app/src/main/res/drawable-anydpi-v26/ic_launcher_foreground.png"),
        )
        assertEquals(864, launcher.width)

        val startup = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/components/StartupLoading.kt").readText()
        assertTrue(startup.contains("R.drawable.verge_mark"))
        assertFalse(startup.contains("ic_launcher_foreground"))
        assertTrue(startup.contains("Column("))
        assertTrue(startup.contains("StartupMark.GAP_DP"))
        assertFalse(startup.contains("Modifier.offset"))
        assertFalse(startup.contains("radialGradient"))
        assertFalse(startup.contains("this.alpha"))
        assertFalse(startup.contains("GLOW_"))

        val activity = projectFile("app/src/main/java/com/xxxx/emby_tv/MainActivity.kt").readText()
        val route = activity.substringAfter("composable(\"loading\")").substringBefore("composable(\"login\")")
        assertFalse(route.contains("StartupLoading()"))
        assertTrue(activity.contains("StartupLoading()"))
        assertTrue(activity.contains("StartupCover.skipsMotion"))
        assertTrue(activity.contains("fadeOut(Motion.fade())"))
        assertFalse(Regex("(?<!\\w)Loading\\(\\)").containsMatchIn(route))
        val spinner = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/components/Loading.kt").readText()
        assertTrue(spinner.contains("CircularProgressIndicator"))
    }

    @Test
    fun launchWindowAndLoginPlateUseTheVergeMark() {
        for (path in listOf(
            "app/src/main/res/drawable/launch_background.xml",
            "app/src/main/res/drawable-v21/launch_background.xml",
        )) {
            val xml = projectFile(path).readText()
            assertTrue(xml.contains("#0E0E0E"))
            assertFalse(xml.contains("@android:color/white"))
            assertFalse(xml.contains("colorBackground"))
        }
        val theme = projectFile("app/src/main/res/values/themes.xml").readText()
        assertTrue(theme.contains("android:windowBackground\">@drawable/launch_background"))

        assertTrue(LoginQrMark.staysScannable())
        assertTrue(LoginQrMark.plateFraction() < 0.25f)
        val login = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/LoginScreen.kt").readText()
        assertTrue(login.contains("R.drawable.verge_mark"))
        assertTrue(login.contains("ContentScale.Fit"))
        assertFalse(login.contains("ic_launcher_foreground"))
        assertTrue(login.contains("LoginQrMark"))
        assertTrue(LoginQrMark.MARK_DP < LoginQrMark.PLATE_DP)
        assertFalse(login.contains("PlayArrow"))
        assertFalse(login.contains("0xFF52B54B"))
        val search = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/SearchScreen.kt").readText()
        val proxy = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/ProxySettingsScreen.kt").readText()
        assertFalse(search.contains("ic_launcher_foreground"))
        assertFalse(search.contains("LoginQrMark"))
        assertFalse(proxy.contains("ic_launcher_foreground"))
        assertFalse(proxy.contains("LoginQrMark"))

        val zh = projectFile("app/src/main/res/values-zh/strings.xml").readText()
        assertTrue(zh.contains("<string name=\"resume_hold_hint\">长按可删除记录</string>"))
        val home = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/home/OfficialHome.kt").readText()
        assertTrue(home.contains("stringResource(R.string.resume_hold_hint)"))
        assertTrue(home.contains("if (continueFocused) resumeHoldHint else null"))
        val homeScreen = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/HomeScreen.kt").readText()
        val waiting = homeScreen.substringAfter("if (libraryLatestItems == null)").substringBefore("} else {")
        assertTrue(waiting.contains("StartupLoading()"))
        assertTrue(waiting.contains("!startupCovered"))
        assertFalse(waiting.contains("CircularProgressIndicator"))
        val gradle = projectFile("app/build.gradle.kts").readText()
        assertTrue(gradle.contains("versionName = \"1.0.55.3\""))
        assertTrue(gradle.contains("versionCode = 61"))
    }

    @Test
    fun startupCoverStaysUpUntilHomeDataAndSkipsTheLoadingSlide() {
        assertTrue(StartupCover.shows(null, homeReady = false))
        assertTrue(StartupCover.shows("loading", homeReady = false))
        assertTrue(StartupCover.shows("home", homeReady = false))
        assertFalse(StartupCover.shows("home", homeReady = true))
        assertFalse(StartupCover.shows("login", homeReady = false))
        assertFalse(StartupCover.shows("settings", homeReady = false))
        assertTrue(StartupCover.skipsMotion("loading", "home"))
        assertFalse(StartupCover.skipsMotion("home", "search"))
        assertFalse(StartupCover.skipsMotion("login", "home"))

        val theme = projectFile("app/src/main/res/values-v31/themes.xml").readText()
        assertTrue(theme.contains("android:windowBackground\">@drawable/launch_background"))
        assertTrue(theme.contains("android:windowSplashScreenBackground\">#0E0E0E"))
        assertTrue(theme.contains("android:windowSplashScreenAnimatedIcon\">@drawable/splash_transparent_icon"))
        assertTrue(theme.contains("android:windowSplashScreenAnimationDuration\">0"))
        val icon = projectFile("app/src/main/res/drawable/splash_transparent_icon.xml").readText()
        assertTrue(icon.contains("@android:color/transparent"))
    }

    @Test
    fun downloadPercentUsesLongMathPastTheIntOverflow() {
        val mb = 1024 * 1024
        assertEquals(0, UpdateProgress.percent(0, 66 * mb))
        assertEquals(33, UpdateProgress.percent(22 * mb, 66 * mb))
        assertEquals(60, UpdateProgress.percent(60, 100))
        assertEquals(100, UpdateProgress.percent(66 * mb, 66 * mb))
        assertEquals(0, UpdateProgress.percent(22 * mb, 0))
        assertEquals(0, UpdateProgress.percent(22 * mb, -1))
        assertTrue(22 * mb * 100 < 0)
    }
}
