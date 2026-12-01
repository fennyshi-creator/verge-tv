package com.xxxx.emby_tv.ui.motion

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Light pulse for text or a poster that has not arrived. Uses [Motion.fade]. */
@Composable
fun BreathingBlock(
    modifier: Modifier,
    corner: Dp = 8.dp,
) {
    val pulse = rememberInfiniteTransition(label = "breath")
    val alpha by pulse.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = Motion.fadeMs, easing = Motion.ease),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath-alpha",
    )
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(Color.White.copy(alpha = alpha)),
    )
}

@Composable
fun BreathingLines(modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Column(modifier.padding(top = 10.dp)) {
        BreathingBlock(Modifier.width(520.dp).height(12.dp))
        Spacer(Modifier.height(8.dp))
        BreathingBlock(Modifier.width(360.dp).height(12.dp))
    }
}

@Composable
fun BreathingCards(
    count: Int,
    width: Dp,
    height: Dp,
    gap: Dp,
    corner: Dp = 14.dp,
    modifier: Modifier = Modifier,
) {
    Row(modifier.padding(top = 8.dp)) {
        repeat(count) { index ->
            if (index > 0) Spacer(Modifier.width(gap))
            BreathingBlock(Modifier.width(width).height(height), corner)
        }
    }
}
