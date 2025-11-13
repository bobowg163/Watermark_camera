package com.example.watermarkcamera.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.camera.view.CameraController
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.example.watermarkcamera.R
import com.example.watermarkcamera.WatermarkCameraViewModel
import com.example.watermarkcamera.capture.WatermarkImageProcessor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatermarkCameraRoute(
    viewModel: WatermarkCameraViewModel,
    modifier: Modifier = Modifier
) {
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val watermarkProcessor = remember(appContext) {
        WatermarkImageProcessor(appContext)
    }

    var watermarkText by rememberSaveable { mutableStateOf("Watermark Camera") }
    var lastPhotoUri by rememberSaveable { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }

    val permissionState = rememberCameraPermissionState()
    var hasRequestedPermission by rememberSaveable { mutableStateOf(false) }

    val cameraController = remember {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
        }
    }

    DisposableEffect(lifecycleOwner, permissionState.hasPermission) {
        if (permissionState.hasPermission) {
            cameraController.bindToLifecycle(lifecycleOwner)
        }
        onDispose { cameraController.unbind() }
    }

    LaunchedEffect(permissionState.hasPermission) {
        if (!permissionState.hasPermission && !hasRequestedPermission) {
            hasRequestedPermission = true
            permissionState.requestPermission()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(title = { Text(text = stringResource(id = R.string.app_name)) })
        }
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CameraPreviewCard(
                hasPermission = permissionState.hasPermission,
                onRequestPermission = permissionState.requestPermission,
                controller = cameraController,
                watermarkLabel = watermarkText
            )

            OutlinedTextField(
                value = watermarkText,
                onValueChange = { watermarkText = it },
                label = { Text(text = stringResource(R.string.watermark_hint)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            CaptureControls(
                isCapturing = isCapturing,
                onCaptureClick = {
                    if (!permissionState.hasPermission) {
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                message = stringResource(R.string.camera_permission_required)
                            )
                        }
                        return@CaptureControls
                    }
                    coroutineScope.launch {
                        try {
                            isCapturing = true
                            val uri = watermarkProcessor.captureAndWatermark(
                                controller = cameraController,
                                baseLabel = watermarkText
                            )
                            lastPhotoUri = uri.toString()
                            snackbarHostState.showSnackbar(
                                message = stringResource(R.string.capture_success)
                            )
                        } catch (error: Exception) {
                            snackbarHostState.showSnackbar(
                                message = error.localizedMessage
                                    ?: stringResource(R.string.capture_failed)
                            )
                        } finally {
                            isCapturing = false
                        }
                    }
                }
            )

            CapturedPhotoPreview(
                uri = lastPhotoUri?.toUri(),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CameraPreviewCard(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    controller: LifecycleCameraController,
    watermarkLabel: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f),
        shape = RoundedCornerShape(24.dp)
    ) {
        Box {
            if (hasPermission) {
                CameraPreview(controller = controller)
            } else {
                PermissionRequest(
                    onGrantClick = onRequestPermission,
                    modifier = Modifier.fillMaxSize()
                )
            }
            WatermarkOverlay(
                label = watermarkLabel,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            )
        }
    }
}

@Composable
private fun CameraPreview(
    controller: LifecycleCameraController,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { context ->
            PreviewView(context).apply {
                this.controller = controller
                this.scaleType = PreviewView.ScaleType.FILL_CENTER
            }
        }
    )
}

@Composable
private fun WatermarkOverlay(
    label: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = label.ifBlank { stringResource(R.string.watermark_hint) }.uppercase(),
        color = Color.White,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        textAlign = TextAlign.End,
        modifier = modifier
            .background(
                color = Color(0x66000000),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
private fun PermissionRequest(
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.background(MaterialTheme.colorScheme.surface),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.camera_permission_message),
            modifier = Modifier.padding(16.dp),
            textAlign = TextAlign.Center
        )
        Button(onClick = onGrantClick) {
            Text(text = stringResource(R.string.request_permission))
        }
    }
}

@Composable
private fun CaptureControls(
    isCapturing: Boolean,
    onCaptureClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        FloatingActionButton(
            onClick = onCaptureClick,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            enabled = !isCapturing
        ) {
            Icon(
                imageVector = if (isCapturing) Icons.Default.Refresh else Icons.Default.CameraAlt,
                contentDescription = stringResource(
                    if (isCapturing) R.string.capture_in_progress else R.string.capture_photo
                )
            )
        }
    }
}

@Composable
private fun CapturedPhotoPreview(
    uri: Uri?,
    modifier: Modifier = Modifier
) {
    if (uri == null) return

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.recent_capture),
            style = MaterialTheme.typography.titleMedium
        )
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp, max = 240.dp)
        ) {
            AsyncImage(
                model = uri,
                contentDescription = stringResource(R.string.recent_capture),
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private data class CameraPermissionState(
    val hasPermission: Boolean,
    val requestPermission: () -> Unit
)

@Composable
private fun rememberCameraPermissionState(): CameraPermissionState {
    val context = LocalContext.current
    var granted by rememberSaveable {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted = it }
    return CameraPermissionState(
        hasPermission = granted
    ) {
        if (!granted) {
            launcher.launch(Manifest.permission.CAMERA)
        }
    }
}
