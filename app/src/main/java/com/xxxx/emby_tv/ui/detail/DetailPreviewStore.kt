package com.xxxx.emby_tv.ui.detail

import android.content.Context
import com.xxxx.emby_tv.data.model.BaseItemDto
import com.xxxx.emby_tv.data.repository.EmbyRepository
import com.xxxx.emby_tv.util.CollectionMemory
import com.xxxx.emby_tv.util.DetailAhead
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * List items and one settled detail prefetch, kept for this process.
 * A new focus cancels the prefetch that has not finished. A finished one stays.
 */
object DetailPreviewStore {
    data class Bundle(
        val item: BaseItemDto?,
        val similar: List<BaseItemDto>,
        val collections: List<Pair<BaseItemDto, List<BaseItemDto>>>,
    )

    private val seeds = ConcurrentHashMap<String, BaseItemDto>()
    private val bundles = ConcurrentHashMap<String, Bundle>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var flight: Job? = null
    private var flightId: String? = null

    fun note(item: BaseItemDto) {
        val id = item.id ?: return
        val previous = seeds[id]
        seeds[id] = if (previous == null) item else richer(previous, item)
    }

    fun seed(id: String): BaseItemDto? = bundles[id]?.item ?: seeds[id]

    fun bundle(id: String): Bundle? = bundles[id]

    fun hasMembership(server: String?, user: String?, itemId: String): Boolean {
        if (server.isNullOrBlank() || user.isNullOrBlank() || itemId.isBlank()) return false
        return CollectionMemory.index(server, user).memberBoxes(itemId, emptyList()).isNotEmpty()
    }

    fun cachedCollections(server: String?, user: String?, itemId: String): List<Pair<BaseItemDto, List<BaseItemDto>>> {
        if (server.isNullOrBlank() || user.isNullOrBlank() || itemId.isBlank()) return emptyList()
        return CollectionMemory.index(server, user).rowsFor(itemId, emptyList())
    }

    fun slotsFor(
        server: String?,
        user: String?,
        item: BaseItemDto,
        loaded: List<Pair<BaseItemDto, List<BaseItemDto>>>,
    ): List<DetailAhead.Slot> {
        val id = item.id.orEmpty()
        val index = if (server.isNullOrBlank() || user.isNullOrBlank()) null else CollectionMemory.index(server, user)
        val members = index?.memberBoxes(id, emptyList()).orEmpty()
        val names = linkedMapOf<String, String>()
        for (box in members) {
            val boxId = box.id ?: continue
            box.name?.takeIf { it.isNotBlank() }?.let { names[boxId] = it }
        }
        for ((box, _) in loaded) {
            val boxId = box.id ?: continue
            box.name?.takeIf { it.isNotBlank() }?.let { names.putIfAbsent(boxId, it) }
        }
        return DetailAhead.collectionSlots(
            itemId = id,
            hintedBoxIds = DetailAhead.hintedBoxIds(item.collectionIds, members.mapNotNull { it.id }),
            loaded = loaded,
            names = names,
            cachedWorks = { boxId -> index?.works(boxId) },
        )
    }

    /** One item at a time. Cancels an unfinished prefetch for a different poster. */
    fun watch(context: Context, item: BaseItemDto) {
        val id = item.id ?: return
        note(item)
        if (bundles.containsKey(id)) return
        if (flight?.isActive == true && flightId == id) return
        flight?.cancel()
        flightId = id
        flight = scope.launch {
            delay(DetailAhead.SETTLE_MS)
            val loaded = fetch(context, id)
            if (loaded != null) bundles[id] = loaded
        }
    }

    fun cancelFlight(id: String? = null) {
        if (id != null && flightId != id) return
        flight?.cancel()
        flight = null
        flightId = null
    }

    private suspend fun fetch(context: Context, id: String): Bundle? {
        val repository = EmbyRepository.getInstance(context)
        return try {
            coroutineScope {
                val detail = async(Dispatchers.IO) { runCatching { repository.getMovieItem(id) }.getOrNull() }
                val similar = async(Dispatchers.IO) { runCatching { repository.getSimilarItems(id) }.getOrDefault(emptyList()) }
                val collections = async(Dispatchers.IO) {
                    runCatching { repository.getItemCollections(id) }.getOrDefault(emptyList())
                }
                val item = detail.await()
                item?.let { note(it) }
                Bundle(item, similar.await(), collections.await())
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    private fun richer(previous: BaseItemDto, next: BaseItemDto): BaseItemDto {
        val nextRicher = !next.overview.isNullOrBlank() || !next.people.isNullOrEmpty() || !next.mediaSources.isNullOrEmpty()
        return if (nextRicher) next else previous
    }
}
