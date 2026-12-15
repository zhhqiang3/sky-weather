package com.hq.skyweather.widget

import android.content.Context
import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.City
import com.hq.skyweather.data.WeatherData
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * App 前台数据 → 桌面小组件的单向同步口。
 *
 * App 里刷新成功、切换城市、删除城市后调用，让桌面上看到的永远是「和 App 里一致」的那一页；
 * 前台刷新只更新快照不推通知——用户正盯着屏幕，没必要再响一次。
 */
object WidgetBridge {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun publish(
        context: Context,
        city: City,
        weather: WeatherData?,
        air: AirData?,
        updatedAtMs: Long,
    ) {
        if (weather == null && air == null) return
        val appContext = context.applicationContext
        val store = WidgetStore(appContext)
        store.saveSnapshot(
            WidgetSnapshot.from(
                city = city,
                weather = weather,
                air = air,
                updatedAtMs = updatedAtMs,
            ),
        )
        scope.launch {
            runCatching { SkyWidget().updateAll(appContext) }
        }
    }
}