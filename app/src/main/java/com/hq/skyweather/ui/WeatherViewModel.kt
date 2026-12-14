package com.hq.skyweather.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.AirQualityResponse
import com.hq.skyweather.data.CachedCity
import com.hq.skyweather.data.CachedSession
import com.hq.skyweather.data.City
import com.hq.skyweather.data.ForecastResponse
import com.hq.skyweather.data.Region
import com.hq.skyweather.data.RegionDirectory
import com.hq.skyweather.data.SearchHistory
import com.hq.skyweather.data.WeatherCache
import com.hq.skyweather.data.WeatherData
import com.hq.skyweather.data.WeatherRepository
import com.hq.skyweather.data.dto.toAirData
import com.hq.skyweather.data.dto.toWeatherData
import com.hq.skyweather.location.LocationResolver
import com.hq.skyweather.location.RegionNames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

class WeatherViewModel(
    private val repository: WeatherRepository = WeatherRepository(),
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherUiState())
    val state: StateFlow<WeatherUiState> = _state.asStateFlow()

    private var cache: WeatherCache? = null
    private var lastForecastRaw: ForecastResponse? = null
    private var lastAirRaw: AirQualityResponse? = null
    private var loadJob: Job? = null
    private var started = false

    private fun ensureCache(context: Context): WeatherCache =
        cache ?: WeatherCache(context.applicationContext).also { cache = it }

    /**
     * App 启动入口：
     * 1. 立即恢复上次打开的城市、天气缓存与搜索历史；
     * 2. 若上次是手动选择的城市，保留该城市并后台刷新最新数据；
     * 3. 否则尝试定位当前位置，再拉取最新天气与空气质量。
     */
    fun start(context: Context) {
        if (started) return
        started = true
        val appContext = context.applicationContext
        val weatherCache = ensureCache(appContext)
        restoreFromCache(weatherCache)

        val current = _state.value
        val hasCachedData = current.weather != null

        loadJob = viewModelScope.launch {
            if (current.isManualCity) {
                load(showLoading = !hasCachedData, userPull = false)
                return@launch
            }
            locateAndLoad(appContext, showLoading = !hasCachedData)
        }
    }

    private fun restoreFromCache(weatherCache: WeatherCache) {
        val history = weatherCache.loadSearchHistory()
        val session = weatherCache.loadSession()
        if (session != null) {
            lastForecastRaw = session.forecast
            lastAirRaw = session.airQuality
            val cachedWeather = session.forecast?.toWeatherData()
            val cachedAir = session.airQuality?.toAirData()
            _state.update {
                it.copy(
                    city = session.city.toCity(),
                    usingDeviceLocation = session.usingDeviceLocation,
                    isManualCity = session.isManualCity,
                    weather = cachedWeather,
                    air = cachedAir,
                    loading = cachedWeather == null,
                    searchHistory = history,
                )
            }
        } else if (history.isNotEmpty()) {
            _state.update { it.copy(searchHistory = history) }
        }
    }

    private suspend fun locateAndLoad(context: Context, showLoading: Boolean) {
        val hasPermission = LocationResolver.hasPermission(context)
        _state.update {
            it.copy(
                locating = hasPermission,
                loading = showLoading,
                syncing = !showLoading,
                error = null,
            )
        }

        val location = if (hasPermission) {
            withTimeoutOrNull(7.seconds) {
                runCatching { LocationResolver.lastKnown(context) }.getOrNull()
            }
        } else {
            null
        }

        val city = if (location != null) {
            val (name, region) = RegionNames.nearest(location.latitude, location.longitude)
            City(name, region, location.latitude, location.longitude)
        } else {
            _state.value.city
        }

        val prevCity = _state.value.city
        val cityChanged = prevCity.name != city.name ||
            prevCity.region != city.region ||
            kotlin.math.abs(prevCity.latitude - city.latitude) >= 0.001 ||
            kotlin.math.abs(prevCity.longitude - city.longitude) >= 0.001
        if (cityChanged) {
            lastForecastRaw = null
            lastAirRaw = null
        }

        _state.update {
            it.copy(
                city = city,
                weather = if (cityChanged) null else it.weather,
                air = if (cityChanged) null else it.air,
                locating = false,
                usingDeviceLocation = location != null,
                isManualCity = false,
                locationDenied = !hasPermission,
            )
        }
        load(showLoading = showLoading || cityChanged, userPull = false)
    }

    fun onLocationPermissionGranted(context: Context) {
        val appContext = context.applicationContext
        ensureCache(appContext)
        if (!started) {
            start(appContext)
            return
        }
        // 仅在非手动选城时自动重新定位
        if (!_state.value.isManualCity) {
            loadJob?.cancel()
            loadJob = viewModelScope.launch {
                locateAndLoad(appContext, showLoading = _state.value.weather == null)
            }
        }
    }

    /** 下拉刷新或点击右上角刷新按钮触发 */
    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            load(showLoading = _state.value.weather == null, userPull = true)
        }
    }

    private suspend fun load(showLoading: Boolean, userPull: Boolean) {
        val city = _state.value.city
        _state.update {
            it.copy(
                loading = showLoading,
                refreshing = userPull,
                syncing = !showLoading && !userPull,
                error = null,
            )
        }

        val weatherDeferred = viewModelScope.async { runCatching { repository.fetchForecast(city) } }
        val airDeferred = viewModelScope.async { runCatching { repository.fetchAirQuality(city) } }

        val weatherResult = weatherDeferred.await()
        val airResult = airDeferred.await()

        val weatherPair = weatherResult.getOrNull()
        val airPair = airResult.getOrNull()
        val weather: WeatherData? = weatherPair?.first
        val air: AirData? = airPair?.first

        if (weatherPair != null) lastForecastRaw = weatherPair.second
        if (airPair != null) lastAirRaw = airPair.second

        val error = weatherResult.exceptionOrNull()?.let { describe(it) }
            ?: airResult.exceptionOrNull()?.let { describe(it) }

        _state.update {
            it.copy(
                weather = weather ?: it.weather,
                air = air ?: it.air,
                loading = false,
                refreshing = false,
                syncing = false,
                error = error,
            )
        }

        persistCurrentSession()
    }

    private fun persistCurrentSession() {
        val weatherCache = cache ?: return
        val current = _state.value
        weatherCache.saveSession(
            CachedSession(
                city = CachedCity.from(current.city),
                usingDeviceLocation = current.usingDeviceLocation,
                isManualCity = current.isManualCity,
                forecast = lastForecastRaw,
                airQuality = lastAirRaw,
                savedAtMs = System.currentTimeMillis(),
            ),
        )
    }

    private fun describe(error: Throwable): String = when {
        error is java.net.UnknownHostException -> "网络不可用，请检查连接"
        error is java.net.SocketTimeoutException -> "请求超时，请稍后重试"
        else -> error.message?.takeIf { it.isNotBlank() } ?: "加载失败，请稍后重试"
    }

    fun selectCity(city: City, recordHistory: Boolean = true) {
        loadJob?.cancel()
        val sameCity = _state.value.city.name == city.name &&
            _state.value.city.region == city.region &&
            kotlin.math.abs(_state.value.city.latitude - city.latitude) < 0.001 &&
            kotlin.math.abs(_state.value.city.longitude - city.longitude) < 0.001

        val updatedHistory = if (recordHistory) {
            SearchHistory.record(_state.value.searchHistory, city).also {
                cache?.saveSearchHistory(it)
            }
        } else {
            _state.value.searchHistory
        }

        if (!sameCity) {
            lastForecastRaw = null
            lastAirRaw = null
        }

        _state.update {
            it.copy(
                city = city,
                usingDeviceLocation = false,
                isManualCity = true,
                weather = if (sameCity) it.weather else null,
                air = if (sameCity) it.air else null,
                loading = !sameCity || it.weather == null,
                refreshing = false,
                syncing = sameCity && it.weather != null,
                error = null,
                regionQuery = "",
                searchHistory = updatedHistory,
            )
        }
        persistCurrentSession()
        loadJob = viewModelScope.launch {
            load(showLoading = !sameCity || _state.value.weather == null, userPull = false)
        }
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
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            locateAndLoad(appContext, showLoading = _state.value.weather == null)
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
}
