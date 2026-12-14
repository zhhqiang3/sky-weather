package com.hq.skyweather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.hq.skyweather.ui.theme.HeroBottom
import com.hq.skyweather.ui.theme.HeroTop
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * 主卡片的天空背景：垂直渐变 + 柔光晕 + 星点（夜间）。
 * 纯绘制，零资源依赖。
 */
@Composable
fun SkyBackdrop(
    isDay: Boolean,
    modifier: Modifier = Modifier,
    radius: androidx.compose.ui.unit.Dp = 28.dp,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(radius))
            .background(
                Brush.verticalGradient(
                    colors = if (isDay) {
                        listOf(Color(0xFF63A5EE), Color(0xFF4A88DA), Color(0xFF2C629F))
                    } else {
                        listOf(Color(0xFF1B3159), Color(0xFF25477A), Color(0xFF3A69A6))
                    },
                ),
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // 右上柔光
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDay) 0.28f else 0.10f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.84f, h * 0.18f),
                    radius = w * 0.55f,
                ),
                radius = w * 0.55f,
                center = Offset(w * 0.84f, h * 0.18f),
            )
            // 左下光晕
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFBFD8F5).copy(alpha = if (isDay) 0.16f else 0.10f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.08f, h * 0.92f),
                    radius = w * 0.45f,
                ),
                radius = w * 0.45f,
                center = Offset(w * 0.08f, h * 0.92f),
            )
            if (isDay) {
                drawSunbeams(w, h)
            } else {
                drawStars(w, h)
            }
        }
    }
}

private fun DrawScope.drawSunbeams(w: Float, h: Float) {
    val center = Offset(w * 0.86f, h * 0.12f)
    repeat(5) { i ->
        val angle = Math.toRadians((200.0 + i * 9.0))
        val len = w * 0.62f
        val end = Offset(
            center.x + (cos(angle) * len).toFloat(),
            center.y - (sin(angle) * len).toFloat(),
        )
        drawLine(
            brush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                start = center,
                end = end,
            ),
            start = center,
            end = end,
            strokeWidth = w * 0.02f,
        )
    }
}

private fun DrawScope.drawStars(w: Float, h: Float) {
    val random = Random(7)
    repeat(18) {
        val x = random.nextFloat() * w
        val y = random.nextFloat() * h * 0.7f
        val radius = 1.2f + random.nextFloat() * 1.8f
        drawCircle(Color.White.copy(alpha = 0.25f + random.nextFloat() * 0.5f), radius, Offset(x, y))
    }
}

/** 玻璃拟态底板 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(100.dp))
            .background(Color.White.copy(alpha = 0.18f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) { content() }
}

/** 调试用：渐变色块 */
@Composable
fun GradientPill(modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(100.dp))
            .background(Brush.horizontalGradient(listOf(HeroTop, HeroBottom))),
    )
}