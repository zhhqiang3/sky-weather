package com.hq.skyweather.ui

import android.content.Context
import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hq.skyweather.data.AirQualityResponse
import com.hq.skyweather.data.CachedCity
import com.hq.skyweather.data.CachedPage
import com.hq.skyweather.data.CachedSession
import com.hq.skyweather.data.City
import com.hq.skyweather.data.ForecastResponse
import com.hq.skyweather.data.Region
import com.hq.skyweather.data.RegionDirectory
import com.hq.skyweather.data.SearchHistory
import com.hq.skyweather.data.ThemeMode
import com.hq.skyweather.data.WeatherCache
import com.hq.skyweather.data.WeatherRepository
import com.hq.skyweather.data.dto.toAirData
import com.hq.skyweather.data.dto.toWeatherData
import com.hq.skyweather.location.LocationResolver
import com.hq.skyweather.location.RegionNames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * 多城市天气状态机。
 *
 * 每个城市（[CityPage]）独立持有数据与加载状态，横向滑动即切换城市；
 * 请求按城市串行化：同一城市的新请求会取消上一次，避免旧结果覆盖新结果。
 */
class WeatherViewModel(
    private val repository: WeatherRepository = WeatherRepository(),
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherUiState())
    val state: StateFlow<WeatherUiState> = _state.asStateFlow()

    private var cache: WeatherCache? = null

    /** 城市 → 进行中的请求任务，按城市取消，互不干扰 */
    private val loadJobs = mutableMapOf<String, Job>()

    /** 城市 → 原始接口响应，用于写入缓存时免去反向映射 */
    private val rawForecast = mutableMapOf<String, ForecastResponse>()
    private val rawAir = mutableMapOf<String, AirQualityResponse>()

    private var started = false

    private fun ensureCache(context: Context): WeatherCache =
        cache ?: WeatherCache(context.applicationContext).also { cache = it }

    private fun cityKey(city: City): String =
        "${city.name}|${city.region.orEmpty()}|${"%.3f".format(city.latitude)}|${"%.3f".format(city.longitude)}"

    /**
     * App 启动入口：
     * 1. 立即恢复所有城市的缓存、当前页与搜索历史；
     * 2. 当前页是手动选城的，直接后台刷新该城市；
     * 3. 否则先尝试定位，再更新定位城市。
     */
    fun start(context: Context) {
        if (started) return
        started = true
        val appContext = context.applicationContext
        val weatherCache = ensureCache(appContext)
        restoreFromCache(weatherCache)
        _state.update { it.copy(themeMode = weatherCache.loadThemeMode()) }

        val active = _state.value.active
        if (active.isManualCity) {
            load(active.city, showLoading = active.weather == null)
            return
        }
        viewModelScope.launch { locateAndLoad(appContext, showLoading = active.weather == null) }
    }

    private fun restoreFromCache(weatherCache: WeatherCache) {
        val history = weatherCache.loadSearchHistory()
        val session = weatherCache.loadSession()
        val pages = session?.pages.orEmpty().map { cached ->
            val city = cached.city.toCity()
            val key = cityKey(city)
            cached.forecast?.let { rawForecast[key] = it }
            cached.airQuality?.let { rawAir[key] = it }
            val weather = cached.forecast?.toWeatherData()
            val air = cached.airQuality?.toAirData()
            CityPage(
                city = city,
                weather = weather,
                air = air,
                loading = weather == null,
                usingDeviceLocation = cached.usingDeviceLocation,
                isManualCity = cached.isManualCity,
                updatedAtMs = cached.savedAtMs,
                // 冷启动先标记为缓存数据，联网成功后才换成实时数据
                fromCache = weather != null || air != null,
            )
        }
        if (pages.isEmpty()) {
            _state.update { it.copy(searchHistory = history) }
            return
        }
        val activeIndex = (session?.activeIndex ?: 0).coerceIn(0, pages.lastIndex)
        _state.update {
            it.copy(pages = pages, activeIndex = activeIndex, searchHistory = history)
        }
    }

    private suspend fun locateAndLoad(context: Context, showLoading: Boolean) {
        val hasPermission = LocationResolver.hasPermission(context)
        _state.update {
            it.copy(locating = hasPermission, locationDenied = !hasPermission)
        }
        if (!hasPermission) {
            _state.update { it.copy(locating = false) }
            loadCurrent(showLoading = showLoading)
            return
        }
        val location = withTimeoutOrNull(12.seconds) {
            runCatching { LocationResolver.lastKnown(context) }.getOrNull()
        }
        applyLocation(location, showLoading)
        _state.update { it.copy(locating = false) }
    }

    private fun applyLocation(location: Location?, showLoading: Boolean) {
        if (location == null) {
            loadCurrent(showLoading = showLoading)
            return
        }
        val (name, region) = RegionNames.nearest(location.latitude, location.longitude)
        val located = City(name, region, location.latitude, location.longitude)
        val pages = _state.value.pages

        val sameCityIndex = pages.indexOfFirst { SearchHistory.sameCity(it.city, located) }
        if (sameCityIndex >= 0) {
            _state.update { state ->
                state.copy(
                    activeIndex = sameCityIndex,
                    pages = state.pages.mapIndexed { index, page ->
                        if (index == sameCityIndex) {
                            page.copy(usingDeviceLocation = true, isManualCity = false)
                        } else {
                            page
                        }
                    },
                )
            }
            val page = _state.value.pages[sameCityIndex]
            load(located, showLoading = showLoading && page.weather == null)
            return
        }

        // 定位城市占据「定位页」的位置；没有定位页时，优先顶掉还在占位的默认城市页
        val locationIndex = pages.indexOfFirst { it.usingDeviceLocation }
        val placeholderIndex = pages.indexOfFirst { !it.isManualCity && !it.usingDeviceLocation }
        val slotIndex = if (locationIndex >= 0) locationIndex else placeholderIndex
        if (slotIndex >= 0) {
            val previous = pages[slotIndex]
            val cityChanged = !SearchHistory.sameCity(previous.city, located)
            if (cityChanged) {
                // 定位城市变了，旧城市的数据与请求都要作废，否则会串数据
                loadJobs.remove(cityKey(previous.city))?.cancel()
                rawForecast.remove(cityKey(previous.city))
                rawAir.remove(cityKey(previous.city))
            }
            _state.update { state ->
                state.copy(
                    activeIndex = slotIndex,
                    pages = state.pages.mapIndexed { index, page ->
                        if (index == slotIndex) {
                            page.copy(
                                city = located,
                                weather = if (cityChanged) null else page.weather,
                                air = if (cityChanged) null else page.air,
                                fromCache = if (cityChanged) false else page.fromCache,
                                updatedAtMs = if (cityChanged) 0L else page.updatedAtMs,
                                usingDeviceLocation = true,
                                isManualCity = false,
                                weatherError = null,
                                airError = null,
                            )
                        } else {
                            page
                        }
                    },
                )
            }
            load(located, showLoading = showLoading || cityChanged)
            return
        }

        val newPage = CityPage(
            city = located,
            loading = true,
            usingDeviceLocation = true,
            isManualCity = false,
        )
        _state.update { state ->
            state.copy(pages = listOf(newPage) + state.pages, activeIndex = 0)
        }
        load(located, showLoading = true)
    }

    fun onLocationPermissionGranted(context: Context) {
        val appContext = context.applicationContext
        ensureCache(appContext)
        if (!started) {
            start(appContext)
            return
        }
        // 手动选城时不因为授权而把城市跳走
        if (!_state.value.active.isManualCity) {
            viewModelScope.launch {
                locateAndLoad(appContext, showLoading = _state.value.active.weather == null)
            }
        }
    }

    /** 下拉刷新 / 右上角刷新按钮：只刷当前城市 */
    fun refresh() {
        loadCurrent(showLoading = false, userPull = true)
    }

    fun refreshAll() {
        val pages = _state.value.pages
        pages.forEachIndexed { index, page ->
            load(page.city, showLoading = false, userPull = index == _state.value.activeIndex)
        }
    }

    private fun loadCurrent(showLoading: Boolean, userPull: Boolean = false) {
        load(_state.value.active.city, showLoading = showLoading, userPull = userPull)
    }

    private fun load(city: City, showLoading: Boolean, userPull: Boolean = false) {
        val key = cityKey(city)
        loadJobs[key]?.cancel()
        loadJobs[key] = viewModelScope.launch {
            mutatePage(key) {
                it.copy(
                    loading = showLoading && it.weather == null,
                    syncing = !showLoading && it.weather != null,
                    weatherError = null,
                    airError = null,
                )
            }
            if (userPull) _state.update { it.copy(refreshing = true) }

            // coroutineScope 让两个请求成为本任务的子协程：取消任务即可真正中断请求
            val (weatherResult, airResult) = coroutineScope {
                val weatherRequest = async { runCatching { repository.fetchForecast(city) } }
                val airRequest = async { runCatching { repository.fetchAirQuality(city) } }
                weatherRequest.await() to airRequest.await()
            }

            val weatherPair = weatherResult.getOrNull()
            val airPair = airResult.getOrNull()
            if (weatherPair != null) rawForecast[key] = weatherPair.second
            if (airPair != null) rawAir[key] = airPair.second
            val fetchedAt = System.currentTimeMillis()
            val success = weatherPair != null || airPair != null

            mutatePage(key) { page ->
                page.copy(
                    weather = weatherPair?.first ?: page.weather,
                    air = airPair?.first ?: page.air,
                    loading = false,
                    syncing = false,
                    weatherError = weatherResult.exceptionOrNull()?.let { describe(it) },
                    airError = airResult.exceptionOrNull()?.let { describe(it) },
                    updatedAtMs = if (success) fetchedAt else page.updatedAtMs,
                    fromCache = if (success) false else page.fromCache,
                )
            }
            _state.update { it.copy(refreshing = false) }
            persist()
        }
    }

    private fun mutatePage(key: String, transform: (CityPage) -> CityPage) {
        _state.update { state ->
            val index = state.pages.indexOfFirst { cityKey(it.city) == key }
            if (index < 0) {
                state
            } else {
                state.copy(
                    pages = state.pages.toMutableList().also { it[index] = transform(it[index]) },
                )
            }
        }
    }

    private fun persist() {
        val weatherCache = cache ?: return
        val current = _state.value
        val pages = current.pages.map { page ->
            val key = cityKey(page.city)
            CachedPage(
                city = CachedCity.from(page.city),
                usingDeviceLocation = page.usingDeviceLocation,
                isManualCity = page.isManualCity,
                forecast = rawForecast[key],
                airQuality = rawAir[key],
                savedAtMs = page.updatedAtMs,
            )
        }
        weatherCache.saveSession(CachedSession(pages = pages, activeIndex = current.activeIndex))
    }

    private fun describe(error: Throwable): String = when {
        error is java.net.UnknownHostException -> "网络不可用，请检查连接"
        error is java.net.SocketTimeoutException -> "请求超时，请稍后重试"
        error is retrofit2.HttpException -> "服务返回 ${error.code()}，请稍后重试"
        else -> error.message?.takeIf { it.isNotBlank() } ?: "加载失败，请稍后重试"
    }

    /** 横向滑动停稳后回调：记录当前页，并给还没有数据的城市补一次请求 */
    fun onCitySettled(index: Int) {
        val pages = _state.value.pages
        if (index !in pages.indices) return
        if (_state.value.activeIndex != index) {
            _state.update { it.copy(activeIndex = index) }
        }
        val page = pages[index]
        // 只有滑到这一页才请求，避免一次启动并发打满所有城市
        if (page.weather == null && !page.loading) {
            load(page.city, showLoading = true)
        }
        persist()
    }

    fun selectCity(city: City, recordHistory: Boolean = true) {
        val current = _state.value
        val history = if (recordHistory) {
            SearchHistory.record(current.searchHistory, city).also { cache?.saveSearchHistory(it) }
        } else {
            current.searchHistory
        }

        val existingIndex = current.pages.indexOfFirst { SearchHistory.sameCity(it.city, city) }
        if (existingIndex >= 0) {
            _state.update { it.copy(activeIndex = existingIndex, searchHistory = history, regionQuery = "") }
            val page = _state.value.pages[existingIndex]
            load(page.city, showLoading = page.weather == null)
            persist()
            return
        }

        // 首页还只是「默认城市占位」时直接替换，避免留下一页永远用不上的深圳
        val onlyPlaceholder = current.pages.size == 1 &&
            !current.pages[0].usingDeviceLocation &&
            !current.pages[0].isManualCity &&
            current.pages[0].weather == null
        if (onlyPlaceholder) {
            val page = CityPage(city = city, isManualCity = true, loading = true)
            _state.update {
                it.copy(pages = listOf(page), activeIndex = 0, searchHistory = history, regionQuery = "")
            }
        } else {
            val newPage = CityPage(city = city, isManualCity = true, loading = true)
            _state.update {
                it.copy(
                    pages = it.pages + newPage,
                    activeIndex = it.pages.size,
                    searchHistory = history,
                    regionQuery = "",
                )
            }
        }
        load(city, showLoading = true)
        persist()
    }

    fun removeCity(city: City) {
        val current = _state.value
        if (current.pages.size <= 1) return
        val index = current.pages.indexOfFirst { SearchHistory.sameCity(it.city, city) }
        if (index < 0) return

        val key = cityKey(city)
        loadJobs.remove(key)?.cancel()
        rawForecast.remove(key)
        rawAir.remove(key)

        val pages = current.pages.filterIndexed { i, _ -> i != index }
        val activeIndex = when {
            current.activeIndex > index -> current.activeIndex - 1
            current.activeIndex == index -> index.coerceAtMost(pages.lastIndex)
            else -> current.activeIndex
        }
        _state.update { it.copy(pages = pages, activeIndex = activeIndex) }
        persist()
    }

    fun removeSearchHistory(city: City) {
        val updated = SearchHistory.remove(_state.value.searchHistory, city)
        cache?.saveSearchHistory(updated)
        _state.update { it.copy(searchHistory = updated) }
    }

    fun clearSearchHistory() {
        cache?.saveSearchHistory(emptyList())
        _state.update { it.copy(searchHistory = emptyList()) }
    }

    fun locateAgain(context: Context) {
        val appContext = context.applicationContext
        ensureCache(appContext)
        viewModelScope.launch {
            locateAndLoad(appContext, showLoading = _state.value.active.weather == null)
        }
    }

    /** 首次进入「选择地区」时把内置坐标表读进内存，之后走缓存。 */
    fun ensureRegions(context: Context) {
        if (_state.value.regionsLoaded) return
        val appContext = context.applicationContext
        ensureCache(appContext)
        viewModelScope.launch {
            val regions = withContext(Dispatchers.IO) { RegionDirectory.load(appContext) }
            _state.update { it.copy(regions = regions, regionsLoaded = true) }
        }
    }

    fun onRegionQueryChanged(query: String) {
        _state.update { it.copy(regionQuery = query) }
    }

    fun selectRegion(region: Region) {
        selectCity(region.toCity(), recordHistory = true)
    }

    fun setThemeMode(mode: ThemeMode) {
        cache?.saveThemeMode(mode)
        _state.update { it.copy(themeMode = mode) }
    }

    fun cycleThemeMode() {
        setThemeMode(_state.value.themeMode.next())
    }
}