package com.xxxx.emby_tv.ui.connect

import kotlin.math.PI

/**
 * Center plate on the login QR. The code is drawn in a 248dp tile with 18dp
 * of padding. The plate stays a small circle so the covered area is inside
 * QR level L (about 7 percent), which is what the generator uses.
 */
object LoginQrMark {
    const val TILE_DP = 248
    const val PADDING_DP = 18
    const val PLATE_DP = 46
    /**
     * Fitted size of verge_mark inside the plate. The nodpi bitmap is almost
     * all triangle, so this stays inside the 46dp circle and leaves a white rim.
     */
    const val MARK_DP = 34

    fun codeDp(): Int = TILE_DP - PADDING_DP * 2

    fun plateFraction(): Float = PLATE_DP.toFloat() / codeDp()

    /** Circle area over the code. Level L still corrects this. */
    fun coveredArea(): Float {
        val radius = plateFraction() / 2f
        return (PI * radius * radius).toFloat()
    }

    fun staysScannable(): Boolean = coveredArea() < 0.07f
}
