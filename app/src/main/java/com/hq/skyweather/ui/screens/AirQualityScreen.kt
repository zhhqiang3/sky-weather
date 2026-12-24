package com.hq.skyweather.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.AqiLevel
import com.hq.skyweather.data.CityClock
import com.hq.skyweather.data.HourlyAqi
import com.hq.skyweather.ui.CityPage
import com.hq.skyweather.ui.aqiStandardText
import com.hq.skyweather.ui.aqiText
import com.hq.skyweather.ui.components.AqiBadge
import com.hq.skyweather.ui.components.AqiScale
import com.hq.skyweather.ui.components.CaptionText
import com.hq.skyweather.ui.components.Dot
import com.hq.skyweather.ui.components.InfoChip
import com.hq.skyweather.ui.components.SectionHeader
import com.hq.skyweather.ui.components.SkyCard
import com.hq.skyweather.ui.fromNow
import com.hq.skyweather.ui.hourText
import com.hq.skyweather.ui.roundedText
import com.hq.skyweather.ui.theme.AqiGood
import com.hq.skyweather.ui.theme.ChipBackground
import com.hq.skyweather.ui.theme.Divider
import com.hq.skyweather.ui.theme.Muted
import com.hq.skyweather.ui.theme.Navy
import com.hq.skyweather.ui.theme.PageBackground
import com.hq.skyweather.ui.theme.SkyBlue
import com.hq.skyweather.ui.theme.Track
import com.hq.skyweather.ui.theme.tint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AirQualityScreen(
    page: CityPage,
    onRefresh: () -> Unit,
    isRefreshing: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val air = page.air
    val level = AqiLevel.of(air?.aqi)
    val hourlyFromNow = remember(air) {
        // 用城市时区推算「现在」，设备时区与城市不一致时不会切错时间段
        air?.hourly.orEmpty().fromNow(CityClock.now(air?.utcOffsetSeconds ?: 0))
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .background(PageBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("空气质量", style = MaterialTheme.typography.headlineMedium, color = Navy)
                    CaptionText("${page.city.displayName} · ${air.aqiStandardText()}")
                }
                AqiBadge(aqi = air?.aqi)
            }
            Spacer(Modifier.height(16.dp))

            if (page.airError != null && air?.aqi == null) {
                SkyCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("空气质量数据暂不可用", style = MaterialTheme.typography.titleLarge, color = Navy)
                            Spacer(Modifier.height(4.dp))
                            CaptionText(page.airError)
                        }
                        InfoChip(
                            text = "重试",
                            background = ChipBackground,
                            contentColor = SkyBlue,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .clickable(onClick = onRefresh),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            SkyCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = air?.aqi?.toString() ?: "—",
                            fontSize = 64.sp,
                            fontWeight = FontWeight.Light,
                            color = Navy,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.padding(bottom = 10.dp)) {
                            Text(level.label, style = MaterialTheme.typography.titleLarge, color = level.tint())
                            CaptionText("AQI 指数")
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    AqiScale(aqi = air?.aqi)
                    Spacer(Modifier.height(16.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(level.tint().copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                    ) {
                        Column {
                            Text(
                                "健康建议",
                                style = MaterialTheme.typography.labelMedium,
                                color = level.tint(),
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = level.advice,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Navy.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            SkyCard(Modifier.fillMaxWidth()) {
                Column {
                    SectionHeader(title = "污染物浓度", trailing = { CaptionText("μg/m³") })
                    Spacer(Modifier.height(12.dp))
                    PollutantRow("PM2.5", air?.pm25, limit = 35.0)
                    PollutantRow("PM10", air?.pm10, limit = 50.0)
                    PollutantRow("臭氧 O₃", air?.ozone, limit = 100.0)
                    PollutantRow("二氧化氮 NO₂", air?.nitrogenDioxide, limit = 40.0)
                    PollutantRow("二氧化硫 SO₂", air?.sulphurDioxide, limit = 50.0)
                    PollutantRow("一氧化碳 CO", air?.carbonMonoxide, limit = 4000.0, unit = "μg/m³")
                }
            }

            Spacer(Modifier.height(14.dp))

            if (air != null && air.hourly.isNotEmpty()) {
                val upcoming = hourlyFromNow.take(24)
                SkyCard(Modifier.fillMaxWidth()) {
                    Column {
                        SectionHeader(title = "AQI 变化", trailing = { CaptionText("未来 24 小时") })
                        Spacer(Modifier.height(14.dp))
                        AqiTrendChart(upcoming)
                        Spacer(Modifier.height(12.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(upcoming) { index, point ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (index == 0) "现在" else point.time.hourText() + ":00",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (index == 0) Navy else Muted,
                                        fontWeight = if (index == 0) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = point.aqi.aqiText(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AqiLevel.of(point.aqi).tint(),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            AqiLegendCard()
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PollutantRow(label: String, value: Double?, limit: Double, unit: String = "") {
    // 浓度条以 2 倍限值为满格，避免「良」的数值看起来像已超标
    val fraction = ((value ?: 0.0) / (limit * 2)).toFloat().coerceIn(0f, 1f)
    val overLimit = (value ?: 0.0) > limit
    val overColor = AqiLevel.MEDIUM.tint()
    // Canvas 的绘制 lambda 不是 Composable 上下文，颜色要先取出来
    val trackColor = Track
    Column(Modifier.padding(vertical = 7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Navy.copy(alpha = 0.85f))
            Spacer(Modifier.weight(1f))
            Text(
                text = value?.let { "${it.roundedText()} $unit".trim() } ?: "—",
                style = MaterialTheme.typography.titleMedium,
                color = if (overLimit) overColor else Navy,
            )
        }
        Spacer(Modifier.height(5.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(6.dp),
        ) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(trackColor, Offset.Zero, Size(size.width, size.height), radius)
            if (fraction > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color(0xFF6ECF93),
                            Color(0xFFF4C646),
                            Color(0xFFE0563F),
                        ),
                        endX = size.width * 1.4f,
                    ),
                    topLeft = Offset.Zero,
                    size = Size(size.width * fraction, size.height),
                    cornerRadius = radius,
                )
            }
        }
    }
}

@Composable
private fun AqiTrendChart(points: List<HourlyAqi>) {
    val data = points.take(24)
    val maxAqi = (data.mapNotNull { it.aqi }.maxOrNull() ?: 100).coerceAtLeast(100)
    val divider = Divider
    val accent = SkyBlue
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(120.dp),
    ) {
        val w = size.width
        val h = size.height
        val step = if (data.size > 1) w / (data.size - 1) else w

        // 背景阈值参考线
        listOf(50, 100, 150, 200, 300).forEach { threshold ->
            if (threshold < maxAqi) {
                val y = h - (threshold / maxAqi.toFloat()) * h
                drawLine(color = divider, start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1f)
            }
        }

        val linePath = Path()
        val fillPath = Path()
        var started = false
        var firstX = 0f
        var lastX = 0f
        data.forEachIndexed { index, point ->
            val value = point.aqi ?: return@forEachIndexed
            val x = step * index
            val y = h - (value / maxAqi.toFloat()) * h
            if (!started) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, y)
                firstX = x
                started = true
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            lastX = x
        }
        if (started) {
            fillPath.lineTo(lastX, h)
            fillPath.lineTo(firstX, h)
            fillPath.close()
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                    startY = 0f,
                    endY = h,
                ),
            )
            drawPath(
                path = linePath,
                brush = Brush.horizontalGradient(listOf(AqiGood, accent)),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f),
            )
        }
    }
}

@Composable
private fun AqiLegendCard() {
    val levels = listOf(
        AqiLevel.GOOD to "0–50",
        AqiLevel.MODERATE to "51–100",
        AqiLevel.LIGHT to "101–150",
        AqiLevel.MEDIUM to "151–200",
        AqiLevel.HEAVY to "201–300",
        AqiLevel.SEVERE to "300+",
    )
    SkyCard(Modifier.fillMaxWidth()) {
        Column {
            SectionHeader(title = "AQI 分级说明")
            Spacer(Modifier.height(10.dp))
            levels.forEach { (level, range) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Dot(color = level.tint(), size = 10)
                    Spacer(Modifier.width(10.dp))
                    Text(level.label, style = MaterialTheme.typography.titleMedium, color = Navy)
                    Spacer(Modifier.weight(1f))
                    CaptionText(range)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = level.shortAdvice,
                        style = MaterialTheme.typography.labelMedium,
                        color = Muted,
                    )
                }
            }
        }
    }
}