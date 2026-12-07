package com.example.ui.screens

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LibraryQuizQuestion
import com.example.data.QuizGameEngine
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.SadafErrorContainer
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight game sound effect helper using Android ToneGenerator (offline, zero assets).
 */
class QuizSoundPlayer {
    private var toneGen: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 65)
    } catch (_: Throwable) {
        null
    }

    fun playCorrect(enabled: Boolean) {
        if (!enabled) return
        try {
            toneGen?.startTone(ToneGenerator.TONE_PROP_ACK, 160)
        } catch (_: Throwable) {}
    }

    fun playWrong(enabled: Boolean) {
        if (!enabled) return
        try {
            toneGen?.startTone(ToneGenerator.TONE_PROP_NACK, 240)
        } catch (_: Throwable) {}
    }

    fun playLifeline(enabled: Boolean) {
        if (!enabled) return
        try {
            toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP2, 140)
        } catch (_: Throwable) {}
    }

    fun playVictory(enabled: Boolean) {
        if (!enabled) return
        try {
            toneGen?.startTone(ToneGenerator.TONE_CDMA_CONFIRM, 350)
        } catch (_: Throwable) {}
    }

    fun release() {
        try {
            toneGen?.release()
        } catch (_: Throwable) {}
        toneGen = null
    }
}

/**
 * Circular animated countdown timer ring with pulsing urgency under 6 seconds & frost state.
 */
@Composable
fun CircularCountdownTimer(
    remainingSeconds: Int,
    totalSeconds: Int,
    isFrozen: Boolean,
    modifier: Modifier = Modifier
) {
    val fraction by animateFloatAsState(
        targetValue = (remainingSeconds.toFloat() / totalSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 350, easing = LinearEasing),
        label = "timer_sweep"
    )
    val ringColor by animateColorAsState(
        targetValue = when {
            isFrozen -> Color(0xFF38BDF8)
            remainingSeconds <= 5 -> Color(0xFFEF4444)
            remainingSeconds <= 10 -> Color(0xFFF59E0B)
            else -> Color(0xFF34D399)
        },
        animationSpec = tween(250),
        label = "timer_color"
    )

    val pulseTransition = rememberInfiniteTransition(label = "timer_pulse")
    val urgentScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (remainingSeconds in 1..5 && !isFrozen) 1.12f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(360, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "timer_scale"
    )

    Box(
        modifier = modifier
            .size(54.dp)
            .scale(urgentScale),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 5.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(
                color = Color.White.copy(alpha = 0.18f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        if (isFrozen) {
            Icon(
                imageVector = Icons.Filled.AcUnit,
                contentDescription = "الوقت مجمد",
                tint = Color(0xFFBAE6FD),
                modifier = Modifier.size(22.dp)
            )
        } else {
            Text(
                text = "$remainingSeconds",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp
            )
        }
    }
}

/**
 * Interactive Quiz Option Button with Arabic letter badge, spring celebration pop, and wrong-answer shake.
 */
@Composable
fun AnimatedQuizOptionButton(
    index: Int,
    text: String,
    isEliminated: Boolean,
    isAnswered: Boolean,
    isChosen: Boolean,
    isCorrect: Boolean,
    onClick: () -> Unit
) {
    val letters = listOf("أ", "ب", "ج", "د")
    val letter = letters.getOrElse(index) { "${index + 1}" }

    val shakeOffset = remember(text) { Animatable(0f) }
    val popScale = remember(text) { Animatable(1f) }

    LaunchedEffect(isAnswered, isChosen, isCorrect) {
        if (isAnswered && isChosen && !isCorrect) {
            shakeOffset.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 420
                    -16f at 60
                    16f at 120
                    -12f at 190
                    12f at 260
                    -6f at 330
                    0f at 420
                }
            )
        } else if (isAnswered && isCorrect) {
            popScale.animateTo(1.035f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
            popScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy))
        }
    }

    val borderColor by animateColorAsState(
        targetValue = when {
            isEliminated -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
            !isAnswered -> MaterialTheme.colorScheme.outlineVariant
            isCorrect -> Color(0xFF16A34A)
            isChosen -> Color(0xFFDC2626)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        },
        animationSpec = tween(220),
        label = "opt_border"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isEliminated -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
            !isAnswered -> MaterialTheme.colorScheme.surface
            isCorrect -> IslamicGreenLight
            isChosen -> SadafErrorContainer
            else -> MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(220),
        label = "opt_bg"
    )
    val badgeBg by animateColorAsState(
        targetValue = when {
            isEliminated -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
            !isAnswered -> IslamicGreenLight
            isCorrect -> Color(0xFF16A34A)
            isChosen -> Color(0xFFDC2626)
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = tween(220),
        label = "badge_bg"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
            .scale(popScale.value)
            .alpha(if (isEliminated) 0.30f else 1f)
            .clickable(enabled = !isAnswered && !isEliminated, onClick = onClick)
            .testTag("quiz_option_$index"),
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        tonalElevation = if (!isAnswered && !isEliminated) 2.dp else 0.dp,
        border = BorderStroke(if (isAnswered && (isCorrect || isChosen)) 2.dp else 1.2.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 54.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = letter,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = if (isAnswered && (isCorrect || isChosen)) Color.White else IslamicGreenPrimary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = text,
                fontSize = 14.5.sp,
                lineHeight = 20.sp,
                fontWeight = if (isCorrect && isAnswered) FontWeight.Bold else FontWeight.Medium,
                color = if (isAnswered && (isCorrect || isChosen)) Color(0xFF111827) else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (isAnswered && isCorrect) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.Filled.CheckCircle, contentDescription = "إجابة صحيحة", tint = Color(0xFF16A34A))
            } else if (isAnswered && isChosen) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.Filled.Cancel, contentDescription = "إجابة خاطئة", tint = Color(0xFFDC2626))
            }
        }
    }
}

/**
 * Custom Canvas celebratory confetti burst for the Victory Results Screen.
 */
@Composable
fun CelebrationConfettiCanvas(modifier: Modifier = Modifier) {
    val particles = remember {
        val colors = listOf(
            Color(0xFFF59E0B), Color(0xFF10B981), Color(0xFFFDE68A),
            Color(0xFF34D399), Color(0xFF38BDF8), Color(0xFFFBBF24)
        )
        List(44) { idx ->
            val rnd = Random(idx * 97 + 13)
            ConfettiPiece(
                xRatio = rnd.nextFloat(),
                startY = -rnd.nextFloat() * 0.6f,
                speed = 0.28f + rnd.nextFloat() * 0.45f,
                sizeDp = 6f + rnd.nextFloat() * 7f,
                drift = (rnd.nextFloat() - 0.5f) * 0.14f,
                color = colors[idx % colors.size],
                phase = rnd.nextFloat() * 6.28f
            )
        }
    }

    val infinite = rememberInfiniteTransition(label = "confetti")
    val progress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "confetti_progress"
    )

    Canvas(modifier = modifier) {
        particles.forEach { p ->
            val yNorm = (p.startY + progress * (1.25f + p.speed)) % 1.25f
            val xPx = ((p.xRatio + sin((progress * 2f * PI + p.phase).toDouble()).toFloat() * p.drift) * size.width)
                .coerceIn(0f, size.width)
            val yPx = yNorm * size.height
            val pxSize = p.sizeDp.dp.toPx()
            rotate(degrees = (progress * 360f + p.phase * 57f) % 360f, pivot = Offset(xPx, yPx)) {
                drawRect(
                    color = p.color.copy(alpha = (1f - (yNorm / 1.25f)).coerceIn(0.25f, 0.9f)),
                    topLeft = Offset(xPx - pxSize / 2f, yPx - pxSize / 4f),
                    size = Size(pxSize, pxSize * 0.55f)
                )
            }
        }
    }
}

private data class ConfettiPiece(
    val xRatio: Float,
    val startY: Float,
    val speed: Float,
    val sizeDp: Float,
    val drift: Float,
    val color: Color,
    val phase: Float
)

/**
 * Victory & Post-Game Celebration Screen with Confetti, 3-Star Pop, Animated XP Rollup & Mistake Review.
 */
@Composable
fun QuizResultCelebrationView(
    sessionScore: Int,
    correctCount: Int,
    totalAnswered: Int,
    sessionBestStreak: Int,
    isNewRecord: Boolean,
    totalXpAfter: Int,
    missedQuestions: List<LibraryQuizQuestion>,
    onPlayAgain: () -> Unit,
    onBackToLobby: () -> Unit,
    onShareResult: () -> Unit
) {
    val stars = QuizGameEngine.calculateStars(correctCount, totalAnswered)
    val accuracy = if (totalAnswered > 0) (correctCount * 100) / totalAnswered else 0
    val rank = QuizGameEngine.resolveRank(totalXpAfter)
    val rankProgress = QuizGameEngine.rankProgress(totalXpAfter)

    var animateTrigger by remember { mutableStateOf(false) }
    var visibleStars by remember { mutableIntStateOf(0) }
    var showMissedReview by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        animateTrigger = true
        for (i in 1..stars) {
            delay(220)
            visibleStars = i
        }
    }

    val animatedScore by animateIntAsState(
        targetValue = if (animateTrigger) sessionScore else 0,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "score_rollup"
    )
    val animatedRankProgress by animateFloatAsState(
        targetValue = if (animateTrigger) rankProgress else 0f,
        animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing),
        label = "rank_prog"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        if (accuracy >= 50) {
            CelebrationConfettiCanvas(modifier = Modifier.fillMaxSize())
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isNewRecord && sessionScore > 0) {
                Surface(
                    color = Color(0xFFFEF3C7),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.5.dp, IslamicGoldPrimary)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "رقم قياسي جديد في النقاط!",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            color = Color(0xFF92400E)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // 3-Star Pop Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 1..3) {
                    val lit = i <= visibleStars
                    val starScale by animateFloatAsState(
                        targetValue = if (lit) 1f else 0.72f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                        label = "star_$i"
                    )
                    Icon(
                        imageVector = if (lit) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = null,
                        tint = if (lit) Color(0xFFF59E0B) else MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier
                            .size(if (i == 2) 54.dp else 42.dp)
                            .scale(starScale)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when {
                    accuracy >= 85 -> "ما شاء الله! أداء باهر ومتميّز"
                    accuracy >= 60 -> "أحسنت! حصيلة علمية رائعة"
                    else -> "بداية مباركة في طلب العلم"
                },
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp,
                color = IslamicGreenPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Main Score Banner
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(IslamicGreenPrimary, Color(0xFF0A3D23))))
                        .padding(18.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("نقاط الجولة المكتسبة", color = Color(0xFFD1FAE5), fontSize = 12.sp)
                        Text(
                            text = "+$animatedScore",
                            color = Color(0xFFFDE68A),
                            fontWeight = FontWeight.Black,
                            fontSize = 40.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ResultMiniStat("الصحيحة", "$correctCount/$totalAnswered")
                            ResultMiniStat("الدقة", "$accuracy%")
                            ResultMiniStat("أطول سلسلة", "🔥 $sessionBestStreak")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Rank Progress Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = IslamicGoldPrimary, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "رتبتك: ${rank.title}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "$totalXpAfter XP",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = IslamicGreenPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = animatedRankProgress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = IslamicGoldPrimary,
                        trackColor = MaterialTheme.colorScheme.surface
                    )
                }
            }

            // Missed Questions Review Toggle
            if (missedQuestions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showMissedReview = !showMissedReview },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        if (showMissedReview) Icons.Filled.ExpandLess else Icons.Filled.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("مراجعة الأخطاء والفوائد (${missedQuestions.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }

                AnimatedVisibility(visible = showMissedReview) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        missedQuestions.forEach { q ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = IslamicGoldLight)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = q.question,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "✓ الإجابة الصحيحة: ${q.options[q.correctIndex]}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = IslamicGreenPrimary
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = q.dalilExplanation,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        color = Color(0xFF78350F)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Primary Action Buttons
            Button(
                onClick = onPlayAgain,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("quiz_play_again_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
            ) {
                Icon(Icons.Filled.Replay, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("العب جولة جديدة", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onShareResult,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("مشاركة النتيجة", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onBackToLobby,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("القائمة", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ResultMiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        Text(label, color = Color(0xFFD1FAE5), fontSize = 11.sp)
    }
}
