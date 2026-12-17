package com.xxxx.emby_tv.ui.player

/**
 * Screen-on flags for the playback page. The page stays awake while it is
 * showing, including when playback is paused, and the previous bits are put
 * back when the page leaves.
 */
internal object PlaybackWake {
    fun hadFlag(flags: Int, keepOnBit: Int): Boolean = flags and keepOnBit != 0

    fun flagsOnEnter(flags: Int, keepOnBit: Int): Int = flags or keepOnBit

    fun flagsOnLeave(flags: Int, keepOnBit: Int, hadFlag: Boolean): Int =
        if (hadFlag) flags or keepOnBit else flags and keepOnBit.inv()
}
