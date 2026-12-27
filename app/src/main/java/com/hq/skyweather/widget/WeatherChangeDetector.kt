package com.hq.skyweather.widget

import com.hq.skyweather.data.AqiLevel
import com.hq.skyweather.data.SkyCondition
import kotlin.math.abs

/**
 * 判断这次刷新是否「值得打扰用户」。
 *
 * 天气类通知的价值在于变化，而不是报时：每 30 分钟弹一次「现在 12°」只会被关掉通知权限。
 * 因此只在三种情况下推送：天气现象变了、空气质量跨级、气温变化达到 5℃。
 */
object WeatherChangeDetector {

    private const val TEMPERATURE_ALERT_DELTA = 5

    data class Change(
        val reasons: List<String>,
        /** 一句能直接照着做的小建议，比如带伞、加件衣服；没有就为空 */
        val advice: String,
        /** 同一条信息的指纹：同一状态重复出现时不再推送 */
        val fingerprint: String,
    ) {
        val summary: String
            get() = reasons.joinToString("，")
    }

    fun detect(previous: WidgetSnapshot?, current: WidgetSnapshot): Change? {
        // 第一次拿到数据、或者换了城市，都不适合当成「变化」推送
        if (previous == null) return null
        if (previous.cityDisplayName != current.cityDisplayName) return null

        val reasons = mutableListOf<String>()

        if (previous.sky != current.sky) {
            reasons += when (current.sky) {
                SkyCondition.CLEAR -> "天放晴了"
                SkyCondition.PARTLY_CLOUDY -> "云散开了一些，转为${current.weatherLabel}"
                SkyCondition.CLOUDY -> "天阴下来了"
                SkyCondition.FOG -> "起雾了，能见度不太好"
                SkyCondition.DRIZZLE -> "开始飘小雨了"
                SkyCondition.RAIN -> "下起雨来了"
                SkyCondition.HEAVY_RAIN -> "雨下得挺大"
                SkyCondition.SNOW -> "下雪了"
                SkyCondition.THUNDER -> "打雷下雨了"
            }
        }

        val previousLevel = AqiLevel.of(previous.aqi)
        val currentLevel = AqiLevel.of(current.aqi)
        if (previousLevel != currentLevel && current.aqi != null && previous.aqi != null) {
            reasons += if (currentLevel.ordinal > previousLevel.ordinal) {
                "空气没之前好了，现在是${currentLevel.label}"
            } else {
                "空气变好了，现在是${currentLevel.label}"
            }
        }

        val tempDelta = when {
            previous.temperature == null || current.temperature == null -> 0
            else -> current.temperature - previous.temperature
        }
        if (abs(tempDelta) >= TEMPERATURE_ALERT_DELTA) {
            reasons += if (tempDelta > 0) {
                "比刚才暖和了${tempDelta}°，现在${current.temperatureText}"
            } else {
                "一下子凉了${-tempDelta}°，现在${current.temperatureText}"
            }
        }

        if (reasons.isEmpty()) return null

        val fingerprint = listOf(
            current.cityDisplayName,
            current.sky.name,
            currentLevel.name,
            (current.temperature ?: 0) / TEMPERATURE_ALERT_DELTA,
        ).joinToString("|")

        return Change(
            reasons = reasons,
            advice = adviceFor(current, currentLevel, tempDelta),
            fingerprint = fingerprint,
        )
    }

    /** 建议只说最要紧的一句，避免通知变成说明书 */
    private fun adviceFor(current: WidgetSnapshot, level: AqiLevel, tempDelta: Int): String = when {
        current.sky == SkyCondition.THUNDER -> "尽量待在室内，避开大树和积水路段。"
        current.sky == SkyCondition.HEAVY_RAIN -> "出门记得带伞，路上慢一点。"
        current.sky == SkyCondition.RAIN || current.sky == SkyCondition.DRIZZLE ->
            "出门带把伞吧，免得淋着。"
        current.sky == SkyCondition.SNOW -> "路面可能有点滑，走路开车都慢一点。"
        current.sky == SkyCondition.FOG -> "开车记得开雾灯，拉开车距。"
        level.ordinal >= AqiLevel.MEDIUM.ordinal -> "出门最好戴上口罩，少在户外久待。"
        level == AqiLevel.LIGHT -> "敏感人群出门可以戴个口罩。"
        tempDelta <= -TEMPERATURE_ALERT_DELTA -> "出门多加件衣服，别着凉。"
        tempDelta >= TEMPERATURE_ALERT_DELTA -> "可以适当减件衣服了。"
        current.sky == SkyCondition.CLEAR -> "天气不错，适合出去走走。"
        else -> ""
    }
}
