package com.hq.skyweather.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CachedCity(
    val name: String,
    val region: String? = null,
    val latitude: Double,
    val longitude: Double,
) {
    fun toCity(): City = City(
        name = name,
        region = region,
        latitude = latitude,
        longitude = longitude,
    )

    companion object {
        fun from(city: City): CachedCity = CachedCity(
            name = city.name,
            region = city.region,
            latitude = city.latitude,
            longitude = city.longitude,
        )
    }
}

@Serializable
data class CachedSession(
    val city: CachedCity,
    val usingDeviceLocation: Boolean = false,
    val isManualCity: Boolean = false,
    val forecast: ForecastResponse? = null,
    val airQuality: AirQualityResponse? = null,
    val savedAtMs: Long = 0L,
)

/**
 * 纯逻辑的搜索历史管理：按名称 + 归属地去重、最近选择的置顶、至多保留 [MAX_ITEMS] 条。
 */
object SearchHistory {
    const val MAX_ITEMS = 16

    fun record(history: List<City>, city: City): List<City> {
        val key = dedupeKey(city)
        val filtered = history.filterNot { dedupeKey(it) == key }
        return (listOf(city) + filtered).take(MAX_ITEMS)
    }

    fun remove(history: List<City>, city: City): List<City> {
        val key = dedupeKey(city)
        return history.filterNot { dedupeKey(it) == key }
    }

    private fun dedupeKey(city: City): String =
        "${city.name.trim()}|${city.region?.trim().orEmpty()}"
}

/**
 * 本地持久化缓存：
 * 1. 记录上次打开的城市、天气与空气质量数据，冷启动时立即展示，避免白屏等待；
 * 2. 持久化地区搜索历史（最多 16 条）。
 */
class WeatherCache(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    fun loadSession(): CachedSession? {
        val raw = prefs.getString(KEY_LAST_SESSION, null) ?: return null
        return runCatching { json.decodeFromString<CachedSession>(raw) }.getOrNull()
    }

    fun saveSession(session: CachedSession) {
        val raw = runCatching { json.encodeToString(session) }.getOrNull() ?: return
        prefs.edit().putString(KEY_LAST_SESSION, raw).apply()
    }

    fun loadSearchHistory(): List<City> {
        val raw = prefs.getString(KEY_SEARCH_HISTORY, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString<List<CachedCity>>(raw)
                .map { it.toCity() }
                .take(SearchHistory.MAX_ITEMS)
        }.getOrDefault(emptyList())
    }

    fun saveSearchHistory(history: List<City>) {
        val payload = history.take(SearchHistory.MAX_ITEMS).map(CachedCity::from)
        val raw = runCatching { json.encodeToString(payload) }.getOrNull() ?: return
        prefs.edit().putString(KEY_SEARCH_HISTORY, raw).apply()
    }

    companion object {
        private const val PREFS_NAME = "sky_weather_cache"
        private const val KEY_LAST_SESSION = "last_session_v1"
        private const val KEY_SEARCH_HISTORY = "search_history_v1"
    }
}
