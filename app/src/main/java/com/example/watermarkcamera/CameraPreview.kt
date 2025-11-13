package com.example.watermarkcamera

import android.content.Context
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CameraPreview(
    imageCapture: ImageCapture,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(imageCapture, lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var cameraProvider: ProcessCameraProvider? = null
        val listener = Runnable {
            cameraProvider = cameraProviderFuture.get()
            bindCameraUseCases(
                cameraProvider = cameraProvider,
                lifecycleOwner = lifecycleOwner,
                previewView = previewView,
                imageCapture = imageCapture
            )
        }
        cameraProviderFuture.addListener(listener, executor)
        onDispose {
            cameraProvider?.unbindAll()
        }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}

private fun bindCameraUseCases(
    cameraProvider: ProcessCameraProvider?,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    previewView: PreviewView,
    imageCapture: ImageCapture
) {
    val provider = cameraProvider ?: return
    val preview = Preview.Builder().build().apply {
        setSurfaceProvider(previewView.surfaceProvider)
    }
    val selector = CameraSelector.DEFAULT_BACK_CAMERA
    provider.unbindAll()
    provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
}

fun capturePhotoWithWatermark(
    context: Context,
    imageCapture: ImageCapture,
    payload: WatermarkPayload,
    scope: CoroutineScope,
    onStarted: () -> Unit,
    onSuccess: (android.net.Uri) -> Unit,
    onError: (String) -> Unit
) {
    val outputDirectory = File(context.getExternalFilesDir(null), "watermark-shots").apply {
        if (!exists()) mkdirs()
    }
    val photoFile = File(outputDirectory, "watermark-${System.currentTimeMillis()}.jpg")
    val output = ImageCapture.OutputFileOptions.Builder(photoFile).build()
    val executor = ContextCompat.getMainExecutor(context)
    onStarted()
    imageCapture.takePicture(output, executor, object : ImageCapture.OnImageSavedCallback {
        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
            scope.launch(Dispatchers.IO) {
                val uri = WatermarkRenderer.writeWatermark(context, photoFile, payload)
                withContext(Dispatchers.Main) {
                    if (uri != null) {
                        onSuccess(uri)
                    } else {
                        onError(context.getString(R.string.capture_failed))
                    }
                }
            }
        }

        override fun onError(exception: ImageCaptureException) {
            onError(exception.localizedMessage ?: context.getString(R.string.capture_failed))
        }
    })
}

@Composable
fun rememberImageCapture(): ImageCapture {
    val context = LocalContext.current
    return remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setTargetRotation(context.currentRotation())
            .build()
    }
}

private fun Context.currentRotation(): Int {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        display?.rotation ?: Surface.ROTATION_0
    } else {
        @Suppress("DEPRECATION")
        (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
    }
}
