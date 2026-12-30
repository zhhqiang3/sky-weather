package com.hq.skyweather.data

import kotlin.math.roundToInt

/**
 * 穿衣建议：用体感温度定主调，再叠加风、降水、昼夜温差一句提醒。
 * 纯函数、无 Android 依赖，方便单测；文案延续 v1.4「说人话」的风格。
 */
fun dressAdvice(current: CurrentSnapshot, today: DailyPoint?, aqi: Int? = null): String {
    val feel = current.apparentTemperature ?: current.temperature ?: return "温度数据不全，出门前看一眼窗外再决定穿什么吧。"
    val base = when {
        feel >= 32 -> "热得冒汗，短袖短裤就行，注意防晒补水。"
        feel >= 27 -> "挺暖和的，短袖正好，怕晒可以加件防晒衣。"
        feel >= 22 -> "不冷不热，短袖或薄长袖都舒服。"
        feel >= 17 -> "有点凉，薄外套或长袖衬衫刚好。"
        feel >= 12 -> "凉意明显，毛衣或夹克安排上。"
        feel >= 6 -> "挺冷的，厚外套加长裤，别露脚踝。"
        feel >= 0 -> "冷，羽绒服或厚棉服，帽子围巾也带上。"
        else -> "冻人，羽绒服加保暖内衣，手套帽子全副武装。"
    }
    val extras = mutableListOf<String>()
    when (current.sky) {
        SkyCondition.DRIZZLE, SkyCondition.RAIN -> extras += "出门带把伞"
        SkyCondition.HEAVY_RAIN, SkyCondition.THUNDER -> extras += "雨不小，防水外套和雨伞都带上"
        SkyCondition.SNOW -> extras += "路可能滑，穿防滑的鞋"
        SkyCondition.FOG -> extras += "雾大，穿亮色衣服更显眼"
        else -> Unit
    }
    when {
        aqi != null && aqi > 200 -> extras += "空气重度污染，戴口罩，少在户外久待"
        aqi != null && aqi > 150 -> extras += "空气不太好，敏感的话戴口罩"
    }
    val wind = current.windSpeed
    if (wind != null && wind >= 30) extras += "风挺大，外套选防风的"
    val max = today?.maxTemperature
    val min = today?.minTemperature
    if (max != null && min != null && max - min >= 10) {
        extras += "今天温差 ${(max - min).roundToInt()}°，外套方便穿脱的那种最好"
    }
    return if (extras.isEmpty()) base else base.removeSuffix("。") + "；" + extras.joinToString("，") + "。"
}
