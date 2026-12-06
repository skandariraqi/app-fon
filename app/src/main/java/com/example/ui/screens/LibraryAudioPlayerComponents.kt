package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.VolumeUp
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.LibraryTtsController
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

/**
 * Reusable Audio Listen Button for any Library card or detail sheet.
 * Connects directly to the singleton offline Arabic LibraryTtsController.
 */
@Composable
fun LibraryListenButton(
    itemId: String,
    title: String,
    fullText: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val context = LocalContext.current
    val tts = remember(context) { LibraryTtsController.getInstance(context) }
    val ttsState by tts.state.collectAsState()
    val isThisActive = ttsState.currentItemId == itemId && (ttsState.isSpeaking || ttsState.isPaused)

    if (compact) {
        IconButton(
            onClick = { tts.toggleSpeak(itemId, title, fullText) },
            modifier = modifier
                .size(40.dp)
                .testTag("library_listen_$itemId")
        ) {
            Icon(
                imageVector = if (isThisActive) Icons.Filled.StopCircle else Icons.Filled.VolumeUp,
                contentDescription = if (isThisActive) "إيقاف القراءة الصوتية" else "استماع صوتي للدرس",
                tint = if (isThisActive) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(21.dp)
            )
        }
    } else {
        FilledTonalButton(
            onClick = { tts.toggleSpeak(itemId, title, fullText) },
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = if (isThisActive) IslamicGreenPrimary else IslamicGreenLight,
                contentColor = if (isThisActive) Color.White else IslamicGreenPrimary
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = modifier.testTag("library_listen_$itemId")
        ) {
            Icon(
                imageVector = if (isThisActive) Icons.Filled.StopCircle else Icons.Filled.VolumeUp,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = if (isThisActive) "إيقاف" else "استماع",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Persistent bottom mini-player bar for the Library Arabic Audio Reader (القارئ الصوتي).
 * Automatically appears when a lesson is playing or paused, offering Play/Pause, Speed, Progress, and Stop.
 */
@Composable
fun LibraryAudioMiniPlayerBar(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tts = remember(context) { LibraryTtsController.getInstance(context) }
    val state by tts.state.collectAsState()

    val isVisible = state.currentItemId != null || state.errorMessage != null

    AnimatedVisibility(
        visible = isVisible,
        enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("library_audio_mini_player"),
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.45f)),
            color = Color.Transparent
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF0A3D23), IslamicGreenPrimary)
                        )
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Animated soundwave badge
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.isSpeaking) {
                            AudioEqualizerIndicator()
                        } else {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.errorMessage ?: state.currentTitle.ifBlank { "القارئ الصوتي للمكتبة" },
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = when {
                            state.errorMessage != null -> "تحقق من تفعيل محرك الصوت العربي في إعدادات الهاتف"
                            state.isPaused -> "متوقف مؤقتاً • مقطع ${state.currentChunkIndex} من ${state.totalChunks.coerceAtLeast(1)}"
                            else -> "جاري القراءة الصوتية • مقطع ${state.currentChunkIndex} من ${state.totalChunks.coerceAtLeast(1)}"
                        }
                        Text(
                            text = subtitle,
                            color = Color(0xFFD1FAE5),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Speed button (0.8x / 1.0x / 1.25x / 1.5x)
                    if (state.currentItemId != null) {
                        val speedLabel = when {
                            state.speechRate < 0.9f -> "0.8x"
                            state.speechRate < 1.15f -> "1.0x"
                            state.speechRate < 1.38f -> "1.25x"
                            else -> "1.5x"
                        }
                        Surface(
                            onClick = { tts.cycleSpeed() },
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .testTag("library_audio_speed_btn")
                        ) {
                            Text(
                                text = speedLabel,
                                color = Color(0xFFFDE68A),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }

                        // Play / Pause button
                        IconButton(
                            onClick = { tts.pauseOrResume() },
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("library_audio_play_pause_btn")
                        ) {
                            Icon(
                                imageVector = if (state.isSpeaking) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (state.isSpeaking) "إيقاف مؤقت" else "استئناف القراءة",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // Stop / Close button
                    IconButton(
                        onClick = { tts.stop() },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("library_audio_stop_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "إغلاق القارئ الصوتي",
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (state.totalChunks > 0) {
                    val progress = (state.currentChunkIndex.toFloat() / state.totalChunks.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = Color(0xFFFDE68A),
                        trackColor = Color.White.copy(alpha = 0.18f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioEqualizerIndicator() {
    val transition = rememberInfiniteTransition(label = "lib_eq")
    val bar1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq3"
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(18.dp)
    ) {
        listOf(bar1, bar2, bar3).forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .fillMaxHeight(fraction)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFFFDE68A))
            )
        }
    }
}
