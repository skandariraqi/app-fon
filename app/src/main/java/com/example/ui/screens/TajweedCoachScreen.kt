package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import com.example.service.LibraryTtsController
import com.example.service.TajweedAudioPlayer
import com.example.service.TajweedAudioRecorder
import com.example.service.TajweedCoachViewModel
import com.example.service.TajweedEvalUiState
import com.example.service.TajweedLocalSpeechController
import com.example.service.UserPreferencesRepository
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlinx.coroutines.launch

/**
 * Interactive Tajweed Coach («المُعلِّم التفاعلي للتجويد»):
 * - Always-Visible Pinned Ayah Stage Card at top + Docked Audio/Mic Bar at bottom so the learner
 *   ALWAYS sees the Quranic verse while listening to the Sheikh and reciting aloud.
 * - Mode 0: 22-Lesson Methodical Tajweed Curriculum across all 7 canonical branches.
 * - Mode 1: Free-Ayah Practice (Pick ANY Surah & Ayah from the Quran).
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
    var ayahFontSizeSp by remember { mutableFloatStateOf(23.5f) }
    var showRuleDetails by remember { mutableStateOf(true) }
    var autoReplayOnMistake by remember { mutableStateOf(true) }
    var hasListenedToSheikh by remember(lessonIndex, drillIndex) { mutableStateOf(false) }
    var hasReviewedRule by remember(lessonIndex) { mutableStateOf(false) }
    var showLessonsSheet by remember { mutableStateOf(false) }
    var useLocalSpeechEval by remember { mutableStateOf(false) }
    val latestUseLocalSpeechEval by rememberUpdatedState(useLocalSpeechEval)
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

    fun evaluateLocalHypotheses(hypotheses: List<String>) {
        if (latestModeTab == 1) {
            coachViewModel.evaluateFreeAyahSpokenTranscriptLocally(
                hypotheses = hypotheses,
                surahName = latestFreeSurah.nameArabic,
                ayahLabel = "آية ${latestFreeAyahNum}",
                expectedText = latestFreeText
            )
        } else {
            val activeLesson = latestLesson
            val activeDrill = latestDrill
            coachViewModel.evaluateSpokenTranscriptLocally(
                hypotheses = hypotheses,
                lesson = activeLesson,
                drill = activeDrill,
                onMastered = {
                    resolvedPrefs.markLearningLessonCompleted("tajweed_drill_${activeDrill.id}")
                    resolvedPrefs.clearTajweedLessonNeedsReview(activeLesson.id)
                }
            )
        }
    }

    val localSpeechController = remember {
        TajweedLocalSpeechController(
            context = context,
            onHypothesesReady = { hypotheses ->
                evaluateLocalHypotheses(hypotheses)
            }
        )
    }
    val localSpeechState by localSpeechController.state.collectAsState()

    val ttsState by LibraryTtsController.state.collectAsState()
    val ruleTtsId = "coach_tts_${currentLesson.id}"
    val isSpeakingRule = ttsState.activeItemId == ruleTtsId && ttsState.isSpeaking

    fun playSheikhAyah() {
        recorder.stopPlayback()
        localSpeechController.cancel()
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
        localSpeechController.cancel()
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
            localSpeechController.release()
        }
    }

    BackHandler {
        if (showLessonsSheet) {
            showLessonsSheet = false
        } else {
            tajweedAudio.stop()
            LibraryTtsController.stop()
            recorder.release()
            localSpeechController.release()
            onBack()
        }
    }

    fun startUserRecording(forceLocal: Boolean = latestUseLocalSpeechEval) {
        tajweedAudio.stop()
        LibraryTtsController.stop()
        coachViewModel.resetEvaluation()
        if (forceLocal) {
            recorder.clearClip()
            localSpeechController.startListening()
        } else {
            localSpeechController.cancel()
            recorder.startRecording()
        }
    }

    fun stopAndEvaluateRecitation() {
        if (localSpeechState.isListening) {
            localSpeechController.stopAndEvaluate()
            return
        }
        val audioBytes = recorder.stopRecordingAndGetAudioBytes() ?: return
        evaluateCapturedAudio(audioBytes)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startUserRecording(forceLocal = latestUseLocalSpeechEval)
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
        if (recorderState.isRecording || localSpeechState.isListening) {
            stopAndEvaluateRecitation()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startUserRecording(forceLocal = useLocalSpeechEval)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun switchToLocalSpeechModeAndStart() {
        useLocalSpeechEval = true
        recorder.clearClip()
        coachViewModel.resetEvaluation()
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startUserRecording(forceLocal = true)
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
        }
    }

    val isCapturingVoice = recorderState.isRecording || localSpeechState.isListening

    val activeStep = when {
        evalState is TajweedEvalUiState.Result -> 4
        isCapturingVoice || evalState is TajweedEvalUiState.Evaluating -> 3
        hasListenedToSheikh -> 3
        hasReviewedRule || showRuleDetails || isSpeakingRule -> 2
        else -> 1
    }

    val reciterShortName = remember(selectedReciter.name) {
        selectedReciter.name.split(" ").firstOrNull() ?: selectedReciter.name
    }

    val dockedStatusLabel = when {
        evalState is TajweedEvalUiState.Evaluating ->
            if (coachModeTab == 1) "جاري فحص تلاوتك وتقييم أحكام التجويد في الآية..."
            else "جاري تحليل تلاوتك لحكم «${currentLesson.title}»..."
        localSpeechState.isListening ->
            localSpeechState.statusMessage ?: "اقرأ الآية الظاهرة أعلاه (تقييم محلي فوري)..."
        recorderState.isRecording ->
            "اقرأ الآية الظاهرة أعلاه ثم اضغط إيقاف (${toArabicDigits(recorderState.elapsedSeconds)} / ${toArabicDigits(recorderState.maxDurationSeconds)} ث)"
        useLocalSpeechEval ->
            "وضع التقييم المحلي الفوري مفعّل — اضغط الميكروفون واقرأ الآية أعلاه"
        else ->
            "اضغط الميكروفون واقرأ الآية أعلاه، أو استمع للقارئ أولاً"
    }

    val middleScrollState = rememberScrollState()
    val uiScope = rememberCoroutineScope()
    LaunchedEffect(isCapturingVoice) {
        if (isCapturingVoice) {
            middleScrollState.animateScrollTo(0)
        }
    }
    LaunchedEffect(evalState) {
        if (evalState is TajweedEvalUiState.Result || evalState is TajweedEvalUiState.Error) {
            middleScrollState.animateScrollTo(0)
        }
    }
    val showStickyMiniAyahBar by remember(coachModeTab) {
        derivedStateOf { (coachModeTab == 0 || coachModeTab == 1) && middleScrollState.value > 220 }
    }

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
                            localSpeechController.release()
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
        },
        bottomBar = {
            if (coachModeTab == 0 || coachModeTab == 1) {
                TajweedDockedRecitationBar(
                    recorderState = recorderState,
                    evalState = evalState,
                    isPlayingSheikh = isPlayingSheikh,
                    isBufferingSheikh = isBufferingSheikh,
                    reciterShortName = reciterShortName,
                    selectedSpeed = selectedSpeed,
                    statusMessage = dockedStatusLabel,
                    listenBtnTag = if (coachModeTab == 1) "tajweed_free_listen_sheikh_btn" else "tajweed_coach_listen_sheikh_btn",
                    recordBtnTag = if (coachModeTab == 1) "tajweed_free_record_btn" else "tajweed_coach_record_btn",
                    hasNextItem = if (coachModeTab == 1) freeAyahNumber < freeSurah.ayahCount else hasNextDrillOrLesson,
                    nextLabel = if (coachModeTab == 1) "الآية التالية" else nextActionLabel,
                    onPlaySheikh = { playSheikhAyah() },
                    onRecordTap = { onRecordButtonTap() },
                    onToggleOwnRecording = { recorder.togglePlaybackOwnRecording() },
                    onNextItem = {
                        if (coachModeTab == 1) {
                            if (freeAyahNumber < freeSurah.ayahCount) freeAyahNumber += 1
                        } else {
                            advanceToNext()
                        }
                    },
                    isLocalListening = localSpeechState.isListening,
                    localAmplitude = localSpeechState.amplitude,
                    localErrorMessage = if (useLocalSpeechEval) localSpeechState.errorMessage else null
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp)
        ) {
            // Top 3-mode selector (always pinned at top)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 8.dp),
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
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            if (coachModeTab == 0 || coachModeTab == 1) {
                TajweedEvaluationModeStrip(
                    useLocalSpeechEval = useLocalSpeechEval,
                    onSelectMode = { selectLocal ->
                        if (useLocalSpeechEval != selectLocal) {
                            recorder.clearClip()
                            localSpeechController.cancel()
                            coachViewModel.resetEvaluation()
                            useLocalSpeechEval = selectLocal
                        }
                    },
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            // Slim 1-tap sticky bar shown ONLY after user scrolls past the Ayah card
            AnimatedVisibility(visible = showStickyMiniAyahBar) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = IslamicGreenLight,
                    border = BorderStroke(0.8.dp, IslamicGreenPrimary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            uiScope.launch { middleScrollState.animateScrollTo(0) }
                        }
                        .testTag("tajweed_sticky_show_ayah_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (coachModeTab == 1) {
                                "سورة ${freeSurah.nameArabic} • آية ${toArabicDigits(freeAyahNumber)}"
                            } else {
                                "سورة ${currentDrill.surahName} • آية ${toArabicDigits(currentDrill.ayahNumber)}"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = IslamicGreenPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "عرض الآية",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = IslamicGreenPrimary
                            )
                            Icon(
                                Icons.Filled.KeyboardArrowUp,
                                contentDescription = "العودة إلى الآية",
                                tint = IslamicGreenPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Full-height scrollable workspace (Ayah Card -> Evaluation Feedback -> Rule & Controls)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(middleScrollState)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (coachModeTab) {
                    1 -> {
                        TajweedPinnedAyahStageCard(
                            surahLabel = freeSurah.nameArabic,
                            ayahNumber = freeAyahNumber,
                            ayahText = freeAyahText,
                            fontSizeSp = ayahFontSizeSp,
                            isRecording = isCapturingVoice,
                            liveTranscript = if (useLocalSpeechEval && localSpeechState.isListening) localSpeechState.partialTranscript else null,
                            onDecreaseFont = { ayahFontSizeSp = (ayahFontSizeSp - 2f).coerceAtLeast(18f) },
                            onIncreaseFont = { ayahFontSizeSp = (ayahFontSizeSp + 2f).coerceAtMost(34f) },
                            headerExtraContent = {
                                TajweedFreeSurahPickerBar(
                                    selectedSurah = freeSurah,
                                    selectedAyahNumber = freeAyahNumber,
                                    onSelectSurah = { s ->
                                        freeSurah = s
                                        freeAyahNumber = 1
                                    },
                                    onSelectAyahNumber = { freeAyahNumber = it }
                                )
                            }
                        )
                        TajweedFreeAyahPracticeSection(
                            selectedSurah = freeSurah,
                            selectedAyahNumber = freeAyahNumber,
                            reciters = reciters,
                            selectedReciter = selectedReciter,
                            selectedSpeed = selectedSpeed,
                            isPlayingSheikh = isPlayingSheikh,
                            audioError = audioUiState.errorMessage,
                            recorderState = recorderState,
                            evalState = evalState,
                            autoReplayOnMistake = autoReplayOnMistake,
                            onToggleAutoReplay = { autoReplayOnMistake = it },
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
                            },
                            useLocalSpeechEval = useLocalSpeechEval,
                            onSwitchToLocalEval = { switchToLocalSpeechModeAndStart() }
                        )
                    }

                    2 -> {
                        TajweedBadgesAndReviewSection(
                            completedKeys = settings.completedLearningLessons,
                            needsReviewLessonIds = needsReviewLessonIds,
                            onStartLessonReview = { targetLessonIdx ->
                                lessonIndex = targetLessonIdx
                                drillIndex = 0
                                showRuleDetails = false
                                coachModeTab = 0
                            }
                        )
                    }

                    else -> {
                        // ==================== MODE 0: Full Scrollable Curriculum Flow ====================
                        TajweedPinnedAyahStageCard(
                            surahLabel = currentDrill.surahName,
                            ayahNumber = currentDrill.ayahNumber,
                            ayahText = currentDrill.ayahText,
                            fontSizeSp = ayahFontSizeSp,
                            isRecording = isCapturingVoice,
                            isMastered = isDrillMastered,
                            targetPhrase = currentDrill.targetPhrase,
                            ruleFocusNote = currentDrill.ruleFocusNote,
                            liveTranscript = if (useLocalSpeechEval && localSpeechState.isListening) localSpeechState.partialTranscript else null,
                            onDecreaseFont = { ayahFontSizeSp = (ayahFontSizeSp - 2f).coerceAtLeast(18f) },
                            onIncreaseFont = { ayahFontSizeSp = (ayahFontSizeSp + 2f).coerceAtMost(34f) }
                        )

                        // Show Evaluation Result / Error directly below the Ayah card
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
                                TajweedErrorDiagnosticCard(
                                    message = currentEval.message,
                                    isUsingLocalMode = useLocalSpeechEval,
                                    onRetry = { onRecordButtonTap() },
                                    onSwitchToLocalEval = { switchToLocalSpeechModeAndStart() }
                                )
                            }
                            else -> Unit
                        }

                        // Step progress indicator & Drill chips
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

                        // Collapsible Rule Explanation Card (with instant TTS button right in header)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showRuleDetails = !showRuleDetails
                                            hasReviewedRule = true
                                        },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Surface(shape = RoundedCornerShape(6.dp), color = IslamicGreenLight) {
                                            Text(
                                                text = "الشرح المنهجي • ${currentLesson.category}",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = IslamicGreenPrimary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = currentLesson.title,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.5.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "الحروف / الضابط: ${currentLesson.letters}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = IslamicGoldPrimary
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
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
                                                        text = "${currentLesson.title}. لغة: ${currentLesson.linguisticDef}. اصطلاحاً: ${currentLesson.technicalDef}. ${currentLesson.detailedBreakdown}. طريقة النطق: ${currentLesson.howToPronounce}. تنبيه: ${currentLesson.commonMistake}"
                                                    )
                                                }
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("tajweed_coach_tts_explain_btn")
                                        ) {
                                            Icon(
                                                imageVector = if (isSpeakingRule) Icons.Filled.StopCircle else Icons.Filled.RecordVoiceOver,
                                                contentDescription = if (isSpeakingRule) "إيقاف الشرح الصوتي" else "سماع شرح الحكم",
                                                tint = if (isSpeakingRule) Color(0xFFB45309) else IslamicGreenPrimary
                                            )
                                        }
                                        Icon(
                                            imageVector = if (showRuleDetails) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                            contentDescription = "عرض أو إخفاء الشرح",
                                            tint = IslamicGreenPrimary
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = showRuleDetails) {
                                    val isDarkTheme = MaterialTheme.colorScheme.surface.red < 0.35f
                                    Column(
                                        modifier = Modifier.padding(top = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        // 1. التعريف لغةً واصطلاحاً
                                        if (currentLesson.linguisticDef.isNotBlank() || currentLesson.technicalDef.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("tajweed_coach_definitions_box")
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = "التعريف لغةً واصطلاحاً:",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.5.sp,
                                                        color = if (isDarkTheme) Color(0xFF6EE7B7) else IslamicGreenPrimary
                                                    )
                                                    if (currentLesson.linguisticDef.isNotBlank()) {
                                                        Text(
                                                            text = "• لغةً: ${currentLesson.linguisticDef}",
                                                            fontSize = 12.5.sp,
                                                            lineHeight = 20.sp,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                    if (currentLesson.technicalDef.isNotBlank()) {
                                                        Text(
                                                            text = "• اصطلاحاً: ${currentLesson.technicalDef}",
                                                            fontSize = 12.5.sp,
                                                            lineHeight = 20.sp,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // 2. علامته في ضبط المصحف
                                        if (currentLesson.mushafSign.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFF0F9FF),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isDarkTheme) Color(0xFF38BDF8).copy(alpha = 0.35f) else Color(0xFF0284C7).copy(alpha = 0.25f)
                                                ),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    Icon(
                                                        Icons.Filled.AutoStories,
                                                        contentDescription = null,
                                                        tint = if (isDarkTheme) Color(0xFF7DD3FC) else Color(0xFF0369A1),
                                                        modifier = Modifier
                                                            .size(18.dp)
                                                            .padding(top = 2.dp)
                                                    )
                                                    Column {
                                                        Text(
                                                            text = "علامته في ضبط المصحف:",
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 11.5.sp,
                                                            color = if (isDarkTheme) Color(0xFF7DD3FC) else Color(0xFF0369A1)
                                                        )
                                                        Spacer(modifier = Modifier.height(2.dp))
                                                        Text(
                                                            text = currentLesson.mushafSign,
                                                            fontSize = 12.sp,
                                                            lineHeight = 19.sp,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // 3. التفصيل المنهجي والأقسام والمراتب
                                        if (currentLesson.detailedBreakdown.isNotBlank()) {
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = "التفصيل المنهجي والأقسام:",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.5.sp,
                                                    color = if (isDarkTheme) Color(0xFF6EE7B7) else IslamicGreenPrimary
                                                )
                                                Text(
                                                    text = currentLesson.detailedBreakdown,
                                                    fontSize = 12.5.sp,
                                                    lineHeight = 21.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = currentLesson.explanation,
                                                fontSize = 13.sp,
                                                lineHeight = 20.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }

                                        // 4. التطبيق العملي وطريقة النطق
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = IslamicGreenPrimary.copy(alpha = if (isDarkTheme) 0.18f else 0.08f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text(
                                                    text = "كيف تنطقها عملياً؟",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = if (isDarkTheme) Color(0xFF6EE7B7) else IslamicGreenPrimary
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = currentLesson.howToPronounce,
                                                    fontSize = 12.5.sp,
                                                    lineHeight = 19.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }

                                        // 5. الشاهد من المنظومة (التحفة / الجزرية)
                                        if (currentLesson.poemVerse.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isDarkTheme) Color(0xFF2B2212) else IslamicGoldLight,
                                                border = BorderStroke(
                                                    1.dp,
                                                    IslamicGoldPrimary.copy(alpha = if (isDarkTheme) 0.45f else 0.35f)
                                                ),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp)) {
                                                    Text(
                                                        text = "الشاهد من المنظومة:",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309)
                                                    )
                                                    Spacer(modifier = Modifier.height(3.dp))
                                                    Text(
                                                        text = currentLesson.poemVerse,
                                                        fontFamily = AmiriFontFamily,
                                                        fontSize = 15.sp,
                                                        lineHeight = 24.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isDarkTheme) Color(0xFFFEF3C7) else Color(0xFF78350F)
                                                    )
                                                }
                                            }
                                        }

                                        // 6. تنبيه على خطأ شائع
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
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
                                                    text = "احذر (خطأ شائع): ${currentLesson.commonMistake}",
                                                    fontSize = 12.sp,
                                                    lineHeight = 18.sp,
                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Compact Reciter, Speed & Auto-Replay Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "القارئ المعلّم وسرعة التعليم:",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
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
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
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

                        // Quick lesson navigation bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (lessonIndex > 0) {
                                        lessonIndex -= 1
                                        drillIndex = 0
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
    }

    if (showLessonsSheet) {
        TajweedLessonsPickerSheet(
            lessons = lessons,
            currentLessonIndex = lessonIndex,
            completedLessonKeys = settings.completedLearningLessons,
            onSelectLesson = { newIndex ->
                lessonIndex = newIndex
                drillIndex = 0
                coachModeTab = 0
            },
            onDismiss = { showLessonsSheet = false }
        )
    }
}
