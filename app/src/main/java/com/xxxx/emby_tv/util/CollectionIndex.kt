package com.xxxx.emby_tv.util

import com.xxxx.emby_tv.data.model.BaseItemDto

/**
 * Box-set catalog and direct Movie/Series member ids for one server session.
 * A null catalog means "not loaded yet". An empty list means the server has none.
 * A complete member list is trusted: a title that is absent is not a member,
 * and that box is not queried again just because this title missed.
 */
class CollectionIndex {
    private val lock = Any()
    private var catalog: List<BaseItemDto>? = null
    private var refreshedAtMs: Long? = null
    private val childIds = linkedMapOf<String, ChildList>()
    private val works = linkedMapOf<String, List<BaseItemDto>>()

    fun catalog(): List<BaseItemDto>? = synchronized(lock) { catalog }

    /** Millis of the last refresh that finished every box. Null means never. */
    fun refreshedAt(): Long? = synchronized(lock) { refreshedAtMs }

    fun rememberRefreshedAt(ms: Long) {
        synchronized(lock) { refreshedAtMs = ms }
    }

    fun rememberCatalog(boxes: List<BaseItemDto>) {
        synchronized(lock) {
            catalog = boxes.filter { EmbyPresentation.isBoxSet(it) && !it.id.isNullOrBlank() }
        }
    }

    fun children(boxId: String): List<String>? = synchronized(lock) { childIds[boxId]?.ids }

    fun childrenComplete(boxId: String): Boolean = synchronized(lock) {
        childIds[boxId]?.complete == true
    }

    fun rememberChildren(boxId: String, ids: List<String>, complete: Boolean = true) {
        synchronized(lock) {
            childIds[boxId] = ChildList(ids.filter { it.isNotBlank() }, complete)
        }
    }

    fun works(boxId: String): List<BaseItemDto>? = synchronized(lock) { works[boxId] }

    fun rememberWorks(boxId: String, items: List<BaseItemDto>) {
        synchronized(lock) { works[boxId] = items }
    }

    /** Boxes whose child list is not cached. Direct hits still need a display list, not another id scan. */
    fun boxesToScan(candidates: List<BaseItemDto>): List<BaseItemDto> {
        return synchronized(lock) {
            candidates.filter { box ->
                val id = box.id
                !id.isNullOrBlank() && !childIds.containsKey(id)
            }
        }
    }

    /**
     * Boxes that still need a member read before this title can be ruled out.
     * A complete list answers both hits and misses. An unfinished list is read
     * again only when this title was not on the pages already stored.
     */
    fun boxesToConfirm(candidates: List<BaseItemDto>, itemId: String): List<BaseItemDto> {
        return synchronized(lock) {
            candidates.filter { box ->
                val id = box.id ?: return@filter false
                val child = childIds[id]
                needsMemberFetch(child?.ids, child?.complete == true, itemId)
            }
        }
    }

    fun memberBoxes(itemId: String, direct: List<BaseItemDto>): List<BaseItemDto> {
        return synchronized(lock) { memberBoxesLocked(itemId, direct) }
    }

    fun rowsFor(
        itemId: String,
        direct: List<BaseItemDto>,
    ): List<Pair<BaseItemDto, List<BaseItemDto>>> {
        return synchronized(lock) {
            memberBoxesLocked(itemId, direct).mapNotNull { box ->
                val id = box.id ?: return@mapNotNull null
                val members = works[id] ?: return@mapNotNull null
                val others = EmbyPresentation.collectionWorks(members, itemId)
                if (others.isEmpty()) null else box to others
            }
        }
    }

    fun export(): CollectionSnapshot {
        return synchronized(lock) {
            CollectionSnapshot(
                boxes = catalog.orEmpty().mapNotNull { box ->
                    val id = box.id ?: return@mapNotNull null
                    val child = childIds[id]
                    StoredBox(
                        id = id,
                        name = box.name.orEmpty(),
                        memberIds = child?.ids,
                        complete = child?.complete == true,
                    )
                },
                refreshedAtMs = refreshedAtMs,
            )
        }
    }

    /** Replaces the catalog and member lists. Poster rows from this process stay. */
    fun import(snapshot: CollectionSnapshot) {
        synchronized(lock) { importLocked(snapshot) }
    }

    /** Fills an index that has not loaded a catalog yet. Returns false if one is already present. */
    fun importIfEmpty(snapshot: CollectionSnapshot): Boolean {
        return synchronized(lock) {
            if (catalog != null) return false
            importLocked(snapshot)
            true
        }
    }

    private fun importLocked(snapshot: CollectionSnapshot) {
        catalog = snapshot.boxes
            .filter { it.id.isNotBlank() }
            .map { BaseItemDto(id = it.id, name = it.name, type = "BoxSet") }
        refreshedAtMs = snapshot.refreshedAtMs
        childIds.clear()
        for (box in snapshot.boxes) {
            if (box.id.isBlank()) continue
            val ids = box.memberIds ?: continue
            childIds[box.id] = ChildList(ids.filter { it.isNotBlank() }, box.complete)
        }
    }

    private fun memberBoxesLocked(itemId: String, direct: List<BaseItemDto>): List<BaseItemDto> {
        val hits = linkedMapOf<String, BaseItemDto>()
        for (box in direct) {
            if (!EmbyPresentation.isBoxSet(box)) continue
            val id = box.id ?: continue
            hits.putIfAbsent(id, box)
        }
        for (box in catalog.orEmpty()) {
            val id = box.id ?: continue
            if (hits.containsKey(id)) continue
            val members = childIds[id]?.ids ?: continue
            if (EmbyPresentation.boxContainsTitle(members, itemId)) hits[id] = box
        }
        return hits.values.toList()
    }

    private data class ChildList(val ids: List<String>, val complete: Boolean)
}

/**
 * A stored member read. [complete] is false when paging stopped before a short page,
 * so a miss on that list is not final.
 */
data class TitleMembers(val ids: List<String>, val complete: Boolean)

data class StoredBox(
    val id: String,
    val name: String,
    val memberIds: List<String>?,
    val complete: Boolean,
)

data class CollectionSnapshot(
    val boxes: List<StoredBox>,
    val refreshedAtMs: Long? = null,
)

/**
 * When the saved BoxSet catalog may hit the network.
 * Returning to home never scans. A first open scans only when nothing is saved
 * or the last successful refresh is at least [INTERVAL_MS] old. An explicit
 * user refresh always scans once.
 */
object CollectionRefresh {
    const val INTERVAL_MS: Long = 5L * 24 * 60 * 60 * 1000

    enum class Visit { First, Return, User }

    fun scans(visit: Visit, refreshedAtMs: Long?, nowMs: Long): Boolean {
        return when (visit) {
            Visit.Return -> false
            Visit.User -> true
            Visit.First -> due(refreshedAtMs, nowMs, force = false)
        }
    }

    fun due(refreshedAtMs: Long?, nowMs: Long, force: Boolean): Boolean {
        if (force) return true
        val at = refreshedAtMs ?: return true
        return nowMs - at >= INTERVAL_MS
    }
}

/**
 * Unknown lists are fetched. A complete list is not, even when [itemId] is absent.
 * An unfinished list is fetched again only on a miss.
 */
internal fun needsMemberFetch(ids: List<String>?, complete: Boolean, itemId: String): Boolean {
    if (ids == null) return true
    if (complete) return false
    return itemId !in ids
}

/**
 * A home refresh re-reads a list that was already complete so new members show up.
 * A list another caller just finished, while this refresh was waiting, is kept.
 */
internal fun refreshFetches(wasComplete: Boolean, completeNow: Boolean): Boolean {
    if (!wasComplete && completeNow) return false
    return true
}

object CollectionMemory {
    private val indexes = java.util.concurrent.ConcurrentHashMap<String, CollectionIndex>()

    fun index(server: String, user: String): CollectionIndex =
        indexes.getOrPut("$server\u0000$user") { CollectionIndex() }
}
