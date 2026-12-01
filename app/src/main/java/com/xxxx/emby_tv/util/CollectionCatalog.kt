package com.xxxx.emby_tv.util

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.xxxx.emby_tv.data.model.BaseItemDto
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/** Device copy of the box catalog and direct Movie/Series member ids. */
interface CollectionCatalogStore {
    fun read(server: String, user: String): String?
    fun write(server: String, user: String, body: String)
}

class MemoryCollectionCatalogStore : CollectionCatalogStore {
    private val values = ConcurrentHashMap<String, String>()

    override fun read(server: String, user: String): String? = values[key(server, user)]

    override fun write(server: String, user: String, body: String) {
        values[key(server, user)] = body
    }

    private fun key(server: String, user: String) = "$server\u0000$user"
}

class FileCollectionCatalogStore(private val root: File) : CollectionCatalogStore {
    override fun read(server: String, user: String): String? {
        val file = file(server, user)
        if (!file.isFile) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    override fun write(server: String, user: String, body: String) {
        val file = file(server, user)
        synchronized(this) {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(body, Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(body, Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    private fun file(server: String, user: String): File = File(root, fileName(server, user))

    private fun fileName(server: String, user: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$server\u0000$user".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) } + ".json"
    }
}

object CollectionBoxLocks {
    private val locks = ConcurrentHashMap<String, Mutex>()

    fun lock(server: String, user: String, boxId: String): Mutex {
        val key = "$server\u0000$user\u0000$boxId"
        val created = Mutex()
        return locks.putIfAbsent(key, created) ?: created
    }
}

/**
 * Restores the on-device catalog, then refreshes it without being part of the
 * home content the screen waits for. A saved catalog younger than
 * [CollectionRefresh.INTERVAL_MS] is used as-is. A refresh writes the file once,
 * after every box has been read.
 */
object CollectionCatalog {
    private val persistLock = Mutex()
    private val catalogLocks = ConcurrentHashMap<String, Mutex>()
    private val warmLocks = ConcurrentHashMap<String, Mutex>()
    internal const val MEMBER_PARALLEL = 2

    /** Overlapping home opens share one refresh. The later one waits, then does not scan again. */
    suspend fun warmOnce(server: String, user: String, block: suspend () -> Unit) {
        val key = "$server\u0000$user"
        val created = Mutex()
        val mutex = warmLocks.putIfAbsent(key, created) ?: created
        if (!mutex.tryLock()) {
            mutex.withLock { }
            return
        }
        try {
            block()
        } finally {
            mutex.unlock()
        }
    }

    fun adoptIfEmpty(
        index: CollectionIndex,
        store: CollectionCatalogStore,
        server: String,
        user: String,
    ): Boolean {
        if (index.catalog() != null) return false
        val raw = store.read(server, user) ?: return false
        val snapshot = decode(raw) ?: return false
        return index.importIfEmpty(snapshot)
    }

    fun save(
        index: CollectionIndex,
        store: CollectionCatalogStore,
        server: String,
        user: String,
    ) {
        if (index.catalog() == null) return
        runCatching { store.write(server, user, encode(index.export())) }
    }

    suspend fun commit(
        index: CollectionIndex,
        store: CollectionCatalogStore,
        server: String,
        user: String,
        block: () -> Unit,
    ) {
        persistLock.withLock {
            block()
            save(index, store, server, user)
        }
    }

    suspend fun <T> withCatalog(server: String, user: String, block: suspend () -> T): T {
        val key = "$server\u0000$user"
        val created = Mutex()
        val mutex = catalogLocks.putIfAbsent(key, created) ?: created
        return mutex.withLock { block() }
    }

    /**
     * Puts a saved catalog into [index] before any network call. When the saved
     * refresh is still inside [CollectionRefresh.INTERVAL_MS], returns without
     * calling [loadCatalog] or [loadMembers]. A failed page leaves the previous
     * catalog and timestamp untouched. Success is written once.
     */
    suspend fun warm(
        index: CollectionIndex,
        store: CollectionCatalogStore,
        server: String,
        user: String,
        loadCatalog: suspend () -> List<BaseItemDto>?,
        loadMembers: suspend (boxId: String) -> TitleMembers?,
        onVisible: suspend () -> Unit = {},
        nowMs: Long = System.currentTimeMillis(),
        force: Boolean = false,
    ) {
        adoptIfEmpty(index, store, server, user)
        onVisible()
        if (!CollectionRefresh.due(index.refreshedAt(), nowMs, force)) return
        val loaded = loadCatalog() ?: return
        val boxes = loaded.filter { EmbyPresentation.isBoxSet(it) && !it.id.isNullOrBlank() }
        val ready = if (boxes.isEmpty()) {
            emptyList()
        } else {
            val fetched = coroutineScope {
                val gate = Semaphore(MEMBER_PARALLEL)
                boxes.map { box ->
                    async {
                        val id = box.id ?: return@async null
                        gate.withPermit { id to loadMembers(id) }
                    }
                }.awaitAll()
            }
            if (fetched.any { it == null || it.second == null }) return
            fetched.map { it!!.first to it.second!! }
        }
        commit(index, store, server, user) {
            index.rememberCatalog(loaded)
            for ((id, members) in ready) {
                index.rememberChildren(id, members.ids, members.complete)
            }
            index.rememberRefreshedAt(nowMs)
        }
        onVisible()
    }

    internal fun encode(snapshot: CollectionSnapshot): String {
        val boxes = JsonArray()
        for (box in snapshot.boxes) {
            val obj = JsonObject()
            obj.addProperty("id", box.id)
            obj.addProperty("name", box.name)
            obj.addProperty("complete", box.complete)
            if (box.memberIds != null) {
                val ids = JsonArray()
                box.memberIds.forEach { ids.add(it) }
                obj.add("memberIds", ids)
            }
            boxes.add(obj)
        }
        val root = JsonObject()
        root.add("boxes", boxes)
        snapshot.refreshedAtMs?.let { root.addProperty("refreshedAt", it) }
        return root.toString()
    }

    internal fun decode(raw: String): CollectionSnapshot? {
        return runCatching {
            val root = JsonParser.parseString(raw).asJsonObject
            val array = root.getAsJsonArray("boxes") ?: return CollectionSnapshot(emptyList())
            val boxes = array.mapNotNull { element ->
                if (!element.isJsonObject) return@mapNotNull null
                val obj = element.asJsonObject
                val id = obj.get("id")?.takeUnless { it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                val name = obj.get("name")?.takeUnless { it.isJsonNull }?.asString.orEmpty()
                val complete = obj.get("complete")?.takeUnless { it.isJsonNull }?.asBoolean == true
                val memberIds = if (obj.has("memberIds") && obj.get("memberIds").isJsonArray) {
                    obj.getAsJsonArray("memberIds").mapNotNull { idElement ->
                        idElement.takeUnless { it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
                    }
                } else {
                    null
                }
                StoredBox(id, name, memberIds, complete && memberIds != null)
            }
            val refreshedAt = root.get("refreshedAt")?.takeUnless { it.isJsonNull }?.asLong
            CollectionSnapshot(boxes, refreshedAt)
        }.getOrNull()
    }
}
