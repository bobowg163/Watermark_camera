package com.example.watermarkcamera.watermark

import java.time.Clock
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.ZonedDateTime

/**
 * Builds consistent watermark labels by combining the user-entered text with
 * a timestamp formatted for quick visual parsing.
 */
object WatermarkFormatter {

    private val formatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm").withZone(ZoneId.systemDefault())

    fun buildWatermark(baseText: String, clock: Clock = Clock.systemDefaultZone()): String {
        val safeText = baseText.ifBlank { "Watermark Camera" }
        val timestamp = ZonedDateTime.now(clock).format(formatter)
        return "$safeText · $timestamp"
    }
}
