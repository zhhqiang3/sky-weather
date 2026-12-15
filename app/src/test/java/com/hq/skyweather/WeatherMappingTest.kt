package com.hq.skyweather

import com.hq.skyweather.data.AqiLevel
import com.hq.skyweather.data.CachedCity
import com.hq.skyweather.data.CachedPage
import com.hq.skyweather.data.CachedSession
import com.hq.skyweather.data.City
import com.hq.skyweather.data.CityClock
import com.hq.skyweather.data.CityIdentity
import com.hq.skyweather.data.ForecastResponse
import com.hq.skyweather.data.Region
import com.hq.skyweather.data.RegionDirectory
import com.hq.skyweather.data.RegionLevel
import com.hq.skyweather.data.ThemeMode
import com.hq.skyweather.data.WeatherKind
import com.hq.skyweather.data.dto.toWeatherData
import com.hq.skyweather.data.weatherLabel
import com.hq.skyweather.data.windDirectionLabel
import com.hq.skyweather.widget.WeatherChangeDetector
import com.hq.skyweather.widget.WidgetSnapshot
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        // 没有数据时必须是「暂无数据」，不能落回「良」
        assertEquals(AqiLevel.UNKNOWN, AqiLevel.of(null))
        assertEquals("暂无数据", AqiLevel.of(null).label)
        assertEquals(AqiLevel.GOOD, AqiLevel.of(50))
        assertEquals(AqiLevel.MODERATE, AqiLevel.of(51))
        assertEquals(AqiLevel.LIGHT, AqiLevel.of(150))
        assertEquals(AqiLevel.MEDIUM, AqiLevel.of(151))
        assertEquals(AqiLevel.HEAVY, AqiLevel.of(246))
        assertEquals(AqiLevel.SEVERE, AqiLevel.of(301))
    }

    @Test
    fun aqiDarkVariantsAreBrighterThanLightOnes() {
        // 深色主题的 AQI 色必须比浅色版更亮，否则在深底上对比度不足
        AqiLevel.entries.forEach { level ->
            val light = relativeLuminance(level.color)
            val dark = relativeLuminance(level.darkColor)
            assertTrue("${level.label}: 深色变体应更亮", dark >= light)
        }
    }

    private fun relativeLuminance(color: Color): Double {
        fun channel(value: Float): Double {
            val c = value.toDouble()
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    @Test
    fun labelsWindDirection() {
        assertEquals("北风", windDirectionLabel(0.0))
        assertEquals("东风", windDirectionLabel(90.0))
        assertEquals("西南风", windDirectionLabel(225.0))
        assertEquals("北风", windDirectionLabel(359.0))
        assertEquals("—", windDirectionLabel(null))
    }

    @Test
    fun cachedSessionRoundTripsMultipleCities() {
        val forecast = json.decodeFromString<ForecastResponse>(sample)
        val session = CachedSession(
            pages = listOf(
                CachedPage(
                    city = CachedCity("深圳", "南山区", 22.5333, 113.9305),
                    usingDeviceLocation = false,
                    isManualCity = true,
                    forecast = forecast,
                    savedAtMs = 1_700_000_000_000L,
                ),
                CachedPage(
                    city = CachedCity("石家庄", "长安区", 38.04, 114.55),
                    isManualCity = true,
                ),
            ),
            activeIndex = 1,
        )
        val encoded = json.encodeToString(session)
        val decoded = json.decodeFromString<CachedSession>(encoded)

        assertEquals(2, decoded.pages.size)
        assertEquals(1, decoded.activeIndex)
        assertEquals("石家庄", decoded.pages[1].city.name)
        assertNull(decoded.pages[1].forecast)
        assertEquals(0.6, decoded.pages[0].forecast!!.toWeatherData().current.temperature!!, 0.001)
    }

    @Test
    fun sameCityIgnoresTinyCoordinateDrift() {
        val base = City("石家庄", "长安区", 38.0428, 114.5149)
        assertTrue(CityIdentity.sameCity(base, City("石家庄", "长安区", 38.04281, 114.51491)))
        assertFalse(CityIdentity.sameCity(base, City("石家庄", "桥西区", 38.0428, 114.5149)))
        assertFalse(CityIdentity.sameCity(base, City("保定", "竞秀区", 38.87, 115.46)))
        // 坐标漂移不应改变缓存 / 请求用的 Key，否则同一城市会分裂成两条缓存
        assertEquals(
            CityIdentity.key(base),
            CityIdentity.key(City("石家庄", "长安区", 38.04281, 114.51491)),
        )
        assertNotEquals(
            CityIdentity.key(base),
            CityIdentity.key(City("石家庄", "桥西区", 38.0428, 114.5149)),
        )
    }

    @Test
    fun themeModeCyclesAndFallsBackToSystem() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.SYSTEM.next())
        assertEquals(ThemeMode.DARK, ThemeMode.LIGHT.next())
        assertEquals(ThemeMode.SYSTEM, ThemeMode.DARK.next())
        assertEquals(ThemeMode.SYSTEM, ThemeMode.of(null))
        assertEquals(ThemeMode.DARK, ThemeMode.of("DARK"))
    }

    @Test
    fun cityClockShiftsWithUtcOffset() {
        // 东八区与 UTC 的「当地现在」应相差 8 小时（允许跨日进位）
        val utc = CityClock.now(0)
        val beijing = CityClock.now(8 * 3600)
        assertEquals(8, java.time.Duration.between(utc, beijing).toHours())
    }

    @Test
    fun changeDetectorOnlyReportsMeaningfulChanges() {
        val base = WidgetSnapshot(
            cityName = "深圳",
            cityRegion = "南山区",
            temperature = 20,
            weatherCode = 0,
            weatherLabel = "晴",
            aqi = 60,
            aqiLabel = "良",
        )

        // 首次拿到数据没有基线，不推送
        assertNull(WeatherChangeDetector.detect(null, base))
        // 2℃ 的波动不值得打扰
        assertNull(WeatherChangeDetector.detect(base, base.copy(temperature = 22)))
        // 天气现象变化要推
        val rainy = base.copy(weatherCode = 61, weatherLabel = "小雨")
        assertEquals(listOf("天气转为小雨"), WeatherChangeDetector.detect(base, rainy)!!.reasons)
        // 空气质量跨级要推
        val polluted = base.copy(aqi = 130, aqiLabel = "轻度污染")
        assertTrue(WeatherChangeDetector.detect(base, polluted)!!.reasons.any { it.contains("空气质量") })
        // 温度大幅变化要推
        assertTrue(WeatherChangeDetector.detect(base, base.copy(temperature = 26))!!.reasons.any { it.contains("气温") })
        // 换城市不算「变化」，否则一次定位切换就会白推一条
        assertNull(
            WeatherChangeDetector.detect(
                base,
                base.copy(cityName = "北京", cityRegion = "朝阳区", weatherCode = 3, temperature = 30),
            ),
        )
    }

    @Test
    fun widgetSnapshotFormatsCityTemperatureAndAqi() {
        val city = City("石家庄", "长安区", 38.04, 114.51)
        val snapshot = WidgetSnapshot(
            cityName = city.name,
            cityRegion = city.region,
            temperature = -3,
            high = 4,
            low = -7,
            aqi = 156,
            aqiLabel = "中度污染",
        )
        assertEquals("石家庄 · 长安区", snapshot.cityDisplayName)
        assertEquals("-3°", snapshot.temperatureText)
        assertEquals("最高 4° · 最低 -7°", snapshot.rangeText)
        assertEquals("AQI 156 · 中度污染", snapshot.aqiText)
        // 没有数据时不能显示成 0°，避免给出错误结论
        assertEquals("--°", WidgetSnapshot().temperatureText)
        assertEquals("AQI —", WidgetSnapshot().aqiText)
    }

    @Test
    fun regionDirectorySearchesWithoutProvinceEntries() {
        val regions = listOf(
            Region("广东省", 23.1, 113.2, RegionLevel.PROVINCE, province = "广东省"),
            Region("深圳市", 22.5, 114.0, RegionLevel.CITY, province = "广东省", city = "深圳市"),
            Region("南山区", 22.53, 113.93, RegionLevel.COUNTY, province = "广东省", city = "深圳市"),
        )
        val all = RegionDirectory.search(regions, "")
        assertEquals(listOf("深圳市", "南山区"), all.map { it.name })

        val matched = RegionDirectory.search(regions, "深圳")
        assertEquals(listOf("深圳市", "南山区"), matched.map { it.name })
    }
}