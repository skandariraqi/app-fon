package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.*

data class ResolvedLocation(
    val latitude: Double,
    val longitude: Double,
    val cityName: String,
    val governorate: String,
    val countryName: String,
    val countryCode: String,
    val timezoneOffsetHours: Double
) {
    val displayTitle: String
        get() {
            val cleanCity = cityName.trim()
            val cleanGov = governorate.replace("محافظة", "").trim()
            return when {
                cleanCity.isNotBlank() && cleanGov.isNotBlank() &&
                    !cleanCity.contains(cleanGov, ignoreCase = true) &&
                    !cleanGov.contains(cleanCity, ignoreCase = true) -> "$cleanCity، $cleanGov"
                cleanCity.isNotBlank() -> cleanCity
                cleanGov.isNotBlank() -> cleanGov
                else -> "موقعك الحالي"
            }
        }
}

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

data class MapPlaceResult(
    val displayName: String,
    val shortName: String,
    val latitude: Double,
    val longitude: Double
)

object LocationHelper {

    private const val USER_AGENT = "SadafIslamicApp/1.1 (https://skandariraqi.github.io/app-fon/)"
    private const val MOSQUE_CACHE_PREFS = "sadaf_nearby_mosques_cache"
    private const val MOSQUE_CACHE_TTL_MS = 24L * 60L * 60L * 1000L // 24 hours

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(14, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    private val overpassMirrors = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.private.coffee/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter"
    )

    private data class CachedMosqueArea(
        val lat: Double,
        val lon: Double,
        val radiusMeters: Int,
        val timestampMs: Long,
        val mosques: List<NearbyMosque>
    )

    @Volatile
    private var lastMemoryMosqueCache: CachedMosqueArea? = null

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
     * Detects live GPS/Network location and resolves it into an accurate Arabic City/Governorate/Country.
     */
    suspend fun detectAndResolveLocation(context: Context): ResolvedLocation? {
        val coords = requestFreshLocation(context) ?: return null
        return reverseGeocodeLocation(context, coords.latitude, coords.longitude)
    }

    /**
     * Resolves coordinates into an Arabic city, governorate, and country name using:
     * 1) Android Geocoder (Locale("ar"))
     * 2) OpenStreetMap Nominatim Arabic reverse geocoding
     * 3) Offline nearest predefined city fallback
     */
    suspend fun reverseGeocodeLocation(
        context: Context,
        latitude: Double,
        longitude: Double
    ): ResolvedLocation = withContext(Dispatchers.IO) {
        val tzOffsetHours = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3600000.0
        val nearestFallback = PrayerTimeCalculator.findNearestPredefinedCity(latitude, longitude)

        // 1. Try Android Geocoder with Arabic locale
        try {
            if (Geocoder.isPresent()) {
                val geocoder = Geocoder(context, Locale("ar"))
                val address: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    withTimeoutOrNull(4500L) {
                        suspendCancellableCoroutine<Address?> { cont ->
                            try {
                                geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                                    if (cont.isActive) cont.resume(addresses.firstOrNull())
                                }
                            } catch (_: Exception) {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                }

                if (address != null) {
                    val city = listOfNotNull(
                        address.locality?.takeIf { it.isNotBlank() },
                        address.subAdminArea?.takeIf { it.isNotBlank() },
                        address.subLocality?.takeIf { it.isNotBlank() }
                    ).firstOrNull().orEmpty()
                    val gov = address.adminArea?.takeIf { it.isNotBlank() }.orEmpty()
                    val country = address.countryName?.takeIf { it.isNotBlank() }.orEmpty()
                    val countryCode = address.countryCode?.uppercase(Locale.US).orEmpty()

                    if (city.isNotBlank() || gov.isNotBlank()) {
                        return@withContext ResolvedLocation(
                            latitude = latitude,
                            longitude = longitude,
                            cityName = city.ifBlank { gov },
                            governorate = gov,
                            countryName = country.ifBlank { nearestFallback.country },
                            countryCode = countryCode.ifBlank { nearestFallback.countryCode },
                            timezoneOffsetHours = tzOffsetHours
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to Nominatim
        }

        // 2. Fallback to OpenStreetMap Nominatim in Arabic
        try {
            val latStr = String.format(Locale.US, "%.6f", latitude)
            val lonStr = String.format(Locale.US, "%.6f", longitude)
            val url = "https://nominatim.openstreetmap.org/reverse?format=json&lat=$latStr&lon=$lonStr&accept-language=ar&zoom=10"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "ZadAlMuslimAndroid/1.0 (Islamic Companion App)")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    if (body.isNotBlank()) {
                        val root = JSONObject(body)
                        val addr = root.optJSONObject("address")
                        if (addr != null) {
                            val city = listOfNotNull(
                                addr.optString("city").takeIf { it.isNotBlank() },
                                addr.optString("town").takeIf { it.isNotBlank() },
                                addr.optString("village").takeIf { it.isNotBlank() },
                                addr.optString("county").takeIf { it.isNotBlank() }
                            ).firstOrNull().orEmpty()
                            val gov = listOfNotNull(
                                addr.optString("state").takeIf { it.isNotBlank() },
                                addr.optString("governorate").takeIf { it.isNotBlank() },
                                addr.optString("region").takeIf { it.isNotBlank() }
                            ).firstOrNull().orEmpty()
                            val country = addr.optString("country").takeIf { it.isNotBlank() }.orEmpty()
                            val cc = addr.optString("country_code").uppercase(Locale.US)

                            if (city.isNotBlank() || gov.isNotBlank()) {
                                return@withContext ResolvedLocation(
                                    latitude = latitude,
                                    longitude = longitude,
                                    cityName = city.ifBlank { gov },
                                    governorate = gov,
                                    countryName = country.ifBlank { nearestFallback.country },
                                    countryCode = cc.ifBlank { nearestFallback.countryCode },
                                    timezoneOffsetHours = tzOffsetHours
                                )
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to offline nearest city
        }

        // 3. Offline nearest predefined city fallback
        ResolvedLocation(
            latitude = latitude,
            longitude = longitude,
            cityName = nearestFallback.nameArabic,
            governorate = "",
            countryName = nearestFallback.country,
            countryCode = nearestFallback.countryCode,
            timezoneOffsetHours = tzOffsetHours
        )
    }

    /**
     * Loads previously discovered real mosques for a nearby area (within ~2.5 km) so the UI
     * can display them immediately or survive transient network/rate-limit blips.
     */
    fun loadCachedMosquesForArea(
        context: Context?,
        centerLat: Double,
        centerLon: Double,
        radiusMeters: Int
    ): List<NearbyMosque> {
        val now = System.currentTimeMillis()
        lastMemoryMosqueCache?.let { mem ->
            if (now - mem.timestampMs <= MOSQUE_CACHE_TTL_MS &&
                calculateDistanceMeters(centerLat, centerLon, mem.lat, mem.lon) <= 2500.0 &&
                mem.mosques.isNotEmpty()
            ) {
                val within = recomputeDistancesAndFilter(mem.mosques, centerLat, centerLon, radiusMeters)
                if (within.isNotEmpty()) return within
            }
        }
        val appCtx = context?.applicationContext ?: return emptyList()
        return try {
            val prefs = appCtx.getSharedPreferences(MOSQUE_CACHE_PREFS, Context.MODE_PRIVATE)
            val savedTime = prefs.getLong("ts", 0L)
            if (savedTime == 0L || now - savedTime > MOSQUE_CACHE_TTL_MS) return emptyList()
            val savedLat = java.lang.Double.longBitsToDouble(prefs.getLong("lat", 0L))
            val savedLon = java.lang.Double.longBitsToDouble(prefs.getLong("lon", 0L))
            if (calculateDistanceMeters(centerLat, centerLon, savedLat, savedLon) > 2500.0) return emptyList()
            val rawJson = prefs.getString("items_v2", "").orEmpty()
            if (rawJson.isBlank()) return emptyList()
            val arr = JSONArray(rawJson)
            val parsed = mutableListOf<NearbyMosque>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                parsed.add(
                    NearbyMosque(
                        id = o.optString("id"),
                        name = o.optString("name", "مسجد"),
                        neighborhood = o.optString("neighborhood", "مسجد قريب على الخريطة"),
                        latitude = o.optDouble("lat"),
                        longitude = o.optDouble("lon"),
                        distanceMeters = o.optDouble("dist", 0.0),
                        walkingMinutes = o.optInt("walk", 1),
                        bearingDegrees = o.optDouble("bearing", 0.0).toFloat(),
                        hasWomenPrayerArea = o.optBoolean("women", false),
                        hasWuduAndToilets = o.optBoolean("toilets", false),
                        hasParking = o.optBoolean("parking", false),
                        isWheelchairAccessible = o.optBoolean("wheelchair", false),
                        address = o.optString("address", "")
                    )
                )
            }
            recomputeDistancesAndFilter(parsed, centerLat, centerLon, radiusMeters)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveCachedMosquesForArea(
        context: Context?,
        centerLat: Double,
        centerLon: Double,
        radiusMeters: Int,
        mosques: List<NearbyMosque>
    ) {
        if (mosques.isEmpty()) return
        val now = System.currentTimeMillis()
        lastMemoryMosqueCache = CachedMosqueArea(centerLat, centerLon, radiusMeters, now, mosques)
        val appCtx = context?.applicationContext ?: return
        try {
            val arr = JSONArray()
            mosques.take(200).forEach { m ->
                arr.put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("name", m.name)
                        put("neighborhood", m.neighborhood)
                        put("lat", m.latitude)
                        put("lon", m.longitude)
                        put("dist", m.distanceMeters)
                        put("walk", m.walkingMinutes)
                        put("bearing", m.bearingDegrees.toDouble())
                        put("women", m.hasWomenPrayerArea)
                        put("toilets", m.hasWuduAndToilets)
                        put("parking", m.hasParking)
                        put("wheelchair", m.isWheelchairAccessible)
                        put("address", m.address)
                    }
                )
            }
            appCtx.getSharedPreferences(MOSQUE_CACHE_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong("ts", now)
                .putLong("lat", java.lang.Double.doubleToRawLongBits(centerLat))
                .putLong("lon", java.lang.Double.doubleToRawLongBits(centerLon))
                .putString("items_v2", arr.toString())
                .apply()
        } catch (_: Exception) {
            // Non-critical cache write failure
        }
    }

    private fun recomputeDistancesAndFilter(
        mosques: List<NearbyMosque>,
        centerLat: Double,
        centerLon: Double,
        radiusMeters: Int
    ): List<NearbyMosque> {
        val maxDist = radiusMeters.toDouble() * 1.15
        return mosques.mapNotNull { m ->
            val dist = calculateDistanceMeters(centerLat, centerLon, m.latitude, m.longitude)
            if (dist > maxDist) return@mapNotNull null
            m.copy(
                distanceMeters = dist,
                walkingMinutes = calculateWalkingMinutes(dist),
                bearingDegrees = calculateBearing(centerLat, centerLon, m.latitude, m.longitude),
                address = "${m.neighborhood} • يبعد ${formatDistance(dist)}"
            )
        }.sortedBy { it.distanceMeters }
    }

    /**
     * Fetches ALL real nearby mosques, jawami, and musallas around the given coordinates by
     * combining comprehensive Overpass queries with Photon & Nominatim supplements so mosques
     * mapped without strict `religion=muslim` tags are never omitted.
     */
    suspend fun fetchRealNearbyMosques(
        centerLat: Double,
        centerLon: Double,
        radiusMeters: Int = 3000,
        context: Context? = null
    ): Result<List<NearbyMosque>> = withContext(Dispatchers.IO) {
        val latStr = String.format(Locale.US, "%.6f", centerLat)
        val lonStr = String.format(Locale.US, "%.6f", centerLon)
        // Broad unified query covering religion=muslim, untagged places of worship,
        // mosque/musalla/prayer_room buildings, and Arabic/English mosque-named POIs.
        val query = """
            [out:json][timeout:18];
            (
              nwr["amenity"="place_of_worship"]["religion"="muslim"](around:$radiusMeters,$latStr,$lonStr);
              nwr["amenity"="place_of_worship"][!"religion"](around:$radiusMeters,$latStr,$lonStr);
              nwr["building"="mosque"](around:$radiusMeters,$latStr,$lonStr);
              nwr["amenity"~"^(mosque|musalla|prayer_room)$"](around:$radiusMeters,$latStr,$lonStr);
              nwr["name"~"مسجد|جامع|مصلى|مصلّى|mosque|masjid",i](around:$radiusMeters,$latStr,$lonStr);
              nwr["name:ar"~"مسجد|جامع|مصلى|مصلّى"](around:$radiusMeters,$latStr,$lonStr);
            );
            out center tags 250;
        """.trimIndent()

        var lastError: Exception? = null
        var overpassSucceeded = false
        val mergedMosques = mutableListOf<NearbyMosque>()

        // Source 1: Overpass API mirrors
        for (endpoint in overpassMirrors) {
            ensureActive()
            try {
                val requestBody = FormBody.Builder()
                    .add("data", query)
                    .build()
                val request = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .post(requestBody)
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val bodyStr = response.body?.string().orEmpty()
                        if (bodyStr.isNotBlank() && bodyStr.trimStart().startsWith("{")) {
                            val parsed = parseOverpassMosquesJson(bodyStr, centerLat, centerLon)
                            mergedMosques.addAll(parsed)
                            overpassSucceeded = true
                        }
                    } else {
                        lastError = Exception("Overpass HTTP ${response.code}")
                    }
                }
                if (overpassSucceeded) break
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }

        // Source 2: Supplement with Komoot Photon whenever Overpass failed OR returned fewer than 25 mosques
        if (!overpassSucceeded || mergedMosques.size < 25) {
            ensureActive()
            val photonResults = fetchMosquesFromPhoton(centerLat, centerLon, radiusMeters)
            mergedMosques.addAll(photonResults)
        }

        // Source 3: Supplement with Nominatim whenever merged coverage is still sparse (< 15 mosques)
        if (mergedMosques.size < 15) {
            ensureActive()
            val nominatimResults = fetchMosquesFromNominatim(centerLat, centerLon, radiusMeters)
            mergedMosques.addAll(nominatimResults)
        }

        val combinedUnique = deduplicateAndSortMosques(mergedMosques)
        if (combinedUnique.isNotEmpty()) {
            saveCachedMosquesForArea(context, centerLat, centerLon, radiusMeters, combinedUnique)
            return@withContext Result.success(combinedUnique)
        }

        // Source 4: Previously cached real mosques for this exact area (if available)
        val cachedFallback = loadCachedMosquesForArea(context, centerLat, centerLon, radiusMeters)
        if (cachedFallback.isNotEmpty()) {
            return@withContext Result.success(cachedFallback)
        }

        if (overpassSucceeded) {
            return@withContext Result.success(emptyList())
        }

        Result.failure(lastError ?: Exception("تعذر الاتصال بخدمة الخرائط"))
    }

    private suspend fun fetchMosquesFromPhoton(
        centerLat: Double,
        centerLon: Double,
        radiusMeters: Int
    ): List<NearbyMosque> {
        val latStr = String.format(Locale.US, "%.5f", centerLat)
        val lonStr = String.format(Locale.US, "%.5f", centerLon)
        val combined = mutableListOf<NearbyMosque>()
        val queries = listOf("جامع", "مسجد", "مصلى", "mosque")

        for (q in queries) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            try {
                val encoded = URLEncoder.encode(q, "UTF-8")
                val url = "https://photon.komoot.io/api/?q=$encoded&lat=$latStr&lon=$lonStr&limit=50"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        if (body.isNotBlank()) {
                            combined.addAll(parsePhotonMosquesJson(body, centerLat, centerLon, radiusMeters))
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // try next query
            }
            if (combined.size >= 50) break
        }
        return deduplicateAndSortMosques(combined)
    }

    fun parsePhotonMosquesJson(
        jsonBody: String,
        centerLat: Double,
        centerLon: Double,
        radiusMeters: Int
    ): List<NearbyMosque> {
        if (jsonBody.isBlank()) return emptyList()
        val root = JSONObject(jsonBody)
        val features = root.optJSONArray("features") ?: return emptyList()
        val out = mutableListOf<NearbyMosque>()
        val maxDist = radiusMeters.toDouble()

        for (i in 0 until features.length()) {
            val feature = features.optJSONObject(i) ?: continue
            val geometry = feature.optJSONObject("geometry") ?: continue
            val coords = geometry.optJSONArray("coordinates") ?: continue
            if (coords.length() < 2) continue
            val lon = coords.optDouble(0, Double.NaN)
            val lat = coords.optDouble(1, Double.NaN)
            if (lat.isNaN() || lon.isNaN()) continue

            val dist = calculateDistanceMeters(centerLat, centerLon, lat, lon)
            if (dist > maxDist) continue

            val props = feature.optJSONObject("properties") ?: continue
            val osmValue = props.optString("osm_value").lowercase(Locale.US)
            val name = props.optString("name").trim()
            val isMosquePoi = osmValue == "place_of_worship" || osmValue == "mosque" ||
                name.contains("مسجد") || name.contains("جامع") || name.contains("مصلى") ||
                name.contains("mosque", ignoreCase = true) || name.contains("masjid", ignoreCase = true)
            if (!isMosquePoi) continue

            val finalName = name.ifBlank { "مسجد" }
            val district = props.optString("district").takeIf { it.isNotBlank() }
                ?: props.optString("locality").takeIf { it.isNotBlank() }
            val street = props.optString("street").takeIf { it.isNotBlank() }
            val city = props.optString("city").takeIf { it.isNotBlank() }
            val neighborhood = listOfNotNull(district, street, city).joinToString(" - ")
                .ifBlank { "مسجد قريب على الخريطة" }

            val osmId = props.optLong("osm_id", (i + 1).toLong())
            val osmType = props.optString("osm_type", "p")

            out.add(
                NearbyMosque(
                    id = "ph_${osmType}_$osmId",
                    name = finalName,
                    neighborhood = neighborhood,
                    latitude = lat,
                    longitude = lon,
                    distanceMeters = dist,
                    walkingMinutes = calculateWalkingMinutes(dist),
                    bearingDegrees = calculateBearing(centerLat, centerLon, lat, lon),
                    address = "$neighborhood • يبعد ${formatDistance(dist)}"
                )
            )
        }
        return deduplicateAndSortMosques(out)
    }

    private suspend fun fetchMosquesFromNominatim(
        centerLat: Double,
        centerLon: Double,
        radiusMeters: Int
    ): List<NearbyMosque> {
        // Build approximate viewbox around centerLat/centerLon
        val latDelta = (radiusMeters / 111320.0).coerceAtLeast(0.01)
        val lonScale = cos(Math.toRadians(centerLat)).coerceAtLeast(0.2)
        val lonDelta = (radiusMeters / (111320.0 * lonScale)).coerceAtLeast(0.01)
        val left = String.format(Locale.US, "%.5f", centerLon - lonDelta)
        val right = String.format(Locale.US, "%.5f", centerLon + lonDelta)
        val top = String.format(Locale.US, "%.5f", centerLat + latDelta)
        val bottom = String.format(Locale.US, "%.5f", centerLat - latDelta)

        val combined = mutableListOf<NearbyMosque>()
        val queries = listOf("مسجد", "جامع", "مصلى", "mosque")
        for (q in queries) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            try {
                val encoded = URLEncoder.encode(q, "UTF-8")
                val url = "https://nominatim.openstreetmap.org/search?format=json&q=$encoded&bounded=1&viewbox=$left,$top,$right,$bottom&limit=45&accept-language=ar"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        if (body.isNotBlank()) {
                            combined.addAll(parseNominatimMosquesJson(body, centerLat, centerLon, radiusMeters))
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // try next query
            }
            if (combined.size >= 40) break
        }
        return deduplicateAndSortMosques(combined)
    }

    fun parseNominatimMosquesJson(
        jsonBody: String,
        centerLat: Double,
        centerLon: Double,
        radiusMeters: Int
    ): List<NearbyMosque> {
        if (jsonBody.isBlank()) return emptyList()
        val arr = JSONArray(jsonBody)
        val out = mutableListOf<NearbyMosque>()
        val maxDist = radiusMeters.toDouble()

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val lat = obj.optString("lat").toDoubleOrNull() ?: continue
            val lon = obj.optString("lon").toDoubleOrNull() ?: continue
            val dist = calculateDistanceMeters(centerLat, centerLon, lat, lon)
            if (dist > maxDist) continue

            val osmClass = obj.optString("class").lowercase(Locale.US)
            if (osmClass == "highway" || osmClass == "shop" || osmClass == "boundary") continue

            val display = obj.optString("display_name").trim()
            val shortName = obj.optString("name").trim().ifBlank {
                display.split("،", ",").firstOrNull()?.trim().orEmpty()
            }.ifBlank { "مسجد" }

            val parts = display.split("،", ",").map { it.trim() }.filter { it.isNotBlank() }
            val neighborhood = parts.drop(1).take(2).joinToString(" - ")
                .ifBlank { "مسجد قريب على الخريطة" }

            val osmId = obj.optLong("osm_id", (i + 1).toLong())
            out.add(
                NearbyMosque(
                    id = "nom_$osmId",
                    name = shortName,
                    neighborhood = neighborhood,
                    latitude = lat,
                    longitude = lon,
                    distanceMeters = dist,
                    walkingMinutes = calculateWalkingMinutes(dist),
                    bearingDegrees = calculateBearing(centerLat, centerLon, lat, lon),
                    address = "$neighborhood • يبعد ${formatDistance(dist)}"
                )
            )
        }
        return deduplicateAndSortMosques(out)
    }

    private fun deduplicateAndSortMosques(items: List<NearbyMosque>): List<NearbyMosque> {
        val unique = mutableListOf<NearbyMosque>()
        for (candidate in items.sortedBy { it.distanceMeters }) {
            val candName = candidate.name.trim().lowercase(Locale.ROOT)
            val existingIdx = unique.indexOfFirst { existing ->
                val sameCoords = calculateDistanceMeters(
                    existing.latitude, existing.longitude,
                    candidate.latitude, candidate.longitude
                ) <= 35.0
                if (!sameCoords) return@indexOfFirst false
                val exName = existing.name.trim().lowercase(Locale.ROOT)
                exName == candName || exName == "مسجد" || candName == "مسجد" ||
                    exName.contains(candName) || candName.contains(exName)
            }
            if (existingIdx < 0) {
                unique.add(candidate)
            } else {
                // Keep whichever entry has a more descriptive name or richer amenities
                val existing = unique[existingIdx]
                val candScore = (if (candidate.name != "مسجد") 3 else 0) +
                    (if (candidate.neighborhood != "مسجد قريب على الخريطة") 2 else 0) +
                    (if (candidate.hasWomenPrayerArea || candidate.hasWuduAndToilets || candidate.hasParking) 2 else 0)
                val exScore = (if (existing.name != "مسجد") 3 else 0) +
                    (if (existing.neighborhood != "مسجد قريب على الخريطة") 2 else 0) +
                    (if (existing.hasWomenPrayerArea || existing.hasWuduAndToilets || existing.hasParking) 2 else 0)
                if (candScore > exScore) {
                    unique[existingIdx] = candidate
                }
            }
        }
        return unique.sortedBy { it.distanceMeters }
    }

    private fun isLikelyMosqueOsmElement(tags: JSONObject?): Boolean {
        if (tags == null) return false
        val religion = tags.optString("religion").trim().lowercase(Locale.US)
        if (religion.isNotBlank() && religion != "muslim" && religion != "islam") {
            return false
        }
        val amenity = tags.optString("amenity").trim().lowercase(Locale.US)
        val building = tags.optString("building").trim().lowercase(Locale.US)
        if (amenity == "place_of_worship" || amenity == "mosque" || amenity == "musalla" || amenity == "prayer_room" || building == "mosque") {
            return true
        }
        // Exclude streets, bus stops, shops, or non-worship amenities that merely reference a mosque in their name
        val excludedKeys = listOf("highway", "shop", "public_transport", "railway", "leisure", "tourism")
        if (excludedKeys.any { tags.optString(it).isNotBlank() }) return false
        if (amenity.isNotBlank()) return false

        val anyName = listOf(
            tags.optString("name:ar"),
            tags.optString("name"),
            tags.optString("alt_name:ar"),
            tags.optString("official_name")
        ).joinToString(" ").lowercase(Locale.ROOT)
        return anyName.contains("مسجد") || anyName.contains("جامع") ||
            anyName.contains("مصلى") || anyName.contains("مصلّى") ||
            anyName.contains("mosque") || anyName.contains("masjid")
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
        val results = mutableListOf<NearbyMosque>()

        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            val centerObj = el.optJSONObject("center")
            val lat = if (el.has("lat")) el.optDouble("lat", Double.NaN) else centerObj?.optDouble("lat", Double.NaN) ?: Double.NaN
            val lon = if (el.has("lon")) el.optDouble("lon", Double.NaN) else centerObj?.optDouble("lon", Double.NaN) ?: Double.NaN
            if (lat.isNaN() || lon.isNaN()) continue

            val tags = el.optJSONObject("tags")
            if (!isLikelyMosqueOsmElement(tags)) continue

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
                .ifBlank { "مسجد قريب على الخريطة" }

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

        return deduplicateAndSortMosques(results)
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

    fun calculateDrivingMinutes(meters: Double): Int {
        // Urban driving speed ~ 30 km/h = 500 m/min
        return max(1, (meters / 500.0).roundToInt())
    }

    /**
     * Geocodes any Arabic or English city, neighborhood, street, or landmark into coordinates
     * using OpenStreetMap Nominatim so the user can explore mosques in any region on the map.
     */
    suspend fun searchPlacesOnMap(query: String, limit: Int = 5): Result<List<MapPlaceResult>> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@withContext Result.success(emptyList())
            var lastError: Exception? = null
            // 1. Primary: OpenStreetMap Nominatim
            try {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val url =
                    "https://nominatim.openstreetmap.org/search?format=json&limit=${limit.coerceIn(1, 10)}&accept-language=ar&q=$encoded"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty()
                        val parsed = parseNominatimPlacesJson(body)
                        if (parsed.isNotEmpty()) return@withContext Result.success(parsed)
                    } else {
                        lastError = Exception("Nominatim HTTP ${response.code}")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }

            // 2. Fallback: Komoot Photon Geocoder
            try {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val url = "https://photon.komoot.io/api/?q=$encoded&limit=${limit.coerceIn(1, 10)}"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty()
                        val root = JSONObject(body)
                        val features = root.optJSONArray("features")
                        val out = mutableListOf<MapPlaceResult>()
                        if (features != null) {
                            for (i in 0 until features.length()) {
                                val f = features.optJSONObject(i) ?: continue
                                val coords = f.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
                                if (coords.length() < 2) continue
                                val lon = coords.optDouble(0, Double.NaN)
                                val lat = coords.optDouble(1, Double.NaN)
                                if (lat.isNaN() || lon.isNaN()) continue
                                val p = f.optJSONObject("properties") ?: continue
                                val name = p.optString("name").trim()
                                val city = p.optString("city").trim()
                                val country = p.optString("country").trim()
                                val display = listOf(name, city, country).filter { it.isNotBlank() }.joinToString("، ")
                                if (display.isBlank()) continue
                                out.add(
                                    MapPlaceResult(
                                        displayName = display,
                                        shortName = name.ifBlank { display },
                                        latitude = lat,
                                        longitude = lon
                                    )
                                )
                            }
                        }
                        return@withContext Result.success(out)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (lastError == null) lastError = e
            }

            Result.failure(lastError ?: Exception("تعذر البحث عن المنطقة"))
        }

    fun parseNominatimPlacesJson(jsonBody: String): List<MapPlaceResult> {
        if (jsonBody.isBlank()) return emptyList()
        val arr = JSONArray(jsonBody)
        val out = mutableListOf<MapPlaceResult>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val lat = obj.optString("lat").toDoubleOrNull() ?: continue
            val lon = obj.optString("lon").toDoubleOrNull() ?: continue
            val display = obj.optString("display_name").trim()
            if (display.isBlank()) continue
            val short = obj.optString("name").trim().ifBlank {
                display.split("،", ",").firstOrNull()?.trim().orEmpty()
            }
            out.add(
                MapPlaceResult(
                    displayName = display,
                    shortName = short.ifBlank { display },
                    latitude = lat,
                    longitude = lon
                )
            )
        }
        return out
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

    /**
     * Shares a mosque's name, distance, and Google Maps link via Android's share sheet.
     */
    fun shareMosqueLocation(context: Context, mosque: NearbyMosque) {
        val latStr = String.format(Locale.US, "%.6f", mosque.latitude)
        val lonStr = String.format(Locale.US, "%.6f", mosque.longitude)
        val mapUrl = "https://www.google.com/maps/search/?api=1&query=$latStr,$lonStr"
        val shareText = buildString {
            append("🕌 ${mosque.name}\n")
            if (mosque.neighborhood.isNotBlank()) {
                append("📍 ${mosque.neighborhood}\n")
            }
            append("📏 المسافة: ${formatDistance(mosque.distanceMeters)} (قرابة ${mosque.walkingMinutes} د سيراً)\n")
            append("🗺️ الموقع على الخريطة:\n$mapUrl\n\n")
            append("تمت المشاركة عبر تطبيق سَدْف")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة موقع المسجد"))
    }
}
