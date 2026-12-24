package com.hq.skyweather.data.dto

import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.AqiStandard
import com.hq.skyweather.data.CurrentSnapshot
import com.hq.skyweather.data.DailyPoint
import com.hq.skyweather.data.HourlyAqi
import com.hq.skyweather.data.HourlyPoint
import com.hq.skyweather.data.QWeatherAir
import com.hq.skyweather.data.QWeatherAirForecast
import com.hq.skyweather.data.QWeatherAirIndex
import com.hq.skyweather.data.QWeatherForecast
import com.hq.skyweather.data.QWeatherValue
import com.hq.skyweather.data.SkyCondition
import com.hq.skyweather.data.WeatherData
import com.hq.skyweather.data.WeatherSource
import com.hq.skyweather.data.defaultLabel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 和风天气 → 领域模型。
 *
 * 单位换算集中在这里：
 * - 湿度 0~1 → 百分比
 * - 风速 m/s → km/h
 * - 降水概率 0~1 → 百分比
 * - 污染物浓度按单位折算成 μg/m³（CO 常见 mg/m³，境外臭氧 / 二氧化氮可能是 ppb）
 */

private fun parseOffset(value: String?): OffsetDateTime? =
    value?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() }

private fun parseOffsetTime(value: String?): LocalDateTime? = parseOffset(value)?.toLocalDateTime()

private fun parseOffsetDate(value: String?): LocalDate? =
    parseOffset(value)?.toLocalDate()
        ?: value?.substringBefore('T')?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

private fun offsetSeconds(value: String?): Int? = parseOffset(value)?.offset?.totalSeconds

private fun percent(value: Double?): Int? = value?.let { (it * 100).roundToInt() }

private fun mpsToKmh(value: Double?): Double? = value?.let { it * 3.6 }

/** 150~154 是和风的夜间天气代码 */
private fun isNightCode(code: String?): Boolean {
    val value = code?.trim()?.toIntOrNull() ?: return false
    return value in 150..154
}

private fun timezoneLabel(seconds: Int): String {
    val sign = if (seconds < 0) "-" else "+"
    val abs = kotlin.math.abs(seconds)
    return String.format(Locale.US, "UTC%s%02d:%02d", sign, abs / 3600, abs % 3600 / 60)
}

private fun QWeatherValue?.withFallback(fallback: Double?) = this?.value ?: fallback

fun QWeatherForecast.toWeatherData(): WeatherData? {
    val currentBlock = current ?: return null
    val validTime = currentBlock.validTime
    val hourlyBlock = hourly
    val dailyBlock = daily

    val utcOffset = offsetSeconds(validTime)
        ?: offsetSeconds(hourlyBlock?.hours?.firstOrNull()?.forecastTime)
        ?: offsetSeconds(dailyBlock?.days?.firstOrNull()?.forecastStartTime)
        ?: 0

    val sky = SkyCondition.ofQWeather(currentBlock.condition?.code)
    val snapshot = CurrentSnapshot(
        updatedAt = parseOffsetTime(validTime),
        temperature = currentBlock.temperature?.value,
        apparentTemperature = currentBlock.feelsLike?.value,
        humidity = percent(currentBlock.humidity),
        windSpeed = mpsToKmh(currentBlock.wind?.speed?.value),
        windDirection = currentBlock.wind?.direction?.degree,
        pressure = currentBlock.pressure?.value,
        visibility = currentBlock.visibility?.value,
        precipitation = currentBlock.precipitation?.amount?.value,
        sky = sky,
        conditionText = currentBlock.condition?.text?.takeIf { it.isNotBlank() } ?: sky.defaultLabel(),
        isDay = !isNightCode(currentBlock.condition?.code),
    )

    val hourlyPoints = hourlyBlock?.hours.orEmpty().map { hour ->
        HourlyPoint(
            time = parseOffsetTime(hour.forecastTime),
            temperature = hour.temperature?.value,
            sky = SkyCondition.ofQWeather(hour.condition?.code),
            precipitationProbability = percent(hour.precipitation?.probability),
        )
    }

    val dailyPoints = dailyBlock?.days.orEmpty().map { day ->
        val part = day.daytime ?: day.nighttime
        DailyPoint(
            date = parseOffsetDate(day.forecastStartTime),
            sky = SkyCondition.ofQWeather(part?.condition?.code),
            maxTemperature = day.temperatureMax?.value,
            minTemperature = day.temperatureMin?.value,
            sunrise = parseOffsetTime(day.astro?.sunrise)?.toLocalTime(),
            sunset = parseOffsetTime(day.astro?.sunset)?.toLocalTime(),
            uvIndex = day.uvIndexMax,
            precipitationProbability = percent(part?.precipitation?.probability),
        )
    }

    return WeatherData(
        current = snapshot,
        hourly = hourlyPoints,
        daily = dailyPoints,
        timezone = timezoneLabel(utcOffset),
        utcOffsetSeconds = utcOffset,
        source = WeatherSource.QWEATHER,
        attributions = attributions,
    )
}

fun QWeatherAirForecast.toAirData(): AirData? {
    val currentBlock = current ?: return null
    val index = currentBlock.indexes.bestIndex() ?: return null
    val hourlyBlock = hourly
    val utcOffset = hourlyBlock?.hours?.firstNotNullOfOrNull { offsetSeconds(it.forecastTime) } ?: 0

    return AirData(
        updatedAt = null,
        aqi = index.aqi?.roundToInt(),
        pm25 = currentBlock.pollutant("pm2p5"),
        pm10 = currentBlock.pollutant("pm10"),
        ozone = currentBlock.pollutant("o3"),
        nitrogenDioxide = currentBlock.pollutant("no2"),
        sulphurDioxide = currentBlock.pollutant("so2"),
        carbonMonoxide = currentBlock.pollutant("co"),
        hourly = hourlyBlock?.hours.orEmpty().mapNotNull { hour ->
            val hourIndex = hour.indexes.bestIndex() ?: return@mapNotNull null
            HourlyAqi(
                time = parseOffsetTime(hour.forecastTime),
                aqi = hourIndex.aqi?.roundToInt(),
                pm25 = hour.pollutants.firstOrNull { it.code == "pm2p5" }
                    ?.concentration.toMicrograms("pm2p5"),
            )
        },
        utcOffsetSeconds = utcOffset,
        source = WeatherSource.QWEATHER,
        aqiStandard = index.standard(),
        attributions = attributions,
    )
}

/** 中国境内优先取国标 cn-mee；境外没有 cn-mee 时退回本地 AQI（如 us-epa） */
private fun List<QWeatherAirIndex>.bestIndex(): QWeatherAirIndex? =
    firstOrNull { it.code?.startsWith("cn-mee") == true }
        ?: firstOrNull { it.code == "us-epa" || it.code == "us-epa-nc" }
        ?: firstOrNull()

private fun QWeatherAirIndex.standard(): AqiStandard =
    if (code?.startsWith("cn-mee") == true) AqiStandard.CN else AqiStandard.US

private fun QWeatherAir.pollutant(code: String): Double? =
    pollutants.firstOrNull { it.code == code }?.concentration.toMicrograms(code)

/** 各气态污染物的 ppm → μg/m³ 换算系数（按 25℃ 摩尔体积 24.45 L/mol 推算） */
private val ppmToMicrograms: Map<String, Double> = mapOf(
    "co" to 1145.0,
    "no2" to 1880.0,
    "o3" to 1963.0,
    "so2" to 2620.0,
)

private fun QWeatherValue?.toMicrograms(code: String): Double? {
    val raw = this?.value ?: return null
    val unit = unit?.lowercase(Locale.US)?.replace(" ", "").orEmpty()
    val ppmFactor = ppmToMicrograms[code]
    return when {
        unit.contains("mg/m") -> raw * 1000
        unit.startsWith("ppb") && ppmFactor != null -> raw * ppmFactor / 1000
        unit.startsWith("ppm") && ppmFactor != null -> raw * ppmFactor
        else -> raw
    }
}
