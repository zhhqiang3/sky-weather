package com.hq.skyweather.widget

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.hq.skyweather.data.WeatherCache
import java.util.concurrent.TimeUnit

/**
 * 小组件 / 后台刷新调度。
 *
 * 后台自动刷新默认关闭（设置页可选 1 / 3 / 5 / 12 / 24 小时）：
 * - 关闭时取消周期任务，不再后台拉取；打开 App、手动刷新、切城市时仍会同步桌面小组件；
 * - 开启后按所选间隔跑周期任务；下次触发时间从选择的那一刻开始算，修改间隔会重新计时。
 */
object WidgetScheduler {

    private const val ONE_SHOT_NAME = "sky_widget_refresh_now"
    private const val STALE_AFTER_MS = 30 * 60 * 1000L

    /**
     * App 启动时对齐调度：读取持久化的设置。
     * - 关闭（默认）：取消历史版本遗留的 30 分钟周期任务；
     * - 开启：已有周期任务保持不动（KEEP），不因每次冷启动重置计时。
     */
    fun syncWithSettings(context: Context) {
        val hours = WeatherCache(context).loadBackgroundRefreshHours()
        val workManager = WorkManager.getInstance(context)
        if (hours <= 0) {
            workManager.cancelUniqueWork(WidgetRefreshWorker.UNIQUE_WORK_NAME)
            return
        }
        enqueuePeriodic(workManager, hours, ExistingPeriodicWorkPolicy.KEEP)
        // 开启后台刷新时，冷启动若快照过期再补刷一次，避免桌面挂着几天前的数据
        refreshIfStale(context)
    }

    /** 用户在设置页修改了后台自动刷新间隔：立即生效，并从现在开始重新计时 */
    fun applyInterval(context: Context, hours: Int) {
        val normalized = WeatherCache.normalizeBackgroundRefreshHours(hours)
        val workManager = WorkManager.getInstance(context)
        if (normalized <= 0) {
            workManager.cancelUniqueWork(WidgetRefreshWorker.UNIQUE_WORK_NAME)
        } else {
            enqueuePeriodic(workManager, normalized, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE)
        }
    }

    private fun enqueuePeriodic(
        workManager: WorkManager,
        hours: Int,
        policy: ExistingPeriodicWorkPolicy,
    ) {
        val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(
            hours.toLong(),
            TimeUnit.HOURS,
        )
            .setConstraints(networkConstraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            WidgetRefreshWorker.UNIQUE_WORK_NAME,
            policy,
            request,
        )
    }

    /** 立刻同步一次桌面小组件（一次性任务，不影响周期任务的计时） */
    fun refreshNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setConstraints(networkConstraints())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            ONE_SHOT_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    /**
     * 启动时补刷：用户可能很久没打开 App，桌面上却还挂着旧数据。
     * 只在快照缺失或超过 30 分钟时补一次，避免每次冷启动都多打一次接口。
     */
    fun refreshIfStale(context: Context) {
        val snapshot = WidgetStore(context).snapshot()
        val age = System.currentTimeMillis() - (snapshot?.updatedAtMs ?: 0L)
        if (snapshot == null || age > STALE_AFTER_MS) {
            refreshNow(context)
        }
    }

    private fun networkConstraints(): Constraints =
        Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
}