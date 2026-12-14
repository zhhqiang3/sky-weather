package com.hq.skyweather.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ForecastResponse(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val timezone: String? = null,
    val utc_offset_seconds: Int = 0,
    val elevation: Double? = null,
    val current: CurrentWeather? = null,
    val hourly: HourlyBlock? = null,
    val daily: DailyBlock? = null,
    @SerialName("current_units") val currentUnits: CurrentUnits? = null,
)

@Serializable
data class CurrentUnits(
    @SerialName("temperature_2m") val temperature: String? = null,
    @SerialName("wind_speed_10m") val windSpeed: String? = null,
    val visibility: String? = null,
)

@Serializable
data class CurrentWeather(
    val time: String? = null,
    val interval: Int? = null,
    @SerialName("temperature_2m") val temperature: Double? = null,
    @SerialName("relative_humidity_2m") val humidity: Int? = null,
    @SerialName("apparent_temperature") val apparentTemperature: Double? = null,
    @SerialName("is_day") val isDay: Int? = null,
    val precipitation: Double? = null,
    @SerialName("weather_code") val weatherCode: Int? = null,
    @SerialName("wind_speed_10m") val windSpeed: Double? = null,
    @SerialName("wind_direction_10m") val windDirection: Double? = null,
    @SerialName("surface_pressure") val surfacePressure: Double? = null,
    val visibility: Double? = null,
)

@Serializable
data class HourlyBlock(
    val time: List<String> = emptyList(),
    @SerialName("temperature_2m") val temperature: List<Double?> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int?> = emptyList(),
    @SerialName("precipitation_probability") val precipitationProbability: List<Int?> = emptyList(),
)

@Serializable
data class DailyBlock(
    val time: List<String> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int?> = emptyList(),
    @SerialName("temperature_2m_max") val temperatureMax: List<Double?> = emptyList(),
    @SerialName("temperature_2m_min") val temperatureMin: List<Double?> = emptyList(),
    val sunrise: List<String?> = emptyList(),
    val sunset: List<String?> = emptyList(),
    @SerialName("uv_index_max") val uvIndexMax: List<Double?> = emptyList(),
    @SerialName("precipitation_probability_max") val precipitationProbabilityMax: List<Int?> = emptyList(),
)

@Serializable
data class AirQualityResponse(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val timezone: String? = null,
    val current: AirCurrent? = null,
    val hourly: AirHourly? = null,
    @SerialName("current_units") val currentUnits: Map<String, String> = emptyMap(),
)

@Serializable
data class AirCurrent(
    val time: String? = null,
    val interval: Int? = null,
    @SerialName("us_aqi") val usAqi: Int? = null,
    val pm10: Double? = null,
    @SerialName("pm2_5") val pm25: Double? = null,
    @SerialName("carbon_monoxide") val carbonMonoxide: Double? = null,
    @SerialName("nitrogen_dioxide") val nitrogenDioxide: Double? = null,
    @SerialName("sulphur_dioxide") val sulphurDioxide: Double? = null,
    val ozone: Double? = null,
)

@Serializable
data class AirHourly(
    val time: List<String> = emptyList(),
    @SerialName("us_aqi") val usAqi: List<Int?> = emptyList(),
    @SerialName("pm2_5") val pm25: List<Double?> = emptyList(),
)

@Serializable
data class GeocodingResponse(
    val results: List<GeoResult>? = null,
)

@Serializable
data class GeoResult(
    val id: Long = 0,
    val name: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val country: String? = null,
    val admin1: String? = null,
    val admin2: String? = null,
    val timezone: String? = null,
)