package com.hq.skyweather

import android.app.Application
import com.hq.skyweather.widget.WeatherNotifier
import com.hq.skyweather.widget.WidgetScheduler

class SkyWeatherApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // 通知渠道与小组件周期刷新都在启动时对齐，卸载重装后也能自动恢复
        WeatherNotifier.ensureChannel(this)
        WidgetScheduler.ensureScheduled(this)
        WidgetScheduler.refreshIfStale(this)
    }
}