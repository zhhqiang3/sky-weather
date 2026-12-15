package com.hq.skyweather.widget

import com.hq.skyweather.data.AqiLevel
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

        if (previous.weatherCode != current.weatherCode &&
            previous.weatherCode != null &&
            current.weatherCode != null
        ) {
            reasons += "天气转为${current.weatherLabel}"
        }

        val previousLevel = AqiLevel.of(previous.aqi)
        val currentLevel = AqiLevel.of(current.aqi)
        if (previousLevel != currentLevel && current.aqi != null && previous.aqi != null) {
            reasons += "空气质量${currentLevel.label}"
        }

        val tempDelta = when {
            previous.temperature == null || current.temperature == null -> 0
            else -> abs(current.temperature - previous.temperature)
        }
        if (tempDelta >= TEMPERATURE_ALERT_DELTA) {
            reasons += "气温变为${current.temperatureText}"
        }

        if (reasons.isEmpty()) return null

        val fingerprint = listOf(
            current.cityDisplayName,
            current.weatherCode ?: -1,
            currentLevel.name,
            (current.temperature ?: 0) / TEMPERATURE_ALERT_DELTA,
        ).joinToString("|")

        return Change(reasons = reasons, fingerprint = fingerprint)
    }
}