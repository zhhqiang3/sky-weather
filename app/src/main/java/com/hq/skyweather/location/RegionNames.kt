package com.hq.skyweather.location

/** 粗略经纬度 → 中文城市名。只用于展示，不追求行政区划精度。 */
object RegionNames {

    private data class Region(
        val name: String,
        val region: String,
        val latitude: Double,
        val longitude: Double,
    )

    private val regions = listOf(
        Region("北京", "东城区", 39.9042, 116.4074),
        Region("上海", "黄浦区", 31.2304, 121.4737),
        Region("广州", "越秀区", 23.1291, 113.2644),
        Region("深圳", "南山区", 22.5333, 113.9305),
        Region("东莞", "莞城", 23.0207, 113.7518),
        Region("佛山", "禅城区", 23.0219, 113.1214),
        Region("珠海", "香洲区", 22.2707, 113.5767),
        Region("惠州", "惠城区", 23.1115, 114.4161),
        Region("中山", "石岐", 22.5176, 113.3928),
        Region("杭州", "西湖区", 30.2741, 120.1551),
        Region("宁波", "海曙区", 29.8683, 121.5440),
        Region("温州", "鹿城区", 27.9938, 120.6994),
        Region("南京", "玄武区", 32.0603, 118.7969),
        Region("苏州", "姑苏区", 31.2989, 120.5853),
        Region("无锡", "梁溪区", 31.4912, 120.3119),
        Region("合肥", "庐阳区", 31.8206, 117.2272),
        Region("济南", "历下区", 36.6512, 117.1201),
        Region("青岛", "市南区", 36.0671, 120.3826),
        Region("郑州", "金水区", 34.7466, 113.6254),
        Region("武汉", "武昌区", 30.5928, 114.3055),
        Region("长沙", "芙蓉区", 28.2282, 112.9388),
        Region("南昌", "东湖区", 28.6820, 115.8579),
        Region("福州", "鼓楼区", 26.0745, 119.2965),
        Region("厦门", "思明区", 24.4798, 118.0894),
        Region("成都", "锦江区", 30.5728, 104.0668),
        Region("重庆", "渝中区", 29.5630, 106.5516),
        Region("昆明", "五华区", 25.0389, 102.7183),
        Region("贵阳", "云岩区", 26.6477, 106.6302),
        Region("南宁", "青秀区", 22.8170, 108.3665),
        Region("海口", "龙华区", 20.0444, 110.1999),
        Region("三亚", "吉阳区", 18.2528, 109.5120),
        Region("西安", "雁塔区", 34.3416, 108.9398),
        Region("太原", "小店区", 37.8706, 112.5489),
        Region("石家庄", "长安区", 38.0428, 114.5149),
        Region("天津", "和平区", 39.3434, 117.3616),
        Region("沈阳", "和平区", 41.8057, 123.4315),
        Region("大连", "中山区", 38.9140, 121.6147),
        Region("长春", "南关区", 43.8171, 125.3235),
        Region("哈尔滨", "南岗区", 45.8038, 126.5350),
        Region("呼和浩特", "新城区", 40.8427, 111.7492),
        Region("银川", "兴庆区", 38.4872, 106.2309),
        Region("兰州", "城关区", 36.0611, 103.8343),
        Region("西宁", "城中区", 36.6171, 101.7782),
        Region("乌鲁木齐", "天山区", 43.8256, 87.6168),
        Region("拉萨", "城关区", 29.6520, 91.1721),
        Region("香港", "中西区", 22.3193, 114.1694),
        Region("澳门", "花地玛堂区", 22.1987, 113.5439),
        Region("台北", "中正区", 25.0330, 121.5654),
    )

    fun nearest(latitude: Double, longitude: Double): Pair<String, String?> {
        val closest = regions.minByOrNull { haversineKm(it.latitude, it.longitude, latitude, longitude) }
            ?: return "当前位置" to null
        val distance = haversineKm(closest.latitude, closest.longitude, latitude, longitude)
        return if (distance <= 45) closest.name to closest.region else "当前位置" to null
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
            Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
            Math.sin(dLon / 2) * Math.sin(dLon / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return earthRadiusKm * c
    }

    fun formatCoordinate(latitude: Double, longitude: Double): String =
        "%.2f°%s %.2f°%s".format(
            kotlin.math.abs(latitude), if (latitude >= 0) "N" else "S",
            kotlin.math.abs(longitude), if (longitude >= 0) "E" else "W",
        )
}