package com.example.ui.screens

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Accessible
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.LocationHelper
import com.example.service.NearbyMosque
import com.example.service.PrayerTimeCalculator
import com.example.service.UserCoordinates
import com.example.service.UserPreferencesRepository
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearestMosqueScreen(
    userPrefs: UserPreferencesRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val settings by userPrefs.settings.collectAsState()

    val currentCity = remember(settings.selectedCityId) {
        PrayerTimeCalculator.predefinedCities.find { it.id == settings.selectedCityId }
            ?: PrayerTimeCalculator.predefinedCities.first()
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
    var selectedMosque by remember { mutableStateOf<NearbyMosque?>(null) }

    fun loadLocationAndMosques(showToast: Boolean = false) {
        coroutineScope.launch {
            isLocating = true
            fetchError = null

            val resolvedCoords = if (hasPermission) {
                val loc = LocationHelper.requestFreshLocation(context)
                if (loc != null) {
                    if (showToast) {
                        Toast.makeText(context, "تم تحديد موقعك بدقة عبر GPS 📍", Toast.LENGTH_SHORT).show()
                    }
                    loc
                } else {
                    if (showToast) {
                        Toast.makeText(context, "تعذر التقاط إشارة GPS، سيتم البحث حول ${currentCity.nameArabic}", Toast.LENGTH_SHORT).show()
                    }
                    UserCoordinates(
                        latitude = currentCity.latitude,
                        longitude = currentCity.longitude,
                        label = "${currentCity.nameArabic} (المدينة المحددة)"
                    )
                }
            } else {
                UserCoordinates(
                    latitude = currentCity.latitude,
                    longitude = currentCity.longitude,
                    label = "${currentCity.nameArabic} (المدينة المحددة)"
                )
            }

            userCoords = resolvedCoords
            isLocating = false

            isFetchingMosques = true
            val result = LocationHelper.fetchRealNearbyMosques(
                centerLat = resolvedCoords.latitude,
                centerLon = resolvedCoords.longitude,
                radiusMeters = 3000
            )
            isFetchingMosques = false

            result.onSuccess { list ->
                mosques = list
                selectedMosque = list.firstOrNull()
                if (list.isEmpty()) {
                    fetchError = "لم يتم العثور على مساجد مسجلة ضمن 3 كم في قاعدة بيانات الخرائط المفتوحة، يمكنك عرض جميع المساجد مباشرة عبر خرائط Google."
                }
            }.onFailure {
                mosques = emptyList()
                selectedMosque = null
                fetchError = "تعذر جلب قائمة المساجد الحقيقية حالياً (تحقق من الاتصال بالإنترنت)، أو افتح خرائط Google مباشرة."
            }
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

    val activeLat = userCoords?.latitude ?: currentCity.latitude
    val activeLon = userCoords?.longitude ?: currentCity.longitude

    val filteredMosques = remember(mosques, selectedFilter) {
        when (selectedFilter) {
            "أقل من 500م" -> mosques.filter { it.distanceMeters <= 500 }
            "أقل من 1 كم" -> mosques.filter { it.distanceMeters <= 1000 }
            "أقل من 2 كم" -> mosques.filter { it.distanceMeters <= 2000 }
            else -> mosques
        }
    }

    LaunchedEffect(filteredMosques) {
        if (selectedMosque == null || filteredMosques.none { it.id == selectedMosque?.id }) {
            selectedMosque = filteredMosques.firstOrNull()
        }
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
                            text = userCoords?.label ?: currentCity.nameArabic,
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
                        Icon(Icons.Filled.ArrowForward, contentDescription = "رجوع")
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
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

            // Interactive Radar / Map Canvas
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1E17)),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(IslamicGoldPrimary.copy(alpha = 0.4f)))
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        MosqueRadarCanvas(
                            mosques = filteredMosques,
                            selectedMosque = selectedMosque,
                            onSelectMosque = { m -> selectedMosque = m },
                            modifier = Modifier.fillMaxSize()
                        )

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
                                    text = "رادار المساجد (نطاق 3 كم)",
                                    fontSize = 11.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        // Center User Pin Label
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "موقعك في المركز • اضغط على المسجد لمعاينته",
                                fontSize = 10.sp,
                                color = Color(0xFFA7F3D0),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Direct Google Maps Nearby Search Button (Guaranteed real map view)
            item {
                OutlinedButton(
                    onClick = {
                        LocationHelper.openNearbyMosquesSearchInMaps(context, activeLat, activeLon)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("open_google_maps_mosques_btn"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.Map, contentDescription = null, tint = IslamicGreenPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "فتح جميع المساجد القريبة في خرائط Google",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = IslamicGreenPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Quick Filters Row
            item {
                val filters = listOf("الكل", "أقل من 500م", "أقل من 1 كم", "أقل من 2 كم")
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
            }

            // Error / Empty state card
            if (fetchError != null && !isFetchingMosques) {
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
                                onClick = { loadLocationAndMosques(showToast = false) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إعادة البحث", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Selected Mosque Detail Spotlight Card
            if (selectedMosque != null) {
                item {
                    val m = selectedMosque!!
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(4.dp, RoundedCornerShape(20.dp)),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(IslamicGoldPrimary))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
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
                                            text = "${m.walkingMinutes} د سيرًا",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (m.hasWomenPrayerArea || m.hasParking || m.isWheelchairAccessible) {
                                Spacer(modifier = Modifier.height(10.dp))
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

                            Spacer(modifier = Modifier.height(14.dp))

                            // Direct Navigation Action Button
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
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("navigate_to_mosque_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                            ) {
                                Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "ابدأ الاتجاه بالخريطة (Google Maps)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // Mosque List Header
            if (filteredMosques.isNotEmpty()) {
                item {
                    Text(
                        text = "المساجد القريبة الموثقة (${filteredMosques.size})",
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
                        .clickable { selectedMosque = mosque },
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
                            modifier = Modifier.size(40.dp)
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
 * Custom Radar Canvas visualizing the user at center and surrounding real mosques with distance rings.
 */
@Composable
fun MosqueRadarCanvas(
    mosques: List<NearbyMosque>,
    selectedMosque: NearbyMosque?,
    onSelectMosque: (NearbyMosque) -> Unit,
    modifier: Modifier = Modifier
) {
    val radarMaxDistanceMeters = 3200f

    Canvas(
        modifier = modifier.pointerInput(mosques) {
            detectTapGestures { tapOffset ->
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = minOf(size.width, size.height) * 0.44f

                var closestMosque: NearbyMosque? = null
                var closestDistance = Float.MAX_VALUE

                mosques.forEach { mosque ->
                    val distFraction = (mosque.distanceMeters.toFloat() / radarMaxDistanceMeters).coerceIn(0.12f, 0.95f)
                    val r = distFraction * maxRadius
                    val angleRad = Math.toRadians((mosque.bearingDegrees - 90).toDouble())
                    val x = center.x + (r * cos(angleRad)).toFloat()
                    val y = center.y + (r * sin(angleRad)).toFloat()

                    val d = kotlin.math.hypot(tapOffset.x - x, tapOffset.y - y)
                    if (d < 54f && d < closestDistance) {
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

        val ringDistances = listOf(750f, 1500f, 2250f, 3000f)
        ringDistances.forEach { distMeters ->
            val fraction = distMeters / radarMaxDistanceMeters
            val radius = maxRadius * fraction

            drawCircle(
                color = Color(0xFF1B4D3E).copy(alpha = 0.5f),
                radius = radius,
                center = center,
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                )
            )
        }

        drawLine(
            color = Color(0xFF1B4D3E).copy(alpha = 0.4f),
            start = Offset(center.x, center.y - maxRadius),
            end = Offset(center.x, center.y + maxRadius),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = Color(0xFF1B4D3E).copy(alpha = 0.4f),
            start = Offset(center.x - maxRadius, center.y),
            end = Offset(center.x + maxRadius, center.y),
            strokeWidth = 1.dp.toPx()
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

        drawCircle(
            color = Color(0xFF38BDF8).copy(alpha = 0.25f),
            radius = 18.dp.toPx(),
            center = center
        )
        drawCircle(
            color = Color(0xFF0284C7),
            radius = 7.dp.toPx(),
            center = center
        )
        drawCircle(
            color = Color.White,
            radius = 3.dp.toPx(),
            center = center
        )
    }
}
