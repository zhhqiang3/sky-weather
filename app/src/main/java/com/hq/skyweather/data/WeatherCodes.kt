package com.hq.skyweather.data

import com.hq.skyweather.ui.theme.AqiGood
import com.hq.skyweather.ui.theme.AqiHeavy
import com.hq.skyweather.ui.theme.AqiLight
import com.hq.skyweather.ui.theme.AqiMedium
import com.hq.skyweather.ui.theme.AqiModerate
import com.hq.skyweather.ui.theme.AqiSevere
import androidx.compose.ui.graphics.Color

/** WMO 天气代码 → 中文描述 + 图标分类 */
enum class WeatherKind {
    CLEAR_DAY,
    CLEAR_NIGHT,
    PARTLY_DAY,
    PARTLY_NIGHT,
    CLOUDY,
    FOG,
    DRIZZLE,
    RAIN,
    HEAVY_RAIN,
    SNOW,
    THUNDER,
    ;

    companion object {
        fun of(code: Int?, isDay: Boolean = true): WeatherKind {
            val day = isDay
            return when (code ?: 0) {
                0 -> if (day) CLEAR_DAY else CLEAR_NIGHT
                1 -> if (day) PARTLY_DAY else PARTLY_NIGHT
                2 -> if (day) PARTLY_DAY else PARTLY_NIGHT
                3 -> CLOUDY
                45, 48 -> FOG
                51, 53, 55, 56, 57 -> DRIZZLE
                61, 63, 66, 80, 81 -> RAIN
                65, 67, 82 -> HEAVY_RAIN
                71, 73, 75, 77, 85, 86 -> SNOW
                95, 96, 99 -> THUNDER
                else -> CLOUDY
            }
        }
    }
}

fun weatherLabel(code: Int?): String = when (code ?: 0) {
    0 -> "晴"
    1 -> "晴间多云"
    2 -> "多云"
    3 -> "阴"
    45 -> "有雾"
    48 -> "雾凇"
    51 -> "轻微毛毛雨"
    53 -> "毛毛雨"
    55 -> "强毛毛雨"
    56, 57 -> "冻毛毛雨"
    61 -> "小雨"
    63 -> "中雨"
    65 -> "大雨"
    66, 67 -> "冻雨"
    71 -> "小雪"
    73 -> "中雪"
    75 -> "大雪"
    77 -> "米雪"
    80 -> "阵雨"
    81 -> "强阵雨"
    82 -> "暴雨"
    85 -> "阵雪"
    86 -> "强阵雪"
    95 -> "雷阵雨"
    96, 99 -> "雷暴伴冰雹"
    else -> "未知"
}

enum class AqiLevel(
    val label: String,
    val color: Color,
    val advice: String,
    val shortAdvice: String,
) {
    GOOD("优", AqiGood, "空气质量令人满意，适宜户外活动", "空气清新"),
    MODERATE("良", AqiModerate, "空气质量可接受，敏感人群注意", "可正常活动"),
    LIGHT("轻度污染", AqiLight, "敏感人群减少户外剧烈运动", "敏感人群注意"),
    MEDIUM("中度污染", AqiMedium, "建议减少户外活动，外出佩戴口罩", "减少户外活动"),
    HEAVY("重度污染", AqiHeavy, "建议减少户外活动，佩戴 N95 口罩", "佩戴 N95 口罩"),
    SEVERE("严重污染", AqiSevere, "避免户外活动，关闭门窗净化空气", "避免户外活动"),
    ;

    companion object {
        fun of(aqi: Int?): AqiLevel = when {
            aqi == null -> MODERATE
            aqi <= 50 -> GOOD
            aqi <= 100 -> MODERATE
            aqi <= 150 -> LIGHT
            aqi <= 200 -> MEDIUM
            aqi <= 300 -> HEAVY
            else -> SEVERE
        }
    }
}

fun windDirectionLabel(degrees: Double?): String {
    val d = degrees ?: return "—"
    val dirs = listOf("北", "东北", "东", "东南", "南", "西南", "西", "西北")
    // 以 22.5° 为分界取最近的方位，359° 应归为北风而不是西北风
    val idx = ((((d % 360) + 360) % 360 + 22.5) / 45).toInt() % 8
    return "${dirs[idx]}风"
}