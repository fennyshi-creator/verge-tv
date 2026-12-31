package com.xxxx.emby_tv.ui.player

/**
 * One live player in the process. A new open releases the previous output
 * first, so a title left running in the background cannot keep its audio
 * while the next title starts. Seek does not come through here.
 */
object ActivePlayback {
    private val lock = Any()
    private var live: FsPlayback? = null

    fun claim(player: FsPlayback): FsPlayback? {
        val previous = synchronized(lock) {
            val old = live
            live = player
            old
        }
        if (previous != null && previous !== player && !previous.isReleased) {
            previous.releaseOutput()
            return previous
        }
        return null
    }

    fun drop(player: FsPlayback) {
        synchronized(lock) {
            if (live === player) live = null
        }
    }

    /** Test hook. */
    internal fun current(): FsPlayback? = synchronized(lock) { live }
}
