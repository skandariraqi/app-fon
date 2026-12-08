package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.QuranData
import com.example.data.QuranThematicIndexData
import com.example.data.QuranThemeTopic
import com.example.data.ThematicAyahRef
import com.example.service.QuranAudioController
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

/**
 * Interactive Thematic Quran Index (الفهرس الموضوعي لآيات القرآن) shown inside QuranScreen.
 * Lets users browse 10 spiritual topics, listen to any Ayah, jump straight to its Mushaf page,
 * or open it directly in the Dawah Card Designer.
 */
@Composable
fun QuranThematicTopicSelector(
    selectedTopicId: String,
    onSelectTopic: (String) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quran_thematic_topic_chips")
    ) {
        items(QuranThematicIndexData.topics, key = { it.id }) { topic ->
            val selected = topic.id == selectedTopicId
            FilterChip(
                selected = selected,
                onClick = { onSelectTopic(topic.id) },
                label = {
                    Text(
                        text = topic.title,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = IslamicGreenPrimary,
                    selectedLabelColor = Color.White
                ),
                modifier = Modifier.testTag("thematic_topic_${topic.id}")
            )
        }
    }
}

@Composable
fun QuranThematicHeaderBanner(topic: QuranThemeTopic) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = IslamicGreenLight.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, IslamicGreenPrimary.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = CircleShape, color = IslamicGreenPrimary, modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.AutoStories, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(20.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(topic.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = IslamicGreenPrimary)
                Text(
                    "${topic.subtitle} • ${toArabicDigits(topic.verses.size)} آيات مختارة",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun QuranThematicVerseCard(
    ref: ThematicAyahRef,
    onOpenPage: (Int) -> Unit,
    onShareAsCard: (text: String, source: String) -> Unit
) {
    val surah = remember(ref.surahId) { QuranThematicIndexData.resolveSurah(ref) }
    val ayahText = remember(ref.surahId, ref.ayahNumber) { QuranThematicIndexData.resolveAyahText(ref) }
    val approxPage = remember(ref.surahId, ref.ayahNumber) {
        QuranData.getApproxPageForAyah(ref.surahId, ref.ayahNumber)
    }
    val audioController = remember { QuranAudioController.getInstance() }
    val audioState by audioController.state.collectAsState()
    val isThisPlaying = audioState.isPlaying &&
        audioState.currentSurah?.id == surah.id &&
        audioState.activeAyahNumber == ref.ayahNumber

    if (ayahText.isBlank()) return

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (isThisPlaying) IslamicGoldPrimary else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenPage(approxPage) }
            .testTag("thematic_verse_${ref.surahId}_${ref.ayahNumber}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = RoundedCornerShape(8.dp), color = IslamicGreenLight) {
                    Text(
                        text = "سورة ${surah.nameArabic} • آية ${toArabicDigits(ref.ayahNumber)}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslamicGreenPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = "صفحة ${toArabicDigits(approxPage)}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "﴿$ayahText﴾",
                fontFamily = AmiriFontFamily,
                fontSize = 20.sp,
                lineHeight = 34.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = IslamicGoldLight.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "💡 ${ref.benefitNote}",
                    fontSize = 11.5.sp,
                    color = IslamicGoldDark,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalButton(
                    onClick = { onOpenPage(approxPage) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("في المصحف", fontSize = 11.5.sp, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        if (isThisPlaying) {
                            audioController.stop()
                        } else {
                            audioController.seekToAyah(surah, ref.ayahNumber)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        if (isThisPlaying) Icons.Filled.Stop else Icons.Filled.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isThisPlaying) "إيقاف" else "استماع", fontSize = 11.5.sp, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onShareAsCard("﴿$ayahText﴾", "سورة ${surah.nameArabic} • الآية ${ref.ayahNumber}")
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("بطاقة", fontSize = 11.5.sp, maxLines = 1)
                }
            }
        }
    }
}
