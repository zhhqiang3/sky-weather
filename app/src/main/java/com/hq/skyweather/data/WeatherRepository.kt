package com.hq.skyweather.data

import com.hq.skyweather.data.dto.toAirData
import com.hq.skyweather.data.dto.toWeatherData

class WeatherRepository(
    private val forecastApi: ForecastApi = ApiFactory.forecastApi,
    private val airApi: AirQualityApi = ApiFactory.airQualityApi,
    private val geocodingApi: GeocodingApi = ApiFactory.geocodingApi,
) {
    suspend fun loadForecast(city: City): WeatherData =
        fetchForecast(city).first

    suspend fun loadAirQuality(city: City): AirData =
        fetchAirQuality(city).first

    suspend fun fetchForecast(city: City): Pair<WeatherData, ForecastResponse> {
        val raw = forecastApi.forecast(latitude = city.latitude, longitude = city.longitude)
        return raw.toWeatherData() to raw
    }

    suspend fun fetchAirQuality(city: City): Pair<AirData, AirQualityResponse> {
        val raw = airApi.airQuality(latitude = city.latitude, longitude = city.longitude)
        return raw.toAirData() to raw
    }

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