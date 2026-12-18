package com.xxxx.emby_tv.ui.home

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType

/**
 * A short OK press activates. Holding OK past [HOLD_MS] opens the action once.
 * The first repeat after the threshold counts, and so does key-up when a
 * remote never repeats. A later repeat or the matching key-up does not fire again.
 */
class ConfirmHold(private val holdMs: Long = HOLD_MS) {
    enum class Action { Ignore, Consume, Activate, Hold }

    private var downAt = -1L
    private var held = false

    fun onEvent(type: KeyEventType, key: Key, repeat: Boolean, nowMs: Long): Action {
        if (!isConfirm(key)) return Action.Ignore
        if (type == KeyEventType.KeyDown) {
            if (!repeat) {
                downAt = nowMs
                held = false
                return Action.Consume
            }
            if (!held && downAt >= 0L && nowMs - downAt >= holdMs) {
                held = true
                return Action.Hold
            }
            return Action.Consume
        }
        if (type == KeyEventType.KeyUp) {
            if (downAt < 0L) return Action.Consume
            val elapsed = nowMs - downAt
            downAt = -1L
            if (held) {
                held = false
                return Action.Consume
            }
            return if (elapsed >= holdMs) Action.Hold else Action.Activate
        }
        return Action.Ignore
    }

    companion object {
        const val HOLD_MS = 500L

        fun isConfirm(key: Key): Boolean =
            key == Key.DirectionCenter || key == Key.Enter || key == Key.NumPadEnter
    }
}
