package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.*

data class UserCoordinates(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float = 0f,
    val isGpsActive: Boolean = false,
    val label: String = "الموقع الحالي"
)

data class NearbyMosque(
    val id: String,
    val name: String,
    val neighborhood: String,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double,
    val walkingMinutes: Int,
    val bearingDegrees: Float,
    val hasWomenPrayerArea: Boolean = false,
    val hasWuduAndToilets: Boolean = false,
    val hasParking: Boolean = false,
    val isWheelchairAccessible: Boolean = false,
    val address: String = ""
)

object LocationHelper {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .build()
    }

    private val overpassMirrors = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter"
    )

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun getCurrentLocation(context: Context): UserCoordinates? {
        if (!hasLocationPermission(context)) return null

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )

        var bestLocation: Location? = null
        for (provider in providers) {
            try {
                if (locationManager.isProviderEnabled(provider)) {
                    val loc = locationManager.getLastKnownLocation(provider)
                    if (loc != null && (bestLocation == null || loc.time > bestLocation.time)) {
                        bestLocation = loc
                    }
                }
            } catch (_: Exception) {}
        }

        return bestLocation?.let {
            UserCoordinates(
                latitude = it.latitude,
                longitude = it.longitude,
                accuracyMeters = it.accuracy,
                isGpsActive = true,
                label = "موقعك الحالي (GPS)"
            )
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun requestFreshLocation(context: Context): UserCoordinates? {
        if (!hasLocationPermission(context)) return null

        val cached = getCurrentLocation(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return cached
            val provider = when {
                locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                else -> return cached
            }
            val fresh = withTimeoutOrNull(7000L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    val cancellationSignal = CancellationSignal()
                    cont.invokeOnCancellation { cancellationSignal.cancel() }
                    try {
                        locationManager.getCurrentLocation(
                            provider,
                            cancellationSignal,
                            ContextCompat.getMainExecutor(context)
                        ) { location ->
                            if (cont.isActive) cont.resume(location)
                        }
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
            if (fresh != null) {
                return UserCoordinates(
                    latitude = fresh.latitude,
                    longitude = fresh.longitude,
                    accuracyMeters = fresh.accuracy,
                    isGpsActive = true,
                    label = "موقعك الحالي (GPS)"
                )
            }
        }
        return cached
    }

    /**
     * Fetches real nearby mosques around the given coordinates using OpenStreetMap Overpass API.
     */
    suspend fun fetchRealNearbyMosques(
        centerLat: Double,
        centerLon: Double,
        radiusMeters: Int = 3000
    ): Result<List<NearbyMosque>> = withContext(Dispatchers.IO) {
        val latStr = String.format(Locale.US, "%.6f", centerLat)
        val lonStr = String.format(Locale.US, "%.6f", centerLon)
        val query = """
            [out:json][timeout:15];
            (
              node["amenity"="place_of_worship"]["religion"="muslim"](around:$radiusMeters,$latStr,$lonStr);
              way["amenity"="place_of_worship"]["religion"="muslim"](around:$radiusMeters,$latStr,$lonStr);
              relation["amenity"="place_of_worship"]["religion"="muslim"](around:$radiusMeters,$latStr,$lonStr);
            );
            out center tags;
        """.trimIndent()

        var lastError: Exception? = null
        for (endpoint in overpassMirrors) {
            try {
                val requestBody = FormBody.Builder()
                    .add("data", query)
                    .build()
                val request = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", "ZadAlMuslimAndroid/1.0")
                    .post(requestBody)
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val bodyStr = response.body?.string().orEmpty()
                        if (bodyStr.isNotBlank()) {
                            val parsed = parseOverpassMosquesJson(bodyStr, centerLat, centerLon)
                            return@withContext Result.success(parsed)
                        }
                    }
                    lastError = Exception("HTTP ${response.code}")
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: Exception("تعذر الاتصال بخدمة الخرائط"))
    }

    /**
     * Parses OpenStreetMap Overpass JSON response into sorted NearbyMosque items.
     */
    fun parseOverpassMosquesJson(
        jsonBody: String,
        centerLat: Double,
        centerLon: Double
    ): List<NearbyMosque> {
        val root = JSONObject(jsonBody)
        val elements = root.optJSONArray("elements") ?: return emptyList()
        val seenKeys = mutableSetOf<String>()
        val results = mutableListOf<NearbyMosque>()

        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            val centerObj = el.optJSONObject("center")
            val lat = if (el.has("lat")) el.optDouble("lat", Double.NaN) else centerObj?.optDouble("lat", Double.NaN) ?: Double.NaN
            val lon = if (el.has("lon")) el.optDouble("lon", Double.NaN) else centerObj?.optDouble("lon", Double.NaN) ?: Double.NaN
            if (lat.isNaN() || lon.isNaN()) continue

            val tags = el.optJSONObject("tags")
            val name = listOfNotNull(
                tags?.optString("name:ar")?.takeIf { it.isNotBlank() },
                tags?.optString("name")?.takeIf { it.isNotBlank() },
                tags?.optString("alt_name:ar")?.takeIf { it.isNotBlank() },
                tags?.optString("official_name")?.takeIf { it.isNotBlank() }
            ).firstOrNull() ?: "مسجد"

            val street = tags?.optString("addr:street")?.takeIf { it.isNotBlank() }
            val suburb = tags?.optString("addr:suburb")?.takeIf { it.isNotBlank() }
                ?: tags?.optString("addr:district")?.takeIf { it.isNotBlank() }
                ?: tags?.optString("addr:neighbourhood")?.takeIf { it.isNotBlank() }
            val city = tags?.optString("addr:city")?.takeIf { it.isNotBlank() }

            val neighborhood = listOfNotNull(suburb, street, city).joinToString(" - ")
                .ifBlank { "مسجد موثق على الخريطة" }

            val dedupKey = "${name.trim()}_${String.format(Locale.US, "%.4f_%.4f", lat, lon)}"
            if (!seenKeys.add(dedupKey)) continue

            val dist = calculateDistanceMeters(centerLat, centerLon, lat, lon)
            val bearing = calculateBearing(centerLat, centerLon, lat, lon)
            val walkMin = calculateWalkingMinutes(dist)

            val hasWomen = tags?.optString("female")?.equals("yes", ignoreCase = true) == true ||
                tags?.optString("women")?.equals("yes", ignoreCase = true) == true ||
                tags?.optString("prayer_room:female")?.equals("yes", ignoreCase = true) == true
            val hasParking = tags?.optString("parking")?.takeIf { it.isNotBlank() && it != "no" } != null
            val wheelchair = tags?.optString("wheelchair")?.equals("yes", ignoreCase = true) == true
            val toilets = tags?.optString("toilets")?.equals("yes", ignoreCase = true) == true

            results.add(
                NearbyMosque(
                    id = "${el.optString("type", "n")}_${el.optLong("id", i.toLong())}",
                    name = name,
                    neighborhood = neighborhood,
                    latitude = lat,
                    longitude = lon,
                    distanceMeters = dist,
                    walkingMinutes = walkMin,
                    bearingDegrees = bearing,
                    hasWomenPrayerArea = hasWomen,
                    hasWuduAndToilets = toilets,
                    hasParking = hasParking,
                    isWheelchairAccessible = wheelchair,
                    address = "$neighborhood • يبعد ${formatDistance(dist)}"
                )
            )
        }

        return results.sortedBy { it.distanceMeters }
    }

    /**
     * Calculates great-circle distance between two points in meters using Haversine formula.
     */
    fun calculateDistanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0 // Earth radius in meters
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2).pow(2.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    /**
     * Computes compass bearing from origin to target in degrees (0 - 360).
     */
    fun calculateBearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val deltaLambda = Math.toRadians(lon2 - lon1)

        val y = sin(deltaLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(deltaLambda)
        val theta = atan2(y, x)
        val bearing = Math.toDegrees(theta)
        return ((bearing + 360.0) % 360.0).toFloat()
    }

    fun formatDistance(meters: Double): String {
        return if (meters < 1000) {
            "${meters.roundToInt()} م"
        } else {
            val km = meters / 1000.0
            String.format(Locale.US, "%.1f كم", km)
        }
    }

    fun calculateWalkingMinutes(meters: Double): Int {
        // Average human walking speed ~ 4.5 km/h = 75 m/min
        return max(1, (meters / 75.0).roundToInt())
    }

    /**
     * Opens Google Maps or any navigation app targeting the specified coordinates.
     */
    fun openNavigationIntent(context: Context, latitude: Double, longitude: Double, mosqueName: String) {
        val latStr = String.format(Locale.US, "%.6f", latitude)
        val lonStr = String.format(Locale.US, "%.6f", longitude)
        val encodedName = Uri.encode(mosqueName)
        val gmmIntentUri = Uri.parse("geo:$latStr,$lonStr?q=$latStr,$lonStr($encodedName)")
        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
        mapIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        try {
            context.startActivity(mapIntent)
        } catch (_: Exception) {
            val webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latStr,$lonStr")
            val webIntent = Intent(Intent.ACTION_VIEW, webUri)
            webIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(webIntent)
        }
    }

    /**
     * Opens Google Maps searching directly for mosques around the user's current GPS coordinates.
     */
    fun openNearbyMosquesSearchInMaps(context: Context, latitude: Double, longitude: Double) {
        val latStr = String.format(Locale.US, "%.6f", latitude)
        val lonStr = String.format(Locale.US, "%.6f", longitude)
        val query = Uri.encode("مسجد")
        val geoUri = Uri.parse("geo:$latStr,$lonStr?q=$query")
        val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
        mapIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        try {
            context.startActivity(mapIntent)
        } catch (_: Exception) {
            val webUri = Uri.parse("https://www.google.com/maps/search/$query/@$latStr,$lonStr,15z")
            val webIntent = Intent(Intent.ACTION_VIEW, webUri)
            webIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(webIntent)
        }
    }
}
