package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AdhkarCategory
import com.example.data.DawahCardsData
import com.example.data.HadithData
import com.example.data.NamesOfAllahData
import com.example.service.AsrMadhab
import com.example.service.PrayerCalculationMethod
import com.example.service.PrayerTimeCalculator
import com.example.service.SadafRemoteConfigStore
import com.example.service.SadafUpdateChecker
import com.example.service.SadafUpdateState
import com.example.service.UserPreferencesRepository
import com.example.ui.components.MainDestination
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.SadafErrorContainer
import com.example.ui.theme.SadafOnErrorContainer
import com.example.ui.theme.SadafTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    userPrefs: UserPreferencesRepository,
    onNavigateDestination: (MainDestination) -> Unit,
    onOpenNamesOfAllah: () -> Unit = { onNavigateDestination(MainDestination.LIBRARY) },
    onOpenPrayerTimes: () -> Unit,
    onOpenNearestMosques: () -> Unit,
    onOpenKhatmahPlanner: () -> Unit,
    onOpenCardCreator: () -> Unit,
    onOpenOfflineDownloads: () -> Unit = {},
    onOpenTadabburJournal: () -> Unit = {},
    onOpenHifzStudio: () -> Unit = {},
    onOpenZakatSeasons: () -> Unit = {},
    onOpenSpiritualWird: () -> Unit = {},
    onOpenSupportSadaf: () -> Unit = {},
    onOpenWorshipTracker: () -> Unit = {},
    onOpenKhatmahCircles: () -> Unit = {},
    onOpenLearningPaths: () -> Unit = {},
    onOpenHajjMiras: () -> Unit = {},
    onOpenMaherVoice: () -> Unit = {},
    onOpenTajweedCoach: () -> Unit = {},
    onOpenIslamicQuiz: () -> Unit = {},
    onOpenHijriCalendar: (Int) -> Unit = {},
    onOpenPersonalDuas: () -> Unit = {},
    onOpenQiyamMushaf: () -> Unit = {},
    onOpenSurah: (Int) -> Unit,
    onOpenPage: (Int) -> Unit = { page -> onOpenSurah(com.example.data.QuranData.getSurahForPage(page).id) },
    onOpenAdhkarCategory: (AdhkarCategory) -> Unit
) {
    val context = LocalContext.current
    val settings by userPrefs.settings.collectAsState()
    val remoteConfig by SadafRemoteConfigStore.appConfig.collectAsState()
    val supportConfig by SadafRemoteConfigStore.supportConfig.collectAsState()
    val socialChannels by SadafRemoteConfigStore.socialChannels.collectAsState()
    val updateState by SadafUpdateChecker.updateState.collectAsState()
    val updateBannerDismissed by SadafUpdateChecker.bannerDismissed.collectAsState()
    val isCurrentlyDark = when (settings.themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    val selectedCity = remember(
        settings.selectedCityId,
        settings.useAutoLocation,
        settings.autoLocationName,
        settings.autoLocationLat,
        settings.autoLocationLon
    ) {
        userPrefs.resolveActiveCity(settings)
    }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000L)
        }
    }
    val currentDayOfYear = remember(nowMillis / 60_000L) {
        Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.DAY_OF_YEAR)
    }
    val prayerAdjustments = settings.prayerTimeAdjustments()
    val schedule = remember(selectedCity, settings.calculationMethodId, settings.asrMadhabId, prayerAdjustments, currentDayOfYear) {
        PrayerTimeCalculator.calculateTimes(
            city = selectedCity,
            date = Date(nowMillis),
            method = PrayerCalculationMethod.fromId(settings.calculationMethodId),
            asrMadhab = AsrMadhab.fromId(settings.asrMadhabId),
            adjustments = prayerAdjustments
        )
    }
    val liveCountdown = remember(schedule, nowMillis) {
        PrayerTimeCalculator.calculateLiveCountdown(schedule, nowMillis)
    }
    var showKhatmahCompletedDialog by remember { mutableStateOf(false) }
    var showHomeKhatmahDuaDialog by remember { mutableStateOf(false) }
    var showWuduPrayerGuideDialog by remember { mutableStateOf(false) }

    val remoteDawahCards by SadafRemoteConfigStore.remoteDawahCards.collectAsState()
    val dayOfYearIndex = remember { (Calendar.getInstance().get(Calendar.DAY_OF_YEAR) - 1).coerceAtLeast(0) }
    val todayHadith = remember(dayOfYearIndex) {
        HadithData.nawawiHadiths[dayOfYearIndex % HadithData.nawawiHadiths.size]
    }
    val todayCard = remember(remoteDawahCards, dayOfYearIndex) {
        val pool = if (remoteDawahCards.isNotEmpty()) remoteDawahCards else DawahCardsData.cards
        pool[dayOfYearIndex % pool.size]
    }
    val todayName = remember(dayOfYearIndex) {
        NamesOfAllahData.names[dayOfYearIndex % NamesOfAllahData.names.size]
    }

    val formattedDate = remember(currentDayOfYear) {
        val sdf = SimpleDateFormat("EEEE، d MMMM yyyy", Locale.forLanguageTag("ar"))
        sdf.format(Date())
    }
    val todayHijri = remember(currentDayOfYear, settings.hijriDayOffset) {
        com.example.service.HijriSeasonsCalendar.convertGregorianToHijri(
            gregorian = java.time.LocalDate.now(),
            offsetDays = settings.hijriDayOffset
        )
    }
    val activeSeasonBanner = remember(currentDayOfYear, settings.hijriDayOffset) {
        com.example.service.HijriSeasonsCalendar.resolveActiveSeasonBanner(
            today = java.time.LocalDate.now(),
            offsetDays = settings.hijriDayOffset
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(12.dp))

            // Greeting and Dual Hijri + Gregorian Date Header (tappable -> opens Hijri Calendar)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenHijriCalendar(0) }
                        .padding(vertical = 2.dp)
                        .testTag("home_hijri_date_header")
                ) {
                    Text(
                        text = "السَّلَامُ عَلَيْكُمْ وَرَحْمَةُ اللَّهِ",
                        fontFamily = AmiriFontFamily,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslamicGreenPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = "فتح التقويم الهجري",
                            tint = IslamicGoldDark,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = todayHijri.formatted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = IslamicGoldDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = formattedDate,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))

                // Selected City Pill and Quick Settings Button
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = IslamicGreenLight,
                        modifier = Modifier.clickable(onClick = onOpenPrayerTimes)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = selectedCity.nameArabic,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = IslamicGreenPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 120.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = {
                            val nextMode = if (isCurrentlyDark) "light" else "dark"
                            userPrefs.setThemeMode(nextMode)
                            Toast.makeText(
                                context,
                                if (nextMode == "dark") "تم تفعيل الوضع المسائي الليلي 🌙" else "تم تفعيل الوضع الصباحي الفاتح ☀️",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(IslamicGoldLight)
                            .testTag("home_theme_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (isCurrentlyDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = if (isCurrentlyDark) "التبديل إلى الوضع الفاتح" else "التبديل إلى الوضع الداكن",
                            tint = IslamicGoldDark,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = { onNavigateDestination(MainDestination.SETTINGS) },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(IslamicGreenLight)
                            .testTag("home_settings_btn")
                    ) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = "الإعدادات والضبط",
                            tint = IslamicGreenPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }

        // In-App Update Alert Banner (auto-appears when a newer build or Admin-recommended version is available)
        val availableUpdate = (updateState as? SadafUpdateState.UpdateAvailable)?.info
        if (availableUpdate != null && !updateBannerDismissed) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_update_available_banner"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = IslamicGreenLight),
                    border = BorderStroke(1.2.dp, IslamicGreenPrimary.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = IslamicGreenPrimary,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.SystemUpdate,
                                        contentDescription = "تحديث متاح",
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "تحديث جديد متاح لسَدْف",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.5.sp,
                                        color = IslamicGreenPrimary
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = IslamicGoldPrimary
                                    ) {
                                        Text(
                                            text = availableUpdate.latestVersionLabel,
                                            color = Color.White,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            maxLines = 1
                                        )
                                    }
                                }
                                Text(
                                    text = availableUpdate.releaseNotes,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    SadafUpdateChecker.openUpdateDownload(context, availableUpdate.downloadUrl)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("home_update_now_btn")
                            ) {
                                Icon(
                                    Icons.Filled.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تحديث الآن", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            OutlinedButton(
                                onClick = { SadafUpdateChecker.dismissBanner() },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("home_update_dismiss_btn")
                            ) {
                                Text("لاحقاً", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }
        }

        // Optional Remote Daily Wisdom Message managed via Sadaf Admin Console
        if (remoteConfig.dailyWisdomMessage.isNotBlank()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_daily_wisdom_banner"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = IslamicGoldLight),
                    border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = IslamicGoldDark,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "إشراقة اليوم من سَدْف",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGoldDark
                            )
                            Text(
                                text = remoteConfig.dailyWisdomMessage,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Optional Remote Announcement & Maintenance Banners managed via Sadaf Admin Console
        if (remoteConfig.maintenanceNotice.isNotBlank()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_maintenance_notice_banner"),
                    shape = RoundedCornerShape(14.dp),
                    color = SadafErrorContainer,
                    border = BorderStroke(1.dp, SadafOnErrorContainer.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Info,
                            contentDescription = null,
                            tint = SadafOnErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = remoteConfig.maintenanceNotice,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = SadafOnErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (remoteConfig.announcementActive && remoteConfig.announcementTitle.isNotBlank()) {
            item {
                val safeLink = remoteConfig.announcementLinkUrl.trim()
                    .takeIf { it.startsWith("https://", ignoreCase = true) }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (safeLink != null) {
                                Modifier.clickable {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeLink)))
                                    }
                                }
                            } else Modifier
                        )
                        .testTag("home_remote_announcement_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = IslamicGoldLight),
                    border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = IslamicGoldPrimary
                            ) {
                                Text(
                                    text = remoteConfig.announcementBadge.ifBlank { "إعلان سَدْف" },
                                    color = Color.White,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = remoteConfig.announcementTitle,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = IslamicGoldDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (safeLink != null) {
                                Icon(
                                    Icons.Filled.OpenInNew,
                                    contentDescription = "فتح الرابط",
                                    tint = IslamicGoldDark,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (remoteConfig.announcementBody.isNotBlank()) {
                            Text(
                                text = remoteConfig.announcementBody,
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Hero Mosque Banner with Live Prayer Countdown
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenPrayerTimes)
                    .testTag("hero_prayer_card"),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Pre-generated Islamic Hero Image
                    Image(
                        painter = painterResource(id = R.drawable.islamic_banner),
                        contentDescription = "سَدْف",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(224.dp),
                        contentScale = ContentScale.Crop
                    )

                    // Gradient overlay to make text pop
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x4006251A),
                                        Color(0xCC06251A),
                                        Color(0xF506251A)
                                    )
                                )
                            )
                    )

                    // Content on top of banner
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .align(Alignment.BottomStart)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = IslamicGoldPrimary,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "الصلاة القادمة: ${liveCountdown.nextPrayerName}",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = liveCountdown.clockFormatted,
                                    color = Color(0xFFFDE68A),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        val readableRemaining = buildString {
                            append("متبقي ")
                            if (liveCountdown.hours > 0) {
                                append("${liveCountdown.hours} ساعة و ")
                            }
                            append("${liveCountdown.minutes} دقيقة")
                        }
                        Text(
                            text = readableRemaining,
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AmiriFontFamily,
                            maxLines = 1
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { liveCountdown.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = Color(0xFFFDE68A),
                            trackColor = Color.White.copy(alpha = 0.22f)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onOpenNearestMosques,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.95f)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("hero_nearest_mosque_btn")
                            ) {
                                Icon(Icons.Filled.Mosque, contentDescription = null, tint = Color(0xFF065F46), modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "أقرب مسجد",
                                    color = Color(0xFF065F46),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            FilledTonalButton(
                                onClick = onOpenPrayerTimes,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.95f)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("hero_prayer_times_btn")
                            ) {
                                Icon(Icons.Filled.Explore, contentDescription = null, tint = Color(0xFF065F46), modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "المواقيت والقبلة",
                                    color = Color(0xFF065F46),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-Width 6-Prayer Strip (all 6 times visible at a glance, 12h ص/م, live highlight)
        item {
            val prayers = listOf(
                schedule.fajr,
                schedule.sunrise,
                schedule.dhuhr,
                schedule.asr,
                schedule.maghrib,
                schedule.isha
            )
            val nowCal = remember(nowMillis) { Calendar.getInstance().apply { timeInMillis = nowMillis } }
            val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenPrayerTimes)
                    .testTag("home_prayers_strip_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    prayers.forEach { prayer ->
                        val isLiveNext = prayer.arabicName == liveCountdown.nextPrayerName
                        val prayerMinutes = prayer.hour24 * 60 + prayer.minute
                        val isPassed = !isLiveNext && prayerMinutes <= nowMinutes
                        val (time12, period) = PrayerTimeCalculator.format12HourArabic(prayer.hour24, prayer.minute)

                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isLiveNext) IslamicGreenPrimary else Color.Transparent,
                            border = if (isLiveNext) BorderStroke(1.2.dp, IslamicGoldPrimary) else null
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = prayer.arabicName,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isLiveNext) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = when {
                                        isLiveNext -> Color(0xFFFDE68A)
                                        isPassed -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = time12,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = when {
                                        isLiveNext -> Color.White
                                        isPassed -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = period,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isLiveNext -> Color(0xFFA7F3D0)
                                        isPassed -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        else -> IslamicGoldDark
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Customizable "اختصاراتي السريعة" Quick Shortcuts Bar
        item {
            HomeQuickShortcutsBar(
                pinnedIds = settings.pinnedHomeShortcutIds,
                remoteConfig = remoteConfig,
                onUpdatePinnedIds = { userPrefs.setPinnedHomeShortcuts(it) },
                onOpenMushaf = {
                    val lastPage = settings.bookmark?.pageNumber?.coerceIn(1, 604) ?: 1
                    onOpenPage(lastPage)
                },
                onOpenQiyamMushaf = onOpenQiyamMushaf,
                onOpenTajweedCoach = onOpenTajweedCoach,
                onOpenMaherVoice = onOpenMaherVoice,
                onOpenHijriCalendar = { onOpenHijriCalendar(0) },
                onOpenPrayerTimes = onOpenPrayerTimes,
                onOpenAdhkar = { onNavigateDestination(MainDestination.ADHKAR) },
                onOpenPersonalDuas = onOpenPersonalDuas,
                onOpenWorshipTracker = onOpenWorshipTracker,
                onOpenKhatmahCircles = onOpenKhatmahCircles,
                onOpenHifzStudio = onOpenHifzStudio,
                onOpenMosques = onOpenNearestMosques,
                onOpenIslamicQuiz = onOpenIslamicQuiz
            )
        }

        // Automatic Seasonal Islamic Banner (Ramadan, Dhul-Hijjah 1-10, Ashura, White Days, Shawwal, Pre-Ramadan)
        if (activeSeasonBanner != null) {
            item {
                val (fajr12, fajrPeriod) = PrayerTimeCalculator.format12HourArabic(schedule.fajr.hour24, schedule.fajr.minute)
                val (maghrib12, maghribPeriod) = PrayerTimeCalculator.format12HourArabic(schedule.maghrib.hour24, schedule.maghrib.minute)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenHijriCalendar(if (activeSeasonBanner.isRamadan) 1 else 0) }
                        .testTag("home_seasonal_banner_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (activeSeasonBanner.isRamadan || activeSeasonBanner.isDhulHijjahTen) {
                            Color(0xFF0A3A2A)
                        } else {
                            IslamicGoldLight
                        }
                    ),
                    border = BorderStroke(
                        1.2.dp,
                        if (activeSeasonBanner.isRamadan || activeSeasonBanner.isDhulHijjahTen) {
                            IslamicGoldPrimary.copy(alpha = 0.7f)
                        } else {
                            IslamicGoldPrimary.copy(alpha = 0.55f)
                        }
                    )
                ) {
                    val isDarkSeason = activeSeasonBanner.isRamadan || activeSeasonBanner.isDhulHijjahTen
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isDarkSeason) IslamicGoldPrimary else IslamicGreenPrimary
                            ) {
                                Text(
                                    text = activeSeasonBanner.badge,
                                    color = if (isDarkSeason) Color(0xFF06251A) else Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = activeSeasonBanner.hijriDateLabel,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkSeason) Color(0xFFFDE68A) else IslamicGoldDark
                            )
                        }
                        Text(
                            text = activeSeasonBanner.title,
                            fontFamily = AmiriFontFamily,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkSeason) Color.White else Color(0xFF1F2937),
                            lineHeight = 24.sp
                        )
                        if (activeSeasonBanner.isRamadan) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.12f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("أذان الفجر", fontSize = 11.5.sp, color = Color(0xFFD1FAE5))
                                        Text("$fajr12 $fajrPeriod", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                    }
                                }
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = IslamicGoldPrimary.copy(alpha = 0.25f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("الإفطار (المغرب)", fontSize = 11.5.sp, color = Color(0xFFFDE68A))
                                        Text("$maghrib12 $maghribPeriod", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                    }
                                }
                            }
                        }
                        activeSeasonBanner.takbeerText?.let { takbeer ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = takbeer,
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 15.sp,
                                    color = Color(0xFFFDE68A),
                                    textAlign = TextAlign.Center,
                                    lineHeight = 23.sp,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = activeSeasonBanner.subtitle,
                                fontSize = 11.5.sp,
                                color = if (isDarkSeason) Color(0xFFD1FAE5) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 2
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = "فتح التقويم والإمساكية",
                                tint = if (isDarkSeason) Color(0xFFFDE68A) else IslamicGreenPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Automatic Friday Sunnah Checklist OR Daily Forgotten Sunnah Card
        item {
            com.example.ui.components.FridayAndSunnahHomeCard(
                onOpenSurahKahf = { onOpenSurah(18) },
                onOpenTasbeeh = { onNavigateDestination(MainDestination.TASBEEH) }
            )
        }

        // Resume Quran Reading & Khatmah Progress Card
        item {
            val bm = settings.bookmark
            val currentPage = bm?.pageNumber ?: 1
            val progress = (currentPage.toFloat() / 604f).coerceIn(0f, 1f)
            val percent = (progress * 100).toInt()

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_resume_quran"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(IslamicGreenLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.MenuBook, contentDescription = null, tint = IslamicGreenPrimary)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "مصحف المدينة (ختمة التلاوة)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = if (bm != null) "آخر موضع: صفحة ${bm.pageNumber} • سورة ${bm.surahName}" else "ابدأ من صفحة 1 • سورة الفاتحة",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = IslamicGreenLight
                        ) {
                            Text(
                                text = "$percent%",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = IslamicGreenPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = IslamicGreenPrimary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "صفحة $currentPage من 604",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "الهدف: ختمة كل ${settings.khatmahDays} يوم",
                            fontSize = 11.sp,
                            color = IslamicGoldPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { onOpenPage(currentPage) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                    ) {
                        Icon(Icons.Filled.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (currentPage >= 604) "مراجعة صفحة الختم (604)" else "متابعة القراءة (صفحة $currentPage)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenKhatmahPlanner,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.EventNote, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "مخطط الختمة",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                if (currentPage >= 604) {
                                    showKhatmahCompletedDialog = true
                                } else {
                                    userPrefs.recordPageRead()
                                    val next = (currentPage + 1).coerceAtMost(604)
                                    userPrefs.savePageBookmark(next)
                                    if (next >= 604) {
                                        showKhatmahCompletedDialog = true
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (currentPage >= 604) Icons.Filled.EmojiEvents else Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (currentPage >= 604) IslamicGoldPrimary else MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (currentPage >= 604) "ختمة جديدة" else "تسجيل صفحة",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (showKhatmahCompletedDialog) {
                        AlertDialog(
                            onDismissRequest = { showKhatmahCompletedDialog = false },
                            icon = {
                                Icon(
                                    Icons.Filled.EmojiEvents,
                                    contentDescription = null,
                                    tint = IslamicGoldPrimary,
                                    modifier = Modifier.size(36.dp)
                                )
                            },
                            title = {
                                Text(
                                    text = "مبارك! أتممت ختمة القرآن الكريم 🌟",
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            },
                            text = {
                                Text(
                                    text = "تقبّل الله منك تلاوتك وجعل القرآن ربيع قلبك ونور صدرك. هل ترغب في بدء ختمة مباركة جديدة من الصفحة الأولى الآن؟",
                                    lineHeight = 22.sp
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        userPrefs.resetKhatmahProgress()
                                        showKhatmahCompletedDialog = false
                                        Toast.makeText(context, "بدأت ختمة جديدة مباركة من سورة الفاتحة 📖", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                                ) {
                                    Text("بدء ختمة جديدة", fontWeight = FontWeight.Bold)
                                }
                            },
                            dismissButton = {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(
                                        onClick = {
                                            showKhatmahCompletedDialog = false
                                            showHomeKhatmahDuaDialog = true
                                        }
                                    ) {
                                        Text("دعاء الختم", color = IslamicGoldDark, fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(onClick = { showKhatmahCompletedDialog = false }) {
                                        Text("لاحقاً")
                                    }
                                }
                            }
                        )
                    }
                    if (showHomeKhatmahDuaDialog) {
                        KhatmahDuaDialog(onDismiss = { showHomeKhatmahDuaDialog = false })
                    }
                }
            }
        }

        // Organized Islamic Services Directory (3 clean thematic groups, zero duplication)
        item {
            val currentHour = remember(nowMillis) {
                Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
            }
            val isMorningWindow = currentHour in 4..14

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "الخدمات الإسلامية الشاملة",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.primary
                )

                // Group 1: القرآن والحفظ والتجويد
                ServiceGroupHeader(title = "القرآن والحفظ والتجويد", icon = Icons.Filled.AutoStories)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (remoteConfig.enableMaherVoice || remoteConfig.enableTajweedCoach) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (remoteConfig.enableMaherVoice) {
                                QuickActionCard(
                                    title = "التسميع الصوتي (ماهر)",
                                    subtitle = "تسميع وتصحيح فوري",
                                    icon = Icons.Filled.Mic,
                                    color = Color(0xFF047857),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("home_maher_voice_card"),
                                    onClick = onOpenMaherVoice
                                )
                            }
                            if (remoteConfig.enableTajweedCoach) {
                                QuickActionCard(
                                    title = "معلّم التجويد التفاعلي",
                                    subtitle = "شرح وتلقين وتصحيح",
                                    icon = Icons.Filled.RecordVoiceOver,
                                    color = Color(0xFF4338CA),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("home_tajweed_coach_card"),
                                    onClick = onOpenTajweedCoach
                                )
                            }
                        }
                    }

                    if (remoteConfig.enableHifzStudio || remoteConfig.enableKhatmahCircles) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (remoteConfig.enableHifzStudio) {
                                QuickActionCard(
                                    title = "استوديو التحفيظ",
                                    subtitle = "مراجعة وتكرار ذكي",
                                    icon = Icons.Filled.Psychology,
                                    color = Color(0xFF0F766E),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("home_hifz_studio_card"),
                                    onClick = onOpenHifzStudio
                                )
                            }
                            if (remoteConfig.enableKhatmahCircles) {
                                QuickActionCard(
                                    title = "الختمة الجماعية",
                                    subtitle = "مع العائلة والأصدقاء",
                                    icon = Icons.Filled.Groups,
                                    color = Color(0xFF0D9488),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("home_khatmah_circles_card"),
                                    onClick = onOpenKhatmahCircles
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionCard(
                            title = "دفتر التدبر",
                            subtitle = "خواطر وملاحظات",
                            icon = Icons.Filled.EditNote,
                            color = Color(0xFFB45309),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tadabbur_journal_card"),
                            onClick = onOpenTadabburJournal
                        )
                        QuickActionCard(
                            title = "التحميل دون إنترنت",
                            subtitle = "صفحات وتلاوات",
                            icon = Icons.Filled.CloudDownload,
                            color = Color(0xFF065F46),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_offline_downloads_card"),
                            onClick = onOpenOfflineDownloads
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Group 2: العبادات والأحكام اليومية
                ServiceGroupHeader(title = "العبادات والأحكام اليومية", icon = Icons.Filled.Mosque)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionCard(
                            title = "أذكار الصباح",
                            subtitle = if (isMorningWindow) "وقتها الآن • حصنك اليومي" else "حصنك اليومي",
                            icon = Icons.Filled.WbSunny,
                            color = IslamicGoldPrimary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_morning_adhkar_card"),
                            onClick = {
                                onNavigateDestination(MainDestination.ADHKAR)
                                onOpenAdhkarCategory(AdhkarCategory.MORNING)
                            }
                        )
                        QuickActionCard(
                            title = "أذكار المساء",
                            subtitle = if (!isMorningWindow) "وقتها الآن • أمان وسكينة" else "أمان وسكينة",
                            icon = Icons.Filled.NightlightRound,
                            color = Color(0xFF1E3A8A),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_evening_adhkar_card"),
                            onClick = {
                                onNavigateDestination(MainDestination.ADHKAR)
                                onOpenAdhkarCategory(AdhkarCategory.EVENING)
                            }
                        )
                    }

                    if (remoteConfig.enableHijriCalendar || remoteConfig.enableWorshipTracker) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (remoteConfig.enableHijriCalendar) {
                                QuickActionCard(
                                    title = "التقويم الهجري والإمساكية",
                                    subtitle = "${todayHijri.day} ${todayHijri.monthNameArabic} • محوّل ومواسم",
                                    icon = Icons.Filled.CalendarMonth,
                                    color = Color(0xFF047857),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("home_hijri_calendar_card"),
                                    onClick = { onOpenHijriCalendar(0) }
                                )
                            }
                            if (remoteConfig.enableWorshipTracker) {
                                QuickActionCard(
                                    title = "متابع العبادات والقضاء",
                                    subtitle = "صلوات • سجل شهري • قضاء",
                                    icon = Icons.Filled.FactCheck,
                                    color = Color(0xFF0F5132),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("home_worship_tracker_card"),
                                    onClick = onOpenWorshipTracker
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionCard(
                            title = "الورد اليومي",
                            subtitle = "${settings.dailyWirdChecked.size}/6 اليوم • ${settings.dailyWirdStreakDays} يوم ثبات",
                            icon = Icons.Filled.Insights,
                            color = IslamicGreenPrimary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_spiritual_wird_card"),
                            onClick = onOpenSpiritualWird
                        )
                        QuickActionCard(
                            title = "أدعيتي الخاصة",
                            subtitle = if (settings.personalDuas.isEmpty()) "دوّن أدعيتك ومناجاتك" else "${settings.personalDuas.size} دعاء محفوظ",
                            icon = Icons.Filled.Favorite,
                            color = Color(0xFFBE185D),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_personal_duas_card"),
                            onClick = onOpenPersonalDuas
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (remoteConfig.enableZakatSeasons) {
                            QuickActionCard(
                                title = "حاسبة الزكاة الشرعية",
                                subtitle = "نصاب الذهب والفضة",
                                icon = Icons.Filled.Calculate,
                                color = Color(0xFF9A5B0B),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_zakat_seasons_card"),
                                onClick = onOpenZakatSeasons
                            )
                        }
                        QuickActionCard(
                            title = "الحج والميراث",
                            subtitle = "مناسك وحاسبة فرائض",
                            icon = Icons.Filled.Balance,
                            color = Color(0xFFB47F28),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_hajj_miras_card"),
                            onClick = onOpenHajjMiras
                        )
                    }

                    QuickActionCard(
                        title = "دليل الوضوء والصلاة المصوّر",
                        subtitle = "تعلّم صفة الوضوء والصلاة خطوة بخطوة مع النطق الصوتي",
                        icon = Icons.Filled.AutoFixHigh,
                        color = Color(0xFF0E7490),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_wudu_prayer_guide_card"),
                        onClick = { showWuduPrayerGuideDialog = true }
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Group 3: العلم الشرعي والدعوة
                ServiceGroupHeader(title = "العلم الشرعي والدعوة", icon = Icons.Filled.School)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (remoteConfig.enableLearningPaths || remoteConfig.enableQuizGame) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (remoteConfig.enableLearningPaths) {
                                QuickActionCard(
                                    title = "المسارات التعليمية",
                                    subtitle = "دروس وشهادات إتمام",
                                    icon = Icons.Filled.School,
                                    color = Color(0xFF1D4ED8),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("home_learning_paths_card"),
                                    onClick = onOpenLearningPaths
                                )
                            }
                            if (remoteConfig.enableQuizGame) {
                                QuickActionCard(
                                    title = "مسابقة التحدي الإسلامي",
                                    subtitle = "أسئلة ونقاط ومراتب",
                                    icon = Icons.Filled.EmojiEvents,
                                    color = Color(0xFFD97706),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("home_islamic_quiz_card"),
                                    onClick = onOpenIslamicQuiz
                                )
                            }
                        }
                    }

                    if (remoteConfig.enableCardStudio) {
                        QuickActionCard(
                            title = "مصمم البطاقات الدعوية",
                            subtitle = "صمّم وشارك الآيات والأحاديث بأجمل القوالب",
                            icon = Icons.Filled.DesignServices,
                            color = Color(0xFF9333EA),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_card_creator_card"),
                            onClick = onOpenCardCreator
                        )
                    }
                }
            }
        }

        // Name of Allah of the Day Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenNamesOfAllah)
                    .testTag("home_name_of_allah"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = IslamicGoldLight,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "اسم الله لليوم",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IslamicGoldPrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "﴿وَلِلَّهِ الْأَسْمَاءُ الْحُسْنَىٰ فَادْعُوهُ بِهَا﴾",
                                fontSize = 11.sp,
                                fontFamily = AmiriFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = todayName.name,
                            fontFamily = AmiriFontFamily,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = IslamicGreenPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = todayName.meaning,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))
                    FilledTonalButton(
                        onClick = onOpenNamesOfAllah,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("الـ 99 اسماً", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Daily Hadith Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.FormatQuote, contentDescription = null, tint = IslamicGoldPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "حديث اليوم المتجدد",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = IslamicGoldPrimary
                            )
                        }

                        IconButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "${todayHadith.title}\n\n«${todayHadith.arabicText}»\n\n${todayHadith.source} - تطبيق سَدْف")
                                }
                                context.startActivity(Intent.createChooser(intent, "مشاركة الحديث"))
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "مشاركة", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = todayHadith.arabicText,
                        fontFamily = AmiriFontFamily,
                        fontSize = 17.sp,
                        lineHeight = 26.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${todayHadith.narrator} • ${todayHadith.source}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Voluntary Support & Sadaqah Jariyah Card (can be toggled remotely via Admin Console)
        if (supportConfig.enabled && remoteConfig.enableSupportPage) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenSupportSadaf)
                        .testTag("home_support_sadaf_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = IslamicGoldLight,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.VolunteerActivism,
                                    contentDescription = "دعم تطبيق سَدْف",
                                    tint = IslamicGoldDark,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ادعم استمرارية سَدْف",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                color = IslamicGreenPrimary
                            )
                            Text(
                                text = "تطبيق مجاني وخالٍ من الإعلانات • ساهم في الخوادم والتطوير",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onOpenSupportSadaf,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("ساهم", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Official Social Media Channels Card (shown automatically once admin configures channel URLs)
        if (socialChannels.activeChannels().isNotEmpty()) {
            item {
                com.example.ui.components.OfficialSocialChannelsCard(
                    config = socialChannels
                )
            }
        }

        // Dawah Card of the Day
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SadafTheme.colors.heroGradientStart)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "كارت دعوي لليوم",
                        color = Color(0xFFA7F3D0),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "« ${todayCard.text} »",
                        fontFamily = AmiriFontFamily,
                        fontSize = 20.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = todayCard.reference,
                        color = Color(0xFFD1FAE5),
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, todayCard.toShareableText())
                            }
                            context.startActivity(Intent.createChooser(intent, "مشاركة البطاقة"))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGoldPrimary),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("مشاركة البطاقة في واتساب", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showWuduPrayerGuideDialog) {
        WuduPrayerStepGuideDialog(
            initialTab = 0,
            onDismiss = { showWuduPrayerGuideDialog = false }
        )
    }
}

@Composable
private fun ServiceGroupHeader(
    title: String,
    icon: ImageVector
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = IslamicGoldDark,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .heightIn(min = 74.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
