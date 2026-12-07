package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.*
import com.example.service.SadafRemoteConfigStore
import com.example.service.UserPreferencesRepository
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.SadafErrorContainer
import com.example.ui.theme.SadafOnErrorContainer
import kotlinx.coroutines.delay

private enum class QuizPhase { LOBBY, PLAYING, RESULT }

@Composable
fun IslamicQuizGameDialog(
    userPrefs: UserPreferencesRepository? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val soundPlayer = remember { QuizSoundPlayer() }
    DisposableEffect(Unit) { onDispose { soundPlayer.release() } }

    // Persistent profile stats with in-memory fallback
    val prefsState = userPrefs?.settings?.collectAsState()
    var localXp by remember { mutableIntStateOf(0) }
    var localHighScore by remember { mutableIntStateOf(0) }
    var localBestStreak by remember { mutableIntStateOf(0) }
    var localSoundEnabled by remember { mutableStateOf(true) }

    val totalXp = prefsState?.value?.quizTotalXp ?: localXp
    val highScore = prefsState?.value?.quizHighScore ?: localHighScore
    val bestStreak = prefsState?.value?.quizBestStreak ?: localBestStreak
    val soundEnabled = prefsState?.value?.quizSoundEnabled ?: localSoundEnabled

    val toggleSound: () -> Unit = {
        val next = !soundEnabled
        if (userPrefs != null) userPrefs.setQuizSoundEnabled(next) else localSoundEnabled = next
    }

    val allSciences = remember {
        listOf(
            "اختبار شامل",
            "التوحيد والعقيدة",
            "الفقه الميسر",
            "الحديث ومصطلحه",
            "أحكام التلاوة والتجويد",
            "علوم القرآن والأصول",
            "السيرة والتزكية",
            "الأنبياء والأقوام",
            "الصحابة والتابعون",
            "فتاوى معاصرة"
        )
    }
    val difficulties = remember { listOf("الكل", "سهل", "متوسط", "متقدم") }

    // Lobby choices
    var phase by remember { mutableStateOf(QuizPhase.LOBBY) }
    var selectedMode by remember { mutableStateOf(QuizGameMode.CLASSIC) }
    var selectedScience by remember { mutableStateOf("اختبار شامل") }
    var selectedDifficulty by remember { mutableStateOf("الكل") }

    val remoteQuizQuestions by SadafRemoteConfigStore.remoteQuizQuestions.collectAsState()
    val fullQuizBank = remember(remoteQuizQuestions) {
        SeerahAndTazkiyahData.quizQuestions + remoteQuizQuestions
    }

    val matchingPool = remember(selectedScience, selectedDifficulty, fullQuizBank) {
        fullQuizBank.filter { q ->
            val matchSci = selectedScience == "اختبار شامل" || q.science == selectedScience
            val matchDiff = selectedDifficulty == "الكل" || q.difficulty == selectedDifficulty
            matchSci && matchDiff
        }
    }

    // Active game session state
    var sessionQuestions by remember { mutableStateOf<List<LibraryQuizQuestion>>(emptyList()) }
    var reserveQuestions by remember { mutableStateOf<List<LibraryQuizQuestion>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var selectedOption by remember { mutableStateOf<Int?>(null) }
    var timedOut by remember { mutableStateOf(false) }

    var sessionScore by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var answeredCount by remember { mutableIntStateOf(0) }
    var currentStreak by remember { mutableIntStateOf(0) }
    var sessionBestStreak by remember { mutableIntStateOf(0) }
    var livesRemaining by remember { mutableIntStateOf(3) }
    var lastEarnedPoints by remember { mutableIntStateOf(0) }
    var showPointsPopup by remember { mutableStateOf(false) }
    var previousHighScoreSnapshot by remember { mutableIntStateOf(0) }
    var missedQuestions by remember { mutableStateOf<List<LibraryQuizQuestion>>(emptyList()) }

    // Timer & Lifelines
    val maxSeconds = 20
    var remainingSeconds by remember { mutableIntStateOf(maxSeconds) }
    var isTimerFrozen by remember { mutableStateOf(false) }
    var usedFiftyFifty by remember { mutableStateOf(false) }
    var usedFreeze by remember { mutableStateOf(false) }
    var usedSkip by remember { mutableStateOf(false) }
    var eliminatedIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }

    fun finishSession() {
        soundPlayer.playVictory(soundEnabled)
        if (userPrefs != null) {
            userPrefs.recordQuizSession(
                xpEarned = sessionScore,
                sessionScore = sessionScore,
                sessionBestStreak = sessionBestStreak,
                correctAnswers = correctCount
            )
        } else {
            localXp += sessionScore
            localHighScore = maxOf(localHighScore, sessionScore)
            localBestStreak = maxOf(localBestStreak, sessionBestStreak)
        }
        phase = QuizPhase.RESULT
    }

    fun startNewRound() {
        val basePool = matchingPool.ifEmpty { fullQuizBank }.shuffled()
        val takeCount = selectedMode.maxQuestions.coerceAtMost(basePool.size)
        sessionQuestions = basePool.take(takeCount)
        reserveQuestions = basePool.drop(takeCount)
        currentIndex = 0
        selectedOption = null
        timedOut = false
        sessionScore = 0
        correctCount = 0
        answeredCount = 0
        currentStreak = 0
        sessionBestStreak = 0
        livesRemaining = selectedMode.lives
        lastEarnedPoints = 0
        showPointsPopup = false
        previousHighScoreSnapshot = highScore
        missedQuestions = emptyList()
        remainingSeconds = maxSeconds
        isTimerFrozen = false
        usedFiftyFifty = false
        usedFreeze = false
        usedSkip = false
        eliminatedIndices = emptySet()
        phase = QuizPhase.PLAYING
    }

    // Countdown Timer Effect during active gameplay
    LaunchedEffect(phase, currentIndex, selectedOption, timedOut, isTimerFrozen, selectedMode) {
        if (phase == QuizPhase.PLAYING && selectedMode.timed && selectedOption == null && !timedOut && !isTimerFrozen) {
            while (remainingSeconds > 0) {
                delay(1000L)
                remainingSeconds--
            }
            // Time's up!
            timedOut = true
            answeredCount++
            currentStreak = 0
            livesRemaining = (livesRemaining - 1).coerceAtLeast(0)
            sessionQuestions.getOrNull(currentIndex)?.let { q ->
                missedQuestions = missedQuestions + q
            }
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            soundPlayer.playWrong(soundEnabled)
        }
    }

    // Auto-hide floating +XP popup
    LaunchedEffect(showPointsPopup) {
        if (showPointsPopup) {
            delay(1300L)
            showPointsPopup = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.91f)
                .testTag("islamic_quiz_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Emerald-Gold Header Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(listOf(Color(0xFF063720), IslamicGreenPrimary, Color(0xFF0F5132)))
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.EmojiEvents,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "مسابقة المعرفة الإسلامية",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${fullQuizBank.size} سؤالاً مؤصلاً بالدليل الشرعي",
                                    color = Color(0xFFD1FAE5),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = toggleSound,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("quiz_sound_toggle")
                            ) {
                                Icon(
                                    imageVector = if (soundEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                                    contentDescription = if (soundEnabled) "كتم الصوت" else "تفعيل الصوت",
                                    tint = Color(0xFFFDE68A)
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = Color.White)
                            }
                        }
                    }
                }

                // Animated Phase Router
                AnimatedContent(
                    targetState = phase,
                    modifier = Modifier.weight(1f),
                    transitionSpec = {
                        (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260))) togetherWith
                            fadeOut(tween(180))
                    },
                    label = "quiz_phase"
                ) { activePhase ->
                    when (activePhase) {
                        QuizPhase.LOBBY -> {
                            QuizLobbyContent(
                                totalXp = totalXp,
                                highScore = highScore,
                                bestStreak = bestStreak,
                                selectedMode = selectedMode,
                                onSelectMode = { selectedMode = it },
                                allSciences = allSciences,
                                selectedScience = selectedScience,
                                onSelectScience = { selectedScience = it },
                                difficulties = difficulties,
                                selectedDifficulty = selectedDifficulty,
                                onSelectDifficulty = { selectedDifficulty = it },
                                availableCount = matchingPool.size,
                                fullQuizBank = fullQuizBank,
                                onStartGame = { startNewRound() }
                            )
                        }

                        QuizPhase.PLAYING -> {
                            val currentQuestion = sessionQuestions.getOrNull(currentIndex)
                            if (currentQuestion == null) {
                                LaunchedEffect(Unit) { finishSession() }
                            } else {
                                val isAnswered = selectedOption != null || timedOut
                                val animatedScore by animateIntAsState(
                                    targetValue = sessionScore,
                                    animationSpec = tween(420),
                                    label = "hud_score"
                                )

                                Column(modifier = Modifier.fillMaxSize()) {
                                    // Live Game HUD Strip
                                    Surface(
                                        color = Color(0xFF0A3D23),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Hearts (Lives)
                                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                repeat(selectedMode.lives) { idx ->
                                                    val alive = idx < livesRemaining
                                                    val heartScale by animateFloatAsState(
                                                        targetValue = if (alive) 1f else 0.7f,
                                                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                                        label = "heart_$idx"
                                                    )
                                                    Icon(
                                                        imageVector = if (alive) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                                        contentDescription = null,
                                                        tint = if (alive) Color(0xFFFB7185) else Color.White.copy(alpha = 0.3f),
                                                        modifier = Modifier
                                                            .size(22.dp)
                                                            .scale(heartScale)
                                                    )
                                                }
                                            }

                                            // Center Circular Timer (if timed) or Study badge
                                            if (selectedMode.timed) {
                                                CircularCountdownTimer(
                                                    remainingSeconds = remainingSeconds,
                                                    totalSeconds = maxSeconds,
                                                    isFrozen = isTimerFrozen
                                                )
                                            } else {
                                                Surface(
                                                    color = Color.White.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Text(
                                                        text = "مراجعة هادئة",
                                                        color = Color(0xFFD1FAE5),
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                    )
                                                }
                                            }

                                            // Score & Streak Pill
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "$animatedScore نقطة",
                                                    color = Color(0xFFFDE68A),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 15.sp
                                                )
                                                AnimatedVisibility(visible = currentStreak >= 2) {
                                                    Text(
                                                        text = "🔥 سلسلة x$currentStreak",
                                                        color = Color(0xFFFDBA74),
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 11.5.sp
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Smooth Progress Bar
                                    val progress by animateFloatAsState(
                                        targetValue = (currentIndex + 1f) / sessionQuestions.size.coerceAtLeast(1).toFloat(),
                                        animationSpec = tween(350),
                                        label = "q_progress"
                                    )
                                    LinearProgressIndicator(
                                        progress = progress,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp),
                                        color = IslamicGoldPrimary,
                                        trackColor = IslamicGreenLight
                                    )

                                    // Lifelines Bar (50:50 • Freeze • Skip)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        LifelineChip(
                                            label = "50:50",
                                            icon = Icons.Filled.Filter2,
                                            enabled = !usedFiftyFifty && !isAnswered,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("lifeline_5050"),
                                            onClick = {
                                                usedFiftyFifty = true
                                                eliminatedIndices = QuizGameEngine.selectFiftyFiftyEliminations(
                                                    currentQuestion.options.size,
                                                    currentQuestion.correctIndex
                                                )
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                soundPlayer.playLifeline(soundEnabled)
                                            }
                                        )
                                        if (selectedMode.timed) {
                                            LifelineChip(
                                                label = "تجميد",
                                                icon = Icons.Filled.AcUnit,
                                                enabled = !usedFreeze && !isAnswered && !isTimerFrozen,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("lifeline_freeze"),
                                                onClick = {
                                                    usedFreeze = true
                                                    isTimerFrozen = true
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    soundPlayer.playLifeline(soundEnabled)
                                                }
                                            )
                                        }
                                        LifelineChip(
                                            label = "تخطي",
                                            icon = Icons.Filled.SkipNext,
                                            enabled = !usedSkip && !isAnswered,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("lifeline_skip"),
                                            onClick = {
                                                usedSkip = true
                                                soundPlayer.playLifeline(soundEnabled)
                                                val replacement = reserveQuestions.firstOrNull()
                                                if (replacement != null) {
                                                    val mutable = sessionQuestions.toMutableList()
                                                    mutable[currentIndex] = replacement
                                                    sessionQuestions = mutable
                                                    reserveQuestions = reserveQuestions.drop(1)
                                                } else if (currentIndex + 1 < sessionQuestions.size) {
                                                    currentIndex++
                                                }
                                                remainingSeconds = maxSeconds
                                                isTimerFrozen = false
                                                eliminatedIndices = emptySet()
                                            }
                                        )
                                    }

                                    // Scrollable Question + Options Area
                                    Box(modifier = Modifier.weight(1f)) {
                                        AnimatedContent(
                                            targetState = currentQuestion,
                                            transitionSpec = {
                                                (slideInHorizontally(tween(280)) { -it / 3 } + fadeIn(tween(260))) togetherWith
                                                    (slideOutHorizontally(tween(200)) { it / 3 } + fadeOut(tween(180)))
                                            },
                                            label = "question_card_anim"
                                        ) { q ->
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .verticalScroll(rememberScrollState())
                                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                                            ) {
                                                // Question Meta Card
                                                Surface(
                                                    color = IslamicGreenLight.copy(alpha = 0.65f),
                                                    shape = RoundedCornerShape(18.dp),
                                                    border = BorderStroke(1.dp, IslamicGreenPrimary.copy(alpha = 0.18f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.padding(14.dp)) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Surface(
                                                                color = IslamicGreenPrimary,
                                                                shape = RoundedCornerShape(8.dp)
                                                            ) {
                                                                Text(
                                                                    text = q.science,
                                                                    color = Color.White,
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                                )
                                                            }
                                                            Row(
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                val diffColor = when (q.difficulty) {
                                                                    "سهل" -> Color(0xFF15803D)
                                                                    "متقدم" -> Color(0xFFB91C1C)
                                                                    else -> Color(0xFFB45309)
                                                                }
                                                                Surface(
                                                                    color = diffColor.copy(alpha = 0.14f),
                                                                    shape = RoundedCornerShape(8.dp)
                                                                ) {
                                                                    Text(
                                                                        text = q.difficulty,
                                                                        color = diffColor,
                                                                        fontSize = 11.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                                    )
                                                                }
                                                                Text(
                                                                    text = "${currentIndex + 1}/${sessionQuestions.size}",
                                                                    fontSize = 12.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = IslamicGreenPrimary
                                                                )
                                                            }
                                                        }
                                                        Spacer(modifier = Modifier.height(10.dp))
                                                        Text(
                                                            text = q.question,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 16.5.sp,
                                                            lineHeight = 25.sp,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                }

                                                Spacer(modifier = Modifier.height(12.dp))

                                                // 4 Interactive Option Cards
                                                q.options.forEachIndexed { idx, opt ->
                                                    AnimatedQuizOptionButton(
                                                        index = idx,
                                                        text = opt,
                                                        isEliminated = idx in eliminatedIndices && !isAnswered,
                                                        isAnswered = isAnswered,
                                                        isChosen = selectedOption == idx,
                                                        isCorrect = idx == q.correctIndex,
                                                        onClick = {
                                                            selectedOption = idx
                                                            answeredCount++
                                                            val correct = idx == q.correctIndex
                                                            if (correct) {
                                                                correctCount++
                                                                currentStreak++
                                                                if (currentStreak > sessionBestStreak) sessionBestStreak = currentStreak
                                                                val pts = QuizGameEngine.calculatePoints(
                                                                    isCorrect = true,
                                                                    remainingSeconds = remainingSeconds,
                                                                    streakAfterAnswer = currentStreak,
                                                                    difficulty = q.difficulty,
                                                                    timed = selectedMode.timed
                                                                )
                                                                sessionScore += pts
                                                                lastEarnedPoints = pts
                                                                showPointsPopup = true
                                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                soundPlayer.playCorrect(soundEnabled)
                                                            } else {
                                                                currentStreak = 0
                                                                livesRemaining = (livesRemaining - 1).coerceAtLeast(0)
                                                                missedQuestions = missedQuestions + q
                                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                soundPlayer.playWrong(soundEnabled)
                                                            }
                                                        }
                                                    )
                                                }

                                                // Timeout Notice
                                                AnimatedVisibility(visible = timedOut) {
                                                    Surface(
                                                        color = SadafErrorContainer,
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(top = 6.dp)
                                                    ) {
                                                        Text(
                                                            text = "⏰ انتهى الوقت! تم كشف الإجابة الصحيحة والدليل للتعلم.",
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = SadafOnErrorContainer,
                                                            modifier = Modifier.padding(10.dp)
                                                        )
                                                    }
                                                }

                                                // Sourced Dalil Explanation Card
                                                AnimatedVisibility(
                                                    visible = isAnswered,
                                                    enter = fadeIn(tween(260)) + expandVertically(tween(280))
                                                ) {
                                                    Surface(
                                                        color = IslamicGoldLight,
                                                        shape = RoundedCornerShape(14.dp),
                                                        border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.45f)),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(top = 10.dp, bottom = 8.dp)
                                                    ) {
                                                        Column(modifier = Modifier.padding(12.dp)) {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Text(
                                                                    text = "📖 الدليل والبيان العلمي:",
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    fontSize = 12.5.sp,
                                                                    color = Color(0xFFB45309)
                                                                )
                                                                IconButton(
                                                                    onClick = {
                                                                        shareLibraryText(
                                                                            context,
                                                                            "فائدة من مسابقة المعرفة الإسلامية",
                                                                            "س: ${q.question}\nج: ${q.options[q.correctIndex]}\n\nالدليل: ${q.dalilExplanation}"
                                                                        )
                                                                    },
                                                                    modifier = Modifier.size(34.dp)
                                                                ) {
                                                                    Icon(
                                                                        Icons.Filled.Share,
                                                                        contentDescription = "مشاركة الفائدة",
                                                                        tint = Color(0xFF92400E),
                                                                        modifier = Modifier.size(18.dp)
                                                                    )
                                                                }
                                                            }
                                                            Text(
                                                                text = q.dalilExplanation,
                                                                fontSize = 13.5.sp,
                                                                lineHeight = 21.sp,
                                                                color = Color(0xFF78350F)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // Floating +XP Celebration Badge
                                        androidx.compose.animation.AnimatedVisibility(
                                            visible = showPointsPopup,
                                            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                                            exit = slideOutVertically { -it } + fadeOut(),
                                            modifier = Modifier
                                                .align(Alignment.TopCenter)
                                                .padding(top = 8.dp)
                                        ) {
                                            Surface(
                                                color = Color(0xFF15803D),
                                                shape = RoundedCornerShape(50),
                                                shadowElevation = 6.dp
                                            ) {
                                                Text(
                                                    text = "+$lastEarnedPoints نقطة! ${if (currentStreak >= 2) "🔥" else "✨"}",
                                                    color = Color(0xFFFEF08A),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 14.sp,
                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Bottom Next / Finish Action Bar
                                    val gameOverByLives = isAnswered && livesRemaining <= 0
                                    val isLastQuestion = currentIndex + 1 >= sessionQuestions.size
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = { phase = QuizPhase.LOBBY },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Filled.ExitToApp, contentDescription = "العودة للقائمة", modifier = Modifier.size(18.dp))
                                        }
                                        Button(
                                            onClick = {
                                                if (gameOverByLives || isLastQuestion) {
                                                    finishSession()
                                                } else {
                                                    currentIndex++
                                                    selectedOption = null
                                                    timedOut = false
                                                    remainingSeconds = maxSeconds
                                                    isTimerFrozen = false
                                                    eliminatedIndices = emptySet()
                                                }
                                            },
                                            enabled = isAnswered,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("quiz_next_button"),
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (gameOverByLives) Color(0xFFB45309) else IslamicGreenPrimary
                                            )
                                        ) {
                                            Text(
                                                text = when {
                                                    gameOverByLives -> "نفدت القلوب — عرض النتيجة"
                                                    isLastQuestion -> "عرض النتيجة النهائية 🏆"
                                                    else -> "السؤال التالي"
                                                },
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        QuizPhase.RESULT -> {
                            QuizResultCelebrationView(
                                sessionScore = sessionScore,
                                correctCount = correctCount,
                                totalAnswered = answeredCount.coerceAtLeast(1),
                                sessionBestStreak = sessionBestStreak,
                                isNewRecord = sessionScore > previousHighScoreSnapshot && sessionScore > 0,
                                totalXpAfter = totalXp,
                                missedQuestions = missedQuestions,
                                onPlayAgain = { startNewRound() },
                                onBackToLobby = { phase = QuizPhase.LOBBY },
                                onShareResult = {
                                    val acc = if (answeredCount > 0) (correctCount * 100) / answeredCount else 0
                                    shareLibraryText(
                                        context,
                                        "نتيجتي في مسابقة المعرفة الإسلامية",
                                        "حققت $sessionScore نقطة ($correctCount من $answeredCount — دقة $acc%) وأطول سلسلة $sessionBestStreak إجابات متتالية في مسابقة المعرفة الإسلامية! 🏆"
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizLobbyContent(
    totalXp: Int,
    highScore: Int,
    bestStreak: Int,
    selectedMode: QuizGameMode,
    onSelectMode: (QuizGameMode) -> Unit,
    allSciences: List<String>,
    selectedScience: String,
    onSelectScience: (String) -> Unit,
    difficulties: List<String>,
    selectedDifficulty: String,
    onSelectDifficulty: (String) -> Unit,
    availableCount: Int,
    fullQuizBank: List<LibraryQuizQuestion>,
    onStartGame: () -> Unit
) {
    val rank = QuizGameEngine.resolveRank(totalXp)
    val rankProgress = QuizGameEngine.rankProgress(totalXp)

    val pulse = rememberInfiniteTransition(label = "start_btn_pulse")
    val ctaScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.025f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "cta_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Player Rank & Stats Dashboard Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(Color(0xFF0A3D23), Color(0xFF14532D))))
                    .padding(14.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text("الرتبة العلمية • المستوى ${rank.level}", color = Color(0xFFD1FAE5), fontSize = 11.sp)
                                Text(rank.title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            }
                        }
                        Surface(color = Color.White.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                            Text(
                                text = "$totalXp XP",
                                color = Color(0xFFFDE68A),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = rankProgress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = Color(0xFFF59E0B),
                        trackColor = Color.White.copy(alpha = 0.2f)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        LobbyMiniBadge("أعلى نتيجة", "$highScore")
                        LobbyMiniBadge("أطول سلسلة", "🔥 $bestStreak")
                        LobbyMiniBadge("الأسئلة المتاحة", "$availableCount")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text("اختر نمط اللعب", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = IslamicGreenPrimary)
        Spacer(modifier = Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QuizGameMode.values().forEach { mode ->
                val isSelected = selectedMode == mode
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectMode(mode) }
                        .testTag("quiz_mode_${mode.name}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) IslamicGreenLight.copy(alpha = 0.75f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (mode) {
                                QuizGameMode.CLASSIC -> Icons.Filled.Timer
                                QuizGameMode.SURVIVAL -> Icons.Filled.LocalFireDepartment
                                QuizGameMode.STUDY -> Icons.Filled.MenuBook
                            },
                            contentDescription = null,
                            tint = if (isSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text(mode.subtitle, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isSelected) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = IslamicGreenPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text("اختر العلم الشرعي", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = IslamicGreenPrimary)
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(allSciences) { sci ->
                val count = if (sci == "اختبار شامل") fullQuizBank.size
                else fullQuizBank.count { it.science == sci }
                FilterChip(
                    selected = selectedScience == sci,
                    onClick = { onSelectScience(sci) },
                    label = { Text("$sci ($count)", fontSize = 12.sp) },
                    modifier = Modifier.testTag("quiz_sci_$sci")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("مستوى الصعوبة", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = IslamicGreenPrimary)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            difficulties.forEach { diff ->
                FilterChip(
                    selected = selectedDifficulty == diff,
                    onClick = { onSelectDifficulty(diff) },
                    label = { Text(diff, fontSize = 12.sp) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quiz_diff_$diff")
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onStartGame,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .scale(ctaScale)
                .testTag("quiz_start_btn"),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "ابدأ التحدي الآن ($availableCount سؤال)",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                color = Color.White
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun LobbyMiniBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        Text(label, color = Color(0xFFD1FAE5), fontSize = 10.5.sp)
    }
}

@Composable
private fun LifelineChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(42.dp)
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (enabled) IslamicGoldLight else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, if (enabled) IslamicGoldPrimary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) IslamicGoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) IslamicGoldDark else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            )
        }
    }
}
