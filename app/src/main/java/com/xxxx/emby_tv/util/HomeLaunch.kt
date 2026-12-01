package com.xxxx.emby_tv.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Home rows and the box-set catalog scan start together.
 * The screen publishes resume and latest on their own; it does not wait for the scan.
 */
object HomeLaunch {
    fun contentWaitsForCatalog(): Boolean = false

    fun start(
        scope: CoroutineScope,
        loadContent: suspend () -> Unit,
        warmCollections: suspend () -> Unit,
    ) {
        scope.launch { loadContent() }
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
