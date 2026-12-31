package com.hq.skyweather.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.hq.skyweather.data.CityIdentity
import com.hq.skyweather.data.Region
import com.hq.skyweather.data.RegionDirectory
import com.hq.skyweather.data.WeatherKind
import com.hq.skyweather.ui.CityPage
import com.hq.skyweather.ui.RemovedCity
import com.hq.skyweather.ui.WeatherUiState
import com.hq.skyweather.ui.WeatherViewModel
import com.hq.skyweather.ui.components.CaptionText
import com.hq.skyweather.ui.components.WeatherIcon
import com.hq.skyweather.ui.theme.CardInset
import com.hq.skyweather.ui.theme.CardWhite
import com.hq.skyweather.ui.theme.ChipBackground
import com.hq.skyweather.ui.theme.Divider
import com.hq.skyweather.ui.theme.Muted
import com.hq.skyweather.ui.theme.Navy
import com.hq.skyweather.ui.theme.PageBackground
import com.hq.skyweather.ui.theme.SkyBlue
import com.hq.skyweather.ui.theme.SkyBlueSoft
import com.hq.skyweather.ui.temperatureText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val DeleteRed = Color(0xFFD9464B)
private val CityCardHeight = 88.dp
private val CityCardSpacing = 12.dp
private val RevealWidth = 88.dp

/**
 * 管理城市（按 Stitch「晴空天气 - 管理城市」设计稿实现）。
 *
 * - 点城市卡片：切换并返回天气页
 * - 长按卡片：进入管理态，可拖动调整顺序，也可点卡片上的红色删除按钮
 * - 左滑卡片：露出红色「删除」按钮，确认删除后可撤销
 * - 顶部「添加城市」/ 搜索框：展开离线地区搜索，点选即添加
 */
@Composable
fun CityManagerScreen(
    state: WeatherUiState,
    viewModel: WeatherViewModel,
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }

    var manageMode by rememberSaveable { mutableStateOf(false) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var focusSearchTick by remember { mutableIntStateOf(0) }
    var revealedKey by remember { mutableStateOf<String?>(null) }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragTranslation by remember { mutableFloatStateOf(0f) }
    var dragSettleJob by remember { mutableStateOf<Job?>(null) }
    var pendingUndo by remember { mutableStateOf<RemovedCity?>(null) }

    val pages = state.pages
    val rowStridePx = with(density) { (CityCardHeight + CityCardSpacing).toPx() }

    LaunchedEffect(Unit) { viewModel.ensureRegions(context) }

    LaunchedEffect(pages.size) {
        if (pages.size <= 1) manageMode = false
    }

    // 删除后 4 秒内可撤销，超时自动收起
    LaunchedEffect(pendingUndo) {
        val current = pendingUndo ?: return@LaunchedEffect
        delay(4_000)
        if (pendingUndo === current) pendingUndo = null
    }

    // 点「添加城市」或搜索框后弹出键盘
    LaunchedEffect(focusSearchTick) {
        if (focusSearchTick > 0) {
            delay(120)
            focusRequester.requestFocus()
        }
    }

    val results = remember(state.regions, state.regionQuery) {
        RegionDirectory.search(state.regions, state.regionQuery)
    }

    val collapseSearch: () -> Unit = {
        searchExpanded = false
        viewModel.onRegionQueryChanged("")
        focusManager.clearFocus()
        keyboard?.hide()
    }

    val closeScreen: () -> Unit = {
        viewModel.onRegionQueryChanged("")
        onDone()
    }

    val handleBack: () -> Unit = {
        when {
            draggingKey != null -> Unit
            revealedKey != null -> revealedKey = null
            manageMode -> manageMode = false
            searchExpanded -> collapseSearch()
            else -> {
                viewModel.onRegionQueryChanged("")
                onBack()
            }
        }
    }
    BackHandler(onBack = handleBack)

    val deleteCity: (CityPage) -> Unit = { page ->
        if (pages.size > 1) {
            val key = CityIdentity.key(page.city)
            val removed = viewModel.removeCity(page.city)
            if (removed != null) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                revealedKey = null
                if (draggingKey == key) {
                    dragSettleJob?.cancel()
                    dragSettleJob = null
                    draggingKey = null
                    draggingIndex = -1
                    dragTranslation = 0f
                }
                pendingUndo = removed
            }
        }
    }

    // 长按拖动排序：修改 ViewModel 顺序，同时把位移补偿回手指原地
    val handleDragStart: (String, Int) -> Unit = { key, index ->
        dragSettleJob?.cancel()
        dragSettleJob = null
        draggingKey = key
        draggingIndex = index
        dragTranslation = 0f
        revealedKey = null
        manageMode = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val handleDragBy: (String, Float) -> Unit = { key, deltaY ->
        if (draggingKey == key && draggingIndex >= 0) {
            dragTranslation += deltaY
            val latestPages = viewModel.state.value.pages
            if (latestPages.isNotEmpty()) {
                val from = draggingIndex.coerceIn(0, latestPages.lastIndex)
                val shift = (dragTranslation / rowStridePx).roundToInt()
                val target = (from + shift).coerceIn(0, latestPages.lastIndex)
                if (target != from && viewModel.moveCity(from, target)) {
                    draggingIndex = target
                    dragTranslation -= (target - from) * rowStridePx
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
        }
    }

    val handleDragEnd: (String) -> Unit = { key ->
        if (draggingKey == key) {
            val start = dragTranslation
            dragSettleJob?.cancel()
            dragSettleJob = scope.launch {
                animate(
                    initialValue = start,
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = if (start == 0f) 1 else 180),
                ) { value, _ -> dragTranslation = value }
                draggingKey = null
                draggingIndex = -1
            }
        }
    }

    val actionLabel = if (manageMode) "完成管理" else "完成"
    val hintText = if (manageMode) {
        "拖动卡片调整顺序 · 点红色按钮移除"
    } else {
        "长按卡片管理 · 拖动排序 · 左滑删除"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PageBackground),
    ) {
        // 顶部一层很淡的天空蓝光晕，呼应 Stitch 设计稿
        Box(
            Modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(SkyBlue.copy(alpha = 0.12f), Color.Transparent),
                    ),
                ),
        )

        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Spacer(Modifier.height(6.dp))
            ManageTopBar(
                actionLabel = actionLabel,
                onBack = handleBack,
                onAction = {
                    if (manageMode) {
                        manageMode = false
                    } else {
                        closeScreen()
                    }
                },
            )
            Text(
                text = hintText,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(12.dp))

            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(CityCardSpacing),
                ) {
                    itemsIndexed(
                        items = pages,
                        key = { _, page -> CityIdentity.key(page.city) },
                    ) { index, page ->
                        val key = CityIdentity.key(page.city)
                        val isDragging = draggingKey == key
                        val itemModifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 1f else 0f)
                            .then(if (isDragging) Modifier else Modifier.animateItem())
                            .graphicsLayer {
                                translationY = if (isDragging) dragTranslation else 0f
                                val scale = if (isDragging) 1.02f else 1f
                                scaleX = scale
                                scaleY = scale
                            }
                        SwipeableCityCard(
                            modifier = itemModifier,
                            page = page,
                            isActive = CityIdentity.sameCity(page.city, state.active.city),
                            isManaging = manageMode,
                            canDelete = pages.size > 1,
                            revealed = revealedKey == key,
                            isDragging = isDragging,
                            onRevealChange = { reveal ->
                                if (reveal) {
                                    revealedKey = key
                                } else if (revealedKey == key) {
                                    revealedKey = null
                                }
                            },
                            onClick = {
                                when {
                                    revealedKey == key -> revealedKey = null
                                    !manageMode -> {
                                        viewModel.selectCity(page.city)
                                        closeScreen()
                                    }
                                }
                            },
                            onDelete = { deleteCity(page) },
                            onDragStart = { handleDragStart(key, index) },
                            onDragBy = { deltaY -> handleDragBy(key, deltaY) },
                            onDragEnd = { handleDragEnd(key) },
                        )
                    }

                    item(key = "add_city") {
                        AddCityCard(
                            onClick = {
                                searchExpanded = true
                                focusSearchTick += 1
                                scope.launch { listState.animateScrollToItem(pages.size) }
                            },
                        )
                    }

                    item(key = "search_city") {
                        CitySearchBar(
                            query = state.regionQuery,
                            onQueryChange = { query ->
                                searchExpanded = true
                                viewModel.onRegionQueryChanged(query)
                            },
                            onLocate = {
                                viewModel.onRegionQueryChanged("")
                                viewModel.locateAgain(context)
                                onDone()
                            },
                            focusRequester = focusRequester,
                        )
                    }

                    if (searchExpanded) {
                        if (!state.regionsLoaded) {
                            item(key = "regions_loading") {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                    contentAlignment = Alignment.Center,
                                ) { CaptionText("正在载入地区数据…") }
                            }
                        } else if (results.isEmpty()) {
                            item(key = "regions_empty") {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text("没有匹配的地区", style = MaterialTheme.typography.titleMedium, color = Navy)
                                    Spacer(Modifier.height(4.dp))
                                    CaptionText("换个城市或区县关键词试试")
                                }
                            }
                        } else {
                            item(key = "result_header") {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CaptionText(
                                        if (state.regionQuery.isBlank()) "全部地区 · 共 ${results.size} 个"
                                        else "找到 ${results.size} 个地区",
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = "收起",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SkyBlue,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(onClick = collapseSearch)
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            items(
                                items = results,
                                key = { "${it.province}-${it.city}-${it.name}-${it.latitude}-${it.longitude}" },
                            ) { region ->
                                RegionCard(
                                    region = region,
                                    query = state.regionQuery,
                                    onClick = {
                                        viewModel.selectCity(region.toCity())
                                        closeScreen()
                                    },
                                )
                            }
                        }
                    } else {
                        item(key = "footer") {
                            Text(
                                text = if (pages.size <= 1) {
                                    "至少保留 1 个城市 · 添加城市后可长按管理"
                                } else {
                                    "拖动右侧 ≡ 调整城市顺序，左滑可删除"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                            )
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = pendingUndo != null,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                ) {
                    pendingUndo?.let { removed ->
                        UndoBar(
                            cityName = removed.page.city.name,
                            onUndo = {
                                viewModel.restoreRemovedCity(removed)
                                pendingUndo = null
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManageTopBar(
    actionLabel: String,
    onBack: () -> Unit,
    onAction: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 8.dp),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(40.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Navy)
        }
        Text(
            text = "管理城市",
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
            color = Navy,
            modifier = Modifier.align(Alignment.Center),
        )
        Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelLarge,
            color = SkyBlue,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onAction)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun SwipeableCityCard(
    page: CityPage,
    isActive: Boolean,
    isManaging: Boolean,
    canDelete: Boolean,
    revealed: Boolean,
    isDragging: Boolean,
    onRevealChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onDragStart: () -> Unit,
    onDragBy: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val revealPx = with(LocalDensity.current) { RevealWidth.toPx() }
    val scope = rememberCoroutineScope()
    var offsetX by remember { mutableFloatStateOf(0f) }
    var swiping by remember { mutableStateOf(false) }

    val latestOnRevealChange by rememberUpdatedState(onRevealChange)
    val latestRevealed by rememberUpdatedState(revealed)
    val latestOnClick by rememberUpdatedState(onClick)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragBy by rememberUpdatedState(onDragBy)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)

    // 外部关闭（点了别的卡片 / 开始拖动 / 返回）时把露出部分收回
    LaunchedEffect(revealed) {
        if (!swiping) {
            val target = if (revealed) -revealPx else 0f
            if (offsetX != target) {
                animate(
                    initialValue = offsetX,
                    targetValue = target,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                ) { value, _ -> offsetX = value }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(CityCardHeight)
            .clip(RoundedCornerShape(24.dp))
            .background(DeleteRed),
    ) {
        if (canDelete) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(RevealWidth)
                    .clickable { if (offsetX < -1f) onDelete() }
                    .semantics { contentDescription = "删除 ${page.city.name}" },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "删除",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .clickable { latestOnClick() }
                .pointerInput(canDelete) {
                    if (!canDelete) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { swiping = true },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            offsetX = (offsetX + dragAmount).coerceIn(-revealPx, 0f)
                        },
                        onDragEnd = {
                            swiping = false
                            val shouldReveal = offsetX <= -revealPx * 0.45f
                            val wasRevealed = latestRevealed
                            scope.launch {
                                animate(
                                    initialValue = offsetX,
                                    targetValue = if (shouldReveal) -revealPx else 0f,
                                    animationSpec = tween(180),
                                ) { value, _ -> offsetX = value }
                                if (shouldReveal) {
                                    latestOnRevealChange(true)
                                } else if (wasRevealed) {
                                    latestOnRevealChange(false)
                                }
                            }
                        },
                        onDragCancel = {
                            swiping = false
                            val target = if (latestRevealed) -revealPx else 0f
                            scope.launch {
                                animate(
                                    initialValue = offsetX,
                                    targetValue = target,
                                    animationSpec = tween(180),
                                ) { value, _ -> offsetX = value }
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            offsetX = 0f
                            latestOnDragStart()
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            latestOnDragBy(dragAmount.y)
                        },
                        onDragEnd = { latestOnDragEnd() },
                        onDragCancel = { latestOnDragEnd() },
                    )
                },
            shape = RoundedCornerShape(24.dp),
            color = if (isActive) SkyBlueSoft else CardWhite,
            border = BorderStroke(
                width = if (isActive || isDragging) 1.5.dp else 1.dp,
                color = if (isActive || isDragging) SkyBlue else Divider,
            ),
            shadowElevation = if (isDragging) 10.dp else 0.dp,
            tonalElevation = 0.dp,
        ) {
            CityCardContent(
                page = page,
                isActive = isActive,
                isManaging = isManaging,
                canDelete = canDelete,
                onDelete = onDelete,
            )
        }
    }
}

@Composable
private fun CityCardContent(
    page: CityPage,
    isActive: Boolean,
    isManaging: Boolean,
    canDelete: Boolean,
    onDelete: () -> Unit,
) {
    val weather = page.weather
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (isActive) CardWhite else CardInset),
            contentAlignment = Alignment.Center,
        ) {
            val kind = weather?.let { it.current.sky.kind(it.current.isDay) } ?: WeatherKind.PARTLY_DAY
            WeatherIcon(kind = kind, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.width(12.dp))

        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = page.city.name,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = Navy,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (page.usingDeviceLocation) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = SkyBlue.copy(alpha = if (isActive) 0.16f else 0.10f),
                    ) {
                        Text(
                            text = "当前定位",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = SkyBlue,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                } else if (!page.city.region.isNullOrBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = page.city.region.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            val subtitle = when {
                weather != null -> buildString {
                    append(weather.current.conditionText)
                    append(" · ")
                    append(weather.current.temperature.temperatureText())
                    append("  体感 ")
                    append(weather.current.apparentTemperature.temperatureText())
                }
                page.loading -> "正在获取天气…"
                page.weatherError != null -> "天气暂不可用"
                else -> "暂无天气数据"
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isActive) {
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = SkyBlue,
                ) {
                    Text(
                        text = "当前",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            if (isManaging && canDelete) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(50))
                        .background(DeleteRed.copy(alpha = 0.12f))
                        .clickable(onClick = onDelete)
                        .semantics { contentDescription = "删除 ${page.city.name}" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = null,
                        tint = DeleteRed,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            DragHandle(highlighted = isManaging, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun DragHandle(
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    val color = if (highlighted) SkyBlue else Muted.copy(alpha = 0.65f)
    Canvas(modifier) {
        val stroke = 2.dp.toPx()
        val startX = size.width * 0.28f
        val endX = size.width * 0.72f
        listOf(0.34f, 0.5f, 0.66f).forEach { fraction ->
            val y = size.height * fraction
            drawLine(
                color = color,
                start = Offset(startX, y),
                end = Offset(endX, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun AddCityCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = SkyBlue.copy(alpha = 0.55f)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .drawBehind {
                drawRoundRect(
                    color = borderColor,
                    cornerRadius = CornerRadius(24.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(10.dp.toPx(), 7.dp.toPx()),
                        ),
                    ),
                )
            }
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = SkyBlueSoft.copy(alpha = 0.55f),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = null,
                tint = SkyBlue,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "添加城市",
                style = MaterialTheme.typography.labelLarge,
                color = SkyBlue,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun CitySearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onLocate: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, Divider),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = Muted,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "搜索城市、区县，如：深圳 / 南山区",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Navy),
                    cursorBrush = SolidColor(SkyBlue),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Filled.Clear,
                        contentDescription = "清空",
                        tint = Muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = "定位",
                style = MaterialTheme.typography.labelLarge,
                color = SkyBlue,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onLocate)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun RegionCard(
    region: Region,
    query: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, Divider),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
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
}

@Composable
private fun UndoBar(
    cityName: String,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .height(48.dp)
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "已移除 $cityName",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
            )
            Spacer(Modifier.width(16.dp))
            Text(
                text = "撤销",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.inversePrimary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onUndo)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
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
