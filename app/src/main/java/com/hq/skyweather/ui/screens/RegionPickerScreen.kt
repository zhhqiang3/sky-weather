package com.hq.skyweather.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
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
import com.hq.skyweather.data.SearchHistory
import com.hq.skyweather.ui.WeatherUiState
import com.hq.skyweather.ui.WeatherViewModel
import com.hq.skyweather.ui.components.CaptionText
import com.hq.skyweather.ui.theme.CardInset
import com.hq.skyweather.ui.theme.CardWhite
import com.hq.skyweather.ui.theme.ChipBackground
import com.hq.skyweather.ui.theme.Divider
import com.hq.skyweather.ui.theme.Muted
import com.hq.skyweather.ui.theme.Navy
import com.hq.skyweather.ui.theme.PageBackground
import com.hq.skyweather.ui.theme.SkyBlue
import com.hq.skyweather.ui.theme.SkyBlueSoft

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegionPickerScreen(
    state: WeatherUiState,
    viewModel: WeatherViewModel,
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val allRegions = state.regions

    LaunchedEffect(Unit) { viewModel.ensureRegions(context) }

    val results = remember(allRegions, state.regionQuery) {
        RegionDirectory.search(allRegions, state.regionQuery)
    }
    val showHistory = state.regionQuery.isBlank() && state.searchHistory.isNotEmpty()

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
            TextButton(onClick = {
                viewModel.locateAgain(context)
                onDone()
            }) {
                Icon(
                    Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = SkyBlue,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("当前定位", style = MaterialTheme.typography.labelLarge, color = SkyBlue)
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
                focusedContainerColor = CardInset,
                unfocusedContainerColor = CardInset,
                focusedBorderColor = SkyBlue,
                unfocusedBorderColor = SkyBlue.copy(alpha = 0.35f),
                cursorColor = SkyBlue,
            ),
        )

        Spacer(Modifier.height(12.dp))

        // 已添加的城市：横向滑动就是按这里的顺序切换
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = CardWhite,
            border = BorderStroke(1.dp, Divider),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("我的城市", style = MaterialTheme.typography.titleMedium, color = Navy)
                    Spacer(Modifier.width(6.dp))
                    CaptionText("共 ${state.pages.size} 个 · 左右滑动切换")
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.pages.forEach { page ->
                        MyCityChip(
                            city = page.city,
                            isActive = SearchHistory.sameCity(page.city, state.active.city),
                            usingDeviceLocation = page.usingDeviceLocation,
                            canRemove = state.pages.size > 1,
                            onClick = {
                                viewModel.selectCity(page.city, recordHistory = false)
                                onDone()
                            },
                            onRemove = { viewModel.removeCity(page.city) },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (showHistory) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = CardWhite,
                border = BorderStroke(1.dp, Divider),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "搜索历史",
                            style = MaterialTheme.typography.titleMedium,
                            color = Navy,
                        )
                        Spacer(Modifier.width(6.dp))
                        CaptionText("${state.searchHistory.size}/${SearchHistory.MAX_ITEMS}")
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "清空",
                            style = MaterialTheme.typography.labelMedium,
                            color = Muted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = viewModel::clearSearchHistory)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.searchHistory.forEach { city ->
                            HistoryChip(
                                city = city,
                                onClick = { viewModel.selectCity(city) },
                                onRemove = { viewModel.removeSearchHistory(city) },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (!state.regionsLoaded) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) { CaptionText("正在载入地区数据…") }
        } else {
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(28.dp))
                    .background(CardWhite)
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
                        CaptionText("换个城市或区县关键词试试")
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        items(
                            items = results,
                            key = { "${it.province}-${it.city}-${it.name}-${it.latitude}-${it.longitude}" },
                        ) { region ->
                            RegionRow(
                                region = region,
                                query = state.regionQuery,
                                onClick = {
                                    viewModel.selectCity(region.toCity())
                                    onDone()
                                },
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
            CaptionText("点选地区即添加为可滑动切换的城市 · 共 ${results.size} 个地区")
        }
    }
}

@Composable
private fun MyCityChip(
    city: City,
    isActive: Boolean,
    usingDeviceLocation: Boolean,
    canRemove: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(100.dp),
        color = if (isActive) SkyBlueSoft else ChipBackground,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (usingDeviceLocation) {
                Icon(
                    Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = SkyBlue,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = city.name,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) SkyBlue else Navy,
                fontWeight = FontWeight.Medium,
            )
            if (canRemove) {
                Spacer(Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "移除 ${city.name}",
                        tint = Muted,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryChip(
    city: City,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(100.dp),
        color = ChipBackground,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = city.name,
                style = MaterialTheme.typography.labelMedium,
                color = Navy,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.width(2.dp))
            // 触控目标扩到 32dp，原来 18dp 太容易点不中
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "移除 ${city.name}",
                    tint = Muted,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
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
                    text = highlightMatch(region.name, query, SkyBlue),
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

private fun highlightMatch(name: String, query: String, highlight: Color): AnnotatedString {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return AnnotatedString(name)
    val start = name.indexOf(trimmed, ignoreCase = true)
    if (start < 0) return AnnotatedString(name)
    return buildAnnotatedString {
        append(name.substring(0, start))
        withStyle(SpanStyle(color = highlight, fontWeight = FontWeight.Bold)) {
            append(name.substring(start, start + trimmed.length))
        }
        append(name.substring(start + trimmed.length))
    }
}

@Composable
private fun PinGlyph(color: Color) {
    val holeColor = CardWhite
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
        drawCircle(holeColor, radius = w * 0.14f, center = Offset(w * 0.5f, h * 0.32f))
    }
}