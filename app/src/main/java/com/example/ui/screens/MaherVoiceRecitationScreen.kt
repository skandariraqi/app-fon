package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import android.speech.SpeechRecognizer
import androidx.compose.foundation.border
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.QuranData
import com.example.service.MaherAiRecitationUiState
import com.example.service.MaherAiRecitationViewModel
import com.example.service.QuranAudioController
import com.example.service.QuranRecitationMatcher
import com.example.service.QuranVoiceRecitationController
import com.example.service.RecitationMistakeRecord
import com.example.service.RecitationMistakeType
import com.example.service.RecitationWordSlot
import com.example.service.TajweedAudioRecorder
import com.example.service.UserPreferencesRepository
import com.example.service.WordRecitationStatus
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlinx.coroutines.delay

/**
 * Flagship Maher-style Live Voice Recitation & Mistake Detection Mushaf Screen for «سَدْف».
 *
 * - Displays the exact Medina Mushaf page with hidden underline slots & ornate Ayah rosettes.
 * - Listens continuously to the user's Arabic Quran recitation via Android on-device SpeechRecognizer.
 * - Reveals each recited word live in Uthmani script, catches skipped/wrong words automatically,
 *   saves mistakes into the user's Hifz mistake marks, and lets the user hear the Sheikh's exact Ayah.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MaherVoiceRecitationScreen(
    userPrefs: UserPreferencesRepository,
    initialPage: Int = 2, // Classic Al-Baqarah page 2 default
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val settings by userPrefs.settings.collectAsState()
    val isDark = when (settings.themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    // Observe full 604-page Mushaf JSON loading reactively without wiping active recitation progress
    val isFullQuranLoaded by QuranData.fullQuranLoaded.collectAsState()
    LaunchedEffect(Unit) {
        QuranData.ensureFullQuranLoaded(context.applicationContext)
    }

    var currentPage by remember(initialPage) { mutableIntStateOf(initialPage.coerceIn(1, 604)) }
    val pageData = remember(currentPage, isFullQuranLoaded) { QuranData.getPageData(currentPage) }

    var wordSlots by remember(currentPage) {
        mutableStateOf(QuranRecitationMatcher.buildWordSlotsForPage(pageData))
    }
    var cursorIndex by remember(currentPage) { mutableIntStateOf(0) }
    var lastMatchedIndex by remember(currentPage) { mutableStateOf<Int?>(null) }
    var lastMistakeFlashMillis by remember { mutableLongStateOf(0L) }
    var isMistakeFlashing by remember { mutableStateOf(false) }
    var mistakes by remember(currentPage) { mutableStateOf<List<RecitationMistakeRecord>>(emptyList()) }
    var revealAllTemporarily by remember(currentPage) { mutableStateOf(false) }
    var elapsedSeconds by remember(currentPage) { mutableIntStateOf(0) }
    var showMistakesSheet by remember { mutableStateOf(false) }
    var showSurahPagePicker by remember { mutableStateOf(false) }
    var showDeepTajweedSheet by remember { mutableStateOf(false) }
    var selectedMistakeForQuickCard by remember { mutableStateOf<RecitationMistakeRecord?>(null) }

    // Populate slots once full Quran finishes loading ONLY if the page was empty/unstarted
    LaunchedEffect(isFullQuranLoaded, currentPage) {
        val freshSlots = QuranRecitationMatcher.buildWordSlotsForPage(pageData)
        val hasProgress = wordSlots.any { it.status != WordRecitationStatus.HIDDEN }
        if (wordSlots.isEmpty() || (!hasProgress && freshSlots.size != wordSlots.size)) {
            wordSlots = freshSlots
            cursorIndex = 0
            lastMatchedIndex = null
        }
    }

    // Clear mistake flash red dot automatically after 1.8 seconds
    LaunchedEffect(lastMistakeFlashMillis) {
        if (lastMistakeFlashMillis > 0L) {
            isMistakeFlashing = true
            delay(1800L)
            isMistakeFlashing = false
        }
    }

    // Dual Voice Recitation Engine: Live SpeechRecognizer + Gemini AI Smart Audio Mode (automatic fallback!)
    val aiRecitationViewModel: MaherAiRecitationViewModel = viewModel()
    val aiUiState by aiRecitationViewModel.uiState.collectAsState()
    val hasOnDeviceStt = remember(context) {
        runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
    }
    // Automatically default to AI Smart Mode if on-device SpeechRecognizer is unavailable
    var useAiSmartMode by remember { mutableStateOf(!hasOnDeviceStt) }
    var aiStatusNote by remember(currentPage) { mutableStateOf<String?>(null) }

    // Keep latest mutable state references accessible cleanly from SpeechRecognizer & AI callbacks
    val latestSlots by rememberUpdatedState(wordSlots)
    val latestCursor by rememberUpdatedState(cursorIndex)
    val latestMistakes by rememberUpdatedState(mistakes)
    val latestPageData by rememberUpdatedState(pageData)

    fun applySpokenHypotheses(hypotheses: List<String>, isFinal: Boolean): Boolean {
        val existingIdx = latestMistakes.map { it.globalWordIndex }.toSet()
        val outcome = QuranRecitationMatcher.alignBestHypothesis(
            slots = latestSlots,
            cursorIndex = latestCursor,
            hypotheses = hypotheses,
            isFinalResult = isFinal,
            existingMistakeWordIndices = existingIdx
        )
        if (outcome.updatedSlots != latestSlots || outcome.newCursorIndex != latestCursor) {
            wordSlots = outcome.updatedSlots
            cursorIndex = outcome.newCursorIndex
        }
        if (outcome.lastMatchedIndex != null) {
            lastMatchedIndex = outcome.lastMatchedIndex
        }
        if (outcome.newMistakes.isNotEmpty()) {
            mistakes = outcome.newMistakes + latestMistakes
            lastMistakeFlashMillis = System.currentTimeMillis()
            selectedMistakeForQuickCard = outcome.newMistakes.first()
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            // Persist caught mistakes into user's Hifz Mistake Marks automatically
            outcome.newMistakes.forEach { m ->
                val severity = if (m.mistakeType == RecitationMistakeType.WRONG_WORD) "red" else "amber"
                userPrefs.setHifzWordMistake(m.surahId, m.ayahNumber, m.wordIndexInAyah, severity)
            }
        }
        return outcome.matchedAnyWord || outcome.consumedSpokenPrefix || outcome.newMistakes.isNotEmpty()
    }

    fun submitRecordedAudioToAi(audioBytes: ByteArray) {
        val slots = latestSlots
        val startIdx = latestCursor.coerceIn(0, slots.size)
        val upcomingWindow = slots.drop(startIdx).take(45).joinToString(" ") { it.displayText }
        val surahName = latestPageData.surahs.firstOrNull()?.surah?.nameArabic ?: "القرآن الكريم"
        aiStatusNote = "جاري تحليل تلاوتك وإظهار الكلمات وتصحيح الأخطاء..."
        aiRecitationViewModel.transcribeRecitationSegment(
            audioBytes = audioBytes,
            expectedUpcomingText = upcomingWindow.ifBlank { slots.joinToString(" ") { it.displayText } },
            surahName = surahName,
            onTranscribed = { result ->
                if (!result.heardSpeech || result.literalTranscript.isBlank()) {
                    aiStatusNote = "لم يُسمع صوت تلاوة واضح في التسجيل — قرّب الميكروفون واقرأ بوضوح ثم اضغط إيقاف."
                } else {
                    val matched = applySpokenHypotheses(listOf(result.literalTranscript), isFinal = true)
                    aiStatusNote = when {
                        result.summaryNote.isNotBlank() -> "${result.summaryNote} • سُمِع: ${result.literalTranscript.take(60)}"
                        matched -> "تم كشف كلماتك تلقائياً: ${result.literalTranscript.take(60)}"
                        else -> "تم سماع: «${result.literalTranscript.take(60)}»"
                    }
                }
            }
        )
    }

    val voiceController = remember(context) {
        QuranVoiceRecitationController(
            context = context,
            onTranscriptHypotheses = { hypotheses, isFinal ->
                applySpokenHypotheses(hypotheses, isFinal)
            }
        )
    }
    val voiceState by voiceController.state.collectAsState()

    val aiAudioRecorder = remember(context) {
        TajweedAudioRecorder(
            context = context,
            onMaxDurationReached = { bytes ->
                submitRecordedAudioToAi(bytes)
            }
        )
    }
    val aiRecorderState by aiAudioRecorder.state.collectAsState()

    val isCurrentlyActiveListening = if (useAiSmartMode) aiRecorderState.isRecording else voiceState.isListening
    val liveMicAmplitude = if (useAiSmartMode) aiRecorderState.amplitude else voiceState.rmsDb

    // Auto-switch seamlessly to AI Smart Mode if on-device SpeechRecognizer reports permanently unavailable
    LaunchedEffect(voiceState.isSpeechAvailable) {
        if (!voiceState.isSpeechAvailable && !useAiSmartMode) {
            voiceController.stopListening()
            useAiSmartMode = true
            aiStatusNote = "تم التفعيل التلقائي للتسميع الذكي الدقيق (AI) — اضغط الميكروفون واقرأ ثم اضغط إيقاف"
        }
    }

    BackHandler {
        when {
            showMistakesSheet -> showMistakesSheet = false
            showSurahPagePicker -> showSurahPagePicker = false
            showDeepTajweedSheet -> showDeepTajweedSheet = false
            selectedMistakeForQuickCard != null -> selectedMistakeForQuickCard = null
            else -> {
                voiceController.stopListening()
                aiAudioRecorder.clearClip()
                aiRecitationViewModel.cancelActiveAnalysis()
                onBack()
            }
        }
    }

    DisposableEffect(voiceController, aiAudioRecorder) {
        onDispose {
            voiceController.release()
            aiAudioRecorder.release()
            aiRecitationViewModel.cancelActiveAnalysis()
        }
    }

    // Stop active listening/recording cleanly when user switches pages
    LaunchedEffect(currentPage) {
        if (voiceState.isListening) {
            voiceController.stopListening()
        }
        if (aiRecorderState.isRecording) {
            aiAudioRecorder.clearClip()
        }
        aiRecitationViewModel.cancelActiveAnalysis()
        aiStatusNote = null
    }

    // Live recitation session timer (runs in both Live & AI Smart modes)
    LaunchedEffect(isCurrentlyActiveListening, currentPage) {
        while (isCurrentlyActiveListening) {
            delay(1000L)
            elapsedSeconds += 1
        }
    }

    fun startActiveVoiceMode() {
        aiRecitationViewModel.clearError()
        if (useAiSmartMode) {
            voiceController.stopListening()
            val started = aiAudioRecorder.startRecording()
            if (started) {
                aiStatusNote = "جاري التسجيل... اقرأ آية أو أكثر ثم اضغط إيقاف لإظهار الكلمات وتصحيح الأخطاء"
            }
        } else {
            aiAudioRecorder.clearClip()
            voiceController.startListening()
        }
    }

    // Runtime RECORD_AUDIO permission launcher
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startActiveVoiceMode()
        } else {
            Toast.makeText(
                context,
                "لم يُمنح إذن الميكروفون — يمكنك النقر على أي فراغ للكشف اليدوي وتقييم حفظك",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun toggleListeningWithPermission() {
        if (useAiSmartMode) {
            if (aiUiState is MaherAiRecitationUiState.Analyzing) return
            if (aiRecorderState.isRecording) {
                val bytes = aiAudioRecorder.stopRecordingAndGetAudioBytes()
                if (bytes != null) {
                    submitRecordedAudioToAi(bytes)
                } else {
                    aiStatusNote = "التسجيل قصير جداً — اضغط الميكروفون واقرأ بصوت واضح لمدة ثانيتين على الأقل."
                }
                return
            }
        } else if (voiceState.isListening) {
            voiceController.stopListening()
            return
        }

        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            startActiveVoiceMode()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun switchRecitationMode(toAiMode: Boolean) {
        if (useAiSmartMode == toAiMode) return
        voiceController.stopListening()
        aiAudioRecorder.clearClip()
        aiRecitationViewModel.cancelActiveAnalysis()
        useAiSmartMode = toAiMode
        aiStatusNote = if (toAiMode) {
            "التسميع الذكي الدقيق (AI): اضغط الميكروفون واقرأ ثم اضغط إيقاف لتظهر كلماتك وتُلوَّن الأخطاء بالأحمر"
        } else {
            null
        }
    }

    fun revealHintWord(targetIdx: Int) {
        val slot = wordSlots.getOrNull(targetIdx) ?: return
        if (slot.status != WordRecitationStatus.HIDDEN) return
        val updated = wordSlots.toMutableList()
        updated[targetIdx] = slot.copy(status = WordRecitationStatus.PEEKED_HINT)
        wordSlots = updated
        if (targetIdx == cursorIndex) {
            var next = cursorIndex + 1
            while (next < updated.size && updated[next].status != WordRecitationStatus.HIDDEN) next++
            cursorIndex = next
        }
        val alreadyLogged = mistakes.any { it.globalWordIndex == targetIdx }
        if (!alreadyLogged) {
            val hintRecord = RecitationMistakeRecord(
                id = "h_${slot.surahId}_${slot.ayahNumber}_${slot.wordIndexInAyah}_$targetIdx",
                globalWordIndex = targetIdx,
                surahId = slot.surahId,
                surahName = slot.surahName,
                ayahNumber = slot.ayahNumber,
                wordIndexInAyah = slot.wordIndexInAyah,
                expectedWord = slot.displayText,
                heardText = "طلب تلميح / كشف كلمة",
                mistakeType = RecitationMistakeType.HESITATION_HINT
            )
            mistakes = listOf(hintRecord) + mistakes
            userPrefs.setHifzWordMistake(slot.surahId, slot.ayahNumber, slot.wordIndexInAyah, "amber")
        }
    }

    fun revealCurrentAyahHint() {
        val currentSlot = wordSlots.getOrNull(cursorIndex) ?: return
        val targetSurahId = currentSlot.surahId
        val targetAyahNum = currentSlot.ayahNumber
        val updated = wordSlots.toMutableList()
        val newMistakes = mutableListOf<RecitationMistakeRecord>()
        var revealedAny = false
        for (idx in cursorIndex until updated.size) {
            val s = updated[idx]
            if (s.surahId != targetSurahId || s.ayahNumber != targetAyahNum) break
            if (s.status == WordRecitationStatus.HIDDEN) {
                updated[idx] = s.copy(status = WordRecitationStatus.PEEKED_HINT)
                revealedAny = true
                if (mistakes.none { it.globalWordIndex == idx }) {
                    newMistakes.add(
                        RecitationMistakeRecord(
                            id = "ha_${s.surahId}_${s.ayahNumber}_${s.wordIndexInAyah}_$idx",
                            globalWordIndex = idx,
                            surahId = s.surahId,
                            surahName = s.surahName,
                            ayahNumber = s.ayahNumber,
                            wordIndexInAyah = s.wordIndexInAyah,
                            expectedWord = s.displayText,
                            heardText = "طلب كشف الآية كاملة",
                            mistakeType = RecitationMistakeType.HESITATION_HINT
                        )
                    )
                    userPrefs.setHifzWordMistake(s.surahId, s.ayahNumber, s.wordIndexInAyah, "amber")
                }
            }
        }
        if (revealedAny) {
            wordSlots = updated
            var next = cursorIndex
            while (next < updated.size && updated[next].status != WordRecitationStatus.HIDDEN) next++
            cursorIndex = next
            if (newMistakes.isNotEmpty()) {
                mistakes = newMistakes.reversed() + mistakes
            }
        }
    }

    fun restartCurrentPage() {
        voiceController.stopListening()
        aiAudioRecorder.clearClip()
        aiRecitationViewModel.cancelActiveAnalysis()
        wordSlots = QuranRecitationMatcher.buildWordSlotsForPage(pageData)
        cursorIndex = 0
        lastMatchedIndex = null
        mistakes = emptyList()
        elapsedSeconds = 0
        revealAllTemporarily = false
        selectedMistakeForQuickCard = null
        aiStatusNote = null
    }

    // Derived progress metrics
    val totalWords = wordSlots.size.coerceAtLeast(1)
    val recitedCount = wordSlots.count { it.status != WordRecitationStatus.HIDDEN }
    val correctCount = wordSlots.count { it.status == WordRecitationStatus.REVEALED_CORRECT }
    val accuracyPercent = if (recitedCount == 0) 100 else ((correctCount * 100) / recitedCount).coerceIn(0, 100)
    val isPageCompleted = wordSlots.isNotEmpty() && recitedCount == wordSlots.size

    var recordedCompletionPage by remember(currentPage) { mutableStateOf(false) }
    LaunchedEffect(isPageCompleted, currentPage) {
        if (isPageCompleted && !recordedCompletionPage) {
            recordedCompletionPage = true
            userPrefs.recordMaherPageCompleted(accuracyPercent)
        } else if (!isPageCompleted) {
            recordedCompletionPage = false
        }
    }

    val paperBg = if (isDark) Color(0xFF111417) else Color(0xFFFCFBF8)
    val inkColor = if (isDark) Color(0xFFF3EFE8) else Color(0xFF1E1B24)
    val mutedSlate = if (isDark) Color(0xFF9E9AB0) else Color(0xFF6B657B)
    val underlineSlotColor = if (isDark) Color(0xFF4C4960) else Color(0xFFC9C4D8)
    val activeSlotColor = if (isDark) IslamicGoldPrimary else Color(0xFF7B6EA6)
    val pillBg = if (isDark) Color(0xFF1E2028) else Color(0xFFF2EFF7)
    val primaryDockAccent = if (isDark) Color(0xFF8C7DBB) else Color(0xFF6E6293)

    val primarySurah = pageData.surahs.firstOrNull()?.surah ?: QuranData.surahs.first()
    val hizbEighth = ((currentPage - 1) % 8) + 1

    Scaffold(
        containerColor = paperBg,
        topBar = {
            // Minimalist Maher-style Mushaf Top Header
            Surface(color = paperBg) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Start (Right in RTL): Back button + Surah Name & Ayah Count
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1.2f)
                    ) {
                        IconButton(
                            onClick = {
                                voiceController.stopListening()
                                aiAudioRecorder.clearClip()
                                aiRecitationViewModel.cancelActiveAnalysis()
                                onBack()
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("maher_back_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "رجوع",
                                tint = inkColor,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showSurahPagePicker = true }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("maher_surah_picker_btn")
                        ) {
                            Text(
                                text = "${toArabicDigits(primarySurah.id)} ${primarySurah.nameArabic} (${toArabicDigits(primarySurah.ayahCount)})",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = inkColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Center: Mushaf Page Number with Prev/Next arrows
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        IconButton(
                            onClick = { if (currentPage > 1) currentPage-- },
                            enabled = currentPage > 1,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Filled.ChevronRight,
                                contentDescription = "الصفحة السابقة",
                                tint = if (currentPage > 1) mutedSlate else mutedSlate.copy(alpha = 0.25f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = toArabicDigits(currentPage),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = inkColor,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showSurahPagePicker = true }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        IconButton(
                            onClick = { if (currentPage < 604) currentPage++ },
                            enabled = currentPage < 604,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Filled.ChevronLeft,
                                contentDescription = "الصفحة التالية",
                                tint = if (currentPage < 604) mutedSlate else mutedSlate.copy(alpha = 0.25f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // End (Left in RTL): Juz & Hizb + Live Green Listening Dot
                    Row(
                        modifier = Modifier.weight(1.0f),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "الجزء ${toArabicDigits(pageData.juz)} (${toArabicDigits(hizbEighth)}/٨)",
                            fontSize = 12.sp,
                            color = mutedSlate,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = {
                                voiceController.stopListening()
                                aiAudioRecorder.clearClip()
                                aiRecitationViewModel.cancelActiveAnalysis()
                                showDeepTajweedSheet = true
                            },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("maher_deep_tajweed_btn")
                        ) {
                            Icon(
                                Icons.Filled.RecordVoiceOver,
                                contentDescription = "فحص تجويدي عميق لهذه الصفحة",
                                tint = primaryDockAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        if (isCurrentlyActiveListening) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF22C55E))
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            // Signature Maher Bottom Control Dock
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(paperBg)
                    .navigationBarsPadding()
            ) {
                // Live status / AI analysis strip + One-tap fallback banner if Live STT stalls
                val showStallSwitchBanner = !useAiSmartMode && (
                    voiceState.speechEngineStalled ||
                        (voiceState.isListening && elapsedSeconds >= 7 && recitedCount == 0 && voiceState.partialTranscript.isBlank())
                    )
                AnimatedVisibility(visible = showStallSwitchBanner) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDark) Color(0xFF132E22) else IslamicGreenLight,
                        border = BorderStroke(1.dp, IslamicGreenPrimary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .clickable { switchRecitationMode(toAiMode = true) }
                            .testTag("maher_switch_to_ai_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = IslamicGreenPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "محرك الصوت المباشر بطيء هنا؟ اضغط للتحويل للتسميع الذكي الدقيق (AI)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGreenPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Filled.ChevronLeft,
                                contentDescription = null,
                                tint = IslamicGreenPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                val activeStatusBannerText = when {
                    aiUiState is MaherAiRecitationUiState.Analyzing ->
                        "جاري تحليل صوتك بالذكاء الاصطناعي وإظهار الكلمات..."
                    aiUiState is MaherAiRecitationUiState.Error ->
                        (aiUiState as MaherAiRecitationUiState.Error).message
                    useAiSmartMode ->
                        aiRecorderState.errorMessage ?: aiStatusNote
                    else ->
                        voiceState.partialTranscript.ifBlank { voiceState.statusMessage }
                }

                AnimatedVisibility(visible = isCurrentlyActiveListening || !activeStatusBannerText.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (aiUiState is MaherAiRecitationUiState.Analyzing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = IslamicGreenPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = activeStatusBannerText ?: "ابدأ التلاوة بصوت واضح...",
                            fontSize = 12.sp,
                            color = if (aiUiState is MaherAiRecitationUiState.Error) Color(0xFFDC2626) else mutedSlate,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (cursorIndex < wordSlots.size) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = IslamicGreenLight.copy(alpha = if (isDark) 0.2f else 0.7f),
                                    modifier = Modifier
                                        .clickable { revealHintWord(cursorIndex) }
                                        .testTag("maher_hint_word_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.Lightbulb,
                                            contentDescription = null,
                                            tint = IslamicGreenPrimary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "تلميح كلمة",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGreenPrimary
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = IslamicGoldPrimary.copy(alpha = if (isDark) 0.2f else 0.16f),
                                    modifier = Modifier
                                        .clickable { revealCurrentAyahHint() }
                                        .testTag("maher_hint_ayah_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.Visibility,
                                            contentDescription = null,
                                            tint = IslamicGoldPrimary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "كشف الآية",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGoldPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Centered subtle pulse dot above mic (exact Maher visual signature)
                val dotColor by animateColorAsState(
                    targetValue = when {
                        isMistakeFlashing -> Color(0xFFEF4444)
                        aiUiState is MaherAiRecitationUiState.Analyzing -> IslamicGoldPrimary
                        isCurrentlyActiveListening -> Color(0xFF22C55E)
                        else -> Color.Transparent
                    },
                    label = "maher_pulse_dot"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                // 5-Control Signature Maher Bottom Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1. Live Timer Pill (Rightmost in RTL)
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = pillBg,
                        modifier = Modifier.height(44.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val mins = elapsedSeconds / 60
                            val secs = elapsedSeconds % 60
                            val formatted = "${toArabicDigits(mins).padStart(2, '٠')} : ${toArabicDigits(secs).padStart(2, '٠')}"
                            Text(
                                text = formatted,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = inkColor
                            )
                        }
                    }

                    // 2. Restart Page Button
                    Surface(
                        shape = CircleShape,
                        color = paperBg,
                        border = BorderStroke(1.dp, underlineSlotColor),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { restartCurrentPage() }
                            .testTag("maher_restart_page_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = "إعادة تسميع الصفحة",
                                tint = inkColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // 3. Prominent Center Mic / Stop Recording Button with Voice-Amplitude Halo
                    val micScale by animateFloatAsState(
                        targetValue = if (isCurrentlyActiveListening) 1f + (liveMicAmplitude * 0.16f) else 1f,
                        animationSpec = spring(stiffness = 380f),
                        label = "mic_halo_scale"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(74.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .scale(micScale)
                                .clip(CircleShape)
                                .background(
                                    if (isCurrentlyActiveListening) Color(0xFFDC2626).copy(alpha = 0.20f)
                                    else IslamicGreenPrimary.copy(alpha = 0.14f)
                                )
                        )
                        Surface(
                            shape = CircleShape,
                            color = when {
                                aiUiState is MaherAiRecitationUiState.Analyzing -> IslamicGoldPrimary
                                isCurrentlyActiveListening -> Color(0xFFDC2626)
                                else -> IslamicGreenPrimary
                            },
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .clickable { toggleListeningWithPermission() }
                                .testTag("maher_mic_toggle_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (aiUiState is MaherAiRecitationUiState.Analyzing) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(24.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isCurrentlyActiveListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                        contentDescription = if (isCurrentlyActiveListening) "إيقاف التسميع وتحليل القراءة" else "بدء التسميع الصوتي",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 4. Hide / Reveal All Toggle Button
                    Surface(
                        shape = CircleShape,
                        color = if (revealAllTemporarily) IslamicGreenLight else paperBg,
                        border = BorderStroke(
                            1.2.dp,
                            if (revealAllTemporarily) IslamicGreenPrimary else underlineSlotColor
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { revealAllTemporarily = !revealAllTemporarily }
                            .testTag("maher_toggle_visibility_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (revealAllTemporarily) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = if (revealAllTemporarily) "إخفاء الآيات" else "إظهار الآيات مؤقتاً",
                                tint = if (revealAllTemporarily) IslamicGreenPrimary else inkColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // 5. «الأخطاء» Mistakes Pill Button with Badge
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = if (mistakes.isNotEmpty()) Color(0xFFFEE2E2) else paperBg,
                        border = BorderStroke(
                            1.dp,
                            if (mistakes.isNotEmpty()) Color(0xFFEF4444).copy(alpha = 0.55f) else underlineSlotColor
                        ),
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { showMistakesSheet = true }
                            .testTag("maher_mistakes_pill_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "الأخطاء",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (mistakes.isNotEmpty()) Color(0xFFB91C1C) else inkColor
                            )
                            if (mistakes.isNotEmpty()) {
                                Surface(shape = CircleShape, color = Color(0xFFDC2626)) {
                                    Text(
                                        text = toArabicDigits(mistakes.size),
                                        color = Color.White,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Compact Recitation Engine Selector (Live Instant vs AI Smart Accurate) + Color Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !useAiSmartMode,
                    onClick = { switchRecitationMode(toAiMode = false) },
                    label = {
                        Text(
                            text = "تسميع مباشر فوري",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    modifier = Modifier.testTag("maher_mode_live_chip")
                )
                FilterChip(
                    selected = useAiSmartMode,
                    onClick = { switchRecitationMode(toAiMode = true) },
                    label = {
                        Text(
                            text = "تسميع ذكي دقيق (AI)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    modifier = Modifier.testTag("maher_mode_ai_chip")
                )
            }

            // Ultra-compact Color Legend so user instantly distinguishes Correct (Green), Mistake (Red), Hint (Amber)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF15803D)))
                    Text("صحيح تلقائي", fontSize = 10.5.sp, color = mutedSlate)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFDC2626)))
                    Text("خطأ قراءة", fontSize = 10.5.sp, color = Color(0xFFDC2626), fontWeight = FontWeight.SemiBold)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFD97706)))
                    Text("تلميح يدوي", fontSize = 10.5.sp, color = mutedSlate)
                }
            }

            // Quick Correction Toast Card when a mistake is detected or tapped
            AnimatedVisibility(visible = selectedMistakeForQuickCard != null) {
                selectedMistakeForQuickCard?.let { m ->
                    val isWrongOrSkipped = m.mistakeType != RecitationMistakeType.HESITATION_HINT
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDark) Color(0xFF2B1D1E) else Color(0xFFFFF1F2),
                        border = BorderStroke(1.2.dp, Color(0xFFEF4444).copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${m.mistakeType.labelArabic} • آية ${toArabicDigits(m.ayahNumber)}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFDC2626)
                                )
                                Text(
                                    text = "الكلمة الصحيحة: «${m.expectedWord}»",
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = inkColor
                                )
                                if (isWrongOrSkipped && m.heardText.isNotBlank()) {
                                    Text(
                                        text = "ما سُمِع منك: «${m.heardText}»",
                                        fontSize = 11.5.sp,
                                        color = Color(0xFFB91C1C),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = {
                                    val surah = QuranData.surahs.find { it.id == m.surahId }
                                    if (surah != null) {
                                        voiceController.stopListening()
                                        aiAudioRecorder.clearClip()
                                        QuranAudioController.getInstance().playSingleAyahOnce(surah, m.ayahNumber)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = IslamicGreenLight,
                                    contentColor = IslamicGreenPrimary
                                )
                            ) {
                                Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("تصحيح بالصوت", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            IconButton(
                                onClick = { selectedMistakeForQuickCard = null },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "إغلاق", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Render each Surah section appearing on this Medina Mushaf Page
            val slotsBySurah = remember(wordSlots) { wordSlots.groupBy { it.surahId } }

            pageData.surahs.forEach { surahOnPage ->
                val surah = surahOnPage.surah
                if (surahOnPage.isStartingOnThisPage) {
                    Spacer(modifier = Modifier.height(6.dp))
                    MaherSurahCartouche(
                        surahNameArabic = surah.nameArabic,
                        isDark = isDark
                    )
                    if (surah.id != 1 && surah.id != 9) {
                        Text(
                            text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                            fontFamily = AmiriFontFamily,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Normal,
                            color = inkColor,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
                        )
                    }
                }

                val surahSlots = slotsBySurah[surah.id].orEmpty()

                // Flowing Mushaf Page Lines with Hidden Underlines + Ornate Ayah Rosettes
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    surahSlots.forEach { slot: RecitationWordSlot ->
                        val isCursor = slot.globalIndex == cursorIndex
                        val isLatestMatched = slot.globalIndex == lastMatchedIndex
                        val showWord = revealAllTemporarily || slot.status != WordRecitationStatus.HIDDEN

                        MaherWordSlotItem(
                            slot = slot,
                            showWord = showWord,
                            isCursor = isCursor,
                            isLatestMatched = isLatestMatched,
                            inkColor = inkColor,
                            underlineColor = if (isCursor) activeSlotColor else underlineSlotColor,
                            isDark = isDark,
                            onTap = {
                                if (!showWord) {
                                    revealHintWord(slot.globalIndex)
                                } else if (slot.status == WordRecitationStatus.REVEALED_MISTAKE ||
                                    slot.status == WordRecitationStatus.PEEKED_HINT
                                ) {
                                    selectedMistakeForQuickCard = mistakes.find { it.globalWordIndex == slot.globalIndex }
                                }
                            }
                        )

                        if (slot.isEndOfAyah) {
                            MaherAyahRosette(
                                ayahNumber = slot.ayahNumber,
                                isHighlighted = isLatestMatched || (slot.status == WordRecitationStatus.REVEALED_CORRECT && slot.globalIndex == cursorIndex - 1),
                                isDark = isDark
                            )
                        }
                    }
                }
            }

            // Completion Celebration Card when the whole page is recited
            AnimatedVisibility(visible = isPageCompleted) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDark) Color(0xFF132A20) else IslamicGreenLight.copy(alpha = 0.75f)
                    ),
                    border = BorderStroke(1.2.dp, IslamicGreenPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .testTag("maher_page_completed_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = IslamicGoldPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "أحسنت! أتممت تسميع الصفحة ${toArabicDigits(currentPage)} بنجاح",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = IslamicGreenPrimary,
                            textAlign = TextAlign.Center
                        )
                        val mins = elapsedSeconds / 60
                        val secs = elapsedSeconds % 60
                        Text(
                            text = "نسبة الإتقان: ${toArabicDigits(accuracyPercent)}% • الأخطاء: ${toArabicDigits(mistakes.size)} • المدة: ${toArabicDigits(mins)}:${toArabicDigits(secs).padStart(2, '٠')}",
                            fontSize = 12.5.sp,
                            color = inkColor.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "إجمالي الصفحات المُسمَّعة: ${toArabicDigits(settings.maherSessionsCompleted)} • أعلى دقة: ${toArabicDigits(settings.maherBestAccuracy)}%",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IslamicGreenPrimary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            OutlinedButton(
                                onClick = { restartCurrentPage() },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("إعادة الصفحة", fontWeight = FontWeight.Bold)
                            }
                            if (currentPage < 604) {
                                Button(
                                    onClick = { currentPage++ },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                                ) {
                                    Text("الصفحة التالية", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Helpful first-time hint before recording starts
            if (!isCurrentlyActiveListening && recitedCount == 0 && !revealAllTemporarily) {
                Text(
                    text = if (useAiSmartMode) {
                        "اضغط زر الميكروفون واقرأ آية أو أكثر، ثم اضغط إيقاف — ستظهر الكلمات الصحيحة تلقائياً بالأخضر وتُلوَّن الأخطاء بالأحمر مع تسجيلها في قائمة الأخطاء."
                    } else {
                        "اضغط زر الميكروفون بالأسفل وابدأ التلاوة — ستظهر الكلمات تلقائياً بالأخضر مع صوتك وتُبرَز أي كلمة أخطأت فيها بالأحمر فوراً."
                    },
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = mutedSlate,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 14.dp, start = 12.dp, end = 12.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showMistakesSheet) {
        MaherMistakesBottomSheet(
            mistakes = mistakes,
            totalRecitedWords = recitedCount,
            accuracyPercent = accuracyPercent,
            onListenToAyah = { surahId, ayahNum ->
                val surah = QuranData.surahs.find { it.id == surahId }
                if (surah != null) {
                    voiceController.stopListening()
                    aiAudioRecorder.clearClip()
                    QuranAudioController.getInstance().playSingleAyahOnce(surah, ayahNum)
                    Toast.makeText(
                        context,
                        "جاري تشغيل تلاوة سورة ${surah.nameArabic} آية ${toArabicDigits(ayahNum)}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onClearMistakes = {
                // Also clear persisted Hifz mistake marks for this page and reset red/amber slots
                mistakes.forEach { m ->
                    userPrefs.setHifzWordMistake(m.surahId, m.ayahNumber, m.wordIndexInAyah, null)
                }
                wordSlots = wordSlots.map { slot ->
                    if (slot.status == WordRecitationStatus.REVEALED_MISTAKE || slot.status == WordRecitationStatus.PEEKED_HINT) {
                        slot.copy(status = WordRecitationStatus.REVEALED_CORRECT)
                    } else {
                        slot
                    }
                }
                mistakes = emptyList()
                selectedMistakeForQuickCard = null
            },
            onDismiss = { showMistakesSheet = false }
        )
    }

    if (showDeepTajweedSheet) {
        MaherDeepTajweedSheet(
            pageData = pageData,
            onDismiss = { showDeepTajweedSheet = false }
        )
    }

    if (showSurahPagePicker) {
        MaherSurahAndPagePickerDialog(
            currentPage = currentPage,
            onSelectPage = { p -> currentPage = p },
            onDismiss = { showSurahPagePicker = false }
        )
    }
}

@Composable
private fun MaherWordSlotItem(
    slot: RecitationWordSlot,
    showWord: Boolean,
    isCursor: Boolean,
    isLatestMatched: Boolean,
    inkColor: Color,
    underlineColor: Color,
    isDark: Boolean,
    onTap: () -> Unit
) {
    val estimatedWidthDp = (slot.normalizedText.length.coerceIn(2, 9) * 11 + 14).dp

    val bgColor = when {
        !showWord -> Color.Transparent
        slot.status == WordRecitationStatus.REVEALED_MISTAKE ->
            if (isDark) Color(0xFF4C1D24) else Color(0xFFFEE2E2)
        slot.status == WordRecitationStatus.PEEKED_HINT ->
            if (isDark) Color(0xFF3A2E14) else Color(0xFFFEF3C7)
        slot.status == WordRecitationStatus.REVEALED_CORRECT && isLatestMatched ->
            if (isDark) Color(0xFF14452F) else Color(0xFFBBF7D0)
        slot.status == WordRecitationStatus.REVEALED_CORRECT ->
            if (isDark) Color(0xFF112C20) else Color(0xFFDCFCE7)
        else -> Color.Transparent
    }

    val borderStroke = when {
        !showWord -> null
        slot.status == WordRecitationStatus.REVEALED_MISTAKE ->
            BorderStroke(1.3.dp, Color(0xFFEF4444))
        slot.status == WordRecitationStatus.PEEKED_HINT ->
            BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.7f))
        slot.status == WordRecitationStatus.REVEALED_CORRECT && isLatestMatched ->
            BorderStroke(1.2.dp, Color(0xFF15803D))
        else -> null
    }

    val textColor = when {
        slot.status == WordRecitationStatus.REVEALED_MISTAKE ->
            if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)
        slot.status == WordRecitationStatus.PEEKED_HINT ->
            if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
        slot.status == WordRecitationStatus.REVEALED_CORRECT ->
            if (isDark) Color(0xFF86EFAC) else Color(0xFF14532D)
        else -> inkColor
    }

    Box(
        modifier = Modifier
            .heightIn(min = 38.dp)
            .widthIn(min = estimatedWidthDp)
            .clip(RoundedCornerShape(9.dp))
            .background(bgColor)
            .then(
                if (borderStroke != null) Modifier.border(borderStroke, RoundedCornerShape(9.dp))
                else Modifier
            )
            .clickable(onClick = onTap)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        if (showWord) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = slot.displayText,
                    fontFamily = AmiriFontFamily,
                    fontSize = 23.sp,
                    fontWeight = if (slot.status == WordRecitationStatus.REVEALED_MISTAKE) FontWeight.Bold else FontWeight.Normal,
                    color = textColor,
                    maxLines = 1
                )
                if (slot.status == WordRecitationStatus.REVEALED_MISTAKE ||
                    slot.status == WordRecitationStatus.PEEKED_HINT
                ) {
                    Box(
                        modifier = Modifier
                            .width(estimatedWidthDp - 8.dp)
                            .height(2.5.dp)
                            .background(
                                if (slot.status == WordRecitationStatus.REVEALED_MISTAKE) Color(0xFFEF4444)
                                else Color(0xFFF59E0B),
                                RoundedCornerShape(2.dp)
                            )
                    )
                }
            }
        } else {
            // Classic Maher clean blank underline slot
            Box(
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .width(estimatedWidthDp)
                    .height(if (isCursor) 3.dp else 2.2.dp)
                    .background(underlineColor, RoundedCornerShape(2.dp))
            )
        }
    }
}
