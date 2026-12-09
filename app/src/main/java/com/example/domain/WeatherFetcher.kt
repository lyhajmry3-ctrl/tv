package com.example.domain

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class WeatherResult(
    val tempC: Int,
    val conditionAr: String,
    val conditionEn: String
)

class WeatherFetcher {
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    suspend fun fetchForCity(city: CityOption): WeatherResult? =
        fetchForCoordinates(city.latitude, city.longitude)

    suspend fun fetchForCoordinates(lat: Double, lon: Double): WeatherResult? = withContext(Dispatchers.IO) {
        runCatching {
            val url =
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                val current = JSONObject(body).optJSONObject("current") ?: return@use null
                val temp = current.optDouble("temperature_2m", 24.0).toInt()
                val code = current.optInt("weather_code", 0)
                val (ar, en) = weatherCodeToLabels(code)
                WeatherResult(temp, ar, en)
            }
        }.getOrNull()
    }

    private fun weatherCodeToLabels(code: Int): Pair<String, String> = when (code) {
        0 -> "سماء صافية" to "Clear Sky"
        1, 2 -> "غائم جزئياً" to "Partly Cloudy"
        3 -> "غائم" to "Overcast"
        45, 48 -> "ضباب خفيف" to "Foggy"
        51, 53, 55, 61, 63, 65 -> "أمطار" to "Rainy"
        71, 73, 75 -> "ثلوج" to "Snowy"
        80, 81, 82 -> "زخات مطر" to "Rain Showers"
        95, 96, 99 -> "عاصفة رعدية" to "Thunderstorm"
        else -> "معتدل" to "Mild"
    }
}
