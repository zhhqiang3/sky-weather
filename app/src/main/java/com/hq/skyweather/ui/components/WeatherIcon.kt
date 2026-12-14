package com.hq.skyweather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.hq.skyweather.data.WeatherKind
import com.hq.skyweather.ui.theme.CloudBlue
import com.hq.skyweather.ui.theme.CloudDeep
import com.hq.skyweather.ui.theme.RainBlue
import com.hq.skyweather.ui.theme.SnowBlue
import com.hq.skyweather.ui.theme.SunYellow
import kotlin.math.cos
import kotlin.math.sin

/**
 * 纯 Canvas 绘制的天气图标，避免外部图片资源与网络依赖。
 */
@Composable
fun WeatherIcon(
    kind: WeatherKind,
    modifier: Modifier = Modifier,
    sunColor: Color = SunYellow,
    cloudColor: Color = CloudBlue,
    accentColor: Color = RainBlue,
) {
    Canvas(modifier = modifier) {
        val unit = minOf(size.width, size.height)
        val cx = size.width / 2f
        val cy = size.height / 2f

        when (kind) {
            WeatherKind.CLEAR_DAY -> drawSun(cx, cy, unit * 0.26f, sunColor)
            WeatherKind.CLEAR_NIGHT -> drawMoon(cx, cy, unit * 0.26f, Color(0xFF8FB4DE))
            WeatherKind.PARTLY_DAY, WeatherKind.PARTLY_NIGHT -> {
                val day = kind == WeatherKind.PARTLY_DAY
                if (day) drawSun(cx + unit * 0.13f, cy - unit * 0.14f, unit * 0.19f, sunColor)
                else drawMoon(cx + unit * 0.13f, cy - unit * 0.14f, unit * 0.18f, Color(0xFF8FB4DE))
                drawCloud(cx - unit * 0.08f, cy + unit * 0.10f, unit * 0.30f, cloudColor)
            }
            WeatherKind.CLOUDY -> {
                drawCloud(cx - unit * 0.10f, cy - unit * 0.02f, unit * 0.24f, CloudBlue.copy(alpha = 0.75f))
                drawCloud(cx + unit * 0.07f, cy + unit * 0.08f, unit * 0.30f, cloudDeepColor(cloudColor))
            }
            WeatherKind.FOG -> {
                drawCloud(cx, cy - unit * 0.06f, unit * 0.30f, cloudColor)
                repeat(3) { i ->
                    val y = cy + unit * (0.16f + i * 0.09f)
                    drawLine(
                        color = accentColor.copy(alpha = 0.35f),
                        start = Offset(cx - unit * 0.26f, y),
                        end = Offset(cx + unit * 0.26f, y),
                        strokeWidth = unit * 0.035f,
                        cap = StrokeCap.Round,
                    )
                }
            }
            WeatherKind.DRIZZLE -> {
                drawCloud(cx, cy - unit * 0.10f, unit * 0.30f, cloudColor)
                drawDrops(cx, cy + unit * 0.16f, unit, accentColor, 3, streak = unit * 0.07f)
            }
            WeatherKind.RAIN -> {
                drawCloud(cx, cy - unit * 0.10f, unit * 0.31f, cloudDeepColor(cloudColor))
                drawDrops(cx, cy + unit * 0.17f, unit, accentColor, 4, streak = unit * 0.12f)
            }
            WeatherKind.HEAVY_RAIN -> {
                drawCloud(cx, cy - unit * 0.12f, unit * 0.32f, CloudDeep)
                drawDrops(cx, cy + unit * 0.15f, unit, accentColor, 5, streak = unit * 0.20f)
            }
            WeatherKind.SNOW -> {
                drawCloud(cx, cy - unit * 0.10f, unit * 0.31f, cloudColor)
                repeat(3) { i ->
                    val x = cx + unit * (-0.17f + i * 0.17f)
                    val y = cy + unit * (0.16f + (i % 2) * 0.10f)
                    drawCircle(SnowBlue, radius = unit * 0.035f, center = Offset(x, y))
                }
            }
            WeatherKind.THUNDER -> {
                drawCloud(cx, cy - unit * 0.11f, unit * 0.32f, CloudDeep)
                val bolt = Path().apply {
                    moveTo(cx + unit * 0.02f, cy + unit * 0.02f)
                    lineTo(cx - unit * 0.10f, cy + unit * 0.24f)
                    lineTo(cx - unit * 0.01f, cy + unit * 0.24f)
                    lineTo(cx - unit * 0.07f, cy + unit * 0.40f)
                    lineTo(cx + unit * 0.14f, cy + unit * 0.15f)
                    lineTo(cx + unit * 0.02f, cy + unit * 0.15f)
                    close()
                }
                drawPath(bolt, SunYellow)
            }
        }
    }
}

private fun cloudDeepColor(base: Color): Color = if (base == CloudBlue) CloudDeep else base

private fun DrawScope.drawSun(cx: Float, cy: Float, radius: Float, color: Color) {
    drawCircle(
        brush = androidx.compose.ui.graphics.Brush.radialGradient(
            colors = listOf(Color(0xFFFFDD8A), color),
            center = Offset(cx, cy),
            radius = radius * 1.1f,
        ),
        radius = radius,
        center = Offset(cx, cy),
    )
    val rayLength = radius * 0.55f
    repeat(8) { index ->
        rotate(degrees = index * 45f, pivot = Offset(cx, cy)) {
            drawLine(
                color = color.copy(alpha = 0.85f),
                start = Offset(cx, cy - radius - radius * 0.22f),
                end = Offset(cx, cy - radius - radius * 0.22f - rayLength),
                strokeWidth = radius * 0.16f,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawMoon(cx: Float, cy: Float, radius: Float, color: Color) {
    // 用 EvenOdd 填充规则绘制月牙，避免依赖背景色
    val crescent = Path().apply {
        fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
        addOval(
            androidx.compose.ui.geometry.Rect(
                center = Offset(cx, cy),
                radius = radius,
            ),
        )
        addOval(
            androidx.compose.ui.geometry.Rect(
                center = Offset(cx + radius * 0.52f, cy - radius * 0.30f),
                radius = radius * 0.88f,
            ),
        )
    }
    drawPath(crescent, color)
    // 星点
    drawCircle(color.copy(alpha = 0.8f), radius = radius * 0.08f, center = Offset(cx - radius * 0.7f, cy - radius * 0.9f))
    drawCircle(color.copy(alpha = 0.6f), radius = radius * 0.06f, center = Offset(cx + radius * 0.85f, cy - radius * 0.55f))
}

private fun DrawScope.drawCloud(cx: Float, cy: Float, radius: Float, color: Color) {
    drawCircle(color, radius = radius * 0.62f, center = Offset(cx - radius * 0.62f, cy + radius * 0.15f))
    drawCircle(color, radius = radius * 0.80f, center = Offset(cx, cy - radius * 0.18f))
    drawCircle(color, radius = radius * 0.58f, center = Offset(cx + radius * 0.70f, cy + radius * 0.18f))
    drawRoundRect(
        color = color,
        topLeft = Offset(cx - radius * 0.72f, cy + radius * 0.12f),
        size = Size(radius * 1.5f, radius * 0.62f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius * 0.30f),
    )
}

private fun DrawScope.drawDrops(
    cx: Float,
    topY: Float,
    unit: Float,
    color: Color,
    count: Int,
    streak: Float,
) {
    val gap = unit * 0.14f
    val startX = cx - gap * (count - 1) / 2f
    repeat(count) { index ->
        val x = startX + gap * index
        val y = topY + (if (index % 2 == 0) 0f else unit * 0.05f)
        drawLine(
            color = color.copy(alpha = 0.9f),
            start = Offset(x, y),
            end = Offset(x - unit * 0.015f, y + streak),
            strokeWidth = unit * 0.038f,
            cap = StrokeCap.Round,
        )
    }
}

/** 罗盘式风向指示 */
@Composable
fun WindCompass(
    degrees: Double?,
    modifier: Modifier = Modifier,
    color: Color = RainBlue,
) {
    Canvas(modifier = modifier) {
        val unit = minOf(size.width, size.height)
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawCircle(
            color = color.copy(alpha = 0.18f),
            radius = unit * 0.42f,
            center = Offset(cx, cy),
            style = Stroke(width = unit * 0.05f),
        )
        val angle = Math.toRadians((degrees ?: 0.0))
        val tipX = cx + (sin(angle) * unit * 0.32f).toFloat()
        val tipY = cy - (cos(angle) * unit * 0.32f).toFloat()
        val leftX = cx + (sin(angle + 2.5) * unit * 0.14f).toFloat()
        val leftY = cy - (cos(angle + 2.5) * unit * 0.14f).toFloat()
        val rightX = cx + (sin(angle - 2.5) * unit * 0.14f).toFloat()
        val rightY = cy - (cos(angle - 2.5) * unit * 0.14f).toFloat()
        val arrow = Path().apply {
            moveTo(tipX, tipY)
            lineTo(leftX, leftY)
            lineTo(rightX, rightY)
            close()
        }
        drawPath(arrow, color)
    }
}