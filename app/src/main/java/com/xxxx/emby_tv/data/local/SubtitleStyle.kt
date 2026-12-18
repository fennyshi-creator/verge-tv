package com.xxxx.emby_tv.data.local

/**
 * Subtitle size, position, and color shared by top-level Settings and the
 * in-player sheet. Both screens persist the same preference values.
 * Time offset stays per video and is not part of this set.
 */
object SubtitleStyle {
    val scales: List<Pair<Float, String>> = listOf(
        0.8f to "小",
        1f to "标准",
        1.25f to "大",
    )
    val positions: List<Pair<Float, String>> = listOf(
        0.04f to "偏低",
        0.08f to "标准",
        0.16f to "偏高",
    )

    const val DEFAULT_POSITION = 0.08f

    fun scaleLabel(value: Float): String = nearest(scales, value, fallbackIndex = 1).second

    fun nextScale(value: Float): Float = next(scales, value, fallbackIndex = 1)

    fun positionLabel(value: Float): String = nearest(positions, value, fallbackIndex = 1).second

    fun nextPosition(value: Float): Float = next(positions, value, fallbackIndex = 1)

    /**
     * Bottom padding is a fraction of the screen. A broken settings control
     * used to store 8, 16, and similar whole numbers. Those, and any other
     * value that is not one of the three positions, return to 标准.
     */
    fun sanitizePosition(value: Float): Float {
        return positions.firstOrNull { kotlin.math.abs(it.first - value) < 0.01f }?.first
            ?: DEFAULT_POSITION
    }

    private fun nearest(
        options: List<Pair<Float, String>>,
        value: Float,
        fallbackIndex: Int,
    ): Pair<Float, String> {
        return options.minByOrNull { kotlin.math.abs(it.first - value) } ?: options[fallbackIndex]
    }

    private fun next(
        options: List<Pair<Float, String>>,
        value: Float,
        fallbackIndex: Int,
    ): Float {
        val index = options.indexOfFirst { kotlin.math.abs(it.first - value) < 0.01f }
            .let { if (it < 0) fallbackIndex else it }
        return options[(index + 1) % options.size].first
    }
}
