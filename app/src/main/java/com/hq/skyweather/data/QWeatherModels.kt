package com.hq.skyweather.data

import kotlinx.serialization.Serializable

/**
 * 和风天气新版 API（`/weather/v1/...`、`/airquality/v1/...`）的原始响应。
 *
 * 与 Open-Meteo 的字段风格完全不同：数值型带单位对象、湿度是 0~1 的小数、
 * 风速是 m/s、时间是带时区偏移的 ISO 字符串，统一在 [com.hq.skyweather.data.dto.QWeatherMappers] 里换算。
 */

@Serializable
data class QWeatherMetadata(
    val tag: String? = null,
    val attributions: List<String> = emptyList(),
)

@Serializable
data class QWeatherValue(
    val value: Double? = null,
    val unit: String? = null,
)

@Serializable
data class QWeatherCondition(
    val text: String? = null,
    val code: String? = null,
)

@Serializable
data class QWeatherWindDirection(
    val degree: Double? = null,
    val compass: String? = null,
)

@Serializable
data class QWeatherWind(
    val direction: QWeatherWindDirection? = null,
    val speed: QWeatherValue? = null,
    val scale: Int? = null,
)

@Serializable
data class QWeatherPrecipitation(
    val amount: QWeatherValue? = null,
    val intensity: QWeatherValue? = null,
    val probability: Double? = null,
    val type: String? = null,
)

@Serializable
data class QWeatherCurrent(
    val metadata: QWeatherMetadata? = null,
    val validTime: String? = null,
    val condition: QWeatherCondition? = null,
    val temperature: QWeatherValue? = null,
    val feelsLike: QWeatherValue? = null,
    val humidity: Double? = null,
    val wind: QWeatherWind? = null,
    val precipitation: QWeatherPrecipitation? = null,
    val pressure: QWeatherValue? = null,
    val visibility: QWeatherValue? = null,
    val cloudCover: Double? = null,
    val uvIndex: Double? = null,
)

@Serializable
data class QWeatherHour(
    val forecastTime: String? = null,
    val condition: QWeatherCondition? = null,
    val temperature: QWeatherValue? = null,
    val feelsLike: QWeatherValue? = null,
    val humidity: Double? = null,
    val wind: QWeatherWind? = null,
    val precipitation: QWeatherPrecipitation? = null,
    val pressure: QWeatherValue? = null,
    val visibility: QWeatherValue? = null,
    val uvIndex: Double? = null,
)

@Serializable
data class QWeatherHourly(
    val metadata: QWeatherMetadata? = null,
    val hours: List<QWeatherHour> = emptyList(),
)

@Serializable
data class QWeatherAstro(
    val sunrise: String? = null,
    val sunset: String? = null,
)

@Serializable
data class QWeatherDayPart(
    val condition: QWeatherCondition? = null,
    val precipitation: QWeatherPrecipitation? = null,
)

@Serializable
data class QWeatherDay(
    val forecastStartTime: String? = null,
    val astro: QWeatherAstro? = null,
    val temperatureMax: QWeatherValue? = null,
    val temperatureMin: QWeatherValue? = null,
    val uvIndexMax: Double? = null,
    val daytime: QWeatherDayPart? = null,
    val nighttime: QWeatherDayPart? = null,
)

@Serializable
data class QWeatherDaily(
    val metadata: QWeatherMetadata? = null,
    val days: List<QWeatherDay> = emptyList(),
)

/** 三个天气接口合在一起缓存，避免缓存里出现「只有实况没有预报」的半份数据 */
@Serializable
data class QWeatherForecast(
    val current: QWeatherCurrent? = null,
    val hourly: QWeatherHourly? = null,
    val daily: QWeatherDaily? = null,
) {
    val attributions: List<String>
        get() = listOfNotNull(
            current?.metadata?.attributions,
            hourly?.metadata?.attributions,
            daily?.metadata?.attributions,
        ).flatten().distinct()
}

@Serializable
data class QWeatherPollutantRef(
    val code: String? = null,
    val name: String? = null,
    val fullName: String? = null,
)

@Serializable
data class QWeatherHealthAdvice(
    val generalPopulation: String? = null,
    val sensitivePopulation: String? = null,
)

@Serializable
data class QWeatherHealth(
    val effect: String? = null,
    val advice: QWeatherHealthAdvice? = null,
)

@Serializable
data class QWeatherAirIndex(
    val code: String? = null,
    val name: String? = null,
    val aqi: Double? = null,
    val aqiDisplay: String? = null,
    val level: String? = null,
    val category: String? = null,
    val primaryPollutant: QWeatherPollutantRef? = null,
    val health: QWeatherHealth? = null,
)

@Serializable
data class QWeatherSubIndex(
    val code: String? = null,
    val aqi: Double? = null,
    val aqiDisplay: String? = null,
)

@Serializable
data class QWeatherPollutant(
    val code: String? = null,
    val name: String? = null,
    val fullName: String? = null,
    val concentration: QWeatherValue? = null,
    val subIndexes: List<QWeatherSubIndex> = emptyList(),
)

@Serializable
data class QWeatherAir(
    val metadata: QWeatherMetadata? = null,
    val indexes: List<QWeatherAirIndex> = emptyList(),
    val pollutants: List<QWeatherPollutant> = emptyList(),
)

@Serializable
data class QWeatherAirHour(
    val forecastTime: String? = null,
    val indexes: List<QWeatherAirIndex> = emptyList(),
    val pollutants: List<QWeatherPollutant> = emptyList(),
)

@Serializable
data class QWeatherAirHourly(
    val metadata: QWeatherMetadata? = null,
    val hours: List<QWeatherAirHour> = emptyList(),
)

@Serializable
data class QWeatherAirForecast(
    val current: QWeatherAir? = null,
    val hourly: QWeatherAirHourly? = null,
) {
    val attributions: List<String>
        get() = listOfNotNull(
            current?.metadata?.attributions,
            hourly?.metadata?.attributions,
        ).flatten().distinct()
}
