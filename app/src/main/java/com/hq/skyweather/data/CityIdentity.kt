package com.hq.skyweather.data

/**
 * 城市身份判定。
 *
 * 同一个地名可能出现在不同行政区（同名区县并不罕见），也可能因为坐标精度差异
 * 被当成两个城市，所以身份同时看「名称 + 归属地 + 坐标是否几乎重合」。
 */
object CityIdentity {

    /** 稳定 Key：用于按城市管理请求 Job、原始响应与缓存条目 */
    fun key(city: City): String = buildString {
        append(city.name.trim())
        append('|')
        append(city.region.orEmpty().trim())
        append('|')
        append("%.3f".format(city.latitude))
        append('|')
        append("%.3f".format(city.longitude))
    }

    /** 是否指同一个地点：同名同归属，且坐标几乎重合（约 100m 内） */
    fun sameCity(a: City, b: City): Boolean =
        a.name.trim() == b.name.trim() &&
            a.region.orEmpty().trim() == b.region.orEmpty().trim() &&
            kotlin.math.abs(a.latitude - b.latitude) < 0.001 &&
            kotlin.math.abs(a.longitude - b.longitude) < 0.001
}