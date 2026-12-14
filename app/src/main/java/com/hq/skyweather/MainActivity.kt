package com.hq.skyweather

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.hq.skyweather.ui.SkyWeatherApp
import com.hq.skyweather.ui.theme.PageBackground
import com.hq.skyweather.ui.theme.SkyWeatherTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SkyWeatherTheme {
                androidx.compose.foundation.layout.Box(
                    Modifier
                        .fillMaxSize()
                        .background(PageBackground),
                ) {
                    SkyWeatherApp()
                }
            }
        }
    }
}