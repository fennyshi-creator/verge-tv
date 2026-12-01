package com.xxxx.emby_tv.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Home rows and an optional box-set catalog scan start together.
 * The screen publishes resume and latest on their own; it does not wait for the scan.
 * A null scan means this visit does no collection work.
 */
object HomeLaunch {
    fun contentWaitsForCatalog(): Boolean = false

    fun start(
        scope: CoroutineScope,
        loadContent: suspend () -> Unit,
        warmCollections: (suspend () -> Unit)? = null,
    ) {
        scope.launch { loadContent() }
        if (warmCollections == null) return
        scope.launch {
            try {
                warmCollections()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
            }
        }
    }
}
