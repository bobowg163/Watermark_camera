package com.example.watermarkcamera.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Environment
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.LifecycleCameraController
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.example.watermarkcamera.WatermarkPayload
import com.example.watermarkcamera.watermark.WatermarkFormatter
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import kotlin.math.max
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Orchestrates photo capture via [LifecycleCameraController] and applies watermark overlays
 * before persisting to app-specific storage.
 */
class WatermarkImageProcessor(private val context: Context) {

    suspend fun capturePhoto(
        controller: LifecycleCameraController,
        payload: WatermarkPayload
    ): Uri? {
        try {
            val photoFile = createOutputFile()
            val savedUri = takePhoto(controller, photoFile)
            return withContext(Dispatchers.IO) {
                applyWatermark(photoFile, WatermarkFormatter.buildWatermark(payload))
                savedUri
            }
        } catch (e: Exception) {
            return null
        }
    }

    private suspend fun takePhoto(
        controller: LifecycleCameraController,
        photoFile: File
    ): Uri = suspendCancellableCoroutine { continuation ->
        val output = ImageCapture.OutputFileOptions.Builder(photoFile).build()
        controller.takePicture(
            output,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onError(exception: ImageCaptureException) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(exception)
                    }
                }

                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    if (continuation.isActive) {
                        continuation.resume(outputFileResults.savedUri ?: photoFile.toUri())
                    }
                }
            }
        )
    }

    private fun applyWatermark(photoFile: File, label: String) {
        val bitmap = BitmapFactory.decodeFile(photoFile.absolutePath)
            ?: throw IOException("Unable to decode captured photo.")
        val mutableBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(mutableBitmap)
        val padding = max(mutableBitmap.width, mutableBitmap.height) * 0.02f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = mutableBitmap.width * 0.045f
            style = Paint.Style.FILL
            setShadowLayer(6f, 0f, 0f, Color.BLACK)
        }
        val textWidth = paint.measureText(label)
        val x = mutableBitmap.width - textWidth - padding
        val y = mutableBitmap.height - padding
        canvas.drawText(label.uppercase(Locale.getDefault()), x, y, paint)
        FileOutputStream(photoFile).use { output ->
            mutableBitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)
        }
    }

    private fun createOutputFile(): File {
        val directory = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
            ?: context.filesDir
        if (!directory.exists()) {
            directory.mkdirs()
        }
        return File(directory, "watermark_${System.currentTimeMillis()}.jpg")
    }
}
