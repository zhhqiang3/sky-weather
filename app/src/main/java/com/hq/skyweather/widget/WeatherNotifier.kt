package com.hq.skyweather.widget

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hq.skyweather.MainActivity
import com.hq.skyweather.R

/**
 * 天气变化通知：低打扰设计——单独的低优先级渠道、显著变化才推送、同一内容 3 小时内不重复。
 */
object WeatherNotifier {

    private const val CHANNEL_ID = "weather_updates_v2"
    private const val LEGACY_CHANNEL_ID = "weather_updates"
    private const val NOTIFICATION_ID = 1001
    private const val TAG = "WeatherNotifier"

    /** 任意两条通知之间至少间隔 90 分钟，避免早晚高峰连推 */
    private const val MIN_INTERVAL_MS = 90 * 60 * 1000L

    /** 同一条内容（同城市 + 同天气 + 同 AQI 等级 + 同温度档）3 小时内只推一次 */
    private const val SAME_INFO_COOLDOWN_MS = 3 * 60 * 60 * 1000L

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        // 旧的 IMPORTANCE_LOW 渠道在部分国产 ROM 上会被折叠成静默通知，
        // 用户根本看不到横幅/状态栏图标；渠道创建后重要性不可由代码修改，只能换新 ID 重建。
        manager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "天气变化提醒",
            // DEFAULT 才会弹横幅、响铃；去重规则已经足够严格，不会变成骚扰
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "天气现象、空气质量或气温发生变化时提醒；可在系统设置中改为静默"
            setShowBadge(false)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    /** 数据刷新后调用：满足条件才真正发通知，返回是否已推送 */
    fun notifyIfSignificant(
        context: Context,
        previous: WidgetSnapshot?,
        current: WidgetSnapshot,
    ): Boolean {
        val change = WeatherChangeDetector.detect(previous, current) ?: return false
        if (!hasPermission(context)) {
            Log.i(TAG, "跳过通知：没有通知权限")
            return false
        }

        val store = WidgetStore(context)
        val now = System.currentTimeMillis()
        val lastAt = store.lastNotifiedAtMs()
        if (now - lastAt < MIN_INTERVAL_MS) {
            Log.i(TAG, "跳过通知：${(now - lastAt) / 60_000} 分钟前刚推过")
            return false
        }
        if (store.lastNotifiedFingerprint() == change.fingerprint &&
            now - lastAt < SAME_INFO_COOLDOWN_MS
        ) {
            Log.i(TAG, "跳过通知：同一条信息 3 小时内推过")
            return false
        }

        ensureChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val body = buildString {
            append(change.summary)
            append(" · ")
            append(current.temperatureText)
            if (current.aqi != null) {
                append(" · ")
                append(current.aqiText)
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_weather)
            .setContentTitle(current.cityDisplayName)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setOnlyAlertOnce(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }.onFailure {
            Log.w(TAG, "通知发送失败", it)
            return false
        }

        store.saveNotified(change.fingerprint, now)
        Log.i(TAG, "已推送通知：${change.summary}")
        return true
    }
}