package com.hq.skyweather.ui

import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.City
import com.hq.skyweather.data.Region
import com.hq.skyweather.data.ThemeMode
import com.hq.skyweather.data.WeatherData

/** 默认城市：无定位权限、定位失败且没有任何历史城市时展示 */
val DefaultCity: City = City("深圳", "南山区", 22.5333, 113.9305)

/**
 * 一个城市页的完整状态。多城市（横向滑动）时，每个城市各自持有一份数据与加载状态，
 * 互不影响——在 A 城下拉刷新不会让 B 城出现骨架屏。
 */
data class CityPage(
    val city: City,
    val weather: WeatherData? = null,
    val air: AirData? = null,
    /** 首次加载（无数据可显示） */
    val loading: Boolean = false,
    /** 已有数据时的静默刷新 */
    val syncing: Boolean = false,
    val weatherError: String? = null,
    val airError: String? = null,
    /** 本页城市来自设备定位，而不是手动选择 */
    val usingDeviceLocation: Boolean = false,
    val isManualCity: Boolean = false,
    /** 数据写入缓存的时刻，用于展示「x 分钟前」；0 表示暂无时间戳 */
    val updatedAtMs: Long = 0L,
    /** 数据来自本地缓存，本次启动还没有成功联网刷新过 */
    val fromCache: Boolean = false,
)

data class WeatherUiState(
    val pages: List<CityPage> = listOf(CityPage(city = DefaultCity, loading = true)),
    val activeIndex: Int = 0,
    val locating: Boolean = false,
    val refreshing: Boolean = false,
    val locationDenied: Boolean = false,
    val regionQuery: String = "",
    val regions: List<Region> = emptyList(),
    val regionsLoaded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** 天气提醒总开关（设置页）：打开 App 简报与后台变化提醒共用 */
    val notificationsEnabled: Boolean = true,
    /** 后台自动刷新间隔（小时），0 = 关闭（默认） */
    val backgroundRefreshHours: Int = 0,
) {
    val active: CityPage
        get() = pages.getOrElse(activeIndex) { pages.first() }

    val hasMultipleCities: Boolean
        get() = pages.size > 1
}