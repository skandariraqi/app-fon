package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.IslamicLearningTrack
import com.example.data.LearningLesson
import com.example.data.LearningPathsData
import com.example.service.LibraryAudioState
import com.example.service.LibraryTtsController
import com.example.service.UserPreferencesRepository
import com.example.service.safeFirebaseAuthOrNull
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearningPathsScreen(
    userPrefs: UserPreferencesRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val settings by userPrefs.settings.collectAsState()
    val completedLessons = settings.completedLearningLessons
    val defaultLearnerName = remember(context) {
        safeFirebaseAuthOrNull(context)?.currentUser?.displayName?.ifBlank { null } ?: "طالب العلم المبارك"
    }
    var customCertificateName by remember(defaultLearnerName) { mutableStateOf(defaultLearnerName) }

    var selectedTrackId by remember { mutableStateOf<String?>(null) }
    var activeLesson by remember { mutableStateOf<LearningLesson?>(null) }
    var certificateTrack by remember { mutableStateOf<IslamicLearningTrack?>(null) }

    val selectedTrack = LearningPathsData.tracks.find { it.id == selectedTrackId }
    val ttsState by LibraryTtsController.state.collectAsState()

    DisposableEffect(Unit) {
        onDispose {
            LibraryTtsController.stop()
        }
    }

    LaunchedEffect(activeLesson?.id) {
        LibraryTtsController.stop()
    }

    BackHandler {
        when {
            certificateTrack != null -> certificateTrack = null
            activeLesson != null -> {
                LibraryTtsController.stop()
                activeLesson = null
            }
            selectedTrack != null -> selectedTrackId = null
            else -> onBack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = activeLesson?.title ?: selectedTrack?.title ?: "المسارات التعليمية الشرعية",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.5.sp,
                            maxLines = 1
                        )
                        Text(
                            text = when {
                                activeLesson != null -> "اليوم ${activeLesson!!.dayNumber} • ${selectedTrack?.title.orEmpty()}"
                                selectedTrack != null -> "${selectedTrack.durationLabel} • ${selectedTrack.levelLabel}"
                                else -> "مناهج متدرجة موثّقة مع شهادات إتمام"
                            },
                            fontSize = 11.sp,
                            color = IslamicGreenPrimary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            when {
                                activeLesson != null -> {
                                    LibraryTtsController.stop()
                                    activeLesson = null
                                }
                                selectedTrack != null -> selectedTrackId = null
                                else -> onBack()
                            }
                        },
                        modifier = Modifier.testTag("learning_paths_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    activeLesson?.let { lesson ->
                        val ttsItemId = "learning_lesson_${lesson.id}"
                        val isReadingThis = ttsState.activeItemId == ttsItemId && ttsState.isSpeaking
                        IconButton(
                            onClick = {
                                if (isReadingThis) {
                                    LibraryTtsController.stop()
                                } else {
                                    val fullSpeech = "${lesson.title}. ${lesson.body}. الدليل الشرعي: ${lesson.evidence}. التطبيق العملي: ${lesson.actionStep}"
                                    LibraryTtsController.speakRawText(context, ttsItemId, lesson.title, fullSpeech)
                                }
                            },
                            modifier = Modifier.testTag("learning_lesson_tts_btn")
                        ) {
                            Icon(
                                imageVector = if (isReadingThis) Icons.Filled.StopCircle else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isReadingThis) "إيقاف القراءة الصوتية" else "استمع للدرس صوتياً",
                                tint = if (isReadingThis) Color(0xFFDC2626) else IslamicGreenPrimary
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (activeLesson != null && selectedTrack != null) {
            val lesson = activeLesson!!
            var selectedAnswers by remember(lesson.id) { mutableStateOf<Map<Int, Int>>(emptyMap()) }
            val allAnsweredCorrectly = lesson.checkpoints.indices.all { idx ->
                selectedAnswers[idx] == lesson.checkpoints[idx].correctIndex
            }
            val alreadyDone = lesson.id in completedLessons
            val currentIdx = selectedTrack.lessons.indexOfFirst { it.id == lesson.id }
            val nextLesson = selectedTrack.lessons.getOrNull(currentIdx + 1)
            val ttsItemId = "learning_lesson_${lesson.id}"
            val isReadingThis = ttsState.activeItemId == ttsItemId && ttsState.isSpeaking

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = IslamicGreenLight),
                        border = BorderStroke(1.dp, IslamicGreenPrimary.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(shape = RoundedCornerShape(8.dp), color = IslamicGreenPrimary) {
                                    Text(
                                        text = "درس اليوم ${lesson.dayNumber} من ${selectedTrack.lessons.size}",
                                        color = Color.White,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                FilledTonalButton(
                                    onClick = {
                                        if (isReadingThis) {
                                            LibraryTtsController.stop()
                                        } else {
                                            val fullSpeech = "${lesson.title}. ${lesson.body}. الدليل الشرعي: ${lesson.evidence}. التطبيق العملي: ${lesson.actionStep}"
                                            LibraryTtsController.speakRawText(context, ttsItemId, lesson.title, fullSpeech)
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isReadingThis) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(if (isReadingThis) "إيقاف الصوت" else "استمع للدرس", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = lesson.title,
                                fontFamily = AmiriFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 21.sp,
                                color = IslamicGreenPrimary
                            )
                            Text(
                                text = lesson.summary,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("شرح الدرس", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = IslamicGreenPrimary)
                            Text(
                                text = lesson.body,
                                fontSize = 15.sp,
                                lineHeight = 26.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                item {
                    Surface(
                        color = IslamicGoldLight.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("الدليل الشرعي", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = IslamicGoldDark)
                            Text(
                                text = lesson.evidence,
                                fontFamily = AmiriFontFamily,
                                fontSize = 17.sp,
                                lineHeight = 28.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                item {
                    Surface(
                        color = IslamicGreenLight.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("تطبيق عملي لليوم", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = IslamicGreenPrimary)
                            Text(lesson.actionStep, fontSize = 13.5.sp, lineHeight = 21.sp)
                        }
                    }
                }

                item {
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "اختبار الفهم السريع (أجب لإتمام الدرس)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = IslamicGreenPrimary
                    )
                }

                items(lesson.checkpoints.size) { qIdx ->
                    val q = lesson.checkpoints[qIdx]
                    val chosen = selectedAnswers[qIdx]
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("${qIdx + 1}. ${q.question}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            q.options.forEachIndexed { optIdx, optText ->
                                val isSel = chosen == optIdx
                                val isCorrect = optIdx == q.correctIndex
                                val bg = when {
                                    !isSel -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    isCorrect -> IslamicGreenPrimary
                                    else -> Color(0xFFDC2626)
                                }
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { selectedAnswers = selectedAnswers + (qIdx to optIdx) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = bg
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = optText,
                                            color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurface,
                                            fontSize = 13.5.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isSel) {
                                            Icon(
                                                imageVector = if (isCorrect) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = alreadyDone || allAnsweredCorrectly,
                            onClick = {
                                userPrefs.markLearningLessonCompleted(lesson.id)
                                LibraryTtsController.stop()
                                val updatedDone = completedLessons + lesson.id
                                val trackNowComplete = selectedTrack.lessons.all { it.id in updatedDone }
                                if (nextLesson != null) {
                                    Toast.makeText(context, "أحسنت! تم إتمام اليوم ${lesson.dayNumber} — انتقال للدرس التالي ✨", Toast.LENGTH_SHORT).show()
                                    activeLesson = nextLesson
                                } else {
                                    Toast.makeText(context, "ما شاء الله! أتممت المسار بالكامل 🏆", Toast.LENGTH_SHORT).show()
                                    activeLesson = null
                                    if (trackNowComplete) {
                                        certificateTrack = selectedTrack
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("learning_lesson_complete_btn")
                        ) {
                            Icon(
                                imageVector = if (nextLesson != null) Icons.Filled.CheckCircle else Icons.Filled.WorkspacePremium,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    alreadyDone && nextLesson != null -> "الانتقال إلى الدرس التالي (اليوم ${nextLesson.dayNumber})"
                                    nextLesson != null -> "تأكيد الإتمام والانتقال لليوم ${nextLesson.dayNumber}"
                                    alreadyDone -> "إتمام وعرض شهادة المسار 🏆"
                                    else -> "تأكيد إتمام الدرس الأخير 🏆"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        if (!alreadyDone && !allAnsweredCorrectly) {
                            Text(
                                text = "اختر الإجابة الصحيحة في اختبار الفهم أعلاه لتفعيل زر إتمام الدرس.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        } else if (selectedTrack == null) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
            ) {
                item {
                    val totalLessons = LearningPathsData.tracks.sumOf { it.lessons.size }
                    val doneTotal = LearningPathsData.tracks.sumOf { t -> t.lessons.count { it.id in completedLessons } }
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(listOf(Color(0xFF0A3D2C), IslamicGreenPrimary, Color(0xFF14532D)))
                                )
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "رحلة طلب العلم الشرعي الميسّر",
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    color = Color(0xFFFDE68A)
                                )
                                Text(
                                    text = "اختر مساراً، أتمم دروسه اليومية مع الاختبار القصير لكل درس، واحصل على شهادة إتمام جاهزة للمشاركة.",
                                    color = Color(0xFFD1FAE5),
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp
                                )
                                Text(
                                    text = "إجمالي إنجازك: $doneTotal من $totalLessons درساً",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                items(LearningPathsData.tracks, key = { it.id }) { track ->
                    val doneCount = track.lessons.count { it.id in completedLessons }
                    val totalCount = track.lessons.size.coerceAtLeast(1)
                    val progress = doneCount.toFloat() / totalCount.toFloat()
                    val isFinished = doneCount >= totalCount
                    val accent = Color(track.badgeColorHex)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedTrackId = track.id }
                            .testTag("learning_track_${track.id}"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, if (isFinished) IslamicGoldPrimary else MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(accent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isFinished) Icons.Filled.WorkspacePremium else Icons.Filled.School,
                                            contentDescription = null,
                                            tint = if (isFinished) IslamicGoldPrimary else accent,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Column {
                                        Text(track.title, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                                        Text(
                                            "${track.durationLabel} • ${track.levelLabel}",
                                            fontSize = 11.5.sp,
                                            color = accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Surface(
                                    color = if (isFinished) IslamicGoldLight else IslamicGreenLight,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = if (isFinished) "مكتمل 🏆" else "$doneCount/$totalCount",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isFinished) IslamicGoldDark else IslamicGreenPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = track.subtitle,
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 18.sp
                            )

                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = if (isFinished) IslamicGoldPrimary else accent,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )

                            if (isFinished) {
                                FilledTonalButton(
                                    onClick = { certificateTrack = track },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = IslamicGoldDark, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("عرض ومشاركة شهادة إتمام المسار", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val doneCount = selectedTrack.lessons.count { it.id in completedLessons }
            val totalCount = selectedTrack.lessons.size.coerceAtLeast(1)
            val isTrackDone = doneCount >= totalCount

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = IslamicGreenLight)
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
                                Text("تقدمك في المسار: $doneCount من $totalCount", fontWeight = FontWeight.Bold, color = IslamicGreenPrimary)
                                Text("${(doneCount * 100) / totalCount}%", fontWeight = FontWeight.ExtraBold, color = IslamicGoldDark)
                            }
                            LinearProgressIndicator(
                                progress = { doneCount.toFloat() / totalCount.toFloat() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = IslamicGreenPrimary,
                                trackColor = Color.White
                            )
                            if (isTrackDone) {
                                Button(
                                    onClick = { certificateTrack = selectedTrack },
                                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGoldPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("open_track_certificate_btn")
                                ) {
                                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = Color(0xFF1E1B18))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("استلام ومشاركة شهادة الإتمام", color = Color(0xFF1E1B18), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                items(selectedTrack.lessons, key = { it.id }) { lesson ->
                    val isDone = lesson.id in completedLessons
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeLesson = lesson }
                            .testTag("learning_lesson_${lesson.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDone) IslamicGreenLight.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, if (isDone) IslamicGreenPrimary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (isDone) IslamicGreenPrimary else MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDone) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                } else {
                                    Text("${lesson.dayNumber}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("اليوم ${lesson.dayNumber}: ${lesson.title}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(lesson.summary, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            }
                            Icon(Icons.Filled.ChevronLeft, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    // Ornate Shareable Completion Certificate Dialog with Editable Student Name
    certificateTrack?.let { track ->
        val dateText = remember { SimpleDateFormat("d MMMM yyyy", Locale.forLanguageTag("ar")).format(Date()) }
        val finalName = customCertificateName.trim().ifBlank { "طالب العلم المبارك" }
        AlertDialog(
            onDismissRequest = { certificateTrack = null },
            title = { Text("شهادة إتمام المسار العلمي", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customCertificateName,
                        onValueChange = { customCertificateName = it.take(40) },
                        label = { Text("الاسم الظاهر على الشهادة", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("certificate_name_input")
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF0A3D2C), Color(0xFF14532D)))
                            )
                            .border(2.5.dp, IslamicGoldPrimary, RoundedCornerShape(18.dp))
                            .padding(18.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(44.dp))
                            Text(
                                text = "شَهَادَةُ إِتْمَامٍ وَتَقْدِير",
                                fontFamily = AmiriFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = Color(0xFFFDE68A)
                            )
                            Text(
                                text = "يشهد تطبيق سَدْف الإسلامي بأن",
                                fontSize = 12.sp,
                                color = Color(0xFFD1FAE5)
                            )
                            Text(
                                text = finalName,
                                fontFamily = AmiriFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 21.sp,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "قد أتمّ بنجاح جميع دروس واختبارات\n«${track.title}» (${track.durationLabel})",
                                fontSize = 12.5.sp,
                                color = Color(0xFFE2E8F0),
                                textAlign = TextAlign.Center,
                                lineHeight = 19.sp
                            )
                            HorizontalDivider(color = IslamicGoldPrimary.copy(alpha = 0.5f))
                            Text(
                                text = "التاريخ: $dateText • سَدْف — زاد المسلم",
                                fontSize = 11.sp,
                                color = Color(0xFFFDE68A)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        shareCertificateImage(context, finalName, track.title, track.durationLabel, dateText)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGoldPrimary)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, tint = Color(0xFF1E1B18), modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("مشاركة كصورة", color = Color(0xFF1E1B18), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { certificateTrack = null }) { Text("إغلاق") }
            }
        )
    }
}

private fun shareCertificateImage(
    context: Context,
    learnerName: String,
    trackTitle: String,
    durationLabel: String,
    dateText: String
) {
    runCatching {
        val width = 1080
        val height = 760
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Rich emerald background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.parseColor("#0A3D2C") }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Double gold ornamental border
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            style = Paint.Style.STROKE
            strokeWidth = 10f
        }
        canvas.drawRoundRect(RectF(36f, 36f, width - 36f, height - 36f), 32f, 32f, goldPaint)
        goldPaint.strokeWidth = 3f
        canvas.drawRoundRect(RectF(56f, 56f, width - 56f, height - 56f), 24f, 24f, goldPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#FDE68A")
            textSize = 62f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D1FAE5")
            textSize = 36f
            textAlign = Paint.Align.CENTER
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 58f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val cx = width / 2f
        canvas.drawText("شهادة إتمام وتقدير", cx, 165f, titlePaint)
        canvas.drawText("يشهد تطبيق سَدْف الإسلامي بأن", cx, 255f, bodyPaint)
        canvas.drawText(learnerName, cx, 350f, namePaint)
        canvas.drawText("قد أتمّ بنجاح جميع دروس واختبارات", cx, 445f, bodyPaint)
        canvas.drawText("«$trackTitle» ($durationLabel)", cx, 520f, titlePaint.apply { textSize = 44f })
        canvas.drawText("التاريخ: $dateText  •  تطبيق سَدْف الإسلامي", cx, 650f, bodyPaint.apply { textSize = 30f })

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(outDir, "sadaf_certificate.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "أتممت بحمد الله «$trackTitle» عبر تطبيق سَدْف الإسلامي!")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "مشاركة شهادة الإتمام"))
    }.onFailure {
        Toast.makeText(context, "تعذر تصدير الشهادة حالياً", Toast.LENGTH_SHORT).show()
    }
}
