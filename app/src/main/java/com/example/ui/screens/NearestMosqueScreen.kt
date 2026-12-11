package com.example.ui.screens

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Accessible
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.LocalParking
import androidx.compose.material.icons.outlined.Woman
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.CompassMath
import com.example.service.LocationHelper
import com.example.service.MapPlaceResult
import com.example.service.NearbyMosque
import com.example.service.UserCoordinates
import com.example.service.UserPreferencesRepository
import com.example.service.rememberCompassState
import com.example.ui.components.LiveMosqueDirectionBadge
import com.example.ui.components.LiveOsmMosqueMap
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private enum class MosqueVisualMode { MAP, RADAR }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearestMosqueScreen(
    userPrefs: UserPreferencesRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val settings by userPrefs.settings.collectAsState()

    val currentCity = remember(
        settings.selectedCityId,
        settings.useAutoLocation,
        settings.autoLocationName,
        settings.autoLocationLat,
        settings.autoLocationLon
    ) {
        userPrefs.resolveActiveCity(settings)
    }

    var hasPermission by remember {
        mutableStateOf(LocationHelper.hasLocationPermission(context))
    }
    var userCoords by remember { mutableStateOf<UserCoordinates?>(null) }
    var isLocating by remember { mutableStateOf(false) }
    var isFetchingMosques by remember { mutableStateOf(false) }
    var fetchError by remember { mutableStateOf<String?>(null) }
    var mosques by remember { mutableStateOf<List<NearbyMosque>>(emptyList()) }
    var selectedFilter by remember { mutableStateOf("الكل") }
    var selectedSort by remember { mutableStateOf("الأقرب") }
    var selectedMosque by remember { mutableStateOf<NearbyMosque?>(null) }
    var visualMode by remember { mutableStateOf(MosqueVisualMode.MAP) }
    var searchRadiusMeters by remember { mutableIntStateOf(3000) }
    var searchQuery by remember { mutableStateOf("") }

    // Map exploration & Nominatim place search states
    var searchCenterLat by remember { mutableStateOf<Double?>(null) }
    var searchCenterLon by remember { mutableStateOf<Double?>(null) }
    var customSearchAreaLabel by remember { mutableStateOf<String?>(null) }
    var placeResults by remember { mutableStateOf<List<MapPlaceResult>>(emptyList()) }
    var isSearchingPlace by remember { mutableStateOf(false) }
    var placeSearchMessage by remember { mutableStateOf<String?>(null) }
    var centerOnSelectedTrigger by remember { mutableIntStateOf(0) }

    // Concurrency & race-condition guards so older slow requests never overwrite newer results
    var activeFetchJob by remember { mutableStateOf<Job?>(null) }
    var activeLocationJob by remember { mutableStateOf<Job?>(null) }
    var fetchRequestToken by remember { mutableIntStateOf(0) }
    var lastLoadedCenterLat by remember { mutableStateOf<Double?>(null) }
    var lastLoadedCenterLon by remember { mutableStateOf<Double?>(null) }

    fun fetchMosquesForCoords(lat: Double, lon: Double, radius: Int) {
        activeFetchJob?.cancel()
        val requestToken = ++fetchRequestToken
        val isSameArea = lastLoadedCenterLat != null && lastLoadedCenterLon != null &&
            LocationHelper.calculateDistanceMeters(
                lastLoadedCenterLat!!,
                lastLoadedCenterLon!!,
                lat,
                lon
            ) <= 2500.0

        // Show cached real mosques immediately if we don't have mosques for this area yet
        if (!isSameArea || mosques.isEmpty()) {
            val cached = LocationHelper.loadCachedMosquesForArea(context, lat, lon, radius)
            if (cached.isNotEmpty()) {
                mosques = cached
                selectedMosque = cached.firstOrNull()
            }
        }

        activeFetchJob = coroutineScope.launch {
            isFetchingMosques = true
            fetchError = null
            val result = LocationHelper.fetchRealNearbyMosques(
                centerLat = lat,
                centerLon = lon,
                radiusMeters = radius,
                context = context.applicationContext
            )
            // Ignore stale results if a newer search started while this request was in flight
            if (requestToken != fetchRequestToken) return@launch
            isFetchingMosques = false

            result.onSuccess { list ->
                lastLoadedCenterLat = lat
                lastLoadedCenterLon = lon
                mosques = list
                selectedMosque = list.firstOrNull { it.id == selectedMosque?.id } ?: list.firstOrNull()
                if (list.isEmpty()) {
                    val kmLabel = radius / 1000
                    fetchError = "لم يتم العثور على مساجد مسجلة ضمن $kmLabel كم في قاعدة الخرائط المفتوحة، جرّب توسيع النطاق إلى 5 أو 10 كم أو افتح خرائط Google."
                } else {
                    fetchError = null
                }
            }.onFailure {
                // Never wipe out already-discovered mosques for the same area on a transient failure
                if (mosques.isNotEmpty() && isSameArea) {
                    Toast.makeText(
                        context,
                        "تعذر تحديث المساجد مؤقتاً؛ يتم عرض آخر نتائج محفوظة.",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    mosques = emptyList()
                    selectedMosque = null
                    fetchError = "تعذر جلب قائمة المساجد الحقيقية حالياً (تحقق من الاتصال بالإنترنت)، أو افتح خرائط Google مباشرة."
                }
            }
        }
    }

    fun searchMosquesAtCustomPoint(lat: Double, lon: Double, label: String) {
        searchCenterLat = lat
        searchCenterLon = lon
        customSearchAreaLabel = label
        placeResults = emptyList()
        placeSearchMessage = null
        selectedFilter = "الكل"
        visualMode = MosqueVisualMode.MAP
        fetchMosquesForCoords(lat, lon, searchRadiusMeters)
    }

    fun performPlaceSearch() {
        val q = searchQuery.trim()
        if (q.length < 2) {
            Toast.makeText(context, "اكتب اسم حي أو شارع أو مدينة للبحث على الخريطة", Toast.LENGTH_SHORT).show()
            return
        }
        coroutineScope.launch {
            isSearchingPlace = true
            placeSearchMessage = null
            val res = LocationHelper.searchPlacesOnMap(q, limit = 5)
            isSearchingPlace = false
            res.onSuccess { places ->
                placeResults = places
                if (places.isEmpty()) {
                    placeSearchMessage = "لم يُعثر على منطقة مطابقة لـ «$q» في الخرائط المفتوحة."
                }
            }.onFailure {
                placeResults = emptyList()
                placeSearchMessage = "تعذر البحث عن المنطقة حالياً؛ تحقق من الاتصال بالإنترنت."
            }
        }
    }

    fun loadLocationAndMosques(showToast: Boolean = false) {
        activeLocationJob?.cancel()
        activeFetchJob?.cancel()
        activeLocationJob = coroutineScope.launch {
            isLocating = true
            fetchError = null
            searchCenterLat = null
            searchCenterLon = null
            customSearchAreaLabel = null
            placeResults = emptyList()
            placeSearchMessage = null

            val resolvedCoords = if (hasPermission) {
                val resolved = LocationHelper.detectAndResolveLocation(context)
                if (resolved != null) {
                    userPrefs.saveAutoDetectedLocation(resolved)
                    if (showToast) {
                        Toast.makeText(
                            context,
                            "تم تحديد موقعك: ${resolved.displayTitle} (${resolved.countryName}) 📍",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    UserCoordinates(
                        latitude = resolved.latitude,
                        longitude = resolved.longitude,
                        isGpsActive = true,
                        label = "${resolved.displayTitle} - ${resolved.countryName} (GPS)"
                    )
                } else {
                    if (showToast) {
                        Toast.makeText(context, "تعذر التقاط إشارة GPS، سيتم البحث حول ${currentCity.nameArabic}", Toast.LENGTH_SHORT).show()
                    }
                    UserCoordinates(
                        latitude = currentCity.latitude,
                        longitude = currentCity.longitude,
                        label = "${currentCity.nameArabic} - ${currentCity.country}"
                    )
                }
            } else {
                UserCoordinates(
                    latitude = currentCity.latitude,
                    longitude = currentCity.longitude,
                    label = "${currentCity.nameArabic} - ${currentCity.country}"
                )
            }

            userCoords = resolvedCoords
            isLocating = false

            fetchMosquesForCoords(resolvedCoords.latitude, resolvedCoords.longitude, searchRadiusMeters)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasPermission = granted
        if (granted) {
            loadLocationAndMosques(showToast = true)
        } else {
            Toast.makeText(context, "تم رفض إذن الموقع، سيتم البحث حول المدينة المحددة", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        loadLocationAndMosques(showToast = false)
    }

    val userLat = userCoords?.latitude ?: currentCity.latitude
    val userLon = userCoords?.longitude ?: currentCity.longitude
    val activeLat = searchCenterLat ?: userLat
    val activeLon = searchCenterLon ?: userLon

    // Live phone compass state for rotating radar, map heading cone, and selected mosque pointer
    val compassState = rememberCompassState(latitude = userLat, longitude = userLon)

    val filteredMosques = remember(mosques, selectedFilter, searchQuery, selectedSort, customSearchAreaLabel) {
        val q = searchQuery.trim()
        val filtered = mosques.filter { mosque ->
            val matchesFilter = when (selectedFilter) {
                "أقل من 500م" -> mosque.distanceMeters <= 500
                "أقل من 1 كم" -> mosque.distanceMeters <= 1000
                "مصلى نساء" -> mosque.hasWomenPrayerArea
                "مواقف" -> mosque.hasParking
                else -> true
            }
            // If exploring a custom area searched by place name, don't filter out mosques by the place query itself
            val matchesQuery = q.isEmpty() ||
                customSearchAreaLabel != null ||
                mosque.name.contains(q, ignoreCase = true) ||
                mosque.neighborhood.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
        when (selectedSort) {
            "أقل مشي" -> filtered.sortedBy { it.walkingMinutes }
            "أبجدياً" -> filtered.sortedBy { it.name }
            else -> filtered.sortedBy { it.distanceMeters }
        }
    }

    LaunchedEffect(filteredMosques) {
        if (selectedMosque == null || filteredMosques.none { it.id == selectedMosque?.id }) {
            selectedMosque = filteredMosques.firstOrNull()
        }
    }

    val defaultZoomForRadius = when (searchRadiusMeters) {
        1000 -> 16
        3000 -> 15
        5000 -> 14
        else -> 13
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "أقرب المساجد إليك",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = userCoords?.label ?: "${currentCity.nameArabic} - ${currentCity.country}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("mosque_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (!hasPermission) {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            } else {
                                loadLocationAndMosques(showToast = true)
                            }
                        },
                        modifier = Modifier.testTag("refresh_location_btn")
                    ) {
                        if (isLocating || isFetchingMosques) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = IslamicGreenPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                Icons.Filled.MyLocation,
                                contentDescription = "تحديد موقعي الآن",
                                tint = IslamicGreenPrimary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Permission Banner (if not granted)
            if (!hasPermission) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.LocationSearching,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "تفعيل الموقع المباشر (GPS)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "لإيجاد المساجد الحقيقية المحيطة بك بدقة",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                            ) {
                                Text("تفعيل", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            // View Mode Toggle (Interactive Live Map vs Live Compass Radar) + Radius Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (visualMode == MosqueVisualMode.MAP) IslamicGreenPrimary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { visualMode = MosqueVisualMode.MAP }
                                .testTag("mosque_mode_map_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Icon(
                                    Icons.Filled.Map,
                                    contentDescription = null,
                                    tint = if (visualMode == MosqueVisualMode.MAP) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "خريطة حية",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (visualMode == MosqueVisualMode.MAP) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (visualMode == MosqueVisualMode.RADAR) IslamicGreenPrimary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { visualMode = MosqueVisualMode.RADAR }
                                .testTag("mosque_mode_radar_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Icon(
                                    Icons.Filled.Radar,
                                    contentDescription = null,
                                    tint = if (visualMode == MosqueVisualMode.RADAR) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "رادار حي",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (visualMode == MosqueVisualMode.RADAR) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Flexible Search Radius Chips (1 / 3 / 5 / 10 km)
                    val radiusOptions = listOf(1000 to "نطاق 1 كم", 3000 to "نطاق 3 كم", 5000 to "نطاق 5 كم", 10000 to "نطاق 10 كم")
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(radiusOptions) { (radiusMeters, label) ->
                            val isSelected = searchRadiusMeters == radiusMeters
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (searchRadiusMeters != radiusMeters) {
                                        searchRadiusMeters = radiusMeters
                                        fetchMosquesForCoords(activeLat, activeLon, radiusMeters)
                                    }
                                },
                                label = {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = IslamicGoldPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("radius_chip_$radiusMeters")
                            )
                        }
                    }
                }
            }

            // Interactive Live Map OR Live Rotating Compass Radar
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1E17)),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = androidx.compose.ui.graphics.SolidColor(IslamicGoldPrimary.copy(alpha = 0.45f))
                    )
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (visualMode == MosqueVisualMode.MAP) {
                            LiveOsmMosqueMap(
                                userLat = userLat,
                                userLon = userLon,
                                searchCenterLat = activeLat,
                                searchCenterLon = activeLon,
                                mosques = filteredMosques,
                                selectedMosque = selectedMosque,
                                centerOnSelectedTrigger = centerOnSelectedTrigger,
                                compass = compassState,
                                defaultZoom = defaultZoomForRadius,
                                onSelectMosque = { m ->
                                    selectedMosque = m
                                    centerOnSelectedTrigger++
                                },
                                onSearchThisArea = { lat, lon ->
                                    searchMosquesAtCustomPoint(lat, lon, "منطقة مختارة على الخريطة")
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            MosqueRadarCanvas(
                                mosques = filteredMosques,
                                selectedMosque = selectedMosque,
                                searchRadiusMeters = searchRadiusMeters,
                                compassAzimuth = if (compassState.hasCompassSensor && compassState.isReceivingData) {
                                    compassState.azimuthDegrees
                                } else 0f,
                                isCompassLive = compassState.hasCompassSensor && compassState.isReceivingData,
                                onSelectMosque = { m -> selectedMosque = m },
                                modifier = Modifier.fillMaxSize()
                            )

                            // Radar Legend / Info Badge
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF10B981))
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "رادار حي (${searchRadiusMeters / 1000} كم)",
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = if (compassState.hasCompassSensor && compassState.isReceivingData) {
                                        "يدور الرادار تلقائياً مع اتجاه هاتفك • اضغط على مسجد"
                                    } else {
                                        "موقعك في المركز • اضغط على المسجد لمعاينته"
                                    },
                                    fontSize = 10.sp,
                                    color = Color(0xFFA7F3D0),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (isFetchingMosques || isLocating) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Black.copy(alpha = 0.78f),
                                modifier = Modifier.align(Alignment.Center)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = IslamicGoldPrimary,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (isLocating) "جاري تحديد موقعك..." else "جاري البحث عن المساجد الحقيقية...",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Custom Explored Area Banner with 1-tap Return to GPS
            if (customSearchAreaLabel != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = IslamicGoldLight)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Explore,
                                    contentDescription = null,
                                    tint = IslamicGoldDark,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "نطاق البحث الحالي: $customSearchAreaLabel",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IslamicGoldDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = {
                                    searchCenterLat = null
                                    searchCenterLon = null
                                    customSearchAreaLabel = null
                                    fetchMosquesForCoords(userLat, userLon, searchRadiusMeters)
                                },
                                modifier = Modifier.testTag("return_to_gps_area_btn")
                            ) {
                                Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("العودة لموقعي", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Selected Mosque Detail Spotlight Card with Live Direction Pointer & Share
            if (selectedMosque != null) {
                item {
                    val m = selectedMosque!!
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(4.dp, RoundedCornerShape(20.dp)),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = CardDefaults.outlinedCardBorder().copy(
                            brush = androidx.compose.ui.graphics.SolidColor(IslamicGoldPrimary)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = m.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        color = IslamicGreenPrimary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = m.address,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = IslamicGreenLight
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = LocationHelper.formatDistance(m.distanceMeters),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = IslamicGreenPrimary
                                        )
                                        Text(
                                            text = "${m.walkingMinutes} د سيرًا • ${LocationHelper.calculateDrivingMinutes(m.distanceMeters)} د سيارة",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // Live Compass Pointer toward the selected mosque
                            LiveMosqueDirectionBadge(
                                mosqueBearingDegrees = m.bearingDegrees,
                                compass = compassState
                            )

                            if (m.hasWomenPrayerArea || m.hasParking || m.isWheelchairAccessible) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (m.hasWomenPrayerArea) {
                                        AmenityPill(icon = Icons.Outlined.Woman, label = "مصلى نساء")
                                    }
                                    if (m.hasParking) {
                                        AmenityPill(icon = Icons.Outlined.LocalParking, label = "مواقف")
                                    }
                                    if (m.isWheelchairAccessible) {
                                        AmenityPill(icon = Icons.Outlined.Accessible, label = "ميسر للحركة")
                                    }
                                }
                            }

                            // Navigation + Share Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        LocationHelper.openNavigationIntent(
                                            context = context,
                                            latitude = m.latitude,
                                            longitude = m.longitude,
                                            mosqueName = m.name
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("navigate_to_mosque_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                                ) {
                                    Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "ابدأ الاتجاه (Google Maps)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                FilledTonalIconButton(
                                    onClick = { LocationHelper.shareMosqueLocation(context, m) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("share_mosque_button"),
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = IslamicGreenLight,
                                        contentColor = IslamicGreenPrimary
                                    )
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = "مشاركة موقع المسجد")
                                }
                            }
                        }
                    }
                }
            }

            // Search Bar (Filter Mosques + Search Any District/City on Map) + Filters & Sort
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                if (it.isBlank()) {
                                    placeResults = emptyList()
                                    placeSearchMessage = null
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mosque_search_input"),
                            placeholder = { Text("اسم مسجد أو حي أو مدينة على الخريطة...", fontSize = 12.5.sp) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = {
                                        searchQuery = ""
                                        placeResults = emptyList()
                                        placeSearchMessage = null
                                    }) {
                                        Icon(Icons.Filled.Close, contentDescription = "مسح", modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { performPlaceSearch() }),
                            shape = RoundedCornerShape(14.dp)
                        )

                        FilledTonalButton(
                            onClick = { performPlaceSearch() },
                            enabled = !isSearchingPlace,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = IslamicGreenLight,
                                contentColor = IslamicGreenPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .testTag("search_map_place_btn")
                        ) {
                            if (isSearchingPlace) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = IslamicGreenPrimary
                                )
                            } else {
                                Icon(Icons.Filled.LocationOn, contentDescription = "بحث منطقة على الخريطة", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("خريطة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Nominatim Map Place Results
                    if (placeResults.isNotEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = CardDefaults.outlinedCardBorder()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    text = "اختر موقعاً للانتقال بالخريطة وجلب مساجده:",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IslamicGreenPrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                                placeResults.forEachIndexed { idx, place ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                searchMosquesAtCustomPoint(
                                                    lat = place.latitude,
                                                    lon = place.longitude,
                                                    label = place.shortName
                                                )
                                            }
                                            .padding(horizontal = 8.dp, vertical = 10.dp)
                                            .testTag("map_place_result_$idx"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.Place,
                                            contentDescription = null,
                                            tint = IslamicGoldPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = place.shortName,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = place.displayName,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            Icons.Filled.ChevronLeft,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else if (placeSearchMessage != null) {
                        Text(
                            text = placeSearchMessage!!,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val filters = listOf("الكل", "أقل من 500م", "أقل من 1 كم", "مصلى نساء", "مواقف")
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filters) { f ->
                            val isSelected = selectedFilter == f
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedFilter = f },
                                label = { Text(f, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = IslamicGreenPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    // Sort Chips
                    val sortOptions = listOf("الأقرب", "أقل مشي", "أبجدياً")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "الترتيب:",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        sortOptions.forEach { option ->
                            val isSelected = selectedSort == option
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedSort = option },
                                label = { Text(option, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = IslamicGoldPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("mosque_sort_$option")
                            )
                        }
                    }
                }
            }

            // Direct Google Maps Nearby Search Button
            item {
                OutlinedButton(
                    onClick = {
                        LocationHelper.openNearbyMosquesSearchInMaps(context, activeLat, activeLon)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_google_maps_mosques_btn"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.TravelExplore, contentDescription = null, tint = IslamicGreenPrimary, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "فتح جميع المساجد القريبة في خرائط Google",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = IslamicGreenPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Error / Empty state card
            if (fetchError != null && !isFetchingMosques && mosques.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Filled.Mosque,
                                contentDescription = null,
                                tint = IslamicGreenPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = fetchError!!,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { fetchMosquesForCoords(activeLat, activeLon, searchRadiusMeters) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                modifier = Modifier.testTag("retry_mosques_fetch_btn")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إعادة البحث", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Helpful card when mosques exist in area but current filter/search hides them
            if (mosques.isNotEmpty() && filteredMosques.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = IslamicGoldLight)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "لا توجد مساجد تطابق الفلتر أو عبارة البحث الحالية (يوجد ${mosques.size} مسجد في هذا النطاق).",
                                fontSize = 12.5.sp,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Button(
                                onClick = {
                                    selectedFilter = "الكل"
                                    searchQuery = ""
                                    placeResults = emptyList()
                                    placeSearchMessage = null
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                modifier = Modifier.testTag("reset_mosque_filters_btn")
                            ) {
                                Text("إظهار جميع المساجد (${mosques.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Mosque List Header
            if (filteredMosques.isNotEmpty()) {
                item {
                    Text(
                        text = "المساجد والجوامع القريبة (${filteredMosques.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }

            // List of Nearby Mosques
            items(filteredMosques, key = { it.id }) { mosque ->
                val isSelected = selectedMosque?.id == mosque.id
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedMosque = mosque
                            centerOnSelectedTrigger++
                        },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) IslamicGreenLight.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface
                    ),
                    border = if (isSelected) CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(IslamicGreenPrimary)) else null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Mosque,
                                contentDescription = null,
                                tint = if (isSelected) Color.White else IslamicGreenPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mosque.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = mosque.neighborhood,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = LocationHelper.formatDistance(mosque.distanceMeters),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = IslamicGreenPrimary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.DirectionsWalk,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "${mosque.walkingMinutes} د",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    Icons.Outlined.DirectionsCar,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "${LocationHelper.calculateDrivingMinutes(mosque.distanceMeters)} د",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        IconButton(
                            onClick = {
                                LocationHelper.openNavigationIntent(
                                    context = context,
                                    latitude = mosque.latitude,
                                    longitude = mosque.longitude,
                                    mosqueName = mosque.name
                                )
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Filled.Navigation,
                                contentDescription = "توجيه",
                                tint = IslamicGoldPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun AmenityPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(4.dp))
            Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
    }
}

/**
 * Live Compass-Driven Radar Canvas: rotates smoothly with the phone's heading so mosques ahead appear at top.
 */
@Composable
fun MosqueRadarCanvas(
    mosques: List<NearbyMosque>,
    selectedMosque: NearbyMosque?,
    searchRadiusMeters: Int,
    compassAzimuth: Float,
    isCompassLive: Boolean,
    onSelectMosque: (NearbyMosque) -> Unit,
    modifier: Modifier = Modifier
) {
    val radarMaxDistanceMeters = (searchRadiusMeters * 1.05f).coerceAtLeast(1000f)

    var continuousRadarRot by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(compassAzimuth, isCompassLive) {
        if (isCompassLive) {
            val target = -compassAzimuth
            val curNorm = CompassMath.normalizeDegrees(continuousRadarRot)
            val targetNorm = CompassMath.normalizeDegrees(target)
            continuousRadarRot += CompassMath.shortestAngleDelta(curNorm, targetNorm)
        } else {
            continuousRadarRot = 0f
        }
    }
    val animatedRadarRot by animateFloatAsState(
        targetValue = continuousRadarRot,
        animationSpec = tween(durationMillis = 120),
        label = "radar_heading_rot"
    )

    Canvas(
        modifier = modifier.pointerInput(mosques, compassAzimuth, isCompassLive, searchRadiusMeters) {
            detectTapGestures { tapOffset ->
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = minOf(size.width, size.height) * 0.44f
                val headingOffset = if (isCompassLive) compassAzimuth else 0f

                var closestMosque: NearbyMosque? = null
                var closestDistance = Float.MAX_VALUE

                mosques.forEach { mosque ->
                    val distFraction = (mosque.distanceMeters.toFloat() / radarMaxDistanceMeters).coerceIn(0.12f, 0.95f)
                    val r = distFraction * maxRadius
                    val relativeBearing = mosque.bearingDegrees - headingOffset
                    val angleRad = Math.toRadians((relativeBearing - 90).toDouble())
                    val x = center.x + (r * cos(angleRad)).toFloat()
                    val y = center.y + (r * sin(angleRad)).toFloat()

                    val d = kotlin.math.hypot(tapOffset.x - x, tapOffset.y - y)
                    if (d < 56f && d < closestDistance) {
                        closestDistance = d
                        closestMosque = mosque
                    }
                }

                closestMosque?.let { onSelectMosque(it) }
            }
        }
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxRadius = minOf(size.width, size.height) * 0.44f

        // Forward field-of-view cone at 12 o'clock when live compass is active
        if (isCompassLive) {
            val conePath = Path().apply {
                moveTo(center.x, center.y)
                lineTo(center.x - maxRadius * 0.42f, center.y - maxRadius)
                lineTo(center.x + maxRadius * 0.42f, center.y - maxRadius)
                close()
            }
            drawPath(
                path = conePath,
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF10B981).copy(alpha = 0.25f), Color.Transparent),
                    center = center,
                    radius = maxRadius
                )
            )
        }

        // 4 concentric range rings
        for (i in 1..4) {
            val radius = maxRadius * (i / 4f)
            drawCircle(
                color = Color(0xFF1B4D3E).copy(alpha = 0.55f),
                radius = radius,
                center = center,
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                )
            )
        }

        // Crosshairs
        drawLine(
            color = Color(0xFF1B4D3E).copy(alpha = 0.45f),
            start = Offset(center.x, center.y - maxRadius),
            end = Offset(center.x, center.y + maxRadius),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = Color(0xFF1B4D3E).copy(alpha = 0.45f),
            start = Offset(center.x - maxRadius, center.y),
            end = Offset(center.x + maxRadius, center.y),
            strokeWidth = 1.dp.toPx()
        )

        // Rotate mosque pins around center using live phone compass heading
        rotate(degrees = animatedRadarRot, pivot = center) {
            // Subtle Red North tick on perimeter
            drawCircle(
                color = Color(0xFFEF4444),
                radius = 4.dp.toPx(),
                center = Offset(center.x, center.y - maxRadius)
            )

            mosques.forEach { mosque ->
                val isSelected = selectedMosque?.id == mosque.id
                val distFraction = (mosque.distanceMeters.toFloat() / radarMaxDistanceMeters).coerceIn(0.12f, 0.95f)
                val r = distFraction * maxRadius
                val angleRad = Math.toRadians((mosque.bearingDegrees - 90).toDouble())
                val x = center.x + (r * cos(angleRad)).toFloat()
                val y = center.y + (r * sin(angleRad)).toFloat()
                val pos = Offset(x, y)

                if (isSelected) {
                    drawCircle(
                        color = Color(0xFFFBBF24).copy(alpha = 0.35f),
                        radius = 16.dp.toPx(),
                        center = pos
                    )
                }

                drawCircle(
                    color = if (isSelected) Color(0xFFFBBF24) else Color(0xFF10B981),
                    radius = if (isSelected) 8.dp.toPx() else 6.dp.toPx(),
                    center = pos
                )

                drawCircle(
                    color = Color.White,
                    radius = if (isSelected) 3.5.dp.toPx() else 2.5.dp.toPx(),
                    center = pos
                )
            }
        }

        // User center dot
        drawCircle(color = Color(0xFF38BDF8).copy(alpha = 0.25f), radius = 18.dp.toPx(), center = center)
        drawCircle(color = Color(0xFF0284C7), radius = 7.dp.toPx(), center = center)
        drawCircle(color = Color.White, radius = 3.dp.toPx(), center = center)
    }
}
