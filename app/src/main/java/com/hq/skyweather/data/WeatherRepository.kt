package com.hq.skyweather.data

import com.hq.skyweather.data.dto.toAirData
import com.hq.skyweather.data.dto.toWeatherData

class WeatherRepository(
    private val forecastApi: ForecastApi = ApiFactory.forecastApi,
    private val airApi: AirQualityApi = ApiFactory.airQualityApi,
    private val geocodingApi: GeocodingApi = ApiFactory.geocodingApi,
) {
    suspend fun loadForecast(city: City): WeatherData =
        forecastApi.forecast(latitude = city.latitude, longitude = city.longitude).toWeatherData()

    suspend fun loadAirQuality(city: City): AirData =
        airApi.airQuality(latitude = city.latitude, longitude = city.longitude).toAirData()

    suspend fun searchCities(query: String): List<City> =
        geocodingApi.search(query).results.orEmpty().map { result ->
            City(
                name = result.name,
                region = result.admin1 ?: result.admin2,
                latitude = result.latitude,
                longitude = result.longitude,
            )
        }
}