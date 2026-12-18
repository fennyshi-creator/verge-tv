package com.xxxx.emby_tv.ui.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * The same three subtitle colors the in-player sheet cycles. Settings stores
 * the ARGB int [Color.toArgb] already writes, so both screens stay in step.
 */
object SubtitleInk {
    val choices: List<Pair<Color, String>> = listOf(
        Color.White to "白色",
        Color(0xFFFFE14A) to "黄色",
        Color(0xFF7FDBFF) to "青色",
    )

    fun label(argb: Int): String {
        return choices.firstOrNull { it.first.toArgb() == argb }?.second ?: choices.first().second
    }

    fun label(color: Color): String = label(color.toArgb())

    fun next(argb: Int): Int {
        val index = choices.indexOfFirst { it.first.toArgb() == argb }.let { if (it < 0) 0 else it }
        return choices[(index + 1) % choices.size].first.toArgb()
    }

    fun next(color: Color): Color = colorFor(next(color.toArgb()))

    fun colorFor(argb: Int): Color {
        return choices.firstOrNull { it.first.toArgb() == argb }?.first ?: choices.first().first
    }
}
