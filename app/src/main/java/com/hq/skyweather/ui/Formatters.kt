package com.hq.skyweather.ui

import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.AqiStandard
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val weekdayNames = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

fun Double?.temperatureText(): String = this?.roundToInt()?.let { "$it°" } ?: "--°"

fun Double?.roundedText(suffix: String = ""): String =
    this?.let { "${it.roundToInt()}$suffix" } ?: "—"

fun Double.roundedText(suffix: String = ""): String = "${roundToInt()}$suffix"

fun Int?.roundedText(suffix: String = ""): String = this?.let { "$it$suffix" } ?: "—"

fun LocalDateTime?.timeText(): String = this?.format(timeFormatter) ?: "—"

fun LocalTime?.timeText(): String = this?.format(timeFormatter) ?: "—"

fun LocalDateTime?.hourText(): String = this?.format(DateTimeFormatter.ofPattern("HH")) ?: "--"

fun LocalDate?.weekdayText(today: LocalDate = LocalDate.now()): String = when {
    this == null -> "—"
    this == today -> "今天"
    this == today.plusDays(1) -> "明天"
    else -> weekdayNames[this.dayOfWeek.value - 1]
}

fun LocalDate?.shortDateText(): String = this?.format(DateTimeFormatter.ofPattern("M月d日")) ?: ""

fun LocalDateTime?.dayPeriodText(): String = when (this?.hour ?: 0) {
    in 5..10 -> "上午"
    in 11..13 -> "中午"
    in 14..17 -> "下午"
    in 18..22 -> "晚上"
    else -> "夜间"
}

fun Int?.aqiText(): String = this?.toString() ?: "—"

/** AQI 口径：主源与腾讯都是国标，Open-Meteo 兜底只有美国标准，必须显式标注 */
fun AirData?.aqiStandardText(): String = "${(this?.aqiStandard ?: AqiStandard.CN).label} AQI 标准"

/** 把时间戳读成人话：刚刚 / 12 分钟前 / 3 小时前 / 2 天前 */
fun ageText(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    if (timestampMs <= 0L) return "刚刚"
    val diff = (nowMs - timestampMs).coerceAtLeast(0L)
    return when {
        diff < 60_000L -> "刚刚"
        diff < 3_600_000L -> "${diff / 60_000L} 分钟前"
        diff < 86_400_000L -> "${diff / 3_600_000L} 小时前"
        else -> "${diff / 86_400_000L} 天前"
    }
}