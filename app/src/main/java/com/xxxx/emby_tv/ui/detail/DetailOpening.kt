package com.xxxx.emby_tv.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.dp
import com.xxxx.emby_tv.ui.home.ConfirmHold
import com.xxxx.emby_tv.ui.motion.BreathingBlock
import com.xxxx.emby_tv.ui.motion.BreathingLines

/**
 * Poster OK opens the detail route immediately. The first frame is only the
 * page background and placeholders, so a slow TV can show that frame before
 * the full movie or series page is composed. A list seed does not skip this.
 */
object DetailOpening {
    const val BACKGROUND = 0xFF100E0C

    fun showsPlaceholder(placeholderDrawn: Boolean, itemReady: Boolean): Boolean =
        !placeholderDrawn || !itemReady

    /**
     * Opening movie or series detail from a poster list, or from another
     * movie or series detail, cuts straight to the detail frame.
     * The 280 ms crossfade stays on every other forward navigation.
     */
    fun cutsFade(from: String?, to: String?): Boolean =
        opensMovieOrSeries(to) && (posterList(from) || opensMovieOrSeries(from))

    /**
     * Popping from one movie or series detail back to another movie or series
     * detail also cuts. Popping from detail to home or a list keeps the fade.
     */
    fun cutsPopFade(from: String?, to: String?): Boolean =
        opensMovieOrSeries(from) && opensMovieOrSeries(to)

    fun opensMovieOrSeries(route: String?): Boolean =
        route == "series/{seriesId}" || route == "media/{mediaId}"

    fun posterList(route: String?): Boolean {
        if (route == null) return false
        return route == "home" ||
            route == "favorites" ||
            route == "search" ||
            route.startsWith("library/") ||
            route.startsWith("browse/") ||
            route.startsWith("collection/") ||
            route.startsWith("person/")
    }
}

/**
 * The OK that opened the poster, and any OK pressed before the real detail
 * page has been drawn, must not start playback. After that page is on screen,
 * a new OK can play.
 */
class DetailConfirmGate {
    private var contentDrawn = false
    private var confirmDown = false
    private var openingReleasePending = true

    fun markContentDrawn() {
        contentDrawn = true
    }

    fun blocksPlay(): Boolean = !contentDrawn

    fun consume(type: KeyEventType, key: Key): Boolean {
        if (!ConfirmHold.isConfirm(key)) return false
        if (type == KeyEventType.KeyDown) {
            confirmDown = true
            return !contentDrawn
        }
        if (type == KeyEventType.KeyUp) {
            val tailOfOpeningPress = openingReleasePending && !confirmDown
            confirmDown = false
            if (tailOfOpeningPress) {
                openingReleasePending = false
                return true
            }
            return !contentDrawn
        }
        return false
    }
}

@Composable
fun DetailOpeningFrame(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .background(Color(DetailOpening.BACKGROUND)),
    ) {
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 48.dp, vertical = 56.dp),
        ) {
            BreathingBlock(Modifier.width(280.dp).height(36.dp))
            BreathingLines()
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BreathingBlock(Modifier.width(112.dp).height(40.dp), corner = 20.dp)
                BreathingBlock(Modifier.width(40.dp).height(40.dp), corner = 20.dp)
                BreathingBlock(Modifier.width(40.dp).height(40.dp), corner = 20.dp)
            }
        }
    }
}
