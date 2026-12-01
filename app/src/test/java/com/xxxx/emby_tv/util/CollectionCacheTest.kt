package com.xxxx.emby_tv.util

import com.xxxx.emby_tv.data.model.BaseItemDto
import com.xxxx.emby_tv.data.remote.BOX_TITLE_MEMBER_PAGE
import com.xxxx.emby_tv.data.remote.BOX_TITLE_MEMBER_PAGES
import com.xxxx.emby_tv.data.remote.TitleMemberPager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Collections

class CollectionCacheTest {
    private val box = BaseItemDto(id = "box", name = "厂牌专题", type = "BoxSet")

    @Test
    fun completeMemberListIsTrustedWhenTheTitleIsAbsent() {
        val index = CollectionIndex()
        index.rememberCatalog(listOf(box))
        index.rememberChildren("box", listOf("other-series"), complete = true)
        assertTrue(index.boxesToConfirm(listOf(box), "series").isEmpty())
        assertFalse(needsMemberFetch(index.children("box"), complete = true, itemId = "series"))
        assertTrue(index.memberBoxes("series", emptyList()).isEmpty())
        assertEquals(listOf("box"), index.memberBoxes("other-series", emptyList()).map { it.id })

        index.rememberChildren("box", listOf("other-series"), complete = false)
        assertEquals(listOf("box"), index.boxesToConfirm(listOf(box), "series").map { it.id })
        assertFalse(needsMemberFetch(listOf("other-series"), complete = false, itemId = "other-series"))
        assertTrue(refreshFetches(wasComplete = true, completeNow = true))
        assertFalse(refreshFetches(wasComplete = false, completeNow = true))
    }

    @Test
    fun freshIndexReusesASavedCatalogWithoutAnotherScan() {
        val dir = File(System.getProperty("java.io.tmpdir"), "verge-boxes-" + System.nanoTime())
        val store = FileCollectionCatalogStore(dir)
        val first = CollectionIndex()
        val other = BaseItemDto(id = "other", name = "另一合集", type = "BoxSet")
        first.rememberCatalog(listOf(box, other))
        first.rememberChildren("box", listOf("series", "movie"), complete = true)
        first.rememberChildren("other", listOf("nope"), complete = true)
        CollectionCatalog.save(first, store, "http://emby", "user")

        val fresh = CollectionIndex()
        assertNull(fresh.catalog())
        assertTrue(CollectionCatalog.adoptIfEmpty(fresh, store, "http://emby", "user"))
        assertFalse(CollectionCatalog.adoptIfEmpty(fresh, store, "http://emby", "user"))
        assertTrue(fresh.boxesToConfirm(fresh.catalog().orEmpty(), "brand-new").isEmpty())
        assertEquals("厂牌专题", fresh.memberBoxes("series", emptyList()).single().name)
        assertEquals("厂牌专题", fresh.memberBoxes("movie", emptyList()).single().name)
        assertTrue(fresh.memberBoxes("brand-new", emptyList()).isEmpty())

        val slots = DetailAhead.collectionSlots(
            itemId = "series",
            hintedBoxIds = listOf("box"),
            loaded = emptyList(),
            names = mapOf("box" to "厂牌专题"),
            cachedWorks = { null },
        )
        assertEquals("厂牌专题中的其他作品", slots.single().title)
        assertNull(slots.single().works)
        dir.deleteRecursively()
    }

    @Test
    fun savedMembersAreVisibleBeforeTheHomeRefreshTalksToTheServer() = runBlocking {
        val store = MemoryCollectionCatalogStore()
        val saved = CollectionIndex()
        saved.rememberCatalog(listOf(box))
        saved.rememberChildren("box", listOf("series"), complete = true)
        CollectionCatalog.save(saved, store, "http://emby", "u")

        val fresh = CollectionIndex()
        var network = 0
        var visibleBeforeNetwork = false
        CollectionCatalog.warm(
            fresh,
            store,
            "http://emby",
            "u",
            loadCatalog = {
                network++
                listOf(box)
            },
            loadMembers = {
                network++
                TitleMembers(listOf("series"), complete = true)
            },
            onVisible = {
                if (network == 0 && fresh.memberBoxes("series", emptyList()).isNotEmpty()) {
                    visibleBeforeNetwork = true
                }
            },
        )
        assertTrue(visibleBeforeNetwork)
        assertTrue(fresh.boxesToConfirm(listOf(box), "brand-new").isEmpty())
    }

    @Test
    fun aFailedRefreshDoesNotDropATrustedMiss() = runBlocking {
        val index = CollectionIndex()
        index.rememberCatalog(listOf(box))
        index.rememberChildren("box", listOf("other"), complete = true)
        var calls = 0
        CollectionCatalog.warm(
            index,
            MemoryCollectionCatalogStore(),
            "s",
            "u",
            loadCatalog = { listOf(box) },
            loadMembers = {
                calls++
                null
            },
        )
        assertEquals(1, calls)
        assertEquals(listOf("other"), index.children("box"))
        assertTrue(index.boxesToConfirm(listOf(box), "series").isEmpty())
    }

    @Test
    fun homeContentShowsWithoutWaitingForTheCatalogScan() = runBlocking {
        assertFalse(HomeLaunch.contentWaitsForCatalog())
        val events = Collections.synchronizedList(mutableListOf<String>())
        val warmStarted = CompletableDeferred<Unit>()
        val releaseWarm = CompletableDeferred<Unit>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            HomeLaunch.start(
                scope,
                loadContent = { events.add("content") },
                warmCollections = {
                    warmStarted.complete(Unit)
                    releaseWarm.await()
                    events.add("warm")
                },
            )
            warmStarted.await()
            withTimeout(2_000) {
                while ("content" !in events) yield()
            }
            assertFalse(events.contains("warm"))
            releaseWarm.complete(Unit)
            withTimeout(2_000) {
                while ("warm" !in events) yield()
            }
        } finally {
            scope.cancel()
        }
        val source = projectFile("app/src/main/java/com/xxxx/emby_tv/ui/viewmodel/HomeViewModel.kt").readText()
        assertTrue(source.contains("HomeLaunch.start"))
        val content = source.substringAfter("private suspend fun loadHomeContent")
        assertFalse(content.contains("warmCollection"))
        assertFalse(content.contains("getItemCollections"))
    }

    @Test
    fun titleMemberPagesStopOnAShortPageAndDoNotTrustACappedList() {
        val short = TitleMemberPager()
        val done = short.accept(listOf("movie", "series"), returned = 2)
        assertEquals(listOf("movie", "series"), done?.ids)
        assertTrue(done?.complete == true)

        val interrupted = TitleMemberPager()
        assertNull(interrupted.fail())
        assertNull(
            interrupted.accept(List(BOX_TITLE_MEMBER_PAGE) { "id-$it" }, BOX_TITLE_MEMBER_PAGE),
        )
        val partial = interrupted.fail()
        assertEquals(BOX_TITLE_MEMBER_PAGE, partial?.ids?.size)
        assertTrue(partial?.complete == false)

        val capped = TitleMemberPager()
        var last: TitleMembers? = null
        repeat(BOX_TITLE_MEMBER_PAGES) { page ->
            last = capped.accept(
                List(BOX_TITLE_MEMBER_PAGE) { index -> "p$page-$index" },
                BOX_TITLE_MEMBER_PAGE,
            )
        }
        assertTrue(last?.complete == false)
        assertEquals(BOX_TITLE_MEMBER_PAGE * BOX_TITLE_MEMBER_PAGES, last?.ids?.size)
        assertFalse(capped.wantsPage())
    }

    private fun projectFile(relative: String): File {
        val direct = File(relative)
        if (direct.isFile) return direct
        val fromModule = File("../$relative")
        if (fromModule.isFile) return fromModule
        return direct
    }
}
