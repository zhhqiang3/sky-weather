package com.hq.skyweather

import com.hq.skyweather.data.CurrentSnapshot
import com.hq.skyweather.data.DailyPoint
import com.hq.skyweather.data.dressAdvice
import com.hq.skyweather.data.AqiLevel
import com.hq.skyweather.data.AqiStandard
import com.hq.skyweather.data.CachedCity
import com.hq.skyweather.data.CachedPage
import com.hq.skyweather.data.CachedSession
import com.hq.skyweather.data.City
import com.hq.skyweather.data.CityClock
import com.hq.skyweather.data.CityIdentity
import com.hq.skyweather.data.ForecastPayload
import com.hq.skyweather.data.ForecastResponse
import com.hq.skyweather.data.QWeatherAir
import com.hq.skyweather.data.QWeatherAirForecast
import com.hq.skyweather.data.QWeatherAirHourly
import com.hq.skyweather.data.QWeatherAuth
import com.hq.skyweather.data.QWeatherCurrent
import com.hq.skyweather.data.QWeatherDaily
import com.hq.skyweather.data.QWeatherForecast
import com.hq.skyweather.data.QWeatherHourly
import com.hq.skyweather.data.Region
import com.hq.skyweather.data.RegionDirectory
import com.hq.skyweather.data.RegionLevel
import com.hq.skyweather.data.SkyCondition
import com.hq.skyweather.data.TencentWeatherResponse
import com.hq.skyweather.data.ThemeMode
import com.hq.skyweather.data.UpdateChecker
import com.hq.skyweather.data.WeatherBriefing
import com.hq.skyweather.data.WeatherCache
import com.hq.skyweather.data.WeatherKind
import com.hq.skyweather.data.WeatherObservation
import com.hq.skyweather.data.WeatherSource
import com.hq.skyweather.data.dto.toAirData
import com.hq.skyweather.data.dto.toWeatherData
import com.hq.skyweather.data.weatherLabel
import com.hq.skyweather.data.windDirectionLabel
import com.hq.skyweather.widget.WeatherChangeDetector
import com.hq.skyweather.widget.WidgetSnapshot
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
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

    // ---- 和风天气真实响应（2026-12-23 实测深圳） ----

    private val qweatherCurrent = """
    {
      "metadata": {"tag": "66350e", "attributions": ["https://developer.qweather.com/attribution.html"]},
      "validTime": "2026-12-23T11:15+08:00",
      "condition": {"text": "晴", "code": "100"},
      "temperature": {"value": 19.7, "unit": "°C"},
      "feelsLike": {"value": 18.06, "unit": "°C"},
      "humidity": 0.68,
      "wind": {"direction": {"degree": 79, "compass": "ene"}, "speed": {"value": 4.41, "unit": "m/s"}, "scale": 3},
      "precipitation": {"amount": {"value": 0, "unit": "mm"}, "intensity": {"value": 0, "unit": "mm/h"}, "type": "none"},
      "pressure": {"value": 1022.02, "unit": "hPa"},
      "visibility": {"value": 30030, "unit": "m"},
      "cloudCover": 0.07,
      "uvIndex": 4
    }
    """.trimIndent()

    private val qweatherHourly = """
    {
      "metadata": {"attributions": ["https://developer.qweather.com/attribution.html"]},
      "hours": [
        {
          "forecastTime": "2026-12-23T12:00+08:00",
          "condition": {"text": "晴", "code": "100"},
          "temperature": {"value": 19.11, "unit": "°C"},
          "humidity": 0.74,
          "precipitation": {"amount": {"value": 0, "unit": "mm"}, "type": "none", "probability": 0.12}
        }
      ]
    }
    """.trimIndent()

    private val qweatherDaily = """
    {
      "metadata": {"attributions": ["https://developer.qweather.com/attribution.html"]},
      "days": [
        {
          "forecastStartTime": "2026-12-23T00:00+08:00",
          "forecastEndTime": "2026-12-24T00:00+08:00",
          "astro": {"sunrise": "2026-12-23T07:00+08:00", "sunset": "2026-12-23T17:45+08:00"},
          "temperatureMax": {"value": 19.39, "unit": "°C"},
          "temperatureMin": {"value": 14.58, "unit": "°C"},
          "uvIndexMax": 5,
          "daytime": {
            "condition": {"text": "少云", "code": "102"},
            "precipitation": {"amount": {"value": 0, "unit": "mm"}, "probability": 0.18}
          },
          "nighttime": {"condition": {"text": "晴间多云", "code": "103"}}
        }
      ]
    }
    """.trimIndent()

    @Test
    fun parsesRealSnapshotValues() {
        val weather = json.decodeFromString<ForecastResponse>(sample).toWeatherData()

        assertEquals("Asia/Shanghai", weather.timezone)
        assertEquals(0.6, weather.current.temperature!!, 0.001)
        assertEquals(-2.6, weather.current.apparentTemperature!!, 0.001)
        assertEquals(63, weather.current.humidity)
        assertEquals(SkyCondition.PARTLY_CLOUDY, weather.current.sky)
        assertEquals("晴间多云", weather.current.conditionText)
        assertEquals(true, weather.current.isDay)
        assertEquals(1026.2, weather.current.pressure!!, 0.001)
        assertNotNull(weather.current.updatedAt)
        assertEquals(WeatherSource.OPEN_METEO, weather.source)

        assertEquals(2, weather.hourly.size)
        assertEquals(-0.5, weather.hourly[1].temperature!!, 0.001)
        assertEquals(12, weather.hourly[1].precipitationProbability)
        assertEquals(SkyCondition.PARTLY_CLOUDY, weather.hourly[1].sky)

        assertEquals(2, weather.daily.size)
        assertEquals(-4.5, weather.daily.first().minTemperature!!, 0.001)
        assertEquals(11, weather.daily.first().date!!.dayOfMonth)
        assertEquals(SkyCondition.CLOUDY, weather.daily.first().sky)
    }

    @Test
    fun handlesEmptySectionsWithoutCrashing() {
        val weather = json.decodeFromString<ForecastResponse>("""{"timezone":"UTC"}""").toWeatherData()
        assertNull(weather.current.temperature)
        assertEquals(0, weather.hourly.size)
        assertEquals(0, weather.daily.size)
    }

    @Test
    fun qweatherConvertsUnitsAndOffsets() {
        val forecast = QWeatherForecast(
            current = json.decodeFromString<QWeatherCurrent>(qweatherCurrent),
            hourly = json.decodeFromString<QWeatherHourly>(qweatherHourly),
            daily = json.decodeFromString<QWeatherDaily>(qweatherDaily),
        )
        val weather = forecast.toWeatherData()!!

        assertEquals(WeatherSource.QWEATHER, weather.source)
        assertEquals(SkyCondition.CLEAR, weather.current.sky)
        assertEquals("晴", weather.current.conditionText)
        assertTrue(weather.current.isDay)
        // 湿度 0.68 → 68%
        assertEquals(68, weather.current.humidity)
        // 风速 4.41 m/s → 15.876 km/h
        assertEquals(15.876, weather.current.windSpeed!!, 0.001)
        assertEquals(79.0, weather.current.windDirection!!, 0.001)
        assertEquals(1022.02, weather.current.pressure!!, 0.001)
        assertEquals(30030.0, weather.current.visibility!!, 0.001)
        // 带偏移的时间按城市本地时间解析，偏移量用于推算「城市当地的现在」
        assertEquals(28800, weather.utcOffsetSeconds)
        assertEquals("UTC+08:00", weather.timezone)
        assertEquals(11, weather.current.updatedAt!!.hour)
        assertEquals(15, weather.current.updatedAt!!.minute)

        assertEquals(1, weather.hourly.size)
        assertEquals(19.11, weather.hourly[0].temperature!!, 0.001)
        // 降水概率 0.12 → 12%
        assertEquals(12, weather.hourly[0].precipitationProbability)

        val today = weather.daily.first()
        assertEquals(23, today.date!!.dayOfMonth)
        assertEquals(SkyCondition.PARTLY_CLOUDY, today.sky)
        assertEquals(19.39, today.maxTemperature!!, 0.001)
        assertEquals(14.58, today.minTemperature!!, 0.001)
        assertEquals(7, today.sunrise!!.hour)
        assertEquals(45, today.sunset!!.minute)
        assertEquals(5.0, today.uvIndex!!, 0.001)
        assertEquals(18, today.precipitationProbability)

        // 和风要求原样展示署名
        assertTrue(weather.attributions.contains("https://developer.qweather.com/attribution.html"))
    }

    @Test
    fun qweatherNightCodeMarksNight() {
        val night = qweatherCurrent.replace("\"code\": \"100\"", "\"code\": \"150\"")
        val current = json.decodeFromString<QWeatherCurrent>(night)
        val weather = QWeatherForecast(current = current).toWeatherData()!!
        assertFalse(weather.current.isDay)
        assertEquals(SkyCondition.CLEAR, weather.current.sky)
        assertEquals(WeatherKind.CLEAR_NIGHT, weather.current.sky.kind(weather.current.isDay))
    }

    @Test
    fun qweatherAirUsesChinaStandardAndConvertsConcentration() {
        val air = json.decodeFromString<QWeatherAir>(
            """
            {
              "metadata": {"attributions": ["https://developer.qweather.com/attribution.html"]},
              "indexes": [
                {"code": "cn-mee", "name": "AQI (CN)", "aqi": 41, "level": "1", "category": "优"}
              ],
              "pollutants": [
                {"code": "pm2p5", "concentration": {"value": 25.0, "unit": "μg/m³"}},
                {"code": "pm10", "concentration": {"value": 41.0, "unit": "μg/m³"}},
                {"code": "no2", "concentration": {"value": 36.0, "unit": "μg/m³"}},
                {"code": "o3", "concentration": {"value": 25.0, "unit": "μg/m³"}},
                {"code": "so2", "concentration": {"value": 6.0, "unit": "μg/m³"}},
                {"code": "co", "concentration": {"value": 0.9, "unit": "mg/m³"}}
              ]
            }
            """.trimIndent(),
        )
        val hourly = json.decodeFromString<QWeatherAirHourly>(
            """
            {"hours": [
              {"forecastTime": "2026-12-23T12:00+08:00", "indexes": [{"code": "cn-mee", "aqi": 71}], "pollutants": []}
            ]}
            """.trimIndent(),
        )
        val data = QWeatherAirForecast(current = air, hourly = hourly).toAirData()!!

        assertEquals(AqiStandard.CN, data.aqiStandard)
        assertEquals(WeatherSource.QWEATHER, data.source)
        assertEquals(41, data.aqi)
        assertEquals(25.0, data.pm25!!, 0.001)
        // CO 0.9 mg/m³ → 900 μg/m³
        assertEquals(900.0, data.carbonMonoxide!!, 0.001)
        assertEquals(1, data.hourly.size)
        assertEquals(71, data.hourly[0].aqi)
        assertEquals(28800, data.utcOffsetSeconds)
    }

    @Test
    fun qweatherGasConcentrationsConvertFromPpbAndPpm() {
        val air = json.decodeFromString<QWeatherAir>(
            """
            {
              "indexes": [{"code": "us-epa", "aqi": 46}],
              "pollutants": [
                {"code": "no2", "concentration": {"value": 6.77, "unit": "ppb"}},
                {"code": "o3", "concentration": {"value": 20.0, "unit": "ppb"}},
                {"code": "co", "concentration": {"value": 0.25, "unit": "ppm"}}
              ]
            }
            """.trimIndent(),
        )
        val data = QWeatherAirForecast(current = air).toAirData()!!

        // 境外没有 cn-mee，退回本地 AQI 时必须标注美国标准
        assertEquals(AqiStandard.US, data.aqiStandard)
        assertEquals(12.728, data.nitrogenDioxide!!, 0.01)
        assertEquals(39.26, data.ozone!!, 0.01)
        assertEquals(286.25, data.carbonMonoxide!!, 0.01)
    }

    @Test
    fun tencentFallbackKeepsAvailableFields() {
        val raw = json.decodeFromString<TencentWeatherResponse>(
            """
            {
              "status": 200,
              "data": {
                "observe": {
                  "degree": "21", "humidity": "64", "precipitation": "0", "pressure": "1014",
                  "update_time": "202612231130", "weather": "晴", "weather_code": "00",
                  "wind_direction_name": "东北风",
                  "weather_pag": "https://mat1.gtimg.com/qqcdn/xw/tianqi/pag/baitian/beijing/00.pag"
                },
                "forecast_1h": {
                  "0": {"degree": "18", "update_time": "20261223120000", "weather": "多云", "weather_code": "01"},
                  "1": {"degree": "20", "update_time": "20261223130000", "weather": "多云", "weather_code": "01"}
                },
                "forecast_24h": {
                  "0": {"time": "2026-12-22", "day_weather_code": "02", "min_degree": "12", "max_degree": "18", "aqi": 30},
                  "1": {"time": "2026-12-23", "day_weather_code": "07", "min_degree": "15", "max_degree": "22", "aqi": 46},
                  "2": {"time": "2026-12-24", "day_weather_code": "01", "min_degree": "16", "max_degree": "20", "aqi": 43}
                }
              }
            }
            """.trimIndent(),
        )
        val weather = raw.toWeatherData()!!

        assertEquals(WeatherSource.TENCENT, weather.source)
        assertEquals(21.0, weather.current.temperature!!, 0.001)
        assertEquals(64, weather.current.humidity)
        assertEquals(1014.0, weather.current.pressure!!, 0.001)
        assertEquals(45.0, weather.current.windDirection!!, 0.001)
        assertEquals(SkyCondition.CLEAR, weather.current.sky)
        assertEquals("晴", weather.current.conditionText)
        assertTrue(weather.current.isDay)
        assertEquals(8 * 3600, weather.utcOffsetSeconds)

        assertEquals(2, weather.hourly.size)
        assertEquals(20.0, weather.hourly[1].temperature!!, 0.001)

        // 昨天的数据要被过滤掉
        assertEquals(2, weather.daily.size)
        assertEquals(23, weather.daily[0].date!!.dayOfMonth)
        assertEquals(SkyCondition.RAIN, weather.daily[0].sky)

        val air = raw.toAirData()!!
        assertEquals(46, air.aqi)
        assertEquals(AqiStandard.CN, air.aqiStandard)
        assertEquals(WeatherSource.TENCENT, air.source)
    }

    @Test
    fun mapsWeatherCodesToChineseLabels() {
        assertEquals("晴", weatherLabel(0))
        assertEquals("多云", weatherLabel(2))
        assertEquals("阴", weatherLabel(3))
        assertEquals("中雨", weatherLabel(63))
        assertEquals("雷阵雨", weatherLabel(95))
        assertEquals("未知", weatherLabel(404))
        assertEquals(WeatherKind.RAIN, SkyCondition.ofWmo(61).kind(isDay = true))
        assertEquals(WeatherKind.CLEAR_NIGHT, SkyCondition.ofWmo(0).kind(isDay = false))
        assertEquals(WeatherKind.THUNDER, SkyCondition.ofWmo(99).kind(isDay = true))
    }

    @Test
    fun mapsQWeatherConditionCodesToSkyConditions() {
        assertEquals(SkyCondition.CLEAR, SkyCondition.ofQWeather("100"))
        assertEquals(SkyCondition.CLEAR, SkyCondition.ofQWeather("150"))
        assertEquals(SkyCondition.PARTLY_CLOUDY, SkyCondition.ofQWeather("102"))
        assertEquals(SkyCondition.CLOUDY, SkyCondition.ofQWeather("104"))
        assertEquals(SkyCondition.RAIN, SkyCondition.ofQWeather("305"))
        assertEquals(SkyCondition.HEAVY_RAIN, SkyCondition.ofQWeather("307"))
        assertEquals(SkyCondition.THUNDER, SkyCondition.ofQWeather("302"))
        assertEquals(SkyCondition.SNOW, SkyCondition.ofQWeather("400"))
        assertEquals(SkyCondition.FOG, SkyCondition.ofQWeather("501"))
        assertEquals(SkyCondition.DRIZZLE, SkyCondition.ofQWeather("309"))
        // 未知 / 缺省不能崩，按阴天兜底
        assertEquals(SkyCondition.CLOUDY, SkyCondition.ofQWeather(null))
        assertEquals(SkyCondition.CLOUDY, SkyCondition.ofQWeather("999"))
    }

    @Test
    fun mapsTencentConditionCodes() {
        assertEquals(SkyCondition.CLEAR, SkyCondition.ofTencent("00"))
        assertEquals(SkyCondition.PARTLY_CLOUDY, SkyCondition.ofTencent("01"))
        assertEquals(SkyCondition.RAIN, SkyCondition.ofTencent("07"))
        assertEquals(SkyCondition.HEAVY_RAIN, SkyCondition.ofTencent("09"))
        assertEquals(SkyCondition.THUNDER, SkyCondition.ofTencent("04"))
        assertEquals(SkyCondition.SNOW, SkyCondition.ofTencent("14"))
        assertEquals(SkyCondition.FOG, SkyCondition.ofTencent("18"))
    }

    @Test
    fun signsEd25519LikeRfc8032TestVector() {
        // RFC 8032 §7.1 TEST 1：空消息 + 官方私钥 → 官方签名
        val seed = hex("9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60")
        val expected = hex(
            "e5564300c360ac729086e2cc806e828a84877f1eb8e5d974d873e065224901555fb8821590a33bacc" +
                "61e39701cf9b46bd25bf5f0595bbe24655141438e7a100b",
        )
        assertArrayEquals(expected, QWeatherAuth.signMessage(seed, ByteArray(0)))
    }

    @Test
    fun buildsJwtWithKidAndClaims() {
        val seed = ByteArray(32) { it.toByte() }
        val token = QWeatherAuth.sign(
            seed = seed,
            keyId = "KID1",
            developerId = "QDEV",
            projectId = "PROJ",
            issuedAtSeconds = 100,
            expiresAtSeconds = 1000,
        )
        val parts = token.split(".")
        assertEquals(3, parts.size)
        val header = String(java.util.Base64.getUrlDecoder().decode(parts[0]))
        val payload = String(java.util.Base64.getUrlDecoder().decode(parts[1]))
        assertEquals("""{"alg":"EdDSA","kid":"KID1"}""", header)
        assertTrue(payload.contains(""""iss":"QDEV""""))
        assertTrue(payload.contains(""""sub":"PROJ""""))
        assertTrue(payload.contains(""""iat":100"""))
        assertTrue(payload.contains(""""exp":1000"""))
    }

    private fun hex(value: String): ByteArray =
        value.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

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
                    forecast = ForecastPayload(WeatherSource.OPEN_METEO, openMeteo = forecast),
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
        assertEquals(0.6, decoded.pages[0].forecast!!.toWeatherData()!!.current.temperature!!, 0.001)
        assertEquals(WeatherSource.OPEN_METEO, decoded.pages[0].forecast!!.source)
    }

    @Test
    fun cacheMigrationKeepsCitiesAndDropsOldRawData() {
        val legacyV2 = """
        {
          "pages": [
            {
              "city": {"name": "深圳", "region": "南山区", "latitude": 22.5333, "longitude": 113.9305},
              "usingDeviceLocation": true,
              "isManualCity": false,
              "forecast": {"latitude": 22.5, "longitude": 113.9, "timezone": "Asia/Shanghai", "current": {"temperature_2m": 20.0}},
              "airQuality": {"latitude": 22.5, "current": {"us_aqi": 40}},
              "savedAtMs": 1700000000000
            },
            {
              "city": {"name": "石家庄", "region": "长安区", "latitude": 38.04, "longitude": 114.55},
              "isManualCity": true
            }
          ],
          "activeIndex": 1
        }
        """.trimIndent()

        val migrated = WeatherCache.migrateV2(json, legacyV2)!!
        assertEquals(2, migrated.pages.size)
        assertEquals(1, migrated.activeIndex)
        assertEquals("深圳", migrated.pages[0].city.name)
        assertTrue(migrated.pages[0].usingDeviceLocation)
        // 旧源（Open-Meteo）的原始 DTO 已不兼容，迁移时丢弃，等下一次联网刷新
        assertNull(migrated.pages[0].forecast)
        assertNull(migrated.pages[0].airQuality)

        val legacyV1 = """
        {
          "city": {"name": "成都", "region": "锦江区", "latitude": 30.57, "longitude": 104.06},
          "isManualCity": true,
          "forecast": {"latitude": 30.5}
        }
        """.trimIndent()
        val migratedV1 = WeatherCache.migrateV1(json, legacyV1)!!
        assertEquals(1, migratedV1.pages.size)
        assertEquals("成都", migratedV1.pages[0].city.name)
        assertNull(migratedV1.pages[0].forecast)

        assertNull(WeatherCache.migrateV2(json, null))
        assertNull(WeatherCache.migrateV2(json, "{}"))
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
            sky = SkyCondition.CLEAR,
            weatherLabel = "晴",
            aqi = 60,
            aqiLabel = "良",
        )

        // 首次拿到数据没有基线，不推送
        assertNull(WeatherChangeDetector.detect(null, base))
        // 2℃ 的波动不值得打扰
        assertNull(WeatherChangeDetector.detect(base, base.copy(temperature = 22)))
        // 天气现象变化要推
        val rainy = base.copy(sky = SkyCondition.RAIN, weatherLabel = "小雨")
        val rainyChange = WeatherChangeDetector.detect(base, rainy)!!
        assertEquals(listOf("下起雨来了"), rainyChange.reasons)
        assertTrue(rainyChange.advice.contains("带把伞"))
        // 空气质量跨级要推
        val polluted = base.copy(aqi = 130, aqiLabel = "轻度污染")
        assertTrue(WeatherChangeDetector.detect(base, polluted)!!.reasons.any { it.contains("空气") })
        // 温度大幅变化要推
        assertTrue(WeatherChangeDetector.detect(base, base.copy(temperature = 26))!!.reasons.any { it.contains("暖和") })
        // 换城市不算「变化」，否则一次定位切换就会白推一条
        assertNull(
            WeatherChangeDetector.detect(
                base,
                base.copy(
                    cityName = "北京",
                    cityRegion = "朝阳区",
                    sky = SkyCondition.CLOUDY,
                    temperature = 30,
                ),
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

    @Test
    fun updateCheckerComparesSemanticVersions() {
        assertTrue(UpdateChecker.isNewer("1.2.5", "1.2.4"))
        assertFalse(UpdateChecker.isNewer("1.2.4", "1.2.4"))
        assertTrue(UpdateChecker.isNewer("v1.10.0", "1.9.9"))
        assertTrue(UpdateChecker.isNewer("2.0", "1.9.9"))
        assertFalse(UpdateChecker.isNewer("1.2.4-beta", "1.2.4"))
        assertFalse(UpdateChecker.isNewer("1.2.3", "1.2.4"))
        assertNull(UpdateChecker.parseVersion("abc"))
    }

    @Test
    fun updateCheckerParsesAtomReleaseAndAssetsWithoutApi() {
        val atom = """
        <?xml version="1.0" encoding="UTF-8"?>
        <feed xmlns="http://www.w3.org/2005/Atom" xml:lang="en-US">
          <title>Release notes from sky-weather</title>
          <entry>
            <id>tag:github.com,2008:Repository/1/v1.3.0-rc1</id>
            <updated>2026-12-27T01:00:00Z</updated>
            <link rel="alternate" type="text/html" href="https://github.com/zhhqiang3/sky-weather/releases/tag/v1.3.0-rc1"/>
            <title>晴空天气 v1.3.0-rc1</title>
            <content type="html">&lt;p&gt;预发布&lt;/p&gt;</content>
          </entry>
          <entry>
            <id>tag:github.com,2008:Repository/2/v1.2.5</id>
            <updated>2026-12-26T01:00:00Z</updated>
            <link rel="alternate" type="text/html" href="https://github.com/zhhqiang3/sky-weather/releases/tag/v1.2.5"/>
            <title>晴空天气 v1.2.5</title>
            <content type="html">&lt;h2&gt;晴空天气 v1.2.5&lt;/h2&gt;
&lt;ul&gt;
&lt;li&gt;新增设置与关于页&lt;/li&gt;
&lt;li&gt;打开 App 推送近 12 小时天气变化&lt;/li&gt;
&lt;/ul&gt;
&lt;p&gt;&lt;strong&gt;安装方式&lt;/strong&gt;：下载附件中的 APK 直接安装&lt;br&gt;
该 APK 使用调试签名&lt;/p&gt;
&lt;p&gt;&lt;strong&gt;SHA-256&lt;/strong&gt;：aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa&lt;/p&gt;</content>
          </entry>
        </feed>
        """.trimIndent()
        val base = UpdateChecker.parseAtomRelease(atom)
        assertNotNull(base)
        assertEquals("1.2.5", base!!.version)
        assertEquals("v1.2.5", base.tagName)
        assertEquals("晴空天气 v1.2.5", base.title)
        assertEquals("2026-12-26", base.publishedDateText)
        assertEquals("https://github.com/zhhqiang3/sky-weather/releases/tag/v1.2.5", base.pageUrl)
        assertEquals(
            listOf("新增设置与关于页", "打开 App 推送近 12 小时天气变化"),
            UpdateChecker.summaryLines(base.notes),
        )
        assertNull(UpdateChecker.parseAtomRelease("not atom"))

        val assetsHtml = """
        <li data-view-component="true" class="Box-row d-flex">
          <a href="/zhhqiang3/sky-weather/releases/download/v1.2.5/SkyWeather-v1.2.5.apk"><span>SkyWeather-v1.2.5.apk</span></a>
          <span>sha256:bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb</span>
          <span>3.00 MB</span>
        </li>
        """.trimIndent()
        val withAssets = UpdateChecker.parseExpandedAssets(assetsHtml, base)
        assertEquals(
            "https://github.com/zhhqiang3/sky-weather/releases/download/v1.2.5/SkyWeather-v1.2.5.apk",
            withAssets.apkUrl,
        )
        assertEquals("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb", withAssets.apkSha256)
        assertEquals("3.0 MB", withAssets.apkSizeText)

        // 附件页请求失败时按固定命名补 APK 地址，SHA-256 从更新说明里兜底提取
        val fallback = UpdateChecker.resolveRelease(base, null)
        assertTrue(fallback.apkUrl!!.endsWith("/releases/download/v1.2.5/SkyWeather-v1.2.5.apk"))
        assertEquals("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", fallback.apkSha256)
    }

    @Test
    fun openBriefingSummarizesLastHalfDayChanges() {
        val hour = 60 * 60 * 1000L
        val now = 1_800_000_000_000L
        val history = listOf(
            // 超过 12 小时，不进窗口
            WeatherObservation("city", now - 13 * hour, 30, SkyCondition.CLEAR, "晴", 30),
            // 最接近 12 小时前的一条：应被选为基线
            WeatherObservation("city", now - 11 * hour, 12, SkyCondition.CLOUDY, "多云", 96),
            WeatherObservation("city", now - 2 * hour, 15, SkyCondition.CLOUDY, "多云", 80),
            // 别的城市不参与
            WeatherObservation("other", now - 11 * hour, 99, SkyCondition.SNOW, "雪", 300),
            // 30 分钟内刚记的，不算历史基线
            WeatherObservation("city", now - 10 * 60 * 1000L, 17, SkyCondition.CLEAR, "晴", 40),
        )
        val baseline = WeatherBriefing.pickBaseline(history, "city", now)
        assertNotNull(baseline)
        assertEquals(now - 11 * hour, baseline!!.atMs)

        val snapshot = WidgetSnapshot(
            cityName = "石家庄",
            cityRegion = "长安区",
            temperature = 18,
            sky = SkyCondition.CLEAR,
            weatherLabel = "晴",
            high = 22,
            low = 11,
            aqi = 42,
            aqiLabel = "优",
        )
        val briefing = WeatherBriefing.build(
            snapshot = snapshot,
            feelsLikeText = "17°",
            humidityText = "45%",
            windText = "东南风 12 km/h",
            baseline = baseline,
        )
        assertEquals("石家庄 · 长安区", briefing.title)
        assertTrue(briefing.hasHistory)
        assertTrue(briefing.basicLine.contains("现在晴，18°"))
        assertTrue(briefing.basicLine.contains("体感 17°"))
        assertTrue(briefing.detailLine.contains("AQI 42 · 优"))
        assertTrue(briefing.detailLine.contains("湿度 45%"))
        assertTrue(briefing.changeLine.contains("暖和了 6°（12°→18°）"))
        assertTrue(briefing.changeLine.contains("天气从多云变成了晴"))
        assertTrue(briefing.changeLine.contains("空气好转了（良→优）"))
        assertTrue(briefing.fullText.contains("和半天前比"))
    }

    @Test
    fun openBriefingWithoutHistoryStillCarriesBasics() {
        val snapshot = WidgetSnapshot(
            cityName = "深圳",
            cityRegion = "南山区",
            temperature = 21,
            sky = SkyCondition.PARTLY_CLOUDY,
            weatherLabel = "多云",
            aqi = 60,
            aqiLabel = "良",
        )
        val briefing = WeatherBriefing.build(snapshot, null, null, null, null)
        assertFalse(briefing.hasHistory)
        assertTrue(briefing.basicLine.contains("现在多云，21°"))
        assertTrue(briefing.changeLine.contains("记下的第一笔"))
        assertNull(WeatherBriefing.pickBaseline(emptyList(), "city", 1_800_000_000_000L))
    }

    @Test
    fun backgroundRefreshOptionsDefaultOffAndFallBackSafely() {
        // 默认关闭，可选 1 / 3 / 5 / 12 / 24 小时
        assertEquals(listOf(0, 1, 3, 5, 12, 24), WeatherCache.BACKGROUND_REFRESH_OPTIONS)
        assertEquals(0, WeatherCache.normalizeBackgroundRefreshHours(-1))
        assertEquals(0, WeatherCache.normalizeBackgroundRefreshHours(2))
        assertEquals(0, WeatherCache.normalizeBackgroundRefreshHours(48))
        assertEquals(1, WeatherCache.normalizeBackgroundRefreshHours(1))
        assertEquals(24, WeatherCache.normalizeBackgroundRefreshHours(24))
        assertEquals("已关闭", WeatherCache.backgroundRefreshLabel(0))
        assertEquals("每 12 小时", WeatherCache.backgroundRefreshLabel(12))
        assertEquals("关闭", WeatherCache.backgroundRefreshOptionLabel(0))
        assertEquals("每 3 小时", WeatherCache.backgroundRefreshOptionLabel(3))
    }

    @Test
    fun dressAdviceFollowsFeelsLikeAndExtras() {
        fun current(feel: Double, sky: SkyCondition = SkyCondition.CLEAR, wind: Double? = 5.0) =
            CurrentSnapshot(null, feel, feel, 50, wind, 90.0, 1013.0, 20.0, 0.0, sky, "晴", true)
        assertTrue(dressAdvice(current(30.0), null).contains("短袖"))
        assertTrue(dressAdvice(current(19.0), null).contains("薄外套"))
        assertTrue(dressAdvice(current(-3.0), null).contains("羽绒服"))
        val rainy = dressAdvice(current(15.0, SkyCondition.RAIN), null)
        assertTrue(rainy.contains("带把伞"))
        assertFalse(rainy.contains("。出门"))
        assertTrue(dressAdvice(current(15.0, wind = 40.0), null).contains("防风"))
        val swing = DailyPoint(null, SkyCondition.CLEAR, 28.0, 15.0, null, null, null, null)
        assertTrue(dressAdvice(current(20.0), swing).contains("温差 13°"))
        assertTrue(dressAdvice(current(-3.0), null, aqi = 237).contains("戴口罩"))
        assertFalse(dressAdvice(current(-3.0), null, aqi = 80).contains("口罩"))
    }
}
