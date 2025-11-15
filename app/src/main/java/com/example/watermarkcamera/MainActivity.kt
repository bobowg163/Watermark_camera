package com.example.watermarkcamera

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.watermarkcamera.ui.WatermarkCameraRoute
import com.example.watermarkcamera.ui.theme.WatermarkCameraTheme

class MainActivity : ComponentActivity() {

    private val viewModel: WatermarkCameraViewModel by viewModels {
        WatermarkCameraViewModel.provideFactory(
            applicationContext,
            LocationWeatherRepository(applicationContext)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WatermarkCameraTheme {
                WatermarkCameraRoute(viewModel = viewModel)
            }
        }
    }
}
