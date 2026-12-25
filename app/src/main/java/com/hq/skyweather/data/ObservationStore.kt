package com.hq.skyweather.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 观测历史的本地持久化（独立 SharedPreferences 文件，不与会话缓存互相影响）。
 *
 * 每次 App 前台刷新或后台任务成功时追加一条；10 分钟内同一城市的重复刷新只覆盖数值，
 * 不新增时间点。历史最多保留 48 小时 / 240 条。
 */
class ObservationStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    fun load(): List<WeatherObservation> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<WeatherObservation>>(raw) }
            .getOrNull()
            .orEmpty()
    }

    fun record(observation: WeatherObservation): List<WeatherObservation> {
        val history = load().toMutableList()
        val lastSameCity = history.indexOfLast { it.cityKey == observation.cityKey }
        if (lastSameCity >= 0 && observation.atMs - history[lastSameCity].atMs < DEDUP_WINDOW_MS) {
            // 保留原来的时间点，只把数值更新成最新，避免 12 小时窗口里挤满同质记录
            history[lastSameCity] = observation.copy(atMs = history[lastSameCity].atMs)
        } else {
            history += observation
        }
        val cutoff = observation.atMs - WeatherBriefing.MAX_HISTORY_AGE_MS
        val pruned = history
            .filter { it.atMs >= cutoff }
            .sortedBy { it.atMs }
            .takeLast(MAX_ENTRIES)
        runCatching { json.encodeToString(pruned) }
            .getOrNull()
            ?.let { prefs.edit().putString(KEY_HISTORY, it).apply() }
        return pruned
    }

    private companion object {
        const val PREFS_NAME = "sky_weather_history"
        const val KEY_HISTORY = "observations_v1"
        const val DEDUP_WINDOW_MS = 10 * 60 * 1000L
        const val MAX_ENTRIES = 240
    }
}