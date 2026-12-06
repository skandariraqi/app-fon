package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.*
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerTimesScreen(
    userPrefs: UserPreferencesRepository,
    onOpenNearestMosques: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by userPrefs.settings.collectAsState()
    var gpsCity by remember { mutableStateOf<IslamicCity?>(null) }

    val selectedCity = remember(settings.selectedCityId, gpsCity) {
        gpsCity ?: PrayerTimeCalculator.predefinedCities.find { it.id == settings.selectedCityId }
            ?: PrayerTimeCalculator.predefinedCities.first()
    }

    fun detectGpsLocation() {
        scope.launch {
            val loc = LocationHelper.requestFreshLocation(context)
            if (loc != null) {
                val tzOffsetHours = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / (1000.0 * 3600.0)
                gpsCity = IslamicCity(
                    id = "gps_live",
                    nameArabic = "موقعك الحالي (GPS)",
                    country = String.format(Locale.US, "%.3f, %.3f", loc.latitude, loc.longitude),
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    timezoneOffset = tzOffsetHours
                )
                Toast.makeText(context, "تم تحديث المواقيت والقبلة حسب موقعك الجغرافي 📍", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "تعذر جلب إشارة GPS، تم الإبقاء على المدينة المختارة", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            detectGpsLocation()
        } else {
            Toast.makeText(context, "يمكنك اختيار مدينتك يدوياً من القائمة", Toast.LENGTH_SHORT).show()
        }
    }

    var showCityDialog by remember { mutableStateOf(false) }
    var notificationSentMessage by remember { mutableStateOf<String?>(null) }

    val schedule = remember(selectedCity) {
        PrayerTimeCalculator.calculateTimes(selectedCity)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "مواقيت الصلاة والقبلة",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("prayer_back_button")
                    ) {
                        Icon(Icons.Filled.ArrowForward, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (LocationHelper.hasLocationPermission(context)) {
                                detectGpsLocation()
                            } else {
                                gpsPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        modifier = Modifier.testTag("prayer_gps_auto_btn")
                    ) {
                        Icon(
                            Icons.Filled.MyLocation,
                            contentDescription = "تحديد المواقيت عبر GPS",
                            tint = IslamicGreenPrimary
                        )
                    }
                    TextButton(
                        onClick = {
                            gpsCity = null
                            showCityDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("select_city_button")
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (selectedCity.id == "gps_live") "GPS" else selectedCity.nameArabic,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                // Next Prayer Hero Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = IslamicGreenPrimary
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "الصلاة القادمة: ${schedule.nextPrayerName}",
                            color = Color(0xFFA7F3D0),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = schedule.timeRemainingFormatted,
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AmiriFontFamily
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = IslamicGoldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${selectedCity.nameArabic} - ${selectedCity.country}",
                                color = Color(0xFFD1FAE5),
                                fontSize = 13.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        FilledTonalButton(
                            onClick = onOpenNearestMosques,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color.White.copy(alpha = 0.92f)
                            ),
                            modifier = Modifier.testTag("prayer_open_mosques_btn")
                        ) {
                            Icon(Icons.Filled.Mosque, contentDescription = null, tint = IslamicGreenPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "عرض خريطة أقرب المساجد من موقعك",
                                color = IslamicGreenPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // Prayer times grid cards
            item {
                Text(
                    text = "صلوات اليوم",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))

                val prayers = listOf(
                    schedule.fajr,
                    schedule.sunrise,
                    schedule.dhuhr,
                    schedule.asr,
                    schedule.maghrib,
                    schedule.isha
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    prayers.forEach { prayer ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (prayer.isNext) IslamicGreenLight else MaterialTheme.colorScheme.surface
                            ),
                            border = if (prayer.isNext) CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(IslamicGreenPrimary, IslamicGoldPrimary))) else null
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = when (prayer.name) {
                                            "Fajr" -> Icons.Filled.WbTwilight
                                            "Sunrise" -> Icons.Filled.WbSunny
                                            "Dhuhr" -> Icons.Filled.LightMode
                                            "Asr" -> Icons.Filled.WbCloudy
                                            "Maghrib" -> Icons.Filled.NightsStay
                                            else -> Icons.Filled.Bedtime
                                        },
                                        contentDescription = null,
                                        tint = if (prayer.isNext) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = prayer.arabicName,
                                        fontWeight = if (prayer.isNext) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 16.sp,
                                        color = if (prayer.isNext) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (prayer.isNext) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = IslamicGreenPrimary,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "القادمة",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = prayer.timeFormatted,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = if (prayer.isNext) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Athān Sound Studio Section
            item {
                val athanController = remember { AthanPlayerController.getInstance() }
                val isAthanPlaying by athanController.isPlaying.collectAsState()
                val athanStatus by athanController.statusMessage.collectAsState()
                var showMuadhinDialog by remember { mutableStateOf(false) }

                val currentMuadhin = remember(settings.selectedMuadhinId) {
                    AthanData.muadhins.find { it.id == settings.selectedMuadhinId } ?: AthanData.muadhins.first()
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "صوت الأذان والتنبيهات الصوتية",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(IslamicGreenPrimary, IslamicGoldPrimary)))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(if (isAthanPlaying) Color(0xFFDC2626).copy(alpha = 0.15f) else IslamicGreenLight),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isAthanPlaying) Icons.Filled.GraphicEq else Icons.Filled.VolumeUp,
                                        contentDescription = null,
                                        tint = if (isAthanPlaying) Color(0xFFDC2626) else IslamicGreenPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = currentMuadhin.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = currentMuadhin.mosque,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { showMuadhinDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("تغيير المؤذن", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Play/Stop Athān Button
                        Button(
                            onClick = {
                                if (isAthanPlaying) {
                                    athanController.stopAthan()
                                } else {
                                    athanController.playAthan(currentMuadhin)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isAthanPlaying) Color(0xFFDC2626) else IslamicGreenPrimary
                            )
                        ) {
                            Icon(
                                imageVector = if (isAthanPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isAthanPlaying) "إيقاف الأذان الآن" else "استماع إلى صوت الأذان (تجربة)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        if (athanStatus != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = athanStatus!!,
                                fontSize = 12.sp,
                                color = if (isAthanPlaying) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Divider()
                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "تفعيل صوت الأذان لكل صلاة:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        // Prayer Athān Toggle Chips (horizontally scrollable for narrow phones)
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = settings.athanFajr,
                                    onClick = { userPrefs.setPrayerAthan("fajr", !settings.athanFajr) },
                                    label = { Text("الفجر", fontSize = 12.sp, maxLines = 1, softWrap = false) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = settings.athanDhuhr,
                                    onClick = { userPrefs.setPrayerAthan("dhuhr", !settings.athanDhuhr) },
                                    label = { Text("الظهر", fontSize = 12.sp, maxLines = 1, softWrap = false) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = settings.athanAsr,
                                    onClick = { userPrefs.setPrayerAthan("asr", !settings.athanAsr) },
                                    label = { Text("العصر", fontSize = 12.sp, maxLines = 1, softWrap = false) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = settings.athanMaghrib,
                                    onClick = { userPrefs.setPrayerAthan("maghrib", !settings.athanMaghrib) },
                                    label = { Text("المغرب", fontSize = 12.sp, maxLines = 1, softWrap = false) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = settings.athanIsha,
                                    onClick = { userPrefs.setPrayerAthan("isha", !settings.athanIsha) },
                                    label = { Text("العشاء", fontSize = 12.sp, maxLines = 1, softWrap = false) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Pre-Prayer 10min alert
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تنبيه مبكر قبل الأذان بـ 10 دقائق",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "للاستعداد والوضوء قبل دخول الوقت",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.prePrayerReminder,
                                onCheckedChange = { userPrefs.setPrePrayerReminder(it) }
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Post-Athan Dua Card
                        Surface(
                            color = Color(0xFFFEF3C7),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "دعاء ما بعد الأذان المستحب:",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color(0xFF92400E)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = AthanData.postAthanDua,
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp,
                                    color = Color(0xFF78350F)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "الفضل: حلت له شفاعة النبي ﷺ يوم القيامة (رواه البخاري).",
                                    fontSize = 11.sp,
                                    color = Color(0xFF92400E)
                                )
                            }
                        }
                    }
                }

                // Muadhin Selection Dialog
                if (showMuadhinDialog) {
                    AlertDialog(
                        onDismissRequest = { showMuadhinDialog = false },
                        title = { Text("اختر صوت المؤذن للأذان", fontWeight = FontWeight.Bold) },
                        text = {
                            LazyColumn(modifier = Modifier.heightIn(max = 350.dp)) {
                                items(AthanData.muadhins) { muadhin ->
                                    val isSelected = muadhin.id == currentMuadhin.id
                                    ListItem(
                                        headlineContent = {
                                            Text(
                                                text = muadhin.name,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        supportingContent = {
                                            Text(muadhin.description, fontSize = 11.sp)
                                        },
                                        trailingContent = {
                                            if (isSelected) {
                                                Icon(Icons.Filled.Check, contentDescription = null, tint = IslamicGreenPrimary)
                                            }
                                        },
                                        modifier = Modifier
                                            .clickable {
                                                userPrefs.setSelectedMuadhin(muadhin.id)
                                                athanController.stopAthan()
                                                showMuadhinDialog = false
                                            }
                                            .padding(vertical = 2.dp)
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showMuadhinDialog = false }) {
                                Text("إغلاق")
                            }
                        }
                    )
                }
            }

            // Qibla Compass Section
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "اتجاه القبلة نحو الكعبة المشرفة",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "زاوية القبلة: ${String.format(Locale.US, "%.1f", schedule.qiblaAngle)}° من الشمال",
                            fontWeight = FontWeight.SemiBold,
                            color = IslamicGoldPrimary,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        QiblaCompassView(qiblaAngle = schedule.qiblaAngle)

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "وجّه هاتفك نحو السهم الذهبي للتوجه إلى المسجد الحرام",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Notifications & Reminders Settings
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "إعدادات المنبه والتنبيهات اليومية",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تنبيهات الصلوات الخمس",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "إشعار عند دخول وقت كل صلاة مفروضة",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.prayerNotifications,
                                onCheckedChange = { userPrefs.setPrayerNotifications(it) },
                                modifier = Modifier.testTag("prayer_notifs_switch")
                            )
                        }

                        Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "منبه أذكار الصباح",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "تذكير يومي مع شروق الشمس",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.morningAdhkarReminder,
                                onCheckedChange = { userPrefs.setMorningReminder(it) },
                                modifier = Modifier.testTag("morning_adhkar_switch")
                            )
                        }

                        Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "منبه أذكار المساء",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "تذكير يومي بعد صلاة العصر والمغرب",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.eveningAdhkarReminder,
                                onCheckedChange = { userPrefs.setEveningReminder(it) },
                                modifier = Modifier.testTag("evening_adhkar_switch")
                            )
                        }

                        Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تذكير سورة الكهف يوم الجمعة",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "تذكير أسبوعي بقراءة سورة الكهف لنيل النور",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.fridayKahfReminder,
                                onCheckedChange = { userPrefs.setFridayReminder(it) },
                                modifier = Modifier.testTag("friday_kahf_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Test Notification button
                        Button(
                            onClick = {
                                NotificationHelper.showReminderNotification(
                                    context = context,
                                    notificationId = 1001,
                                    title = "زاد المسلم - حان وقت الذكر والاستغفار",
                                    message = "«أَلا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ» - لا تنسَ أذكارك ووردك اليومي."
                                )
                                notificationSentMessage = "تم إرسال إشعار تجريبي بنجاح!"
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_notification_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = IslamicGoldPrimary
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("إرسال تنبيه تجريبي لهاتفك الآن", fontWeight = FontWeight.Bold)
                        }

                        if (notificationSentMessage != null) {
                            Text(
                                text = notificationSentMessage!!,
                                color = IslamicGreenPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showCityDialog) {
        AlertDialog(
            onDismissRequest = { showCityDialog = false },
            title = {
                Text("اختر مدينتك لمواقيت الصلاة", fontWeight = FontWeight.Bold)
            },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 350.dp)) {
                    items(PrayerTimeCalculator.predefinedCities.size) { index ->
                        val city = PrayerTimeCalculator.predefinedCities[index]
                        val isSelected = city.id == selectedCity.id
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = city.nameArabic,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            supportingContent = {
                                Text(city.country)
                            },
                            trailingContent = {
                                if (isSelected) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = IslamicGreenPrimary)
                                }
                            },
                            modifier = Modifier
                                .clickable {
                                    userPrefs.setSelectedCity(city.id)
                                    showCityDialog = false
                                }
                                .padding(vertical = 2.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCityDialog = false }) {
                    Text("إغلاق")
                }
            }
        )
    }
}

@Composable
fun QiblaCompassView(qiblaAngle: Float) {
    val animatedAngle by animateFloatAsState(
        targetValue = qiblaAngle,
        animationSpec = tween(durationMillis = 800),
        label = "qibla_rotation"
    )

    Box(
        modifier = Modifier
            .size(200.dp)
            .clip(CircleShape)
            .background(Color(0xFFF1EDE4))
            .border(3.dp, IslamicGoldPrimary, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.width / 2f

            // Draw 4 cardinal ticks (North, East, South, West)
            for (i in 0 until 360 step 30) {
                val rad = Math.toRadians(i.toDouble())
                val isCardinal = i % 90 == 0
                val tickLength = if (isCardinal) 12f else 6f
                val startX = (center.x + (radius - tickLength) * sin(rad)).toFloat()
                val startY = (center.y - (radius - tickLength) * cos(rad)).toFloat()
                val endX = (center.x + radius * sin(rad)).toFloat()
                val endY = (center.y - radius * cos(rad)).toFloat()

                drawLine(
                    color = if (i == 0) Color(0xFFDC2626) else Color(0xFF888888),
                    start = Offset(startX, startY),
                    end = Offset(endX, endY),
                    strokeWidth = if (isCardinal) 3f else 1.5f
                )
            }

            // Draw Needle pointing to Qibla
            rotate(animatedAngle, pivot = center) {
                // Golden Qibla pointer towards top
                val arrowPath = Path().apply {
                    moveTo(center.x, center.y - radius + 20f)
                    lineTo(center.x - 14f, center.y)
                    lineTo(center.x, center.y - 8f)
                    lineTo(center.x + 14f, center.y)
                    close()
                }
                drawPath(path = arrowPath, color = IslamicGoldPrimary)

                // South needle tail
                val tailPath = Path().apply {
                    moveTo(center.x, center.y + radius - 20f)
                    lineTo(center.x - 10f, center.y)
                    lineTo(center.x, center.y + 6f)
                    lineTo(center.x + 10f, center.y)
                    close()
                }
                drawPath(path = tailPath, color = Color(0xFF6B7280))

                // Center pin
                drawCircle(color = Color.White, radius = 9f, center = center)
                drawCircle(color = IslamicGreenPrimary, radius = 5f, center = center)
            }
        }

        // Kaaba Icon indicator at the top
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = 8.dp),
            shape = RoundedCornerShape(4.dp),
            color = IslamicGreenPrimary
        ) {
            Text(
                text = "الكعبة",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
