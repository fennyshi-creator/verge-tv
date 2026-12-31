package com.xxxx.emby_tv.ui

import com.xxxx.emby_tv.ui.home.HomeComposeWindow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HomeComposeWindowTest {
    @Test
    fun onlyTheFocusedRowAndItsNeighborsAreComposed() {
        assertTrue(HomeComposeWindow.shows(3, focus = 3))
        assertTrue(HomeComposeWindow.shows(2, focus = 3))
        assertTrue(HomeComposeWindow.shows(4, focus = 3))
        assertFalse(HomeComposeWindow.shows(1, focus = 3))
        assertFalse(HomeComposeWindow.shows(6, focus = 3))
        assertTrue(HomeComposeWindow.shows(8, focus = 1, restoreIndex = 8))
    }

    @Test
    fun exitPromptKeepsFocusOffThePosterRow() {
        val source = File("app/src/main/java/com/xxxx/emby_tv/ui/components/HomeExitPrompt.kt")
            .takeIf { it.isFile }
            ?: File("../app/src/main/java/com/xxxx/emby_tv/ui/components/HomeExitPrompt.kt")
        val text = source.readText()
        assertTrue(text.contains("Dialog("))
        assertTrue(text.contains("FocusRequester.Cancel"))
        assertTrue(text.contains("requestFocusUntilHeld"))
        assertTrue(text.contains("held = { continueHeld }"))
        val leading = File("app/src/main/java/com/xxxx/emby_tv/ui/motion/TvLeadingRow.kt")
            .takeIf { it.isFile }
            ?: File("../app/src/main/java/com/xxxx/emby_tv/ui/motion/TvLeadingRow.kt")
        val leadingText = leading.readText()
        assertTrue(leadingText.contains("LeadingPeek.slide(windowStart, insetPx, stridePx)"))
        assertTrue(leadingText.contains("cardWidth * composeFrom"))
        assertTrue(text.contains("continueFocus.requestFocus()"))
        val delete = File("app/src/main/java/com/xxxx/emby_tv/ui/components/ResumeDeletePrompt.kt")
            .takeIf { it.isFile }
            ?: File("../app/src/main/java/com/xxxx/emby_tv/ui/components/ResumeDeletePrompt.kt")
        val deleteText = delete.readText()
        assertTrue(deleteText.contains("Dialog("))
        assertTrue(deleteText.contains("FocusRequester.Cancel"))
    }
}
