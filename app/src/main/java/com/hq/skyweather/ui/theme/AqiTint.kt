package com.hq.skyweather.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.hq.skyweather.data.AqiLevel

/**
 * AQI 语义色按主题取用：浅色主题用标准色，深色主题换同色系提亮版。
 * 重污染紫（#9C4B94）与严重污染棕（#7A2E3C）在深底上分别只有 2.9:1 和 1.7:1，必须换色。
 */
@Composable
@ReadOnlyComposable
fun AqiLevel.tint(): Color = if (LocalSkyPalette.current.isDark) darkColor else color