package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Ayah
import com.example.data.MutashabihatEngine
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
        val words = QuranData.splitAyahWords(text)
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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

    val isFullQuranLoaded by QuranData.fullQuranLoaded.collectAsState()
    LaunchedEffect(Unit) {
        QuranData.ensureFullQuranLoaded(context.applicationContext)
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Hifz & Talqeen, 1 = Maher Plan & Review, 2 = 114-Surah Heatmap
    var selectedSurah by remember(initialSurahId) {
        mutableStateOf(QuranData.surahs.find { it.id == initialSurahId } ?: QuranData.surahs.first())
    }
    var showSurahPicker by remember { mutableStateOf(false) }

    val surahAyat = remember(selectedSurah.id, isFullQuranLoaded) { QuranData.getAyatForSurah(selectedSurah.id) }
    val maxAyah = surahAyat.size.coerceAtLeast(1)

    var rangeStart by remember(selectedSurah.id) { mutableIntStateOf(1) }
    var rangeEnd by remember(selectedSurah.id) { mutableIntStateOf(minOf(5, maxAyah)) }
    LaunchedEffect(maxAyah, selectedSurah.id) {
        if (rangeStart > maxAyah) rangeStart = 1
        if (rangeEnd > maxAyah || (rangeEnd == 1 && maxAyah > 1)) {
            rangeEnd = minOf(5, maxAyah)
        }
    }
    var repeatTarget by remember { mutableIntStateOf(3) }
    var perAyahRepeat by remember { mutableIntStateOf(1) }
    var maskMode by remember { mutableStateOf(HifzMaskMode.SHOW_ALL) }
    var mistakeMarkMode by remember { mutableStateOf(false) }
    var revealedAyahNumbers by remember(selectedSurah.id, maskMode) { mutableStateOf(setOf<Int>()) }
    var mutashabihatTargetAyah by remember { mutableStateOf<Ayah?>(null) }
    var maherVoicePage by remember { mutableStateOf<Int?>(null) }
    var showTajweedCoach by remember { mutableStateOf(false) }

    if (maherVoicePage != null) {
        MaherVoiceRecitationScreen(
            userPrefs = userPrefs,
            initialPage = maherVoicePage ?: selectedSurah.page,
            onBack = { maherVoicePage = null }
        )
        return
    }

    if (showTajweedCoach) {
        TajweedCoachScreen(
            userPrefs = userPrefs,
            onBack = { showTajweedCoach = false }
        )
        return
    }

    BackHandler {
        when {
            mutashabihatTargetAyah != null -> mutashabihatTargetAyah = null
            showSurahPicker -> showSurahPicker = false
            else -> onBack()
        }
    }

    val visibleAyat = remember(surahAyat, rangeStart, rangeEnd) {
        surahAyat.filter { it.number in rangeStart..rangeEnd }
    }

    val surahMistakeCount = remember(settings.hifzMistakeMarks, selectedSurah.id) {
        val prefix = "${selectedSurah.id}:"
        settings.hifzMistakeMarks.keys.count { it.startsWith(prefix) }
    }

    val todayEpochDay = remember { System.currentTimeMillis() / 86_400_000L }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("استوديو التحفيظ (ماهر)", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(
                            "تلقين صامت • تعليم الأخطاء • متشابهات • خريطة الإتقان",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("hifz_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { maherVoicePage = selectedSurah.page },
                        modifier = Modifier.testTag("hifz_open_maher_voice_top_btn")
                    ) {
                        Icon(
                            Icons.Filled.Mic,
                            contentDescription = "التسميع الصوتي المباشر",
                            tint = IslamicGoldPrimary
                        )
                    }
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
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = IslamicGreenPrimary,
                edgePadding = 8.dp
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("التحفيظ والتلقين", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1) },
                    modifier = Modifier.testTag("hifz_tab_session")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("خطة ماهر", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1) },
                    modifier = Modifier.testTag("hifz_tab_review")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("خريطة الإتقان", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1) },
                    modifier = Modifier.testTag("hifz_tab_heatmap")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("اختبار الحفظ", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1) },
                    modifier = Modifier.testTag("hifz_tab_quiz")
                )
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Flagship Maher Live Voice Recitation & Real-Time Error Detection Card
                        item {
                            Card(
                                onClick = { maherVoicePage = selectedSurah.page },
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("hifz_launch_maher_voice_card")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color(0xFF0E4D32), Color(0xFF1A3A4A))
                                            )
                                        )
                                        .padding(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = IslamicGoldPrimary.copy(alpha = 0.22f),
                                                border = BorderStroke(1.2.dp, IslamicGoldPrimary),
                                                modifier = Modifier.size(50.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.Filled.GraphicEq,
                                                        contentDescription = null,
                                                        tint = IslamicGoldLight,
                                                        modifier = Modifier.size(26.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = "التسميع الصوتي المباشر",
                                                        color = Color.White,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 15.5.sp
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = IslamicGoldPrimary
                                                    ) {
                                                        Text(
                                                            text = "مباشر",
                                                            color = Color(0xFF1A1205),
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = "اقرأ من حفظك لتظهر كلمات المصحف تلقائياً مع كشف الأخطاء وتصحيحها بالصوت (صفحة ${toArabicDigits(selectedSurah.page)} — ${selectedSurah.nameArabic})",
                                                    color = Color.White.copy(alpha = 0.88f),
                                                    fontSize = 11.5.sp,
                                                    lineHeight = 17.sp
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.White.copy(alpha = 0.16f),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.Filled.Mic,
                                                    contentDescription = "بدء التسميع الصوتي",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Interactive Tajweed Coach Card (Explain -> Listen -> Recite -> Correct)
                            Card(
                                onClick = { showTajweedCoach = true },
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.2.dp, IslamicGoldPrimary.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("hifz_launch_tajweed_coach_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = IslamicGoldLight,
                                            modifier = Modifier.size(46.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.Filled.RecordVoiceOver,
                                                    contentDescription = null,
                                                    tint = Color(0xFFB45309),
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = "المُعلِّم التفاعلي للتجويد",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = IslamicGreenLight
                                                ) {
                                                    Text(
                                                        text = "١٢ حكماً",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = IslamicGreenPrimary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "يشرح الحكم • يُسمعك صوت القارئ • يستمع لقراءتك ويصحّح أخطاء التجويد ويعيد التلاوة الصحيحة",
                                                fontSize = 11.5.sp,
                                                lineHeight = 17.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        Icons.Filled.ChevronLeft,
                                        contentDescription = "فتح المعلم التفاعلي للتجويد",
                                        tint = IslamicGoldPrimary
                                    )
                                }
                            }
                        }

                        // Live Talqeen Silent Pause Banner
                        if (audioState.isInTalqeenPause) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = IslamicGoldLight,
                                    border = BorderStroke(1.5.dp, IslamicGoldPrimary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("hifz_talqeen_live_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = IslamicGoldDark)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    "دورك الآن — ردّد الآية خلف القارئ",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = IslamicGoldDark
                                                )
                                                Text(
                                                    "وقفة تلقين صامتة قبل الآية التالية",
                                                    fontSize = 11.sp,
                                                    color = Color(0xFF78350F)
                                                )
                                            }
                                        }
                                        Surface(shape = CircleShape, color = IslamicGoldPrimary) {
                                            Text(
                                                text = "${toArabicDigits(audioState.talqeenRemainingSec)}ث",
                                                color = Color.White,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.sp,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Surah, Range, Per-Ayah Repeat & Talqeen Control Card
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                                    Text(toArabicDigits(selectedSurah.id), color = IslamicGreenPrimary, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text("سورة ${selectedSurah.nameArabic}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                                Text(
                                                    "${selectedSurah.revelationType} • ${toArabicDigits(maxAyah)} آية • اضغط للتغيير",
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

                                    // Per-Ayah Repeat (Maher style) + Talqeen Silent Pause Switch
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text("تكرار الآية:", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            listOf(1, 3, 5).forEach { cnt ->
                                                FilterChip(
                                                    selected = perAyahRepeat == cnt,
                                                    onClick = { perAyahRepeat = cnt },
                                                    label = { Text("${cnt}×", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                                    modifier = Modifier.testTag("hifz_per_ayah_$cnt")
                                                )
                                            }
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = IslamicGoldLight.copy(alpha = 0.35f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "وقفة التلقين الصامتة بعد كل آية",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = IslamicGoldDark
                                                )
                                                Text(
                                                    "تمنحك مهلة بمقدار طول الآية لترديدها بصوتك خلف القارئ",
                                                    fontSize = 10.5.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Switch(
                                                checked = audioState.talqeenPauseEnabled,
                                                onCheckedChange = { enabled ->
                                                    audioController.setTalqeenPause(enabled = enabled)
                                                },
                                                modifier = Modifier.testTag("hifz_talqeen_switch")
                                            )
                                        }
                                    }

                                    // Range Repeat selector + Full-Width Play Loop Button (prevents clipping on narrow screens)
                                    LazyRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        item {
                                            Text(
                                                text = "تكرار المقطع:",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                softWrap = false,
                                                maxLines = 1
                                            )
                                        }
                                        items(listOf(3 to "3×", 5 to "5×", 7 to "7×", 99 to "∞")) { (count, lbl) ->
                                            FilterChip(
                                                selected = repeatTarget == count,
                                                onClick = { repeatTarget = count },
                                                label = { Text(lbl, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1) }
                                            )
                                        }
                                    }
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
                                                    repeatTarget = repeatTarget,
                                                    perAyahRepeat = perAyahRepeat
                                                )
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isThisLoopActive) Color(0xFFDC2626) else IslamicGreenPrimary
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("hifz_play_loop_btn")
                                    ) {
                                        Icon(
                                            if (isThisLoopActive) Icons.Filled.Stop else Icons.Filled.Repeat,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            if (isThisLoopActive) "إيقاف التلقين (الدورة ${toArabicDigits(audioState.loopCurrentPass)})" else "بدء التلقين الصوتي للمقطع",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Progressive Masking Mode Chips + Word-Mistake Marking Mode Toggle
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    HifzMaskMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = !mistakeMarkMode && maskMode == mode,
                                            onClick = {
                                                mistakeMarkMode = false
                                                maskMode = mode
                                            },
                                            label = { Text(mode.label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("hifz_mask_${mode.name.lowercase()}")
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = mistakeMarkMode,
                                        onClick = { mistakeMarkMode = !mistakeMarkMode },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.EditNote,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                if (mistakeMarkMode) "وضع تعليم الأخطاء (مفعّل)" else "تعليم كلمات الخطأ والتردد",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        modifier = Modifier.testTag("hifz_mistake_mode_chip")
                                    )
                                    if (surahMistakeCount > 0) {
                                        TextButton(
                                            onClick = {
                                                userPrefs.clearHifzMistakesForSurah(selectedSurah.id)
                                                Toast.makeText(context, "تم مسح علامات الأخطاء في سورة ${selectedSurah.nameArabic}", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.testTag("hifz_clear_mistakes_btn")
                                        ) {
                                            Text("مسح الأخطاء (${toArabicDigits(surahMistakeCount)})", fontSize = 11.sp, color = Color(0xFFDC2626))
                                        }
                                    }
                                }

                                if (mistakeMarkMode) {
                                    Text(
                                        text = "اضغط على أي كلمة داخل الآية: ضغطة = تردد/تشكيل (كهرماني) • ضغطتان = خطأ حفظ (أحمر) • الثالثة = إزالة",
                                        fontSize = 11.sp,
                                        color = IslamicGoldDark
                                    )
                                }
                            }
                        }

                        // Ayat cards with Active Recall Masking OR Word-by-Word Mistake Marking + Mutashabihat button
                        items(visibleAyat, key = { "${selectedSurah.id}_${it.number}" }) { ayah ->
                            val isRevealed = ayah.number in revealedAyahNumbers
                            val isCurrentlyRecited = audioState.isPlaying &&
                                audioState.currentSurah?.id == selectedSurah.id &&
                                audioState.activeAyahNumber == ayah.number
                            val displayedText = if (isRevealed) ayah.text else HifzTextMasker.maskAyahText(ayah.text, maskMode)
                            val words = remember(ayah.text) { QuranData.splitAyahWords(ayah.text) }
                            val ayahMistakeCount = remember(settings.hifzMistakeMarks, selectedSurah.id, ayah.number) {
                                val prefix = "${selectedSurah.id}:${ayah.number}:"
                                settings.hifzMistakeMarks.keys.count { it.startsWith(prefix) }
                            }

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (!mistakeMarkMode) {
                                            Modifier.clickable {
                                                revealedAyahNumbers = if (isRevealed) {
                                                    revealedAyahNumbers - ayah.number
                                                } else {
                                                    revealedAyahNumbers + ayah.number
                                                }
                                            }
                                        } else {
                                            Modifier
                                        }
                                    ),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = when {
                                        isCurrentlyRecited -> IslamicGoldLight
                                        !mistakeMarkMode && maskMode != HifzMaskMode.SHOW_ALL && !isRevealed ->
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isCurrentlyRecited -> IslamicGoldPrimary
                                        ayahMistakeCount > 0 -> Color(0xFFDC2626).copy(alpha = 0.45f)
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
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
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = IslamicGreenLight
                                            ) {
                                                Text(
                                                    text = "الآية ${toArabicDigits(ayah.number)}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = IslamicGreenPrimary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (ayahMistakeCount > 0) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = Color(0xFFFEE2E2)
                                                ) {
                                                    Text(
                                                        text = "${toArabicDigits(ayahMistakeCount)} ملاحظة",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFFB91C1C),
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (!mistakeMarkMode && maskMode != HifzMaskMode.SHOW_ALL) {
                                                Text(
                                                    text = if (isRevealed) "إخفاء" else "اضغط للكشف",
                                                    fontSize = 10.5.sp,
                                                    color = IslamicGoldDark
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = IslamicGoldLight.copy(alpha = 0.7f),
                                                modifier = Modifier
                                                    .clickable { mutashabihatTargetAyah = ayah }
                                                    .testTag("hifz_mutashabihat_btn_${ayah.number}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Filled.CompareArrows,
                                                        contentDescription = "المتشابهات",
                                                        tint = IslamicGoldDark,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        "متشابهات",
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = IslamicGoldDark
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (mistakeMarkMode) {
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            words.forEachIndexed { idx, word ->
                                                val severity = settings.hifzMistakeMarks["${selectedSurah.id}:${ayah.number}:$idx"]
                                                val (chipBg, chipBorder, chipText) = when (severity) {
                                                    "amber" -> Triple(Color(0xFFFEF3C7), Color(0xFFD97706), Color(0xFF92400E))
                                                    "red" -> Triple(Color(0xFFFEE2E2), Color(0xFFDC2626), Color(0xFF991B1B))
                                                    else -> Triple(
                                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                        MaterialTheme.colorScheme.outlineVariant,
                                                        MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = chipBg,
                                                    border = BorderStroke(1.dp, chipBorder),
                                                    modifier = Modifier.clickable {
                                                        userPrefs.cycleHifzWordMistake(selectedSurah.id, ayah.number, idx)
                                                    }
                                                ) {
                                                    Text(
                                                        text = word,
                                                        fontFamily = AmiriFontFamily,
                                                        fontSize = 20.sp,
                                                        color = chipText,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = "$displayedText ﴿${toArabicDigits(ayah.number)}﴾",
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
                }

                1 -> {
                    // Tab 1: Maher Triple Plan + Weekly Stats + Spaced Repetition Review Queue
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            MaherTripleDailyPlanCard(
                                settings = settings,
                                dueTodayCount = dueToday.size,
                                onUpdatePlan = { n, near, far ->
                                    userPrefs.updateHifzDailyPlan(n, near, far)
                                    Toast.makeText(context, "تم تحديث خطة ماهر اليومية بنجاح", Toast.LENGTH_SHORT).show()
                                },
                                onTogglePillarDone = { pillarId ->
                                    userPrefs.toggleHifzDailyPlanPillar(pillarId)
                                }
                            )
                        }

                        item {
                            WeeklyQuranStatsCard(
                                pagesHistory = settings.quranWeeklyPagesHistory,
                                minutesHistory = settings.quranWeeklyMinutesHistory,
                                totalReadPages = settings.mushafReadPages.size
                            )
                        }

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
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("جدول المراجعة المتباعدة", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                            Text(
                                                "يُذكّرك بالسور المستحقة قبل أن تضعف في الذاكرة",
                                                color = Color.White.copy(alpha = 0.82f),
                                                fontSize = 11.5.sp
                                            )
                                        }
                                        Surface(shape = RoundedCornerShape(12.dp), color = IslamicGoldPrimary.copy(alpha = 0.25f)) {
                                            Text(
                                                "${toArabicDigits(dueToday.size)} اليوم",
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
                                text = "مستحق للمراجعة اليوم (${toArabicDigits(dueToday.size)})",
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
                                    mistakeMarkMode = false
                                    selectedTab = 0
                                }
                            )
                        }

                        if (upcoming.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "مجدولة للأيام القادمة (${toArabicDigits(upcoming.size)})",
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
                                        mistakeMarkMode = false
                                        selectedTab = 0
                                    }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    // Tab 2: 114-Surah Mastery Heatmap
                    SurahMasteryHeatmapTab(
                        memoMap = memoMap,
                        mistakeMarks = settings.hifzMistakeMarks,
                        onSelectSurahForSession = { surah ->
                            selectedSurah = surah
                            mistakeMarkMode = false
                            selectedTab = 0
                        },
                        onUpdateStatus = { surahId, status ->
                            userPrefs.updateMemorizationStatus(surahId, status)
                            Toast.makeText(context, "تم تحديث حالة الإتقان: ${status.label}", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                else -> {
                    // Tab 3: Deterministic Offline Hifz Auto-Quiz Tester
                    HifzAutoQuizTab(
                        selectedSurah = selectedSurah,
                        memoMap = memoMap,
                        onOpenSurahInMushaf = onOpenSurahInMushaf,
                        onRecordMastery = { surahId, level ->
                            userPrefs.recordHifzReview(surahId, level)
                        }
                    )
                }
            }
        }
    }

    // Mutashabihat Comparison Dialog for any Ayah inside Hifz Studio (computed off Main Thread)
    mutashabihatTargetAyah?.let { targetAyah ->
        var matches by remember(selectedSurah.id, targetAyah.number) {
            mutableStateOf<List<com.example.data.MutashabihMatch>?>(null)
        }
        LaunchedEffect(selectedSurah.id, targetAyah.number, isFullQuranLoaded) {
            matches = withContext(Dispatchers.Default) {
                MutashabihatEngine.findSimilarVerses(selectedSurah, targetAyah, maxResults = 6)
            }
        }
        AlertDialog(
            onDismissRequest = { mutashabihatTargetAyah = null },
            title = {
                Text(
                    "متشابهات سورة ${selectedSurah.nameArabic} • آية ${toArabicDigits(targetAyah.number)}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = IslamicGreenLight.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = targetAyah.text,
                            fontFamily = AmiriFontFamily,
                            fontSize = 17.sp,
                            lineHeight = 28.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    val loadedMatches = matches
                    if (loadedMatches == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = IslamicGreenPrimary, strokeWidth = 2.5.dp)
                        }
                    } else {
                        MutashabihatComparisonSection(
                            matches = loadedMatches,
                            onJumpToMatch = { match ->
                                mutashabihatTargetAyah = null
                                selectedSurah = match.surah
                                val matchedAyatSize = QuranData.getAyatForSurah(match.surah.id).size.coerceAtLeast(1)
                                rangeStart = match.ayah.number.coerceIn(1, matchedAyatSize)
                                rangeEnd = minOf(rangeStart + 4, matchedAyatSize)
                                Toast.makeText(
                                    context,
                                    "تم الانتقال إلى سورة ${match.surah.nameArabic} آية ${match.ayah.number}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mutashabihatTargetAyah = null }) { Text("إغلاق") }
            }
        )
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
                                headlineContent = { Text("${toArabicDigits(surah.id)}. سورة ${surah.nameArabic}", fontWeight = FontWeight.Bold) },
                                supportingContent = { Text("${toArabicDigits(surah.ayahCount)} آية • ${surah.revelationType}", fontSize = 11.sp) },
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
            IconButton(onClick = onDec, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Remove, contentDescription = "إنقاص", modifier = Modifier.size(18.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(toArabicDigits(value), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = IslamicGreenPrimary)
            }
            IconButton(onClick = onInc, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Add, contentDescription = "زيادة", modifier = Modifier.size(18.dp))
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
                        toArabicDigits(surah.id),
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
