package com.example.watermarkcamera.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.CameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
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
    val context = LocalContext.current
    val appContext = context.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val watermarkProcessor = remember(appContext) {
        WatermarkImageProcessor(appContext)
    }

    val uiState by viewModel.uiState.collectAsState()
    val cameraPermissionState = rememberCameraPermissionState()
    val locationPermissionState = rememberLocationPermissionState()

    val cameraController = remember {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
        }
    }

    DisposableEffect(lifecycleOwner, cameraPermissionState.hasPermission) {
        if (cameraPermissionState.hasPermission) {
            cameraController.bindToLifecycle(lifecycleOwner)
        }
        onDispose { cameraController.unbind() }
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.consumeStatusMessage()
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
                hasPermission = cameraPermissionState.hasPermission,
                onRequestPermission = cameraPermissionState.requestPermission,
                controller = cameraController,
                watermarkLabel = uiState.title.ifBlank { stringResource(R.string.watermark_hint) }
            )

            OutlinedTextField(
                value = uiState.title,
                onValueChange = viewModel::updateTitle,
                label = { Text(stringResource(R.string.watermark_hint)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            LocationWeatherCard(
                locationText = uiState.locationText,
                weatherText = uiState.weatherText,
                isRefreshing = uiState.isFetchingLocation,
                onRequestRefresh = {
                    if (locationPermissionState.hasPermission) {
                        viewModel.refreshLocationWeather()
                    } else {
                        locationPermissionState.requestPermission()
                    }
                }
            )

            CaptureControls(
                isCapturing = uiState.isSavingPhoto,
                onCaptureClick = {
                    if (!cameraPermissionState.hasPermission) {
                        cameraPermissionState.requestPermission()
                    } else {
                        coroutineScope.launch {
                            viewModel.markCaptureInProgress()
                            try {
                                val payload = viewModel.buildWatermarkPayload()
                                val uri = watermarkProcessor.capturePhoto(cameraController, payload)
                                if (uri != null) {
                                    viewModel.onCaptureResult(
                                        context.getString(R.string.capture_success),
                                        uri
                                    )
                                } else {
                                    viewModel.onCaptureFailure(
                                        context.getString(R.string.capture_failed)
                                    )
                                }
                            } catch (_: Exception) {
                                viewModel.onCaptureFailure(
                                    context.getString(R.string.capture_failed)
                                 )
                            }
                        }
                    }
                }
            )

            CapturedPhotoPreview(
                uri = uiState.lastSavedUri,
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
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Box(modifier = Modifier.aspectRatio(4f / 3f)) {
            if (hasPermission) {
                AndroidView(
                    factory = { context ->
                        PreviewView(context).apply {
                            this.controller = controller
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                WatermarkOverlay(
                    label = watermarkLabel,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                )
            } else {
                PermissionRequest(
                    onGrantClick = onRequestPermission,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun LocationWeatherCard(
    locationText: String,
    weatherText: String,
    isRefreshing: Boolean,
    onRequestRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.location_placeholder),
                    style = MaterialTheme.typography.titleMedium
                )
                IconButton(
                    onClick = onRequestRefresh,
                    enabled = !isRefreshing
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh location and weather"
                        )
                    }
                }
            }

            if (isRefreshing) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = locationText.ifBlank { stringResource(R.string.location_placeholder) },
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Text(
                text = weatherText.ifBlank { stringResource(R.string.weather_placeholder) },
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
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
            onClick = { if (!isCapturing) onCaptureClick() },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary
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

private data class LocationPermissionState(
    val hasPermission: Boolean,
    val requestPermission: () -> Unit
)

@Composable
private fun rememberLocationPermissionState(): LocationPermissionState {
    val context = LocalContext.current
    var granted by rememberSaveable {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted = it }
    return LocationPermissionState(
        hasPermission = granted
    ) {
        if (!granted) {
            launcher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
}
