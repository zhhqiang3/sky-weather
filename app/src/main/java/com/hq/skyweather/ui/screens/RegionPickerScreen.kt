package com.hq.skyweather.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hq.skyweather.data.City
import com.hq.skyweather.data.Region
import com.hq.skyweather.data.RegionDirectory
import com.hq.skyweather.data.RegionLevel
import com.hq.skyweather.ui.WeatherUiState
import com.hq.skyweather.ui.WeatherViewModel
import com.hq.skyweather.ui.components.CaptionText
import com.hq.skyweather.ui.theme.ChipBackground
import com.hq.skyweather.ui.theme.Divider
import com.hq.skyweather.ui.theme.Muted
import com.hq.skyweather.ui.theme.Navy
import com.hq.skyweather.ui.theme.PageBackground
import com.hq.skyweather.ui.theme.SkyBlue

private val levelFilters = listOf(
    null to "全部",
    RegionLevel.CITY to "地级市",
    RegionLevel.COUNTY to "区 / 县",
    RegionLevel.TOWN to "街道 / 镇",
    RegionLevel.PROVINCE to "省级",
)

@Composable
fun RegionPickerScreen(
    state: WeatherUiState,
    viewModel: WeatherViewModel,
    onSelectCity: (City) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val allRegions = state.regions

    LaunchedEffect(Unit) { viewModel.ensureRegions(context) }

    val results = remember(allRegions, state.regionQuery, state.regionLevel, state.regionProvince) {
        RegionDirectory.search(allRegions, state.regionQuery, state.regionLevel, state.regionProvince)
    }
    val hot = remember(allRegions) { RegionDirectory.hotCities(allRegions) }
    val provinces = remember(allRegions) { RegionDirectory.provinces(allRegions) }
    val showHot = state.regionQuery.isBlank() && state.regionLevel == null &&
        state.regionProvince == null && hot.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PageBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Navy)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                "选择地区",
                style = MaterialTheme.typography.headlineMedium,
                color = Navy,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onBack) {
                Text("取消", style = MaterialTheme.typography.labelLarge, color = SkyBlue)
            }
        }

        Spacer(Modifier.height(6.dp))

        OutlinedTextField(
            value = state.regionQuery,
            onValueChange = viewModel::onRegionQueryChanged,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("搜索城市、区县，如：深圳 / 南山区", color = Muted) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = SkyBlue) },
            trailingIcon = {
                if (state.regionQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onRegionQueryChanged("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = "清空", tint = Muted)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedBorderColor = SkyBlue,
                unfocusedBorderColor = SkyBlue.copy(alpha = 0.35f),
                cursorColor = SkyBlue,
            ),
        )

        Spacer(Modifier.height(12.dp))

        // 行政级别筛选
        Row(verticalAlignment = Alignment.CenterVertically) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(end = 4.dp),
            ) {
                items(levelFilters.size) { index ->
                    val (level, label) = levelFilters[index]
                    PickerChip(
                        label = label,
                        selected = state.regionLevel == level,
                        onClick = { viewModel.onRegionLevelChanged(level) },
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Text("${results.size} 个", style = MaterialTheme.typography.labelSmall, color = Muted, maxLines = 1)
        }

        Spacer(Modifier.height(8.dp))

        // 省份筛选
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 4.dp),
        ) {
            item {
                PickerChip(
                    label = "全省份",
                    selected = state.regionProvince == null,
                    onClick = { viewModel.onRegionProvinceChanged(null) },
                    compact = true,
                )
            }
            items(provinces) { province ->
                PickerChip(
                    label = province.removeSuffix("省").removeSuffix("市")
                        .removeSuffix("自治区")
                        .removeSuffix("特别行政区"),
                    selected = state.regionProvince == province,
                    onClick = {
                        viewModel.onRegionProvinceChanged(if (state.regionProvince == province) null else province)
                    },
                    compact = true,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (showHot) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("热门", style = MaterialTheme.typography.labelMedium, color = Muted)
                Spacer(Modifier.width(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 4.dp),
                ) {
                    items(hot, key = { "${it.name}-${it.latitude}" }) { region ->
                        PickerChip(
                            label = region.name.removeSuffix("市").removeSuffix("特别行政区"),
                            selected = false,
                            compact = true,
                            onClick = { onSelectCity(region.toCity()) },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (!state.regionsLoaded) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) { CaptionText("正在载入地区数据…") }
        } else {
            // 卡片填满剩余高度，内部用 LazyColumn 懒加载，避免一次渲染 3400+ 行
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.White)
                    .border(1.dp, Divider, RoundedCornerShape(28.dp)),
            ) {
                if (results.isEmpty()) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text("没有匹配的地区", style = MaterialTheme.typography.titleMedium, color = Navy)
                        Spacer(Modifier.height(4.dp))
                        CaptionText("换个关键词，或调整上方的筛选条件")
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        items(results, key = { "${it.province}-${it.city}-${it.name}-${it.latitude}-${it.longitude}" }) { region ->
                            RegionRow(
                                region = region,
                                query = state.regionQuery,
                                onClick = { onSelectCity(region.toCity()) },
                            )
                            Box(
                                Modifier
                                    .padding(start = 60.dp)
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(Divider),
                            )
                        }
                    }
                }
            }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            CaptionText(
                buildString {
                    when {
                        state.regionProvince != null -> append("${state.regionProvince} · ${results.size} 个地区")
                        else -> append("点击地区即可切换天气 · 共 ${results.size} 个地区")
                    }
                },
            )
        }
    }
}

@Composable
private fun PickerChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(100.dp),
        color = if (selected) ChipBackground else Color.White,
        border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, Divider),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            color = if (selected) SkyBlue else Navy.copy(alpha = 0.75f),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(
                horizontal = if (compact) 11.dp else 14.dp,
                vertical = if (compact) 5.dp else 7.dp,
            ),
        )
    }
}

@Composable
private fun RegionRow(
    region: Region,
    query: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .background(ChipBackground, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            PinGlyph(color = SkyBlue)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = highlightMatch(region.name, query),
                    style = MaterialTheme.typography.titleMedium,
                    color = Navy,
                    maxLines = 1,
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier
                        .background(ChipBackground, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(region.level.label, fontSize = 10.sp, color = Muted)
                }
            }
            Spacer(Modifier.height(2.dp))
            CaptionText(
                buildString {
                    val place = region.locationLabel
                    if (place.isNotEmpty()) {
                        append(place)
                        append("  ·  ")
                    }
                    append(region.coordinateText)
                },
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Muted.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp),
        )
    }
}

private fun highlightMatch(name: String, query: String): AnnotatedString {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return AnnotatedString(name)
    val start = name.indexOf(trimmed, ignoreCase = true)
    if (start < 0) return AnnotatedString(name)
    return buildAnnotatedString {
        append(name.substring(0, start))
        withStyle(SpanStyle(color = SkyBlue, fontWeight = FontWeight.Bold)) {
            append(name.substring(start, start + trimmed.length))
        }
        append(name.substring(start + trimmed.length))
    }
}

@Composable
private fun PinGlyph(color: Color) {
    Canvas(Modifier.size(17.dp)) {
        val w = size.width
        val h = size.height
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.5f, h * 0.98f)
            cubicTo(w * 0.2f, h * 0.58f, w * 0.08f, h * 0.44f, w * 0.08f, h * 0.32f)
            cubicTo(w * 0.08f, h * 0.12f, w * 0.27f, 0f, w * 0.5f, 0f)
            cubicTo(w * 0.73f, 0f, w * 0.92f, h * 0.12f, w * 0.92f, h * 0.32f)
            cubicTo(w * 0.92f, h * 0.44f, w * 0.8f, h * 0.58f, w * 0.5f, h * 0.98f)
            close()
        }
        drawPath(path, color)
        drawCircle(Color.White, radius = w * 0.14f, center = Offset(w * 0.5f, h * 0.32f))
    }
}