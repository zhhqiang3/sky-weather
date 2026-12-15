package com.hq.skyweather.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hq.skyweather.data.AqiLevel
import com.hq.skyweather.ui.theme.AqiGood
import com.hq.skyweather.ui.theme.AqiHeavy
import com.hq.skyweather.ui.theme.AqiLight
import com.hq.skyweather.ui.theme.AqiMedium
import com.hq.skyweather.ui.theme.AqiModerate
import com.hq.skyweather.ui.theme.AqiSevere
import com.hq.skyweather.ui.theme.CardWhite
import com.hq.skyweather.ui.theme.Muted
import com.hq.skyweather.ui.theme.Navy
import com.hq.skyweather.ui.theme.tint

private val aqiSegments = listOf(
    0f to 50f,
    50f to 100f,
    100f to 150f,
    150f to 200f,
    200f to 300f,
)

private val aqiColors = listOf(AqiGood, AqiModerate, AqiLight, AqiMedium, AqiHeavy, AqiSevere)

/**
 * 分段式 AQI 色带 + 当前值指示点 + 刻度。
 */
@Composable
fun AqiScale(
    aqi: Int?,
    modifier: Modifier = Modifier,
) {
    val clamped = (aqi ?: 0).coerceIn(0, 300)
    val fraction by animateFloatAsState(targetValue = clamped / 300f, label = "aqiFraction")
    val markerColor = AqiLevel.of(aqi).tint()

    Column(modifier = modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(100.dp)),
            ) {
                aqiSegments.forEachIndexed { index, (start, end) ->
                    Box(
                        Modifier
                            .weight(end - start)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(aqiColors[index], aqiColors[index + 1]),
                                ),
                            ),
                    )
                }
            }

            if (aqi != null) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction.coerceIn(0.02f, 0.98f))
                        .height(12.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(50))
                            .background(CardWhite),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(12.dp)
                                .clip(RoundedCornerShape(50))
                                .background(markerColor),
                        )
                    }
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("0", "50", "100", "150", "200", "300+").forEach { label ->
                Text(label, fontSize = 10.sp, color = Muted)
            }
        }
    }
}

@Composable
fun AqiBadge(
    aqi: Int?,
    modifier: Modifier = Modifier,
) {
    val level = AqiLevel.of(aqi)
    val levelColor = level.tint()
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(levelColor.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(RoundedCornerShape(50))
                .background(levelColor),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = level.label,
            style = MaterialTheme.typography.labelLarge,
            color = levelColor,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun AqiValueBlock(
    aqi: Int?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = aqi?.toString() ?: "—",
                fontSize = 40.sp,
                fontWeight = FontWeight.Light,
                color = Navy,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "AQI 指数",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
    }
}