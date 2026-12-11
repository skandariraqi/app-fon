package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TajweedCoachCurriculum
import com.example.data.TajweedCoachLesson
import com.example.service.TajweedEvaluationFeedback
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

/**
 * 4-step visual coaching progress indicator:
 * 1. افهم الحكم -> 2. استمع للقارئ -> 3. اقرأ بصوتك -> 4. التصحيح والإتقان
 */
@Composable
fun TajweedCoachStepBar(
    activeStep: Int,
    modifier: Modifier = Modifier
) {
    val steps = listOf(
        "١. افهم",
        "٢. استمع",
        "٣. اقرأ",
        "٤. صحّح"
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        steps.forEachIndexed { idx, label ->
            val stepNum = idx + 1
            val isCompleted = stepNum < activeStep
            val isCurrent = stepNum == activeStep
            val bgColor = when {
                isCurrent -> IslamicGreenPrimary
                isCompleted -> IslamicGreenPrimary.copy(alpha = 0.16f)
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            }
            val textColor = when {
                isCurrent -> Color.White
                isCompleted -> IslamicGreenPrimary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                color = bgColor
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isCompleted) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = IslamicGreenPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    Text(
                        text = label,
                        fontSize = 11.5.sp,
                        fontWeight = if (isCurrent || isCompleted) FontWeight.Bold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Live 9-bar voice amplitude visualizer while the reciter is speaking into the microphone.
 */
@Composable
fun TajweedLiveWaveform(
    amplitude: Float,
    isRecording: Boolean,
    modifier: Modifier = Modifier
) {
    val weights = listOf(0.35f, 0.55f, 0.78f, 0.95f, 1.0f, 0.92f, 0.75f, 0.52f, 0.35f)
    Row(
        modifier = modifier.height(34.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        weights.forEachIndexed { i, factor ->
            val rawTarget = if (isRecording) {
                val modulation = if (i % 2 == 0) 1.0f else 0.72f
                (0.18f + amplitude * factor * modulation).coerceIn(0.15f, 1.0f)
            } else {
                0.15f
            }
            val barFraction by animateFloatAsState(
                targetValue = rawTarget,
                animationSpec = tween(durationMillis = 110),
                label = "wave_bar_$i"
            )
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight(barFraction)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (isRecording) IslamicGreenPrimary else MaterialTheme.colorScheme.outlineVariant
                    )
            )
        }
    }
}

/**
 * Feedback & instant correction card shown after evaluating the user's audio recitation.
 * Lets the user hear the Sheikh's correct recitation, compare with their own voice,
 * retry immediately, or advance to the next training drill/lesson.
 */
@Composable
fun TajweedEvaluationResultCard(
    feedback: TajweedEvaluationFeedback,
    hasOwnRecording: Boolean,
    isPlayingSheikh: Boolean,
    isPlayingOwnVoice: Boolean,
    hasNextDrillOrLesson: Boolean,
    nextActionLabel: String,
    onReplaySheikh: () -> Unit,
    onToggleOwnRecording: () -> Unit,
    onRetryRecitation: () -> Unit,
    onAdvanceNext: () -> Unit
) {
    val isDarkSurface = MaterialTheme.colorScheme.surface.red < 0.35f
    val accentColor = if (feedback.passed) {
        if (isDarkSurface) Color(0xFF34D399) else Color(0xFF059669)
    } else {
        if (isDarkSurface) Color(0xFFFBBF24) else Color(0xFFD97706)
    }
    val containerColor = if (feedback.passed) {
        if (isDarkSurface) Color(0xFF0E2920) else Color(0xFFECFDF5)
    } else {
        if (isDarkSurface) Color(0xFF2B210E) else Color(0xFFFFFBEB)
    }
    val primaryTextColor = if (isDarkSurface) Color(0xFFF3F4F6) else Color(0xFF1F2937)
    val secondaryTextColor = if (isDarkSurface) Color(0xFFD1D5DB) else Color(0xFF4B5563)
    val borderColor = accentColor.copy(alpha = 0.45f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tajweed_coach_result_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.2.dp, borderColor)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (feedback.passed) Icons.Filled.Verified else Icons.Filled.AutoFixHigh,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = if (feedback.passed) "أحسنتَ! أتقنتَ تطبيق الحكم" else "تنبيه وتصحيح للحكم",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = primaryTextColor
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (feedback.passed) Color(0xFF059669) else Color(0xFFD97706)
                ) {
                    Text(
                        text = "${toArabicDigits(feedback.score)}٪",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (feedback.isLocalEvaluation) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = IslamicGreenPrimary.copy(alpha = 0.12f),
                    border = BorderStroke(0.8.dp, IslamicGreenPrimary.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("tajweed_result_local_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Filled.RecordVoiceOver,
                            contentDescription = null,
                            tint = if (isDarkSurface) Color(0xFF6EE7B7) else IslamicGreenPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "تقييم محلي فوري للنطق (على الجهاز بدون سحابة)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkSurface) Color(0xFF6EE7B7) else IslamicGreenPrimary
                        )
                    }
                }
            }

            if (feedback.ruleVerdict.isNotBlank()) {
                Text(
                    text = feedback.ruleVerdict,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryTextColor,
                    lineHeight = 21.sp
                )
            }

            if (feedback.heardSummary.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDarkSurface) Color(0xFF1A2226) else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "ما سُمع من تلاوتك:",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = secondaryTextColor
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = feedback.heardSummary,
                            fontSize = 13.sp,
                            color = primaryTextColor,
                            lineHeight = 19.sp
                        )
                    }
                }
            }

            if (!feedback.passed && (feedback.mistakeFocusWord.isNotBlank() || feedback.mistakeDetail.isNotBlank())) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDarkSurface) Color(0xFF331416) else Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, if (isDarkSurface) Color(0xFFF87171).copy(alpha = 0.45f) else Color(0xFFFCA5A5)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        if (feedback.mistakeFocusWord.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (isDarkSurface) Color(0xFFFCA5A5) else Color(0xFFDC2626),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "موضع التصحيح: ${feedback.mistakeFocusWord}",
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = if (isDarkSurface) Color(0xFFFECACA) else Color(0xFF991B1B)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        if (feedback.mistakeDetail.isNotBlank()) {
                            Text(
                                text = feedback.mistakeDetail,
                                fontSize = 13.sp,
                                color = if (isDarkSurface) Color(0xFFFEE2E2) else Color(0xFF7F1D1D),
                                lineHeight = 20.sp
                            )
                        }
                    }
                }
            }

            if (feedback.correctionStep.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (feedback.passed) {
                        if (isDarkSurface) Color(0xFF14382A) else IslamicGreenLight.copy(alpha = 0.7f)
                    } else {
                        if (isDarkSurface) Color(0xFF3A2D12) else IslamicGoldLight
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(11.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.Lightbulb,
                            contentDescription = null,
                            tint = if (feedback.passed) accentColor else if (isDarkSurface) IslamicGoldPrimary else Color(0xFFB45309),
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = if (feedback.passed) "نصيحة للثبات والإتقان:" else "كيف تصحّح القراءة الآن:",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (feedback.passed) accentColor else if (isDarkSurface) IslamicGoldPrimary else Color(0xFF92400E)
                            )
                            Text(
                                text = feedback.correctionStep,
                                fontSize = 13.sp,
                                color = primaryTextColor,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
            }

            // Listen to correct Qari recitation vs own recording
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onReplaySheikh,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tajweed_result_replay_sheikh_btn"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isDarkSurface) Color(0xFF34D399) else IslamicGreenPrimary),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (isPlayingSheikh) Icons.Filled.Stop else Icons.Filled.VolumeUp,
                        contentDescription = null,
                        tint = if (isDarkSurface) Color(0xFF34D399) else IslamicGreenPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPlayingSheikh) "إيقاف القارئ" else "اسمع القراءة الصحيحة",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkSurface) Color(0xFF34D399) else IslamicGreenPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (hasOwnRecording) {
                    OutlinedButton(
                        onClick = onToggleOwnRecording,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("tajweed_result_replay_own_btn"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, secondaryTextColor.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlayingOwnVoice) Icons.Filled.Stop else Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = primaryTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isPlayingOwnVoice) "إيقاف صوتك" else "اسمع تلاوتك",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Primary next action (Retry if not passed, Advance if passed)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRetryRecitation,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tajweed_result_retry_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (feedback.passed) Color(0xFF374151) else IslamicGreenPrimary
                    )
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (feedback.passed) "أعِد التمرين" else "أعِد القراءة للتصحيح",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                if (hasNextDrillOrLesson && feedback.passed) {
                    Button(
                        onClick = onAdvanceNext,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("tajweed_result_next_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                    ) {
                        Text(
                            text = nextActionLabel,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact 2-mode evaluation engine selector allowing the learner to switch seamlessly
 * between Cloud AI Acoustic Tajweed Analysis and Instant On-Device Local Speech Evaluation.
 */
@Composable
fun TajweedEvaluationModeStrip(
    useLocalSpeechEval: Boolean,
    onSelectMode: (useLocal: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val cloudSelected = !useLocalSpeechEval
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .clickable { onSelectMode(false) }
                    .testTag("tajweed_eval_mode_cloud"),
                shape = RoundedCornerShape(9.dp),
                color = if (cloudSelected) IslamicGreenPrimary else Color.Transparent
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = if (cloudSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "تحليل AI السحابي",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (cloudSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val localSelected = useLocalSpeechEval
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .clickable { onSelectMode(true) }
                    .testTag("tajweed_eval_mode_local"),
                shape = RoundedCornerShape(9.dp),
                color = if (localSelected) IslamicGreenPrimary else Color.Transparent
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.RecordVoiceOver,
                        contentDescription = null,
                        tint = if (localSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "التقييم المحلي الفوري",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (localSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Transparent error card displaying exact server/App Check diagnostics along with
 * a 1-tap switch to On-Device Local Speech Evaluation so learners are never blocked.
 */
@Composable
fun TajweedErrorDiagnosticCard(
    message: String,
    isUsingLocalMode: Boolean,
    onRetry: () -> Unit,
    onSwitchToLocalEval: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tajweed_coach_error_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                text = message,
                fontSize = 12.8.sp,
                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.92f),
                lineHeight = 19.sp
            )
            if (!isUsingLocalMode && onSwitchToLocalEval != null) {
                Button(
                    onClick = onSwitchToLocalEval,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("tajweed_switch_local_eval_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "التحويل للتقييم الصوتي المحلي الفوري",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("tajweed_error_retry_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("أعِد التسجيل والمحاولة")
            }
        }
    }
}

/**
 * Curriculum Bottom Sheet organized by the 7 canonical branches of Tajweed science,
 * allowing the user to filter by branch or browse all 22 methodical lessons.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TajweedLessonsPickerSheet(
    lessons: List<TajweedCoachLesson>,
    currentLessonIndex: Int,
    completedLessonKeys: Set<String>,
    onSelectLesson: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedBranch by remember { mutableStateOf<String?>(null) }
    val branchOrder = remember(lessons) {
        val known = TajweedCoachCurriculum.categories.filter { cat -> lessons.any { it.category == cat } }
        val extras = lessons.map { it.category }.distinct().filterNot { it in known }
        known + extras
    }
    val indexedLessons = remember(lessons) { lessons.mapIndexed { idx, lesson -> idx to lesson } }
    val filteredIndexed = remember(indexedLessons, selectedBranch) {
        if (selectedBranch == null) indexedLessons
        else indexedLessons.filter { it.second.category == selectedBranch }
    }
    val groupedByBranch = remember(filteredIndexed, branchOrder) {
        val grouped = filteredIndexed.groupBy { it.second.category }
        branchOrder.mapNotNull { cat -> grouped[cat]?.let { cat to it } }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "منهج أحكام التجويد (${toArabicDigits(lessons.size)} درساً في ٧ أبواب)",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "اختر الباب أو الحكم لدراسة شرحه المنهجي (لغةً واصطلاحاً) والتدرّب بصوتك",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            // 7-Branch Filter Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    FilterChip(
                        selected = selectedBranch == null,
                        onClick = { selectedBranch = null },
                        modifier = Modifier.testTag("tajweed_picker_branch_all"),
                        label = {
                            Text(
                                text = "الكل (${toArabicDigits(lessons.size)})",
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
                items(branchOrder, key = { it }) { branch ->
                    val count = lessons.count { it.category == branch }
                    FilterChip(
                        selected = selectedBranch == branch,
                        onClick = { selectedBranch = if (selectedBranch == branch) null else branch },
                        label = {
                            Text(
                                text = "$branch (${toArabicDigits(count)})",
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                groupedByBranch.forEach { (branchTitle, branchItems) ->
                    item(key = "header_$branchTitle") {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = IslamicGreenPrimary.copy(alpha = 0.1f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = branchTitle,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = IslamicGreenPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${toArabicDigits(branchItems.size)} أحكام",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    items(branchItems, key = { (_, l) -> l.id }) { (idx, lesson) ->
                        val masteredInLesson = lesson.drills.count { "tajweed_drill_${it.id}" in completedLessonKeys }
                        val isAllMastered = masteredInLesson == lesson.drills.size
                        val isCurrent = idx == currentLessonIndex

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectLesson(idx)
                                    onDismiss()
                                }
                                .testTag("tajweed_picker_lesson_${lesson.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = when {
                                isCurrent -> IslamicGreenPrimary.copy(alpha = 0.12f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = if (isCurrent) BorderStroke(1.2.dp, IslamicGreenPrimary) else null
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isAllMastered -> Color(0xFF059669)
                                                isCurrent -> IslamicGreenPrimary
                                                else -> MaterialTheme.colorScheme.surface
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isAllMastered) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = "مُتقَن",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Text(
                                            text = toArabicDigits(lesson.order),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = if (isCurrent) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lesson.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${lesson.letters} • ${toArabicDigits(masteredInLesson)}/${toArabicDigits(lesson.drills.size)} أمثلة",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Start
                                    )
                                }
                                if (isCurrent) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = IslamicGoldLight
                                    ) {
                                        Text(
                                            text = "الحالي",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGoldPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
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
