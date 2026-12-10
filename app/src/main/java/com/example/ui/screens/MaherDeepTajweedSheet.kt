package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.Ayah
import com.example.data.MushafPageData
import com.example.data.TajweedCoachCurriculum
import com.example.data.TajweedColorizer
import com.example.service.TajweedAudioPlayer
import com.example.service.TajweedAudioRecorder
import com.example.service.TajweedCoachViewModel
import com.example.service.TajweedEvalUiState
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

/**
 * Deep Tajweed audio evaluation sheet directly accessible inside Maher Voice Recitation mode.
 * Lets the user select any Ayah on the current Mushaf page, listen to the Sheikh, record their
 * recitation, and receive a full Makharij/Ghunnah/Madd Tajweed report.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaherDeepTajweedSheet(
    pageData: MushafPageData,
    onDismiss: () -> Unit,
    coachViewModel: TajweedCoachViewModel = viewModel(key = "maher_deep_tajweed_vm")
) {
    val context = LocalContext.current
    val evalState by coachViewModel.evalState.collectAsState()
    val pageAyat = remember(pageData) {
        pageData.surahs.flatMap { surahOnPage ->
            surahOnPage.ayat.map { ayah ->
                PageAyahTarget(
                    surahId = surahOnPage.surah.id,
                    surahName = surahOnPage.surah.nameArabic,
                    ayah = ayah
                )
            }
        }
    }
    var selectedIdx by remember(pageData) { mutableIntStateOf(0) }
    val selectedPageAyah = pageAyat.getOrNull(selectedIdx.coerceIn(0, (pageAyat.size - 1).coerceAtLeast(0)))

    var selectedReciterIdx by remember { mutableIntStateOf(0) }
    val reciter = TajweedCoachCurriculum.coachReciters[selectedReciterIdx.coerceIn(0, TajweedCoachCurriculum.coachReciters.lastIndex)]
    val tajweedAudio = remember { TajweedAudioPlayer.getInstance() }
    val audioUiState by tajweedAudio.audioState.collectAsState()
    val sheikhKey = selectedPageAyah?.let { "maher_deep_${reciter.id}_${it.surahId}_${it.ayah.number}" } ?: ""
    val isPlayingSheikh = audioUiState.playingSnippetId == sheikhKey && !audioUiState.isBuffering
    val isBufferingSheikh = audioUiState.playingSnippetId == sheikhKey && audioUiState.isBuffering

    val latestSelected by rememberUpdatedState(selectedPageAyah)
    val recorder = remember {
        TajweedAudioRecorder(
            context = context,
            onMaxDurationReached = { bytes ->
                val target = latestSelected ?: return@TajweedAudioRecorder
                coachViewModel.evaluateFreeAyahRecitation(
                    audioBytes = bytes,
                    surahName = target.surahName,
                    ayahLabel = "آية ${target.ayah.number}",
                    expectedText = target.ayah.text
                )
            }
        )
    }
    val recorderState by recorder.state.collectAsState()

    LaunchedEffect(selectedIdx) {
        tajweedAudio.stop()
        recorder.clearClip()
        coachViewModel.resetEvaluation()
    }

    LaunchedEffect(evalState) {
        val res = evalState as? TajweedEvalUiState.Result ?: return@LaunchedEffect
        val target = selectedPageAyah ?: return@LaunchedEffect
        if (!res.feedback.passed && res.feedback.replaySheikhRecommended) {
            val url = reciter.getAyahAudioUrl(target.surahId, target.ayah.number)
            if (url != null) {
                tajweedAudio.playSnippet(sheikhKey, url, context)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            tajweedAudio.stop()
            recorder.release()
            coachViewModel.resetEvaluation()
        }
    }

    fun startRec() {
        tajweedAudio.stop()
        coachViewModel.resetEvaluation()
        recorder.startRecording()
    }

    fun stopAndAnalyze() {
        val target = selectedPageAyah ?: return
        val bytes = recorder.stopRecordingAndGetAudioBytes() ?: return
        coachViewModel.evaluateFreeAyahRecitation(
            audioBytes = bytes,
            surahName = target.surahName,
            ayahLabel = "آية ${target.ayah.number}",
            expectedText = target.ayah.text
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRec()
        else Toast.makeText(context, "يرجى منح إذن الميكروفون للتقييم التجويدي", Toast.LENGTH_LONG).show()
    }

    fun onMicTap() {
        if (evalState is TajweedEvalUiState.Evaluating) return
        if (recorderState.isRecording) {
            stopAndAnalyze()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) startRec() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "فحص تجويدي عميق لصفحة ${toArabicDigits(pageData.pageNumber)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = "اختر آية من الصفحة، سجّل تلاوتك، واحصل على تصحيح للغنن والمدود والمخارج",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق")
                }
            }

            // Ayah selector chips for current page
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(pageAyat) { idx, item ->
                    FilterChip(
                        selected = idx == selectedIdx,
                        onClick = { selectedIdx = idx },
                        label = { Text("${item.surahName}: ${toArabicDigits(item.ayah.number)}", fontSize = 12.sp, softWrap = false, maxLines = 1) }
                    )
                }
            }

            // Reciter & educational speed selector
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(TajweedCoachCurriculum.coachReciters) { idx, r ->
                    FilterChip(
                        selected = idx == selectedReciterIdx,
                        onClick = {
                            selectedReciterIdx = idx
                            tajweedAudio.stop()
                        },
                        label = { Text(r.name, fontSize = 11.5.sp, softWrap = false, maxLines = 1) }
                    )
                }
                itemsIndexed(listOf(0.75f to "٠.٧٥× بطيء", 0.85f to "٠.٨٥×", 1.0f to "١.٠×")) { _, (spd, label) ->
                    FilterChip(
                        selected = kotlin.math.abs(audioUiState.playbackSpeed - spd) < 0.03f,
                        onClick = { tajweedAudio.setPlaybackSpeed(spd) },
                        label = { Text(label, fontSize = 11.5.sp, softWrap = false, maxLines = 1) }
                    )
                }
            }

            selectedPageAyah?.let { target ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val baseColor = MaterialTheme.colorScheme.onSurface
                    val isNight = MaterialTheme.colorScheme.surface.red < 0.35f
                    val colorized = remember(target.ayah.text, baseColor, isNight) {
                        TajweedColorizer.colorize(target.ayah.text, baseColor, isNight)
                    }
                    Text(
                        text = colorized,
                        fontFamily = AmiriFontFamily,
                        fontSize = 22.sp,
                        lineHeight = 38.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(14.dp)
                    )
                }

                // Listen to Sheikh + Record buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val url = reciter.getAyahAudioUrl(target.surahId, target.ayah.number)
                            if (url != null) {
                                tajweedAudio.playSnippet(sheikhKey, url, context)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (isBufferingSheikh) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else {
                            Icon(
                                if (isPlayingSheikh) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPlayingSheikh) "إيقاف القارئ" else "اسمع القارئ",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }

                    Button(
                        onClick = { onMicTap() },
                        enabled = evalState !is TajweedEvalUiState.Evaluating,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("maher_deep_tajweed_mic_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (recorderState.isRecording) Color(0xFFDC2626) else IslamicGreenPrimary
                        )
                    ) {
                        if (evalState is TajweedEvalUiState.Evaluating) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("جاري التحليل...", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        } else {
                            Icon(
                                if (recorderState.isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (recorderState.isRecording) {
                                    "إيقاف (${toArabicDigits(recorderState.elapsedSeconds)}ث)"
                                } else {
                                    "سجّل للتقييم"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                if (recorderState.isRecording) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TajweedLiveWaveform(amplitude = recorderState.amplitude, isRecording = true)
                    }
                }

                audioUiState.errorMessage?.let { err ->
                    Text(text = err, fontSize = 12.sp, color = Color(0xFFDC2626))
                }

                when (val s = evalState) {
                    is TajweedEvalUiState.Result -> {
                        TajweedEvaluationResultCard(
                            feedback = s.feedback,
                            hasOwnRecording = recorderState.hasRecordedClip,
                            isPlayingSheikh = isPlayingSheikh,
                            isPlayingOwnVoice = recorderState.isPlayingBackOwnVoice,
                            hasNextDrillOrLesson = selectedIdx < pageAyat.lastIndex,
                            nextActionLabel = "الآية التالية",
                            onReplaySheikh = {
                                val url = reciter.getAyahAudioUrl(target.surahId, target.ayah.number)
                                if (url != null) tajweedAudio.playSnippet(sheikhKey, url, context)
                            },
                            onToggleOwnRecording = { recorder.togglePlaybackOwnRecording() },
                            onRetryRecitation = { onMicTap() },
                            onAdvanceNext = {
                                if (selectedIdx < pageAyat.lastIndex) selectedIdx += 1
                            }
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
        }
    }
}

private data class PageAyahTarget(
    val surahId: Int,
    val surahName: String,
    val ayah: Ayah
)

