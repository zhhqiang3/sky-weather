package com.hq.skyweather.data

import com.hq.skyweather.data.dto.toAirData
import com.hq.skyweather.data.dto.toWeatherData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * 三级数据源：和风天气（主）→ 腾讯天气网页接口（兜底）→ Open-Meteo（最终兜底）。
 *
 * 每一级失败都静默降级，只有最后一层也失败才把异常抛给 UI；
 * 缓存里保存的是「命中源 + 原始 DTO」，所以换源后仍能如实展示数据来源。
 */
class WeatherRepository(
    private val qweatherApi: QWeatherApi? = ApiFactory.qweatherApi,
    private val tencentApi: TencentWeatherApi = ApiFactory.tencentApi,
    private val forecastApi: ForecastApi = ApiFactory.forecastApi,
    private val airQualityApi: AirQualityApi = ApiFactory.airQualityApi,
) {
    suspend fun loadForecast(city: City): WeatherData = fetchForecast(city).first

    suspend fun loadAirQuality(city: City): AirData = fetchAirQuality(city).first

    suspend fun fetchForecast(city: City): Pair<WeatherData, ForecastPayload> {
        qweatherApi?.let { api ->
            val payload = attempt { fetchQWeather(api, city) }?.let {
                ForecastPayload(WeatherSource.QWEATHER, qweather = it)
            }
            payload?.toWeatherData()?.let { return it to payload }
        }

        attempt { fetchTencent(city) }?.let { raw ->
            val payload = ForecastPayload(WeatherSource.TENCENT, tencent = raw)
            payload.toWeatherData()?.let { return it to payload }
        }

        val raw = forecastApi.forecast(city.latitude, city.longitude)
        return raw.toWeatherData() to ForecastPayload(WeatherSource.OPEN_METEO, openMeteo = raw)
    }

    suspend fun fetchAirQuality(city: City): Pair<AirData, AirPayload> {
        qweatherApi?.let { api ->
            val payload = attempt { fetchQWeatherAir(api, city) }?.let {
                AirPayload(WeatherSource.QWEATHER, qweather = it)
            }
            payload?.toAirData()?.let { return it to payload }
        }

        // 腾讯只给当天的国标 AQI，没有污染物与逐小时；拿不到就落 Open-Meteo
        attempt { fetchTencent(city) }?.let { raw ->
            val payload = AirPayload(WeatherSource.TENCENT, tencent = raw)
            payload.toAirData()?.let { return it to payload }
        }

        val raw = airQualityApi.airQuality(city.latitude, city.longitude)
        return raw.toAirData() to AirPayload(WeatherSource.OPEN_METEO, openMeteo = raw)
    }

    private suspend fun fetchQWeather(api: QWeatherApi, city: City): QWeatherForecast? {
        val (latitude, longitude) = ApiFactory.coordinate(city.latitude, city.longitude)
        return coroutineScope {
            val current = async { attempt { api.current(latitude, longitude) } }
            val hourly = async { attempt { api.hourly(latitude, longitude) } }
            val daily = async { attempt { api.daily(latitude, longitude) } }
            val currentBlock = current.await() ?: return@coroutineScope null
            // 逐小时 / 逐日缺一块仍然可用：UI 会隐藏对应区块，而不是整页退回别的源
            QWeatherForecast(
                current = currentBlock,
                hourly = hourly.await(),
                daily = daily.await(),
            )
        }
    }

    private suspend fun fetchQWeatherAir(api: QWeatherApi, city: City): QWeatherAirForecast? {
        val (latitude, longitude) = ApiFactory.coordinate(city.latitude, city.longitude)
        return coroutineScope {
            val current = async { attempt { api.airCurrent(latitude, longitude) } }
            val hourly = async { attempt { api.airHourly(latitude, longitude) } }
            val currentBlock = current.await() ?: return@coroutineScope null
            QWeatherAirForecast(current = currentBlock, hourly = hourly.await())
        }
    }

    /** 腾讯按省 / 市 / 区中文名查询：先用内置行政区坐标表把经纬度映射过去 */
    private suspend fun fetchTencent(city: City): TencentWeatherResponse? {
        val admin = RegionDirectory.nearestAdmin(city.latitude, city.longitude) ?: return null
        return tencentApi.weather(
            province = admin.province,
            city = admin.city,
            county = admin.county,
        )
    }

    /** 失败就当没这一层，但协程取消必须原样抛出 */
    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}
