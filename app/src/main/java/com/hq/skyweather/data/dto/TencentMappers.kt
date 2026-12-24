package com.hq.skyweather.data.dto

import com.hq.skyweather.data.AqiStandard
import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.CurrentSnapshot
import com.hq.skyweather.data.DailyPoint
import com.hq.skyweather.data.HourlyPoint
import com.hq.skyweather.data.SkyCondition
import com.hq.skyweather.data.TencentDaily
import com.hq.skyweather.data.TencentHourly
import com.hq.skyweather.data.TencentWeatherResponse
import com.hq.skyweather.data.WeatherData
import com.hq.skyweather.data.WeatherSource
import com.hq.skyweather.data.defaultLabel
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * 腾讯天气网页接口 → 领域模型。
 *
 * 该接口字段全是字符串、没有风速 / 能见度 / 紫外线 / 日出日落，属于降级数据：
 * 缺的字段保持 null，UI 会显示「—」而不是编一个数字。
 */
private val json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
}

/** 中国境内接口，时间均为北京时间 */
private const val CHINA_UTC_OFFSET_SECONDS = 8 * 3600

private fun String?.toDoubleOrNullSafe(): Double? = this?.trim()?.toDoubleOrNull()

private fun String?.toIntOrNullSafe(): Int? = this?.trim()?.toIntOrNull()

/** "202612231130" / "20261223113000" → 当地时间 */
private fun parseCompactTime(value: String?): LocalDateTime? {
    val raw = value?.trim() ?: return null
    if (raw.length < 12) return null
    return runCatching {
        LocalDateTime.of(
            raw.substring(0, 4).toInt(),
            raw.substring(4, 6).toInt(),
            raw.substring(6, 8).toInt(),
            raw.substring(8, 10).toInt(),
            raw.substring(10, 12).toInt(),
        )
    }.getOrNull()
}

private fun JsonObject?.entriesOf(): List<kotlinx.serialization.json.JsonElement> =
    this?.values?.toList().orEmpty()

private fun List<kotlinx.serialization.json.JsonElement>.decodeHours(): List<TencentHourly> =
    mapNotNull { runCatching { json.decodeFromJsonElement(TencentHourly.serializer(), it) }.getOrNull() }

private fun List<kotlinx.serialization.json.JsonElement>.decodeDays(): List<TencentDaily> =
    mapNotNull { runCatching { json.decodeFromJsonElement(TencentDaily.serializer(), it) }.getOrNull() }

/** 风向名 → 角度；「微风」等没有方向时返回 null */
private fun windDegrees(directionName: String?): Double? = when (directionName?.trim()) {
    "北风" -> 0.0
    "东北风" -> 45.0
    "东风" -> 90.0
    "东南风" -> 135.0
    "南风" -> 180.0
    "西南风" -> 225.0
    "西风" -> 270.0
    "西北风" -> 315.0
    else -> null
}

fun TencentWeatherResponse.toWeatherData(): WeatherData? {
    val body = data ?: return null
    val observe = body.observe ?: return null
    val updatedAt = parseCompactTime(observe.updateTime)
    val today = updatedAt?.toLocalDate() ?: LocalDate.now()

    val sky = SkyCondition.ofTencent(observe.weatherCode)
    val nightHint = observe.weatherPag ?: observe.weatherUrl
    val isDay = when {
        nightHint == null -> (updatedAt?.hour ?: 12) in 6..17
        else -> !nightHint.contains("heiye")
    }

    val current = CurrentSnapshot(
        updatedAt = updatedAt,
        temperature = observe.degree.toDoubleOrNullSafe(),
        apparentTemperature = null,
        humidity = observe.humidity.toIntOrNullSafe(),
        windSpeed = null,
        windDirection = windDegrees(observe.windDirectionName),
        pressure = observe.pressure.toDoubleOrNullSafe(),
        visibility = null,
        precipitation = observe.precipitation.toDoubleOrNullSafe(),
        sky = sky,
        conditionText = observe.weather?.takeIf { it.isNotBlank() }
            ?: observe.weatherShort?.takeIf { it.isNotBlank() }
            ?: sky.defaultLabel(),
        isDay = isDay,
    )

    val hourly = body.forecastHourly.entriesOf()
        .decodeHours()
        .mapNotNull { point -> parseCompactTime(point.updateTime)?.let { point to it } }
        .sortedBy { it.second }
        .take(24)
        .map { (point, time) ->
            HourlyPoint(
                time = time,
                temperature = point.degree.toDoubleOrNullSafe(),
                sky = SkyCondition.ofTencent(point.weatherCode),
                // 该接口不提供降水概率
                precipitationProbability = null,
            )
        }

    val daily = body.forecastDaily.entriesOf()
        .decodeDays()
        .mapNotNull { day -> parseTencentDate(day.time)?.let { day to it } }
        .filter { (_, date) -> !date.isBefore(today) }
        .sortedBy { it.second }
        .take(7)
        .map { (day, date) ->
            DailyPoint(
                date = date,
                sky = SkyCondition.ofTencent(day.dayWeatherCode ?: day.nightWeatherCode),
                maxTemperature = day.maxDegree.toDoubleOrNullSafe(),
                minTemperature = day.minDegree.toDoubleOrNullSafe(),
                sunrise = null,
                sunset = null,
                uvIndex = null,
                precipitationProbability = null,
            )
        }

    return WeatherData(
        current = current,
        hourly = hourly,
        daily = daily,
        timezone = String.format(Locale.US, "UTC+%02d:00", CHINA_UTC_OFFSET_SECONDS / 3600),
        utcOffsetSeconds = CHINA_UTC_OFFSET_SECONDS,
        source = WeatherSource.TENCENT,
        attributions = emptyList(),
    )
}

private fun parseTencentDate(value: String?): LocalDate? =
    value?.trim()?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

/** 腾讯只给到当天 AQI（国标），没有污染物浓度与逐小时数据 */
fun TencentWeatherResponse.toAirData(): AirData? {
    val body = data ?: return null
    val today = parseCompactTime(body.observe?.updateTime)?.toLocalDate() ?: LocalDate.now()
    val day = body.forecastDaily.entriesOf()
        .decodeDays()
        .firstOrNull { parseTencentDate(it.time) == today }
        ?: return null
    val aqi = day.aqi?.takeIf { it > 0 } ?: return null
    return AirData(
        updatedAt = null,
        aqi = aqi,
        pm25 = null,
        pm10 = null,
        ozone = null,
        nitrogenDioxide = null,
        sulphurDioxide = null,
        carbonMonoxide = null,
        hourly = emptyList(),
        utcOffsetSeconds = CHINA_UTC_OFFSET_SECONDS,
        source = WeatherSource.TENCENT,
        aqiStandard = AqiStandard.CN,
        attributions = emptyList(),
    )
}
