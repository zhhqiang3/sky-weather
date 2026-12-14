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
) {
    fun toCity(): City {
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

    /**
     * 搜索：先按关键词过滤，再按「名称完全匹配 → 前缀匹配 → 包含」排序。
     * 空关键词时保持「省级 → 地级市 → 区县 → 街道」的层级顺序。
     */
    fun search(
        regions: List<Region>,
        query: String,
        level: RegionLevel?,
        province: String? = null,
    ): List<Region> {
        val trimmed = query.trim()
        var filtered = regions
        if (level != null) {
            filtered = filtered.filter { it.level == level }
        } else {
            // 省级只是筛选入口，默认列表不混进省级中心点
            filtered = filtered.filter { it.level != RegionLevel.PROVINCE }
        }
        if (!province.isNullOrBlank()) filtered = filtered.filter { it.province == province }

        if (trimmed.isEmpty()) {
            // 保持 region.sql 的行政区划代码顺序，不做字母排序
            return filtered
        }
        return filtered
            .filter { it.name.contains(trimmed) || it.province?.contains(trimmed) == true }
            .sortedWith(
                compareBy(
                    { if (it.name == trimmed) 0 else 1 },
                    { if (it.name.startsWith(trimmed)) 0 else 1 },
                    { it.level.ordinal },
                    { it.name.length },
                    { it.name },
                ),
            )
    }

    fun provinces(regions: List<Region>): List<String> =
        regions.filter { it.level == RegionLevel.PROVINCE }.map { it.name }

    private val hotNames = listOf(
        "北京市", "上海市", "广州市", "深圳市", "杭州市", "成都市", "重庆市", "武汉市",
        "西安市", "南京市", "天津市", "苏州市", "长沙市", "青岛市", "厦门市", "哈尔滨市", "三亚市", "乌鲁木齐市",
    )

    /** 热门城市：直辖市从省级取，其余优先地级市；都找不到则退回同名前缀的区县。 */
    fun hotCities(regions: List<Region>): List<Region> = hotNames.mapNotNull { hot ->
        regions.firstOrNull { it.name == hot && it.level == RegionLevel.PROVINCE }
            ?: regions.firstOrNull { it.name == hot && it.level == RegionLevel.CITY }
            ?: regions.firstOrNull { it.level == RegionLevel.CITY && it.name.startsWith(hot.removeSuffix("市")) }
            ?: regions.firstOrNull { it.name.startsWith(hot.removeSuffix("市")) }
    }
}