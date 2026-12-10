package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.QuranData
import com.example.data.Surah
import com.example.service.RecitationMistakeRecord
import com.example.service.RecitationMistakeType
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ornate Surah Header Cartouche inspired by classic Medina Mushaf & Maher design.
 */
@Composable
fun MaherSurahCartouche(
    surahNameArabic: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val accentOutline = if (isDark) Color(0xFFB5A9D4) else Color(0xFF4A3D58)
    val warmAccent = if (isDark) Color(0xFFE09F67) else Color(0xFFC4643E)
    val fillTint = if (isDark) Color(0xFF1E2228) else Color(0xFFF6F2EC)
    val textColor = if (isDark) Color(0xFFF3EFE8) else Color(0xFF1F1D26)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cy = h / 2f
            val insetX = 34.dp.toPx()

            // Outer graceful double frame
            drawRoundRect(
                color = fillTint,
                topLeft = Offset(insetX, 6.dp.toPx()),
                size = Size(w - insetX * 2f, h - 12.dp.toPx()),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
            )
            drawRoundRect(
                color = accentOutline,
                topLeft = Offset(insetX, 6.dp.toPx()),
                size = Size(w - insetX * 2f, h - 12.dp.toPx()),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                style = Stroke(width = 1.6.dp.toPx())
            )
            drawRoundRect(
                color = warmAccent.copy(alpha = 0.65f),
                topLeft = Offset(insetX + 4.dp.toPx(), 10.dp.toPx()),
                size = Size(w - (insetX + 4.dp.toPx()) * 2f, h - 20.dp.toPx()),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                style = Stroke(width = 0.9.dp.toPx())
            )

            // Left & Right Arabesque pointed wing medallions
            fun drawSideWing(tipX: Float, baseX: Float) {
                val wingPath = Path().apply {
                    moveTo(baseX, 8.dp.toPx())
                    quadraticTo((tipX + baseX) / 2f, 10.dp.toPx(), tipX, cy)
                    quadraticTo((tipX + baseX) / 2f, h - 10.dp.toPx(), baseX, h - 8.dp.toPx())
                    close()
                }
                drawPath(wingPath, color = warmAccent.copy(alpha = 0.2f))
                drawPath(wingPath, color = accentOutline, style = Stroke(width = 1.5.dp.toPx()))
                val dotX = (tipX * 0.45f + baseX * 0.55f)
                drawCircle(color = warmAccent, radius = 3.5.dp.toPx(), center = Offset(dotX, cy))
            }

            drawSideWing(tipX = 4.dp.toPx(), baseX = insetX)
            drawSideWing(tipX = w - 4.dp.toPx(), baseX = w - insetX)
        }

        Text(
            text = "سُورَةُ $surahNameArabic",
            fontFamily = AmiriFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 23.sp,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Ornate Octagonal Ayah Number Rosette matching the Medina Mushaf aesthetic.
 */
@Composable
fun MaherAyahRosette(
    ayahNumber: Int,
    isHighlighted: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val borderStroke = if (isHighlighted) {
        IslamicGreenPrimary
    } else if (isDark) {
        Color(0xFF9F96B8)
    } else {
        Color(0xFF5A4E6A)
    }
    val innerFill = if (isHighlighted) {
        IslamicGreenLight
    } else if (isDark) {
        Color(0xFF2A2524)
    } else {
        Color(0xFFF6E7DB)
    }
    val dotColor = if (isHighlighted) IslamicGreenPrimary else Color(0xFFD66A43)
    val numColor = if (isDark && !isHighlighted) Color(0xFFF3ECE6) else Color(0xFF2A2233)

    Box(
        modifier = modifier
            .padding(horizontal = 3.dp, vertical = 2.dp)
            .size(34.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension * 0.44f
            val innerR = size.minDimension * 0.35f

            val octPath = Path()
            for (i in 0 until 8) {
                val angle = (i * 45.0 - 90.0) * PI / 180.0
                val r = if (i % 2 == 0) outerR else outerR * 0.88f
                val x = cx + (r * cos(angle)).toFloat()
                val y = cy + (r * sin(angle)).toFloat()
                if (i == 0) octPath.moveTo(x, y) else octPath.lineTo(x, y)
            }
            octPath.close()

            drawPath(octPath, color = innerFill)
            drawPath(octPath, color = borderStroke, style = Stroke(width = 1.3.dp.toPx()))
            drawCircle(
                color = borderStroke.copy(alpha = 0.55f),
                radius = innerR,
                center = Offset(cx, cy),
                style = Stroke(width = 0.8.dp.toPx())
            )
            // Subtle cardinal coral dots like Medina Mushaf rosettes
            val dotR = 1.6.dp.toPx()
            drawCircle(dotColor, dotR, Offset(cx, cy - outerR + 3.dp.toPx()))
            drawCircle(dotColor, dotR, Offset(cx, cy + outerR - 3.dp.toPx()))
        }

        Text(
            text = toArabicDigits(ayahNumber),
            fontFamily = AmiriFontFamily,
            fontSize = if (ayahNumber >= 100) 10.sp else 12.sp,
            fontWeight = FontWeight.Bold,
            color = numColor,
            maxLines = 1
        )
    }
}

/**
 * Bottom Sheet showing all caught mistakes & corrections in the live recitation session,
 * with direct Sheikh Ayah audio playback so the learner corrects pronunciation immediately.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaherMistakesBottomSheet(
    mistakes: List<RecitationMistakeRecord>,
    totalRecitedWords: Int,
    accuracyPercent: Int,
    onListenToAyah: (surahId: Int, ayahNumber: Int) -> Unit,
    onClearMistakes: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFFEE2E2),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.FactCheck,
                                contentDescription = null,
                                tint = Color(0xFFB91C1C),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "سجل الأخطاء والتصحيح",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "الدقة ${toArabicDigits(accuracyPercent)}% • كلمات مُسمَّعة: ${toArabicDigits(totalRecitedWords)}",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (mistakes.isNotEmpty()) {
                    TextButton(
                        onClick = onClearMistakes,
                        modifier = Modifier.testTag("maher_clear_mistakes_btn")
                    ) {
                        Text("مسح السجل", fontSize = 12.sp, color = Color(0xFFB91C1C))
                    }
                }
            }

            if (mistakes.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = IslamicGreenLight.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.Verified,
                            contentDescription = null,
                            tint = IslamicGreenPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "ما شاء الله! لا توجد أخطاء مسجّلة حتى الآن",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = IslamicGreenPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "واصل التلاوة بتمهّل، وسيُنبّهك «سَدْف» تلقائياً عند أي سقط أو خطأ ويحفظه للمراجعة.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(mistakes, key = { it.id }) { mistake ->
                        val badgeColor = when (mistake.mistakeType) {
                            RecitationMistakeType.WRONG_WORD -> Color(0xFFDC2626)
                            RecitationMistakeType.SKIPPED_WORD -> Color(0xFFD97706)
                            RecitationMistakeType.HESITATION_HINT -> Color(0xFF6366F1)
                        }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "سورة ${mistake.surahName} • آية ${toArabicDigits(mistake.ayahNumber)}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = badgeColor.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = mistake.mistakeType.labelArabic,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "الصواب: «${mistake.expectedWord}»",
                                            fontFamily = AmiriFontFamily,
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGreenPrimary
                                        )
                                        if (mistake.heardText.isNotBlank()) {
                                            Text(
                                                text = "الملاحظة: ${mistake.heardText}",
                                                fontSize = 11.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = { onListenToAyah(mistake.surahId, mistake.ayahNumber) },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = IslamicGreenLight,
                                            contentColor = IslamicGreenPrimary
                                        )
                                    ) {
                                        Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("استمع", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

/**
 * Clean Surah & Page Jump Dialog for choosing any Surah or Medina Mushaf page (1..604).
 */
@Composable
fun MaherSurahAndPagePickerDialog(
    currentPage: Int,
    onSelectPage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var pageInput by remember(currentPage) { mutableStateOf(currentPage.toString()) }

    val filteredSurahs = remember(searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) QuranData.surahs
        else QuranData.surahs.filter {
            it.nameArabic.contains(q, ignoreCase = true) ||
                it.id.toString() == q
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("اختر السورة أو رقم الصفحة", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Direct Page Jump Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = pageInput,
                        onValueChange = { txt -> pageInput = txt.filter { it.isDigit() }.take(3) },
                        label = { Text("رقم الصفحة (1 - 604)", fontSize = 11.5.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val p = pageInput.toIntOrNull()?.coerceIn(1, 604) ?: currentPage
                            onSelectPage(p)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                    ) {
                        Text("انتقال", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث عن سورة (مثل: البقرة، الملك، النبأ...)", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filteredSurahs, key = { it.id }) { surah: Surah ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectPage(surah.page)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${toArabicDigits(surah.id)}. سورة ${surah.nameArabic}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "ص ${toArabicDigits(surah.page)} • ${toArabicDigits(surah.ayahCount)} آية",
                                    fontSize = 11.5.sp,
                                    color = IslamicGoldDark
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}
