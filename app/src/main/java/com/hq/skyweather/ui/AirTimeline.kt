package com.hq.skyweather.ui

import com.hq.skyweather.data.HourlyAqi
import java.time.LocalDateTime

/**
 * 预报接口会从当天 0 点开始返回小时数据。对外只展示「从现在开始」的部分，
 * 否则趋势图前半段全是已经过去的时间。
 */
fun List<HourlyAqi>.fromNow(now: LocalDateTime = LocalDateTime.now()): List<HourlyAqi> {
    val currentHour = now.withMinute(0).withSecond(0).withNano(0)
    val firstUpcoming = indexOfFirst { it.time == null || !it.time.isBefore(currentHour) }
    return when {
        isEmpty() -> this
        firstUpcoming <= 0 -> this
        else -> drop(firstUpcoming)
    }
}