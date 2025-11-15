package com.example.watermarkcamera.watermark

import com.example.watermarkcamera.WatermarkPayload
import java.time.Clock
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.ZonedDateTime

/**
 * Builds consistent watermark labels by combining the user-entered text with
 * location, weather, and timestamp information.
 */
object WatermarkFormatter {

    private val formatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm").withZone(ZoneId.systemDefault())

    fun buildWatermark(payload: WatermarkPayload, clock: Clock = Clock.systemDefaultZone()): String {
        val title = payload.title.ifBlank { "Watermark Camera" }
        val location = payload.location.ifBlank { "Location" }
        val weather = payload.weather.ifBlank { "Weather" }
        val timestamp = payload.timestamp
        return "$title | $location | $weather | $timestamp"
    }

    fun buildWatermark(baseText: String, clock: Clock = Clock.systemDefaultZone()): String {
        val safeText = baseText.ifBlank { "Watermark Camera" }
        val timestamp = ZonedDateTime.now(clock).format(formatter)
        return "$safeText · $timestamp"
    }
}
