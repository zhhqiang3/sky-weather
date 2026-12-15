package com.hq.skyweather.widget

import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.AqiLevel
import com.hq.skyweather.data.City
import com.hq.skyweather.data.WeatherData
import com.hq.skyweather.data.WeatherKind
import com.hq.skyweather.data.weatherLabel
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/**
 * 小组件与通知共用的一份「当前城市摘要」。
 *
 * 之所以不直接复用 [WeatherData]：桌面小组件只需要十来个字段，
 * 存整份逐小时 / 逐日响应会让 SharedPreferences 里躺着一坨几十 KB 的无用数据。
 */
@Serializable
data class WidgetSnapshot(
    val cityName: String = "",
    val cityRegion: String? = null,
    val temperature: Int? = null,
    val weatherCode: Int? = null,
    val weatherLabel: String = "—",
    val isDay: Boolean = true,
    val high: Int? = null,
    val low: Int? = null,
    val aqi: Int? = null,
    val aqiLabel: String = "",
    val updatedAtText: String = "—",
    val updatedAtMs: Long = 0L,
) {
    val cityDisplayName: String
        get() = listOfNotNull(cityName, cityRegion).filter { it.isNotBlank() }.joinToString(" · ")

    val temperatureText: String
        get() = temperature?.let { "$it°" } ?: "--°"

    val rangeText: String
        get() = when {
            high != null && low != null -> "最高 $high° · 最低 $low°"
            high != null -> "最高 $high°"
            low != null -> "最低 $low°"
            else -> ""
        }

    val aqiText: String
        get() = aqi?.let { "AQI $it${if (aqiLabel.isNotBlank()) " · $aqiLabel" else ""}" } ?: "AQI —"

    fun kind(): WeatherKind = WeatherKind.of(weatherCode, isDay)

    companion object {
        fun from(
            city: City,
            weather: WeatherData?,
            air: AirData?,
            updatedAtMs: Long,
        ): WidgetSnapshot {
            val current = weather?.current
            val today = weather?.daily?.firstOrNull()
            val level = AqiLevel.of(air?.aqi)
            return WidgetSnapshot(
                cityName = city.name,
                cityRegion = city.region,
                temperature = current?.temperature?.roundToInt(),
                weatherCode = current?.weatherCode,
                weatherLabel = weatherLabel(current?.weatherCode),
                isDay = current?.isDay ?: true,
                high = today?.maxTemperature?.roundToInt(),
                low = today?.minTemperature?.roundToInt(),
                aqi = air?.aqi,
                aqiLabel = if (air?.aqi != null) level.label else "",
                updatedAtText = current?.updatedAt?.let { "%02d:%02d".format(it.hour, it.minute) } ?: "—",
                updatedAtMs = updatedAtMs,
            )
        }
    }
}