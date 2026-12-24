package com.hq.skyweather

import android.app.Application
import com.hq.skyweather.data.RegionDirectory
import com.hq.skyweather.widget.WeatherNotifier
import com.hq.skyweather.widget.WidgetScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SkyWeatherApp : Application() {

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // 通知渠道与小组件周期刷新都在启动时对齐，卸载重装后也能自动恢复
        WeatherNotifier.ensureChannel(this)
        WidgetScheduler.ensureScheduled(this)
        WidgetScheduler.refreshIfStale(this)
        // 腾讯兜底要按「省 / 市 / 区」中文名查询，提前把内置行政区坐标表读进内存
        ioScope.launch { RegionDirectory.warmUp(this@SkyWeatherApp) }
    }
}
