package com.hq.skyweather.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.hq.skyweather.MainActivity
import com.hq.skyweather.R
import com.hq.skyweather.data.AqiLevel
import com.hq.skyweather.data.WeatherKind

/**
 * 桌面小组件（2×2）：城市、实况温度、天气现象、今日高低温、AQI 与更新时间。
 *
 * 视觉沿用 App 的 Hero 天空卡：深蓝渐变 + 白字，落在任何壁纸上都能看清；
 * 数据来自 [WidgetStore] 的快照，由 WorkManager 定时刷新，App 内刷新时也会同步写入。
 */
class SkyWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(180.dp, 110.dp), DpSize(320.dp, 110.dp)),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetStore(context).snapshot()
        val level = AqiLevel.of(snapshot?.aqi)
        provideContent {
            SkyWidgetContent(snapshot = snapshot, aqiLevel = level)
        }
    }
}

private val InkPrimary = Color(0xFFFFFFFF)
private val InkSecondary = Color(0xDEFFFFFF)
private val InkTertiary = Color(0xB8FFFFFF)

@Composable
private fun SkyWidgetContent(snapshot: WidgetSnapshot?, aqiLevel: AqiLevel) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(26.dp)
            // Glance 不支持渐变笔刷，用一张与 App Hero 同色的渐变底图铺满
            .background(
                ImageProvider(R.drawable.widget_bg),
                contentScale = ContentScale.Crop,
            )
            .clickable(actionStartActivity(MainActivity::class.java))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        if (snapshot == null || snapshot.cityName.isBlank()) {
            EmptyContent()
            return@Column
        }

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = snapshot.cityDisplayName,
                style = TextStyle(
                    color = ColorProvider(InkSecondary),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = snapshot.weatherLabel,
                style = TextStyle(color = ColorProvider(InkSecondary), fontSize = 13.sp),
                maxLines = 1,
            )
        }

        Spacer(GlanceModifier.height(6.dp))

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = snapshot.temperatureText,
                    style = TextStyle(
                        color = ColorProvider(InkPrimary),
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                    maxLines = 1,
                )
                if (snapshot.rangeText.isNotEmpty()) {
                    Text(
                        text = snapshot.rangeText,
                        style = TextStyle(color = ColorProvider(InkTertiary), fontSize = 12.sp),
                        maxLines = 1,
                    )
                }
            }
            Image(
                provider = ImageProvider(iconFor(snapshot.kind())),
                contentDescription = snapshot.weatherLabel,
                modifier = GlanceModifier.size(56.dp),
            )
        }

        Spacer(GlanceModifier.defaultWeight())

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (snapshot.aqi != null) {
                Text(
                    text = snapshot.aqiText,
                    style = TextStyle(
                        color = ColorProvider(aqiLevel.darkColor),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = "⟳ 刷新",
                style = TextStyle(
                    color = ColorProvider(InkSecondary),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                modifier = GlanceModifier
                    .cornerRadius(10.dp)
                    .background(ColorProvider(Color(0x33FFFFFF)))
                    .clickable(actionRunCallback<RefreshWidgetAction>())
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            Spacer(GlanceModifier.size(8.dp))
            Text(
                text = "${snapshot.updatedAtText} 更新",
                style = TextStyle(color = ColorProvider(InkTertiary), fontSize = 11.sp),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EmptyContent() {
    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "晴空天气",
            style = TextStyle(
                color = ColorProvider(InkPrimary),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
        Spacer(GlanceModifier.height(6.dp))
        Text(
            text = "轻触打开应用同步天气",
            style = TextStyle(color = ColorProvider(InkTertiary), fontSize = 12.sp),
        )
    }
}

/** 小组件里的天气图标用矢量图：小组件不支持 Compose Canvas，只能走 drawable */
internal fun iconFor(kind: WeatherKind): Int = when (kind) {
    WeatherKind.CLEAR_DAY -> R.drawable.ic_widget_sun
    WeatherKind.CLEAR_NIGHT -> R.drawable.ic_widget_moon
    WeatherKind.PARTLY_DAY -> R.drawable.ic_widget_partly
    WeatherKind.PARTLY_NIGHT -> R.drawable.ic_widget_partly_night
    WeatherKind.CLOUDY -> R.drawable.ic_widget_cloud
    WeatherKind.FOG -> R.drawable.ic_widget_fog
    WeatherKind.DRIZZLE, WeatherKind.RAIN, WeatherKind.HEAVY_RAIN -> R.drawable.ic_widget_rain
    WeatherKind.SNOW -> R.drawable.ic_widget_snow
    WeatherKind.THUNDER -> R.drawable.ic_widget_thunder
}
/** 小组件上的「刷新」按钮：原地拉一次最新数据，不用打开 App */
class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        WidgetScheduler.refreshNow(context)
    }
}
