package com.xxxx.emby_tv.util

import com.xxxx.emby_tv.data.model.BaseItemDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailAheadTest {
    private val box = BaseItemDto(id = "box", name = "奥德赛影单", type = "BoxSet")
    private val other = BaseItemDto(id = "other", name = "另一部", type = "Movie")

    @Test
    fun prefetchWaitsUntilFocusSettlesAndSkipsACachedPoster() {
        assertFalse(DetailAhead.startPrefetch(focusedMs = 279, alreadyCached = false))
        assertTrue(DetailAhead.startPrefetch(focusedMs = DetailAhead.SETTLE_MS, alreadyCached = false))
        assertTrue(DetailAhead.SETTLE_MS in 280L..350L)
        assertFalse(DetailAhead.startPrefetch(focusedMs = 1_000, alreadyCached = true))
    }

    @Test
    fun knownMembershipReservesARowUntilWorksArrive() {
        val slots = DetailAhead.collectionSlots(
            itemId = "self",
            hintedBoxIds = listOf("box"),
            loaded = emptyList(),
            names = mapOf("box" to "奥德赛影单"),
            cachedWorks = { null },
        )
        assertEquals(1, slots.size)
        assertEquals("box", slots[0].boxId)
        assertEquals("奥德赛影单中的其他作品", slots[0].title)
        assertNull(slots[0].works)
    }

    @Test
    fun cachedWorksFillTheReservedRowAndAnEmptyBoxDoesNot() {
        val filled = DetailAhead.collectionSlots(
            itemId = "self",
            hintedBoxIds = listOf("box"),
            loaded = emptyList(),
            names = mapOf("box" to "奥德赛影单"),
            cachedWorks = { listOf(BaseItemDto(id = "self"), other) },
        )
        assertEquals(listOf("other"), filled.single().works?.map { it.id })

        val empty = DetailAhead.collectionSlots(
            itemId = "self",
            hintedBoxIds = listOf("box"),
            loaded = emptyList(),
            names = emptyMap(),
            cachedWorks = { listOf(BaseItemDto(id = "self")) },
        )
        assertTrue(empty.isEmpty())
    }

    @Test
    fun loadedRowStaysAboveASecondHintAndAStrangerCacheIsNotFinal() {
        val slots = DetailAhead.collectionSlots(
            itemId = "self",
            hintedBoxIds = DetailAhead.hintedBoxIds(listOf("box", "next"), listOf("box")),
            loaded = listOf(box to listOf(other)),
            names = mapOf("next" to "下一部"),
            cachedWorks = { null },
        )
        assertEquals(listOf("box", "next"), slots.map { it.boxId })
        assertEquals(listOf("other"), slots[0].works?.map { it.id })
        assertNull(slots[1].works)

        val index = CollectionIndex()
        index.rememberChildren("box", listOf("other"), complete = true)
        assertTrue(index.boxesToConfirm(listOf(box), "self").isEmpty())
        index.rememberChildren("box", listOf("other"), complete = false)
        assertEquals(listOf("box"), index.boxesToConfirm(listOf(box), "self").map { it.id })
        index.rememberChildren("box", listOf("self", "other"), complete = true)
        assertTrue(index.boxesToConfirm(listOf(box), "self").isEmpty())
    }
}
