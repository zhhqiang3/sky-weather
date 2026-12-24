package com.hq.skyweather.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * 腾讯天气网页接口（wis.qq.com）的原始响应。
 *
 * 这是无 Key、无 SLA 的网页接口，只能按「省 / 市 / 区」中文名查询，字段全部是字符串，
 * 且不含风速、能见度、紫外线、日出日落，因此仅作为第三优先级兜底。
 */
@Serializable
data class TencentWeatherResponse(
    val status: Int? = null,
    val message: String? = null,
    val data: TencentWeatherData? = null,
)

@Serializable
data class TencentWeatherData(
    val observe: TencentObserve? = null,
    @SerialName("forecast_1h") val forecastHourly: JsonObject? = null,
    @SerialName("forecast_24h") val forecastDaily: JsonObject? = null,
)

@Serializable
data class TencentObserve(
    val degree: String? = null,
    val humidity: String? = null,
    val precipitation: String? = null,
    val pressure: String? = null,
    @SerialName("update_time") val updateTime: String? = null,
    val weather: String? = null,
    @SerialName("weather_code") val weatherCode: String? = null,
    @SerialName("weather_short") val weatherShort: String? = null,
    @SerialName("wind_direction") val windDirection: String? = null,
    @SerialName("wind_power") val windPower: String? = null,
    @SerialName("wind_direction_name") val windDirectionName: String? = null,
    @SerialName("weather_url") val weatherUrl: String? = null,
    @SerialName("weather_pag") val weatherPag: String? = null,
)

/** forecast_1h 的单个小时；键名是 0~47 的序号，按 update_time 排序后使用 */
@Serializable
data class TencentHourly(
    val degree: String? = null,
    @SerialName("update_time") val updateTime: String? = null,
    val weather: String? = null,
    @SerialName("weather_code") val weatherCode: String? = null,
    @SerialName("weather_short") val weatherShort: String? = null,
    @SerialName("wind_direction") val windDirection: String? = null,
    @SerialName("wind_power") val windPower: String? = null,
    @SerialName("weather_url") val weatherUrl: String? = null,
)

/** forecast_24h 的单个自然日；第 0 项通常是昨天 */
@Serializable
data class TencentDaily(
    val time: String? = null,
    @SerialName("day_weather") val dayWeather: String? = null,
    @SerialName("day_weather_code") val dayWeatherCode: String? = null,
    @SerialName("day_weather_short") val dayWeatherShort: String? = null,
    @SerialName("night_weather") val nightWeather: String? = null,
    @SerialName("night_weather_code") val nightWeatherCode: String? = null,
    @SerialName("min_degree") val minDegree: String? = null,
    @SerialName("max_degree") val maxDegree: String? = null,
    val aqi: Int? = null,
    @SerialName("aqi_level") val aqiLevel: Int? = null,
    @SerialName("aqi_name") val aqiName: String? = null,
)
