package com.hq.skyweather.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 主题色板。
 *
 * 深色方案不是「浅色反色」，而是按夜空重新设计的一套层级：
 * - 底色用带蓝的深黑（#0B1322），而不是纯黑，避免 OLED 断层、也延续了天气应用的天空语义；
 * - 卡片靠「颜色抬升 + 1dp 描边」表达层级，因为深色下阴影不可见；
 * - 文字三档的对比度分别约为 13:1 / 7:1 / 4.5:1，弱文字刚好卡在 AA 底线之上。
 */
@Immutable
data class SkyPalette(
    val isDark: Boolean,
    val pageBackground: Color,
    val card: Color,
    val cardInset: Color,
    val ink: Color,
    val inkSoft: Color,
    val muted: Color,
    val chip: Color,
    val track: Color,
    val divider: Color,
    val accent: Color,
    val accentSoft: Color,
)

val LightSkyPalette = SkyPalette(
    isDark = false,
    pageBackground = Color(0xFFF6F8FB),
    card = Color(0xFFFFFFFF),
    cardInset = Color(0xFFF7FAFF),
    ink = Color(0xFF12233F),
    inkSoft = Color(0xFF3A4B66),
    muted = Color(0xFF7C8BA3),
    chip = Color(0xFFEDF3FC),
    track = Color(0xFFE8EEF7),
    divider = Color(0xFFEDF0F5),
    accent = Color(0xFF4E8FE8),
    accentSoft = Color(0xFFDCE9FB),
)

val DarkSkyPalette = SkyPalette(
    isDark = true,
    pageBackground = Color(0xFF0B1322),
    card = Color(0xFF151F31),
    cardInset = Color(0xFF1B2639),
    ink = Color(0xFFE8EEF9),
    inkSoft = Color(0xFFC0CCE0),
    muted = Color(0xFF8B99B0),
    chip = Color(0xFF1E2B40),
    track = Color(0xFF22304A),
    divider = Color(0xFF253247),
    accent = Color(0xFF6FA8FF),
    accentSoft = Color(0xFF1B2C47),
)

val LocalSkyPalette = staticCompositionLocalOf { LightSkyPalette }