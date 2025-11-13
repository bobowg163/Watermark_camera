package com.example.watermarkcamera

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.watermarkcamera.R.string
import java.time.Clock
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WatermarkCameraUiState(
    val title: String = "",
    val locationText: String = "",
    val weatherText: String = "",
    val coordinates: Coordinates? = null,
    val isFetchingLocation: Boolean = false,
    val isSavingPhoto: Boolean = false,
    val lastSavedUri: Uri? = null,
    val statusMessage: String? = null
)

data class Coordinates(val latitude: Double, val longitude: Double) {
    fun asDisplayText(): String = String.format(Locale.getDefault(), "%.5f, %.5f", latitude, longitude)
}

data class WatermarkPayload(
    val title: String,
    val location: String,
    val weather: String,
    val timestamp: String
)

class WatermarkCameraViewModel(
    private val appContext: Context,
    private val repository: LocationWeatherRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.getDefault())

    private val _uiState = MutableStateFlow(WatermarkCameraUiState())
    val uiState: StateFlow<WatermarkCameraUiState> = _uiState.asStateFlow()

    fun updateTitle(value: String) {
        _uiState.update { it.copy(title = value.take(48)) }
    }

    fun refreshLocationWeather() {
        if (_uiState.value.isFetchingLocation) return
        _uiState.update { it.copy(isFetchingLocation = true) }
        viewModelScope.launch(ioDispatcher) {
            val snapshot = repository.fetchSnapshot()
            _uiState.update { state ->
                if (snapshot != null) {
                    state.copy(
                        locationText = snapshot.addressText ?: snapshot.coordinateText(),
                        weatherText = snapshot.weatherSummary ?: "",
                        coordinates = Coordinates(snapshot.latitude, snapshot.longitude),
                        isFetchingLocation = false
                    )
                } else {
                    state.copy(
                        isFetchingLocation = false,
                        statusMessage = appContext.getString(string.location_unavailable)
                    )
                }
            }
        }
    }

    fun markCaptureInProgress() {
        _uiState.update { it.copy(isSavingPhoto = true, statusMessage = null) }
    }

    fun onCaptureResult(message: String, uri: Uri?) {
        _uiState.update { it.copy(isSavingPhoto = false, lastSavedUri = uri, statusMessage = message) }
    }

    fun onCaptureFailure(message: String) {
        _uiState.update { it.copy(isSavingPhoto = false, statusMessage = message) }
    }

    fun consumeStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun buildWatermarkPayload(): WatermarkPayload {
        val state = _uiState.value
        val title = state.title.ifBlank { appContext.getString(string.watermark_default_title) }
        val location = when {
            state.locationText.isNotBlank() -> state.locationText
            state.coordinates != null -> state.coordinates.asDisplayText()
            else -> appContext.getString(string.location_placeholder)
        }
        val weather = if (state.weatherText.isNotBlank()) {
            state.weatherText
        } else {
            appContext.getString(string.weather_placeholder)
        }
        val timestamp = formatter.format(ZonedDateTime.now(clock))
        return WatermarkPayload(
            title = title.trim(),
            location = location,
            weather = weather,
            timestamp = timestamp
        )
    }

    companion object {
        fun provideFactory(
            context: Context,
            repository: LocationWeatherRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return WatermarkCameraViewModel(
                    appContext = context.applicationContext,
                    repository = repository
                ) as T
            }
        }
    }
}
