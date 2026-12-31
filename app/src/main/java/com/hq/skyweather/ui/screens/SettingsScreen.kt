package com.hq.skyweather.ui.screens

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hq.skyweather.BuildConfig
import com.hq.skyweather.data.ApkInstaller
import com.hq.skyweather.data.ReleaseInfo
import com.hq.skyweather.data.ThemeMode
import com.hq.skyweather.data.UpdateCheckResult
import com.hq.skyweather.data.UpdateChecker
import com.hq.skyweather.data.UpdateDownloader
import com.hq.skyweather.data.WeatherCache
import com.hq.skyweather.ui.WeatherUiState
import com.hq.skyweather.ui.WeatherViewModel
import com.hq.skyweather.ui.components.SkyCard
import com.hq.skyweather.ui.theme.AqiGood
import com.hq.skyweather.ui.theme.CardInset
import com.hq.skyweather.ui.theme.ChipBackground
import com.hq.skyweather.ui.theme.Divider
import com.hq.skyweather.ui.theme.Muted
import com.hq.skyweather.ui.theme.Navy
import com.hq.skyweather.ui.theme.NavySoft
import com.hq.skyweather.ui.theme.PageBackground
import com.hq.skyweather.ui.theme.SkyBlue
import com.hq.skyweather.ui.theme.SkyBlueSoft
import com.hq.skyweather.widget.WeatherNotifier
import kotlinx.coroutines.launch
import java.io.File

private sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class Latest(val version: String) : UpdateUiState
    data class Available(val release: ReleaseInfo) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

private sealed interface DownloadUiState {
    data object Idle : DownloadUiState

    /** progress 取 0..1；-1 表示服务端没给总大小 */
    data class Downloading(val progress: Float) : DownloadUiState
    data class Ready(val file: File) : DownloadUiState
    data class Failed(val message: String) : DownloadUiState
}

/**
 * 设置与关于（按 Stitch「晴空天气 - 设置与关于」设计稿实现）：
 * 外观（主题）、提醒与更新、城市管理入口、关于（版本信息 / 检查更新 / 数据来源 / 反馈）。
 *
 * 原先天气页顶栏的三态主题按钮收进这里，顶栏换成设置入口。
 */
@Composable
fun SettingsScreen(
    state: WeatherUiState,
    viewModel: WeatherViewModel,
    onBack: () -> Unit,
    onManageCities: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var notificationGranted by remember { mutableStateOf(WeatherNotifier.hasPermission(context)) }
    var showSources by remember { mutableStateOf(false) }
    var showRefreshDialog by remember { mutableStateOf(false) }
    var updateState by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    var downloadState by remember { mutableStateOf<DownloadUiState>(DownloadUiState.Idle) }
    // 已下载完成、等用户在系统设置里打开「安装未知来源应用」后回来继续安装
    var pendingInstallPath by remember { mutableStateOf<String?>(null) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { notificationGranted = WeatherNotifier.hasPermission(context) }

    // 从系统通知 / 安装权限设置页返回时刷新状态；安装权限拿到后继续调起安装器
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationGranted = WeatherNotifier.hasPermission(context)
                val pending = pendingInstallPath
                if (pending != null && ApkInstaller.canInstall(context)) {
                    pendingInstallPath = null
                    val file = File(pending)
                    if (file.isFile) ApkInstaller.install(context, file)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val openUri: (String?) -> Unit = { url ->
        if (!url.isNullOrBlank()) runCatching { uriHandler.openUri(url) }
    }
    val requestNotificationPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationGranted) {
            notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openAppNotificationSettings(context)
        }
    }
    val installOrRequestPermission: (File) -> Unit = { file ->
        if (ApkInstaller.canInstall(context)) {
            if (!ApkInstaller.install(context, file)) {
                downloadState = DownloadUiState.Failed("无法调起系统安装器")
            }
        } else {
            pendingInstallPath = file.absolutePath
            if (!ApkInstaller.openInstallPermissionSettings(context)) {
                pendingInstallPath = null
                downloadState = DownloadUiState.Failed("请在系统设置中允许安装未知来源应用后重试")
            }
        }
    }
    val downloadAndInstall: (ReleaseInfo) -> Unit = { release ->
        if (downloadState !is DownloadUiState.Downloading) {
            downloadState = DownloadUiState.Downloading(0f)
            scope.launch {
                // 已下载过且校验通过的安装包会在 IO 线程直接复用，不重复下载
                val result = UpdateDownloader.download(context, release) { progress ->
                    scope.launch {
                        if (downloadState is DownloadUiState.Downloading) {
                            downloadState = DownloadUiState.Downloading(progress)
                        }
                    }
                }
                when (result) {
                    is UpdateDownloader.Result.Success -> {
                        downloadState = DownloadUiState.Ready(result.file)
                        installOrRequestPermission(result.file)
                    }
                    is UpdateDownloader.Result.Failed -> {
                        downloadState = DownloadUiState.Failed(result.message)
                    }
                }
            }
        }
    }
    val checkUpdate: () -> Unit = {
        val busy = updateState is UpdateUiState.Checking || downloadState is DownloadUiState.Downloading
        if (!busy) {
            downloadState = DownloadUiState.Idle
            pendingInstallPath = null
            updateState = UpdateUiState.Checking
            scope.launch {
                updateState = when (val result = UpdateChecker.check(BuildConfig.VERSION_NAME)) {
                    is UpdateCheckResult.UpToDate -> UpdateUiState.Latest(result.latestVersion)
                    is UpdateCheckResult.Available -> UpdateUiState.Available(result.release)
                    is UpdateCheckResult.Failed -> UpdateUiState.Error(result.message)
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PageBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        // 顶栏：返回 + 居中标题
        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp),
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
                text = "设置",
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
                color = Navy,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        Spacer(Modifier.height(10.dp))

        // 页面头部：应用图标 + 名称 + 一句话定位
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(size = 56.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "晴空天气",
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
                    color = Navy,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "简洁、准确的本地天气与空气质量",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        // 外观
        SectionLabel("外观")
        Spacer(Modifier.height(8.dp))
        SkyCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("主题", style = MaterialTheme.typography.titleLarge, color = Navy)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "随手机深浅色自动切换",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
                Spacer(Modifier.width(8.dp))
                ThemeSegmentedControl(
                    mode = state.themeMode,
                    onSelect = viewModel::setThemeMode,
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // 提醒与更新
        SectionLabel("提醒与更新")
        Spacer(Modifier.height(8.dp))
        SkyCard(Modifier.fillMaxWidth()) {
            Column {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("天气变化提醒", style = MaterialTheme.typography.titleLarge, color = Navy)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "打开 App 时推送近 12 小时天气变化与当前实况；天气突变时也会提醒",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = state.notificationsEnabled,
                        onCheckedChange = { checked ->
                            viewModel.setNotificationsEnabled(checked)
                            if (checked && !WeatherNotifier.hasPermission(context)) {
                                requestNotificationPermission()
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = SkyBlue,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = ChipBackground,
                            uncheckedBorderColor = Color.Transparent,
                        ),
                    )
                }

                SettingDivider()

                SettingRow(
                    title = "通知权限",
                    trailingText = if (notificationGranted) "已开启" else "未开启",
                    trailingColor = if (notificationGranted) Muted else SkyBlue,
                    onClick = { requestNotificationPermission() },
                )

                SettingDivider()

                SettingRow(
                    title = "后台自动刷新",
                    trailingText = WeatherCache.backgroundRefreshLabel(state.backgroundRefreshHours),
                    trailingColor = if (state.backgroundRefreshHours > 0) SkyBlue else Muted,
                    onClick = { showRefreshDialog = true },
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // 城市
        SectionLabel("城市")
        Spacer(Modifier.height(8.dp))
        SkyCard(Modifier.fillMaxWidth()) {
            SettingRow(
                title = "我的城市",
                subtitle = "长按卡片排序、左滑删除或添加城市",
                trailingText = "${state.pages.size} 个城市",
                trailingColor = SkyBlue,
                onClick = onManageCities,
            )
        }

        Spacer(Modifier.height(20.dp))

        // 关于
        SectionLabel("关于")
        Spacer(Modifier.height(8.dp))
        SkyCard(Modifier.fillMaxWidth()) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("晴空天气", style = MaterialTheme.typography.titleLarge, color = Navy)
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = "版本 ${BuildConfig.VERSION_NAME} · 构建 ${BuildConfig.VERSION_CODE}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                        )
                    }
                    Surface(shape = RoundedCornerShape(100.dp), color = SkyBlueSoft) {
                        Text(
                            text = if (BuildConfig.DEBUG) "测试版" else "正式版",
                            style = MaterialTheme.typography.labelMedium,
                            color = SkyBlue,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = Divider, thickness = 1.dp)
                Spacer(Modifier.height(14.dp))

                // 检查更新
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("检查更新", style = MaterialTheme.typography.titleLarge, color = Navy)
                        Spacer(Modifier.height(4.dp))
                        UpdateStatusLine(
                            state = updateState,
                            currentVersion = BuildConfig.VERSION_NAME,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    PillButton(
                        text = if (updateState is UpdateUiState.Checking) "检查中…" else "检查更新",
                        enabled = updateState !is UpdateUiState.Checking &&
                            downloadState !is DownloadUiState.Downloading,
                        onClick = checkUpdate,
                    )
                }

                val available = updateState as? UpdateUiState.Available
                if (available != null) {
                    Spacer(Modifier.height(12.dp))
                    UpdateAvailablePanel(
                        release = available.release,
                        downloadState = downloadState,
                        onDownload = { downloadAndInstall(available.release) },
                        onInstall = {
                            (downloadState as? DownloadUiState.Ready)?.file?.let(installOrRequestPermission)
                        },
                        onOpenRelease = { openUri(available.release.pageUrl) },
                    )
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = Divider, thickness = 1.dp)
                Spacer(Modifier.height(4.dp))

                SettingRow(
                    title = "数据来源",
                    trailingText = "和风天气等 4 个来源",
                    trailingColor = Muted,
                    onClick = { showSources = true },
                )

                SettingDivider()

                SettingRow(
                    title = "开源与反馈",
                    trailingText = "GitHub",
                    trailingColor = Muted,
                    onClick = { openUri(UpdateChecker.RELEASES_PAGE_URL) },
                )

                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = Divider, thickness = 1.dp)
                Spacer(Modifier.height(12.dp))

                Text(
                    text = "安装包经 SHA-256 校验 · © 2026 晴空天气",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.height(26.dp))
        Text(
            text = "让每一次出门，都心中有数",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 26.dp),
        )
    }

    if (showSources) {
        DataSourcesDialog(onDismiss = { showSources = false })
    }

    if (showRefreshDialog) {
        BackgroundRefreshDialog(
            currentHours = state.backgroundRefreshHours,
            onSelect = { hours ->
                viewModel.setBackgroundRefreshHours(hours)
                showRefreshDialog = false
            },
            onDismiss = { showRefreshDialog = false },
        )
    }
}

/**
 * 应用图标：按 ic_launcher 的 145° 晴日渐变 + 太阳 + 云朵用 Canvas 复刻。
 * 自适应图标是 XML 资源，painterResource 只支持 VectorDrawable / 位图，不能直接加载。
 */
@Composable
private fun AppIcon(size: Dp) {
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension
        val radius = s * 0.28f
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF2E86F5), Color(0xFF5BA8FF), Color(0xFF8ED1FC)),
                start = Offset(0f, 0f),
                end = Offset(s * 0.87f, s),
            ),
            size = this.size,
            cornerRadius = CornerRadius(radius, radius),
        )

        // 太阳：暖色光晕 + 黄橙渐变本体
        val sunCenter = Offset(s * 0.31f, s * 0.31f)
        val sunRadius = s * 0.15f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x66FFD54F), Color(0x24FFB300), Color(0x00FFB300)),
                center = sunCenter,
                radius = s * 0.24f,
            ),
            radius = s * 0.24f,
            center = sunCenter,
        )
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFFE57F), Color(0xFFFFC107), Color(0xFFFF8F00)),
                start = Offset(sunCenter.x - sunRadius, sunCenter.y - sunRadius),
                end = Offset(sunCenter.x + sunRadius, sunCenter.y + sunRadius),
            ),
            radius = sunRadius,
            center = sunCenter,
        )

        // 云朵：底部托盘阴影 + 三个白色圆 + 白色托盘
        drawRoundRect(
            color = Color(0xFFD6E9FF),
            topLeft = Offset(s * 0.34f, s * 0.615f),
            size = Size(s * 0.50f, s * 0.19f),
            cornerRadius = CornerRadius(s * 0.095f, s * 0.095f),
        )
        val cloud = Color.White
        drawCircle(cloud, radius = s * 0.135f, center = Offset(s * 0.52f, s * 0.565f))
        drawCircle(cloud, radius = s * 0.105f, center = Offset(s * 0.69f, s * 0.62f))
        drawRoundRect(
            color = cloud,
            topLeft = Offset(s * 0.34f, s * 0.60f),
            size = Size(s * 0.46f, s * 0.16f),
            cornerRadius = CornerRadius(s * 0.08f, s * 0.08f),
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        color = Muted,
        modifier = Modifier.padding(start = 4.dp),
    )
}

@Composable
private fun SettingDivider() {
    HorizontalDivider(
        color = Divider,
        thickness = 1.dp,
        modifier = Modifier.padding(vertical = 12.dp),
    )
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String? = null,
    trailingText: String? = null,
    trailingColor: Color = Muted,
    onClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Navy)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Muted)
            }
        }
        if (!trailingText.isNullOrBlank()) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = trailingText,
                style = MaterialTheme.typography.bodyMedium,
                color = trailingColor,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (onClick != null) {
            Spacer(Modifier.width(2.dp))
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Muted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ThemeSegmentedControl(
    mode: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    val options = listOf(
        ThemeMode.SYSTEM to "跟随系统",
        ThemeMode.LIGHT to "浅色",
        ThemeMode.DARK to "深色",
    )
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(ChipBackground)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (option, label) ->
            val selected = option == mode
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(if (selected) SkyBlue else Color.Transparent)
                    .clickable { onSelect(option) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) Color.White else Navy.copy(alpha = 0.86f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PillButton(
    text: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(if (enabled) SkyBlue else SkyBlue.copy(alpha = 0.45f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
        )
    }
}

@Composable
private fun TonalPillButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(SkyBlueSoft)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = SkyBlue,
            maxLines = 1,
        )
    }
}

@Composable
private fun UpdateStatusLine(
    state: UpdateUiState,
    currentVersion: String,
) {
    when (state) {
        UpdateUiState.Idle -> {
            Text(
                text = "当前 v$currentVersion，点击检查是否有新版本",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
        UpdateUiState.Checking -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.6.dp,
                    color = SkyBlue,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "正在检查最新版本…",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
        }
        is UpdateUiState.Latest -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = AqiGood,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "已是最新版本",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
        }
        is UpdateUiState.Available -> {
            Text(
                text = "发现新版本 v${state.release.version}（当前 v$currentVersion）",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = SkyBlue,
            )
        }
        is UpdateUiState.Error -> {
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFE0563F),
            )
        }
    }
}

@Composable
private fun UpdateAvailablePanel(
    release: ReleaseInfo,
    downloadState: DownloadUiState,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenRelease: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CardInset,
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "晴空天气 v${release.version}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Navy,
                )
                Spacer(Modifier.weight(1f))
                val meta = listOf(release.publishedDateText, release.apkSizeText)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(text = meta, style = MaterialTheme.typography.labelMedium, color = Muted)
                }
            }
            val lines = UpdateChecker.summaryLines(release.notes, maxLines = 5)
            if (lines.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = lines.joinToString("\n") { "· $it" },
                    style = MaterialTheme.typography.bodySmall,
                    color = NavySoft,
                    maxLines = 7,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            when (downloadState) {
                is DownloadUiState.Downloading -> {
                    Spacer(Modifier.height(12.dp))
                    if (downloadState.progress >= 0f) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(100.dp))
                                .background(ChipBackground),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(downloadState.progress.coerceIn(0f, 1f))
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(SkyBlue),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "正在应用内下载 ${(downloadState.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = Muted,
                        )
                    } else {
                        Text(
                            text = "正在应用内下载…",
                            style = MaterialTheme.typography.labelMedium,
                            color = Muted,
                        )
                    }
                }
                is DownloadUiState.Ready -> {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "安装包已下载完成，点击「安装更新」调起系统安装",
                        style = MaterialTheme.typography.labelMedium,
                        color = AqiGood,
                    )
                }
                is DownloadUiState.Failed -> {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = downloadState.message,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFE0563F),
                    )
                }
                DownloadUiState.Idle -> Unit
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val primaryText = when (downloadState) {
                    is DownloadUiState.Downloading -> "下载中…"
                    is DownloadUiState.Ready -> "安装更新"
                    is DownloadUiState.Failed -> "重新下载"
                    DownloadUiState.Idle -> if (release.apkUrl != null) "下载并安装" else "打开发布页"
                }
                PillButton(
                    text = primaryText,
                    enabled = downloadState !is DownloadUiState.Downloading,
                    onClick = when {
                        release.apkUrl == null -> onOpenRelease
                        downloadState is DownloadUiState.Ready -> onInstall
                        else -> onDownload
                    },
                    modifier = Modifier.weight(1f),
                )
                TonalPillButton(text = "发布页", onClick = onOpenRelease)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "应用内下载，完成后自动调起系统安装；安装前校验 SHA-256，首次需允许「安装未知来源应用」",
                style = MaterialTheme.typography.labelMedium,
                color = Muted,
            )
        }
    }
}

@Composable
private fun BackgroundRefreshDialog(
    currentHours: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChipBackground.copy(alpha = 1f),
        titleContentColor = Navy,
        textContentColor = NavySoft,
        title = { Text("后台自动刷新", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Text(
                    text = "关闭后不在后台拉取数据，也不推送天气突变提醒；打开 App 时仍会正常刷新。",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                WeatherCache.BACKGROUND_REFRESH_OPTIONS.forEach { hours ->
                    val selected = WeatherCache.normalizeBackgroundRefreshHours(currentHours) == hours
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(hours) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelect(hours) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = SkyBlue,
                                unselectedColor = Muted,
                            ),
                        )
                        Spacer(Modifier.width(4.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = WeatherCache.backgroundRefreshOptionLabel(hours),
                                style = MaterialTheme.typography.titleMedium,
                                color = Navy,
                            )
                            if (hours == 0) {
                                Text(
                                    text = "默认，不后台刷新",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Muted,
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "实际触发时间受系统省电策略影响，可能有几分钟浮动。",
                    style = MaterialTheme.typography.labelMedium,
                    color = Muted,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = SkyBlue)
            }
        },
    )
}

@Composable
private fun DataSourcesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChipBackground.copy(alpha = 1f),
        titleContentColor = Navy,
        textContentColor = NavySoft,
        title = { Text("数据来源", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SourceLine("和风天气 QWeather", "主数据源：实况、逐小时 / 7 日预报与国标 AQI")
                SourceLine("腾讯天气", "备用数据源：和风不可用时自动降级")
                SourceLine("Open-Meteo", "最终兜底：免费开放接口，AQI 为美国标准，界面会明确标注")
                SourceLine("离线地区库", "内置全国省市区县坐标，搜索与兜底查询不依赖网络")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("知道了", color = SkyBlue)
            }
        },
    )
}

@Composable
private fun SourceLine(title: String, description: String) {
    Column {
        Text(title, style = MaterialTheme.typography.labelLarge, color = Navy)
        Text(description, style = MaterialTheme.typography.bodySmall, color = Muted)
    }
}

private fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}