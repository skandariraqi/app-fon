package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.QuranSciencesData
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

// ==================== علوم القرآن وأصول الفقه ====================

@Composable
fun QuranSciencesAndUsulTab(
    savedIds: Set<String>,
    onToggleSave: (String) -> Unit
) {
    val context = LocalContext.current
    var subTab by remember { mutableIntStateOf(0) }

    val subTabRow: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                label = {
                    Text(
                        "علوم القرآن (${QuranSciencesData.quranSciences.size})",
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("quran_sciences_subtab_0")
            )
            FilterChip(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                label = {
                    Text(
                        "أصول الفقه (${QuranSciencesData.usulLessons.size})",
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("quran_sciences_subtab_1")
            )
        }
    }

    if (subTab == 0) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { subTabRow() }
            item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(listOf(IslamicGreenPrimary, Color(0xFF0A3D23)))
                                )
                                .padding(15.dp)
                        ) {
                            Column {
                                Text(
                                    text = "مدخل إلى علوم القرآن وأصول التفسير",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "الوحي وجمع المصحف، المكي والمدني، أسباب النزول، المحكم والمتشابه، القراءات العشر، وجوه الإعجاز، ومناهج التفسير والحفظ.",
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = Color(0xFFD1FAE5)
                                )
                            }
                        }
                    }
                }

                items(QuranSciencesData.quranSciences, key = { it.id }) { lesson ->
                    var isExpanded by remember { mutableStateOf(false) }
                    val saveKey = "qs_${lesson.id}"
                    val isSaved = saveKey in savedIds

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isExpanded = !isExpanded }
                            .testTag("quran_science_${lesson.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(color = IslamicGreenLight, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = lesson.badge,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = IslamicGreenPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onToggleSave(saveKey) },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                            contentDescription = "حفظ",
                                            tint = if (isSaved) IslamicGoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Icon(
                                        if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = null,
                                        tint = IslamicGoldPrimary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = lesson.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = IslamicGreenPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = lesson.summary,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            AnimatedVisibility(visible = isExpanded) {
                                Column(modifier = Modifier.padding(top = 10.dp)) {
                                    Divider()
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = lesson.details,
                                        fontSize = 13.5.sp,
                                        lineHeight = 22.sp
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Surface(
                                        color = IslamicGoldLight,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = lesson.proof,
                                            fontFamily = AmiriFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.5.sp,
                                            lineHeight = 24.sp,
                                            color = IslamicGoldDark,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    lesson.keyPoints.forEach { pt ->
                                        Text(
                                            text = "• $pt",
                                            fontSize = 13.sp,
                                            lineHeight = 20.sp,
                                            modifier = Modifier.padding(vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "المراجع: ${lesson.sourceRef}",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = IslamicGoldPrimary
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LibraryListenButton(
                                            itemId = saveKey,
                                            title = lesson.title,
                                            fullText = "${lesson.details}. ${lesson.proof}. ${lesson.keyPoints.joinToString(". ")}"
                                        )
                                        TextButton(
                                            onClick = {
                                                shareLibraryText(
                                                    context,
                                                    lesson.title,
                                                    "${lesson.details}\n\n${lesson.proof}\n\nالمراجع: ${lesson.sourceRef}"
                                                )
                                            }
                                        ) {
                                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("مشاركة", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { subTabRow() }
                items(QuranSciencesData.usulLessons, key = { it.id }) { lesson ->
                    var isExpanded by remember { mutableStateOf(false) }
                    val saveKey = "usul_${lesson.id}"
                    val isSaved = saveKey in savedIds

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isExpanded = !isExpanded }
                            .testTag("usul_lesson_${lesson.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(color = IslamicGoldLight, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = lesson.badge,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = IslamicGoldDark,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onToggleSave(saveKey) },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                            contentDescription = "حفظ",
                                            tint = if (isSaved) IslamicGoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Icon(
                                        if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = null,
                                        tint = IslamicGoldPrimary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = lesson.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = IslamicGreenPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = lesson.summary,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            AnimatedVisibility(visible = isExpanded) {
                                Column(modifier = Modifier.padding(top = 10.dp)) {
                                    Divider()
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = lesson.details,
                                        fontSize = 13.5.sp,
                                        lineHeight = 22.sp
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Surface(
                                        color = IslamicGreenLight.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "💡 مثال تطبيقي: ${lesson.example}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = IslamicGreenPrimary,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "المراجع: ${lesson.sourceRef}",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGoldPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        LibraryListenButton(
                                            itemId = saveKey,
                                            title = lesson.title,
                                            fullText = "${lesson.details}. مثال تطبيقي: ${lesson.example}"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
}

// ==================== فتاوى ونوازل معاصرة موثقة ====================

@Composable
fun ContemporaryFatwasTab(
    savedIds: Set<String>,
    onToggleSave: (String) -> Unit
) {
    val context = LocalContext.current
    val categories = remember { QuranSciencesData.contemporaryFatwas.map { it.category }.distinct() }
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    val filteredFatwas = remember(selectedCategory) {
        if (selectedCategory == null) QuranSciencesData.contemporaryFatwas
        else QuranSciencesData.contemporaryFatwas.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(listOf(Color(0xFF0F5132), Color(0xFF1E3A8A)))
                        )
                        .padding(15.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Verified, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "فتاوى ونوازل معاصرة موثقة",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "خلاصة قرارات المجامع الفقهية المعتبرة في الزكاة والبنوك والبطاقات والأسهم والمفطرات الطبية والتأمين والتقنية.",
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = Color(0xFFE0F2FE)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("الكل (${QuranSciencesData.contemporaryFatwas.size})") }
                    )
                }
                items(categories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        items(filteredFatwas, key = { it.id }) { fatwa ->
            var isExpanded by remember { mutableStateOf(false) }
            val saveKey = "fatwa_${fatwa.id}"
            val isSaved = saveKey in savedIds

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .testTag("fatwa_item_${fatwa.id}"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(color = IslamicGreenLight, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = fatwa.category,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGreenPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onToggleSave(saveKey) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    contentDescription = "حفظ الفتوى",
                                    tint = if (isSaved) IslamicGoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Icon(
                                if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null,
                                tint = IslamicGoldPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "س: ${fatwa.question}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.5.sp,
                        lineHeight = 24.sp,
                        color = IslamicGreenPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = IslamicGreenLight.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "الخلاصة: ${fatwa.rulingSummary}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 19.sp,
                            color = IslamicGreenPrimary,
                            modifier = Modifier.padding(9.dp)
                        )
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Column(modifier = Modifier.padding(top = 10.dp)) {
                            Divider()
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = fatwa.detailedAnswer,
                                fontSize = 13.5.sp,
                                lineHeight = 22.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = IslamicGoldLight,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "التأصيل والدليل: ${fatwa.dalil}",
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    lineHeight = 23.sp,
                                    color = IslamicGoldDark,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "المرجع: ${fatwa.referenceCouncil}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGoldPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LibraryListenButton(
                                    itemId = saveKey,
                                    title = fatwa.question,
                                    fullText = "السؤال: ${fatwa.question}. الخلاصة: ${fatwa.rulingSummary}. الجواب المفصل: ${fatwa.detailedAnswer}. الدليل: ${fatwa.dalil}"
                                )
                                TextButton(
                                    onClick = {
                                        shareLibraryText(
                                            context,
                                            fatwa.question,
                                            "${fatwa.detailedAnswer}\n\nالدليل: ${fatwa.dalil}\nالمرجع: ${fatwa.referenceCouncil}"
                                        )
                                    }
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("مشاركة", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
