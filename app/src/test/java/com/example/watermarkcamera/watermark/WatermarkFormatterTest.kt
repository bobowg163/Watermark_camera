package com.example.watermarkcamera.watermark

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class WatermarkFormatterTest {

    @Test
    fun buildWatermark_includesBaseLabelAndTimestamp() {
        val clock = Clock.fixed(
            Instant.parse("2024-01-10T08:15:30Z"),
            ZoneId.of("UTC")
        )

        val result = WatermarkFormatter.buildWatermark("Studio", clock)

        assertEquals("Studio · 2024.01.10 08:15", result)
    }
}
