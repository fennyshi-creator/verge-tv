package com.xxxx.emby_tv.util

import com.xxxx.emby_tv.data.model.BaseItemDto

/**
 * Decisions for opening a title from a poster row.
 * The incoming detail page can paint from the list item, and a collection
 * row keeps its slot when membership is known but the posters are not.
 */
object DetailAhead {
    /** Focus must rest before a detail prefetch starts. Inside 280–350 ms. */
    const val SETTLE_MS = 320L

    data class Slot(
        val boxId: String,
        val title: String?,
        val works: List<BaseItemDto>?,
    )

    fun startPrefetch(focusedMs: Long, alreadyCached: Boolean): Boolean =
        !alreadyCached && focusedMs >= SETTLE_MS

    /**
     * Loaded rows stay. A hinted box with no cached works reserves an empty
     * slot. A cached works list that has no other titles does not reserve one.
     */
    fun collectionSlots(
        itemId: String,
        hintedBoxIds: List<String>,
        loaded: List<Pair<BaseItemDto, List<BaseItemDto>>>,
        names: Map<String, String>,
        cachedWorks: (String) -> List<BaseItemDto>?,
    ): List<Slot> {
        val out = linkedMapOf<String, Slot>()
        for ((box, works) in EmbyPresentation.visibleCollectionRows(loaded)) {
            val id = box.id ?: continue
            if (works.isEmpty()) continue
            out[id] = Slot(id, EmbyPresentation.collectionRowTitle(box.name.orEmpty()), works)
        }
        for (id in hintedBoxIds) {
            if (id.isBlank() || out.containsKey(id)) continue
            val cached = cachedWorks(id)
            if (cached != null) {
                val others = EmbyPresentation.collectionWorks(cached, itemId)
                if (others.isEmpty()) continue
                out[id] = Slot(id, names[id]?.let { EmbyPresentation.collectionRowTitle(it) }, others)
            } else {
                out[id] = Slot(id, names[id]?.let { EmbyPresentation.collectionRowTitle(it) }, null)
            }
        }
        return out.values.toList()
    }

    fun hintedBoxIds(collectionIds: List<String>?, memberBoxIds: List<String>): List<String> {
        val ids = linkedSetOf<String>()
        collectionIds.orEmpty().filter { it.isNotBlank() }.forEach { ids += it }
        memberBoxIds.filter { it.isNotBlank() }.forEach { ids += it }
        return ids.toList()
    }
}
