package com.hq.skyweather.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** 数据来源。和风天气为主源，腾讯天气与 Open-Meteo 依次兜底 */
enum class WeatherSource(val label: String) {
    QWEATHER("和风天气"),
    TENCENT("腾讯天气"),
    OPEN_METEO("Open-Meteo"),
}

/** AQI 口径：主源和腾讯用中国国标，Open-Meteo 只有美国标准，必须显式标注，不能混着看 */
enum class AqiStandard(val label: String) {
    CN("国标"),
    US("美国标准"),
}

data class WeatherData(
    val current: CurrentSnapshot,
    val hourly: List<HourlyPoint>,
    val daily: List<DailyPoint>,
    val timezone: String?,
    /** 城市所在时区相对 UTC 的秒偏移，用于在不依赖时区库的情况下推算「城市当地的现在」 */
    val utcOffsetSeconds: Int = 0,
    val source: WeatherSource = WeatherSource.OPEN_METEO,
    /** 数据提供方要求展示的署名（和风天气的 metadata.attributions） */
    val attributions: List<String> = emptyList(),
)

data class CurrentSnapshot(
    val updatedAt: LocalDateTime?,
    val temperature: Double?,
    val apparentTemperature: Double?,
    val humidity: Int?,
    val windSpeed: Double?,
    val windDirection: Double?,
    val pressure: Double?,
    val visibility: Double?,
    val precipitation: Double?,
    val sky: SkyCondition,
    val conditionText: String,
    val isDay: Boolean,
)

data class HourlyPoint(
    val time: LocalDateTime?,
    val temperature: Double?,
    val sky: SkyCondition,
    val precipitationProbability: Int?,
)

data class DailyPoint(
    val date: LocalDate?,
    val sky: SkyCondition,
    val maxTemperature: Double?,
    val minTemperature: Double?,
    val sunrise: LocalTime?,
    val sunset: LocalTime?,
    val uvIndex: Double?,
    val precipitationProbability: Int?,
)

data class AirData(
    val updatedAt: LocalDateTime?,
    val aqi: Int?,
    val pm25: Double?,
    val pm10: Double?,
    val ozone: Double?,
    val nitrogenDioxide: Double?,
    val sulphurDioxide: Double?,
    val carbonMonoxide: Double?,
    val hourly: List<HourlyAqi>,
    val utcOffsetSeconds: Int = 0,
    val source: WeatherSource = WeatherSource.OPEN_METEO,
    val aqiStandard: AqiStandard = AqiStandard.US,
    val attributions: List<String> = emptyList(),
)

data class HourlyAqi(
    val time: LocalDateTime?,
    val aqi: Int?,
    val pm25: Double?,
)

data class City(
    val name: String,
    val region: String?,
    val latitude: Double,
    val longitude: Double,
) {
    val displayName: String
        get() = listOfNotNull(name, region).joinToString(" · ").ifBlank { name }
}
