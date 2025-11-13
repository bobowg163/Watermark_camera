package com.example.watermarkcamera

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.watermarkcamera.ui.WatermarkCameraRoute
import com.example.watermarkcamera.ui.theme.WatermarkCameraTheme

@Composable
fun WatermarkCameraApp() {
    WatermarkCameraTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            WatermarkCameraRoute()
        }
    }
}
