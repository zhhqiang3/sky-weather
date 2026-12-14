package com.hq.skyweather.data

import java.time.LocalDate
import java.time.LocalDateTime

data class WeatherData(
    val current: CurrentSnapshot,
    val hourly: List<HourlyPoint>,
    val daily: List<DailyPoint>,
    val timezone: String?,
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
    val weatherCode: Int?,
    val isDay: Boolean,
)

data class HourlyPoint(
    val time: LocalDateTime?,
    val temperature: Double?,
    val weatherCode: Int?,
    val precipitationProbability: Int?,
)

data class DailyPoint(
    val date: LocalDate?,
    val weatherCode: Int?,
    val maxTemperature: Double?,
    val minTemperature: Double?,
    val sunrise: String?,
    val sunset: String?,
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