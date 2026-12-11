package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.DailyWorshipLog
import com.example.service.FastingHabitType
import com.example.service.PrayerAdherenceStatus
import com.example.service.UserPreferencesRepository
import com.example.service.WorshipTrackerRepository
import com.example.service.safeAuthStateFlow
import com.example.service.safeFirebaseAuthOrNull
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorshipTrackerScreen(
    userPrefs: UserPreferencesRepository? = null,
    initialTab: Int = 0,
    onOpenDailyWird: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { WorshipTrackerRepository(context) }
    val currentUser by remember(context) { safeAuthStateFlow(context) }
        .collectAsState(initial = safeFirebaseAuthOrNull(context)?.currentUser)
    val userId = currentUser?.uid

    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }

    val monthDates = remember { WorshipTrackerRepository.recentDateKeys(30) }
    val recentDates = remember(monthDates) { monthDates.take(7) }
    var selectedDateKey by remember { mutableStateOf(recentDates.first()) }
    var logsByDate by remember {
        mutableStateOf(monthDates.associateWith { repo.getLocalLog(it) })
    }
    var syncStatusText by remember { mutableStateOf<String?>(null) }

    // Real-time cloud sync when signed in
    LaunchedEffect(userId) {
        if (!userId.isNullOrBlank()) {
            repo.observeCloudLogs(userId).collect { cloudMap ->
                if (cloudMap.isNotEmpty()) {
                    logsByDate = logsByDate + cloudMap
                }
            }
        }
    }

    val currentLog = logsByDate[selectedDateKey] ?: DailyWorshipLog(dateKey = selectedDateKey)
    val orderedWeekLogs = remember(logsByDate, recentDates) {
        recentDates.map { logsByDate[it] ?: DailyWorshipLog(dateKey = it) }
    }
    val orderedMonthLogs = remember(logsByDate, monthDates) {
        monthDates.map { logsByDate[it] ?: DailyWorshipLog(dateKey = it) }
    }
    val weeklySummary = remember(orderedWeekLogs) {
        WorshipTrackerRepository.computeWeeklySummary(orderedWeekLogs)
    }

    val todayKey = remember { WorshipTrackerRepository.todayDateKey() }

    fun syncTodayToDailyWird(log: DailyWorshipLog) {
        if (log.dateKey == todayKey && userPrefs != null) {
            userPrefs.setDailyWirdItemCompleted("prayers_5", log.fardCompletedCount() >= 5)
            userPrefs.setDailyWirdItemCompleted("witr_qiyam", log.witrDone)
        }
    }

    LaunchedEffect(Unit) {
        syncTodayToDailyWird(repo.getLocalLog(todayKey))
    }

    fun updateLog(transform: (DailyWorshipLog) -> DailyWorshipLog) {
        val updated = transform(currentLog).copy(dateKey = selectedDateKey)
        logsByDate = logsByDate + (selectedDateKey to updated)
        repo.saveLocalLog(updated)
        syncTodayToDailyWird(updated)
        if (!userId.isNullOrBlank()) {
            scope.launch {
                val res = repo.syncLogToCloud(userId, updated)
                syncStatusText = if (res.isSuccess) "تم الحفظ والمزامنة السحابية ✓" else "محفوظ محلياً"
            }
        } else {
            syncStatusText = "محفوظ محلياً على جهازك ✓"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("متابع العبادات وقضاء الفوائت", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(
                            text = if (!userId.isNullOrBlank()) "مزامنة سحابية مفعّلة" else "حفظ محلي آمن",
                            fontSize = 11.sp,
                            color = IslamicGreenPrimary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("worship_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    if (onOpenDailyWird != null) {
                        TextButton(
                            onClick = onOpenDailyWird,
                            modifier = Modifier.testTag("worship_open_wird_btn")
                        ) {
                            Text("الورد اليومي", fontWeight = FontWeight.Bold, color = IslamicGreenPrimary, fontSize = 12.sp)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = IslamicGreenPrimary
            ) {
                listOf("اليوم والصلوات", "السجل الشهري", "قضاء الفوائت").forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                text = label,
                                fontSize = 12.5.sp,
                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("worship_tab_$idx")
                    )
                }
            }

            if (selectedTab == 1) {
                WorshipMonthlyHeatmapTab(
                    monthLogs = orderedMonthLogs,
                    selectedDateKey = selectedDateKey,
                    onSelectDay = { dateKey ->
                        selectedDateKey = dateKey
                        selectedTab = 0
                    }
                )
            } else if (selectedTab == 2 && userPrefs != null) {
                QadaTrackerTab(
                    userPrefs = userPrefs,
                    onLogQadaFastingToday = {
                        updateLog { log -> log.copy(fastingType = FastingHabitType.VOLUNTARY.code) }
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
                ) {
            // Hero Weekly Summary Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF0A3D2C), IslamicGreenPrimary, Color(0xFF14532D))
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "إنجازك خلال آخر 7 أيام",
                                        color = Color(0xFFD1FAE5),
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = "سلسلة المحافظة: ${weeklySummary.activeStreakDays} يوم",
                                        color = Color(0xFFFDE68A),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        fontFamily = AmiriFontFamily
                                    )
                                }
                                Surface(
                                    color = IslamicGoldPrimary.copy(alpha = 0.25f),
                                    shape = CircleShape
                                ) {
                                    Box(
                                        modifier = Modifier.size(56.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${currentLog.dailyScorePercent()}%",
                                            color = Color(0xFFFDE68A),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 15.sp
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                WorshipStatMini("الفروض", "${weeklySummary.totalFardLogged}/35")
                                WorshipStatMini("جماعة", "${weeklySummary.totalCongregation}")
                                WorshipStatMini("الرواتب", "${weeklySummary.totalRawatibRakats} ركعة")
                                WorshipStatMini("الصيام", "${weeklySummary.totalFastingDays} يوم")
                            }

                            // 7-day visual mini bar strip
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                orderedWeekLogs.reversed().forEach { dayLog ->
                                    val score = dayLog.dailyScorePercent()
                                    val isSel = dayLog.dateKey == selectedDateKey
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { selectedDateKey = dayLog.dateKey }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(18.dp)
                                                .height(42.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color.White.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.BottomCenter
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .fillMaxHeight((score / 100f).coerceIn(0.08f, 1f))
                                                    .background(
                                                        if (isSel) Color(0xFFFDE68A) else Color(0xFF6EE7B7)
                                                    )
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = dayLog.dateKey.takeLast(2),
                                            color = if (isSel) Color(0xFFFDE68A) else Color.White.copy(alpha = 0.78f),
                                            fontSize = 10.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Date selector chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(recentDates) { dateKey ->
                        val isToday = dateKey == recentDates.first()
                        val isSel = dateKey == selectedDateKey
                        FilterChip(
                            selected = isSel,
                            onClick = { selectedDateKey = dateKey },
                            label = {
                                Text(
                                    text = if (isToday) "اليوم" else WorshipTrackerRepository.formatArabicShortDate(dateKey),
                                    fontSize = 12.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        )
                    }
                }
            }

            // 5 Obligatory Prayers
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("الصلوات الخمس المفروضة", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = IslamicGreenPrimary)
                            Text("${currentLog.fardCompletedCount()} / 5", fontWeight = FontWeight.ExtraBold, color = IslamicGoldDark, fontSize = 13.sp)
                        }

                        val prayers = listOf(
                            "fajr" to "الفجر",
                            "dhuhr" to "الظهر",
                            "asr" to "العصر",
                            "maghrib" to "المغرب",
                            "isha" to "العشاء"
                        )
                        prayers.forEach { (key, label) ->
                            val currentStatus = currentLog.prayerStatus(key)
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(label, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        PrayerAdherenceStatus.CONGREGATION,
                                        PrayerAdherenceStatus.ON_TIME,
                                        PrayerAdherenceStatus.QADA,
                                        PrayerAdherenceStatus.NONE
                                    ).forEach { status ->
                                        val selected = currentStatus == status
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    updateLog { log ->
                                                        when (key) {
                                                            "fajr" -> log.copy(fajr = status.code)
                                                            "dhuhr" -> log.copy(dhuhr = status.code)
                                                            "asr" -> log.copy(asr = status.code)
                                                            "maghrib" -> log.copy(maghrib = status.code)
                                                            else -> log.copy(isha = status.code)
                                                        }
                                                    }
                                                }
                                                .testTag("worship_${key}_${status.code}"),
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (selected) {
                                                when (status) {
                                                    PrayerAdherenceStatus.CONGREGATION -> IslamicGreenPrimary
                                                    PrayerAdherenceStatus.ON_TIME -> Color(0xFF0D9488)
                                                    PrayerAdherenceStatus.QADA -> IslamicGoldPrimary
                                                    PrayerAdherenceStatus.NONE -> MaterialTheme.colorScheme.surfaceVariant
                                                }
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                            }
                                        ) {
                                            Text(
                                                text = status.arabicLabel,
                                                fontSize = 11.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected && status != PrayerAdherenceStatus.NONE) Color.White else MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Sunnah Rawatib + Duha + Witr
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("السنن الرواتب (12 ركعة)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = IslamicGreenPrimary)
                                Text("«من صلى اثنتي عشرة ركعة بُني له بيت في الجنة»", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = "${currentLog.sunnahRawatibCount} / 12",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = IslamicGoldDark
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0, 2, 4, 6, 8, 10, 12).forEach { count ->
                                val sel = currentLog.sunnahRawatibCount == count
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { updateLog { it.copy(sunnahRawatibCount = count) } }
                                        .testTag("rawatib_$count"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (sel) IslamicGreenPrimary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                ) {
                                    Text(
                                        text = "$count",
                                        textAlign = TextAlign.Center,
                                        color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilterChip(
                                selected = currentLog.duhaDone,
                                onClick = { updateLog { it.copy(duhaDone = !it.duhaDone) } },
                                label = { Text("صلاة الضحى", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                                leadingIcon = {
                                    Icon(
                                        if (currentLog.duhaDone) Icons.Filled.CheckCircle else Icons.Filled.WbSunny,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("worship_duha_chip")
                            )
                            FilterChip(
                                selected = currentLog.witrDone,
                                onClick = { updateLog { it.copy(witrDone = !it.witrDone) } },
                                label = { Text("صلاة الوتر", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                                leadingIcon = {
                                    Icon(
                                        if (currentLog.witrDone) Icons.Filled.CheckCircle else Icons.Filled.NightsStay,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("worship_witr_chip")
                            )
                        }
                    }
                }
            }

            // Voluntary Fasting Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Brightness3, contentDescription = null, tint = IslamicGoldPrimary)
                            Text("صيام التطوع والأيام المباركة", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = IslamicGreenPrimary)
                        }
                        val activeFast = FastingHabitType.fromCode(currentLog.fastingType)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FastingHabitType.entries.chunked(2).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowItems.forEach { fast ->
                                        val isSel = activeFast == fast
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { updateLog { it.copy(fastingType = fast.code) } }
                                                .testTag("worship_fast_${fast.code}"),
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isSel) IslamicGoldLight else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            border = if (isSel) BorderStroke(1.5.dp, IslamicGoldPrimary) else null
                                        ) {
                                            Text(
                                                text = fast.arabicLabel,
                                                fontSize = 12.sp,
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSel) IslamicGoldDark else MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            syncStatusText?.let { msg ->
                item {
                    Text(
                        text = msg,
                        fontSize = 12.sp,
                        color = IslamicGreenPrimary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
                }
            }
        }
    }
}

@Composable
private fun WorshipMonthlyHeatmapTab(
    monthLogs: List<DailyWorshipLog>,
    selectedDateKey: String,
    onSelectDay: (String) -> Unit
) {
    val totalFard = monthLogs.sumOf { it.fardCompletedCount() }
    val totalCong = monthLogs.sumOf { it.fardCongregationCount() }
    val totalFast = monthLogs.count { FastingHabitType.fromCode(it.fastingType) != FastingHabitType.NONE }
    val avgScore = if (monthLogs.isNotEmpty()) monthLogs.sumOf { it.dailyScorePercent() } / monthLogs.size else 0
    val chronoLogs = remember(monthLogs) { monthLogs.reversed() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = IslamicGreenPrimary)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "ملخص التزامك الشهري (آخر 30 يوماً)",
                        fontFamily = AmiriFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color(0xFFFDE68A)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        WorshipStatMini("المتوسط", "$avgScore%")
                        WorshipStatMini("الفروض", "$totalFard/150")
                        WorshipStatMini("جماعة", "$totalCong")
                        WorshipStatMini("الصيام", "$totalFast يوم")
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "خريطة المحافظة اليومية (اضغط أي يوم للتعديل)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = IslamicGreenPrimary
                    )
                    // 6-column x 5-row clean heatmap for 30 days
                    chronoLogs.chunked(6).forEach { rowLogs ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowLogs.forEach { log ->
                                val score = log.dailyScorePercent()
                                val hasFast = FastingHabitType.fromCode(log.fastingType) != FastingHabitType.NONE
                                val tileColor = when {
                                    score >= 85 -> IslamicGreenPrimary
                                    score >= 55 -> Color(0xFF10B981)
                                    score >= 25 -> IslamicGreenLight
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                }
                                val textColor = if (score >= 55) Color.White else MaterialTheme.colorScheme.onSurface
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(tileColor)
                                        .clickable { onSelectDay(log.dateKey) }
                                        .testTag("worship_heatmap_${log.dateKey}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = log.dateKey.takeLast(2),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textColor
                                        )
                                        Text(
                                            text = if (score > 0) "$score%" else "—",
                                            fontSize = 9.sp,
                                            color = textColor.copy(alpha = 0.85f)
                                        )
                                    }
                                    if (hasFast) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(IslamicGoldPrimary)
                                        )
                                    }
                                }
                            }
                            repeat(6 - rowLogs.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        HeatmapLegendBox("ممتاز 85%+", IslamicGreenPrimary)
                        HeatmapLegendBox("جيد 55%+", Color(0xFF10B981))
                        HeatmapLegendBox("بداية", IslamicGreenLight)
                        HeatmapLegendBox("صيام", IslamicGoldPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatmapLegendBox(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun QadaTrackerTab(
    userPrefs: UserPreferencesRepository,
    onLogQadaFastingToday: () -> Unit
) {
    val settings by userPrefs.settings.collectAsState()
    val remainingFast = (settings.qadaFastingTotal - settings.qadaFastingCompleted).coerceAtLeast(0)
    val fastProgress = if (settings.qadaFastingTotal > 0) {
        (settings.qadaFastingCompleted.toFloat() / settings.qadaFastingTotal.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val totalMissedPrayers = settings.qadaFajr + settings.qadaDhuhr + settings.qadaAsr + settings.qadaMaghrib + settings.qadaIsha

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
    ) {
        // 1. Qada Fasting Card (Ramadan & Missed Fast Days)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.2.dp, IslamicGoldPrimary.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.NightsStay, contentDescription = null, tint = IslamicGoldPrimary)
                            Column {
                                Text("قضاء أيام الصيام الفائتة", fontWeight = FontWeight.Bold, fontSize = 15.5.sp, color = IslamicGreenPrimary)
                                Text("متابعة أيام رمضان (للسفر أو المرض أو العذر)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Surface(color = IslamicGoldLight, shape = RoundedCornerShape(10.dp)) {
                            Text(
                                text = "المتبقي: $remainingFast",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                color = IslamicGoldDark,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Set Total Days Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("إجمالي الأيام المطلوب قضاؤها:", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalIconButton(
                                onClick = { userPrefs.setQadaFastingPlan((settings.qadaFastingTotal - 1).coerceAtLeast(0)) },
                                modifier = Modifier.size(38.dp).testTag("qada_fast_total_minus")
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "إنقاص")
                            }
                            Text(
                                text = "${settings.qadaFastingTotal}",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                                color = IslamicGreenPrimary,
                                modifier = Modifier.widthIn(min = 28.dp),
                                textAlign = TextAlign.Center
                            )
                            FilledTonalIconButton(
                                onClick = { userPrefs.setQadaFastingPlan(settings.qadaFastingTotal + 1) },
                                modifier = Modifier.size(38.dp).testTag("qada_fast_total_plus")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "زيادة")
                            }
                        }
                    }

                    // Quick Preset Chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(3, 5, 7, 10, 15, 30)) { preset ->
                            FilterChip(
                                selected = settings.qadaFastingTotal == preset,
                                onClick = { userPrefs.setQadaFastingPlan(preset) },
                                label = { Text("$preset أيام", fontSize = 11.5.sp) }
                            )
                        }
                    }

                    if (settings.qadaFastingTotal > 0) {
                        LinearProgressIndicator(
                            progress = { fastProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = IslamicGreenPrimary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Text(
                            text = "تم قضاء ${settings.qadaFastingCompleted} من ${settings.qadaFastingTotal} يوم (${(fastProgress * 100).toInt()}%)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = IslamicGreenPrimary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    userPrefs.adjustQadaFastingCompleted(1)
                                    onLogQadaFastingToday()
                                },
                                enabled = remainingFast > 0,
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("qada_fast_mark_done_btn")
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (remainingFast == 0) "أتممت القضاء بحمد الله!" else "قضيتُ يوماً اليوم ✓",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            if (settings.qadaFastingCompleted > 0) {
                                OutlinedButton(
                                    onClick = { userPrefs.adjustQadaFastingCompleted(-1) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("تراجع", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Qada Missed Prayers Counter
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                        Column {
                            Text("سجل قضاء الصلوات الفائتة", fontWeight = FontWeight.Bold, fontSize = 15.5.sp, color = IslamicGreenPrimary)
                            Text("أضف الفوائت وخصمها فور قضائها بانتظام", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(color = IslamicGreenLight, shape = RoundedCornerShape(10.dp)) {
                            Text(
                                text = "المجموع: $totalMissedPrayers",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = IslamicGreenPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val prayerRows = listOf(
                        Triple("fajr", "صلاة الفجر", settings.qadaFajr),
                        Triple("dhuhr", "صلاة الظهر", settings.qadaDhuhr),
                        Triple("asr", "صلاة العصر", settings.qadaAsr),
                        Triple("maghrib", "صلاة المغرب", settings.qadaMaghrib),
                        Triple("isha", "صلاة العشاء", settings.qadaIsha)
                    )

                    prayerRows.forEach { (key, label, count) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilledTonalButton(
                                        onClick = { userPrefs.adjustQadaPrayer(key, -1) },
                                        enabled = count > 0,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.heightIn(min = 38.dp).testTag("qada_prayer_done_$key")
                                    ) {
                                        Text("قضيت -1", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text(
                                        text = "$count",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp,
                                        color = if (count > 0) IslamicGoldDark else IslamicGreenPrimary,
                                        modifier = Modifier.widthIn(min = 32.dp),
                                        textAlign = TextAlign.Center
                                    )
                                    FilledTonalIconButton(
                                        onClick = { userPrefs.adjustQadaPrayer(key, 1) },
                                        modifier = Modifier.size(38.dp).testTag("qada_prayer_add_$key")
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "إضافة صلاة فائتة")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorshipStatMini(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
        Text(text = label, color = Color(0xFFD1FAE5), fontSize = 10.5.sp)
    }
}
