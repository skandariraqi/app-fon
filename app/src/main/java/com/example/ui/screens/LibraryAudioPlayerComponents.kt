package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.ArabicTtsVoice
import com.example.service.LibraryAudioState
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

/**
 * Floating audio narration mini-player for the Islamic Library in سَدْف.
 * Features live sentence captioning, prev/next sentence skipping, speed selector,
 * and Arabic voice picker for accurate, pleasant listening.
 */
@Composable
fun LibraryAudioMiniPlayerBar(
    audioState: LibraryAudioState,
    onTogglePlayPause: () -> Unit,
    onPreviousChunk: () -> Unit = {},
    onNextChunk: () -> Unit = {},
    onCycleSpeed: () -> Unit,
    onSelectVoice: (String) -> Unit = {},
    onStop: () -> Unit
) {
    if (audioState.activeItemId == null) return

    var showVoicePicker by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("library_audio_mini_player"),
        shape = RoundedCornerShape(18.dp),
        color = IslamicGreenPrimary,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            // Header: Title + Voice Picker + Speed + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(IslamicGoldPrimary.copy(alpha = 0.24f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (audioState.isSpeaking) Icons.Filled.GraphicEq else Icons.Filled.RecordVoiceOver,
                        contentDescription = null,
                        tint = Color(0xFFFDE68A),
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = audioState.activeTitle,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(if (audioState.isSpeaking) "قراءة صوتية دقيقة" else if (audioState.isPaused) "متوقف مؤقتاً" else "جاهز")
                            if (audioState.totalChunks > 0) {
                                append(" • مقطع ${(audioState.currentChunkIndex + 1).coerceAtMost(audioState.totalChunks)}/${audioState.totalChunks}")
                            }
                        },
                        color = Color(0xFFD1FAE5),
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Voice Picker button (shown when Arabic voices are detected)
                if (audioState.availableVoices.size > 1) {
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clickable { showVoicePicker = true }
                            .testTag("library_audio_voice_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.RecordVoiceOver,
                                contentDescription = "اختيار الصوت العربي",
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "الصوت",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Speed cycle badge
                Surface(
                    color = Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .clickable(onClick = onCycleSpeed)
                        .testTag("library_audio_speed_btn")
                ) {
                    Text(
                        text = "${String.format(java.util.Locale.US, "%.2gx", audioState.speechRate)}",
                        color = Color(0xFFFDE68A),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            }

            // Live current spoken sentence caption
            if (audioState.currentChunkText.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = Color.Black.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = audioState.currentChunkText,
                        color = Color(0xFFFEF3C7),
                        fontSize = 11.5.sp,
                        lineHeight = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (audioState.errorMessage != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = audioState.errorMessage,
                    color = Color(0xFFFCA5A5),
                    fontSize = 11.sp
                )
            }

            // Playback controls row (Previous / Play-Pause / Next / Stop)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = audioState.selectedVoiceName,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onPreviousChunk,
                        enabled = audioState.currentChunkIndex > 0,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("library_audio_prev_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = "المقطع السابق",
                            tint = if (audioState.currentChunkIndex > 0) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(IslamicGoldPrimary.copy(alpha = 0.26f))
                            .testTag("library_audio_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (audioState.isSpeaking) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (audioState.isSpeaking) "إيقاف مؤقت" else "متابعة الاستماع",
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    IconButton(
                        onClick = onNextChunk,
                        enabled = audioState.currentChunkIndex < (audioState.totalChunks - 1).coerceAtLeast(0),
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("library_audio_next_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = "المقطع التالي",
                            tint = if (audioState.currentChunkIndex < (audioState.totalChunks - 1).coerceAtLeast(0)) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onStop,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("library_audio_stop_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "إغلاق القارئ الصوتي",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { audioState.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = IslamicGoldPrimary,
                trackColor = Color.White.copy(alpha = 0.24f)
            )
        }
    }

    if (showVoicePicker) {
        LibraryVoicePickerDialog(
            voices = audioState.availableVoices,
            selectedVoiceId = audioState.selectedVoiceId,
            onSelect = { id ->
                onSelectVoice(id)
                showVoicePicker = false
            },
            onDismiss = { showVoicePicker = false }
        )
    }
}

@Composable
private fun LibraryVoicePickerDialog(
    voices: List<ArabicTtsVoice>,
    selectedVoiceId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختيار الصوت العربي للقارئ", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(voices, key = { it.id }) { voice ->
                    val isSelected = voice.id == selectedVoiceId
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(
                            if (isSelected) 1.5.dp else 1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(voice.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (voice.isOffline) Icons.Filled.RecordVoiceOver else Icons.Filled.CloudQueue,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = voice.displayName,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (voice.isOffline) "يعمل بدون إنترنت • استجابة فورية" else "صوت سحابي",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = "محدد",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * Self-contained floating Library audio player connected directly to [LibraryTtsController].
 */
@Composable
fun LibraryAudioMiniPlayerBar() {
    val audioState by com.example.service.LibraryTtsController.state.collectAsState()
    val speedSteps = listOf(0.75f, 0.92f, 1.05f, 1.25f)
    LibraryAudioMiniPlayerBar(
        audioState = audioState,
        onTogglePlayPause = { com.example.service.LibraryTtsController.togglePlayPause() },
        onPreviousChunk = { com.example.service.LibraryTtsController.previousChunk() },
        onNextChunk = { com.example.service.LibraryTtsController.nextChunk() },
        onCycleSpeed = {
            val currentIdx = speedSteps.indexOfFirst { kotlin.math.abs(it - audioState.speechRate) < 0.05f }
            val nextSpeed = speedSteps[(currentIdx + 1) % speedSteps.size]
            com.example.service.LibraryTtsController.setSpeechRate(nextSpeed)
        },
        onSelectVoice = { voiceId -> com.example.service.LibraryTtsController.selectVoice(voiceId) },
        onStop = { com.example.service.LibraryTtsController.stop() }
    )
}

/**
 * Compact listen/pause pill button placed inside any Library article card or detail sheet.
 */
@Composable
fun LibraryListenButton(
    itemId: String,
    title: String,
    fullText: String,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val audioState by com.example.service.LibraryTtsController.state.collectAsState()
    val isThisActive = audioState.activeItemId == itemId
    val isThisSpeaking = isThisActive && audioState.isSpeaking

    LibraryListenPillButton(
        isThisItemPlaying = isThisSpeaking,
        onClick = {
            if (isThisActive) {
                com.example.service.LibraryTtsController.togglePlayPause()
            } else {
                com.example.service.LibraryTtsController.speakRawText(
                    context = context,
                    itemId = itemId,
                    title = title,
                    text = fullText
                )
            }
        },
        modifier = modifier.testTag("library_listen_btn_$itemId")
    )
}

@Composable
fun LibraryListenPillButton(
    isThisItemPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isThisItemPlaying) IslamicGreenPrimary else IslamicGreenLight,
        border = BorderStroke(1.dp, IslamicGreenPrimary.copy(alpha = 0.35f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isThisItemPlaying) Icons.Filled.Pause else Icons.Filled.VolumeUp,
                contentDescription = if (isThisItemPlaying) "إيقاف القراءة" else "استمع للمادة",
                tint = if (isThisItemPlaying) Color(0xFFFDE68A) else IslamicGreenPrimary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = if (isThisItemPlaying) "إيقاف مؤقت" else "استمع للمادة",
                color = if (isThisItemPlaying) Color.White else IslamicGreenPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
    }
}
