package com.hq.skyweather.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * 城市当地时间。
 *
 * Open-Meteo 返回的 `time` 字段已经是城市所在时区的本地时间（`timezone=auto`），
 * 而设备时区未必与城市一致（出差、跨时区城市、用户手动改过时区都会不一致）。
 * 因此所有「现在 / 今天」的判断都要用接口返回的 `utc_offset_seconds` 推算，
 * 不能直接使用 `LocalDateTime.now()`。
 */
object CityClock {

    fun now(utcOffsetSeconds: Int): LocalDateTime =
        LocalDateTime.now(ZoneOffset.UTC).plusSeconds(utcOffsetSeconds.toLong())

    fun today(utcOffsetSeconds: Int): LocalDate = now(utcOffsetSeconds).toLocalDate()
}