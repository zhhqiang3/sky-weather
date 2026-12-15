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
import java.util.concurrent.TimeUnit

/** 小组件刷新调度：30 分钟一次周期任务 + 启动时补一次过期刷新 */
object WidgetScheduler {

    private const val REFRESH_INTERVAL_MINUTES = 30L
    private const val ONE_SHOT_NAME = "sky_widget_refresh_now"
    private const val STALE_AFTER_MS = 30 * 60 * 1000L

    fun ensureScheduled(context: Context) {
        val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(
            REFRESH_INTERVAL_MINUTES,
            TimeUnit.MINUTES,
        )
            .setConstraints(networkConstraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WidgetRefreshWorker.UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    /** 从 App 里刷新 / 改城市后立刻同步一次桌面小组件 */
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
     * 启动时补刷：用户可能几天没打开 App，桌面上却还挂着上周的数据。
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