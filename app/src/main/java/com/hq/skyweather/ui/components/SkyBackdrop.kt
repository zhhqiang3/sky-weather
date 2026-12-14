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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hq.skyweather.data.WeatherKind
import com.hq.skyweather.ui.theme.HeroBottom
import com.hq.skyweather.ui.theme.HeroTop
import kotlin.random.Random

/**
 * Hero 天空卡片的色彩方案（1:1 对齐 Stitch 6 种气象氛围渐变规范）。
 * 雾天与雪天为轻透浅色调背景，[useDarkContent] 为 true，Hero 卡片切换为深海蓝文字以保证高可读性。
 */
data class SkyBackdropStyle(
    val stops: Array<Pair<Float, Color>>,
    val useDarkContent: Boolean,
)

fun skyBackdropStyleOf(kind: WeatherKind): SkyBackdropStyle = when (kind) {
    WeatherKind.CLEAR_DAY, WeatherKind.PARTLY_DAY -> SkyBackdropStyle(
        stops = arrayOf(
            0.0f to Color(0xFF2E86F5),
            0.52f to Color(0xFF5BA8FF),
            1.0f to Color(0xFF8ED1FC),
        ),
        useDarkContent = false,
    )

    WeatherKind.CLEAR_NIGHT, WeatherKind.PARTLY_NIGHT -> SkyBackdropStyle(
        stops = arrayOf(
            0.0f to Color(0xFF0D1B38),
            0.55f to Color(0xFF1B315E),
            1.0f to Color(0xFF2D4A85),
        ),
        useDarkContent = false,
    )

    WeatherKind.CLOUDY -> SkyBackdropStyle(
        stops = arrayOf(
            0.0f to Color(0xFF647E9E),
            0.55f to Color(0xFF8FA6C2),
            1.0f to Color(0xFFB8C8DC),
        ),
        useDarkContent = false,
    )

    WeatherKind.DRIZZLE, WeatherKind.RAIN, WeatherKind.HEAVY_RAIN, WeatherKind.THUNDER -> SkyBackdropStyle(
        stops = arrayOf(
            0.0f to Color(0xFF1E2E4D),
            0.55f to Color(0xFF344C73),
            1.0f to Color(0xFF4E6B94),
        ),
        useDarkContent = false,
    )

    WeatherKind.FOG -> SkyBackdropStyle(
        stops = arrayOf(
            0.0f to Color(0xFF8A9BB0),
            0.55f to Color(0xFFB1C0D1),
            1.0f to Color(0xFFD5DFE9),
        ),
        useDarkContent = true,
    )

    WeatherKind.SNOW -> SkyBackdropStyle(
        stops = arrayOf(
            0.0f to Color(0xFF7FB2E5),
            0.55f to Color(0xFFB4D4F4),
            1.0f to Color(0xFFE8F1FC),
        ),
        useDarkContent = true,
    )
}

/**
 * 主卡片动态天空背景：145° 三段线性渐变 + 对齐右侧图标的柔和大气光晕 + 克制的气象粒子细节。
 */
@Composable
fun SkyBackdrop(
    kind: WeatherKind,
    modifier: Modifier = Modifier,
    radius: Dp = 28.dp,
) {
    val style = skyBackdropStyleOf(kind)
    val glowColor = when (kind) {
        WeatherKind.CLEAR_DAY, WeatherKind.PARTLY_DAY -> Color(0xFFFFF4C1).copy(alpha = 0.28f)
        WeatherKind.CLEAR_NIGHT, WeatherKind.PARTLY_NIGHT -> Color(0xFFA8C8FF).copy(alpha = 0.14f)
        WeatherKind.CLOUDY -> Color.White.copy(alpha = 0.18f)
        WeatherKind.FOG -> Color.White.copy(alpha = 0.24f)
        WeatherKind.DRIZZLE, WeatherKind.RAIN, WeatherKind.HEAVY_RAIN -> Color(0xFF8CC0F5).copy(alpha = 0.12f)
        WeatherKind.SNOW -> Color.White.copy(alpha = 0.28f)
        WeatherKind.THUNDER -> Color(0xFFFFE57F).copy(alpha = 0.16f)
    }

    Box(
        modifier
            .clip(RoundedCornerShape(radius))
            .background(
                Brush.linearGradient(
                    colorStops = style.stops,
                    start = Offset(0f, 0f),
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                ),
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 主大气光晕统一锚定在右侧天气图标中心，与太阳/月亮/闪电自然融合不分离
            val glowCenter = when (kind) {
                WeatherKind.THUNDER -> Offset(w * 0.80f, h * 0.66f)
                else -> Offset(w * 0.80f, h * 0.62f)
            }
            val glowRadius = if (kind == WeatherKind.THUNDER) w * 0.34f else w * 0.44f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor, Color.Transparent),
                    center = glowCenter,
                    radius = glowRadius,
                ),
                radius = glowRadius,
                center = glowCenter,
            )

            // 左下柔和天际反光
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (style.useDarkContent) 0.20f else 0.10f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.10f, h * 0.92f),
                    radius = w * 0.42f,
                ),
                radius = w * 0.42f,
                center = Offset(w * 0.10f, h * 0.92f),
            )

            when (kind) {
                WeatherKind.CLEAR_DAY -> Unit
                WeatherKind.PARTLY_DAY -> drawSoftMistClouds(w, h, alpha = 0.09f)
                WeatherKind.CLEAR_NIGHT, WeatherKind.PARTLY_NIGHT -> drawStars(w, h)
                WeatherKind.CLOUDY -> drawSoftMistClouds(w, h, alpha = 0.12f)
                WeatherKind.FOG -> drawSoftMistClouds(w, h, alpha = 0.22f)
                WeatherKind.DRIZZLE -> drawRainStreaks(w, h, count = 12, alpha = 0.14f, lengthFactor = 0.10f)
                WeatherKind.RAIN -> drawRainStreaks(w, h, count = 18, alpha = 0.18f, lengthFactor = 0.13f)
                WeatherKind.HEAVY_RAIN -> drawRainStreaks(w, h, count = 24, alpha = 0.22f, lengthFactor = 0.17f)
                WeatherKind.SNOW -> drawSnowflakes(w, h)
                WeatherKind.THUNDER -> drawRainStreaks(w, h, count = 18, alpha = 0.16f, lengthFactor = 0.14f)
            }
        }
    }
}

private fun DrawScope.drawStars(w: Float, h: Float) {
    val random = Random(11)
    repeat(20) {
        val x = random.nextFloat() * w
        val y = random.nextFloat() * h * 0.72f
        val radius = 1.1f + random.nextFloat() * 1.6f
        drawCircle(Color.White.copy(alpha = 0.22f + random.nextFloat() * 0.50f), radius, Offset(x, y))
    }
}

private fun DrawScope.drawSoftMistClouds(w: Float, h: Float, alpha: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = alpha), Color.Transparent),
            center = Offset(w * 0.26f, h * 0.26f),
            radius = w * 0.42f,
        ),
        radius = w * 0.42f,
        center = Offset(w * 0.26f, h * 0.26f),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = alpha * 0.85f), Color.Transparent),
            center = Offset(w * 0.68f, h * 0.78f),
            radius = w * 0.48f,
        ),
        radius = w * 0.48f,
        center = Offset(w * 0.68f, h * 0.78f),
    )
}

private fun DrawScope.drawRainStreaks(
    w: Float,
    h: Float,
    count: Int,
    alpha: Float,
    lengthFactor: Float,
) {
    val random = Random(29)
    val len = h * lengthFactor
    repeat(count) {
        val x = w * (0.28f + random.nextFloat() * 0.72f)
        val y = random.nextFloat() * h * 0.82f
        val end = Offset(x - len * 0.26f, y + len)
        drawLine(
            brush = Brush.linearGradient(
                listOf(Color.Transparent, Color(0xFFD5E9FF).copy(alpha = alpha)),
                start = Offset(x, y),
                end = end,
            ),
            start = Offset(x, y),
            end = end,
            strokeWidth = 2.0f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSnowflakes(w: Float, h: Float) {
    val random = Random(43)
    repeat(22) {
        val x = random.nextFloat() * w
        val y = random.nextFloat() * h * 0.88f
        val radius = 1.6f + random.nextFloat() * 2.6f
        drawCircle(
            color = Color.White.copy(alpha = 0.42f + random.nextFloat() * 0.38f),
            radius = radius,
            center = Offset(x, y),
        )
    }
}

/** 玻璃拟态底板 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    darkContent: Boolean = false,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(100.dp))
            .background(Color.White.copy(alpha = if (darkContent) 0.48f else 0.18f))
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
