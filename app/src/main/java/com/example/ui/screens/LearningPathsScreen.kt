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
    val learnerName = remember(context) {
        safeFirebaseAuthOrNull(context)?.currentUser?.displayName?.ifBlank { null } ?: "طالب العلم المبارك"
    }

    var selectedTrackId by remember { mutableStateOf<String?>(null) }
    var activeLesson by remember { mutableStateOf<LearningLesson?>(null) }
    var certificateTrack by remember { mutableStateOf<IslamicLearningTrack?>(null) }

    val selectedTrack = LearningPathsData.tracks.find { it.id == selectedTrackId }

    BackHandler {
        when {
            certificateTrack != null -> certificateTrack = null
            activeLesson != null -> activeLesson = null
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
                            text = selectedTrack?.title ?: "المسارات التعليمية الشرعية",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        Text(
                            text = if (selectedTrack != null) "${selectedTrack.durationLabel} • ${selectedTrack.levelLabel}" else "مناهج متدرجة موثّقة مع شهادات إتمام",
                            fontSize = 11.sp,
                            color = IslamicGreenPrimary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (selectedTrack != null) selectedTrackId = null else onBack()
                        },
                        modifier = Modifier.testTag("learning_paths_back_btn")
                    ) {
                        Icon(Icons.Filled.ArrowForward, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (selectedTrack == null) {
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

    // Lesson Reader & Checkpoint Dialog
    activeLesson?.let { lesson ->
        var selectedAnswers by remember(lesson.id) { mutableStateOf<Map<Int, Int>>(emptyMap()) }
        val allAnsweredCorrectly = lesson.checkpoints.indices.all { idx ->
            selectedAnswers[idx] == lesson.checkpoints[idx].correctIndex
        }
        val alreadyDone = lesson.id in completedLessons

        AlertDialog(
            onDismissRequest = { activeLesson = null },
            title = {
                Column {
                    Text("اليوم ${lesson.dayNumber}", fontSize = 12.sp, color = IslamicGoldDark, fontWeight = FontWeight.Bold)
                    Text(lesson.title, fontWeight = FontWeight.Bold, fontSize = 16.5.sp)
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(lesson.body, fontSize = 13.5.sp, lineHeight = 22.sp)
                    }
                    item {
                        Surface(
                            color = IslamicGoldLight.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("الدليل الشرعي:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = IslamicGoldDark)
                                Text(lesson.evidence, fontFamily = AmiriFontFamily, fontSize = 14.5.sp, lineHeight = 22.sp)
                            }
                        }
                    }
                    item {
                        Surface(
                            color = IslamicGreenLight.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("تطبيق عملي اليوم:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = IslamicGreenPrimary)
                                Text(lesson.actionStep, fontSize = 12.5.sp, lineHeight = 19.sp)
                            }
                        }
                    }
                    item {
                        HorizontalDivider()
                        Text("اختبار الفهم السريع:", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = IslamicGreenPrimary)
                    }
                    items(lesson.checkpoints.size) { qIdx ->
                        val q = lesson.checkpoints[qIdx]
                        val chosen = selectedAnswers[qIdx]
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${qIdx + 1}. ${q.question}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            q.options.forEachIndexed { optIdx, optText ->
                                val isSel = chosen == optIdx
                                val isCorrect = optIdx == q.correctIndex
                                val bg = when {
                                    !isSel -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    isCorrect -> IslamicGreenPrimary
                                    else -> Color(0xFFDC2626)
                                }
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedAnswers = selectedAnswers + (qIdx to optIdx) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = bg
                                ) {
                                    Text(
                                        text = optText,
                                        color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurface,
                                        fontSize = 12.5.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = alreadyDone || allAnsweredCorrectly,
                    onClick = {
                        userPrefs.markLearningLessonCompleted(lesson.id)
                        Toast.makeText(context, "أحسنت! تم إتمام درس اليوم ${lesson.dayNumber} بنجاح ✨", Toast.LENGTH_SHORT).show()
                        activeLesson = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Text(if (alreadyDone) "تم الإتمام ✓" else "تأكيد إتمام الدرس")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeLesson = null }) { Text("إغلاق") }
            }
        )
    }

    // Ornate Shareable Completion Certificate Dialog
    certificateTrack?.let { track ->
        val dateText = remember { SimpleDateFormat("d MMMM yyyy", Locale("ar")).format(Date()) }
        AlertDialog(
            onDismissRequest = { certificateTrack = null },
            title = { Text("شهادة إتمام المسار العلمي", fontWeight = FontWeight.Bold) },
            text = {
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
                            text = learnerName,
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
            },
            confirmButton = {
                Button(
                    onClick = {
                        shareCertificateImage(context, learnerName, track.title, track.durationLabel, dateText)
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
