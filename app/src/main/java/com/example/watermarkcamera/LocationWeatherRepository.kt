package com.example.watermarkcamera

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class LocationWeatherSnapshot(
    val latitude: Double,
    val longitude: Double,
    val addressText: String?,
    val weatherSummary: String?
) {
    fun coordinateText(): String =
        String.format(Locale.getDefault(), "%.5f, %.5f", latitude, longitude)
}

class LocationWeatherRepository(
    private val context: Context
) {

    private val locationManager = context.getSystemService(LocationManager::class.java)

    suspend fun fetchSnapshot(): LocationWeatherSnapshot? = withContext(Dispatchers.IO) {
        val location = resolveLocation() ?: return@withContext null
        val address = reverseGeocode(location)
        val weather = fetchWeather(location.latitude, location.longitude)
        LocationWeatherSnapshot(
            latitude = location.latitude,
            longitude = location.longitude,
            addressText = address,
            weatherSummary = weather
        )
    }

    @SuppressLint("MissingPermission")
    private fun resolveLocation(): Location? {
        val manager = locationManager ?: return null
        val providers = manager.getProviders(true) ?: return null
        providers.reversed().forEach { provider ->
            manager.getLastKnownLocation(provider)?.let { return it }
        }
        return null
    }

    private fun reverseGeocode(location: Location): String? {
        return try {
            if (!Geocoder.isPresent()) return null
            val geocoder = Geocoder(context, Locale.getDefault())
            val address = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                ?.firstOrNull()
            address?.getAddressLine(0)
        } catch (_: IOException) {
            null
        }
    }

    private fun fetchWeather(latitude: Double, longitude: Double): String? {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current_weather=true"
        return try {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.inputStream.buffered().use { stream ->
                val response = stream.reader().use { it.readText() }
                parseWeather(response)
            }
        } catch (_: IOException) {
            null
        }
    }

    private fun parseWeather(raw: String): String? {
        val current = JSONObject(raw)
            .optJSONObject("current_weather") ?: return null
        val temperature = current.optDouble("temperature", Double.NaN)
        val windSpeed = current.optDouble("windspeed", Double.NaN)
        val condition = mapWeatherCode(current.optInt("weathercode", -1))
        return buildString {
            if (!temperature.isNaN()) append(String.format(Locale.getDefault(), "%.1f°C", temperature))
            if (!windSpeed.isNaN()) {
                if (isNotEmpty()) append(" · ")
                append(String.format(Locale.getDefault(), "风速%.1f m/s", windSpeed))
            }
            if (condition.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(condition)
            }
        }.ifBlank { null }
    }

    private fun mapWeatherCode(code: Int): String = when (code) {
        0 -> "晴"
        1, 2, 3 -> "多云"
        45, 48 -> "雾"
        51, 53, 55 -> "毛毛雨"
        56, 57 -> "冻雨"
        61, 63, 65 -> "小到大雨"
        66, 67 -> "冷雨"
        71, 73, 75 -> "小到大雪"
        77 -> "雪粒"
        80, 81, 82 -> "阵雨"
        85, 86 -> "阵雪"
        95 -> "雷阵雨"
        96, 99 -> "雷暴伴冰雹"
        else -> ""
    }
}
