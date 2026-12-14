package com.hq.skyweather.ui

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

fun LocalDate?.weekdayText(): String = when {
    this == null -> "—"
    this == LocalDate.now() -> "今天"
    this == LocalDate.now().plusDays(1) -> "明天"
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