package com.hq.skyweather.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.content.FileProvider
import com.hq.skyweather.data.AirData
import com.hq.skyweather.data.City
import com.hq.skyweather.data.WeatherData
import com.hq.skyweather.data.dressAdvice
import java.io.File
import java.io.FileOutputStream

/**
 * 把当前城市天气画成一张分享卡片图片（1080×1350），经 FileProvider 发给系统分享面板。
 * 手工 Canvas 绘制，不依赖截图权限，离线缓存数据也能分享。
 */
fun shareWeatherCard(context: Context, city: City, weather: WeatherData, air: AirData?) {
    // 画图 + 写 PNG 放后台线程，点分享时界面不卡；画完再回主线程拉起分享面板
    val appContext = context.applicationContext
    Thread {
        val bitmap = drawShareCard(city, weather, air)
        val dir = File(appContext.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "sky-weather-${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            launchShare(context, city, weather, uri)
        }
    }.start()
}

private fun launchShare(context: Context, city: City, weather: WeatherData, uri: android.net.Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(
            Intent.EXTRA_TEXT,
            "${city.displayName} ${weather.current.conditionText} ${weather.current.temperature.temperatureText()} · 晴空天气",
        )
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "分享天气卡片"))
}

private fun drawShareCard(city: City, weather: WeatherData, air: AirData?): Bitmap {
    val w = 1080
    val h = 1350
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val current = weather.current
    val today = weather.daily.firstOrNull()

    val (top, bottom) = when {
        !current.isDay -> 0xFF0B1322.toInt() to 0xFF1B2A4A.toInt()
        else -> 0xFF1B4E9C.toInt() to 0xFF4A90C4.toInt()
    }
    canvas.drawRect(
        0f, 0f, w.toFloat(), h.toFloat(),
        Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), top, bottom, Shader.TileMode.CLAMP)
        },
    )

    val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    val soft = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xD9FFFFFF.toInt() }
    val margin = 84f

    white.textSize = 54f
    canvas.drawText(city.displayName, margin, 150f, white)
    soft.textSize = 40f
    canvas.drawText("更新于 ${current.updatedAt.timeText()}", margin, 216f, soft)

    white.textSize = 300f
    canvas.drawText(current.temperature.temperatureText(), margin - 8f, 560f, white)
    white.textSize = 84f
    canvas.drawText(current.conditionText, margin, 680f, white)

    soft.textSize = 46f
    val lines = mutableListOf<String>()
    lines += buildString {
        append("体感 ${current.apparentTemperature.temperatureText()}")
        if (today != null) append(" · 最高 ${today.maxTemperature.temperatureText()} 最低 ${today.minTemperature.temperatureText()}")
    }
    air?.aqi?.let { lines += "空气质量 AQI $it" }
    lines += dressAdvice(current, today, air?.aqi)
    var y = 800f
    for (line in lines) {
        for (wrapped in wrap(line, soft, w - margin * 2)) {
            canvas.drawText(wrapped, margin, y, soft)
            y += 68f
        }
    }

    soft.textSize = 40f
    canvas.drawText("晴空天气 · 数据来源 ${weather.source.label}", margin, h - 84f, soft)
    return bitmap
}

/** 按像素宽度折行，避免长建议溢出卡片 */
private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
    if (paint.measureText(text) <= maxWidth) return listOf(text)
    val result = mutableListOf<String>()
    var rest = text
    while (rest.isNotEmpty()) {
        var count = paint.breakText(rest, true, maxWidth, null)
        if (count <= 0) count = 1
        result += rest.substring(0, count)
        rest = rest.substring(count)
    }
    return result
}
