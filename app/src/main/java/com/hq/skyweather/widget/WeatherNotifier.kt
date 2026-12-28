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
import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.City
import com.hq.skyweather.data.CityIdentity
import com.hq.skyweather.data.ObservationStore
import com.hq.skyweather.data.WeatherBriefing
import com.hq.skyweather.data.WeatherCache
import com.hq.skyweather.data.WeatherData
import com.hq.skyweather.data.windDirectionLabel
import kotlin.math.roundToInt

/**
 * 天气变化通知：低打扰设计——单独的低优先级渠道、显著变化才推送、同一内容 3 小时内不重复。
 */
object WeatherNotifier {

    private const val CHANNEL_ID = "weather_updates_v2"
    private const val LEGACY_CHANNEL_ID = "weather_updates"
    /** 后台「天气显著变化」提醒 */
    private const val NOTIFICATION_ID = 1001
    /** 打开 App 后的「近 12 小时天气简报」，与变化提醒分开，互不覆盖 */
    private const val BRIEFING_NOTIFICATION_ID = 1002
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
        if (!WeatherCache(context).loadNotifyEnabled()) {
            Log.i(TAG, "跳过通知：设置里已关闭天气提醒")
            return false
        }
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

        // 先说发生了什么、该怎么办，数字放第二行当参考，不抢话
        val body = buildString {
            append(change.summary)
            append("。")
            if (change.advice.isNotBlank()) append(change.advice)
            append("\n现在 ${current.temperatureText} ${current.weatherLabel}")
            if (current.aqi != null) append("，${current.aqiText}")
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

    /**
     * 打开 App 后的天气简报：推送「当前实况（基本信息）+ 近 12 小时天气变化」。
     *
     * 与后台变化提醒不同，这条是用户主动打开 App 触发的，不做 90 分钟节流；
     * 但仍尊重设置里的「天气提醒」总开关与系统通知权限。
     * 观测历史由调用方（ViewModel / 后台任务）负责记录，这里只读取基线并发送。
     */
    fun notifyAppOpenBriefing(
        context: Context,
        city: City,
        weather: WeatherData,
        air: AirData?,
        updatedAtMs: Long,
    ): Boolean {
        if (!WeatherCache(context).loadNotifyEnabled()) {
            Log.i(TAG, "跳过打开简报：设置里已关闭天气提醒")
            return false
        }
        if (!hasPermission(context)) {
            Log.i(TAG, "跳过打开简报：没有通知权限")
            return false
        }

        val now = System.currentTimeMillis()
        val cityKey = CityIdentity.key(city)
        val baseline = WeatherBriefing.pickBaseline(
            history = ObservationStore(context).load(),
            cityKey = cityKey,
            nowMs = now,
        )
        val snapshot = WidgetSnapshot.from(city, weather, air, updatedAtMs)
        val current = weather.current
        val briefing = WeatherBriefing.build(
            snapshot = snapshot,
            feelsLikeText = current.apparentTemperature?.let { "${it.roundToInt()}°" },
            humidityText = current.humidity?.let { "$it%" },
            windText = current.windSpeed?.let { "${windDirectionLabel(current.windDirection)} ${it.roundToInt()} km/h" },
            baseline = baseline,
        )

        ensureChannel(context)

        val pending = contentIntent(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_weather)
            .setContentTitle(briefing.title)
            .setContentText(briefing.basicLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(briefing.fullText))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setOnlyAlertOnce(false)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(BRIEFING_NOTIFICATION_ID, notification)
        }.onFailure {
            Log.w(TAG, "打开简报发送失败", it)
            return false
        }

        Log.i(TAG, "已推送打开简报：${briefing.fullText.replace("\n", " | ")}")
        return true
    }

    private fun contentIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}