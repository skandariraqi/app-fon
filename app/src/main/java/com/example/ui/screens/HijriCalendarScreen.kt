package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.text.input.KeyboardType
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
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HijriCalendarScreen(
    userPrefs: UserPreferencesRepository,
    initialTab: Int = 0,
    onShareAsCard: ((text: String, source: String) -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val settings by userPrefs.settings.collectAsState()
    val offsetDays = settings.hijriDayOffset
    val today = remember { LocalDate.now() }
    val todayHijri = remember(today, offsetDays) {
        HijriSeasonsCalendar.convertGregorianToHijri(today, offsetDays)
    }

    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    var viewedYear by rememberSaveable { mutableIntStateOf(todayHijri.year) }
    var viewedMonth by rememberSaveable { mutableIntStateOf(todayHijri.month) }

    val monthData = remember(viewedYear, viewedMonth, offsetDays, today) {
        HijriSeasonsCalendar.buildHijriMonthGrid(viewedYear, viewedMonth, offsetDays, today)
    }

    var selectedDayNum by remember(viewedYear, viewedMonth) {
        mutableIntStateOf(
            if (viewedYear == todayHijri.year && viewedMonth == todayHijri.month) todayHijri.day else 1
        )
    }
    val selectedCell = monthData.days.firstOrNull { it.hijriDay == selectedDayNum }
        ?: monthData.days.first()

    val activeCity = remember(
        settings.selectedCityId,
        settings.useAutoLocation,
        settings.autoLocationName,
        settings.autoLocationLat,
        settings.autoLocationLon
    ) {
        userPrefs.resolveActiveCity(settings)
    }
    val calcMethod = remember(settings.calculationMethodId) {
        PrayerCalculationMethod.fromId(settings.calculationMethodId)
    }
    val asrMadhab = remember(settings.asrMadhabId) {
        AsrMadhab.fromId(settings.asrMadhabId)
    }

    val tabs = listOf("التقويم", "الإمساكية", "محوّل التاريخ", "المواسم")

    fun goPrevMonth() {
        if (viewedMonth == 1) {
            viewedMonth = 12
            viewedYear -= 1
        } else {
            viewedMonth -= 1
        }
    }

    fun goNextMonth() {
        if (viewedMonth == 12) {
            viewedMonth = 1
            viewedYear += 1
        } else {
            viewedMonth += 1
        }
    }

    fun jumpToRamadan() {
        val targetYear = if (todayHijri.month <= 9) todayHijri.year else todayHijri.year + 1
        viewedYear = targetYear
        viewedMonth = 9
        selectedDayNum = if (todayHijri.year == targetYear && todayHijri.month == 9) todayHijri.day else 1
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("التقويم الهجري والإمساكية", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(
                            text = todayHijri.formatted + if (offsetDays != 0) " (${if (offsetDays > 0) "+$offsetDays" else "$offsetDays"} يوم)" else "",
                            fontSize = 11.5.sp,
                            color = IslamicGoldDark,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("hijri_cal_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            viewedYear = todayHijri.year
                            viewedMonth = todayHijri.month
                            selectedDayNum = todayHijri.day
                        },
                        modifier = Modifier.testTag("hijri_cal_today_btn")
                    ) {
                        Text("اليوم", fontWeight = FontWeight.Bold, color = IslamicGreenPrimary)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = IslamicGreenPrimary
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                text = label,
                                fontSize = 12.5.sp,
                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("hijri_cal_tab_$idx")
                    )
                }
            }

            when (selectedTab) {
                0 -> HijriMonthlyGridTab(
                    monthData = monthData,
                    selectedCell = selectedCell,
                    offsetDays = offsetDays,
                    fastingReminderEnabled = settings.fastingSunnahReminder,
                    activeCity = activeCity,
                    calcMethod = calcMethod,
                    asrMadhab = asrMadhab,
                    onSelectDay = { selectedDayNum = it },
                    onPrevMonth = { goPrevMonth() },
                    onNextMonth = { goNextMonth() },
                    onJumpToRamadan = { jumpToRamadan() },
                    onOffsetChange = { newOff ->
                        userPrefs.setHijriDayOffset(newOff)
                        PrayerReminderScheduler.scheduleDailySpiritualReminders(context)
                        Toast.makeText(
                            context,
                            if (newOff == 0) "تم ضبط الهلال على التوقيت الفلكي القياسي" else "تم تعديل الهلال بـ ${if (newOff > 0) "+$newOff" else "$newOff"} يوم",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onToggleFastingReminder = { enabled ->
                        userPrefs.setFastingSunnahReminder(enabled)
                        PrayerReminderScheduler.scheduleDailySpiritualReminders(context)
                        Toast.makeText(
                            context,
                            if (enabled) "تم تفعيل تذكير صيام الأيام البيض والاثنين والخميس 🌙" else "تم إيقاف تذكير صيام التطوع",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
                1 -> HijriImsakiyaTab(
                    monthData = monthData,
                    activeCity = activeCity,
                    calcMethod = calcMethod,
                    asrMadhab = asrMadhab,
                    prayerAdjustments = settings.prayerTimeAdjustments(),
                    onPrevMonth = { goPrevMonth() },
                    onNextMonth = { goNextMonth() },
                    onJumpToRamadan = { jumpToRamadan() },
                    onShareAsCard = onShareAsCard
                )
                2 -> HijriDateConverterTab(
                    today = today,
                    offsetDays = offsetDays
                )
                3 -> HijriSeasonsOverviewTab(
                    offsetDays = offsetDays
                )
            }
        }
    }
}

@Composable
private fun HijriMonthlyGridTab(
    monthData: HijriMonthCalendarData,
    selectedCell: HijriCalendarDayCell,
    offsetDays: Int,
    fastingReminderEnabled: Boolean,
    activeCity: com.example.service.IslamicCity,
    calcMethod: PrayerCalculationMethod,
    asrMadhab: AsrMadhab,
    onSelectDay: (Int) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToRamadan: () -> Unit,
    onOffsetChange: (Int) -> Unit,
    onToggleFastingReminder: (Boolean) -> Unit
) {
    val selectedDateUtil = remember(selectedCell.gregorianDate) {
        Date.from(selectedCell.gregorianDate.atStartOfDay(ZoneId.systemDefault()).toInstant())
    }
    val selectedDaySchedule = remember(selectedCell.gregorianDate, activeCity, calcMethod, asrMadhab) {
        PrayerTimeCalculator.calculateTimes(
            city = activeCity,
            date = selectedDateUtil,
            method = calcMethod,
            asrMadhab = asrMadhab
        )
    }
    val fullGregFmt = remember { DateTimeFormatter.ofPattern("EEEE، d MMMM yyyy", Locale.forLanguageTag("ar")) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Month Navigation Header Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(IslamicGreenPrimary, Color(0xFF0A3823))))
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = onPrevMonth,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .testTag("hijri_prev_month_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "الشهر السابق", tint = Color.White)
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${monthData.hijriMonthNameArabic} ${monthData.hijriYear} هـ",
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    color = Color(0xFFFDE68A)
                                )
                                Text(
                                    text = monthData.gregorianSpanLabel,
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }

                            IconButton(
                                onClick = onNextMonth,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .testTag("hijri_next_month_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "الشهر التالي", tint = Color.White)
                            }
                        }

                        // Quick Ramadan Jump + Legend Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = IslamicGoldPrimary.copy(alpha = 0.25f),
                                border = BorderStroke(1.dp, Color(0x88FDE68A)),
                                modifier = Modifier
                                    .clickable(onClick = onJumpToRamadan)
                                    .testTag("hijri_jump_ramadan_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Filled.NightsStay, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(14.dp))
                                    Text("انتقال لرمضان", color = Color(0xFFFDE68A), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = "المدينة: ${activeCity.nameArabic}",
                                fontSize = 11.5.sp,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }

        // Interactive 7-Column Calendar Grid Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Weekday Header Row
                    Row(modifier = Modifier.fillMaxWidth()) {
                        HijriSeasonsCalendar.arabicWeekdaysShort.forEachIndexed { idx, dayName ->
                            Text(
                                text = dayName,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (idx == 5) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // Build grid slots (leading blanks + days)
                    val totalSlots = monthData.firstDayOfWeekColumn + monthData.days.size
                    val rowCount = (totalSlots + 6) / 7
                    for (r in 0 until rowCount) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (c in 0 until 7) {
                                val slotIdx = r * 7 + c
                                val dayIdx = slotIdx - monthData.firstDayOfWeekColumn
                                val cell = monthData.days.getOrNull(dayIdx)
                                if (cell == null) {
                                    Spacer(modifier = Modifier.weight(1f).height(50.dp))
                                } else {
                                    val isSelected = cell.hijriDay == selectedCell.hijriDay
                                    val bgColor = when {
                                        isSelected -> IslamicGreenPrimary
                                        cell.isToday -> IslamicGoldPrimary.copy(alpha = 0.25f)
                                        cell.occasionLabel != null -> Color(0xFFFEF3C7)
                                        cell.isWhiteDay -> IslamicGreenLight.copy(alpha = 0.55f)
                                        else -> Color.Transparent
                                    }
                                    val borderColor = when {
                                        isSelected -> IslamicGoldPrimary
                                        cell.isToday -> IslamicGreenPrimary
                                        cell.occasionLabel != null -> IslamicGoldPrimary.copy(alpha = 0.6f)
                                        else -> Color.Transparent
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(bgColor)
                                            .then(
                                                if (borderColor != Color.Transparent) {
                                                    Modifier.border(1.2.dp, borderColor, RoundedCornerShape(10.dp))
                                                } else Modifier
                                            )
                                            .clickable { onSelectDay(cell.hijriDay) }
                                            .testTag("hijri_day_cell_${cell.hijriDay}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = "${cell.hijriDay}",
                                                fontSize = 14.sp,
                                                fontWeight = if (isSelected || cell.isToday) FontWeight.ExtraBold else FontWeight.Bold,
                                                color = when {
                                                    isSelected -> Color.White
                                                    cell.occasionLabel != null -> IslamicGoldDark
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            Text(
                                                text = "${cell.gregorianDate.dayOfMonth}",
                                                fontSize = 9.5.sp,
                                                color = if (isSelected) Color(0xFFFDE68A) else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            // Tiny indicator dot for Mon/Thu or White Day or Occasion
                                            if (cell.occasionLabel != null || cell.isWhiteDay || cell.isMondayOrThursday) {
                                                Spacer(modifier = Modifier.height(1.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.5.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            when {
                                                                isSelected -> Color(0xFFFDE68A)
                                                                cell.occasionLabel != null -> IslamicGoldPrimary
                                                                cell.isWhiteDay -> IslamicGreenPrimary
                                                                else -> Color(0xFF0284C7)
                                                            }
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Legend Row
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        CalendarLegendDot("مناسبة", IslamicGoldPrimary)
                        CalendarLegendDot("الأيام البيض", IslamicGreenPrimary)
                        CalendarLegendDot("الاثنين/الخميس", Color(0xFF0284C7))
                    }
                }
            }
        }

        // Selected Day Full Details + Live Prayer Times for That Exact Day
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.2.dp, IslamicGreenPrimary.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("hijri_selected_day_details")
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedCell.hijriDay} ${monthData.hijriMonthNameArabic} ${monthData.hijriYear} هـ",
                                fontFamily = AmiriFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp,
                                color = IslamicGreenPrimary
                            )
                            Text(
                                text = selectedCell.gregorianDate.format(fullGregFmt),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selectedCell.isToday) {
                            Surface(color = IslamicGreenPrimary, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    "اليوم",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    selectedCell.occasionLabel?.let { occ ->
                        Surface(
                            color = IslamicGoldLight,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = IslamicGoldDark, modifier = Modifier.size(16.dp))
                                Text(occ, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = IslamicGoldDark)
                            }
                        }
                    }

                    selectedCell.sunnahNote?.let { note ->
                        Text(
                            text = note,
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Text(
                        text = "مواقيت الصلاة لهذا اليوم (${activeCity.nameArabic}):",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslamicGreenPrimary
                    )
                    val dayPrayers = listOf(
                        selectedDaySchedule.fajr,
                        selectedDaySchedule.sunrise,
                        selectedDaySchedule.dhuhr,
                        selectedDaySchedule.asr,
                        selectedDaySchedule.maghrib,
                        selectedDaySchedule.isha
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        dayPrayers.forEach { p ->
                            val (t12, period) = PrayerTimeCalculator.format12HourArabic(p.hour24, p.minute)
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(p.arabicName, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    Text(t12, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                    Text(period, fontSize = 9.sp, color = IslamicGoldDark, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Moon-Sighting Adjustment (-2..+2) & Sunnah Fasting Reminders Card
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Brightness3, contentDescription = null, tint = IslamicGoldPrimary, modifier = Modifier.size(20.dp))
                        Text("معايرة رؤية الهلال (تعديل التاريخ الهجري)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Text(
                        text = "يمكنك تقديم أو تأخير التاريخ الهجري حسب ثبوت رؤية الهلال في بلدك وينعكس فوراً في كامل التطبيق:",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(-2, -1, 0, 1, 2).forEach { off ->
                            val label = when {
                                off == 0 -> "قياسي"
                                off > 0 -> "+$off يوم"
                                else -> "$off يوم"
                            }
                            FilterChip(
                                selected = offsetDays == off,
                                onClick = { onOffsetChange(off) },
                                label = {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hijri_offset_chip_$off")
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("تنبيه صيام التطوع والمواسم", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            Text(
                                "إشعار مساءً ليلة الأيام البيض (13-14-15) وليلة الاثنين والخميس وعرفة وعاشوراء",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = fastingReminderEnabled,
                            onCheckedChange = onToggleFastingReminder,
                            modifier = Modifier.testTag("hijri_fasting_reminder_switch")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarLegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HijriImsakiyaTab(
    monthData: HijriMonthCalendarData,
    activeCity: com.example.service.IslamicCity,
    calcMethod: PrayerCalculationMethod,
    asrMadhab: AsrMadhab,
    prayerAdjustments: com.example.service.PrayerTimeAdjustments = com.example.service.PrayerTimeAdjustments(),
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToRamadan: () -> Unit,
    onShareAsCard: ((text: String, source: String) -> Unit)? = null
) {
    val context = LocalContext.current
    val schedules = remember(monthData, activeCity, calcMethod, asrMadhab, prayerAdjustments) {
        monthData.days.map { cell ->
            val d = Date.from(cell.gregorianDate.atStartOfDay(ZoneId.systemDefault()).toInstant())
            cell to PrayerTimeCalculator.calculateTimes(activeCity, d, calcMethod, asrMadhab, prayerAdjustments)
        }
    }

    fun buildShareableImsakiyaText(): String {
        val sb = StringBuilder()
        sb.appendLine("🌙 إمساكية ${monthData.hijriMonthNameArabic} ${monthData.hijriYear} هـ — ${activeCity.nameArabic}")
        sb.appendLine("(${monthData.gregorianSpanLabel})")
        sb.appendLine("─────────────────────")
        sb.appendLine("اليوم | إمساك | فجر | مغرب")
        schedules.forEach { (cell, sched) ->
            val fajrMin = (sched.fajr.hour24 * 60 + sched.fajr.minute - 10).coerceAtLeast(0)
            val imsak = PrayerTimeCalculator.format12HourArabic(fajrMin / 60, fajrMin % 60).first
            val fajr = PrayerTimeCalculator.format12HourArabic(sched.fajr.hour24, sched.fajr.minute).first
            val maghrib = PrayerTimeCalculator.format12HourArabic(sched.maghrib.hour24, sched.maghrib.minute).first
            sb.appendLine("${cell.hijriDay} ${monthData.hijriMonthNameArabic} | $imsak | $fajr | $maghrib")
        }
        sb.appendLine("─────────────────────")
        sb.append("تم توليدها عبر تطبيق «سَدْف»")
        return sb.toString()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = IslamicGreenPrimary)
            ) {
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
                        IconButton(onClick = onPrevMonth) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "السابق", tint = Color.White)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "إمساكية ${monthData.hijriMonthNameArabic} ${monthData.hijriYear} هـ",
                                fontFamily = AmiriFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp,
                                color = Color(0xFFFDE68A)
                            )
                            Text(
                                text = "${activeCity.nameArabic} • ${monthData.gregorianSpanLabel}",
                                fontSize = 11.5.sp,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        IconButton(onClick = onNextMonth) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "التالي", tint = Color.White)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_TEXT, buildShareableImsakiyaText())
                                }
                                context.startActivity(
                                    android.content.Intent.createChooser(sendIntent, "مشاركة الإمساكية")
                                )
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color.White.copy(alpha = 0.92f),
                                contentColor = IslamicGreenPrimary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("hijri_share_imsakiya_text_btn")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("مشاركة الإمساكية", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        if (onShareAsCard != null) {
                            FilledTonalButton(
                                onClick = {
                                    val highlight = schedules.firstOrNull { it.first.isToday } ?: schedules.firstOrNull()
                                    if (highlight != null) {
                                        val (c, s) = highlight
                                        val fMin = (s.fajr.hour24 * 60 + s.fajr.minute - 10).coerceAtLeast(0)
                                        val ims = PrayerTimeCalculator.format12HourArabic(fMin / 60, fMin % 60).first
                                        val fjr = PrayerTimeCalculator.format12HourArabic(s.fajr.hour24, s.fajr.minute).first
                                        val mgr = PrayerTimeCalculator.format12HourArabic(s.maghrib.hour24, s.maghrib.minute).first
                                        val cardBody = "إمساكية ${c.hijriDay} ${monthData.hijriMonthNameArabic} ${monthData.hijriYear} هـ\nالإمساك: $ims ص • الفجر: $fjr ص • الإفطار (المغرب): $mgr م"
                                        onShareAsCard(cardBody, "مواقيت ${activeCity.nameArabic} — تطبيق سَدْف")
                                    }
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color(0xFFFDE68A),
                                    contentColor = Color(0xFF78350F)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("hijri_share_imsakiya_card_btn")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("بطاقة الإمساكية", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }

                    if (monthData.hijriMonth != 9) {
                        OutlinedButton(
                            onClick = onJumpToRamadan,
                            border = BorderStroke(1.dp, Color(0xAAFDE68A)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.NightsStay, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("عرض إمساكية شهر رمضان المبارك", color = Color(0xFFFDE68A), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }

        // Table Header
        item {
            Surface(
                color = IslamicGoldLight,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("اليوم", modifier = Modifier.weight(1.1f), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = IslamicGoldDark, textAlign = TextAlign.Center)
                    Text("إمساك", modifier = Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = IslamicGoldDark, textAlign = TextAlign.Center)
                    Text("فجر", modifier = Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = IslamicGoldDark, textAlign = TextAlign.Center)
                    Text("ظهر", modifier = Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = IslamicGoldDark, textAlign = TextAlign.Center)
                    Text("عصر", modifier = Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = IslamicGoldDark, textAlign = TextAlign.Center)
                    Text("مغرب", modifier = Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = IslamicGoldDark, textAlign = TextAlign.Center)
                    Text("عشاء", modifier = Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = IslamicGoldDark, textAlign = TextAlign.Center)
                }
            }
        }

        items(schedules, key = { it.first.hijriDay }) { (cell, sched) ->
            // Imsak = 10 minutes before Fajr
            val fajrTotalMin = (sched.fajr.hour24 * 60 + sched.fajr.minute - 10).coerceAtLeast(0)
            val imsak12 = PrayerTimeCalculator.format12HourArabic(fajrTotalMin / 60, fajrTotalMin % 60).first
            val fajr12 = PrayerTimeCalculator.format12HourArabic(sched.fajr.hour24, sched.fajr.minute).first
            val dhuhr12 = PrayerTimeCalculator.format12HourArabic(sched.dhuhr.hour24, sched.dhuhr.minute).first
            val asr12 = PrayerTimeCalculator.format12HourArabic(sched.asr.hour24, sched.asr.minute).first
            val maghrib12 = PrayerTimeCalculator.format12HourArabic(sched.maghrib.hour24, sched.maghrib.minute).first
            val isha12 = PrayerTimeCalculator.format12HourArabic(sched.isha.hour24, sched.isha.minute).first

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = when {
                    cell.isToday -> IslamicGreenPrimary
                    cell.isWhiteDay -> IslamicGreenLight.copy(alpha = 0.55f)
                    else -> MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    width = if (cell.isToday) 1.5.dp else 0.7.dp,
                    color = if (cell.isToday) IslamicGoldPrimary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                val fg = if (cell.isToday) Color.White else MaterialTheme.colorScheme.onSurface
                val accentFg = if (cell.isToday) Color(0xFFFDE68A) else IslamicGreenPrimary
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1.1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${cell.hijriDay}", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = accentFg)
                        Text("${cell.gregorianDate.dayOfMonth}/${cell.gregorianDate.monthValue}", fontSize = 9.sp, color = fg.copy(alpha = 0.7f))
                    }
                    Text(imsak12, modifier = Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = fg, textAlign = TextAlign.Center, maxLines = 1)
                    Text(fajr12, modifier = Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentFg, textAlign = TextAlign.Center, maxLines = 1)
                    Text(dhuhr12, modifier = Modifier.weight(1f), fontSize = 11.sp, color = fg, textAlign = TextAlign.Center, maxLines = 1)
                    Text(asr12, modifier = Modifier.weight(1f), fontSize = 11.sp, color = fg, textAlign = TextAlign.Center, maxLines = 1)
                    Text(maghrib12, modifier = Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentFg, textAlign = TextAlign.Center, maxLines = 1)
                    Text(isha12, modifier = Modifier.weight(1f), fontSize = 11.sp, color = fg, textAlign = TextAlign.Center, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun HijriDateConverterTab(
    today: LocalDate,
    offsetDays: Int
) {
    val todayHijri = remember(today, offsetDays) {
        HijriSeasonsCalendar.convertGregorianToHijri(today, offsetDays)
    }
    var isGregToHijri by rememberSaveable { mutableStateOf(true) }
    var gYear by rememberSaveable { mutableStateOf(today.year.toString()) }
    var gMonth by rememberSaveable { mutableStateOf(today.monthValue.toString()) }
    var gDay by rememberSaveable { mutableStateOf(today.dayOfMonth.toString()) }

    var hYear by rememberSaveable { mutableStateOf(todayHijri.year.toString()) }
    var hMonth by rememberSaveable { mutableIntStateOf(todayHijri.month) }
    var hDay by rememberSaveable { mutableStateOf(todayHijri.day.toString()) }

    val fullGregFmt = remember { DateTimeFormatter.ofPattern("EEEE، d MMMM yyyy", Locale.forLanguageTag("ar")) }
    val weekdayFmt = remember { DateTimeFormatter.ofPattern("EEEE", Locale.forLanguageTag("ar")) }

    val conversionResult = remember(isGregToHijri, gYear, gMonth, gDay, hYear, hMonth, hDay, offsetDays) {
        if (isGregToHijri) {
            val y = gYear.toIntOrNull()
            val m = gMonth.toIntOrNull()
            val d = gDay.toIntOrNull()
            if (y != null && m != null && d != null && y in 1900..2100 && m in 1..12 && d in 1..31) {
                runCatching {
                    val g = LocalDate.of(y, m, d)
                    val h = HijriSeasonsCalendar.convertGregorianToHijri(g, offsetDays)
                    Triple(
                        "${g.format(weekdayFmt)} • ${h.formatted}",
                        "الموافق: ${g.format(fullGregFmt)}",
                        HijriSeasonsCalendar.dayOccasionLabel(h.month, h.day)
                    )
                }.getOrNull()
            } else null
        } else {
            val y = hYear.toIntOrNull()
            val d = hDay.toIntOrNull()
            if (y != null && d != null && y in 1318..1500 && d in 1..30) {
                val g = HijriSeasonsCalendar.convertHijriToGregorian(y, hMonth, d, offsetDays)
                if (g != null) {
                    Triple(
                        g.format(fullGregFmt),
                        "الهجري: $d ${HijriSeasonsCalendar.monthNameArabic(hMonth)} $y هـ",
                        HijriSeasonsCalendar.dayOccasionLabel(hMonth, d)
                    )
                } else null
            } else null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = isGregToHijri,
                    onClick = { isGregToHijri = true },
                    label = { Text("ميلادي ← هجري", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                    modifier = Modifier.weight(1f).testTag("converter_g2h_chip")
                )
                FilterChip(
                    selected = !isGregToHijri,
                    onClick = { isGregToHijri = false },
                    label = { Text("هجري ← ميلادي", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                    modifier = Modifier.weight(1f).testTag("converter_h2g_chip")
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isGregToHijri) "أدخل التاريخ الميلادي:" else "أدخل التاريخ الهجري:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = IslamicGreenPrimary
                    )
                    if (isGregToHijri) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ConverterNumField("اليوم (1-31)", gDay, { gDay = it }, Modifier.weight(1f).testTag("conv_g_day"))
                            ConverterNumField("الشهر (1-12)", gMonth, { gMonth = it }, Modifier.weight(1f).testTag("conv_g_month"))
                            ConverterNumField("السنة", gYear, { gYear = it }, Modifier.weight(1.3f).testTag("conv_g_year"))
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ConverterNumField("اليوم (1-30)", hDay, { hDay = it }, Modifier.weight(1f).testTag("conv_h_day"))
                            ConverterNumField("السنة الهجرية", hYear, { hYear = it }, Modifier.weight(1.4f).testTag("conv_h_year"))
                        }
                        Text("اختر الشهر الهجري:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(12) { idx ->
                                val mNum = idx + 1
                                FilterChip(
                                    selected = hMonth == mNum,
                                    onClick = { hMonth = mNum },
                                    label = { Text("$mNum - ${HijriSeasonsCalendar.monthNameArabic(mNum)}", fontSize = 11.5.sp) }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (conversionResult != null) IslamicGreenPrimary else MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth().testTag("converter_result_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (conversionResult != null) {
                        Text("النتيجة الموافقة", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                        Text(
                            text = conversionResult.first,
                            fontFamily = AmiriFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = Color(0xFFFDE68A),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = conversionResult.second,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center
                        )
                        conversionResult.third?.let { occ ->
                            Surface(color = Color.White.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                                Text(
                                    text = "✨ $occ",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "أدخل تاريخاً صحيحاً (ميلادي بين 1900–2100 أو هجري بين 1318–1500) لعرض التحويل الفوري.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConverterNumField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { txt -> if (txt.length <= 4 && txt.all { it.isDigit() }) onValueChange(txt) },
        label = { Text(label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    )
}

@Composable
private fun HijriSeasonsOverviewTab(offsetDays: Int) {
    val hijriSummary = remember(offsetDays) { HijriSeasonsCalendar.resolveSummary(offsetDays = offsetDays) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (hijriSummary.upcomingWhiteDays.isNotEmpty()) {
            item {
                Text(
                    text = "الأيام البيض القادمة (13 • 14 • 15)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = IslamicGreenPrimary
                )
            }
            items(hijriSummary.upcomingWhiteDays, key = { it.hijriLabel }) { item ->
                HijriSeasonCard(item = item, accent = IslamicGoldPrimary)
            }
        }
        item {
            Text(
                text = "مواسم الطاعات الكبرى القادمة",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = IslamicGreenPrimary
            )
        }
        items(hijriSummary.upcomingMajorSeasons, key = { it.title }) { item ->
            HijriSeasonCard(item = item, accent = IslamicGreenPrimary)
        }
    }
}

@Composable
private fun HijriSeasonCard(item: SacredSeasonItem, accent: Color) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isToday) IslamicGoldLight else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, if (item.isToday) IslamicGoldPrimary else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.title, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = MaterialTheme.colorScheme.onSurface)
                Text("${item.hijriLabel}  •  ${item.gregorianLabel}", fontSize = 11.5.sp, color = accent, fontWeight = FontWeight.SemiBold)
                Text(item.virtueNote, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (item.isToday) IslamicGreenPrimary else IslamicGreenLight
            ) {
                Text(
                    text = if (item.isToday) "اليوم!" else "بعد ${item.daysRemaining} يوم",
                    color = if (item.isToday) Color.White else IslamicGreenPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}
