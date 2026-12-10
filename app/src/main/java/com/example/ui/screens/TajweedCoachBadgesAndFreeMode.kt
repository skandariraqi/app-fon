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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.QuranData
import com.example.data.Reciter
import com.example.data.Surah
import com.example.data.TajweedCoachCurriculum
import com.example.data.TajweedCoachLesson
import com.example.data.TajweedColorizer
import com.example.service.TajweedEvalUiState
import com.example.service.TajweedRecorderState
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

data class TajweedCategoryBadgeSummary(
    val categoryName: String,
    val badgeTitle: String,
    val masteredDrills: Int,
    val totalDrills: Int
) {
    val progress: Float
        get() = if (totalDrills <= 0) 0f else (masteredDrills.toFloat() / totalDrills).coerceIn(0f, 1f)
    val isEarned: Boolean
        get() = totalDrills > 0 && masteredDrills >= totalDrills
}

object TajweedProgressCalculator {
    fun buildCategoryBadges(
        lessons: List<TajweedCoachLesson>,
        completedKeys: Set<String>
    ): List<TajweedCategoryBadgeSummary> {
        val badgeTitleMap = mapOf(
            "النون الساكنة والتنوين" to "وسام أحكام النون الساكنة",
            "الميم واللامات السواكن" to "وسام الميم واللامات السواكن",
            "أحكام المدود" to "وسام إتقان المدود",
            "الراء والتفخيم والترقيق" to "وسام التفخيم والترقيق",
            "المخارج والصفات" to "وسام القلقلة والمخارج"
        )
        return lessons.groupBy { it.category }.map { (category, catLessons) ->
            val allDrills = catLessons.flatMap { it.drills }
            val mastered = allDrills.count { "tajweed_drill_${it.id}" in completedKeys }
            TajweedCategoryBadgeSummary(
                categoryName = category,
                badgeTitle = badgeTitleMap[category] ?: "وسام $category",
                masteredDrills = mastered,
                totalDrills = allDrills.size
            )
        }
    }
}

/**
 * Sheikh playback speed selector chips (0.75x slow teaching, 0.85x careful, 1.0x natural).
 */
@Composable
fun TajweedSpeedSelectorRow(
    selectedSpeed: Float,
    onSelectSpeed: (Float) -> Unit
) {
    val speedOptions = listOf(
        0.75f to "بطيء 0.75x",
        0.85f to "متأنٍّ 0.85x",
        1.0f to "طبيعي 1.0x"
    )
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    Icons.Filled.Speed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "سرعة الشيخ:",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    softWrap = false,
                    maxLines = 1
                )
            }
        }
        items(speedOptions) { (speed, label) ->
            val selected = kotlin.math.abs(selectedSpeed - speed) < 0.03f
            FilterChip(
                selected = selected,
                onClick = { onSelectSpeed(speed) },
                modifier = Modifier.testTag("tajweed_speed_chip_${(speed * 100).toInt()}"),
                label = { Text(label, fontSize = 11.sp, softWrap = false, maxLines = 1) }
            )
        }
    }
}

/**
 * Free-Ayah Practice Mode: Pick ANY Surah (1..114) and ANY Ayah, listen to the Sheikh,
 * recite aloud, and receive full Tajweed pronunciation evaluation across all rules in that verse.
 */
@Composable
fun TajweedFreeAyahPracticeSection(
    selectedSurah: Surah,
    selectedAyahNumber: Int,
    ayahText: String,
    reciters: List<Reciter>,
    selectedReciter: Reciter,
    selectedSpeed: Float,
    isPlayingSheikh: Boolean,
    isBufferingSheikh: Boolean,
    audioError: String?,
    recorderState: TajweedRecorderState,
    evalState: TajweedEvalUiState,
    onSelectSurah: (Surah) -> Unit,
    onSelectAyahNumber: (Int) -> Unit,
    onSelectReciter: (Reciter) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onPlaySheikh: () -> Unit,
    onRecordTap: () -> Unit,
    onToggleOwnRecording: () -> Unit,
    onNextAyah: () -> Unit
) {
    var showSurahDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Surah & Ayah picker card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "التدريب الحر على أي آية من المصحف",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "اختر أي سورة وآية، استمع للشيخ، ثم اقرأ ليصحّح المعلم جميع أحكام التجويد فيها",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 17.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showSurahDialog = true },
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("tajweed_free_pick_surah_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "سورة ${selectedSurah.nameArabic}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }

                    // Ayah stepper
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { if (selectedAyahNumber > 1) onSelectAyahNumber(selectedAyahNumber - 1) },
                                enabled = selectedAyahNumber > 1,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "الآية السابقة", modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "آية ${toArabicDigits(selectedAyahNumber)}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            IconButton(
                                onClick = {
                                    if (selectedAyahNumber < selectedSurah.ayahCount) {
                                        onSelectAyahNumber(selectedAyahNumber + 1)
                                    }
                                },
                                enabled = selectedAyahNumber < selectedSurah.ayahCount,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "الآية التالية", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Ayah Display + Qari + Speed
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
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val baseColor = MaterialTheme.colorScheme.onSurface
                    val isNight = MaterialTheme.colorScheme.surface.red < 0.35f
                    val colorized = remember(ayahText, baseColor, isNight) {
                        TajweedColorizer.colorize(ayahText, baseColor, isNight)
                    }
                    Text(
                        text = colorized,
                        fontFamily = AmiriFontFamily,
                        fontSize = 24.sp,
                        lineHeight = 42.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp)
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(reciters, key = { it.id }) { reciter ->
                        FilterChip(
                            selected = selectedReciter.id == reciter.id,
                            onClick = { onSelectReciter(reciter) },
                            label = { Text(reciter.name, fontSize = 11.5.sp) }
                        )
                    }
                }

                TajweedSpeedSelectorRow(
                    selectedSpeed = selectedSpeed,
                    onSelectSpeed = onSelectSpeed
                )

                Button(
                    onClick = onPlaySheikh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("tajweed_free_listen_sheikh_btn"),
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
                        Text("جاري تحميل صوت القارئ...", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    } else {
                        Icon(
                            if (isPlayingSheikh) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPlayingSheikh) "إيقاف التلاوة" else "استمع للآية (${selectedReciter.name})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                    }
                }

                audioError?.let { err ->
                    Text(text = err, fontSize = 12.sp, color = Color(0xFFDC2626))
                }
            }
        }

        // Record & Evaluate card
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
                TajweedLiveWaveform(
                    amplitude = recorderState.amplitude,
                    isRecording = recorderState.isRecording
                )

                Box(
                    modifier = Modifier
                        .size(80.dp)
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
                        .clickable(enabled = evalState !is TajweedEvalUiState.Evaluating) { onRecordTap() }
                        .testTag("tajweed_free_record_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    if (evalState is TajweedEvalUiState.Evaluating) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(28.dp)
                        )
                    } else {
                        Icon(
                            if (recorderState.isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = if (recorderState.isRecording) "إيقاف وتحليل" else "سجّل الآية",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Text(
                    text = when {
                        evalState is TajweedEvalUiState.Evaluating -> "جاري فحص تلاوتك وتقييم جميع أحكام التجويد في الآية..."
                        recorderState.isRecording -> "اقرأ الآية الآن ثم اضغط إيقاف (${toArabicDigits(recorderState.elapsedSeconds)} / ٤٥ ث)"
                        else -> "اضغط الميكروفون واقرأ الآية لتصحيح أحكام التجويد والمخارج"
                    },
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    color = if (recorderState.isRecording) Color(0xFFB91C1C) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when (val s = evalState) {
            is TajweedEvalUiState.Result -> {
                TajweedEvaluationResultCard(
                    feedback = s.feedback,
                    hasOwnRecording = recorderState.hasRecordedClip,
                    isPlayingSheikh = isPlayingSheikh,
                    isPlayingOwnVoice = recorderState.isPlayingBackOwnVoice,
                    hasNextDrillOrLesson = selectedAyahNumber < selectedSurah.ayahCount,
                    nextActionLabel = "الآية التالية",
                    onReplaySheikh = onPlaySheikh,
                    onToggleOwnRecording = onToggleOwnRecording,
                    onRetryRecitation = onRecordTap,
                    onAdvanceNext = onNextAyah
                )
            }
            is TajweedEvalUiState.Error -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = s.message,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            else -> Unit
        }
    }

    if (showSurahDialog) {
        var query by remember { mutableStateOf("") }
        val filtered = remember(query) {
            val q = query.trim()
            if (q.isBlank()) QuranData.surahs
            else QuranData.surahs.filter { it.nameArabic.contains(q) || it.id.toString() == q }
        }
        AlertDialog(
            onDismissRequest = { showSurahDialog = false },
            title = { Text("اختر السورة للتدريب الحر", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("ابحث باسم السورة...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier.height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filtered, key = { it.id }) { s ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (s.id == selectedSurah.id) IslamicGreenLight else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectSurah(s)
                                        showSurahDialog = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${toArabicDigits(s.id)}. ${s.nameArabic}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("${toArabicDigits(s.ayahCount)} آية", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSurahDialog = false }) { Text("إغلاق") }
            }
        )
    }
}

/**
 * Mastery Badges & Smart Review Tab inside Tajweed Coach.
 */
@Composable
fun TajweedBadgesAndReviewSection(
    completedKeys: Set<String>,
    needsReviewLessonIds: Set<String>,
    onStartLessonReview: (Int) -> Unit
) {
    val lessons = TajweedCoachCurriculum.lessons
    val totalDrills = remember { lessons.sumOf { it.drills.size } }
    val masteredDrills = remember(completedKeys) {
        lessons.sumOf { l -> l.drills.count { "tajweed_drill_${it.id}" in completedKeys } }
    }
    val overallPercent = if (totalDrills <= 0) 0 else ((masteredDrills * 100) / totalDrills).coerceIn(0, 100)
    val badges = remember(completedKeys) {
        TajweedProgressCalculator.buildCategoryBadges(lessons, completedKeys)
    }
    val earnedCount = badges.count { it.isEarned }

    // Smart Review Queue: lessons user missed first, then partially mastered lessons
    val reviewQueue = remember(completedKeys, needsReviewLessonIds) {
        val priority = lessons.mapIndexedNotNull { idx, lesson ->
            val done = lesson.drills.count { "tajweed_drill_${it.id}" in completedKeys }
            val wasMissed = lesson.id in needsReviewLessonIds
            when {
                wasMissed -> Triple(0, idx, lesson)
                done in 1 until lesson.drills.size -> Triple(1, idx, lesson)
                done == 0 -> Triple(2, idx, lesson)
                else -> null
            }
        }
        priority.sortedBy { it.first }.take(4)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Overall Mastery Banner
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(IslamicGreenPrimary, Color(0xFF0B3D24))))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "لوحة إتقان التجويد والشارات",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.5.sp,
                                color = Color.White
                            )
                            Text(
                                text = "أُتقِن ${toArabicDigits(masteredDrills)} من ${toArabicDigits(totalDrills)} مثالاً • ${toArabicDigits(earnedCount)} أوسمة مكتسبة",
                                fontSize = 12.sp,
                                color = Color(0xFFD1FAE5)
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = IslamicGoldPrimary
                        ) {
                            Text(
                                text = "${toArabicDigits(overallPercent)}٪",
                                color = Color(0xFF1A1205),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { overallPercent / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        color = IslamicGoldPrimary,
                        trackColor = Color.White.copy(alpha = 0.22f)
                    )
                }
            }
        }

        // Category Achievement Badges
        Text(
            text = "أوسمة أبواب التجويد",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        badges.forEach { badge ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (badge.isEarned) IslamicGoldPrimary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(if (badge.isEarned) IslamicGoldLight else MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (badge.isEarned) Icons.Filled.EmojiEvents else Icons.Filled.WorkspacePremium,
                            contentDescription = null,
                            tint = if (badge.isEarned) Color(0xFFB45309) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = badge.badgeTitle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "${toArabicDigits(badge.masteredDrills)}/${toArabicDigits(badge.totalDrills)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (badge.isEarned) Color(0xFF059669) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { badge.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (badge.isEarned) Color(0xFF059669) else IslamicGreenPrimary
                        )
                    }
                }
            }
        }

        // Smart Review Reminder Section
        if (reviewQueue.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "تذكير ذكي بالأحكام المقترحة للمراجعة",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            val isDarkSurface = MaterialTheme.colorScheme.surface.red < 0.35f
            reviewQueue.forEach { (priority, idx, lesson) ->
                val wasMissed = priority == 0
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (wasMissed) {
                            if (isDarkSurface) Color(0xFF2B210E) else Color(0xFFFFFBEB)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (wasMissed) Color(0xFFF59E0B) else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = lesson.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (wasMissed) {
                                    if (isDarkSurface) Color(0xFFFDE68A) else Color(0xFF78350F)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = if (wasMissed) "رُصد خطأ سابق — يُنصح بإعادة التمرين" else "حكم قيد الإتقان — ${lesson.category}",
                                fontSize = 11.5.sp,
                                color = if (wasMissed) {
                                    if (isDarkSurface) Color(0xFFFBBF24) else Color(0xFFB45309)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Button(
                            onClick = { onStartLessonReview(idx) },
                            modifier = Modifier.heightIn(min = 44.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("تدرّب الآن", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
