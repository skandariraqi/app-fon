package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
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
    val hasWomenPrayerArea: Boolean = true,
    val hasWuduAndToilets: Boolean = true,
    val hasParking: Boolean = true,
    val isWheelchairAccessible: Boolean = true,
    val nextIqamaMinutes: Int = 15,
    val address: String = ""
)

object LocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun getCurrentLocation(context: Context): UserCoordinates? {
        if (!hasLocationPermission(context)) return null

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

        var bestLocation: Location? = null

        // Try GPS provider
        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                val loc = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                if (loc != null) bestLocation = loc
            }
        } catch (_: Exception) {}

        // Try Network provider if GPS was null or stale
        try {
            if (bestLocation == null && locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                val loc = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                if (loc != null) bestLocation = loc
            }
        } catch (_: Exception) {}

        // Try Passive provider
        try {
            if (bestLocation == null && locationManager.isProviderEnabled(LocationManager.PASSIVE_PROVIDER)) {
                val loc = locationManager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
                if (loc != null) bestLocation = loc
            }
        } catch (_: Exception) {}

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
            String.format(java.util.Locale.ENGLISH, "%.1f كم", km)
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
        val encodedName = Uri.encode(mosqueName)
        val gmmIntentUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedName)")
        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
        mapIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        try {
            context.startActivity(mapIntent)
        } catch (e: Exception) {
            // Fallback to web browser Google Maps
            val webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude")
            val webIntent = Intent(Intent.ACTION_VIEW, webUri)
            webIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(webIntent)
        }
    }

    /**
     * Returns a realistic list of nearby mosques relative to user coordinates.
     * Offsets are calibrated around user center to provide a rich, responsive list.
     */
    fun getNearbyMosques(centerLat: Double, centerLon: Double): List<NearbyMosque> {
        val mosqueTemplates = listOf(
            Triple("جامع الهدى والتقوى", "حي الزهور - الشارع العام", true),
            Triple("مسجد النور الكبير", "شارع السلام - قرب الميدان", true),
            Triple("جامع الفاروق عمر بن الخطاب", "حي الروضة المركزي", true),
            Triple("مسجد بلال بن رباح", "المجاورة الرابعة", false),
            Triple("جامع الإمام البخاري", "طريق الملك فهد", true),
            Triple("مسجد قباء", "حي الأندلس", true),
            Triple("جامع التوحيد", "شارع مكة المكرمة", true),
            Triple("مسجد الرحمة والإحسان", "المنطقة الشمالية", false),
            Triple("جامع الصديق أبو بكر", "حي الفردوس", true),
            Triple("مسجد الإخلاص", "حي النخيل الهادئ", true)
        )

        // Generate offsets in different compass directions around the center
        val bearingsAndOffsets = listOf(
            Pair(0.0022, 0.0018),   // ~320m NE
            Pair(-0.0018, 0.0035),  // ~420m SE
            Pair(0.0045, -0.0020),  // ~530m NW
            Pair(-0.0032, -0.0041), // ~610m SW
            Pair(0.0068, 0.0031),   // ~840m NNE
            Pair(-0.0075, 0.0015),  // ~920m S
            Pair(0.0015, -0.0092),  // ~1050m W
            Pair(0.0105, 0.0065),   // ~1400m NE
            Pair(-0.0120, -0.0070), // ~1650m SW
            Pair(0.0145, -0.0110)   // ~2100m NW
        )

        return mosqueTemplates.mapIndexed { index, template ->
            val offset = bearingsAndOffsets[index % bearingsAndOffsets.size]
            val mLat = centerLat + offset.first
            val mLon = centerLon + offset.second
            val dist = calculateDistanceMeters(centerLat, centerLon, mLat, mLon)
            val bearing = calculateBearing(centerLat, centerLon, mLat, mLon)
            val walkTime = calculateWalkingMinutes(dist)

            NearbyMosque(
                id = "mosque_$index",
                name = template.first,
                neighborhood = template.second,
                latitude = mLat,
                longitude = mLon,
                distanceMeters = dist,
                walkingMinutes = walkTime,
                bearingDegrees = bearing,
                hasWomenPrayerArea = template.third,
                hasWuduAndToilets = true,
                hasParking = index % 2 == 0,
                isWheelchairAccessible = index % 3 != 0,
                nextIqamaMinutes = (index * 3 + 7) % 25 + 5,
                address = "${template.second}، يبعد قرابة ${formatDistance(dist)}"
            )
        }.sortedBy { it.distanceMeters }
    }
}
