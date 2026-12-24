package com.hq.skyweather.data

import com.hq.skyweather.data.dto.toAirData
import com.hq.skyweather.data.dto.toWeatherData
import kotlinx.serialization.Serializable

/**
 * 缓存的原始响应容器：保存的是「哪个源、哪份原始 DTO」，
 * 这样换源后仍能反序列化旧数据、也能在 UI 上如实标注数据来源。
 */
@Serializable
data class ForecastPayload(
    val source: WeatherSource = WeatherSource.OPEN_METEO,
    val qweather: QWeatherForecast? = null,
    val tencent: TencentWeatherResponse? = null,
    val openMeteo: ForecastResponse? = null,
) {
    fun toWeatherData(): WeatherData? = when (source) {
        WeatherSource.QWEATHER -> qweather?.toWeatherData()
        WeatherSource.TENCENT -> tencent?.toWeatherData()
        WeatherSource.OPEN_METEO -> openMeteo?.toWeatherData()
    }
}

@Serializable
data class AirPayload(
    val source: WeatherSource = WeatherSource.OPEN_METEO,
    val qweather: QWeatherAirForecast? = null,
    val tencent: TencentWeatherResponse? = null,
    val openMeteo: AirQualityResponse? = null,
) {
    fun toAirData(): AirData? = when (source) {
        WeatherSource.QWEATHER -> qweather?.toAirData()
        WeatherSource.TENCENT -> tencent?.toAirData()
        WeatherSource.OPEN_METEO -> openMeteo?.toAirData()
    }
}
