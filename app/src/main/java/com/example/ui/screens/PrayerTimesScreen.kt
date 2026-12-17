package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.*
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.SadafTheme
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerTimesScreen(
    userPrefs: UserPreferencesRepository,
    onOpenNearestMosques: () -> Unit = {},
    onOpenHijriCalendar: ((Int) -> Unit)? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by userPrefs.settings.collectAsState()
    var isDetectingGps by remember { mutableStateOf(false) }

    val selectedCity = remember(
        settings.selectedCityId,
        settings.useAutoLocation,
        settings.autoLocationName,
        settings.autoLocationLat,
        settings.autoLocationLon
    ) {
        userPrefs.resolveActiveCity(settings)
    }

    val requestedMethod = remember(settings.calculationMethodId) {
        PrayerCalculationMethod.fromId(settings.calculationMethodId)
    }
    val asrMadhab = remember(settings.asrMadhabId) {
        AsrMadhab.fromId(settings.asrMadhabId)
    }

    fun detectGpsLocation(silent: Boolean = false) {
        if (isDetectingGps) return
        scope.launch {
            isDetectingGps = true
            val resolved = LocationHelper.detectAndResolveLocation(context)
            isDetectingGps = false
            if (resolved != null) {
                userPrefs.saveAutoDetectedLocation(resolved)
                if (!silent) {
                    Toast.makeText(
                        context,
                        "تم تحديد موقعك: ${resolved.displayTitle} (${resolved.countryName}) 📍",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } else if (!silent) {
                Toast.makeText(
                    context,
                    "تعذر جلب إشارة GPS، يمكنك اختيار محافظتك من القائمة",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            detectGpsLocation(silent = false)
        } else {
            Toast.makeText(context, "يمكنك اختيار مدينتك أو محافظتك يدوياً من القائمة", Toast.LENGTH_SHORT).show()
        }
    }

    // Automatically refresh GPS & city name on enter if auto-location is enabled and permission granted
    LaunchedEffect(Unit) {
        if (settings.useAutoLocation && LocationHelper.hasLocationPermission(context)) {
            detectGpsLocation(silent = true)
        }
    }

    var showCityDialog by remember { mutableStateOf(false) }
    var showMethodDialog by remember { mutableStateOf(false) }
    var notificationSentMessage by remember { mutableStateOf<String?>(null) }

    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            PrayerReminderScheduler.scheduleNextPrayerReminder(context)
            Toast.makeText(context, "تم تفعيل إشعارات الصلاة بنجاح ✓", Toast.LENGTH_SHORT).show()
        }
    }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000L)
        }
    }
    val currentDayOfYear = remember(nowMillis / 60_000L) {
        java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }.get(java.util.Calendar.DAY_OF_YEAR)
    }
    val prayerAdjustments = settings.prayerTimeAdjustments()
    val schedule = remember(selectedCity, requestedMethod, asrMadhab, prayerAdjustments, currentDayOfYear) {
        PrayerTimeCalculator.calculateTimes(
            city = selectedCity,
            date = java.util.Date(nowMillis),
            method = requestedMethod,
            asrMadhab = asrMadhab,
            adjustments = prayerAdjustments
        )
    }
    val sunnahTimes = remember(schedule) {
        PrayerTimeCalculator.calculateSunnahNightTimes(schedule)
    }
    val liveCountdown = remember(schedule, nowMillis) {
        PrayerTimeCalculator.calculateLiveCountdown(schedule, nowMillis)
    }
    val todayHijri = remember(currentDayOfYear, settings.hijriDayOffset) {
        HijriSeasonsCalendar.convertGregorianToHijri(java.time.LocalDate.now(), settings.hijriDayOffset)
    }

    // Re-schedule alarms automatically whenever key prayer settings change
    LaunchedEffect(
        selectedCity.id,
        settings.prayerNotifications,
        settings.athanFajr,
        settings.athanDhuhr,
        settings.athanAsr,
        settings.athanMaghrib,
        settings.athanIsha,
        settings.prePrayerReminder,
        settings.prePrayerLeadMinutes,
        settings.prayerAlertMode,
        settings.respectSilentModeForAthan,
        prayerAdjustments,
        settings.selectedMuadhinId,
        settings.calculationMethodId,
        settings.asrMadhabId
    ) {
        PrayerReminderScheduler.scheduleNextPrayerReminder(context)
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
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (LocationHelper.hasLocationPermission(context)) {
                                detectGpsLocation(silent = false)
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
                        if (isDetectingGps) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = IslamicGreenPrimary
                            )
                        } else {
                            Icon(
                                Icons.Filled.MyLocation,
                                contentDescription = "تحديد المواقيت عبر GPS",
                                tint = IslamicGreenPrimary
                            )
                        }
                    }
                    TextButton(
                        onClick = { showCityDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("select_city_button")
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = selectedCity.nameArabic,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 110.dp)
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
                            text = "الصلاة القادمة: ${liveCountdown.nextPrayerName} (${liveCountdown.nextPrayerTimeFormatted})",
                            color = Color(0xFFA7F3D0),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = liveCountdown.clockFormatted,
                            color = Color.White,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp,
                            modifier = Modifier.testTag("prayer_live_countdown")
                        )
                        Text(
                            text = "المتبقي على الأذان • ساعة : دقيقة : ثانية",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 11.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { liveCountdown.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth(0.82f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = IslamicGoldPrimary,
                            trackColor = Color.White.copy(alpha = 0.22f)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (settings.useAutoLocation && selectedCity.id == "gps_auto") {
                                    Icons.Filled.MyLocation
                                } else {
                                    Icons.Filled.LocationOn
                                },
                                contentDescription = null,
                                tint = IslamicGoldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${selectedCity.nameArabic} - ${selectedCity.country}",
                                color = Color(0xFFD1FAE5),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        // Clickable Today's Hijri Date pill
                        Surface(
                            color = IslamicGoldPrimary.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = onOpenHijriCalendar != null) {
                                    onOpenHijriCalendar?.invoke(0)
                                }
                                .testTag("prayer_hijri_date_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    tint = IslamicGoldPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "${todayHijri.day} ${todayHijri.monthNameArabic} ${todayHijri.year} هـ",
                                    color = Color(0xFFFDE68A),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.clickable { showMethodDialog = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Tune,
                                    contentDescription = null,
                                    tint = IslamicGoldPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "${schedule.effectiveMethod.titleArabic} • ${if (asrMadhab == AsrMadhab.HANAFI) "عصر حنفي" else "عصر الجمهور"}",
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onOpenNearestMosques,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.92f)
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("prayer_open_mosques_btn")
                            ) {
                                Icon(Icons.Filled.Mosque, contentDescription = null, tint = IslamicGreenPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "أقرب المساجد",
                                    color = IslamicGreenPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }
                            if (onOpenHijriCalendar != null) {
                                FilledTonalButton(
                                    onClick = { onOpenHijriCalendar(1) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = Color(0xFFFDE68A)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("prayer_open_imsakiya_btn")
                                ) {
                                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = Color(0xFF78350F), modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "الإمساكية الشهرية",
                                        color = Color(0xFF78350F),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1
                                    )
                                }
                            }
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
                        val isLiveNext = prayer.arabicName == liveCountdown.nextPrayerName
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isLiveNext) IslamicGreenLight else MaterialTheme.colorScheme.surface
                            ),
                            border = if (isLiveNext) CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(IslamicGreenPrimary, IslamicGoldPrimary))) else null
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
                                        tint = if (isLiveNext) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = prayer.arabicName,
                                        fontWeight = if (isLiveNext) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 16.sp,
                                        color = if (isLiveNext) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (isLiveNext) {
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

            // Mosque Khushu (Silent Mode) Timer Card
            item {
                com.example.ui.components.KhushuMosqueModeCard()
            }

            // Sunnah & Night Times Card (Duha, Islamic Midnight, Last Third for Qiyam/Tahajjud)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prayer_sunnah_night_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = IslamicGoldPrimary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "أوقات النوافل وقيام الليل",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SunnahTimeChip(
                                title = "بداية الضحى",
                                time = sunnahTimes.duhaStartFormatted,
                                icon = Icons.Filled.WbSunny,
                                modifier = Modifier.weight(1f)
                            )
                            SunnahTimeChip(
                                title = "منتصف الليل",
                                time = sunnahTimes.islamicMidnightFormatted,
                                icon = Icons.Filled.DarkMode,
                                modifier = Modifier.weight(1f)
                            )
                            SunnahTimeChip(
                                title = "الثلث الأخير",
                                time = sunnahTimes.lastThirdStartFormatted,
                                icon = Icons.Filled.NightsStay,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Android 13+ Notification Permission Banner (if not yet granted)
            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "فعّل إذن الإشعارات لوصول تنبيهات الصلاة",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = "مطلوب على أندرويد لإرسال إشعارات الأذان والتنبيه المبكر.",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                modifier = Modifier.testTag("grant_notif_perm_btn")
                            ) {
                                Text("تفعيل", fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
                                        imageVector = if (isAthanPlaying) Icons.Filled.GraphicEq else Icons.AutoMirrored.Filled.VolumeUp,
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
                                    com.example.service.AthanPlaybackService.stopAthan(context)
                                } else {
                                    athanController.playAthan(
                                        muadhin = currentMuadhin,
                                        context = context.applicationContext,
                                        prayerName = liveCountdown.nextPrayerName,
                                        prayerTime = liveCountdown.nextPrayerTimeFormatted,
                                        cityName = selectedCity.nameArabic
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("prayer_athan_play_stop_btn"),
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

                        // Alert Style Selector (Full Athan / Chime / Silent)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "نمط التنبيه عند دخول وقت الصلاة:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                listOf(
                                    Triple("athan", "أذان صوتي", Icons.AutoMirrored.Filled.VolumeUp),
                                    Triple("chime", "تنبيه هادئ", Icons.Filled.NotificationsActive),
                                    Triple("silent", "صامت", Icons.Filled.NotificationsOff)
                                )
                            ) { (modeId, label, icon) ->
                                FilterChip(
                                    selected = settings.prayerAlertMode == modeId,
                                    onClick = { userPrefs.setPrayerAlertMode(modeId) },
                                    label = { Text(label, fontSize = 12.sp, maxLines = 1, softWrap = false) },
                                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    modifier = Modifier.testTag("prayer_alert_mode_$modeId")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Pre-Prayer Early Reminder + Customizable Lead Time (5/10/15/20 min)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تنبيه مبكر قبل الأذان بـ ${settings.prePrayerLeadMinutes} دقائق",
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

                        if (settings.prePrayerReminder) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(5, 10, 15, 20).forEach { mins ->
                                    FilterChip(
                                        selected = settings.prePrayerLeadMinutes == mins,
                                        onClick = { userPrefs.setPrePrayerLeadMinutes(mins) },
                                        label = { Text("$mins د", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pre_prayer_lead_$mins")
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Respect Phone Silent / Vibrate Mode Toggle (Default ON, user-configurable)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "احترام الوضع الصامت للهاتف عند الأذان",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = if (settings.respectSilentModeForAthan) {
                                        "إذا كان الهاتف صامتاً أو اهتزازاً يُكتفى بالإشعار دون صوت"
                                    } else {
                                        "يرفع الأذان بصوت المنبّه حتى لو كان الهاتف في الوضع الصامت"
                                    },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.respectSilentModeForAthan,
                                onCheckedChange = { userPrefs.setRespectSilentModeForAthan(it) },
                                modifier = Modifier.testTag("prayer_respect_silent_switch")
                            )
                        }

                        // Android 14+ Full-Screen Lock-Screen Alert Permission Shortcut
                        val canUseFullScreen = remember(Build.VERSION.SDK_INT) {
                            com.example.service.AthanPlaybackService.canUseFullScreenIntentCompat(context)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && !canUseFullScreen) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = IslamicGoldLight,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "فعّل «إشعارات ملء الشاشة» لظهور شاشة الأذان فوق القفل.",
                                        fontSize = 11.5.sp,
                                        color = IslamicGoldDark,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            runCatching {
                                                val fsIntent = android.content.Intent(
                                                    android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                                    android.net.Uri.parse("package:${context.packageName}")
                                                )
                                                context.startActivity(fsIntent)
                                            }
                                        },
                                        modifier = Modifier.testTag("prayer_fullscreen_perm_btn")
                                    ) {
                                        Text("تفعيل", fontWeight = FontWeight.Bold, color = IslamicGreenPrimary)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Instant Prayer Notification + Full-Screen Alert Preview Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        NotificationHelper.showPrayerNotification(
                                            context = context,
                                            notificationId = 1099,
                                            title = "اختبار تنبيه الصلاة — سَدْف",
                                            message = "الصلاة القادمة: ${liveCountdown.nextPrayerName} الساعة ${liveCountdown.nextPrayerTimeFormatted} (التنبيه المبكر: ${settings.prePrayerLeadMinutes} د)",
                                            silent = settings.prayerAlertMode == "silent",
                                            highPriority = settings.prayerAlertMode != "silent"
                                        )
                                        Toast.makeText(context, "تم إرسال إشعار تجريبي وجدولة الصلاة القادمة ✓", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("prayer_test_alert_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("اختبار الإشعار", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = {
                                    val alertIntent = android.content.Intent(
                                        context,
                                        com.example.ui.AthanAlertActivity::class.java
                                    ).apply {
                                        putExtra(com.example.service.AthanPlaybackService.EXTRA_PRAYER_NAME, liveCountdown.nextPrayerName)
                                        putExtra(com.example.service.AthanPlaybackService.EXTRA_PRAYER_TIME, liveCountdown.nextPrayerTimeFormatted)
                                        putExtra(com.example.service.AthanPlaybackService.EXTRA_CITY_NAME, selectedCity.nameArabic)
                                        putExtra(com.example.service.AthanPlaybackService.EXTRA_MUADHIN_ID, currentMuadhin.id)
                                    }
                                    context.startActivity(alertIntent)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("prayer_preview_fullscreen_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.Mosque, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("شاشة الأذان", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(12.dp))

                        // Per-Prayer Official Time Calibration (-15..+15 min)
                        var showAdjustments by remember { mutableStateOf(prayerAdjustments.hasAnyAdjustment) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAdjustments = !showAdjustments }
                                .padding(vertical = 4.dp)
                                .testTag("prayer_manual_adjustments_toggle"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تعديل يدوي بالدقائق (عند اختلاف المسجد)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = if (prayerAdjustments.hasAnyAdjustment) {
                                        "مفعّل حالياً • اضغط للتعديل أو الإعادة للضبط الرسمي"
                                    } else {
                                        "الضبط الرسمي القياسي (0 دقيقة) • اضغط للتعديل عند الحاجة"
                                    },
                                    fontSize = 11.sp,
                                    color = if (prayerAdjustments.hasAnyAdjustment) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (showAdjustments) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = "إظهار التعديل اليدوي",
                                tint = IslamicGreenPrimary
                            )
                        }

                        if (showAdjustments) {
                            Spacer(modifier = Modifier.height(8.dp))
                            val adjustRows = listOf(
                                Triple("fajr", "الفجر", settings.prayerAdjustFajr),
                                Triple("sunrise", "الشروق", settings.prayerAdjustSunrise),
                                Triple("dhuhr", "الظهر", settings.prayerAdjustDhuhr),
                                Triple("asr", "العصر", settings.prayerAdjustAsr),
                                Triple("maghrib", "المغرب", settings.prayerAdjustMaghrib),
                                Triple("isha", "العشاء", settings.prayerAdjustIsha)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                adjustRows.forEach { (key, label, value) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = label,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            modifier = Modifier.width(64.dp)
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            IconButton(
                                                onClick = { userPrefs.setPrayerAdjustment(key, value - 1) },
                                                modifier = Modifier.testTag("prayer_adj_minus_$key")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Remove,
                                                    contentDescription = "إنقاص دقيقة لصلاة $label",
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Text(
                                                text = when {
                                                    value > 0 -> "+$value د"
                                                    value < 0 -> "$value د"
                                                    else -> "0 د"
                                                },
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = if (value != 0) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.width(48.dp),
                                                textAlign = TextAlign.Center
                                            )
                                            IconButton(
                                                onClick = { userPrefs.setPrayerAdjustment(key, value + 1) },
                                                modifier = Modifier.testTag("prayer_adj_plus_$key")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Add,
                                                    contentDescription = "زيادة دقيقة لصلاة $label",
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (prayerAdjustments.hasAnyAdjustment) {
                                    TextButton(
                                        onClick = {
                                            userPrefs.resetAllPrayerAdjustments()
                                            Toast.makeText(context, "تمت الإعادة إلى التوقيت الرسمي ✓", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier
                                            .align(Alignment.End)
                                            .testTag("prayer_adj_reset_btn")
                                    ) {
                                        Text("إعادة الكل للضبط الرسمي (0)", fontWeight = FontWeight.Bold, color = IslamicGreenPrimary)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Post-Athan Dua Card
                        Surface(
                            color = IslamicGoldLight,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "دعاء ما بعد الأذان المستحب:",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = IslamicGoldDark
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = AthanData.postAthanDua,
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "الفضل: حلت له شفاعة النبي ﷺ يوم القيامة (رواه البخاري).",
                                    fontSize = 11.sp,
                                    color = IslamicGoldDark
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
                                                com.example.service.AthanPlaybackService.stopAthan(context)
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

            // Interactive Live Qibla Compass Section
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "بوصلة القبلة التفاعلية الحية",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        color = IslamicGreenLight,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${String.format(Locale.US, "%.1f", schedule.qiblaAngle)}°",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = IslamicGreenPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("interactive_qibla_card"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    InteractiveQiblaCompass(
                        qiblaAngle = schedule.qiblaAngle,
                        latitude = selectedCity.latitude,
                        longitude = selectedCity.longitude
                    )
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
                                    title = "سَدْف - حان وقت الذكر والاستغفار",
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
        CitySearchPickerDialog(
            selectedCity = selectedCity,
            useAutoLocation = settings.useAutoLocation,
            isDetectingGps = isDetectingGps,
            onRequestAutoGps = {
                showCityDialog = false
                if (LocationHelper.hasLocationPermission(context)) {
                    detectGpsLocation(silent = false)
                } else {
                    gpsPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            },
            onSelectCity = { city ->
                userPrefs.setSelectedCity(city.id)
                showCityDialog = false
                Toast.makeText(context, "تم ضبط المدينة: ${city.nameArabic}", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showCityDialog = false }
        )
    }

    if (showMethodDialog) {
        CalculationMethodDialog(
            selectedMethod = requestedMethod,
            effectiveMethod = schedule.effectiveMethod,
            selectedAsrMadhab = asrMadhab,
            onSelectMethod = { userPrefs.setCalculationMethod(it.id) },
            onSelectAsrMadhab = { userPrefs.setAsrMadhab(it.id) },
            onDismiss = { showMethodDialog = false }
        )
    }
}

@Composable
fun InteractiveQiblaCompass(
    qiblaAngle: Float,
    latitude: Double,
    longitude: Double
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val compass = rememberCompassState(latitude = latitude, longitude = longitude)

    val isLive = compass.hasCompassSensor && compass.isReceivingData
    val signedDelta = remember(compass.azimuthDegrees, qiblaAngle, isLive) {
        if (isLive) CompassMath.shortestAngleDelta(compass.azimuthDegrees, qiblaAngle) else 0f
    }
    val isAligned = isLive && CompassMath.isAligned(compass.azimuthDegrees, qiblaAngle, toleranceDeg = 5f)

    // Continuous unwrapped dial rotation to avoid 359 -> 0 snap
    var continuousDialRotation by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(compass.azimuthDegrees, isLive) {
        if (isLive) {
            val target = -compass.azimuthDegrees
            val curNorm = CompassMath.normalizeDegrees(continuousDialRotation)
            val targetNorm = CompassMath.normalizeDegrees(target)
            continuousDialRotation += CompassMath.shortestAngleDelta(curNorm, targetNorm)
        } else {
            continuousDialRotation = 0f
        }
    }

    val animatedDialRotation by animateFloatAsState(
        targetValue = continuousDialRotation,
        animationSpec = tween(durationMillis = 120),
        label = "qibla_dial_rotation"
    )

    val bezelColor by animateColorAsState(
        targetValue = if (isAligned) Color(0xFF10B981) else IslamicGoldPrimary,
        animationSpec = tween(durationMillis = 250),
        label = "qibla_bezel_color"
    )

    // One-shot haptic pulse whenever user aligns with the Kaaba
    var wasAligned by remember { mutableStateOf(false) }
    LaunchedEffect(isAligned) {
        if (isAligned && !wasAligned) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator?.vibrate(
                        VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator?.vibrate(VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator?.vibrate(45L)
                    }
                }
            } catch (_: Exception) {}
        }
        wasAligned = isAligned
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Alignment Status Pill
        val statusBg = when {
            !compass.hasCompassSensor -> IslamicGoldLight
            isAligned -> IslamicGreenLight
            else -> IslamicGreenLight
        }
        val statusFg = when {
            !compass.hasCompassSensor -> IslamicGoldDark
            isAligned -> IslamicGreenPrimary
            else -> IslamicGreenPrimary
        }
        val statusText = when {
            !compass.hasCompassSensor -> "حساس البوصلة غير متوفر — زاوية القبلة ${String.format(Locale.US, "%.1f", qiblaAngle)}°"
            !compass.isReceivingData -> "حرّك الهاتف أفقياً لتنشيط البوصلة الحية..."
            isAligned -> "أنت الآن باتجاه القبلة الصحيح ✓"
            signedDelta > 0f -> "أدر الهاتف لليمين بمقدار ${abs(signedDelta).roundToInt()}° ↻"
            else -> "أدر الهاتف لليسار بمقدار ${abs(signedDelta).roundToInt()}° ↺"
        }

        Surface(
            color = statusBg,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag("qibla_status_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = when {
                        !compass.hasCompassSensor -> Icons.Filled.Info
                        isAligned -> Icons.Filled.CheckCircle
                        else -> Icons.Filled.Explore
                    },
                    contentDescription = null,
                    tint = statusFg,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = statusText,
                    fontWeight = FontWeight.Bold,
                    color = statusFg,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Fixed phone-top indicator triangle
        Icon(
            imageVector = Icons.Filled.ArrowDropDown,
            contentDescription = "اتجاه الهاتف",
            tint = if (isAligned) Color(0xFF10B981) else IslamicGreenPrimary,
            modifier = Modifier.size(28.dp)
        )

        val dialBg = if (isAligned) SadafTheme.colors.compassDialAlignedBg else SadafTheme.colors.compassDialBg
        val cardinalTickColor = MaterialTheme.colorScheme.onSurface
        val majorTickColor = MaterialTheme.colorScheme.onSurfaceVariant
        val minorTickColor = MaterialTheme.colorScheme.outline

        // Live Rotating Compass Dial
        Box(
            modifier = Modifier
                .size(236.dp)
                .clip(CircleShape)
                .background(dialBg)
                .border(
                    width = if (isAligned) 5.dp else 3.dp,
                    color = bezelColor,
                    shape = CircleShape
                )
                .testTag("qibla_compass_dial"),
            contentAlignment = Alignment.Center
        ) {
            val qiblaGoldColor = IslamicGoldPrimary
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f

                // Outer guide ring
                drawCircle(
                    color = bezelColor.copy(alpha = 0.25f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 2.5f)
                )
                drawCircle(
                    color = bezelColor.copy(alpha = 0.16f),
                    radius = radius * 0.68f,
                    center = center,
                    style = Stroke(width = 1.5f)
                )

                // Everything inside this rotate block spins with the phone's live heading
                rotate(degrees = animatedDialRotation, pivot = center) {
                    // Degree ticks every 5 degrees
                    for (deg in 0 until 360 step 5) {
                        val rad = Math.toRadians(deg.toDouble())
                        val isCardinal = deg % 90 == 0
                        val isMajor = deg % 30 == 0
                        val tickLen = when {
                            isCardinal -> 18f
                            isMajor -> 12f
                            else -> 6f
                        }
                        val startX = (center.x + (radius - tickLen) * sin(rad)).toFloat()
                        val startY = (center.y - (radius - tickLen) * cos(rad)).toFloat()
                        val endX = (center.x + radius * sin(rad)).toFloat()
                        val endY = (center.y - radius * cos(rad)).toFloat()

                        drawLine(
                            color = when {
                                deg == 0 -> Color(0xFFEF4444) // True North Red
                                isCardinal -> cardinalTickColor
                                isMajor -> majorTickColor
                                else -> minorTickColor.copy(alpha = 0.65f)
                            },
                            start = Offset(startX, startY),
                            end = Offset(endX, endY),
                            strokeWidth = when {
                                deg == 0 -> 5f
                                isCardinal -> 3.5f
                                isMajor -> 2f
                                else -> 1f
                            },
                            cap = StrokeCap.Round
                        )
                    }

                    // Red North triangle marker
                    val northPath = Path().apply {
                        moveTo(center.x, center.y - radius + 22f)
                        lineTo(center.x - 7f, center.y - radius + 34f)
                        lineTo(center.x + 7f, center.y - radius + 34f)
                        close()
                    }
                    drawPath(path = northPath, color = Color(0xFFDC2626))

                    // Qibla pointer rotated to exact qiblaAngle from North
                    rotate(degrees = qiblaAngle, pivot = center) {
                        val pointerColor = if (isAligned) Color(0xFF059669) else qiblaGoldColor

                        // Glowing halo line towards Kaaba
                        drawLine(
                            color = pointerColor.copy(alpha = 0.35f),
                            start = center,
                            end = Offset(center.x, center.y - radius + 20f),
                            strokeWidth = 10f,
                            cap = StrokeCap.Round
                        )

                        // Golden/Emerald Kaaba arrow
                        val arrowPath = Path().apply {
                            moveTo(center.x, center.y - radius + 14f)
                            lineTo(center.x - 16f, center.y + 4f)
                            lineTo(center.x, center.y - 10f)
                            lineTo(center.x + 16f, center.y + 4f)
                            close()
                        }
                        drawPath(path = arrowPath, color = pointerColor)

                        // Kaaba miniature cube icon near arrow tip
                        val cubeSize = 18f
                        drawRect(
                            color = Color(0xFF111827),
                            topLeft = Offset(center.x - cubeSize / 2f, center.y - radius + 36f),
                            size = androidx.compose.ui.geometry.Size(cubeSize, cubeSize)
                        )
                        drawLine(
                            color = qiblaGoldColor,
                            start = Offset(center.x - cubeSize / 2f, center.y - radius + 42f),
                            end = Offset(center.x + cubeSize / 2f, center.y - radius + 42f),
                            strokeWidth = 2.5f
                        )

                        // Subtle counterweight tail
                        val tailPath = Path().apply {
                            moveTo(center.x, center.y + radius * 0.45f)
                            lineTo(center.x - 8f, center.y)
                            lineTo(center.x + 8f, center.y)
                            close()
                        }
                        drawPath(path = tailPath, color = Color(0xFF9CA3AF).copy(alpha = 0.65f))
                    }
                }

                // Center hub
                drawCircle(color = Color.White, radius = 14f, center = center)
                drawCircle(color = bezelColor, radius = 8f, center = center)
            }

            // Live Center Kaaba / Aligned Badge
            if (isAligned) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF10B981),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = "اتجاه القبلة صحيح",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Live Telemetry Row (Current Heading vs Qibla Bearing)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "اتجاه هاتفك الآن",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (isLive) "${compass.azimuthDegrees.roundToInt()}°" else "--°",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "زاوية الكعبة",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${String.format(Locale.US, "%.1f", qiblaAngle)}°",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = IslamicGoldPrimary
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "الفرق المتبقي",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (isLive) "${abs(signedDelta).roundToInt()}°" else "--°",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isAligned) Color(0xFF059669) else IslamicGreenPrimary
                )
            }
        }

        // Calibration Hint Banner when magnetometer accuracy is low
        if (compass.needsCalibration) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                color = IslamicGoldLight,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.ScreenRotation,
                        contentDescription = null,
                        tint = IslamicGoldPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "دقة البوصلة منخفضة — حرّك الهاتف في الهواء على شكل رقم (8) وأبعده عن المعادن لمعايرته.",
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = IslamicGoldDark
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "أمسك الهاتف بشكل مسطح وأدر جسمك حتى يصبح السهم الذهبي والكعبة في أعلى الدائرة.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun CitySearchPickerDialog(
    selectedCity: IslamicCity,
    useAutoLocation: Boolean,
    isDetectingGps: Boolean,
    onRequestAutoGps: () -> Unit,
    onSelectCity: (IslamicCity) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredCities = remember(searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            PrayerTimeCalculator.predefinedCities
        } else {
            PrayerTimeCalculator.predefinedCities.filter {
                it.nameArabic.contains(q, ignoreCase = true) ||
                    it.country.contains(q, ignoreCase = true)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "اختر المحافظة أو المدينة",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Auto GPS Banner Button
                Surface(
                    color = if (useAutoLocation && selectedCity.id == "gps_auto") IslamicGreenLight else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onRequestAutoGps)
                        .testTag("city_dialog_auto_gps_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(IslamicGreenPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isDetectingGps) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Icon(
                                    Icons.Filled.MyLocation,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تحديد موقعي تلقائياً (GPS)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = IslamicGreenPrimary
                            )
                            Text(
                                text = if (useAutoLocation && selectedCity.id == "gps_auto") {
                                    "الموقع الحالي: ${selectedCity.nameArabic} - ${selectedCity.country}"
                                } else {
                                    "التعرف التلقائي على مدينتك ومحافظتك لدقة المواقيت"
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Instant Search Input
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("city_search_input"),
                    placeholder = { Text("ابحث عن محافظة أو مدينة...", fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "مسح", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                // Filtered Cities List
                if (filteredCities.isEmpty()) {
                    Text(
                        text = "لم يتم العثور على مدينة مطابقة. استخدم التحديد التلقائي عبر GPS أعلاه.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(filteredCities, key = { it.id }) { city ->
                            val isSelected = !useAutoLocation && city.id == selectedCity.id
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = city.nameArabic,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface,
                                        fontSize = 14.sp
                                    )
                                },
                                supportingContent = {
                                    Text(city.country, fontSize = 11.sp)
                                },
                                trailingContent = {
                                    if (isSelected) {
                                        Icon(Icons.Filled.Check, contentDescription = null, tint = IslamicGreenPrimary)
                                    }
                                },
                                modifier = Modifier
                                    .clickable { onSelectCity(city) }
                                    .padding(vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}

@Composable
fun CalculationMethodDialog(
    selectedMethod: PrayerCalculationMethod,
    effectiveMethod: PrayerCalculationMethod,
    selectedAsrMadhab: AsrMadhab,
    onSelectMethod: (PrayerCalculationMethod) -> Unit,
    onSelectAsrMadhab: (AsrMadhab) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "طريقة حساب المواقيت ومذهب العصر",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    Text(
                        text = "الهيئة الفلكية المعتمدة:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = IslamicGreenPrimary
                    )
                    if (selectedMethod == PrayerCalculationMethod.AUTO) {
                        Text(
                            text = "المطبق تلقائياً الآن: ${effectiveMethod.titleArabic}",
                            fontSize = 11.sp,
                            color = IslamicGoldPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                items(PrayerCalculationMethod.entries) { method ->
                    val isSelected = method == selectedMethod
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) IslamicGreenLight else Color.Transparent)
                            .clickable { onSelectMethod(method) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { onSelectMethod(method) },
                            colors = RadioButtonDefaults.colors(selectedColor = IslamicGreenPrimary)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = method.titleArabic,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                                color = if (isSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = method.descriptionArabic,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Divider()
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "مذهب حساب صلاة العصر:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = IslamicGreenPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }

                items(AsrMadhab.entries) { madhab ->
                    val isSelected = madhab == selectedAsrMadhab
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) IslamicGreenLight else Color.Transparent)
                            .clickable { onSelectAsrMadhab(madhab) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { onSelectAsrMadhab(madhab) },
                            colors = RadioButtonDefaults.colors(selectedColor = IslamicGreenPrimary)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = madhab.titleArabic,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp,
                            color = if (isSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
            ) {
                Text("حفظ وإغلاق")
            }
        }
    )
}

@Composable
private fun SunnahTimeChip(
    title: String,
    time: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = IslamicGoldPrimary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = title,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = time,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

