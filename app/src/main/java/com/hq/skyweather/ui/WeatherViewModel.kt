package com.hq.skyweather.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.City
import com.hq.skyweather.data.Region
import com.hq.skyweather.data.RegionDirectory
import com.hq.skyweather.data.RegionLevel
import com.hq.skyweather.data.WeatherData
import com.hq.skyweather.data.WeatherRepository
import com.hq.skyweather.location.LocationResolver
import com.hq.skyweather.location.RegionNames
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

class WeatherViewModel(
    private val repository: WeatherRepository = WeatherRepository(),
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherUiState())
    val state: StateFlow<WeatherUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    /** App 启动时调用一次：定位 → 加载城市天气。 */
    fun start(context: Context) {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            _state.update { it.copy(locating = true, loading = true, error = null) }

            val location = if (LocationResolver.hasPermission(context)) {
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

            _state.update {
                it.copy(
                    city = city,
                    locating = false,
                    usingDeviceLocation = location != null,
                    locationDenied = !LocationResolver.hasPermission(context),
                )
            }
            load(showLoading = true)
        }
    }

    fun onLocationPermissionGranted(context: Context) {
        loadJob?.cancel()
        start(context)
    }

    fun refresh() {
        viewModelScope.launch { load(showLoading = false) }
    }

    private suspend fun load(showLoading: Boolean) {
        val city = _state.value.city
        _state.update { it.copy(loading = showLoading, refreshing = true, error = null) }

        val weatherDeferred = viewModelScope.async { runCatching { repository.loadForecast(city) } }
        val airDeferred = viewModelScope.async { runCatching { repository.loadAirQuality(city) } }

        val weatherResult = weatherDeferred.await()
        val airResult = airDeferred.await()

        val weather: WeatherData? = weatherResult.getOrNull()
        val air: AirData? = airResult.getOrNull()
        val error = weatherResult.exceptionOrNull()?.let { describe(it) }
            ?: airResult.exceptionOrNull()?.let { describe(it) }

        _state.update {
            it.copy(
                weather = weather ?: it.weather,
                air = air ?: it.air,
                loading = false,
                refreshing = false,
                error = error,
            )
        }
    }

    private fun describe(error: Throwable): String = when {
        error is java.net.UnknownHostException -> "网络不可用，请检查连接"
        error is java.net.SocketTimeoutException -> "请求超时，请稍后重试"
        else -> error.message?.takeIf { it.isNotBlank() } ?: "加载失败，请稍后重试"
    }

    fun selectCity(city: City) {
        loadJob?.cancel()
        _state.update {
            it.copy(
                city = city,
                usingDeviceLocation = false,
                weather = null,
                air = null,
                loading = true,
                error = null,
                regionQuery = "",
                regionLevel = null,
            )
        }
        loadJob = viewModelScope.launch { load(showLoading = true) }
    }

    fun locateAgain(context: Context) {
        loadJob?.cancel()
        start(context)
    }

    /** 首次进入「选择地区」时把内置坐标表读进内存，之后走缓存。 */
    fun ensureRegions(context: Context) {
        if (_state.value.regionsLoaded) return
        viewModelScope.launch {
            val regions = RegionDirectory.load(context)
            _state.update { it.copy(regions = regions, regionsLoaded = true) }
        }
    }

    fun onRegionQueryChanged(query: String) {
        _state.update { it.copy(regionQuery = query) }
    }

    fun onRegionLevelChanged(level: RegionLevel?) {
        _state.update { it.copy(regionLevel = level) }
    }

    fun onRegionProvinceChanged(province: String?) {
        _state.update { it.copy(regionProvince = province) }
    }

    fun selectRegion(region: Region) {
        selectCity(region.toCity())
    }
}