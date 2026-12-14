package com.hq.skyweather.ui

import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.City
import com.hq.skyweather.data.Region
import com.hq.skyweather.data.WeatherData

data class WeatherUiState(
    val city: City = City("深圳", "南山区", 22.5333, 113.9305),
    val locating: Boolean = false,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val syncing: Boolean = false,
    val weather: WeatherData? = null,
    val air: AirData? = null,
    val error: String? = null,
    val locationDenied: Boolean = false,
    val usingDeviceLocation: Boolean = false,
    val isManualCity: Boolean = false,
    val searchHistory: List<City> = emptyList(),
    val regionQuery: String = "",
    val regions: List<Region> = emptyList(),
    val regionsLoaded: Boolean = false,
)
