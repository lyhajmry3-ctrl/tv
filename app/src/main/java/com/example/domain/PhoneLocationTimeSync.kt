package com.example.domain

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.TimeZone

data class PhoneGpsSyncPayload(
    val latitude: Double,
    val longitude: Double,
    val cityName: String,
    val timezoneHours: Double,
    val timezoneId: String,
    val phoneEpochMs: Long
)

class PhoneLocationTimeSync(private val context: Context) {

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    suspend fun readPhoneLocationAndTime(): PhoneGpsSyncPayload = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val tz = TimeZone.getDefault()
        val tzHours = tz.getOffset(nowMs) / 3_600_000.0

        var bestLocation: Location? = null
        if (hasLocationPermission()) {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            if (lm != null) {
                val providers = listOf(
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.GPS_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER
                )
                for (provider in providers) {
                    val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
                    val currentBest = bestLocation
                    if (loc != null && (currentBest == null || loc.time > currentBest.time)) {
                        bestLocation = loc
                    }
                }
            }
        }

        if (bestLocation != null) {
            val lat = bestLocation.latitude
            val lon = bestLocation.longitude
            val resolvedName = resolveCityName(lat, lon)
            PhoneGpsSyncPayload(
                latitude = lat,
                longitude = lon,
                cityName = resolvedName,
                timezoneHours = tzHours,
                timezoneId = tz.id,
                phoneEpochMs = nowMs
            )
        } else {
            // Fallback to timezone-inferred closest city + exact phone clock & timezone
            val matchedCity = inferCityFromTimezone(tz.id, tzHours)
            PhoneGpsSyncPayload(
                latitude = matchedCity.latitude,
                longitude = matchedCity.longitude,
                cityName = matchedCity.nameAr,
                timezoneHours = tzHours,
                timezoneId = tz.id,
                phoneEpochMs = nowMs
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveCityName(lat: Double, lon: Double): String {
        return runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val addr = addresses?.firstOrNull()
            listOfNotNull(addr?.locality, addr?.adminArea, addr?.countryName)
                .firstOrNull { it.isNotBlank() }
                ?: "${"%.2f".format(lat)}, ${"%.2f".format(lon)}"
        }.getOrElse {
            "${"%.2f".format(lat)}, ${"%.2f".format(lon)}"
        }
    }

    private fun inferCityFromTimezone(tzId: String, tzHours: Double): CityOption {
        val lower = tzId.lowercase()
        return PrayerTimeEngine.cities.firstOrNull { lower.contains(it.key) }
            ?: PrayerTimeEngine.cities.minByOrNull { kotlin.math.abs(it.timezoneHours - tzHours) }
            ?: PrayerTimeEngine.cities.first()
    }
}
