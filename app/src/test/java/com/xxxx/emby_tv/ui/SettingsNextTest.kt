package com.xxxx.emby_tv.ui

import androidx.compose.ui.graphics.toArgb
import com.xxxx.emby_tv.data.local.PlaybackGuards
import com.xxxx.emby_tv.data.local.SubtitleStyle
import com.xxxx.emby_tv.ui.player.SubtitleInk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SettingsNextTest {
    private fun projectFile(relative: String): File {
        val direct = File(relative)
        if (direct.isFile) return direct
        val fromModule = File("../$relative")
        if (fromModule.isFile) return fromModule
        return direct
    }

    @Test
    fun settingsRailDropsKeysAndKeepsTheLivingRoomSections() {
        assertEquals(
            listOf("播放", "字幕", "服务器", "代理", "检查更新"),
            SettingsCatalog.categories,
        )
        assertFalse(SettingsCatalog.allows("按键"))
        assertFalse(SettingsCatalog.categories.any { it.contains("主题") })
    }

    @Test
    fun startupClearsTranscodeCorrectionAndRepairsSubtitlePadding() {
        assertEquals(0, PlaybackGuards.correctionOnStartup(1))
        assertEquals(0, PlaybackGuards.correctionOnStartup(0))
        assertEquals(PlaybackGuards.CORRECTION_OFF, PlaybackGuards.correctionOnStartup(2))
        assertEquals(0.08f, SubtitleStyle.sanitizePosition(8f))
        assertEquals(0.08f, SubtitleStyle.sanitizePosition(16f))
        assertEquals(0.08f, SubtitleStyle.sanitizePosition(8.08f))
        assertEquals(0.04f, SubtitleStyle.sanitizePosition(0.04f))
        assertEquals(0.08f, SubtitleStyle.sanitizePosition(0.08f))
        assertEquals(0.16f, SubtitleStyle.sanitizePosition(0.16f))
        assertEquals(0.08f, SubtitleStyle.sanitizePosition(0f))
        assertEquals("标准", SubtitleStyle.positionLabel(SubtitleStyle.sanitizePosition(16f)))
        assertEquals(1f, SubtitleStyle.nextScale(0.8f))
        assertEquals(1.25f, SubtitleStyle.nextScale(1f))
        assertEquals(0.8f, SubtitleStyle.nextScale(1.25f))
        assertEquals(0.08f, SubtitleStyle.nextPosition(0.04f))
        assertEquals(0.16f, SubtitleStyle.nextPosition(0.08f))
        assertEquals(0.04f, SubtitleStyle.nextPosition(0.16f))
        assertEquals("小", SubtitleStyle.scaleLabel(0.8f))
        assertEquals("标准", SubtitleStyle.scaleLabel(1f))
        assertEquals("大", SubtitleStyle.scaleLabel(1.25f))
        val white = SubtitleInk.choices[0].first
        val yellow = SubtitleInk.choices[1].first
        val cyan = SubtitleInk.choices[2].first
        assertEquals("白色", SubtitleInk.label(white))
        assertEquals("黄色", SubtitleInk.label(yellow))
        assertEquals("青色", SubtitleInk.label(cyan))
        assertEquals(yellow, SubtitleInk.next(white))
        assertEquals(cyan, SubtitleInk.next(yellow))
        assertEquals(white, SubtitleInk.next(cyan))
        assertEquals("黄色", SubtitleInk.label(SubtitleInk.next(white.toArgb())))
        assertEquals(yellow, SubtitleInk.colorFor(yellow.toArgb()))
    }

    @Test
    fun loggedInObserverLeavesReconfigureAndSettingsAlone() {
        assertTrue(LoggedInRoute.opensHome(null))
        assertTrue(LoggedInRoute.opensHome("loading"))
        assertTrue(LoggedInRoute.opensHome("login"))
        assertFalse(LoggedInRoute.opensHome("home"))
        assertFalse(LoggedInRoute.opensHome("settings"))
        assertFalse(LoggedInRoute.opensHome("server_setup"))
        assertFalse(LoggedInRoute.opensHome("account"))
        assertFalse(LoggedInRoute.opensHome("proxy_settings"))
    }

    @Test
    fun settingsAndPlayerShareTheSameControls() {
        val settings = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/SettingsScreen.kt").readText()
        val prefs = projectFile("app/src/main/java/com/xxxx/emby_tv/data/local/PreferencesManager.kt").readText()
        val chrome = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/components/PlayerChrome.kt").readText()
        val menu = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/components/PlayerMenu.kt").readText()
        val login = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/LoginScreen.kt").readText()
        val activity = projectFile("app/src/main/java/com/xxxx/emby_tv/MainActivity.kt").readText()
        val home = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/HomeScreen.kt").readText()
        assertFalse(settings.contains("字幕底部边距"))
        assertFalse(settings.contains("subtitlePad + 8"))
        assertFalse(settings.contains("\"按键\""))
        assertTrue(settings.contains("字号"))
        assertTrue(settings.contains("位置"))
        assertTrue(settings.contains("颜色"))
        assertTrue(settings.contains("prefs.subtitleScale"))
        assertTrue(settings.contains("prefs.subtitleBottomPadding"))
        assertTrue(settings.contains("prefs.subtitleInk"))
        assertFalse(settings.contains("字幕同步"))
        assertTrue(settings.contains("prefs.autoSkipIntro"))
        assertTrue(settings.contains("onEditServer"))
        assertTrue(settings.contains("onSwitchAccount"))
        assertTrue(settings.contains("onLogout"))
        assertTrue(settings.contains("onOpenProxy"))
        assertTrue(settings.contains("代理配置"))
        assertTrue(prefs.contains("PlaybackGuards.correctionOnStartup"))
        assertTrue(prefs.contains("SubtitleStyle.sanitizePosition"))
        assertFalse(chrome.contains("播放校正"))
        assertTrue(chrome.contains("SubtitleStyle.nextScale"))
        assertTrue(chrome.contains("SubtitleStyle.nextPosition"))
        assertTrue(chrome.contains("SubtitleInk.next"))
        assertFalse(menu.contains("list.add(\"Correction\")"))
        assertTrue(login.contains("if (reconfigure) onReconfigureSuccess()"))
        assertTrue(login.contains("BackHandler(onBack = onReconfigureCancel)"))
        assertTrue(activity.contains("navigate(\"server_setup\")"))
        val addAccount = activity.substringAfter("onAddAccount = {").substringBefore("}")
        assertTrue(addAccount.contains("server_setup"))
        assertFalse(addAccount.contains("logout"))
        assertTrue(activity.contains("onLogout = { mainViewModel.logout() }"))
        assertTrue(activity.contains("LoggedInRoute.opensHome"))
        assertTrue(home.contains("HomeExitPrompt"))
        assertTrue(home.contains("doubleBackToExit"))
    }
}
