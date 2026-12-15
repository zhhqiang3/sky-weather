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

/** 单个城市页的缓存快照 */
@Serializable
data class CachedPage(
    val city: CachedCity,
    val usingDeviceLocation: Boolean = false,
    val isManualCity: Boolean = false,
    val forecast: ForecastResponse? = null,
    val airQuality: AirQualityResponse? = null,
    val savedAtMs: Long = 0L,
)

/** 缓存会话：多城市 + 当前停留的页码 */
@Serializable
data class CachedSession(
    val pages: List<CachedPage> = emptyList(),
    val activeIndex: Int = 0,
)

/** 1.x 的单城市缓存结构，仅用于读取旧数据做迁移 */
@Serializable
private data class LegacySession(
    val city: CachedCity? = null,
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

    /** 城市是否指同一个地点：同名同归属，且坐标几乎重合 */
    fun sameCity(a: City, b: City): Boolean =
        a.name.trim() == b.name.trim() &&
            a.region?.trim().orEmpty() == b.region?.trim().orEmpty() &&
            kotlin.math.abs(a.latitude - b.latitude) < 0.001 &&
            kotlin.math.abs(a.longitude - b.longitude) < 0.001
}

/**
 * 本地持久化缓存：
 * 1. 记录多城市各自的天气与空气质量快照，冷启动时立即展示，避免白屏等待；
 * 2. 持久化当前停留的城市与地区搜索历史（最多 16 条）；
 * 3. 持久化主题模式。
 */
class WeatherCache(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    fun loadSession(): CachedSession? {
        val rawV2 = prefs.getString(KEY_SESSION_V2, null)
        if (rawV2 != null) {
            return runCatching { json.decodeFromString<CachedSession>(rawV2) }.getOrNull()
        }
        return migrateLegacySession()
    }

    fun saveSession(session: CachedSession) {
        val raw = runCatching { json.encodeToString(session) }.getOrNull() ?: return
        prefs.edit().putString(KEY_SESSION_V2, raw).apply()
    }

    /** 1.x → 2.x：把单城市缓存转成只有一页的城市列表，随后删除旧键 */
    private fun migrateLegacySession(): CachedSession? {
        val raw = prefs.getString(KEY_SESSION_V1, null) ?: return null
        val legacy = runCatching { json.decodeFromString<LegacySession>(raw) }.getOrNull() ?: return null
        val city = legacy.city ?: return null
        val page = CachedPage(
            city = city,
            usingDeviceLocation = legacy.usingDeviceLocation,
            isManualCity = legacy.isManualCity,
            forecast = legacy.forecast,
            airQuality = legacy.airQuality,
            savedAtMs = legacy.savedAtMs,
        )
        val migrated = CachedSession(pages = listOf(page), activeIndex = 0)
        saveSession(migrated)
        prefs.edit().remove(KEY_SESSION_V1).apply()
        return migrated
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

    fun loadThemeMode(): ThemeMode = ThemeMode.of(prefs.getString(KEY_THEME_MODE, null))

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    companion object {
        private const val PREFS_NAME = "sky_weather_cache"
        private const val KEY_SESSION_V2 = "session_v2"
        private const val KEY_SESSION_V1 = "last_session_v1"
        private const val KEY_SEARCH_HISTORY = "search_history_v1"
        private const val KEY_THEME_MODE = "theme_mode"
    }
}