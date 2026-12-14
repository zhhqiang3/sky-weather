package com.hq.skyweather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import com.hq.skyweather.data.WeatherKind
import com.hq.skyweather.ui.theme.RainBlue
import kotlin.math.cos
import kotlin.math.sin

/**
 * 1:1 还原 Stitch 视觉规范（80×80 SVG 坐标系）的 11 种天气状态矢量图标：
 * 多层渐变光影、虚线日光环、玻璃态云层描边、水滴雨珠、六角雪花与雷暴闪电。
 */
@Composable
fun WeatherIcon(
    kind: WeatherKind,
    modifier: Modifier = Modifier,
    onDark: Boolean = false,
    tintOverride: Color? = null,
) {
    Canvas(modifier = modifier) {
        val unit = minOf(size.width, size.height)
        val scale = unit / 80f
        val offsetX = (size.width - unit) / 2f
        val offsetY = (size.height - unit) / 2f

        withTransform({
            translate(offsetX, offsetY)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            if (tintOverride != null) {
                drawMonochromeWeather(kind, tintOverride)
            } else {
                drawRichWeather(kind, onDark)
            }
        }
    }
}

private fun DrawScope.drawMonochromeWeather(kind: WeatherKind, tint: Color) {
    when (kind) {
        WeatherKind.CLEAR_DAY -> {
            drawSunRays(tint.copy(alpha = 0.8f))
            drawCircle(tint, radius = 18f, center = Offset(40f, 40f))
        }
        WeatherKind.CLEAR_NIGHT -> {
            drawPath(SvgPaths.clearNightMoon, tint)
        }
        WeatherKind.PARTLY_DAY -> {
            // 太阳略偏左上并配柔和光线，单色导航栏图标下也能清晰辨识日+云
            val sunCenter = Offset(26f, 25f)
            drawCircle(tint.copy(alpha = 0.55f), radius = 12f, center = sunCenter)
            val rayColor = tint.copy(alpha = 0.70f)
            drawLine(rayColor, Offset(26f, 6f), Offset(26f, 10f), strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(rayColor, Offset(7f, 25f), Offset(11f, 25f), strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(rayColor, Offset(12.5f, 11.5f), Offset(15.5f, 14.5f), strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(rayColor, Offset(39.5f, 11.5f), Offset(36.5f, 14.5f), strokeWidth = 3f, cap = StrokeCap.Round)
            drawPath(SvgPaths.partlyCloud, tint)
        }
        WeatherKind.PARTLY_NIGHT -> {
            drawPath(SvgPaths.partlyNightMoon, tint.copy(alpha = 0.72f))
            drawPath(SvgPaths.partlyCloud, tint)
        }
        else -> {
            drawPath(SvgPaths.partlyCloud, tint)
        }
    }
}

private fun DrawScope.drawRichWeather(kind: WeatherKind, onDark: Boolean) {
    when (kind) {
        WeatherKind.CLEAR_DAY -> {
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to Color(0xFFFFD54F).copy(alpha = if (onDark) 0.50f else 0.42f),
                    0.60f to Color(0xFFFFB300).copy(alpha = if (onDark) 0.18f else 0.12f),
                    1.0f to Color(0x00FFB300),
                    center = Offset(40f, 40f),
                    radius = 36f,
                ),
                radius = 36f,
                center = Offset(40f, 40f),
            )
            drawSunRays(Color(0xFFFFC82E).copy(alpha = if (onDark) 0.90f else 0.75f))
            drawCircle(
                brush = Brush.linearGradient(
                    0.0f to Color(0xFFFFE57F),
                    0.5f to Color(0xFFFFC107),
                    1.0f to Color(0xFFFF8F00),
                    start = Offset(24f, 20f),
                    end = Offset(56f, 60f),
                ),
                radius = 18f,
                center = Offset(40f, 40f),
            )
            rotate(degrees = -30f, pivot = Offset(34f, 33f)) {
                drawOval(
                    color = Color.White.copy(alpha = 0.45f),
                    topLeft = Offset(28f, 29.5f),
                    size = Size(12f, 7f),
                )
            }
        }

        WeatherKind.CLEAR_NIGHT -> {
            // 渐变圆心与绘制圆心严格一致，避免出现硬圆切边
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to Color(0xFFA8C8FF).copy(alpha = if (onDark) 0.24f else 0.28f),
                    0.55f to Color(0xFFA8C8FF).copy(alpha = if (onDark) 0.08f else 0.10f),
                    1.0f to Color(0x00A8C8FF),
                    center = Offset(42f, 41f),
                    radius = 36f,
                ),
                radius = 36f,
                center = Offset(42f, 41f),
            )
            drawPath(
                path = SvgPaths.clearNightMoon,
                brush = Brush.linearGradient(
                    0.0f to Color(0xFFFFF4C1),
                    0.55f to Color(0xFFFFD875),
                    1.0f to Color(0xFFE5A93B),
                    start = Offset(22f, 18f),
                    end = Offset(56f, 60f),
                ),
            )
            drawPath(SvgPaths.starBig, Color(0xFFFFE57F))
            drawPath(SvgPaths.starSmall, Color(0xFFA8C8FF))
            drawCircle(Color(0xFFFFE57F).copy(alpha = 0.85f), radius = 1.8f, center = Offset(62f, 41f))
        }

        WeatherKind.PARTLY_DAY -> {
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFE57F), Color(0xFFFF9800)),
                    start = Offset(16f, 16f),
                    end = Offset(44f, 44f),
                ),
                radius = 14f,
                center = Offset(30f, 30f),
            )
            drawCircle(
                color = Color(0xFFFFD54F).copy(alpha = if (onDark) 0.72f else 0.50f),
                radius = 18f,
                center = Offset(30f, 30f),
                style = Stroke(
                    width = 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 4f)),
                ),
            )
            drawPath(
                path = SvgPaths.partlyCloud,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.98f),
                        Color(0xFFDCE8F8).copy(alpha = 0.92f),
                    ),
                    start = Offset(20f, 32f),
                    end = Offset(64f, 62f),
                ),
            )
            drawPath(
                path = SvgPaths.partlyCloud,
                color = Color.White,
                style = Stroke(width = 1.2f),
            )
        }

        WeatherKind.PARTLY_NIGHT -> {
            drawPath(
                path = SvgPaths.partlyNightMoon,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFF2B2), Color(0xFFE5A93B)),
                    start = Offset(20f, 14f),
                    end = Offset(42f, 38f),
                ),
            )
            drawCircle(Color(0xFFA8C8FF), radius = 1.6f, center = Offset(52f, 20f))
            drawPath(
                path = SvgPaths.partlyCloud,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFEEF4FC), Color(0xFFC1D2EA)),
                    start = Offset(20f, 34f),
                    end = Offset(64f, 62f),
                ),
            )
            drawPath(
                path = SvgPaths.partlyCloud,
                color = Color.White,
                style = Stroke(width = 1.0f),
            )
        }

        WeatherKind.CLOUDY -> {
            drawPath(
                path = SvgPaths.cloudyBack,
                brush = Brush.linearGradient(
                    colors = if (onDark) {
                        listOf(Color(0xFFC4D6EC), Color(0xFF7B95B4))
                    } else {
                        listOf(Color(0xFFD2DFEF), Color(0xFF9EB4CE))
                    },
                    start = Offset(28f, 18f),
                    end = Offset(66f, 48f),
                ),
            )
            drawPath(
                path = SvgPaths.cloudyFront,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFF6FAFF), Color(0xFFCBD9EC)),
                    start = Offset(14f, 30f),
                    end = Offset(58f, 62f),
                ),
            )
            drawPath(
                path = SvgPaths.cloudyFront,
                color = Color.White,
                style = Stroke(width = 1.2f),
            )
        }

        WeatherKind.FOG -> {
            drawPath(
                path = SvgPaths.fogCloud,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFBACAD9)),
                    start = Offset(18f, 18f),
                    end = Offset(62f, 46f),
                ),
            )
            drawPath(
                path = SvgPaths.fogCloud,
                color = Color.White.copy(alpha = 0.92f),
                style = Stroke(width = 1.1f),
            )
            val mistEdge = if (onDark) Color(0xFFDBE8F8) else Color(0xFF6E849E)
            val mistMid = if (onDark) Color(0xFFFFFFFF) else Color(0xFF566E8A)
            val mistBrush = Brush.horizontalGradient(
                0.0f to mistEdge.copy(alpha = 0.16f),
                0.5f to mistMid.copy(alpha = 0.82f),
                1.0f to mistEdge.copy(alpha = 0.16f),
                startX = 14f,
                endX = 66f,
            )
            drawRoundRect(
                brush = mistBrush,
                topLeft = Offset(14f, 51f),
                size = Size(52f, 3.5f),
                cornerRadius = CornerRadius(1.75f, 1.75f),
            )
            drawRoundRect(
                brush = mistBrush,
                topLeft = Offset(20f, 58f),
                size = Size(40f, 3.5f),
                cornerRadius = CornerRadius(1.75f, 1.75f),
                alpha = 0.78f,
            )
            drawRoundRect(
                brush = mistBrush,
                topLeft = Offset(26f, 65f),
                size = Size(28f, 3f),
                cornerRadius = CornerRadius(1.5f, 1.5f),
                alpha = 0.55f,
            )
        }

        WeatherKind.DRIZZLE -> {
            drawPath(
                path = SvgPaths.drizzleCloud,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFEAF1FA), Color(0xFFBACCE2)),
                    start = Offset(16f, 18f),
                    end = Offset(62f, 48f),
                ),
            )
            drawPath(SvgPaths.drizzleCloud, Color.White, style = Stroke(width = 1.0f))
            val dropColor = if (onDark) Color(0xFF8ED1FC) else Color(0xFF5BA8FF)
            listOf(29f, 41f, 53f).forEach { x ->
                drawLine(
                    color = dropColor.copy(alpha = 0.90f),
                    start = Offset(x, 54f),
                    end = Offset(x - 3f, 62f),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round,
                )
            }
        }

        WeatherKind.RAIN -> {
            drawPath(
                path = SvgPaths.rainCloud,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFCFDDF0), Color(0xFF8BA5C7)),
                    start = Offset(16f, 16f),
                    end = Offset(62f, 48f),
                ),
            )
            drawPath(SvgPaths.rainCloud, Color.White, style = Stroke(width = 1.0f))
            val dropTop = if (onDark) Color(0xFF9AD4FF) else Color(0xFF6AB8FF)
            val dropBottom = if (onDark) Color(0xFF4E9FF5) else Color(0xFF1E73D8)
            drawTeardrop(SvgPaths.dropLeft, 52f, 64f, dropTop, dropBottom)
            drawTeardrop(SvgPaths.dropMid, 54f, 66f, dropTop, dropBottom)
            drawTeardrop(SvgPaths.dropRight, 52f, 64f, dropTop, dropBottom)
        }

        WeatherKind.HEAVY_RAIN -> {
            drawPath(
                path = SvgPaths.heavyCloud,
                brush = Brush.linearGradient(
                    colors = if (onDark) {
                        listOf(Color(0xFFB4C6DF), Color(0xFF6D87AC))
                    } else {
                        listOf(Color(0xFF8FA4C2), Color(0xFF4A6285))
                    },
                    start = Offset(16f, 16f),
                    end = Offset(62f, 48f),
                ),
            )
            if (onDark) {
                drawPath(SvgPaths.heavyCloud, Color.White.copy(alpha = 0.30f), style = Stroke(width = 1.0f))
            }
            val primaryRain = if (onDark) Color(0xFF6AB8FF) else Color(0xFF2B7DE9)
            val accentRain = if (onDark) Color(0xFFB8E1FF) else Color(0xFF6AB8FF)
            listOf(25f, 35f, 45f, 55f).forEach { x ->
                drawLine(
                    color = primaryRain,
                    start = Offset(x, 51f),
                    end = Offset(x - 5f, 63f),
                    strokeWidth = 2.6f,
                    cap = StrokeCap.Round,
                )
            }
            listOf(30f, 50f).forEach { x ->
                drawLine(
                    color = accentRain.copy(alpha = 0.85f),
                    start = Offset(x, 55f),
                    end = Offset(x - 3f, 62f),
                    strokeWidth = 2.0f,
                    cap = StrokeCap.Round,
                )
            }
        }

        WeatherKind.SNOW -> {
            drawPath(
                path = SvgPaths.heavyCloud,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFBBD6F4)),
                    start = Offset(16f, 16f),
                    end = Offset(62f, 48f),
                ),
            )
            drawPath(
                path = SvgPaths.heavyCloud,
                color = Color.White,
                style = Stroke(width = 1.2f),
            )
            val flakeColor = if (onDark) Color(0xFFEAF5FF) else Color(0xFF3F8EE8)
            drawSixPointSnowflake(29f, 58f, flakeColor)
            drawSixPointSnowflake(51f, 58f, flakeColor)
            drawCircle(
                color = if (onDark) Color.White else Color(0xFF5EA6F5),
                radius = 2.2f,
                center = Offset(40f, 61f),
            )
            drawCircle(
                color = if (onDark) Color(0xFFD9EEFF) else Color(0xFF84BEFA),
                radius = 1.5f,
                center = Offset(40f, 53f),
            )
        }

        WeatherKind.THUNDER -> {
            drawPath(
                path = SvgPaths.heavyCloud,
                brush = Brush.linearGradient(
                    colors = if (onDark) {
                        listOf(Color(0xFFA8BBD6), Color(0xFF586E91))
                    } else {
                        listOf(Color(0xFF6B7FA3), Color(0xFF354666))
                    },
                    start = Offset(16f, 16f),
                    end = Offset(62f, 48f),
                ),
            )
            if (onDark) {
                drawPath(SvgPaths.heavyCloud, Color.White.copy(alpha = 0.28f), style = Stroke(width = 1.0f))
            }
            drawPath(
                path = SvgPaths.lightningBolt,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFE57F), Color(0xFFFF9100)),
                    start = Offset(36f, 42f),
                    end = Offset(46f, 68f),
                ),
            )
            val stormRain = if (onDark) Color(0xFF8ED1FC) else Color(0xFF5BA8FF)
            drawLine(stormRain, Offset(25f, 51f), Offset(22f, 59f), strokeWidth = 2.2f, cap = StrokeCap.Round)
            drawLine(stormRain, Offset(55f, 51f), Offset(52f, 59f), strokeWidth = 2.2f, cap = StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawSunRays(color: Color) {
    val rays = listOf(
        Offset(40f, 10f) to Offset(40f, 15f),
        Offset(40f, 65f) to Offset(40f, 70f),
        Offset(10f, 40f) to Offset(15f, 40f),
        Offset(65f, 40f) to Offset(70f, 40f),
        Offset(18.8f, 18.8f) to Offset(22.3f, 22.3f),
        Offset(57.7f, 57.7f) to Offset(61.2f, 61.2f),
        Offset(61.2f, 18.8f) to Offset(57.7f, 22.3f),
        Offset(22.3f, 57.7f) to Offset(18.8f, 61.2f),
    )
    rays.forEach { (start, end) ->
        drawLine(color = color, start = start, end = end, strokeWidth = 2.5f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawTeardrop(path: Path, topY: Float, bottomY: Float, topColor: Color, bottomColor: Color) {
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(topColor, bottomColor),
            startY = topY,
            endY = bottomY,
        ),
    )
}

private fun DrawScope.drawSixPointSnowflake(cx: Float, cy: Float, color: Color) {
    drawLine(color, Offset(cx, cy - 5f), Offset(cx, cy + 5f), strokeWidth = 1.8f, cap = StrokeCap.Round)
    drawLine(color, Offset(cx - 4.3f, cy - 2.5f), Offset(cx + 4.3f, cy + 2.5f), strokeWidth = 1.8f, cap = StrokeCap.Round)
    drawLine(color, Offset(cx + 4.3f, cy - 2.5f), Offset(cx - 4.3f, cy + 2.5f), strokeWidth = 1.8f, cap = StrokeCap.Round)
}

private object SvgPaths {
    private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()

    val clearNightMoon: Path = parse(
        "M46.5 18.5C35.2 19.6 26.5 29.1 26.5 40.7C26.5 53.0 36.5 63.0 48.8 63.0C54.3 63.0 59.3 61.0 63.2 57.7C53.2 57.2 45.2 49.0 45.2 38.9C45.2 30.8 50.3 23.9 57.5 21.1C54.2 19.4 50.5 18.5 46.5 18.5Z",
    )
    val starBig: Path = parse("M20 23L21.4 26.6L25 28L21.4 29.4L20 33L18.6 29.4L15 28L18.6 26.6L20 23Z")
    val starSmall: Path = parse("M60 22L61 24.5L63.5 25.5L61 26.5L60 29L59 26.5L56.5 25.5L59 24.5L60 22Z")

    val partlyCloud: Path = parse(
        "M24 58H57C63.1 58 68 53.1 68 47C68 41.3 63.7 36.6 58.1 36.1C56.2 29.7 50.3 25 43.3 25C34.8 25 27.9 31.8 27.9 40.2C27.9 40.5 27.9 40.8 27.9 41.1C22.4 42.1 18.2 46.9 18.2 52.7C18.2 55.6 20.8 58 24 58Z",
    )
    val partlyNightMoon: Path = parse(
        "M32.5 16C25.1 16.7 19.3 23 19.3 30.6C19.3 38.7 25.9 45.3 34 45.3C37.6 45.3 40.9 44 43.5 41.8C36.9 41.5 31.6 36.1 31.6 29.4C31.6 24.1 35 19.5 39.7 17.7C37.5 16.6 35.1 16 32.5 16Z",
    )

    val cloudyBack: Path = parse(
        "M32 46H60C64.4 46 68 42.4 68 38C68 33.9 64.9 30.5 60.9 30.1C59.5 25.4 55.2 22 50 22C43.8 22 38.7 27 38.7 33.2C38.7 33.4 38.7 33.6 38.7 33.9C34.7 34.6 31.6 38.1 31.6 42.3C31.6 44.4 31.8 46 32 46Z",
    )
    val cloudyFront: Path = parse(
        "M20 58H53C59.1 58 64 53.1 64 47C64 41.3 59.7 36.6 54.1 36.1C52.2 29.7 46.3 25 39.3 25C30.8 25 23.9 31.8 23.9 40.2C23.9 40.5 23.9 40.8 23.9 41.1C18.4 42.1 14.2 46.9 14.2 52.7C14.2 55.6 16.8 58 20 58Z",
    )

    // 统一采用圆润左下收口的柔云路径，避免小尖角
    val fogCloud: Path = parse(
        "M26 46H57C61.9 46 66 41.9 66 37C66 32.4 62.5 28.6 58 28.1C56.4 22.9 51.6 19 45.9 19C39 19 33.4 24.5 33.4 31.3C33.4 31.5 33.4 31.8 33.4 32C28.9 32.8 25.5 36.7 25.5 41.4C25.5 44 23.4 46 26 46Z",
    )
    val drizzleCloud: Path = parse(
        "M26 48H57C62.5 48 67 43.5 67 38C67 32.8 63.1 28.6 58 28.1C56.2 22.3 50.8 18 44.5 18C36.8 18 30.5 24.2 30.5 31.8C30.5 32.1 30.5 32.3 30.5 32.6C25.5 33.5 21.7 37.9 21.7 43.1C21.7 45.8 23.6 48 26 48Z",
    )
    val rainCloud: Path = parse(
        "M26 47H57C62.5 47 67 42.5 67 37C67 31.8 63.1 27.6 58 27.1C56.2 21.3 50.8 17 44.5 17C36.8 17 30.5 23.2 30.5 30.8C30.5 31.1 30.5 31.3 30.5 31.6C25.5 32.5 21.7 36.9 21.7 42.1C21.7 44.8 23.6 47 26 47Z",
    )
    val heavyCloud: Path = parse(
        "M26 46H57C62.5 46 67 41.5 67 36C67 30.8 63.1 26.6 58 26.1C56.2 20.3 50.8 16 44.5 16C36.8 16 30.5 22.2 30.5 29.8C30.5 30.1 30.5 30.3 30.5 30.6C25.5 31.5 21.7 35.9 21.7 41.1C21.7 43.8 23.6 46 26 46Z",
    )

    val dropLeft: Path = parse("M29 52C29 52 25 57.5 25 60C25 62.2 26.8 64 29 64C31.2 64 33 62.2 33 60C33 57.5 29 52 29 52Z")
    val dropMid: Path = parse("M41 54C41 54 37 59.5 37 62C37 64.2 38.8 66 41 66C43.2 66 45 64.2 45 62C45 59.5 41 54 41 54Z")
    val dropRight: Path = parse("M53 52C53 52 49 57.5 49 60C49 62.2 50.8 64 53 64C55.2 64 57 62.2 57 60C57 57.5 53 52 53 52Z")

    val lightningBolt: Path = parse("M43 42L34 55H41L38 68L50 52H42L43 42Z")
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
        val angle = Math.toRadians(degrees ?: 0.0)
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
