package com.hq.skyweather.ui

import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.City
import com.hq.skyweather.data.Region
import com.hq.skyweather.data.RegionLevel
import com.hq.skyweather.data.WeatherData

data class WeatherUiState(
    val city: City = City("深圳", "南山区", 22.5333, 113.9305),
    val locating: Boolean = true,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val weather: WeatherData? = null,
    val air: AirData? = null,
    val error: String? = null,
    val locationDenied: Boolean = false,
    val usingDeviceLocation: Boolean = false,
    val savedCities: List<City> = emptyList(),
    val regionQuery: String = "",
    val regionLevel: RegionLevel? = null,
    val regionProvince: String? = null,
    val regions: List<Region> = emptyList(),
    val regionsLoaded: Boolean = false,
)