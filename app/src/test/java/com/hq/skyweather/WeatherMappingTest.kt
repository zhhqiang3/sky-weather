package com.hq.skyweather

import com.hq.skyweather.data.AqiLevel
import com.hq.skyweather.data.ForecastResponse
import com.hq.skyweather.data.WeatherKind
import com.hq.skyweather.data.dto.toWeatherData
import com.hq.skyweather.data.weatherLabel
import com.hq.skyweather.data.windDirectionLabel
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherMappingTest {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }

    private val sample = """
    {
      "latitude": 37.996483,
      "longitude": 114.55645,
      "generationtime_ms": 0.38,
      "utc_offset_seconds": 28800,
      "timezone": "Asia/Shanghai",
      "timezone_abbreviation": "GMT+8",
      "elevation": 68.0,
      "current_units": {"time":"iso8601","interval":"seconds","temperature_2m":"°C","visibility":"m"},
      "current": {
        "time": "2026-12-11T16:15", "interval": 900, "temperature_2m": 0.6,
        "relative_humidity_2m": 63, "apparent_temperature": -2.6, "is_day": 1,
        "precipitation": 0.00, "weather_code": 1, "wind_speed_10m": 1.8,
        "wind_direction_10m": 66, "surface_pressure": 1026.2, "visibility": 14280.00
      },
      "hourly_units": {"time":"iso8601"},
      "hourly": {
        "time": ["2026-12-11T16:00", "2026-12-11T17:00"],
        "temperature_2m": [0.9, -0.5],
        "weather_code": [1, 2],
        "precipitation_probability": [0, 12]
      },
      "daily_units": {"time":"iso8601"},
      "daily": {
        "time": ["2026-12-11", "2026-12-12"],
        "weather_code": [3, 3],
        "temperature_2m_max": [1.2, 1.9],
        "temperature_2m_min": [-4.5, -3.6],
        "sunrise": ["2026-12-11T07:27", "2026-12-12T07:27"],
        "sunset": ["2026-12-11T17:02", "2026-12-12T17:02"],
        "uv_index_max": [2.45, 2.20],
        "precipitation_probability_max": [0, 29]
      }
    }
    """.trimIndent()

    @Test
    fun parsesRealSnapshotValues() {
        val weather = json.decodeFromString<ForecastResponse>(sample).toWeatherData()

        assertEquals("Asia/Shanghai", weather.timezone)
        assertEquals(0.6, weather.current.temperature!!, 0.001)
        assertEquals(-2.6, weather.current.apparentTemperature!!, 0.001)
        assertEquals(63, weather.current.humidity)
        assertEquals(1, weather.current.weatherCode)
        assertEquals(true, weather.current.isDay)
        assertEquals(1026.2, weather.current.pressure!!, 0.001)
        assertNotNull(weather.current.updatedAt)

        assertEquals(2, weather.hourly.size)
        assertEquals(-0.5, weather.hourly[1].temperature!!, 0.001)
        assertEquals(12, weather.hourly[1].precipitationProbability)

        assertEquals(2, weather.daily.size)
        assertEquals(-4.5, weather.daily.first().minTemperature!!, 0.001)
        assertEquals(11, weather.daily.first().date!!.dayOfMonth)
    }

    @Test
    fun handlesEmptySectionsWithoutCrashing() {
        val weather = json.decodeFromString<ForecastResponse>("""{"timezone":"UTC"}""").toWeatherData()
        assertNull(weather.current.temperature)
        assertEquals(0, weather.hourly.size)
        assertEquals(0, weather.daily.size)
    }

    @Test
    fun mapsWmoCodesToChineseLabels() {
        assertEquals("晴", weatherLabel(0))
        assertEquals("多云", weatherLabel(2))
        assertEquals("阴", weatherLabel(3))
        assertEquals("中雨", weatherLabel(63))
        assertEquals("雷阵雨", weatherLabel(95))
        assertEquals("未知", weatherLabel(404))
        assertEquals(WeatherKind.RAIN, WeatherKind.of(61, isDay = true))
        assertEquals(WeatherKind.CLEAR_NIGHT, WeatherKind.of(0, isDay = false))
        assertEquals(WeatherKind.THUNDER, WeatherKind.of(99))
    }

    @Test
    fun mapsAqiToLevels() {
        assertEquals(AqiLevel.GOOD, AqiLevel.of(50))
        assertEquals(AqiLevel.MODERATE, AqiLevel.of(51))
        assertEquals(AqiLevel.LIGHT, AqiLevel.of(150))
        assertEquals(AqiLevel.MEDIUM, AqiLevel.of(151))
        assertEquals(AqiLevel.HEAVY, AqiLevel.of(246))
        assertEquals(AqiLevel.SEVERE, AqiLevel.of(301))
    }

    @Test
    fun labelsWindDirection() {
        assertEquals("北风", windDirectionLabel(0.0))
        assertEquals("东风", windDirectionLabel(90.0))
        assertEquals("西南风", windDirectionLabel(225.0))
        assertEquals("北风", windDirectionLabel(359.0))
        assertEquals("—", windDirectionLabel(null))
    }
}