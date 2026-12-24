package com.hq.skyweather.data

import android.content.Context
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 行政区级别，来自 region.sql 的行政区划代码层级。 */
enum class RegionLevel(val label: String) {
    PROVINCE("省级"),
    CITY("地级市"),
    COUNTY("区 / 县"),
    TOWN("街道 / 镇"),
    ;

    companion object {
        fun of(tier: String?): RegionLevel = when (tier) {
            "province" -> PROVINCE
            "city" -> CITY
            "county" -> COUNTY
            "town" -> TOWN
            else -> COUNTY
        }
    }
}

data class Region(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val level: RegionLevel,
    val province: String? = null,
    val city: String? = null,
) {    fun toCity(): City {
        // 用省 + 市/区 作为副标题，避免只显示一个「南山区」看不出在哪；
        // 副标题与名称相同时（如省级条目「北京市」）留空，避免显示成「北京市 · 北京市」
        val region = when {
            level == RegionLevel.PROVINCE -> province?.takeIf { it != name }
            city != null && city != name -> city
            province != null && province != name -> province
            else -> null
        }
        return City(name = name, region = region, latitude = latitude, longitude = longitude)
    }

    /** 「广东省 · 深圳市」/「北京市」，同名层级去重 */
    val locationLabel: String
        get() = listOfNotNull(province, city)
            .filter { it != name }
            .distinct()
            .joinToString(" · ")

    val coordinateText: String
        get() = "%.2f°%s · %.2f°%s".format(
            kotlin.math.abs(latitude), if (latitude >= 0) "N" else "S",
            kotlin.math.abs(longitude), if (longitude >= 0) "E" else "W",
        )
}

/** 行政区中文名：腾讯天气网页接口只能按省 / 市 / 区名称查询 */
data class AdminArea(
    val province: String,
    val city: String,
    val county: String,
)

@Serializable
private data class RegionDto(
    @SerialName("n") val name: String,
    @SerialName("lat") val lat: Double,
    @SerialName("lng") val lng: Double,
    @SerialName("t") val tier: String? = null,
    @SerialName("p") val province: String? = null,
    @SerialName("c") val city: String? = null,
)

/**
 * 全国省 / 市 / 区县 / 街道镇坐标表，随 APK 打包在 assets 里，离线可用。
 * 数据来源：China_City_Geolocation_List-master/region.sql（3450 条，含行政层级）。
 */
object RegionDirectory {

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * region.sql 里的行政层级占位行，不是真实可定位的地点：
     * 直辖市的「市辖区」、重庆的「县」、省直辖县级行政区划。
     */
    private val placeholderNames = setOf("市辖区", "县", "省直辖县级行政区划")

    @Volatile
    private var cache: List<Region>? = null

    fun load(context: Context): List<Region> {
        cache?.let { return it }
        val text = runCatching {
            context.assets.open("china_regions.json").bufferedReader().use { it.readText() }
        }.getOrNull().orEmpty()
        val parsed = runCatching { json.decodeFromString<List<RegionDto>>(text) }
            .getOrDefault(emptyList())
        val regions = parsed.mapNotNull { dto ->
            // 占位行本身不作为可选地区；它们只用来给下属区县提供「市」这一层归属
            if (dto.name in placeholderNames) return@mapNotNull null
            Region(
                name = dto.name,
                latitude = dto.lat,
                longitude = dto.lng,
                level = RegionLevel.of(dto.tier),
                province = dto.province?.takeIf { it.isNotBlank() },
                city = dto.city?.takeIf { it.isNotBlank() && it !in placeholderNames },
            )
        }
        cache = regions
        return regions
    }

    /** 启动时预热：腾讯兜底需要这张表做「坐标 → 行政区」映射 */
    fun warmUp(context: Context) {
        runCatching { load(context) }
    }

    /**
     * 坐标 → 最近的市 / 区县行政区名。
     *
     * 表还没加载（冷启动未预热）或距离太远（境外 / 海上）时返回 null，
     * 调用方直接跳过腾讯这一层，不要让用户等一个注定失败的请求。
     */
    fun nearestAdmin(
        latitude: Double,
        longitude: Double,
        maxDistanceKm: Double = 60.0,
    ): AdminArea? {
        val regions = cache ?: return null
        val closest = regions
            .asSequence()
            .filter { it.level == RegionLevel.COUNTY || it.level == RegionLevel.CITY }
            .minByOrNull { haversineKm(it.latitude, it.longitude, latitude, longitude) }
            ?: return null
        val distance = haversineKm(closest.latitude, closest.longitude, latitude, longitude)
        if (distance > maxDistanceKm) return null
        val province = closest.province ?: return null
        return AdminArea(
            province = province,
            city = closest.city ?: closest.name,
            county = closest.name,
        )
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
            Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
            Math.sin(dLon / 2) * Math.sin(dLon / 2)
        return earthRadiusKm * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
    }

    /**
     * 搜索：先按关键词过滤，再按「名称完全匹配 → 前缀匹配 → 包含」排序。
     * 空关键词时保持 region.sql 的行政区划代码顺序，默认过滤省级中心点。
     */
    fun search(
        regions: List<Region>,
        query: String,
    ): List<Region> {
        val trimmed = query.trim()
        val candidates = regions.filter { it.level != RegionLevel.PROVINCE }
        if (trimmed.isEmpty()) {
            return candidates
        }
        return candidates
            .filter {
                it.name.contains(trimmed) ||
                    it.city?.contains(trimmed) == true ||
                    it.province?.contains(trimmed) == true
            }
            .sortedWith(
                compareBy(
                    { if (it.name == trimmed) 0 else 1 },
                    { if (it.name.startsWith(trimmed)) 0 else 1 },
                    { if (it.name.contains(trimmed)) 0 else 1 },
                    { it.level.ordinal },
                    { it.name.length },
                    { it.name },
                ),
            )
    }
}