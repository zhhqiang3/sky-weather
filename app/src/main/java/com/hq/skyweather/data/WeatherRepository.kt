package com.hq.skyweather.data

import com.hq.skyweather.data.dto.toAirData
import com.hq.skyweather.data.dto.toWeatherData

class WeatherRepository(
    private val forecastApi: ForecastApi = ApiFactory.forecastApi,
    private val airApi: AirQualityApi = ApiFactory.airQualityApi,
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
}