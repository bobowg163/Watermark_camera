package com.example.watermarkcamera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

object WatermarkRenderer {

    fun writeWatermark(
        context: Context,
        photoFile: File,
        payload: WatermarkPayload
    ): Uri? {
        return try {
            val baseBitmap = BitmapFactory.decodeFile(photoFile.absolutePath) ?: return null
            val mutable = baseBitmap.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(mutable)
            drawWatermark(canvas, context, payload)
            FileOutputStream(photoFile).use { output ->
                mutable.compress(Bitmap.CompressFormat.JPEG, 96, output)
            }
            Uri.fromFile(photoFile)
        } catch (_: IOException) {
            null
        }
    }

    private fun drawWatermark(
        canvas: Canvas,
        context: Context,
        payload: WatermarkPayload
    ) {
        val density = context.resources.displayMetrics.density
        val padding = 16f * density
        val lineSpacing = 6f * density

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f * density
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(4f * density, 0f, 0f, Color.argb(180, 0, 0, 0))
        }

        val infoPaint = Paint(titlePaint).apply {
            textSize = 16f * density
            typeface = Typeface.SANS_SERIF
        }

        val lines = buildList {
            add(payload.title)
            if (payload.location.isNotBlank()) add(payload.location)
            if (payload.weather.isNotBlank()) add(payload.weather)
            add(payload.timestamp)
        }

        val baseY = canvas.height - padding
        lines.forEachIndexed { index, line ->
            val paint = if (index == 0) titlePaint else infoPaint
            val y = baseY - (lines.size - 1 - index) * (paint.textSize + lineSpacing)
            canvas.drawText(line, padding, y, paint)
        }
    }
}
