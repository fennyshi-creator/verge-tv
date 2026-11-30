package com.xxxx.emby_tv.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SearchPageTest {
    @Test
    fun keyboardStaysHiddenUntilTheSearchFieldIsFocused() {
        assertFalse(SearchKeyboard.visible(searchFieldFocused = false))
        assertTrue(SearchKeyboard.visible(searchFieldFocused = true))
    }

    @Test
    fun hintAsksForAPhoneOnTheSameNetwork() {
        val zh = projectFile("app/src/main/res/values-zh/strings.xml").readText()
        assertTrue(zh.contains("<string name=\"scan_qr_search_hint\">用同局域网手机扫码填写搜索信息</string>"))
        assertFalse(zh.contains("用手机扫码，填写搜索信息"))
        val screen = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/SearchScreen.kt").readText()
        assertTrue(screen.contains("showImeOnLaunch = false"))
        assertTrue(screen.contains("SearchKeyboard.visible(searchFieldFocused = false)"))
    }

    private fun projectFile(relative: String): File {
        val direct = File(relative)
        if (direct.isFile) return direct
        val fromModule = File("../$relative")
        if (fromModule.isFile) return fromModule
        return direct
    }
}
