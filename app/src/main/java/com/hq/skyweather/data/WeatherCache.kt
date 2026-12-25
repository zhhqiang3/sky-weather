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
    val forecast: ForecastPayload? = null,
    val airQuality: AirPayload? = null,
    val savedAtMs: Long = 0L,
)

/** 缓存会话：多城市 + 当前停留的页码 */
@Serializable
data class CachedSession(
    val pages: List<CachedPage> = emptyList(),
    val activeIndex: Int = 0,
)

/** 2.x 的缓存结构：天气 / 空气质量直接是 Open-Meteo 的 DTO，仅用于迁移城市列表 */
@Serializable
private data class LegacySessionV2(
    val pages: List<LegacyPageV2> = emptyList(),
    val activeIndex: Int = 0,
)

@Serializable
private data class LegacyPageV2(
    val city: CachedCity,
    val usingDeviceLocation: Boolean = false,
    val isManualCity: Boolean = false,
)

/** 1.x 的单城市缓存结构 */
@Serializable
private data class LegacySessionV1(
    val city: CachedCity? = null,
    val usingDeviceLocation: Boolean = false,
    val isManualCity: Boolean = false,
)

/**
 * 本地持久化缓存：
 * 1. 记录多城市各自的天气与空气质量快照，冷启动时立即展示，避免白屏等待；
 * 2. 持久化当前停留的城市；
 * 3. 持久化主题模式。
 *
 * 缓存里存的是「数据来源 + 原始 DTO」。数据源从 Open-Meteo 换成和风天气后，
 * 旧的 DTO 结构已经解析不了，所以会话键升到 v3：只迁移城市列表，原始数据丢弃重拉。
 */
class WeatherCache(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    fun loadSession(): CachedSession? {
        prefs.getString(KEY_SESSION_V3, null)?.let { raw ->
            runCatching { json.decodeFromString<CachedSession>(raw) }.getOrNull()?.let { return it }
        }
        val migrated = migrateLegacySession() ?: return null
        saveSession(migrated)
        prefs.edit().remove(KEY_SESSION_V2).remove(KEY_SESSION_V1).apply()
        return migrated
    }

    fun saveSession(session: CachedSession) {
        val raw = runCatching { json.encodeToString(session) }.getOrNull() ?: return
        prefs.edit().putString(KEY_SESSION_V3, raw).apply()
    }

    /** 旧缓存只保留「城市列表 + 当前页」，天气数据等联网刷新后重新写入 */
    private fun migrateLegacySession(): CachedSession? {
        val fromV2 = migrateV2(json, prefs.getString(KEY_SESSION_V2, null))
        if (fromV2 != null && fromV2.pages.isNotEmpty()) return fromV2
        val fromV1 = migrateV1(json, prefs.getString(KEY_SESSION_V1, null))
        if (fromV1 != null && fromV1.pages.isNotEmpty()) return fromV1
        return null
    }

    fun loadThemeMode(): ThemeMode = ThemeMode.of(prefs.getString(KEY_THEME_MODE, null))

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    /** 天气提醒总开关：关闭后打开 App 的实况简报与后台变化提醒都不再推送 */
    fun loadNotifyEnabled(): Boolean = prefs.getBoolean(KEY_NOTIFY_ENABLED, true)

    fun saveNotifyEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFY_ENABLED, enabled).apply()
    }

    /** 后台自动刷新间隔（小时）：0 = 关闭（默认）；可选 1 / 3 / 5 / 12 / 24 */
    fun loadBackgroundRefreshHours(): Int =
        normalizeBackgroundRefreshHours(prefs.getInt(KEY_BACKGROUND_REFRESH_HOURS, 0))

    fun saveBackgroundRefreshHours(hours: Int) {
        prefs.edit().putInt(KEY_BACKGROUND_REFRESH_HOURS, normalizeBackgroundRefreshHours(hours)).apply()
    }

    companion object {
        private const val PREFS_NAME = "sky_weather_cache"
        private const val KEY_SESSION_V3 = "session_v3"
        private const val KEY_SESSION_V2 = "session_v2"
        private const val KEY_SESSION_V1 = "last_session_v1"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_NOTIFY_ENABLED = "notify_enabled"
        private const val KEY_BACKGROUND_REFRESH_HOURS = "background_refresh_hours"

        /** 后台自动刷新可选间隔（小时），0 表示默认关闭 */
        val BACKGROUND_REFRESH_OPTIONS: List<Int> = listOf(0, 1, 3, 5, 12, 24)

        /** 非法值（旧版本 / 脏数据）一律回落到 0 = 关闭 */
        fun normalizeBackgroundRefreshHours(hours: Int): Int =
            if (hours in BACKGROUND_REFRESH_OPTIONS) hours else 0

        /** 设置页入口行右侧的状态文案 */
        fun backgroundRefreshLabel(hours: Int): String {
            val normalized = normalizeBackgroundRefreshHours(hours)
            return if (normalized == 0) "已关闭" else "每 $normalized 小时"
        }

        /** 设置弹窗里每个选项的标题 */
        fun backgroundRefreshOptionLabel(hours: Int): String =
            if (normalizeBackgroundRefreshHours(hours) == 0) "关闭" else "每 $hours 小时"

        /** 2.x → 3.x：保留多城市列表，丢弃已无法解析的 Open-Meteo 原始响应 */
        internal fun migrateV2(json: Json, raw: String?): CachedSession? {
            if (raw == null) return null
            val legacy = runCatching { json.decodeFromString<LegacySessionV2>(raw) }.getOrNull() ?: return null
            if (legacy.pages.isEmpty()) return null
            val pages = legacy.pages.map { page ->
                CachedPage(
                    city = page.city,
                    usingDeviceLocation = page.usingDeviceLocation,
                    isManualCity = page.isManualCity,
                )
            }
            return CachedSession(
                pages = pages,
                activeIndex = legacy.activeIndex.coerceIn(0, pages.lastIndex),
            )
        }

        /** 1.x → 3.x：单城市缓存转成只有一页的城市列表 */
        internal fun migrateV1(json: Json, raw: String?): CachedSession? {
            if (raw == null) return null
            val legacy = runCatching { json.decodeFromString<LegacySessionV1>(raw) }.getOrNull() ?: return null
            val city = legacy.city ?: return null
            return CachedSession(
                pages = listOf(
                    CachedPage(
                        city = city,
                        usingDeviceLocation = legacy.usingDeviceLocation,
                        isManualCity = legacy.isManualCity,
                    ),
                ),
                activeIndex = 0,
            )
        }
    }
}
