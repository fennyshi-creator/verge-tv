package com.xxxx.emby_tv.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HomeComposeWindowTest {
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
        assertTrue(text.contains("continueFocus.requestFocus()"))
        val delete = File("app/src/main/java/com/xxxx/emby_tv/ui/components/ResumeDeletePrompt.kt")
            .takeIf { it.isFile }
            ?: File("../app/src/main/java/com/xxxx/emby_tv/ui/components/ResumeDeletePrompt.kt")
        val deleteText = delete.readText()
        assertTrue(deleteText.contains("Dialog("))
        assertTrue(deleteText.contains("FocusRequester.Cancel"))
    }

    @Test
    fun returningHomeKeepsLoadedLatestRows() {
        val home = File("app/src/main/java/com/xxxx/emby_tv/ui/viewmodel/HomeViewModel.kt")
            .takeIf { it.isFile }
            ?: File("../app/src/main/java/com/xxxx/emby_tv/ui/viewmodel/HomeViewModel.kt")
        val text = home.readText()
        val load = text.substringAfter("private suspend fun loadHomeContent").substringBefore("fun playNextUp")
        assertTrue(load.contains("refreshLatest"))
        assertTrue(load.contains("resumeItems = resumeDeferred.await()"))
        assertTrue(load.contains("libraryLatestItems = latestDeferred.await()"))
        val keep = load.substringAfter("} else {").substringBefore("}")
        assertTrue(keep.contains("resumeItems = resumeDeferred.await()"))
        assertTrue(!keep.contains("getLatestItems"))
        assertTrue(!keep.contains("libraryLatestItems ="))
    }
}
