package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.QuranData
import com.example.data.Surah
import com.example.service.MemorizeStatus
import com.example.service.QuranAudioController
import com.example.service.UserPreferencesRepository
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

enum class HifzMaskMode(val label: String) {
    SHOW_ALL("إظهار الكل"),
    PARTIAL_HIDE("إخفاء جزئي"),
    FULL_TEST("اختبار الحفظ")
}

object HifzTextMasker {
    /**
     * Progressively hides Arabic words for active-recall memorization testing.
     * - SHOW_ALL: returns full text
     * - PARTIAL_HIDE: keeps first word & every 3rd word visible, masks the rest with "••••"
     * - FULL_TEST: keeps only the opening word as a cue and masks the remaining words
     */
    fun maskAyahText(text: String, mode: HifzMaskMode): String {
        if (mode == HifzMaskMode.SHOW_ALL) return text
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size <= 1) return if (mode == HifzMaskMode.FULL_TEST) "••••••••" else text
        return when (mode) {
            HifzMaskMode.SHOW_ALL -> text
            HifzMaskMode.PARTIAL_HIDE -> words.mapIndexed { idx, word ->
                if (idx == 0 || idx % 3 == 0) word else "••••"
            }.joinToString(" ")
            HifzMaskMode.FULL_TEST -> "${words.first()}  ••••••  (اضغط للكشف)"
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HifzStudioScreen(
    userPrefs: UserPreferencesRepository,
    initialSurahId: Int = 78, // Surah An-Naba default for Juz Amma Hifz
    onOpenSurahInMushaf: (Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val settings by userPrefs.settings.collectAsState()
    val memoMap by userPrefs.memorizeMap.collectAsState()
    val audioController = remember { QuranAudioController.getInstance() }
    val audioState by audioController.state.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Hifz Session, 1 = Spaced Review Queue
    var selectedSurah by remember(initialSurahId) {
        mutableStateOf(QuranData.surahs.find { it.id == initialSurahId } ?: QuranData.surahs.first())
    }
    var showSurahPicker by remember { mutableStateOf(false) }

    val surahAyat = remember(selectedSurah.id) { QuranData.getAyatForSurah(selectedSurah.id) }
    val maxAyah = surahAyat.size.coerceAtLeast(1)

    var rangeStart by remember(selectedSurah.id) { mutableIntStateOf(1) }
    var rangeEnd by remember(selectedSurah.id) { mutableIntStateOf(minOf(5, maxAyah)) }
    var repeatTarget by remember { mutableIntStateOf(3) }
    var maskMode by remember { mutableStateOf(HifzMaskMode.SHOW_ALL) }
    var revealedAyahNumbers by remember(selectedSurah.id, maskMode) { mutableStateOf(setOf<Int>()) }

    val visibleAyat = remember(surahAyat, rangeStart, rangeEnd) {
        surahAyat.filter { it.number in rangeStart..rangeEnd }
    }

    val todayEpochDay = remember { System.currentTimeMillis() / 86_400_000L }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("استوديو التحفيظ والمراجعة الذكية", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(
                            "إخفاء تدريجي للآيات • تكرار مقطعي • مراجعة متباعدة",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("hifz_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onOpenSurahInMushaf(selectedSurah.id) },
                        modifier = Modifier.testTag("hifz_open_mushaf_btn")
                    ) {
                        Icon(Icons.Filled.MenuBook, contentDescription = "فتح في المصحف", tint = IslamicGreenPrimary)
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
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("جلسة التحفيظ والتكرار", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                    modifier = Modifier.testTag("hifz_tab_session")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("جدول المراجعة الذكية", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                    modifier = Modifier.testTag("hifz_tab_review")
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Surah & Range Control Card
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showSurahPicker = true },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = CircleShape,
                                            color = IslamicGreenLight,
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("${selectedSurah.id}", color = IslamicGreenPrimary, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text("سورة ${selectedSurah.nameArabic}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                            Text(
                                                "${selectedSurah.revelationType} • $maxAyah آية • اضغط لتغيير السورة",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Icon(Icons.Filled.ExpandMore, contentDescription = "اختيار سورة", tint = IslamicGreenPrimary)
                                }

                                HorizontalDivider()

                                // Ayah range selector
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AyahStepperChip(
                                        label = "من الآية",
                                        value = rangeStart,
                                        onDec = { if (rangeStart > 1) rangeStart-- },
                                        onInc = {
                                            if (rangeStart < maxAyah) {
                                                rangeStart++
                                                if (rangeEnd < rangeStart) rangeEnd = rangeStart
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    AyahStepperChip(
                                        label = "إلى الآية",
                                        value = rangeEnd,
                                        onDec = { if (rangeEnd > rangeStart) rangeEnd-- },
                                        onInc = { if (rangeEnd < maxAyah) rangeEnd++ },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                // Repeat selector + Play Loop Button
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf(3 to "3×", 5 to "5×", 7 to "7×", 99 to "∞").forEach { (count, lbl) ->
                                        FilterChip(
                                            selected = repeatTarget == count,
                                            onClick = { repeatTarget = count },
                                            label = { Text(lbl, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                        )
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    val isThisLoopActive = audioState.isPlaying &&
                                        audioState.currentSurah?.id == selectedSurah.id &&
                                        audioState.loopStartAyah > 0
                                    Button(
                                        onClick = {
                                            if (isThisLoopActive) {
                                                audioController.stop()
                                            } else {
                                                audioController.playAyahRangeLoop(
                                                    surah = selectedSurah,
                                                    startAyah = rangeStart,
                                                    endAyah = rangeEnd,
                                                    repeatTarget = repeatTarget
                                                )
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isThisLoopActive) Color(0xFFDC2626) else IslamicGreenPrimary
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("hifz_play_loop_btn")
                                    ) {
                                        Icon(
                                            if (isThisLoopActive) Icons.Filled.Stop else Icons.Filled.Repeat,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            if (isThisLoopActive) "إيقاف (${audioState.loopCurrentPass})" else "تكرار المقطع",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Progressive Masking Mode Chips
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HifzMaskMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = maskMode == mode,
                                    onClick = { maskMode = mode },
                                    label = { Text(mode.label, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("hifz_mask_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // Ayat cards with tap-to-reveal active recall
                    items(visibleAyat, key = { "${selectedSurah.id}_${it.number}" }) { ayah ->
                        val isRevealed = ayah.number in revealedAyahNumbers
                        val isCurrentlyRecited = audioState.isPlaying &&
                            audioState.currentSurah?.id == selectedSurah.id &&
                            audioState.activeAyahNumber == ayah.number
                        val displayedText = if (isRevealed) ayah.text else HifzTextMasker.maskAyahText(ayah.text, maskMode)

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    revealedAyahNumbers = if (isRevealed) {
                                        revealedAyahNumbers - ayah.number
                                    } else {
                                        revealedAyahNumbers + ayah.number
                                    }
                                },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = when {
                                    isCurrentlyRecited -> IslamicGoldLight
                                    maskMode != HifzMaskMode.SHOW_ALL && !isRevealed -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    else -> MaterialTheme.colorScheme.surface
                                }
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isCurrentlyRecited) IslamicGoldPrimary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = IslamicGreenLight
                                    ) {
                                        Text(
                                            text = "الآية ${ayah.number}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGreenPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (maskMode != HifzMaskMode.SHOW_ALL) {
                                        Text(
                                            text = if (isRevealed) "مكشوفة • اضغط للإخفاء" else "اضغط للتحقق من حفظك",
                                            fontSize = 10.5.sp,
                                            color = IslamicGoldDark
                                        )
                                    }
                                }
                                Text(
                                    text = "$displayedText ﴿${ayah.number}﴾",
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 22.sp,
                                    lineHeight = 36.sp,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Spaced Repetition Self-Assessment Card
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = IslamicGreenLight.copy(alpha = 0.5f)),
                            border = BorderStroke(1.dp, IslamicGreenPrimary.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "تقييم جلسة الحفظ (المراجعة المتباعدة):",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = IslamicGreenPrimary
                                )
                                Text(
                                    text = "سجّل مستوى إتقانك لجدولة المراجعة القادمة تلقائياً بأفضل توقيت لتثبيت المحفوظ.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            userPrefs.recordHifzReview(selectedSurah.id, 1)
                                            Toast.makeText(context, "سنجدول مراجعة سورة ${selectedSurah.nameArabic} غداً للتثبيت", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f).testTag("hifz_rate_1")
                                    ) {
                                        Text("تثبيت (غداً)", fontSize = 11.5.sp, maxLines = 1)
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            userPrefs.recordHifzReview(selectedSurah.id, 2)
                                            Toast.makeText(context, "أحسنت! تمت جدولة مراجعة سورة ${selectedSurah.nameArabic} ✨", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f).testTag("hifz_rate_2")
                                    ) {
                                        Text("جيد (3+ أيام)", fontSize = 11.5.sp, maxLines = 1)
                                    }
                                    Button(
                                        onClick = {
                                            userPrefs.recordHifzReview(selectedSurah.id, 3)
                                            Toast.makeText(context, "ما شاء الله! إتقان رائع لسورة ${selectedSurah.nameArabic} 🌟", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                        modifier = Modifier.weight(1f).testTag("hifz_rate_3")
                                    ) {
                                        Text("متقن (5+ أيام)", fontSize = 11.5.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Spaced Repetition Review Schedule Tab
                val reviewedRecords = settings.hifzReviewRecords
                val activeSurahs = remember(memoMap, reviewedRecords) {
                    QuranData.surahs.filter { s ->
                        val st = memoMap[s.id]
                        st == MemorizeStatus.MEMORIZED || st == MemorizeStatus.MEMORIZING ||
                            st == MemorizeStatus.NEEDS_REVIEW || s.id in reviewedRecords
                    }
                }
                val dueToday = activeSurahs.filter { s ->
                    val rec = reviewedRecords[s.id]
                    rec == null || rec.nextDueEpochDay <= todayEpochDay
                }
                val upcoming = activeSurahs.filter { s ->
                    val rec = reviewedRecords[s.id]
                    rec != null && rec.nextDueEpochDay > todayEpochDay
                }.sortedBy { reviewedRecords[it.id]?.nextDueEpochDay ?: Long.MAX_VALUE }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Brush.horizontalGradient(listOf(IslamicGreenPrimary, Color(0xFF0A3823))))
                                    .padding(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("خطة المراجعة المتباعدة", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                        Text(
                                            "تُذكّرك بالسور المستحقة للمراجعة قبل أن تضعف في الذاكرة",
                                            color = Color.White.copy(alpha = 0.82f),
                                            fontSize = 12.sp
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(12.dp), color = IslamicGoldPrimary.copy(alpha = 0.25f)) {
                                        Text(
                                            "${dueToday.size} اليوم",
                                            color = Color(0xFFFDE68A),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "مستحق للمراجعة اليوم (${dueToday.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = IslamicGoldDark
                        )
                    }

                    items(dueToday, key = { "due_${it.id}" }) { surah ->
                        val rec = reviewedRecords[surah.id]
                        HifzReviewRowCard(
                            surah = surah,
                            badgeText = if (rec == null) "مراجعة أولى" else "مستحق اليوم • ${rec.reviewCount} مراجعات",
                            isDue = true,
                            onStartSession = {
                                selectedSurah = surah
                                maskMode = HifzMaskMode.PARTIAL_HIDE
                                selectedTab = 0
                            }
                        )
                    }

                    if (upcoming.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "مجدولة للأيام القادمة (${upcoming.size})",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = IslamicGreenPrimary
                            )
                        }
                        items(upcoming, key = { "up_${it.id}" }) { surah ->
                            val rec = reviewedRecords[surah.id]!!
                            val daysLeft = (rec.nextDueEpochDay - todayEpochDay).coerceAtLeast(1)
                            HifzReviewRowCard(
                                surah = surah,
                                badgeText = "بعد $daysLeft يوم • آخر مراجعة ${rec.lastReviewedDate}",
                                isDue = false,
                                onStartSession = {
                                    selectedSurah = surah
                                    maskMode = HifzMaskMode.FULL_TEST
                                    selectedTab = 0
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSurahPicker) {
        var query by remember { mutableStateOf("") }
        val filtered = remember(query) {
            if (query.isBlank()) QuranData.surahs
            else QuranData.surahs.filter { it.nameArabic.contains(query.trim()) || it.id.toString() == query.trim() }
        }
        AlertDialog(
            onDismissRequest = { showSurahPicker = false },
            title = { Text("اختر سورة للتحفيظ", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("ابحث باسم السورة...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(filtered, key = { it.id }) { surah ->
                            ListItem(
                                headlineContent = { Text("${surah.id}. سورة ${surah.nameArabic}", fontWeight = FontWeight.Bold) },
                                supportingContent = { Text("${surah.ayahCount} آية • ${surah.revelationType}", fontSize = 11.sp) },
                                modifier = Modifier.clickable {
                                    selectedSurah = surah
                                    showSurahPicker = false
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSurahPicker = false }) { Text("إغلاق") }
            }
        )
    }
}

@Composable
private fun AyahStepperChip(
    label: String,
    value: Int,
    onDec: () -> Unit,
    onInc: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onDec, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Remove, contentDescription = "إنقاص", modifier = Modifier.size(16.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("$value", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = IslamicGreenPrimary)
            }
            IconButton(onClick = onInc, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Add, contentDescription = "زيادة", modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun HifzReviewRowCard(
    surah: Surah,
    badgeText: String,
    isDue: Boolean,
    onStartSession: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDue) IslamicGoldLight.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, if (isDue) IslamicGoldPrimary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onStartSession)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (isDue) IslamicGoldPrimary else IslamicGreenLight,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        "${surah.id}",
                        color = if (isDue) Color.White else IslamicGreenPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("سورة ${surah.nameArabic}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(badgeText, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(
                onClick = onStartSession,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("مراجعة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
