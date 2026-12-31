package com.xxxx.emby_tv.ui.home

/**
 * Home composes the focused row and one neighbor on each side.
 * A restored row stays composed even when it is farther away, so focus
 * can land on it after returning from detail.
 */
object HomeComposeWindow {
    const val RADIUS = 1

    fun shows(index: Int, focus: Int, restoreIndex: Int = -1): Boolean {
        if (index < 0) return false
        if (restoreIndex >= 0 && index == restoreIndex) return true
        return kotlin.math.abs(index - focus) <= RADIUS
    }
}
