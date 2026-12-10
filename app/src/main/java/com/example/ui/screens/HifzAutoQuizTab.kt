package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HifzQuizEngine
import com.example.data.HifzQuizMode
import com.example.data.HifzQuizQuestion
import com.example.data.HifzQuizScope
import com.example.data.QuranData
import com.example.data.Surah
import com.example.service.MemorizeStatus
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

/**
 * Interactive 100% Offline, Zero-AI Hifz Auto-Quiz Tab inside HifzStudioScreen.
 * Supports: Complete Next Ayah, Identify Surah, and Fill Missing Quranic Word.
 */
@Composable
fun HifzAutoQuizTab(
    selectedSurah: Surah,
    memoMap: Map<Int, MemorizeStatus>,
    onOpenSurahInMushaf: (Int) -> Unit,
    onRecordMastery: (surahId: Int, masteryLevel: Int) -> Unit
) {
    val context = LocalContext.current
    val isFullQuranLoaded by QuranData.fullQuranLoaded.collectAsState()
    LaunchedEffect(Unit) {
        QuranData.ensureFullQuranLoaded(context.applicationContext)
    }

    var mode by remember { mutableStateOf(HifzQuizMode.COMPLETE_NEXT_AYAH) }
    var scope by remember { mutableStateOf(HifzQuizScope.CURRENT_SURAH) }
    var activeSessionScope by remember { mutableStateOf(HifzQuizScope.CURRENT_SURAH) }
    var sessionQuestions by remember { mutableStateOf<List<HifzQuizQuestion>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var selectedOption by remember { mutableStateOf<Int?>(null) }
    var correctCount by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var bestStreak by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }

    fun startQuiz() {
        if (scope == HifzQuizScope.MEMORIZED_SURAHS && !HifzQuizEngine.hasTrackedSurahs(memoMap)) {
            Toast.makeText(
                context,
                "لم تسجّل سوراً محفوظة بعد — تم اختيار أسئلة من جزء عمّ تلقائياً",
                Toast.LENGTH_SHORT
            ).show()
        }
        val generated = HifzQuizEngine.generateSession(
            mode = mode,
            scope = scope,
            currentSurahId = selectedSurah.id,
            memoMap = memoMap,
            questionCount = 8
        )
        if (generated.isEmpty()) {
            Toast.makeText(
                context,
                if (!isFullQuranLoaded) "جاري تحميل نص المصحف الكامل، حاول بعد لحظة" else "اختر نطاقاً أوسع لتوليد أسئلة الاختبار",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        activeSessionScope = scope
        sessionQuestions = generated
        currentIndex = 0
        selectedOption = null
        correctCount = 0
        streak = 0
        bestStreak = 0
        finished = false
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("hifz_auto_quiz_tab"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (sessionQuestions.isEmpty() || finished) {
            // Setup or Summary Screen
            if (finished && sessionQuestions.isNotEmpty()) {
                val total = sessionQuestions.size
                val pct = ((correctCount.toFloat() / total.toFloat()) * 100f).toInt()
                val recommendedMastery = when {
                    pct >= 85 -> 3
                    pct >= 60 -> 2
                    else -> 1
                }
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.horizontalGradient(listOf(IslamicGreenPrimary, Color(0xFF0A3823))))
                                .padding(18.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(40.dp))
                                Text("نتيجة اختبار الحفظ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Text(
                                    text = "${toArabicDigits(correctCount)} من ${toArabicDigits(total)} ($pct%)",
                                    color = Color(0xFFFDE68A),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 26.sp
                                )
                                Text(
                                    text = "أطول سلسلة إجابات صحيحة: ${toArabicDigits(bestStreak)}",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 12.sp
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (activeSessionScope == HifzQuizScope.CURRENT_SURAH) {
                                        Button(
                                            onClick = {
                                                onRecordMastery(selectedSurah.id, recommendedMastery)
                                                Toast.makeText(
                                                    context,
                                                    "تم تسجيل نتيجة سورة ${selectedSurah.nameArabic} في جدول المراجعة ✅",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = IslamicGoldPrimary),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("اعتماد لسورة ${selectedSurah.nameArabic}", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { startQuiz() },
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("اختبار جديد", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = CircleShape, color = IslamicGreenLight, modifier = Modifier.size(42.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Quiz, contentDescription = null, tint = IslamicGreenPrimary)
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("مُختبِر الحفظ التلقائي", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = IslamicGreenPrimary)
                                Text(
                                    "أسئلة تلقائية فورية من النص القرآني لتثبيت حفظك دون إنترنت",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        HorizontalDivider()

                        Text("١. اختر نوع الاختبار:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        HifzQuizMode.entries.forEach { itemMode ->
                            val selected = mode == itemMode
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) IslamicGreenLight else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = BorderStroke(
                                    1.2.dp,
                                    if (selected) IslamicGreenPrimary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { mode = itemMode }
                                    .testTag("hifz_quiz_mode_${itemMode.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = selected, onClick = { mode = itemMode })
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text(itemMode.titleArabic, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                        Text(itemMode.subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        Text("٢. اختر نطاق الاختبار:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(HifzQuizScope.entries) { sc ->
                                val lbl = if (sc == HifzQuizScope.CURRENT_SURAH) "سورة ${selectedSurah.nameArabic}" else sc.label
                                FilterChip(
                                    selected = scope == sc,
                                    onClick = { scope = sc },
                                    label = { Text(lbl, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.testTag("hifz_quiz_scope_${sc.name.lowercase()}")
                                )
                            }
                        }

                        Button(
                            onClick = { startQuiz() },
                            colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("hifz_quiz_start_btn")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ابدأ اختبار الحفظ (٨ أسئلة)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
        } else {
            // Active Question Card
            val q = sessionQuestions[currentIndex]
            val progress = (currentIndex + 1).toFloat() / sessionQuestions.size.toFloat()

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "السؤال ${toArabicDigits(currentIndex + 1)} من ${toArabicDigits(sessionQuestions.size)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = IslamicGreenPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = RoundedCornerShape(10.dp), color = IslamicGoldLight) {
                            Text(
                                text = "صح: ${toArabicDigits(correctCount)} • سلسلة ${toArabicDigits(streak)}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGoldDark,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        TextButton(onClick = { sessionQuestions = emptyList() }) {
                            Text("إنهاء", fontSize = 12.sp, color = Color(0xFFDC2626))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = IslamicGreenPrimary
                )
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = IslamicGreenLight.copy(alpha = 0.45f)),
                    border = BorderStroke(1.dp, IslamicGreenPrimary.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = q.promptLabel,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = IslamicGreenPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = q.promptText,
                            fontFamily = AmiriFontFamily,
                            fontSize = 21.sp,
                            lineHeight = 36.sp,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            items(q.options.indices.toList()) { idx ->
                val optionText = q.options[idx]
                val isAnswered = selectedOption != null
                val isCorrectOption = idx == q.correctOptionIndex
                val isUserChoice = idx == selectedOption

                val isDarkSurface = MaterialTheme.colorScheme.surface.red < 0.35f
                val bg = when {
                    !isAnswered -> MaterialTheme.colorScheme.surface
                    isCorrectOption -> if (isDarkSurface) Color(0xFF0E2920) else Color(0xFFDCFCE7)
                    isUserChoice -> if (isDarkSurface) Color(0xFF331416) else Color(0xFFFEE2E2)
                    else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                }
                val border = when {
                    !isAnswered -> MaterialTheme.colorScheme.outlineVariant
                    isCorrectOption -> Color(0xFF16A34A)
                    isUserChoice -> Color(0xFFDC2626)
                    else -> MaterialTheme.colorScheme.outlineVariant
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = bg,
                    border = BorderStroke(1.2.dp, border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isAnswered) {
                            selectedOption = idx
                            if (idx == q.correctOptionIndex) {
                                correctCount++
                                streak++
                                if (streak > bestStreak) bestStreak = streak
                            } else {
                                streak = 0
                            }
                        }
                        .testTag("hifz_quiz_option_$idx")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = optionText,
                            fontFamily = if (q.mode == HifzQuizMode.IDENTIFY_SURAH) null else AmiriFontFamily,
                            fontSize = if (q.mode == HifzQuizMode.IDENTIFY_SURAH) 14.5.sp else 18.sp,
                            lineHeight = 28.sp,
                            fontWeight = if (isAnswered && isCorrectOption) FontWeight.Bold else FontWeight.Medium,
                            color = if (isAnswered && (isCorrectOption || isUserChoice)) {
                                if (isDarkSurface) Color(0xFFF9FAFB) else Color(0xFF111827)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (isAnswered && isCorrectOption) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF16A34A))
                        } else if (isAnswered && isUserChoice) {
                            Icon(Icons.Filled.Cancel, contentDescription = null, tint = Color(0xFFDC2626))
                        }
                    }
                }
            }

            if (selectedOption != null) {
                item {
                    val isRight = selectedOption == q.correctOptionIndex
                    val isDarkSurface = MaterialTheme.colorScheme.surface.red < 0.35f
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isRight) {
                            if (isDarkSurface) Color(0xFF0E2920) else Color(0xFFECFDF5)
                        } else {
                            if (isDarkSurface) Color(0xFF2B210E) else Color(0xFFFFFBEB)
                        },
                        border = BorderStroke(1.dp, if (isRight) IslamicGreenPrimary else IslamicGoldPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isRight) "أحسنت! إجابة صحيحة 🌟" else "راجع الموضع لتثبيته:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (isRight) {
                                    if (isDarkSurface) Color(0xFF34D399) else IslamicGreenPrimary
                                } else {
                                    if (isDarkSurface) IslamicGoldPrimary else IslamicGoldDark
                                }
                            )
                            Text(
                                text = q.revealFullAnswer,
                                fontFamily = AmiriFontFamily,
                                fontSize = 16.sp,
                                lineHeight = 26.sp,
                                color = if (isDarkSurface) Color(0xFFF3F4F6) else Color(0xFF1F2937)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onOpenSurahInMushaf(q.surah.id) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("فتح في المصحف", fontSize = 12.sp)
                                }
                                Button(
                                    onClick = {
                                        if (currentIndex < sessionQuestions.lastIndex) {
                                            currentIndex++
                                            selectedOption = null
                                        } else {
                                            finished = true
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("hifz_quiz_next_btn")
                                ) {
                                    Text(
                                        if (currentIndex < sessionQuestions.lastIndex) "السؤال التالي" else "عرض النتيجة",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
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
