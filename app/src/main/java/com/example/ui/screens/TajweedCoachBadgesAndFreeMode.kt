package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
            TajweedCoachCurriculum.CAT_NOON to "وسام النون الساكنة والتنوين",
            TajweedCoachCurriculum.CAT_MEEM to "وسام أحكام الميم الساكنة",
            TajweedCoachCurriculum.CAT_MADD to "وسام إتقان المدود",
            TajweedCoachCurriculum.CAT_LAMAT to "وسام اللامات السواكن الخمس",
            TajweedCoachCurriculum.CAT_RAA to "وسام أحكام الراء الثلاث",
            TajweedCoachCurriculum.CAT_TAFKHIM_RELATIONS to "وسام التفخيم وعلاقات الحروف",
            TajweedCoachCurriculum.CAT_WAQF_SAKT_GHUNNAH to "وسام الوقف والسكت والغنّة"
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
 * Colorized Quranic Ayah stage card shown at the top of the Tajweed Coach flow so the learner
 * sees the exact Ayah clearly when reciting, while scrolling smoothly out of the way when reading feedback.
 */
@Composable
fun TajweedPinnedAyahStageCard(
    surahLabel: String,
    ayahNumber: Int,
    ayahText: String,
    fontSizeSp: Float,
    isRecording: Boolean,
    isMastered: Boolean = false,
    targetPhrase: String? = null,
    ruleFocusNote: String? = null,
    liveTranscript: String? = null,
    onDecreaseFont: () -> Unit,
    onIncreaseFont: () -> Unit,
    headerExtraContent: (@Composable () -> Unit)? = null
) {
    val isDarkSurface = MaterialTheme.colorScheme.surface.red < 0.35f
    val borderColor = when {
        isRecording -> Color(0xFFDC2626)
        isMastered -> Color(0xFF059669)
        else -> IslamicGoldPrimary.copy(alpha = 0.65f)
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tajweed_pinned_ayah_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(if (isRecording) 1.8.dp else 1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Header row: Surah/Ayah pill + Live recording badge + A-/A+ controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isRecording) Color(0xFFFEE2E2) else IslamicGoldLight
                    ) {
                        Text(
                            text = if (isRecording) {
                                "اقرأ الآن • $surahLabel (${toArabicDigits(ayahNumber)})"
                            } else {
                                "سورة $surahLabel • آية ${toArabicDigits(ayahNumber)}"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isRecording) Color(0xFFB91C1C) else Color(0xFF92400E),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (isMastered) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = "مُتقَن",
                            tint = Color(0xFF059669),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                // Font zoom controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onDecreaseFont)
                            .testTag("tajweed_ayah_font_minus")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("أ-", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onIncreaseFont)
                            .testTag("tajweed_ayah_font_plus")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("أ+", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (headerExtraContent != null) {
                headerExtraContent()
            }

            // Colorized Ayah Box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = if (isRecording) {
                    if (isDarkSurface) Color(0xFF2B1316) else Color(0xFFFFF5F5)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val baseColor = MaterialTheme.colorScheme.onSurface
                    val colorized = remember(ayahText, baseColor, isDarkSurface) {
                        TajweedColorizer.colorize(ayahText, baseColor, isDarkSurface)
                    }
                    Text(
                        text = colorized,
                        fontFamily = AmiriFontFamily,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.65f).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = baseColor,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (!liveTranscript.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = IslamicGreenLight,
                    border = BorderStroke(0.8.dp, IslamicGreenPrimary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tajweed_live_transcript_pill")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = IslamicGreenPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "يُسمع الآن: $liveTranscript",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IslamicGreenPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Compact target phrase pill for Curriculum drills
            if (!targetPhrase.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = IslamicGreenPrimary.copy(alpha = 0.09f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "موضع الحكم: ﴿ $targetPhrase ﴾",
                            fontFamily = AmiriFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = IslamicGreenPrimary
                        )
                        if (!ruleFocusNote.isNullOrBlank()) {
                            Text(
                                text = "• $ruleFocusNote",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Slim docked bottom bar for Sheikh listening, microphone recording, and own-voice replay / next drill.
 * Stays compact (~70dp) when idle so the screen stays spacious, and expands smoothly with live waveform
 * and elapsed timer only during active recording or evaluation.
 */
@Composable
fun TajweedDockedRecitationBar(
    recorderState: TajweedRecorderState,
    evalState: TajweedEvalUiState,
    isPlayingSheikh: Boolean,
    isBufferingSheikh: Boolean,
    reciterShortName: String,
    selectedSpeed: Float,
    statusMessage: String,
    listenBtnTag: String,
    recordBtnTag: String,
    hasNextItem: Boolean,
    nextLabel: String,
    onPlaySheikh: () -> Unit,
    onRecordTap: () -> Unit,
    onToggleOwnRecording: () -> Unit,
    onNextItem: () -> Unit,
    isLocalListening: Boolean = false,
    localAmplitude: Float = 0f,
    localErrorMessage: String? = null
) {
    val isActiveCapture = recorderState.isRecording || isLocalListening
    val activeAmplitude = if (isLocalListening) localAmplitude else recorderState.amplitude
    val activeError = localErrorMessage?.takeIf { it.isNotBlank() } ?: recorderState.errorMessage

    val micScale by animateFloatAsState(
        targetValue = if (isActiveCapture) 1.0f + activeAmplitude * 0.14f else 1.0f,
        label = "tajweed_docked_mic_scale"
    )
    val showActiveStatus = isActiveCapture ||
        evalState is TajweedEvalUiState.Evaluating ||
        !activeError.isNullOrBlank()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        border = BorderStroke(
            width = if (isActiveCapture) 1.5.dp else 0.7.dp,
            color = if (isActiveCapture) Color(0xFFDC2626) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (showActiveStatus) {
                if (isActiveCapture) {
                    TajweedLiveWaveform(
                        amplitude = activeAmplitude,
                        isRecording = true
                    )
                }
                if (isActiveCapture || evalState is TajweedEvalUiState.Evaluating) {
                    Text(
                        text = statusMessage,
                        fontSize = 11.5.sp,
                        fontWeight = if (isActiveCapture) FontWeight.Bold else FontWeight.Medium,
                        color = if (isActiveCapture) Color(0xFFB91C1C) else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                activeError?.let { recErr ->
                    Text(
                        text = recErr,
                        fontSize = 11.sp,
                        color = Color(0xFFDC2626),
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }
            }

            // Sleek 3-control bar: Listen to Sheikh | Center Mic | Own Voice / Next
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Sheikh Listen / Stop button
                FilledTonalButton(
                    onClick = onPlaySheikh,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(listenBtnTag),
                    shape = RoundedCornerShape(13.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isPlayingSheikh) Color(0xFFB45309) else IslamicGreenLight,
                        contentColor = if (isPlayingSheikh) Color.White else IslamicGreenPrimary
                    )
                ) {
                    if (isBufferingSheikh) {
                        CircularProgressIndicator(
                            color = IslamicGreenPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlayingSheikh) Icons.Filled.Stop else Icons.Filled.VolumeUp,
                            contentDescription = "استمع للقارئ",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(
                            text = if (isPlayingSheikh) "إيقاف" else "استمع",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "$reciterShortName • ${selectedSpeed}x",
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                // 2. Center Compact Hero Record / Stop Button (54dp >= 48dp a11y target)
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .scale(micScale)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = if (isActiveCapture) {
                                    listOf(Color(0xFFEF4444), Color(0xFFB91C1C))
                                } else {
                                    listOf(IslamicGreenPrimary, Color(0xFF0B3D24))
                                }
                            )
                        )
                        .clickable(enabled = evalState !is TajweedEvalUiState.Evaluating) {
                            onRecordTap()
                        }
                        .testTag(recordBtnTag),
                    contentAlignment = Alignment.Center
                ) {
                    if (evalState is TajweedEvalUiState.Evaluating) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (isActiveCapture) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = if (isActiveCapture) "إيقاف وتحليل التلاوة" else "ابدأ القراءة الآن",
                            tint = Color.White,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                // 3. Right action: Replay own recording if available, else quick Next
                if (recorderState.hasRecordedClip) {
                    OutlinedButton(
                        onClick = onToggleOwnRecording,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("tajweed_docked_replay_own_btn"),
                        shape = RoundedCornerShape(13.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (recorderState.isPlayingBackOwnVoice) Icons.Filled.Stop else Icons.Filled.Headphones,
                            contentDescription = "سماع صوتي",
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (recorderState.isPlayingBackOwnVoice) "إيقاف صوتي" else "اسمع صوتي",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 1
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onNextItem,
                        enabled = hasNextItem,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("tajweed_docked_next_btn"),
                        shape = RoundedCornerShape(13.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = nextLabel,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            Icons.Filled.SkipNext,
                            contentDescription = nextLabel,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact Surah/Ayah picker bar placed inside the pinned Free-Ayah stage header.
 */
@Composable
fun TajweedFreeSurahPickerBar(
    selectedSurah: Surah,
    selectedAyahNumber: Int,
    onSelectSurah: (Surah) -> Unit,
    onSelectAyahNumber: (Int) -> Unit
) {
    var showSurahDialog by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = { showSurahDialog = true },
            modifier = Modifier
                .weight(1.25f)
                .heightIn(min = 44.dp)
                .testTag("tajweed_free_pick_surah_btn"),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "سورة ${selectedSurah.nameArabic}",
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 2.dp),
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
                    fontSize = 12.5.sp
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
 * Scrollable lower body for Free-Ayah Practice Mode (the Ayah itself is pinned above,
 * and the Sheikh Listen + Mic Record controls are docked at the bottom).
 */
@Composable
fun TajweedFreeAyahPracticeSection(
    selectedSurah: Surah,
    selectedAyahNumber: Int,
    reciters: List<Reciter>,
    selectedReciter: Reciter,
    selectedSpeed: Float,
    isPlayingSheikh: Boolean,
    audioError: String?,
    recorderState: TajweedRecorderState,
    evalState: TajweedEvalUiState,
    autoReplayOnMistake: Boolean,
    onToggleAutoReplay: (Boolean) -> Unit,
    onSelectReciter: (Reciter) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onPlaySheikh: () -> Unit,
    onRecordTap: () -> Unit,
    onToggleOwnRecording: () -> Unit,
    onNextAyah: () -> Unit,
    useLocalSpeechEval: Boolean = false,
    onSwitchToLocalEval: (() -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Evaluation result right at the top below the pinned Ayah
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
                TajweedErrorDiagnosticCard(
                    message = s.message,
                    isUsingLocalMode = useLocalSpeechEval,
                    onRetry = onRecordTap,
                    onSwitchToLocalEval = onSwitchToLocalEval
                )
            }
            else -> Unit
        }

        // Reciter & speed selector card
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
                Text(
                    text = "إعدادات القارئ المعلّم والتدريب الحر",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "استمع للآية الظاهرة أعلاه بصوت القارئ، ثم اضغط الميكروفون في الأسفل واقرأها ليصحّح المعلم جميع أحكام التجويد فيها.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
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
                audioError?.let { err ->
                    Text(text = err, fontSize = 12.sp, color = Color(0xFFDC2626))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "إعادة صوت الشيخ تلقائياً عند وجود خطأ",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = autoReplayOnMistake,
                        onCheckedChange = onToggleAutoReplay
                    )
                }
            }
        }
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
