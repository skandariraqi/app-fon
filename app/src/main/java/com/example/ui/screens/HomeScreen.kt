package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import com.example.service.UserPreferencesRepository
import com.example.ui.components.MainDestination
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    userPrefs: UserPreferencesRepository,
    onNavigateDestination: (MainDestination) -> Unit,
    onOpenPrayerTimes: () -> Unit,
    onOpenNearestMosques: () -> Unit,
    onOpenKhatmahPlanner: () -> Unit,
    onOpenCardCreator: () -> Unit,
    onOpenOfflineDownloads: () -> Unit = {},
    onOpenTadabburJournal: () -> Unit = {},
    onOpenHifzStudio: () -> Unit = {},
    onOpenZakatSeasons: () -> Unit = {},
    onOpenSpiritualWird: () -> Unit = {},
    onOpenSurah: (Int) -> Unit,
    onOpenPage: (Int) -> Unit = { page -> onOpenSurah(com.example.data.QuranData.getSurahForPage(page).id) },
    onOpenAdhkarCategory: (AdhkarCategory) -> Unit
) {
    val context = LocalContext.current
    val settings by userPrefs.settings.collectAsState()

    val selectedCity = remember(
        settings.selectedCityId,
        settings.useAutoLocation,
        settings.autoLocationName,
        settings.autoLocationLat,
        settings.autoLocationLon
    ) {
        userPrefs.resolveActiveCity(settings)
    }

    val schedule = remember(selectedCity, settings.calculationMethodId, settings.asrMadhabId) {
        PrayerTimeCalculator.calculateTimes(
            city = selectedCity,
            method = PrayerCalculationMethod.fromId(settings.calculationMethodId),
            asrMadhab = AsrMadhab.fromId(settings.asrMadhabId)
        )
    }

    val todayHadith = remember { HadithData.nawawiHadiths.first() }
    val todayCard = remember { DawahCardsData.cards.first() }
    val todayName = remember {
        val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        NamesOfAllahData.names[(dayOfYear - 1) % NamesOfAllahData.names.size]
    }

    val formattedDate = remember {
        val sdf = SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar"))
        sdf.format(Date())
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(12.dp))

            // Greeting and Date Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "السَّلَامُ عَلَيْكُمْ وَرَحْمَةُ اللَّهِ",
                        fontFamily = AmiriFontFamily,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslamicGreenPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formattedDate,
                        fontSize = 12.sp,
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

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = { onNavigateDestination(MainDestination.SETTINGS) },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(IslamicGreenLight)
                            .testTag("home_settings_btn")
                    ) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = "الإعدادات والضبط",
                            tint = IslamicGreenPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Hero Mosque Banner with Prayer Overlay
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
                            .height(210.dp),
                        contentScale = ContentScale.Crop
                    )

                    // Gradient overlay to make text pop
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x3306251A),
                                        Color(0xCC06251A),
                                        Color(0xF206251A)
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
                        Surface(
                            color = IslamicGoldPrimary,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "الصلاة القادمة: ${schedule.nextPrayerName}",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = schedule.timeRemainingFormatted,
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AmiriFontFamily,
                            maxLines = 1
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onOpenNearestMosques,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.94f)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("hero_nearest_mosque_btn")
                            ) {
                                Icon(Icons.Filled.Mosque, contentDescription = null, tint = IslamicGreenPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "أقرب مسجد",
                                    color = IslamicGreenPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            FilledTonalButton(
                                onClick = onOpenPrayerTimes,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.94f)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                            ) {
                                Icon(Icons.Filled.AccessTime, contentDescription = null, tint = IslamicGreenPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "أوقات الصلاة",
                                    color = IslamicGreenPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5 Daily Prayers Compact Horizontal Row
        item {
            val prayers = listOf(
                schedule.fajr,
                schedule.sunrise,
                schedule.dhuhr,
                schedule.asr,
                schedule.maghrib,
                schedule.isha
            )

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(prayers) { prayer ->
                    Card(
                        modifier = Modifier
                            .width(84.dp)
                            .clickable(onClick = onOpenPrayerTimes),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (prayer.isNext) IslamicGreenLight else MaterialTheme.colorScheme.surface
                        ),
                        border = if (prayer.isNext) CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(IslamicGoldPrimary)) else null
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = prayer.arabicName,
                                fontSize = 12.sp,
                                fontWeight = if (prayer.isNext) FontWeight.Bold else FontWeight.Medium,
                                color = if (prayer.isNext) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = prayer.timeFormatted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (prayer.isNext) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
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
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                    ) {
                        Icon(Icons.Filled.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "متابعة القراءة (صفحة $currentPage)",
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
                                .height(42.dp),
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
                                userPrefs.recordPageRead()
                                val next = (currentPage + 1).coerceAtMost(604)
                                userPrefs.savePageBookmark(next)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "تسجيل صفحة",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Quick Access Features Grid (6 Items)
        item {
            Text(
                text = "الخدمات الإسلامية السريعة",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionCard(
                        title = "المسبحة",
                        subtitle = "${settings.tasbihCount} تسبيحة",
                        icon = Icons.Filled.SelfImprovement,
                        color = IslamicGreenPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateDestination(MainDestination.TASBEEH) }
                    )
                    QuickActionCard(
                        title = "أذكار الصباح",
                        subtitle = "حصنك اليومي",
                        icon = Icons.Filled.WbSunny,
                        color = IslamicGoldPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onNavigateDestination(MainDestination.ADHKAR)
                            onOpenAdhkarCategory(AdhkarCategory.MORNING)
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionCard(
                        title = "أذكار المساء",
                        subtitle = "أمان وسكينة",
                        icon = Icons.Filled.NightlightRound,
                        color = Color(0xFF1E3A8A),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onNavigateDestination(MainDestination.ADHKAR)
                            onOpenAdhkarCategory(AdhkarCategory.EVENING)
                        }
                    )
                    QuickActionCard(
                        title = "القبلة والمواقيت",
                        subtitle = "اتجاه الكعبة",
                        icon = Icons.Filled.Explore,
                        color = Color(0xFF047857),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenPrayerTimes
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionCard(
                        title = "سماع القرآن",
                        subtitle = "تلاوات خاشعة",
                        icon = Icons.Filled.Headphones,
                        color = Color(0xFFB45309),
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateDestination(MainDestination.QURAN) }
                    )
                    QuickActionCard(
                        title = "أحكام التجويد",
                        subtitle = "إتقان التلاوة",
                        icon = Icons.Filled.AutoStories,
                        color = Color(0xFF4338CA),
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateDestination(MainDestination.LIBRARY) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionCard(
                        title = "أقرب مسجد",
                        subtitle = "رادار وخريطة GPS",
                        icon = Icons.Filled.NearMe,
                        color = Color(0xFF047857),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenNearestMosques
                    )
                    QuickActionCard(
                        title = "مخطط الختمة",
                        subtitle = "الورد اليومي",
                        icon = Icons.Filled.EventNote,
                        color = Color(0xFFD97706),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenKhatmahPlanner
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionCard(
                        title = "مصمم البطاقات",
                        subtitle = "كروت دعوية",
                        icon = Icons.Filled.DesignServices,
                        color = Color(0xFF9333EA),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenCardCreator
                    )
                    QuickActionCard(
                        title = "الإعدادات",
                        subtitle = "السحابة والتنبيهات",
                        icon = Icons.Filled.Tune,
                        color = Color(0xFF0F766E),
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateDestination(MainDestination.SETTINGS) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                    QuickActionCard(
                        title = "دفتر التدبر",
                        subtitle = "خواطر وبطاقات",
                        icon = Icons.Filled.EditNote,
                        color = Color(0xFFB45309),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tadabbur_journal_card"),
                        onClick = onOpenTadabburJournal
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionCard(
                        title = "استوديو التحفيظ",
                        subtitle = "تكرار ومراجعة ذكية",
                        icon = Icons.Filled.Psychology,
                        color = Color(0xFF047857),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_hifz_studio_card"),
                        onClick = onOpenHifzStudio
                    )
                    QuickActionCard(
                        title = "الزكاة ومواسم الطاعات",
                        subtitle = "حاسبة وهجري",
                        icon = Icons.Filled.Calculate,
                        color = Color(0xFF9A5B0B),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_zakat_seasons_card"),
                        onClick = onOpenZakatSeasons
                    )
                }

                QuickActionCard(
                    title = "الورد اليومي والإحصائيات الإيمانية",
                    subtitle = "أنجزت ${settings.dailyWirdChecked.size}/6 اليوم • سلسلة الثبات: ${settings.dailyWirdStreakDays} يوم",
                    icon = Icons.Filled.Insights,
                    color = IslamicGreenPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_spiritual_wird_card"),
                    onClick = onOpenSpiritualWird
                )
            }
        }

        // Name of Allah of the Day Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateDestination(MainDestination.LIBRARY) }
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
                        onClick = { onNavigateDestination(MainDestination.LIBRARY) },
                        shape = RoundedCornerShape(10.dp)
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

        // Dawah Card of the Day
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = IslamicGreenPrimary)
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
