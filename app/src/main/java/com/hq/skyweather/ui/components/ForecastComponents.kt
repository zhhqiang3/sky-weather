package com.hq.skyweather.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hq.skyweather.data.DailyPoint
import com.hq.skyweather.data.HourlyPoint
import com.hq.skyweather.data.WeatherKind
import com.hq.skyweather.data.weatherLabel
import com.hq.skyweather.ui.hourText
import com.hq.skyweather.ui.shortDateText
import com.hq.skyweather.ui.temperatureText
import com.hq.skyweather.ui.weekdayText
import com.hq.skyweather.ui.theme.ChipBackground
import com.hq.skyweather.ui.theme.CloudBlue
import com.hq.skyweather.ui.theme.Divider
import com.hq.skyweather.ui.theme.Muted
import com.hq.skyweather.ui.theme.Navy
import com.hq.skyweather.ui.theme.SkyBlue
import com.hq.skyweather.ui.theme.Track
import com.hq.skyweather.ui.theme.WarmOrange

@Composable
fun HourlyStrip(
    hours: List<HourlyPoint>,
    isDay: Boolean,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(horizontal = 0.dp),
    ) {
        itemsIndexed(hours, key = { index, _ -> index }) { index, point ->
            val current = index == 0
            HourlyColumn(
                label = if (current) "现在" else point.time.hourText() + ":00",
                temperature = point.temperature,
                weatherCode = point.weatherCode,
                probability = point.precipitationProbability,
                isDay = isDay,
                highlight = current,
            )
        }
    }
}

@Composable
private fun HourlyColumn(
    label: String,
    temperature: Double?,
    weatherCode: Int?,
    probability: Int?,
    isDay: Boolean,
    highlight: Boolean,
) {
    val pillColor = if (highlight) ChipBackground else Color.Transparent
    Column(
        modifier = Modifier
            .width(62.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(pillColor)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlight) Navy else Muted,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Medium,
        )
        Spacer(Modifier.height(10.dp))
        WeatherIcon(
            kind = WeatherKind.of(weatherCode, isDay),
            modifier = Modifier.size(26.dp),
            cloudColor = if (isDay) CloudBlue else CloudBlue.copy(alpha = 0.8f),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = temperature.temperatureText(),
            style = MaterialTheme.typography.titleMedium,
            color = Navy,
        )
        Spacer(Modifier.height(10.dp))
        PrecipitationBar(probability = probability, modifier = Modifier.width(6.dp).height(38.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${probability ?: 0}%",
            style = MaterialTheme.typography.labelSmall,
            color = Muted,
        )
    }
}

@Composable
fun PrecipitationBar(probability: Int?, modifier: Modifier = Modifier) {
    val fraction by animateFloatAsState(
        targetValue = ((probability ?: 0) / 100f).coerceIn(0f, 1f),
        label = "precipBar",
    )
    Canvas(modifier) {
        val corner = CornerRadius(size.width / 2f, size.width / 2f)
        drawRoundRect(
            color = Track,
            topLeft = Offset.Zero,
            size = Size(size.width, size.height),
            cornerRadius = corner,
        )
        val filled = size.height * fraction
        if (filled > 0f) {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(SkyBlue.copy(alpha = 0.55f), SkyBlue),
                    startY = size.height - filled,
                    endY = size.height,
                ),
                topLeft = Offset(0f, size.height - filled),
                size = Size(size.width, filled),
                cornerRadius = corner,
            )
        }
    }
}

@Composable
fun DailyList(
    days: List<DailyPoint>,
    modifier: Modifier = Modifier,
) {
    val globalMin = days.mapNotNull { it.minTemperature }.minOrNull() ?: -10.0
    val globalMax = days.mapNotNull { it.maxTemperature }.maxOrNull() ?: 40.0

    Column(modifier = modifier) {
        days.forEachIndexed { index, day ->
            DailyRow(day = day, globalMin = globalMin, globalMax = globalMax)
            if (index != days.lastIndex) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .padding(horizontal = 2.dp)
                        .background(Divider),
                )
            }
        }
    }
}

@Composable
private fun DailyRow(day: DailyPoint, globalMin: Double, globalMax: Double) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(52.dp)) {
            Text(
                text = day.date.weekdayText(),
                style = MaterialTheme.typography.titleMedium,
                color = Navy,
            )
            Text(
                text = day.date.shortDateText(),
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
            )
        }

        Row(
            Modifier.width(96.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WeatherIcon(
                kind = WeatherKind.of(day.weatherCode, isDay = true),
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = weatherLabel(day.weatherCode),
                style = MaterialTheme.typography.bodyMedium,
                color = Navy.copy(alpha = 0.85f),
                maxLines = 1,
            )
        }

        Text(
            text = day.minTemperature.temperatureText(),
            style = MaterialTheme.typography.titleMedium,
            color = Muted,
            modifier = Modifier.width(36.dp),
        )

        TemperatureRangeBar(
            min = day.minTemperature,
            max = day.maxTemperature,
            globalMin = globalMin,
            globalMax = globalMax,
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .padding(horizontal = 4.dp),
        )

        Text(
            text = day.maxTemperature.temperatureText(),
            style = MaterialTheme.typography.titleMedium,
            color = Navy,
            modifier = Modifier.width(36.dp),
        )
    }
}

@Composable
fun TemperatureRangeBar(
    min: Double?,
    max: Double?,
    globalMin: Double,
    globalMax: Double,
    modifier: Modifier = Modifier,
) {
    val span = (globalMax - globalMin).coerceAtLeast(1.0)
    val startFraction = (((min ?: globalMin) - globalMin) / span).toFloat().coerceIn(0f, 1f)
    val endFraction = (((max ?: globalMax) - globalMin) / span).toFloat().coerceIn(0f, 1f)

    Canvas(modifier) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = Track,
            topLeft = Offset.Zero,
            size = Size(size.width, size.height),
            cornerRadius = radius,
        )
        val left = size.width * startFraction
        val right = size.width * endFraction
        if (right > left) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0xFF9FC4EA), Color(0xFFFFC27A)),
                    startX = left,
                    endX = right,
                ),
                topLeft = Offset(left, 0f),
                size = Size(right - left, size.height),
                cornerRadius = radius,
            )
        }
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = SkyBlue,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFFF7FAFF),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = Muted)
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = Navy,
            )
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .width(18.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accent),
            )
        }
    }
}

@Composable
fun UvBadge(uv: Double?, modifier: Modifier = Modifier) {
    val value = uv ?: 0.0
    val (label, color) = when {
        value < 3 -> "低" to Color(0xFF35B26B)
        value < 6 -> "中等" to Color(0xFFF4C646)
        value < 8 -> "高" to WarmOrange
        value < 11 -> "很高" to Color(0xFFE0563F)
        else -> "极高" to Color(0xFF9C4B94)
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(50))
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "紫外线 $label",
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontSize = 11.sp,
        )
    }
}