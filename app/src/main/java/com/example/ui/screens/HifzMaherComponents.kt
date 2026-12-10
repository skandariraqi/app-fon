package com.example.ui.screens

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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.QuranData
import com.example.data.Surah
import com.example.service.MemorizeStatus
import com.example.service.UserSettings
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

/**
 * Maher-inspired Triple Daily Plan Card:
 * 1) New Memorization (الحفظ الجديد)
 * 2) Near Linking Review (الربط القريب)
 * 3) Far Revision (المراجعة البعيدة)
 */
@Composable
fun MaherTripleDailyPlanCard(
    settings: UserSettings,
    dueTodayCount: Int,
    onUpdatePlan: (newPages: Int, nearPages: Int, farPages: Int) -> Unit,
    onTogglePillarDone: (String) -> Unit = {}
) {
    var editing by remember { mutableStateOf(false) }
    var draftNew by remember(settings.hifzDailyNewPagesTarget) { mutableIntStateOf(settings.hifzDailyNewPagesTarget) }
    var draftNear by remember(settings.hifzNearReviewPages) { mutableIntStateOf(settings.hifzNearReviewPages) }
    var draftFar by remember(settings.hifzFarReviewPages) { mutableIntStateOf(settings.hifzFarReviewPages) }

    val isDarkSurface = MaterialTheme.colorScheme.surface.red < 0.35f
    val estMinutes = (settings.hifzDailyNewPagesTarget * 15) +
        (settings.hifzNearReviewPages * 3) +
        (settings.hifzFarReviewPages * 2)
    val doneSet = settings.hifzDailyPlanDone

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.45f)),
        modifier = Modifier.testTag("maher_triple_plan_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "خطة ماهر الثلاثية اليومية (${toArabicDigits(doneSet.size)}/٣)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = if (isDarkSurface) Color(0xFF34D399) else IslamicGreenPrimary
                    )
                    Text(
                        text = "اضغط على كل ركن لتسجيل إنجازه اليوم • ~$estMinutes دقيقة/يوم",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = { editing = !editing },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("maher_plan_edit_btn")
                ) {
                    Icon(
                        imageVector = if (editing) Icons.Filled.Close else Icons.Filled.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (editing) "إغلاق" else "تخصيص", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlanPillarBox(
                    title = "حفظ جديد",
                    value = "${toArabicDigits(settings.hifzDailyNewPagesTarget)} وجه",
                    subtitle = if ("new" in doneSet) "أُنجز اليوم ✓" else "تثبيت بالتلقين",
                    accent = if (isDarkSurface) Color(0xFF34D399) else IslamicGreenPrimary,
                    bg = if (isDarkSurface) Color(0xFF102A20) else IslamicGreenLight.copy(alpha = 0.65f),
                    isDarkSurface = isDarkSurface,
                    isDone = "new" in doneSet,
                    onClick = { onTogglePillarDone("new") },
                    modifier = Modifier.weight(1f).testTag("maher_pillar_new")
                )
                PlanPillarBox(
                    title = "ربط قريب",
                    value = "${toArabicDigits(settings.hifzNearReviewPages)} أوجه",
                    subtitle = if ("near" in doneSet) "أُنجز اليوم ✓" else "آخر محفوظك",
                    accent = if (isDarkSurface) Color(0xFFFBBF24) else IslamicGoldDark,
                    bg = if (isDarkSurface) Color(0xFF2B210E) else IslamicGoldLight.copy(alpha = 0.7f),
                    isDarkSurface = isDarkSurface,
                    isDone = "near" in doneSet,
                    onClick = { onTogglePillarDone("near") },
                    modifier = Modifier.weight(1f).testTag("maher_pillar_near")
                )
                PlanPillarBox(
                    title = "مراجعة بعيدة",
                    value = "${toArabicDigits(settings.hifzFarReviewPages)} أوجه",
                    subtitle = when {
                        "far" in doneSet -> "أُنجز اليوم ✓"
                        dueTodayCount > 0 -> "$dueTodayCount سورة اليوم"
                        else -> "حفظ قديم"
                    },
                    accent = if (isDarkSurface) Color(0xFF38BDF8) else Color(0xFF0284C7),
                    bg = if (isDarkSurface) Color(0xFF0F2537) else Color(0xFFE0F2FE),
                    isDarkSurface = isDarkSurface,
                    isDone = "far" in doneSet,
                    onClick = { onTogglePillarDone("far") },
                    modifier = Modifier.weight(1f).testTag("maher_pillar_far")
                )
            }

            if (editing) {
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlanStepperRow(
                        label = "أوجه الحفظ الجديد يومياً (1–5)",
                        value = draftNew,
                        onDec = { if (draftNew > 1) draftNew-- },
                        onInc = { if (draftNew < 5) draftNew++ }
                    )
                    PlanStepperRow(
                        label = "أوجه الربط القريب يومياً (1–20)",
                        value = draftNear,
                        onDec = { if (draftNear > 1) draftNear-- },
                        onInc = { if (draftNear < 20) draftNear++ }
                    )
                    PlanStepperRow(
                        label = "أوجه المراجعة البعيدة يومياً (2–40)",
                        value = draftFar,
                        onDec = { if (draftFar > 2) draftFar-- },
                        onInc = { if (draftFar < 40) draftFar++ }
                    )
                    Button(
                        onClick = {
                            onUpdatePlan(draftNew, draftNear, draftFar)
                            editing = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("maher_plan_save_btn")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("حفظ الخطة اليومية", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanPillarBox(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    bg: Color,
    isDarkSurface: Boolean,
    isDone: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(if (isDone) 1.6.dp else 1.dp, if (isDone) accent else accent.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (isDone) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = "منجز",
                        tint = accent,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
            }
            Text(
                value,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDarkSurface) Color(0xFFF3F4F6) else Color(0xFF1F2937),
                maxLines = 1
            )
            Text(
                subtitle,
                fontSize = 10.sp,
                color = if (isDone) accent else if (isDarkSurface) Color(0xFFD1D5DB) else Color(0xFF4B5563),
                fontWeight = if (isDone) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PlanStepperRow(
    label: String,
    value: Int,
    onDec: () -> Unit,
    onInc: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledTonalIconButton(onClick = onDec, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Remove, contentDescription = "إنقاص", modifier = Modifier.size(18.dp))
            }
            Text(
                text = toArabicDigits(value),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = IslamicGreenPrimary,
                modifier = Modifier.widthIn(min = 24.dp),
                textAlign = TextAlign.Center
            )
            FilledTonalIconButton(onClick = onInc, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Add, contentDescription = "زيادة", modifier = Modifier.size(18.dp))
            }
        }
    }
}

/**
 * Weekly Quran Reading & Hifz Consistency Chart (Pages & Minutes over last 7 days).
 */
@Composable
fun WeeklyQuranStatsCard(
    pagesHistory: List<Pair<String, Int>>,
    minutesHistory: List<Pair<String, Int>>,
    totalReadPages: Int
) {
    var showMinutes by remember { mutableStateOf(false) }
    val activeData = if (showMinutes) minutesHistory else pagesHistory
    val weeklyTotal = remember(activeData) { activeData.sumOf { it.second } }
    val maxVal = remember(activeData) { (activeData.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1) }
    val khatmahPct = ((totalReadPages.toFloat() / 604f) * 100f).toInt().coerceIn(0, 100)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.testTag("weekly_quran_stats_card")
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
                    Text("إحصائيات التلاوة الأسبوعية", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                    Text(
                        text = if (showMinutes) {
                            "مجموع الأسبوع: ${toArabicDigits(weeklyTotal)} دقيقة • الختمة $khatmahPct%"
                        } else {
                            "مجموع الأسبوع: ${toArabicDigits(weeklyTotal)} صفحة • $totalReadPages/604"
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = !showMinutes,
                        onClick = { showMinutes = false },
                        label = { Text("الصفحات", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = showMinutes,
                        onClick = { showMinutes = true },
                        label = { Text("الدقائق", fontSize = 11.sp) }
                    )
                }
            }

            if (activeData.isEmpty()) {
                Text(
                    text = "ابدأ بقراءة المصحف أو جلسات التحفيظ ليظهر منحنى التزامك الأسبوعي هنا.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(106.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom
                ) {
                    activeData.forEach { (dayLabel, value) ->
                        val ratio = (value.toFloat() / maxVal.toFloat()).coerceIn(0.08f, 1f)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (value > 0) toArabicDigits(value) else "٠",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (value > 0) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height((62f * ratio).dp)
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                    .background(
                                        if (value > 0) {
                                            Brush.verticalGradient(
                                                listOf(
                                                    if (showMinutes) IslamicGoldPrimary else IslamicGreenPrimary,
                                                    if (showMinutes) IslamicGoldDark else Color(0xFF0A4027)
                                                )
                                            )
                                        } else {
                                            Brush.verticalGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.surfaceVariant,
                                                    MaterialTheme.colorScheme.surfaceVariant
                                                )
                                            )
                                        }
                                    )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = dayLabel,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class HeatmapFilter(val label: String) {
    ALL("الكل (١١٤)"),
    MEMORIZED("متقن"),
    MEMORIZING("قيد الحفظ"),
    NEEDS_REVIEW("مراجعة"),
    WITH_MISTAKES("بها أخطاء")
}

/**
 * 114-Surah Mastery Heatmap Tab inspired by Maher:
 * Shows every Surah color-coded by mastery state + mistake-marker dot count.
 */
@Composable
fun SurahMasteryHeatmapTab(
    memoMap: Map<Int, MemorizeStatus>,
    mistakeMarks: Map<String, String>,
    onSelectSurahForSession: (Surah) -> Unit,
    onUpdateStatus: (surahId: Int, status: MemorizeStatus) -> Unit
) {
    var activeFilter by remember { mutableStateOf(HeatmapFilter.ALL) }
    var inspectingSurah by remember { mutableStateOf<Surah?>(null) }

    val mistakeCountBySurah = remember(mistakeMarks) {
        val counts = mutableMapOf<Int, Int>()
        mistakeMarks.keys.forEach { key ->
            val surahId = key.substringBefore(":").toIntOrNull() ?: return@forEach
            counts[surahId] = (counts[surahId] ?: 0) + 1
        }
        counts
    }

    val memorizedCount = remember(memoMap) { memoMap.values.count { it == MemorizeStatus.MEMORIZED } }
    val memorizingCount = remember(memoMap) { memoMap.values.count { it == MemorizeStatus.MEMORIZING } }
    val reviewCount = remember(memoMap) { memoMap.values.count { it == MemorizeStatus.NEEDS_REVIEW } }

    val filteredSurahs = remember(activeFilter, memoMap, mistakeCountBySurah) {
        QuranData.surahs.filter { surah ->
            val st = memoMap[surah.id] ?: MemorizeStatus.NOT_STARTED
            when (activeFilter) {
                HeatmapFilter.ALL -> true
                HeatmapFilter.MEMORIZED -> st == MemorizeStatus.MEMORIZED
                HeatmapFilter.MEMORIZING -> st == MemorizeStatus.MEMORIZING
                HeatmapFilter.NEEDS_REVIEW -> st == MemorizeStatus.NEEDS_REVIEW
                HeatmapFilter.WITH_MISTAKES -> (mistakeCountBySurah[surah.id] ?: 0) > 0
            }
        }
    }
    val chunkedRows = remember(filteredSurahs) { filteredSurahs.chunked(3) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("hifz_mastery_heatmap_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Summary Hero Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("خريطة إتقان سور القرآن (١١٤)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                                Text(
                                    "اضغط على أي سورة لتحديث حالتها أو بدء جلسة التلقين",
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 11.sp
                                )
                            }
                            Surface(shape = RoundedCornerShape(10.dp), color = Color.White.copy(alpha = 0.16f)) {
                                Text(
                                    "${toArabicDigits(memorizedCount)}/١١٤",
                                    color = Color(0xFFFDE68A),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeatmapLegendPill("متقن: ${toArabicDigits(memorizedCount)}", Color(0xFF22C55E), Modifier.weight(1f))
                            HeatmapLegendPill("قيد الحفظ: ${toArabicDigits(memorizingCount)}", Color(0xFFF59E0B), Modifier.weight(1f))
                            HeatmapLegendPill("مراجعة: ${toArabicDigits(reviewCount)}", Color(0xFFEF4444), Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(HeatmapFilter.entries) { f ->
                    FilterChip(
                        selected = activeFilter == f,
                        onClick = { activeFilter = f },
                        label = { Text(f.label, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("heatmap_filter_${f.name.lowercase()}")
                    )
                }
            }
        }

        if (chunkedRows.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "لا توجد سور مطابقة لهذا التصفية حالياً.",
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
        } else {
            items(chunkedRows, key = { row -> row.joinToString("_") { it.id.toString() } }) { rowSurahs ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowSurahs.forEach { surah ->
                        val status = memoMap[surah.id] ?: MemorizeStatus.NOT_STARTED
                        val mistakes = mistakeCountBySurah[surah.id] ?: 0
                        SurahHeatmapCell(
                            surah = surah,
                            status = status,
                            mistakeCount = mistakes,
                            onClick = { inspectingSurah = surah },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(3 - rowSurahs.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    inspectingSurah?.let { surah ->
        val currentStatus = memoMap[surah.id] ?: MemorizeStatus.NOT_STARTED
        val surahMistakes = mistakeCountBySurah[surah.id] ?: 0
        AlertDialog(
            onDismissRequest = { inspectingSurah = null },
            title = {
                Text("سورة ${surah.nameArabic} (${toArabicDigits(surah.id)})", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${surah.revelationType} • ${toArabicDigits(surah.ayahCount)} آية" +
                            if (surahMistakes > 0) " • ${toArabicDigits(surahMistakes)} علامة خطأ مسجّلة" else "",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("تحديث حالة الإتقان:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    MemorizeStatus.entries.forEach { st ->
                        val selected = currentStatus == st
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) IslamicGreenLight else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(
                                1.dp,
                                if (selected) IslamicGreenPrimary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateStatus(surah.id, st)
                                    inspectingSurah = null
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(st.label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp)
                                if (selected) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = IslamicGreenPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        inspectingSurah = null
                        onSelectSurahForSession(surah)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("بدء التلقين")
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectingSurah = null }) { Text("إغلاق") }
            }
        )
    }
}

@Composable
private fun HeatmapLegendPill(text: String, dotColor: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(text, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun SurahHeatmapCell(
    surah: Surah,
    status: MemorizeStatus,
    mistakeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDarkSurface = MaterialTheme.colorScheme.surface.red < 0.35f
    val (bgColor, borderColor, badgeColor) = when (status) {
        MemorizeStatus.MEMORIZED -> if (isDarkSurface) {
            Triple(Color(0xFF0E2920), Color(0xFF22C55E), Color(0xFF4ADE80))
        } else {
            Triple(Color(0xFFDCFCE7), Color(0xFF16A34A), Color(0xFF15803D))
        }
        MemorizeStatus.MEMORIZING -> if (isDarkSurface) {
            Triple(Color(0xFF2B210E), Color(0xFFF59E0B), Color(0xFFFBBF24))
        } else {
            Triple(Color(0xFFFEF3C7), Color(0xFFD97706), Color(0xFFB45309))
        }
        MemorizeStatus.NEEDS_REVIEW -> if (isDarkSurface) {
            Triple(Color(0xFF331416), Color(0xFFEF4444), Color(0xFFF87171))
        } else {
            Triple(Color(0xFFFEE2E2), Color(0xFFDC2626), Color(0xFFB91C1C))
        }
        MemorizeStatus.NOT_STARTED -> Triple(
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.outlineVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    val titleColor = when {
        status == MemorizeStatus.NOT_STARTED -> MaterialTheme.colorScheme.onSurface
        isDarkSurface -> Color(0xFFF9FAFB)
        else -> Color(0xFF111827)
    }
    val subColor = when {
        status == MemorizeStatus.NOT_STARTED -> MaterialTheme.colorScheme.onSurfaceVariant
        isDarkSurface -> Color(0xFFD1D5DB)
        else -> Color(0xFF374151)
    }

    Surface(
        modifier = modifier
            .heightIn(min = 66.dp)
            .clickable(onClick = onClick)
            .testTag("heatmap_surah_${surah.id}"),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = toArabicDigits(surah.id),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = badgeColor
                )
                if (mistakeCount > 0) {
                    Surface(shape = CircleShape, color = Color(0xFFDC2626)) {
                        Text(
                            text = toArabicDigits(mistakeCount),
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = surah.nameArabic,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${toArabicDigits(surah.ayahCount)} آية",
                fontSize = 9.5.sp,
                color = subColor
            )
        }
    }
}
