package com.example.watermarkcamera

import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import java.util.Locale

data class LocationWeatherSnapshot(
    val latitude: Double,
    val longitude: Double,
    val addressText: String?,
    val weatherSummary: String?
) {
    fun coordinateText(): String = "${"%.5f".format(latitude)}, ${"%.5f".format(longitude)}"
}

/**
 * Repository for fetching location and weather data.
 * Enhanced version with better location handling and mock weather.
 */
class LocationWeatherRepository(private val context: Context) {

    suspend fun fetchSnapshot(): LocationWeatherSnapshot? = withContext(Dispatchers.IO) {
        try {
            val location = getCurrentLocation()
            if (location != null) {
                LocationWeatherSnapshot(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    addressText = getAddressFromLocation(location),
                    weatherSummary = getMockWeather(location)
                )
            } else {
                // Use default location when GPS is unavailable
                val defaultLocation = Location(LocationManager.NETWORK_PROVIDER).apply {
                    latitude = 39.9042  // Beijing
                    longitude = 116.4074
                }
                LocationWeatherSnapshot(
                    latitude = defaultLocation.latitude,
                    longitude = defaultLocation.longitude,
                    addressText = "Beijing, China (Default Location)",
                    weatherSummary = "Sunny 22°C (Mock Data)"
                )
            }
        } catch (e: Exception) {
            null
        }
    }

    @Suppress("MissingPermission")
    private suspend fun getCurrentLocation(): Location? = suspendCancellableCoroutine { continuation ->
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            continuation.resume(null)
            return@suspendCancellableCoroutine
        }

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        try {
            // Try GPS first
            val gpsLocation = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            if (gpsLocation != null && gpsLocation.time > System.currentTimeMillis() - 5 * 60 * 1000) {
                continuation.resume(gpsLocation)
                return@suspendCancellableCoroutine
            }
            
            // Fallback to network provider
            val networkLocation = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (networkLocation != null) {
                continuation.resume(networkLocation)
                return@suspendCancellableCoroutine
            }
            
            // If no recent location, return the best available
            val bestLocation = listOf(
                locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER),
                locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER),
                locationManager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            ).filterNotNull().maxByOrNull { it.time }
            
            continuation.resume(bestLocation)
            
        } catch (e: SecurityException) {
            continuation.resume(null)
        } catch (e: Exception) {
            continuation.resumeWithException(e)
        }
    }

    private fun getAddressFromLocation(location: Location): String {
        // In a real app, use Geocoding API to convert coordinates to address
        // For now, return a simple coordinate-based description
        return when {
            location.latitude > 35 && location.latitude < 45 && 
            location.longitude > 110 && location.longitude < 125 -> {
                "China (${"%.4f".format(location.latitude)}, ${"%.4f".format(location.longitude)})"
            }
            location.latitude > 25 && location.latitude < 50 && 
            location.longitude > -130 && location.longitude < -60 -> {
                "United States (${"%.4f".format(location.latitude)}, ${"%.4f".format(location.longitude)})"
            }
            location.latitude > 35 && location.latitude < 75 && 
            location.longitude > -10 && location.longitude < 40 -> {
                "Europe (${"%.4f".format(location.latitude)}, ${"%.4f".format(location.longitude)})"
            }
            else -> {
                "Unknown Location (${"%.4f".format(location.latitude)}, ${"%.4f".format(location.longitude)})"
            }
        }
    }

    private fun getMockWeather(location: Location): String {
        // Mock weather based on location
        return when {
            location.latitude > 35 && location.latitude < 45 && 
            location.longitude > 110 && location.longitude < 125 -> {
                "Sunny ${getRandomTemp()}°C (Beijing Weather)"
            }
            location.latitude > 25 && location.latitude < 50 && 
            location.longitude > -130 && location.longitude < -60 -> {
                val weathers = listOf("Sunny", "Cloudy", "Partly Cloudy", "Clear")
                "${weathers.random()} ${getRandomTemp()}°F (US Weather)"
            }
            location.latitude > 35 && location.latitude < 75 && 
            location.longitude > -10 && location.longitude < 40 -> {
                val weathers = listOf("Sunny", "Cloudy", "Rainy", "Partly Cloudy")
                "${weathers.random()} ${getRandomTemp()}°C (Europe Weather)"
            }
            else -> {
                "Partly Cloudy ${getRandomTemp()}°C (Mock Weather)"
            }
        }
    }

    private fun getRandomTemp(): Int {
        return (15..35).random()
    }
}