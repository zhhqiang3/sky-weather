package com.hq.skyweather.widget

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hq.skyweather.data.AirPayload
import com.hq.skyweather.data.CachedCity
import com.hq.skyweather.data.CachedPage
import com.hq.skyweather.data.CachedSession
import com.hq.skyweather.data.City
import com.hq.skyweather.data.CityIdentity
import com.hq.skyweather.data.ForecastPayload
import com.hq.skyweather.data.ObservationStore
import com.hq.skyweather.data.WeatherCache
import com.hq.skyweather.data.WeatherObservation
import com.hq.skyweather.data.WeatherRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * 定时刷新小组件数据：拉当前城市的天气 + 空气质量，写快照、更新桌面、按需推送变化通知。
 *
 * 后台任务与 App 前台用的是同一套接口与领域模型，但各自持有一份缓存：
 * 后台刷新不依赖 App 是否正在运行，App 打开时也会把最新数据写进同一份快照。
 */
class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        Log.i(TAG, "开始后台刷新（attempt=${runAttemptCount}）")
        val cache = WeatherCache(applicationContext)
        val session = cache.loadSession() ?: return Result.success()
        val activeIndex = session.activeIndex.coerceIn(0, session.pages.lastIndex.coerceAtLeast(0))
        val cachedPage = session.pages.getOrNull(activeIndex) ?: return Result.success()
        val city: City = cachedPage.city.toCity()

        val repository = WeatherRepository()
        val (weatherResult, airResult) = coroutineScope {
            val weather = async { runCatching { repository.fetchForecast(city) } }
            val air = async { runCatching { repository.fetchAirQuality(city) } }
            weather.await() to air.await()
        }

        val weatherPair = weatherResult.getOrNull()
        if (weatherPair == null) {
            weatherResult.exceptionOrNull()?.let { Log.w(TAG, "后台刷新天气失败", it) }
            // 没有天气数据时小组件没有可显示的内容，交给 WorkManager 按退避策略重试
            return if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.success()
        }

        val airPair = airResult.getOrNull()
        val fetchedAt = System.currentTimeMillis()
        val store = WidgetStore(applicationContext)
        // 变化检测基线单独存：App 前台刷新会覆盖展示快照，不能拿它当 previous
        val previous = store.lastObserved() ?: store.snapshot()
        val snapshot = WidgetSnapshot.from(
            city = city,
            weather = weatherPair.first,
            air = airPair?.first,
            updatedAtMs = fetchedAt,
        )
        store.saveSnapshot(snapshot)
        // 后台每次成功刷新都记入观测历史（周期由设置页「后台自动刷新」决定，默认关闭）：
        // 用户下次打开 App 时才能看到「近 12 小时变化」
        ObservationStore(applicationContext).record(
            WeatherObservation.from(
                cityKey = CityIdentity.key(city),
                weather = weatherPair.first,
                air = airPair?.first,
                atMs = fetchedAt,
            ),
        )

        persistToAppCache(cache, session, activeIndex, cachedPage, weatherPair.second, airPair?.second, fetchedAt)

        SkyWidget().updateAll(applicationContext)
        WeatherNotifier.notifyIfSignificant(applicationContext, previous, snapshot)
        // 无论这次是否真的发出通知（被节流、无权限或确实无变化），都把基线推进到当前状态
        store.saveObserved(snapshot)
        Log.i(TAG, "刷新完成 city=${snapshot.cityDisplayName} temp=${snapshot.temperature} sky=${snapshot.sky} aqi=${snapshot.aqi}")
        return Result.success()
    }

    /** 顺手把这次结果写回 App 会话缓存，用户随后打开 App 就是刚拉过的数据 */
    private fun persistToAppCache(
        cache: WeatherCache,
        session: CachedSession,
        activeIndex: Int,
        cachedPage: CachedPage,
        forecast: ForecastPayload,
        airQuality: AirPayload?,
        fetchedAt: Long,
    ) {
        val updatedPages = session.pages.toMutableList().also { pages ->
            pages[activeIndex] = cachedPage.copy(
                city = CachedCity.from(cachedPage.city.toCity()),
                forecast = forecast,
                airQuality = airQuality ?: cachedPage.airQuality,
                savedAtMs = fetchedAt,
            )
        }
        cache.saveSession(CachedSession(pages = updatedPages, activeIndex = activeIndex))
    }

    companion object {
        const val UNIQUE_WORK_NAME = "sky_widget_refresh"
        private const val MAX_ATTEMPTS = 3
        private const val TAG = "WidgetRefresh"
    }
}