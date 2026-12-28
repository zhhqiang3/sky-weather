package com.hq.skyweather.data

import com.hq.skyweather.widget.WidgetSnapshot
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 一次天气观测的轻量快照，用来回答「最近半天天气变了多少」。
 *
 * 只存变化检测需要的几个字段：打开 App / 后台刷新成功时各记一条，
 * 保留最近 48 小时，既是 12 小时变化摘要的基线来源，也避免把整份逐小时预报写进本地。
 */
@Serializable
data class WeatherObservation(
    val cityKey: String,
    val atMs: Long,
    val temperature: Int? = null,
    val sky: SkyCondition = SkyCondition.CLOUDY,
    val weatherLabel: String = "—",
    val aqi: Int? = null,
) {
    companion object {
        fun from(
            cityKey: String,
            weather: WeatherData,
            air: AirData?,
            atMs: Long,
        ): WeatherObservation {
            val current = weather.current
            return WeatherObservation(
                cityKey = cityKey,
                atMs = atMs,
                temperature = current.temperature?.roundToInt(),
                sky = current.sky,
                weatherLabel = current.conditionText.takeIf { it.isNotBlank() } ?: current.sky.defaultLabel(),
                aqi = air?.aqi,
            )
        }
    }
}

/**
 * 打开 App 时的天气简报：当前实况（基本信息）+ 近 12 小时变化。
 *
 * 纯函数实现，方便单测覆盖；真正的展示与通知发送在 [com.hq.skyweather.widget.WeatherNotifier]。
 */
object WeatherBriefing {

    /** 「最近半天」= 12 小时 */
    const val WINDOW_MS = 12 * 60 * 60 * 1000L

    /** 距当前不足 30 分钟的记录不算「历史基线」，避免刚刷新完就拿自己和自己比 */
    const val MIN_BASELINE_AGE_MS = 30 * 60 * 1000L

    /** 观测历史最多保留 48 小时 */
    const val MAX_HISTORY_AGE_MS = 48 * 60 * 60 * 1000L

    data class Briefing(
        val title: String,
        /** 当前实况：温度、天气、体感、今日高低温 */
        val basicLine: String,
        /** 空气质量、湿度、风 */
        val detailLine: String,
        /** 近 12 小时变化摘要 */
        val changeLine: String,
        val hasHistory: Boolean,
    ) {
        val fullText: String
            get() = listOf(basicLine, detailLine, changeLine)
                .filter { it.isNotBlank() }
                .joinToString("\n")
    }

    /**
     * 选基线：同一城市、落在 [now - 12h, now - 30min] 内、最接近 12 小时前的那条观测。
     * 没有就返回 null（首次安装 / 隔了很久才打开 App），此时只展示当前实况。
     */
    fun pickBaseline(
        history: List<WeatherObservation>,
        cityKey: String,
        nowMs: Long,
    ): WeatherObservation? = history.asSequence()
        .filter { it.cityKey == cityKey }
        .filter { it.atMs in (nowMs - WINDOW_MS)..(nowMs - MIN_BASELINE_AGE_MS) }
        .minByOrNull { it.atMs }

    fun build(
        snapshot: WidgetSnapshot,
        feelsLikeText: String?,
        humidityText: String?,
        windText: String?,
        baseline: WeatherObservation?,
    ): Briefing {
        val basicParts = mutableListOf<String>()
        basicParts += "现在${snapshot.weatherLabel}，${snapshot.temperatureText}"
        if (!feelsLikeText.isNullOrBlank()) basicParts += "体感 $feelsLikeText"
        if (snapshot.high != null || snapshot.low != null) {
            basicParts += listOfNotNull(
                snapshot.high?.let { "今天最高 $it°" },
                snapshot.low?.let { "最低 $it°" },
            ).joinToString(" ")
        }

        val detailParts = mutableListOf<String>()
        detailParts += snapshot.aqiText
        if (!humidityText.isNullOrBlank()) detailParts += "湿度 $humidityText"
        if (!windText.isNullOrBlank()) detailParts += windText

        val changeLine = if (baseline == null) {
            "这是我记下的第一笔，之后就能告诉你天气变了多少。"
        } else {
            "和半天前比，" + describeChanges(baseline, snapshot) + "。"
        }

        return Briefing(
            title = snapshot.cityDisplayName.ifBlank { "晴空天气" },
            basicLine = basicParts.joinToString(" · "),
            detailLine = detailParts.joinToString(" · "),
            changeLine = changeLine,
            hasHistory = baseline != null,
        )
    }

    private fun describeChanges(base: WeatherObservation, now: WidgetSnapshot): String {
        val parts = mutableListOf<String>()

        val baseTemp = base.temperature
        val nowTemp = now.temperature
        if (baseTemp != null && nowTemp != null) {
            val delta = nowTemp - baseTemp
            parts += when {
                delta == 0 -> "气温没怎么变，还是 $nowTemp°"
                delta > 0 -> "暖和了 $delta°（$baseTemp°→$nowTemp°）"
                else -> "凉了 ${-delta}°（$baseTemp°→$nowTemp°）"
            }
        }

        val nowLabel = now.weatherLabel.takeIf { it.isNotBlank() && it != "—" } ?: now.sky.defaultLabel()
        val baseLabel = base.weatherLabel.takeIf { it.isNotBlank() && it != "—" } ?: base.sky.defaultLabel()
        parts += if (base.sky != now.sky) "天气从${baseLabel}变成了${nowLabel}" else "天气还是$nowLabel"

        val baseAqi = base.aqi
        val nowAqi = now.aqi
        if (baseAqi != null && nowAqi != null) {
            val baseLevel = AqiLevel.of(baseAqi)
            val nowLevel = AqiLevel.of(nowAqi)
            parts += when {
                baseLevel != nowLevel && nowLevel.ordinal > baseLevel.ordinal ->
                    "空气差了些（${baseLevel.label}→${nowLevel.label}）"
                baseLevel != nowLevel -> "空气好转了（${baseLevel.label}→${nowLevel.label}）"
                abs(nowAqi - baseAqi) >= 20 && nowAqi > baseAqi -> "空气稍微差了点（AQI $baseAqi→$nowAqi）"
                abs(nowAqi - baseAqi) >= 20 -> "空气稍微好了点（AQI $baseAqi→$nowAqi）"
                else -> "空气还是${nowLevel.label}"
            }
        }

        return parts.joinToString("，")
    }
}