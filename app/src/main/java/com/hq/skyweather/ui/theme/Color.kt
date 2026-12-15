package com.hq.skyweather.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * 语义色入口。这些值随主题变化，因此都是 Compose 侧的只读属性：
 * 在 Composable 里直接写 `Navy`、`PageBackground` 即可，和以前的常量用法完全一致。
 */
object SkyTheme {
    val palette: SkyPalette
        @Composable @ReadOnlyComposable get() = LocalSkyPalette.current

    val isDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalSkyPalette.current.isDark
}

/** 主文字 / 深色主题下为近白 */
val Navy: Color
    @Composable @ReadOnlyComposable get() = LocalSkyPalette.current.ink

/** 次级文字 */
val NavySoft: Color
    @Composable @ReadOnlyComposable get() = LocalSkyPalette.current.inkSoft

/** 弱化文字（说明、单位、坐标） */
val Muted: Color
    @Composable @ReadOnlyComposable get() = LocalSkyPalette.current.muted

/** 页面底色 */
val PageBackground: Color
    @Composable @ReadOnlyComposable get() = LocalSkyPalette.current.pageBackground

/** 卡片底色 */
val CardWhite: Color
    @Composable @ReadOnlyComposable get() = LocalSkyPalette.current.card

/** 卡片内部再嵌一层的浅底（指标块、输入框） */
val CardInset: Color
    @Composable @ReadOnlyComposable get() = LocalSkyPalette.current.cardInset

/** 进度条 / 骨架屏底槽 */
val Track: Color
    @Composable @ReadOnlyComposable get() = LocalSkyPalette.current.track

/** 胶囊标签底色 */
val ChipBackground: Color
    @Composable @ReadOnlyComposable get() = LocalSkyPalette.current.chip

/** 分割线 / 卡片描边 */
val Divider: Color
    @Composable @ReadOnlyComposable get() = LocalSkyPalette.current.divider

/** 强调色（与天空蓝保持一致，深色主题下提亮以保证对比度） */
val SkyBlue: Color
    @Composable @ReadOnlyComposable get() = LocalSkyPalette.current.accent

/** 强调色的浅底 */
val SkyBlueSoft: Color
    @Composable @ReadOnlyComposable get() = LocalSkyPalette.current.accentSoft

// ---- 以下颜色与主题无关：它们是天气现象与 AQI 的语义色，两套主题共用 ----

val SkyBlueDeep = Color(0xFF2A64B4)
val SkyBlueLight = Color(0xFF8CC0F5)
val HeroTop = Color(0xFF4C90E2)
val HeroBottom = Color(0xFF23609F)

val SunYellow = Color(0xFFFFC043)
val CloudBlue = Color(0xFF9DB6D4)
val CloudDeep = Color(0xFF7E97B5)
val RainBlue = Color(0xFF4E8FE8)
val SnowBlue = Color(0xFF9FC4EA)
val WarmOrange = Color(0xFFFFB35E)

val AqiGood = Color(0xFF35B26B)
val AqiModerate = Color(0xFFF4C646)
val AqiLight = Color(0xFFF59A3C)
val AqiMedium = Color(0xFFE0563F)
val AqiHeavy = Color(0xFF9C4B94)
val AqiSevere = Color(0xFF7A2E3C)