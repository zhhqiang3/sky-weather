package com.hq.skyweather.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.AqiLevel
import com.hq.skyweather.data.WeatherData
import com.hq.skyweather.data.WeatherKind
import com.hq.skyweather.data.weatherLabel
import com.hq.skyweather.ui.WeatherUiState
import com.hq.skyweather.ui.WeatherViewModel
import com.hq.skyweather.ui.aqiText
import com.hq.skyweather.ui.components.AqiBadge
import com.hq.skyweather.ui.components.AqiScale
import com.hq.skyweather.ui.components.AqiValueBlock
import com.hq.skyweather.ui.components.CaptionText
import com.hq.skyweather.ui.components.DailyList
import com.hq.skyweather.ui.components.GlassPanel
import com.hq.skyweather.ui.components.HourlyStrip
import com.hq.skyweather.ui.components.InfoChip
import com.hq.skyweather.ui.components.MetricTile
import com.hq.skyweather.ui.components.PrecipitationBar
import com.hq.skyweather.ui.components.SectionHeader
import com.hq.skyweather.ui.components.SkyBackdrop
import com.hq.skyweather.ui.components.SkyCard
import com.hq.skyweather.ui.components.UvBadge
import com.hq.skyweather.ui.components.WeatherIcon
import com.hq.skyweather.ui.components.WindCompass
import com.hq.skyweather.ui.components.skyBackdropStyleOf
import com.hq.skyweather.ui.roundedText
import com.hq.skyweather.ui.temperatureText
import com.hq.skyweather.ui.timeText
import com.hq.skyweather.ui.theme.ChipBackground
import com.hq.skyweather.ui.theme.Muted
import com.hq.skyweather.ui.theme.Navy
import com.hq.skyweather.ui.theme.PageBackground
import com.hq.skyweather.ui.theme.SkyBlue
import com.hq.skyweather.ui.theme.Track
import com.hq.skyweather.data.windDirectionLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    state: WeatherUiState,
    viewModel: WeatherViewModel,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val weather = state.weather
    val air = state.air

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = viewModel::refresh,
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
            TopBar(
                cityLine = state.city.displayName,
                subtitle = when {
                    state.locating -> "正在定位…"
                    state.syncing -> "正在更新最新数据…"
                    state.usingDeviceLocation -> "已按当前位置更新"
                    state.isManualCity -> "已选城市"
                    state.locationDenied -> "未开启定位 · 显示默认城市"
                    else -> "定位不可用 · 显示默认城市"
                },
                refreshing = state.refreshing || state.syncing,
                onLocate = { onOpenSearch() },
                onRefresh = viewModel::refresh,
            )

            Spacer(Modifier.height(10.dp))

            if (weather != null) {
                HeroCard(weather = weather, isDay = weather.current.isDay)
                Spacer(Modifier.height(14.dp))
            } else if (state.loading) {
                HeroSkeleton()
                Spacer(Modifier.height(14.dp))
            }

            if (state.error != null) {
                ErrorCard(message = state.error, onRetry = viewModel::refresh)
                Spacer(Modifier.height(14.dp))
            }

            AirQualityCard(air = air, airLevel = AqiLevel.of(air?.aqi))
            Spacer(Modifier.height(14.dp))

            if (weather != null && weather.hourly.isNotEmpty()) {
                SkyCard(Modifier.fillMaxWidth()) {
                    Column {
                        SectionHeader(
                            title = "24 小时预报",
                            trailing = { CaptionText("降水概率") },
                        )
                        Spacer(Modifier.height(14.dp))
                        HourlyStrip(
                            hours = weather.hourly,
                            isDay = weather.current.isDay,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            if (weather != null) {
                MetricsCard(weather)
                Spacer(Modifier.height(14.dp))
            }

            if (weather != null && weather.daily.isNotEmpty()) {
                SkyCard(Modifier.fillMaxWidth()) {
                    Column {
                        SectionHeader(
                            title = "7 日预报",
                            trailing = { CaptionText("温度区间") },
                        )
                        Spacer(Modifier.height(8.dp))
                        DailyList(weather.daily)
                        Spacer(Modifier.height(4.dp))
                        UvBadge(weather.daily.firstOrNull()?.uvIndex)
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            FooterNote(weather = weather, air = air)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun TopBar(
    cityLine: String,
    subtitle: String,
    refreshing: Boolean,
    onLocate: () -> Unit,
    onRefresh: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .background(Color(0xFFE7F0FD), MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            LocationPin(color = SkyBlue)
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = cityLine,
                style = MaterialTheme.typography.headlineMedium,
                color = Navy,
                maxLines = 1,
            )
            Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = Muted)
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onLocate) {
            Icon(Icons.Filled.Search, contentDescription = "搜索城市", tint = Navy.copy(alpha = 0.8f))
        }
        IconButton(onClick = onRefresh) {
            if (refreshing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = SkyBlue,
                )
            } else {
                Icon(Icons.Filled.Refresh, contentDescription = "刷新", tint = Navy.copy(alpha = 0.8f))
            }
        }
    }
}

@Composable
private fun LocationPin(color: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(18.dp)) {
        val path = androidx.compose.ui.graphics.Path().apply {
            val w = size.width
            val h = size.height
            moveTo(w * 0.5f, h * 0.98f)
            cubicTo(w * 0.2f, h * 0.58f, w * 0.08f, h * 0.44f, w * 0.08f, h * 0.32f)
            cubicTo(w * 0.08f, h * 0.12f, w * 0.27f, 0f, w * 0.5f, 0f)
            cubicTo(w * 0.73f, 0f, w * 0.92f, h * 0.12f, w * 0.92f, h * 0.32f)
            cubicTo(w * 0.92f, h * 0.44f, w * 0.8f, h * 0.58f, w * 0.5f, h * 0.98f)
            close()
        }
        drawPath(path, color)
        drawCircle(Color.White, radius = size.width * 0.14f, center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.32f))
    }
}

@Composable
private fun HeroCard(weather: WeatherData, isDay: Boolean) {
    val current = weather.current
    val kind = WeatherKind.of(current.weatherCode, isDay)
    val darkInk = skyBackdropStyleOf(kind).useDarkContent
    val primaryInk = if (darkInk) Navy else Color.White
    val secondaryInk = if (darkInk) Navy.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.86f)
    val subtleInk = if (darkInk) Navy.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.78f)
    val badgeInk = if (darkInk) Navy.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.92f)

    Box(
        Modifier
            .fillMaxWidth()
            .height(268.dp),
    ) {
        SkyBackdrop(kind = kind, modifier = Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize().padding(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassPanel(darkContent = darkInk) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .background(
                                    if (darkInk) SkyBlue else Color(0xFF9BE7A8),
                                    MaterialTheme.shapes.small,
                                ),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "更新于 ${current.updatedAt.timeText()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = badgeInk,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "晴空天气",
                    style = MaterialTheme.typography.labelMedium,
                    color = subtleInk,
                )
            }

            Spacer(Modifier.weight(1f))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = current.temperature.temperatureText().removeSuffix("°"),
                            style = MaterialTheme.typography.displayLarge,
                            color = primaryInk,
                        )
                        Text(
                            text = "°",
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Thin,
                            color = primaryInk.copy(alpha = 0.9f),
                            modifier = Modifier.padding(top = 14.dp),
                        )
                    }
                    Text(
                        text = weatherLabel(current.weatherCode),
                        style = MaterialTheme.typography.headlineLarge,
                        color = primaryInk,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = buildString {
                            append("体感 ${current.apparentTemperature.temperatureText()}")
                            val today = weather.daily.firstOrNull()
                            if (today != null) {
                                append(" · 最高 ${today.maxTemperature.temperatureText()}")
                                append(" 最低 ${today.minTemperature.temperatureText()}")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryInk,
                    )
                }

                WeatherIcon(
                    kind = kind,
                    modifier = Modifier.size(112.dp),
                    onDark = !darkInk,
                )
            }
        }
    }
}

@Composable
private fun HeroSkeleton() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(268.dp)
            .background(Track, MaterialTheme.shapes.extraLarge),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = SkyBlue, strokeWidth = 2.5.dp)
            Spacer(Modifier.height(12.dp))
            CaptionText("正在获取天气数据")
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    SkyCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("加载失败", style = MaterialTheme.typography.titleLarge, color = Navy)
                Spacer(Modifier.height(4.dp))
                CaptionText(message)
            }
            InfoChip(
                text = "重试",
                background = ChipBackground,
                contentColor = SkyBlue,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clickable(onClick = onRetry),
            )
        }
    }
}

@Composable
private fun AirQualityCard(air: AirData?, airLevel: AqiLevel) {
    SkyCard(Modifier.fillMaxWidth()) {
        Column {
            SectionHeader(
                title = "空气质量",
                trailing = { if (air?.aqi != null) AqiBadge(aqi = air.aqi) },
            )
            Spacer(Modifier.height(10.dp))
            if (air?.aqi == null) {
                SkeletonBlock(height = 46.dp)
                Spacer(Modifier.height(14.dp))
                SkeletonBlock(height = 12.dp)
                Spacer(Modifier.height(16.dp))
            } else {
                AqiValueBlock(aqi = air.aqi)
                Spacer(Modifier.height(14.dp))
                AqiScale(aqi = air.aqi)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoChip(text = "PM2.5 ${air.pm25.roundedText()}")
                    InfoChip(text = "PM10 ${air.pm10.roundedText()}")
                    InfoChip(text = "O₃ ${air.ozone.roundedText()}")
                }
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Track),
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MaskGlyph(color = airLevel.color)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = airLevel.advice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Navy.copy(alpha = 0.78f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SkeletonBlock(height: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .background(Track, MaterialTheme.shapes.medium),
    )
}

@Composable
private fun MaskGlyph(color: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, h * 0.42f)
            quadraticTo(w * 0.5f, h * 0.22f, w, h * 0.42f)
            lineTo(w * 0.94f, h * 0.78f)
            quadraticTo(w * 0.5f, h * 1.02f, w * 0.06f, h * 0.78f)
            close()
        }
        drawPath(path, color.copy(alpha = 0.75f))
        val lineColor = Color.White
        drawLine(lineColor, androidx.compose.ui.geometry.Offset(w * 0.18f, h * 0.46f), androidx.compose.ui.geometry.Offset(w * 0.82f, h * 0.46f), strokeWidth = w * 0.07f)
        drawLine(lineColor, androidx.compose.ui.geometry.Offset(w * 0.24f, h * 0.65f), androidx.compose.ui.geometry.Offset(w * 0.76f, h * 0.65f), strokeWidth = w * 0.05f)
    }
}

@Composable
private fun MetricsCard(weather: WeatherData) {
    val current = weather.current
    val today = weather.daily.firstOrNull()
    SkyCard(Modifier.fillMaxWidth()) {
        Column {
            SectionHeader(title = "当前详情")
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "湿度",
                    value = current.humidity.roundedText("%"),
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "风速",
                    value = "${current.windSpeed.roundedText()} km/h",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "气压",
                    value = "${current.pressure.roundedText()} hPa",
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "能见度",
                    value = current.visibility?.let { "${(it / 1000).roundedText()} km" } ?: "—",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                WindCompass(degrees = current.windDirection, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "${windDirectionLabel(current.windDirection)} ${current.windSpeed.roundedText()} km/h",
                        style = MaterialTheme.typography.titleMedium,
                        color = Navy,
                    )
                    CaptionText(
                        "日出 ${today?.sunrise?.takeLast(5) ?: "—"} · 日落 ${today?.sunset?.takeLast(5) ?: "—"}",
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
        }
    }
}

@Composable
private fun FooterNote(weather: WeatherData?, air: AirData?) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CaptionText("数据来源 Open-Meteo · 免费开放气象 API")
        Spacer(Modifier.height(2.dp))
        if (weather != null) {
            CaptionText("时区 ${weather.timezone ?: "自动"} · AQI 采用美国标准")
        }
    }
}