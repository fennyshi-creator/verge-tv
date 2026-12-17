package com.xxxx.emby_tv.ui.detail

import com.xxxx.emby_tv.ui.motion.Motion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ActionSliderMotionTest {
    @Test
    fun sameButtonFollowsLayoutAndAnotherButtonSlides() {
        assertTrue(ActionSliderMotion.followsLayout(ready = false, trackedSlot = -1, slot = 0))
        assertTrue(ActionSliderMotion.followsLayout(ready = true, trackedSlot = 2, slot = 2))
        assertFalse(ActionSliderMotion.followsLayout(ready = true, trackedSlot = 0, slot = 1))
        assertEquals(240, Motion.focusMs)
    }

    @Test
    fun detailActionsSlideOneWhiteSelectionAndKeepSeparateIdleShapes() {
        val detail = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/detail/MovieDetailScreen.kt").readText()
        val row = detail.substringAfter("internal fun ActionRow(").substringBefore("private data class ActionChrome")
        val face = detail.substringAfter("private fun Modifier.actionFace(").substringBefore("private fun Outline.asPath()")
        assertTrue(row.contains("ActionSliderMotion.followsLayout"))
        assertTrue(row.contains("Motion.focus()"))
        assertTrue(row.contains("showSlider = highlighted"))
        assertTrue(row.contains("drawRoundRect"))
        assertTrue(row.contains("Color.White"))
        assertFalse(row.contains("PathOperation"))
        assertFalse(row.contains("addRect"))
        assertTrue(face.contains(".minus("))
        assertTrue(face.contains("drawContent()"))
        assertFalse(face.contains("drawRoundRect"))
        assertFalse(face.contains("Color.White"))
        assertTrue(detail.contains("PathOperation.Difference"))
        assertFalse(detail.contains("if (focused) Color.White"))
        assertFalse(detail.contains("focused -> Color.White"))
        assertTrue(detail.contains("Color.White.copy(0.16f)"))
        assertTrue(detail.contains("Color.White.copy(0.28f)"))
        assertTrue(detail.contains("Arrangement.spacedBy(12.dp)"))
        val series = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/detail/SeriesDetailScreen.kt").readText()
        assertTrue(series.contains("ActionRow("))
        val collection = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/detail/CollectionDetailPage.kt").readText()
        assertFalse(collection.contains("ActionRow("))
    }

    private fun projectFile(relative: String): File {
        val direct = File(relative)
        if (direct.isFile) return direct
        val fromModule = File("../$relative")
        if (fromModule.isFile) return fromModule
        return direct
    }
}
