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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.AqiLevel
import com.hq.skyweather.data.CityClock
import com.hq.skyweather.data.ThemeMode
import com.hq.skyweather.data.WeatherData
import com.hq.skyweather.data.WeatherSource
import com.hq.skyweather.data.windDirectionLabel
import com.hq.skyweather.ui.CityPage
import com.hq.skyweather.ui.WeatherUiState
import com.hq.skyweather.ui.WeatherViewModel
import com.hq.skyweather.ui.ageText
import com.hq.skyweather.ui.aqiStandardText
import com.hq.skyweather.ui.components.AqiBadge
import com.hq.skyweather.ui.components.AqiScale
import com.hq.skyweather.ui.components.AqiValueBlock
import com.hq.skyweather.ui.components.CaptionText
import com.hq.skyweather.ui.components.DailyList
import com.hq.skyweather.ui.components.GlassPanel
import com.hq.skyweather.ui.components.HourlyStrip
import com.hq.skyweather.ui.components.InfoChip
import com.hq.skyweather.ui.components.MetricTile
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
import com.hq.skyweather.ui.theme.CardWhite
import com.hq.skyweather.ui.theme.ChipBackground
import com.hq.skyweather.ui.theme.Divider
import com.hq.skyweather.ui.theme.LocalSkyPalette
import com.hq.skyweather.ui.theme.Muted
import com.hq.skyweather.ui.theme.Navy
import com.hq.skyweather.ui.theme.PageBackground
import com.hq.skyweather.ui.theme.SkyBlue
import com.hq.skyweather.ui.theme.SkyBlueSoft
import com.hq.skyweather.ui.theme.Track
import com.hq.skyweather.ui.theme.tint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    state: WeatherUiState,
    page: CityPage,
    pageIndex: Int,
    viewModel: WeatherViewModel,
    darkTheme: Boolean,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val weather = page.weather
    val air = page.air
    val isActive = pageIndex == state.activeIndex

    PullToRefreshBox(
        isRefreshing = state.refreshing && isActive,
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
                cityLine = page.city.displayName,
                subtitle = pageSubtitle(page, state, isActive),
                locating = state.locating && isActive,
                refreshing = (page.syncing || (state.refreshing && isActive)),
                themeMode = state.themeMode,
                darkTheme = darkTheme,
                onSearch = onOpenSearch,
                onToggleTheme = viewModel::cycleThemeMode,
                onRefresh = viewModel::refresh,
            )

            if (state.pages.size > 1) {
                Spacer(Modifier.height(8.dp))
                PageDots(count = state.pages.size, active = state.activeIndex)
            }

            Spacer(Modifier.height(10.dp))

            if (weather != null) {
                HeroCard(weather = weather, isDay = weather.current.isDay, fromCache = page.fromCache, updatedAtMs = page.updatedAtMs)
                Spacer(Modifier.height(14.dp))
            } else if (page.loading) {
                HeroSkeleton()
                Spacer(Modifier.height(14.dp))
            }

            if (page.weatherError != null) {
                ErrorCard(
                    title = "天气数据加载失败",
                    message = page.weatherError,
                    onRetry = viewModel::refresh,
                )
                Spacer(Modifier.height(14.dp))
            }

            AirQualityCard(
                air = air,
                airLevel = AqiLevel.of(air?.aqi),
                error = page.airError,
                onRetry = viewModel::refresh,
            )
            Spacer(Modifier.height(14.dp))

            if (weather != null && weather.hourly.isNotEmpty()) {
                val today = weather.daily.firstOrNull()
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
                            sunrise = today?.sunrise,
                            sunset = today?.sunset,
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
                        DailyList(
                            days = weather.daily,
                            today = CityClock.today(weather.utcOffsetSeconds),
                        )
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

/** 顶栏副标题：优先表达「数据从哪来、什么时候的」 */
private fun pageSubtitle(page: CityPage, state: WeatherUiState, isActive: Boolean): String {
    if (isActive && state.locating) return "正在定位…"
    if (page.syncing) return "正在更新最新数据…"
    if (page.fromCache && page.weather != null) {
        return if (page.updatedAtMs > 0L) "离线缓存 · ${ageText(page.updatedAtMs)}更新" else "离线缓存数据"
    }
    return when {
        page.usingDeviceLocation -> "已按当前位置更新"
        page.isManualCity -> "已选城市"
        state.locationDenied -> "未开启定位 · 显示默认城市"
        else -> "定位不可用 · 显示默认城市"
    }
}

@Composable
private fun PageDots(count: Int, active: Int) {
    // 未选中点要「安静但看得见」：深色底用弱文字色提亮，浅色底也不能用近乎背景的 Track
    val idleDot = Muted.copy(alpha = if (LocalSkyPalette.current.isDark) 0.45f else 0.40f)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val selected = index == active
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .size(width = if (selected) 18.dp else 6.dp, height = 6.dp)
                    .clip(CircleShape)
                    .background(if (selected) SkyBlue else idleDot),
            )
        }
    }
}

@Composable
private fun TopBar(
    cityLine: String,
    subtitle: String,
    locating: Boolean,
    refreshing: Boolean,
    themeMode: ThemeMode,
    darkTheme: Boolean,
    onSearch: () -> Unit,
    onToggleTheme: () -> Unit,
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
                .background(SkyBlueSoft, MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            LocationPin(color = SkyBlue)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = cityLine,
                style = MaterialTheme.typography.headlineMedium,
                color = Navy,
                maxLines = 1,
            )
            Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = Muted)
        }
        IconButton(onClick = onSearch) {
            Icon(Icons.Filled.Search, contentDescription = "搜索城市", tint = Navy.copy(alpha = 0.8f))
        }
        IconButton(onClick = onToggleTheme) {
            ThemeGlyph(mode = themeMode, darkTheme = darkTheme, tint = Navy.copy(alpha = 0.8f))
        }
        IconButton(onClick = onRefresh) {
            if (locating || refreshing) {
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

/**
 * 主题按钮三态：
 * - 跟随系统：圆环 + 左半实心，表示「明暗各一半」；
 * - 浅色：太阳；
 * - 深色：月亮。
 */
@Composable
private fun ThemeGlyph(mode: ThemeMode, darkTheme: Boolean, tint: Color) {
    val resolved: ThemeMode = if (mode == ThemeMode.SYSTEM) {
        if (darkTheme) ThemeMode.DARK else ThemeMode.LIGHT
    } else {
        mode
    }
    // 绘制 lambda 不在 Composable 上下文，颜色先取出来
    val pageBg = PageBackground
    Canvas(Modifier.size(20.dp)) {
        val r = size.minDimension * 0.30f
        val center = Offset(size.width / 2f, size.height / 2f)
        val strokeWidth = size.minDimension * 0.075f

        when (mode) {
            ThemeMode.SYSTEM -> {
                drawCircle(tint.copy(alpha = 0.30f), radius = r, center = center)
                drawArc(
                    color = tint,
                    startAngle = 90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(center.x - r, center.y - r),
                    size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                )
                drawCircle(tint, radius = r, center = center, style = Stroke(width = strokeWidth))
            }
            ThemeMode.DARK, ThemeMode.LIGHT -> {
                if (resolved == ThemeMode.DARK) {
                    drawCircle(tint, radius = r * 1.05f, center = center)
                    drawCircle(
                        pageBg,
                        radius = r * 0.9f,
                        center = Offset(center.x + r * 0.62f, center.y - r * 0.45f),
                    )
                } else {
                    drawCircle(tint, radius = r * 0.72f, center = center)
                    repeat(8) { index ->
                        val angle = Math.toRadians(index * 45.0)
                        val start = Offset(
                            center.x + (r * 1.15f * kotlin.math.cos(angle)).toFloat(),
                            center.y + (r * 1.15f * kotlin.math.sin(angle)).toFloat(),
                        )
                        val end = Offset(
                            center.x + (r * 1.62f * kotlin.math.cos(angle)).toFloat(),
                            center.y + (r * 1.62f * kotlin.math.sin(angle)).toFloat(),
                        )
                        drawLine(tint, start, end, strokeWidth = strokeWidth)
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationPin(color: Color) {
    val holeColor = CardWhite
    Canvas(Modifier.size(18.dp)) {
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
        drawCircle(holeColor, radius = size.width * 0.14f, center = Offset(size.width * 0.5f, size.height * 0.32f))
    }
}

@Composable
private fun HeroCard(weather: WeatherData, isDay: Boolean, fromCache: Boolean, updatedAtMs: Long) {
    val current = weather.current
    val kind = current.sky.kind(isDay)
    val darkInk = skyBackdropStyleOf(kind).useDarkContent
    val primaryInk = if (darkInk) Navy else Color.White
    val secondaryInk = if (darkInk) Navy.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.94f)
    val subtleInk = if (darkInk) Navy.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.78f)
    val badgeInk = if (darkInk) Navy.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.92f)

    Box(
        Modifier
            .fillMaxWidth()
            .height(268.dp)
            .clip(RoundedCornerShape(28.dp)),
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
                            text = buildString {
                                append("更新于 ${current.updatedAt.timeText()}")
                                if (fromCache && updatedAtMs > 0L) append(" · 缓存")
                            },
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
                        text = current.conditionText,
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
private fun ErrorCard(title: String, message: String, onRetry: () -> Unit) {
    SkyCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Navy)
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
private fun AirQualityCard(
    air: AirData?,
    airLevel: AqiLevel,
    error: String?,
    onRetry: () -> Unit,
) {
    SkyCard(Modifier.fillMaxWidth()) {
        Column {
            SectionHeader(
                title = "空气质量",
                trailing = { if (air?.aqi != null) AqiBadge(aqi = air.aqi) },
            )
            Spacer(Modifier.height(10.dp))
            when {
                air?.aqi != null -> {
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
                            .background(Divider),
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MaskGlyph(color = airLevel.tint())
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = airLevel.advice,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Navy.copy(alpha = 0.78f),
                        )
                    }
                }
                error != null -> {
                    // 天气拿到了、空气没拿到：这里只报空气质量，不把整页说成「加载失败」
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            CaptionText("空气质量数据暂不可用")
                            Spacer(Modifier.height(2.dp))
                            CaptionText(error)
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
                else -> {
                    SkeletonBlock(height = 46.dp)
                    Spacer(Modifier.height(14.dp))
                    SkeletonBlock(height = 12.dp)
                    Spacer(Modifier.height(16.dp))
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
    Canvas(Modifier.size(18.dp)) {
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
        drawLine(lineColor, Offset(w * 0.18f, h * 0.46f), Offset(w * 0.82f, h * 0.46f), strokeWidth = w * 0.07f)
        drawLine(lineColor, Offset(w * 0.24f, h * 0.65f), Offset(w * 0.76f, h * 0.65f), strokeWidth = w * 0.05f)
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
                        "日出 ${today?.sunrise?.timeText() ?: "—"} · 日落 ${today?.sunset?.timeText() ?: "—"}",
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
        CaptionText(weatherSourceText(weather))
        // 和风天气要求原样展示 metadata.attributions 里的全部内容
        weather?.attributions.orEmpty().forEach { CaptionText(it) }
        if (air != null && air.source != weather?.source) {
            CaptionText(airSourceText(air))
        }
        Spacer(Modifier.height(2.dp))
        if (weather != null) {
            val standard = air?.aqiStandardText() ?: "国标 AQI 标准"
            CaptionText("时区 ${weather.timezone ?: "自动"} · $standard")
        }
    }
}

private fun weatherSourceText(weather: WeatherData?): String = when (weather?.source) {
    WeatherSource.QWEATHER -> "天气数据由 和风天气 QWeather 提供"
    WeatherSource.TENCENT -> "天气数据来自 腾讯天气 · 备用数据源"
    WeatherSource.OPEN_METEO, null -> "数据来源 Open-Meteo · 免费开放气象 API"
}

private fun airSourceText(air: AirData): String = when (air.source) {
    WeatherSource.QWEATHER -> "空气质量由 和风天气 提供"
    WeatherSource.TENCENT -> "空气质量来自 腾讯天气 · 备用数据源"
    WeatherSource.OPEN_METEO -> "空气质量来自 Open-Meteo · 美国标准，仅供参考"
}