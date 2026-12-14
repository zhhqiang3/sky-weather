package com.hq.skyweather.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hq.skyweather.location.LocationResolver
import com.hq.skyweather.ui.components.CaptionText
import com.hq.skyweather.ui.components.InfoChip
import com.hq.skyweather.ui.components.SkyCard
import com.hq.skyweather.ui.components.WeatherIcon
import com.hq.skyweather.ui.screens.AirQualityScreen
import com.hq.skyweather.ui.screens.RegionPickerScreen
import com.hq.skyweather.ui.screens.WeatherScreen
import com.hq.skyweather.ui.theme.ChipBackground
import com.hq.skyweather.ui.theme.Muted
import com.hq.skyweather.ui.theme.Navy
import com.hq.skyweather.ui.theme.PageBackground
import com.hq.skyweather.ui.theme.SkyBlue
import com.hq.skyweather.ui.theme.Track
import kotlinx.coroutines.flow.StateFlow

@Composable
fun SkyWeatherApp(viewModel: WeatherViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.any { it }) {
            viewModel.onLocationPermissionGranted(context)
        } else {
            viewModel.start(context)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.start(context)
        if (!LocationResolver.hasPermission(context) && !permissionRequested) {
            permissionRequested = true
            permissionLauncher.launch(
                arrayOf(
                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    if (showSearch) {
        RegionPickerScreen(
            state = state,
            viewModel = viewModel,
            onSelectCity = { city ->
                viewModel.selectCity(city)
                showSearch = false
            },
            onUseCurrentLocation = {
                viewModel.locateAgain(context)
                showSearch = false
            },
            onBack = { showSearch = false },
        )
        return
    }

    Scaffold(
        containerColor = PageBackground,
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = {
                        WeatherIcon(
                            kind = com.hq.skyweather.data.WeatherKind.PARTLY_DAY,
                            modifier = Modifier.size(24.dp),
                            tintOverride = if (selectedTab == 0) SkyBlue else Muted,
                        )
                    },
                    label = { Text("天气") },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = ChipBackground,
                        selectedTextColor = SkyBlue,
                        unselectedTextColor = Muted,
                    ),
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = {
                        AirQualityGlyph(
                            color = if (selectedTab == 1) SkyBlue else Muted,
                            modifier = Modifier.size(24.dp),
                        )
                    },
                    label = { Text("空气质量") },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = ChipBackground,
                        selectedTextColor = SkyBlue,
                        unselectedTextColor = Muted,
                    ),
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(bottom = padding.calculateBottomPadding())) {
            when (selectedTab) {
                0 -> WeatherScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpenSearch = { showSearch = true },
                )
                else -> AirQualityScreen(
                    state = state,
                    onRefresh = viewModel::refresh,
                )
            }
        }
    }
}

@Composable
private fun AirQualityGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.10f
        // 仪表盘弧线：代表空气质量指数
        drawArc(
            color = color,
            startAngle = 160f,
            sweepAngle = 220f,
            useCenter = false,
            topLeft = Offset(w * 0.14f, h * 0.18f),
            size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.72f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        // 指针
        drawLine(
            color = color,
            start = Offset(w * 0.5f, h * 0.56f),
            end = Offset(w * 0.72f, h * 0.36f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawCircle(color, radius = w * 0.09f, center = Offset(w * 0.5f, h * 0.56f))
    }
}