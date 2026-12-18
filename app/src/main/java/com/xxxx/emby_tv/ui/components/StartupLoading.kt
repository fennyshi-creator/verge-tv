package com.xxxx.emby_tv.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xxxx.emby_tv.R

/**
 * Startup route only. The approved mark is the smaller one: on a 960dp-wide
 * TV the triangle is about 92dp wide, with "Verge" just under it. Logo, glow,
 * and word ease together over 1.8 seconds. The scale change stays slight.
 *
 * ic_launcher_foreground is the transparent triangle. Its glyph sits inside
 * the adaptive-icon padding, so the image box is larger than the visible mark
 * and the word is placed from the glyph's bottom, not the bitmap's bottom.
 */
object StartupMark {
    const val BACKGROUND = 0xFF0E0E0E
    const val HALF_MS = 900
    const val CYCLE_MS = 1800
    const val SCALE_MIN = 0.97f
    const val SCALE_MAX = 1f
    const val ALPHA_MIN = 0.58f
    const val ALPHA_MAX = 1f
    const val GLOW_MIN = 0.22f
    const val GLOW_MAX = 0.72f
    const val GLYPH_WIDTH_DP = 92
    const val GAP_DP = 16
    const val WORD_SP = 24
    const val GLOW_FRACTION = 0.78f

    /** Opaque bounds of drawable-xxxhdpi/ic_launcher_foreground.png (432px). */
    const val BITMAP_PX = 432
    const val GLYPH_LEFT_PX = 128
    const val GLYPH_TOP_PX = 125
    const val GLYPH_WIDTH_PX = 204
    const val GLYPH_HEIGHT_PX = 176

    fun glyphWidthFraction(): Float = GLYPH_WIDTH_PX.toFloat() / BITMAP_PX
    fun glyphTopFraction(): Float = GLYPH_TOP_PX.toFloat() / BITMAP_PX
    fun glyphHeightFraction(): Float = GLYPH_HEIGHT_PX.toFloat() / BITMAP_PX
    fun glyphBottomFraction(): Float = glyphTopFraction() + glyphHeightFraction()

    fun imageDp(): Float = GLYPH_WIDTH_DP / glyphWidthFraction()
}

private val breathEase = CubicBezierEasing(0.45f, 0.05f, 0.55f, 0.95f)

@Composable
fun StartupLoading(modifier: Modifier = Modifier) {
    val breath by rememberInfiniteTransition(label = "startup").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = StartupMark.HALF_MS, easing = breathEase),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath",
    )
    val alpha = StartupMark.ALPHA_MIN + (StartupMark.ALPHA_MAX - StartupMark.ALPHA_MIN) * breath
    val scale = StartupMark.SCALE_MIN + (StartupMark.SCALE_MAX - StartupMark.SCALE_MIN) * breath
    val glow = StartupMark.GLOW_MIN + (StartupMark.GLOW_MAX - StartupMark.GLOW_MIN) * breath
    val image = StartupMark.imageDp().dp
    Box(
        modifier
            .fillMaxSize()
            .background(Color(StartupMark.BACKGROUND)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
                transformOrigin = TransformOrigin.Center
            },
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(Modifier.size(image), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(image * StartupMark.GLOW_FRACTION)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    Color(0xFFE24B8C).copy(alpha = glow),
                                    Color(0xFF9A4AA8).copy(alpha = glow * 0.5f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = "Verge",
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Text(
                text = "Verge",
                modifier = Modifier.offset(
                    y = image * StartupMark.glyphBottomFraction() + StartupMark.GAP_DP.dp,
                ),
                style = TextStyle(
                    color = Color.White,
                    fontSize = StartupMark.WORD_SP.sp,
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }
    }
}
