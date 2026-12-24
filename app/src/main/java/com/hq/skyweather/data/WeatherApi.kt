package com.hq.skyweather.data

import com.hq.skyweather.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.Locale
import java.util.concurrent.TimeUnit

/** 兜底源：Open-Meteo（无需 Key） */
interface ForecastApi {
    @GET("v1/forecast")
    suspend fun forecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = CURRENT_FIELDS,
        @Query("hourly") hourly: String = HOURLY_FIELDS,
        @Query("daily") daily: String = DAILY_FIELDS,
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 7,
        @Query("forecast_hours") forecastHours: Int = 24,
        @Query("temperature_unit") temperatureUnit: String = "celsius",
        @Query("wind_speed_unit") windSpeedUnit: String = "kmh",
    ): ForecastResponse

    companion object {
        const val CURRENT_FIELDS =
            "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation," +
                "weather_code,wind_speed_10m,wind_direction_10m,surface_pressure,visibility"
        const val HOURLY_FIELDS = "temperature_2m,weather_code,precipitation_probability"
        const val DAILY_FIELDS =
            "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset," +
                "uv_index_max,precipitation_probability_max"
    }
}

interface AirQualityApi {
    @GET("v1/air-quality")
    suspend fun airQuality(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "us_aqi,pm10,pm2_5,carbon_monoxide,nitrogen_dioxide,sulphur_dioxide,ozone",
        @Query("hourly") hourly: String = "us_aqi,pm2_5",
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 2,
    ): AirQualityResponse
}

/** 主源：和风天气新版 v1 接口，坐标纬度在前，且最多两位小数 */
interface QWeatherApi {
    @GET("weather/v1/current/{latitude}/{longitude}")
    suspend fun current(
        @Path("latitude") latitude: String,
        @Path("longitude") longitude: String,
        @Query("localTime") localTime: Boolean = true,
        @Query("lang") lang: String = "zh",
    ): QWeatherCurrent

    @GET("weather/v1/hourly/{latitude}/{longitude}")
    suspend fun hourly(
        @Path("latitude") latitude: String,
        @Path("longitude") longitude: String,
        @Query("hours") hours: Int = 24,
        @Query("localTime") localTime: Boolean = true,
        @Query("lang") lang: String = "zh",
    ): QWeatherHourly

    @GET("weather/v1/daily/{latitude}/{longitude}")
    suspend fun daily(
        @Path("latitude") latitude: String,
        @Path("longitude") longitude: String,
        @Query("days") days: Int = 7,
        @Query("localTime") localTime: Boolean = true,
        @Query("lang") lang: String = "zh",
    ): QWeatherDaily

    @GET("airquality/v1/current/{latitude}/{longitude}")
    suspend fun airCurrent(
        @Path("latitude") latitude: String,
        @Path("longitude") longitude: String,
        @Query("lang") lang: String = "zh",
    ): QWeatherAir

    @GET("airquality/v1/hourly/{latitude}/{longitude}")
    suspend fun airHourly(
        @Path("latitude") latitude: String,
        @Path("longitude") longitude: String,
        @Query("lang") lang: String = "zh",
    ): QWeatherAirHourly
}

/** 第三优先级：腾讯天气网页接口，只能按省 / 市 / 区中文名查 */
interface TencentWeatherApi {
    @GET("weather/common")
    suspend fun weather(
        @Query("source") source: String = "pc",
        @Query("weather_type") weatherType: String = "observe|forecast_1h|forecast_24h",
        @Query("province") province: String,
        @Query("city") city: String,
        @Query("county") county: String,
    ): TencentWeatherResponse
}

object ApiFactory {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    private fun client(
        connectSeconds: Long,
        readSeconds: Long,
        callSeconds: Long,
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(connectSeconds, TimeUnit.SECONDS)
        .readTimeout(readSeconds, TimeUnit.SECONDS)
        .callTimeout(callSeconds, TimeUnit.SECONDS)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(
                    HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC },
                )
            }
        }
        .build()

    private val openMeteoClient: OkHttpClient by lazy { client(15, 25, 30) }

    /** 主源要「快」：超时短一点，失败后尽快交给兜底，不让用户盯着骨架屏 */
    private val qweatherClient: OkHttpClient by lazy {
        client(5, 8, 10).newBuilder()
            .addInterceptor { chain ->
                val token = QWeatherAuth.token()
                val request = if (token == null) {
                    chain.request()
                } else {
                    chain.request().newBuilder()
                        .header("Authorization", "Bearer $token")
                        .build()
                }
                chain.proceed(request)
            }
            .build()
    }

    /** 网页接口没有 SLA，超时压到最短，异常立刻落到 Open-Meteo */
    private val tencentClient: OkHttpClient by lazy { client(3, 4, 5) }

    private fun retrofit(baseUrl: String, client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    val forecastApi: ForecastApi by lazy {
        retrofit("https://api.open-meteo.com/", openMeteoClient).create(ForecastApi::class.java)
    }
    val airQualityApi: AirQualityApi by lazy {
        retrofit("https://air-quality-api.open-meteo.com/", openMeteoClient)
            .create(AirQualityApi::class.java)
    }

    /** 凭据缺失（例如 CI 上没配 local.properties）时为 null，直接走兜底 */
    val qweatherApi: QWeatherApi? by lazy {
        if (!QWeatherAuth.isConfigured) {
            null
        } else {
            retrofit("https://${QWeatherAuth.apiHost}/", qweatherClient)
                .create(QWeatherApi::class.java)
        }
    }

    val tencentApi: TencentWeatherApi by lazy {
        retrofit("https://wis.qq.com/", tencentClient).create(TencentWeatherApi::class.java)
    }

    /** 和风要求坐标最多两位小数 */
    fun coordinate(latitude: Double, longitude: Double): Pair<String, String> =
        String.format(Locale.US, "%.2f", latitude) to String.format(Locale.US, "%.2f", longitude)
}
