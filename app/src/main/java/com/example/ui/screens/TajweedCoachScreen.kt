package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.QuranData
import com.example.data.TajweedCoachCurriculum
import com.example.data.TajweedColorizer
import com.example.service.LibraryTtsController
import com.example.service.TajweedAudioPlayer
import com.example.service.TajweedAudioRecorder
import com.example.service.TajweedCoachViewModel
import com.example.service.TajweedEvalUiState
import com.example.service.UserPreferencesRepository
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

/**
 * Interactive Tajweed Coach («المُعلِّم التفاعلي للتجويد»):
 * - Mode 0: 12-Lesson Structured Tajweed Curriculum (Explain -> Listen at 0.75x/0.85x/1.0x -> Recite -> AI Correction & Auto-Replay).
 * - Mode 1: Free-Ayah Practice (Pick ANY Surah & Ayah from the Quran for full Tajweed evaluation).
 * - Mode 2: Mastery Badges & Smart Review Queue.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TajweedCoachScreen(
    userPrefs: UserPreferencesRepository?,
    initialRuleId: String? = null,
    onBack: () -> Unit,
    coachViewModel: TajweedCoachViewModel = viewModel()
) {
    val context = LocalContext.current
    val resolvedPrefs = userPrefs ?: remember(context) { UserPreferencesRepository(context) }
    val settings by resolvedPrefs.settings.collectAsState()
    val evalState by coachViewModel.evalState.collectAsState()

    val lessons = TajweedCoachCurriculum.lessons
    val reciters = TajweedCoachCurriculum.coachReciters
    val totalDrills = remember { lessons.sumOf { it.drills.size } }
    val masteredDrillsCount = remember(settings.completedLearningLessons) {
        lessons.sumOf { l -> l.drills.count { "tajweed_drill_${it.id}" in settings.completedLearningLessons } }
    }

    // Ensure full 604-page Quran is loaded for Free-Ayah practice mode
    val isFullQuranLoaded by QuranData.fullQuranLoaded.collectAsState()
    LaunchedEffect(Unit) {
        QuranData.ensureFullQuranLoaded(context.applicationContext)
    }

    // 0 = Structured Curriculum, 1 = Free Any-Ayah Practice, 2 = Badges & Smart Review
    var coachModeTab by remember { mutableIntStateOf(0) }
    var lessonIndex by remember(initialRuleId) {
        mutableIntStateOf(TajweedCoachCurriculum.findLessonIndexForRuleId(initialRuleId))
    }
    var drillIndex by remember(lessonIndex) { mutableIntStateOf(0) }
    var selectedReciter by remember { mutableStateOf(reciters.first()) }
    var selectedSpeed by remember { mutableFloatStateOf(1.0f) }
    var showRuleDetails by remember { mutableStateOf(true) }
    var autoReplayOnMistake by remember { mutableStateOf(true) }
    var hasListenedToSheikh by remember(lessonIndex, drillIndex) { mutableStateOf(false) }
    var hasReviewedRule by remember(lessonIndex) { mutableStateOf(false) }
    var showLessonsSheet by remember { mutableStateOf(false) }
    val needsReviewLessonIds = settings.tajweedReviewLessonIds

    // Free-Ayah mode state
    var freeSurah by remember { mutableStateOf(QuranData.surahs.first()) }
    var freeAyahNumber by remember { mutableIntStateOf(1) }
    val freeSurahAyat = remember(freeSurah.id, isFullQuranLoaded) { QuranData.getAyatForSurah(freeSurah.id) }
    val freeAyahText = remember(freeSurahAyat, freeAyahNumber) {
        freeSurahAyat.find { it.number == freeAyahNumber }?.text
            ?: freeSurahAyat.firstOrNull()?.text
            ?: "جاري تحميل نص الآية..."
    }

    val currentLesson = lessons[lessonIndex.coerceIn(0, lessons.lastIndex)]
    val currentDrill = currentLesson.drills[drillIndex.coerceIn(0, currentLesson.drills.lastIndex)]
    val isDrillMastered = "tajweed_drill_${currentDrill.id}" in settings.completedLearningLessons

    val tajweedAudio = remember {
        TajweedAudioPlayer.getInstance().apply { attachContext(context) }
    }
    val audioUiState by tajweedAudio.audioState.collectAsState()
    val activeSnippetKey = if (coachModeTab == 1) {
        "free_${freeSurah.id}_${freeAyahNumber}_${selectedReciter.id}"
    } else {
        "coach_${currentDrill.id}_${selectedReciter.id}"
    }
    val isPlayingSheikh = audioUiState.playingSnippetId == activeSnippetKey && !audioUiState.isBuffering
    val isBufferingSheikh = audioUiState.playingSnippetId == activeSnippetKey && audioUiState.isBuffering

    val latestModeTab by rememberUpdatedState(coachModeTab)
    val latestLesson by rememberUpdatedState(currentLesson)
    val latestDrill by rememberUpdatedState(currentDrill)
    val latestFreeSurah by rememberUpdatedState(freeSurah)
    val latestFreeAyahNum by rememberUpdatedState(freeAyahNumber)
    val latestFreeText by rememberUpdatedState(freeAyahText)

    fun evaluateCapturedAudio(audioBytes: ByteArray) {
        if (latestModeTab == 1) {
            coachViewModel.evaluateFreeAyahRecitation(
                audioBytes = audioBytes,
                surahName = latestFreeSurah.nameArabic,
                ayahLabel = "آية ${latestFreeAyahNum}",
                expectedText = latestFreeText
            )
        } else {
            val activeLesson = latestLesson
            val activeDrill = latestDrill
            coachViewModel.evaluateRecitation(
                audioBytes = audioBytes,
                lesson = activeLesson,
                drill = activeDrill,
                onMastered = {
                    resolvedPrefs.markLearningLessonCompleted("tajweed_drill_${activeDrill.id}")
                    resolvedPrefs.clearTajweedLessonNeedsReview(activeLesson.id)
                }
            )
        }
    }

    val recorder = remember {
        TajweedAudioRecorder(
            context = context,
            onMaxDurationReached = { bytes ->
                Toast.makeText(context, "اكتملت مدة التسجيل (٤٥ ثانية) — جاري التحليل...", Toast.LENGTH_SHORT).show()
                evaluateCapturedAudio(bytes)
            }
        )
    }
    val recorderState by recorder.state.collectAsState()

    val ttsState by LibraryTtsController.state.collectAsState()
    val ruleTtsId = "coach_tts_${currentLesson.id}"
    val isSpeakingRule = ttsState.activeItemId == ruleTtsId && ttsState.isSpeaking

    fun playSheikhAyah() {
        recorder.stopPlayback()
        LibraryTtsController.stop()
        val sId = if (coachModeTab == 1) freeSurah.id else currentDrill.surahId
        val aNum = if (coachModeTab == 1) freeAyahNumber else currentDrill.ayahNumber
        val url = selectedReciter.getAyahAudioUrl(sId, aNum)
        if (url != null) {
            hasListenedToSheikh = true
            tajweedAudio.playSnippet(
                snippetId = activeSnippetKey,
                audioUrl = url,
                context = context,
                speed = selectedSpeed
            )
        } else {
            Toast.makeText(context, "تعذر جلب تلاوة هذه الآية للقارئ المختار", Toast.LENGTH_SHORT).show()
        }
    }

    // Stop playback & reset evaluation when switching mode, lesson, drill, or free Ayah
    LaunchedEffect(coachModeTab, lessonIndex, drillIndex, freeSurah.id, freeAyahNumber) {
        tajweedAudio.stop()
        LibraryTtsController.stop()
        recorder.clearClip()
        coachViewModel.resetEvaluation()
    }

    // Automatically replay Sheikh's correct recitation when a mistake is detected & flag lesson for review
    LaunchedEffect(evalState) {
        val result = evalState as? TajweedEvalUiState.Result ?: return@LaunchedEffect
        if (!result.feedback.passed) {
            if (coachModeTab == 0) {
                resolvedPrefs.markTajweedLessonNeedsReview(currentLesson.id)
            }
            if (result.feedback.replaySheikhRecommended && autoReplayOnMistake) {
                playSheikhAyah()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            tajweedAudio.stop()
            LibraryTtsController.stop()
            recorder.release()
        }
    }

    BackHandler {
        if (showLessonsSheet) {
            showLessonsSheet = false
        } else {
            tajweedAudio.stop()
            LibraryTtsController.stop()
            recorder.release()
            onBack()
        }
    }

    fun startUserRecording() {
        tajweedAudio.stop()
        LibraryTtsController.stop()
        coachViewModel.resetEvaluation()
        recorder.startRecording()
    }

    fun stopAndEvaluateRecitation() {
        val audioBytes = recorder.stopRecordingAndGetAudioBytes() ?: return
        evaluateCapturedAudio(audioBytes)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startUserRecording()
        } else {
            Toast.makeText(
                context,
                "يلزم السماح بالميكروفون للاستماع إلى تلاوتك وتصحيح الحكم التجويدي",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun onRecordButtonTap() {
        if (evalState is TajweedEvalUiState.Evaluating) return
        if (recorderState.isRecording) {
            stopAndEvaluateRecitation()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startUserRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val hasNextDrillInLesson = drillIndex < currentLesson.drills.lastIndex
    val hasNextLesson = lessonIndex < lessons.lastIndex
    val hasNextDrillOrLesson = hasNextDrillInLesson || hasNextLesson
    val nextActionLabel = when {
        hasNextDrillInLesson -> "المثال التالي"
        hasNextLesson -> "الحكم التالي"
        else -> "أتممتَ المنهج"
    }

    fun advanceToNext() {
        if (hasNextDrillInLesson) {
            drillIndex += 1
        } else if (hasNextLesson) {
            lessonIndex += 1
            drillIndex = 0
            showRuleDetails = true
        }
    }

    val activeStep = when {
        evalState is TajweedEvalUiState.Result -> 4
        recorderState.isRecording || evalState is TajweedEvalUiState.Evaluating -> 3
        hasListenedToSheikh -> 3
        hasReviewedRule || !showRuleDetails || isSpeakingRule -> 2
        else -> 1
    }

    val micScale by animateFloatAsState(
        targetValue = if (recorderState.isRecording) 1.0f + recorderState.amplitude * 0.14f else 1.0f,
        label = "tajweed_mic_scale"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "المُعلِّم التفاعلي للتجويد",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        Text(
                            text = "الدرس ${toArabicDigits(currentLesson.order)} من ${toArabicDigits(lessons.size)} • أُتقِن ${toArabicDigits(masteredDrillsCount)}/${toArabicDigits(totalDrills)}",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            tajweedAudio.stop()
                            LibraryTtsController.stop()
                            recorder.release()
                            onBack()
                        },
                        modifier = Modifier.testTag("tajweed_coach_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { showLessonsSheet = true },
                        modifier = Modifier.testTag("tajweed_coach_curriculum_btn")
                    ) {
                        Icon(
                            Icons.Filled.MenuBook,
                            contentDescription = null,
                            tint = IslamicGreenPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "الأحكام",
                            color = IslamicGreenPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top 3-mode selector: Curriculum | Free Ayah | Badges & Review
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val modes = listOf(
                    0 to "منهج الأحكام",
                    1 to "تدريب حر (أي آية)",
                    2 to "إنجازي والشارات"
                )
                modes.forEach { (idx, label) ->
                    val selected = coachModeTab == idx
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { coachModeTab = idx }
                            .testTag("tajweed_coach_mode_tab_$idx"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) IslamicGreenPrimary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            when (coachModeTab) {
                1 -> {
                    TajweedFreeAyahPracticeSection(
                        selectedSurah = freeSurah,
                        selectedAyahNumber = freeAyahNumber,
                        ayahText = freeAyahText,
                        reciters = reciters,
                        selectedReciter = selectedReciter,
                        selectedSpeed = selectedSpeed,
                        isPlayingSheikh = isPlayingSheikh,
                        isBufferingSheikh = isBufferingSheikh,
                        audioError = audioUiState.errorMessage,
                        recorderState = recorderState,
                        evalState = evalState,
                        onSelectSurah = { s ->
                            freeSurah = s
                            freeAyahNumber = 1
                        },
                        onSelectAyahNumber = { freeAyahNumber = it },
                        onSelectReciter = {
                            selectedReciter = it
                            tajweedAudio.stop()
                        },
                        onSelectSpeed = { spd ->
                            selectedSpeed = spd
                            tajweedAudio.setPlaybackSpeed(spd)
                        },
                        onPlaySheikh = { playSheikhAyah() },
                        onRecordTap = { onRecordButtonTap() },
                        onToggleOwnRecording = { recorder.togglePlaybackOwnRecording() },
                        onNextAyah = {
                            if (freeAyahNumber < freeSurah.ayahCount) freeAyahNumber += 1
                        }
                    )
                }

                2 -> {
                    TajweedBadgesAndReviewSection(
                        completedKeys = settings.completedLearningLessons,
                        needsReviewLessonIds = needsReviewLessonIds,
                        onStartLessonReview = { targetLessonIdx ->
                            lessonIndex = targetLessonIdx
                            drillIndex = 0
                            showRuleDetails = true
                            coachModeTab = 0
                        }
                    )
                }

                else -> {
                    // ==================== MODE 0: 12-Lesson Structured Curriculum ====================
                    TajweedCoachStepBar(activeStep = activeStep)

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(currentLesson.drills.size) { idx ->
                            val drill = currentLesson.drills[idx]
                            val done = "tajweed_drill_${drill.id}" in settings.completedLearningLessons
                            val selected = idx == drillIndex
                            FilterChip(
                                selected = selected,
                                onClick = { drillIndex = idx },
                                modifier = Modifier.testTag("tajweed_coach_drill_chip_$idx"),
                                label = {
                                    Text(
                                        text = "مثال ${toArabicDigits(idx + 1)} (${drill.surahName})",
                                        fontSize = 12.sp,
                                        softWrap = false,
                                        maxLines = 1
                                    )
                                },
                                leadingIcon = if (done) {
                                    {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = "مُتقَن",
                                            tint = Color(0xFF059669),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null
                            )
                        }
                    }

                    // Step 1: Rule Explanation Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showRuleDetails = !showRuleDetails },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = IslamicGreenLight) {
                                        Text(
                                            text = "١. شرح الحكم • ${currentLesson.category}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGreenPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = currentLesson.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Icon(
                                    imageVector = if (showRuleDetails) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = "عرض أو إخفاء الشرح",
                                    tint = IslamicGreenPrimary
                                )
                            }

                            AnimatedVisibility(visible = showRuleDetails) {
                                Column(
                                    modifier = Modifier.padding(top = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "الحروف / الضابط: ${currentLesson.letters}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = IslamicGoldPrimary
                                    )
                                    Text(
                                        text = currentLesson.explanation,
                                        fontSize = 13.5.sp,
                                        lineHeight = 21.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = IslamicGreenPrimary.copy(alpha = 0.08f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = "كيف تنطقها عملياً؟",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = IslamicGreenPrimary
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = currentLesson.howToPronounce,
                                                fontSize = 13.sp,
                                                lineHeight = 20.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(
                                                Icons.Filled.WarningAmber,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Text(
                                                text = "احذر: ${currentLesson.commonMistake}",
                                                fontSize = 12.sp,
                                                lineHeight = 18.sp,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            hasReviewedRule = true
                                            tajweedAudio.stop()
                                            if (isSpeakingRule) {
                                                LibraryTtsController.stop()
                                            } else {
                                                LibraryTtsController.speakRawText(
                                                    context = context,
                                                    itemId = ruleTtsId,
                                                    title = currentLesson.title,
                                                    text = "${currentLesson.title}. ${currentLesson.explanation}. طريقة النطق: ${currentLesson.howToPronounce}. تنبيه: ${currentLesson.commonMistake}"
                                                )
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("tajweed_coach_tts_explain_btn"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isSpeakingRule) Icons.Filled.Stop else Icons.Filled.RecordVoiceOver,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isSpeakingRule) "إيقاف شرح المعلم الصوتي" else "اسمع شرح الحكم صوتياً",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Step 2: Model Ayah + Sheikh Recitation + Teaching Speed
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.2.dp, IslamicGoldPrimary.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(shape = RoundedCornerShape(8.dp), color = IslamicGoldLight) {
                                    Text(
                                        text = "٢. استمع للآية بصوت القارئ",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF92400E),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = "سورة ${currentDrill.surahName} • آية ${toArabicDigits(currentDrill.ayahNumber)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    val ayahTextColor = MaterialTheme.colorScheme.onSurface
                                    val isNightSurface = MaterialTheme.colorScheme.surface.red < 0.35f
                                    val colorizedAyah = remember(currentDrill.ayahText, ayahTextColor, isNightSurface) {
                                        TajweedColorizer.colorize(
                                            text = currentDrill.ayahText,
                                            baseTextColor = ayahTextColor,
                                            isNight = isNightSurface
                                        )
                                    }
                                    Text(
                                        text = colorizedAyah,
                                        fontFamily = AmiriFontFamily,
                                        fontSize = 25.sp,
                                        lineHeight = 44.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = IslamicGreenPrimary.copy(alpha = 0.12f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = "موضع التركيز: ﴿ ${currentDrill.targetPhrase} ﴾",
                                                fontFamily = AmiriFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 17.sp,
                                                color = IslamicGreenPrimary
                                            )
                                            Text(
                                                text = currentDrill.ruleFocusNote,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                                lineHeight = 18.sp
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = "اختر القارئ المعلّم:",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(reciters, key = { it.id }) { reciter ->
                                    FilterChip(
                                        selected = selectedReciter.id == reciter.id,
                                        onClick = {
                                            selectedReciter = reciter
                                            tajweedAudio.stop()
                                        },
                                        label = { Text(text = reciter.name, fontSize = 11.5.sp) }
                                    )
                                }
                            }

                            TajweedSpeedSelectorRow(
                                selectedSpeed = selectedSpeed,
                                onSelectSpeed = { spd ->
                                    selectedSpeed = spd
                                    tajweedAudio.setPlaybackSpeed(spd)
                                }
                            )

                            Button(
                                onClick = { playSheikhAyah() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("tajweed_coach_listen_sheikh_btn"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isPlayingSheikh) Color(0xFFB45309) else IslamicGreenPrimary
                                )
                            ) {
                                if (isBufferingSheikh) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("جاري تحميل التلاوة وحفظها...", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                } else {
                                    Icon(
                                        imageVector = if (isPlayingSheikh) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isPlayingSheikh) {
                                            "إيقاف تلاوة ${selectedReciter.name}"
                                        } else {
                                            "استمع للقراءة الصحيحة (${selectedReciter.name})"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                            }

                            audioUiState.errorMessage?.let { err ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = err,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Step 3: Record User Recitation
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            width = if (recorderState.isRecording) 1.8.dp else 1.dp,
                            color = if (recorderState.isRecording) Color(0xFFDC2626) else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (recorderState.isRecording) Color(0xFFFEE2E2) else IslamicGreenLight
                                ) {
                                    Text(
                                        text = "٣. اقرأ الآية بصوتك للتصحيح",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (recorderState.isRecording) Color(0xFFB91C1C) else IslamicGreenPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                if (isDrillMastered) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF059669),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "مُتقَن",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF059669)
                                        )
                                    }
                                }
                            }

                            TajweedLiveWaveform(
                                amplitude = recorderState.amplitude,
                                isRecording = recorderState.isRecording
                            )

                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .scale(micScale)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = if (recorderState.isRecording) {
                                                listOf(Color(0xFFEF4444), Color(0xFFB91C1C))
                                            } else {
                                                listOf(IslamicGreenPrimary, Color(0xFF0B3D24))
                                            }
                                        )
                                    )
                                    .clickable(enabled = evalState !is TajweedEvalUiState.Evaluating) {
                                        onRecordButtonTap()
                                    }
                                    .testTag("tajweed_coach_record_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (evalState is TajweedEvalUiState.Evaluating) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(30.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (recorderState.isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                                        contentDescription = if (recorderState.isRecording) "إيقاف وتحليل التلاوة" else "ابدأ القراءة الآن",
                                        tint = Color.White,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }

                            val statusLabel = when {
                                evalState is TajweedEvalUiState.Evaluating ->
                                    "جاري الاستماع لتسجيلك وتحليل تطبيق حكم «${currentLesson.title}»..."
                                recorderState.isRecording ->
                                    "اقرأ الآية الآن ثم اضغط إيقاف للتحليل (${toArabicDigits(recorderState.elapsedSeconds)} / ${toArabicDigits(recorderState.maxDurationSeconds)} ث)"
                                else ->
                                    "اضغط الميكروفون واقرأ الآية بتؤدة مع تطبيق الحكم، ثم اضغط إيقاف للتصحيح الفوري"
                            }
                            Text(
                                text = statusLabel,
                                fontSize = 13.sp,
                                fontWeight = if (recorderState.isRecording) FontWeight.Bold else FontWeight.Medium,
                                color = if (recorderState.isRecording) Color(0xFFB91C1C) else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                lineHeight = 19.sp
                            )

                            recorderState.errorMessage?.let { recErr ->
                                Text(
                                    text = recErr,
                                    fontSize = 12.sp,
                                    color = Color(0xFFDC2626),
                                    textAlign = TextAlign.Center
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "تشغيل القراءة الصحيحة تلقائياً عند وجود خطأ",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = autoReplayOnMistake,
                                    onCheckedChange = { autoReplayOnMistake = it },
                                    modifier = Modifier.testTag("tajweed_coach_autoreplay_switch")
                                )
                            }
                        }
                    }

                    // Step 4: Evaluation & Correction Result
                    when (val currentEval = evalState) {
                        is TajweedEvalUiState.Result -> {
                            TajweedEvaluationResultCard(
                                feedback = currentEval.feedback,
                                hasOwnRecording = recorderState.hasRecordedClip,
                                isPlayingSheikh = isPlayingSheikh,
                                isPlayingOwnVoice = recorderState.isPlayingBackOwnVoice,
                                hasNextDrillOrLesson = hasNextDrillOrLesson,
                                nextActionLabel = nextActionLabel,
                                onReplaySheikh = { playSheikhAyah() },
                                onToggleOwnRecording = { recorder.togglePlaybackOwnRecording() },
                                onRetryRecitation = { onRecordButtonTap() },
                                onAdvanceNext = { advanceToNext() }
                            )
                        }
                        is TajweedEvalUiState.Error -> {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tajweed_coach_error_card"),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.WifiOff, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        Text(
                                            text = "تعذر إكمال التحليل الصوتي",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.5.sp,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    Text(
                                        text = currentEval.message,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f),
                                        lineHeight = 19.sp
                                    )
                                    OutlinedButton(
                                        onClick = { onRecordButtonTap() },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("أعِد التسجيل والمحاولة")
                                    }
                                }
                            }
                        }
                        else -> Unit
                    }

                    // Bottom quick lesson navigation bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (lessonIndex > 0) {
                                    lessonIndex -= 1
                                    drillIndex = 0
                                    showRuleDetails = true
                                }
                            },
                            enabled = lessonIndex > 0,
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("الحكم السابق")
                        }

                        OutlinedButton(
                            onClick = { advanceToNext() },
                            enabled = hasNextDrillOrLesson,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tajweed_coach_skip_next_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(nextActionLabel)
                        }
                    }
                }
            }
        }
    }

    if (showLessonsSheet) {
        TajweedLessonsPickerSheet(
            lessons = lessons,
            currentLessonIndex = lessonIndex,
            completedLessonKeys = settings.completedLearningLessons,
            onSelectLesson = { newIndex ->
                lessonIndex = newIndex
                drillIndex = 0
                showRuleDetails = true
                coachModeTab = 0
            },
            onDismiss = { showLessonsSheet = false }
        )
    }
}
