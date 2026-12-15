package com.hq.skyweather.data.dto

import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.AirQualityResponse
import com.hq.skyweather.data.CurrentSnapshot
import com.hq.skyweather.data.DailyPoint
import com.hq.skyweather.data.ForecastResponse
import com.hq.skyweather.data.HourlyAqi
import com.hq.skyweather.data.HourlyPoint
import com.hq.skyweather.data.WeatherData
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

private fun parseDateTime(value: String?): LocalDateTime? =
    value?.let { runCatching { LocalDateTime.parse(it, dateTimeFormatter) }.getOrNull() }

private fun parseDate(value: String?): LocalDate? =
    value?.let { runCatching { LocalDate.parse(it, dateFormatter) }.getOrNull() }

fun ForecastResponse.toWeatherData(): WeatherData {
    val currentBlock = current
    val snapshot = CurrentSnapshot(
        updatedAt = parseDateTime(currentBlock?.time),
        temperature = currentBlock?.temperature,
        apparentTemperature = currentBlock?.apparentTemperature,
        humidity = currentBlock?.humidity,
        windSpeed = currentBlock?.windSpeed,
        windDirection = currentBlock?.windDirection,
        pressure = currentBlock?.surfacePressure,
        visibility = currentBlock?.visibility,
        precipitation = currentBlock?.precipitation,
        weatherCode = currentBlock?.weatherCode,
        isDay = currentBlock?.isDay != 0,
    )

    val hourlyBlock = hourly
    val hourlyPoints = hourlyBlock?.let { block ->
        block.time.mapIndexed { index, time ->
            HourlyPoint(
                time = parseDateTime(time),
                temperature = block.temperature.getOrNull(index),
                weatherCode = block.weatherCode.getOrNull(index),
                precipitationProbability = block.precipitationProbability.getOrNull(index),
            )
        }
    }.orEmpty()

    val dailyBlock = daily
    val dailyPoints = dailyBlock?.let { block ->
        block.time.mapIndexed { index, time ->
            DailyPoint(
                date = parseDate(time),
                weatherCode = block.weatherCode.getOrNull(index),
                maxTemperature = block.temperatureMax.getOrNull(index),
                minTemperature = block.temperatureMin.getOrNull(index),
                sunrise = parseDateTime(block.sunrise.getOrNull(index))?.toLocalTime(),
                sunset = parseDateTime(block.sunset.getOrNull(index))?.toLocalTime(),
                uvIndex = block.uvIndexMax.getOrNull(index),
                precipitationProbability = block.precipitationProbabilityMax.getOrNull(index),
            )
        }
    }.orEmpty()

    return WeatherData(
        current = snapshot,
        hourly = hourlyPoints,
        daily = dailyPoints,
        timezone = timezone,
        utcOffsetSeconds = utc_offset_seconds,
    )
}

fun AirQualityResponse.toAirData(): AirData {
    val currentBlock = current
    val airHourly = hourly
    return AirData(
        updatedAt = parseDateTime(currentBlock?.time),
        aqi = currentBlock?.usAqi,
        pm25 = currentBlock?.pm25,
        pm10 = currentBlock?.pm10,
        ozone = currentBlock?.ozone,
        nitrogenDioxide = currentBlock?.nitrogenDioxide,
        sulphurDioxide = currentBlock?.sulphurDioxide,
        carbonMonoxide = currentBlock?.carbonMonoxide,
        hourly = airHourly?.let { block ->
            block.time.mapIndexed { index, time ->
                HourlyAqi(
                    time = parseDateTime(time),
                    aqi = block.usAqi.getOrNull(index),
                    pm25 = block.pm25.getOrNull(index),
                )
            }
        }.orEmpty(),
        utcOffsetSeconds = utc_offset_seconds,
    )
}