package com.example.ui.screens

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.UserPreferencesRepository
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

data class FatimahTasbihStage(
    val index: Int,
    val dhikrText: String,
    val targetCount: Int
)

/**
 * Pure helper for the prophetic Tasbih of Fatimah (33-33-34) chained dhikr sequence.
 */
object TasbihSequenceHelper {
    val fatimahStages: List<FatimahTasbihStage> = listOf(
        FatimahTasbihStage(0, "سُبْحَانَ اللَّهِ", 33),
        FatimahTasbihStage(1, "الْحَمْدُ لِلَّهِ", 33),
        FatimahTasbihStage(2, "اللَّهُ أَكْبَرُ", 34)
    )

    const val COMPLETION_DHIKR =
        "لَا إِلَٰهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَىٰ كُلِّ شَيْءٍ قَدِيرٌ"

    /**
     * Given the current stage index and newly incremented count, returns:
     * Pair(nextStageIndex, completedAllThreeStages).
     */
    fun resolveNextStage(currentStageIndex: Int, countInStage: Int): Pair<Int, Boolean> {
        val safeStage = currentStageIndex.coerceIn(0, fatimahStages.lastIndex)
        val stage = fatimahStages[safeStage]
        return if (countInStage >= stage.targetCount) {
            if (safeStage < fatimahStages.lastIndex) {
                (safeStage + 1) to false
            } else {
                0 to true
            }
        } else {
            safeStage to false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasbeehScreen(
    userPrefs: UserPreferencesRepository,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val settings by userPrefs.settings.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    var showDhikrDialog by remember { mutableStateOf(false) }
    var showCustomTargetDialog by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var isPressed by remember { mutableStateOf(false) }
    var isFocusMode by rememberSaveable { mutableStateOf(false) }
    var isFatimahMode by rememberSaveable { mutableStateOf(false) }
    var fatimahStageIdx by rememberSaveable { mutableIntStateOf(0) }
    var fatimahCompletedBanner by rememberSaveable { mutableStateOf(false) }

    // Reusable single ToneGenerator released cleanly on dispose (prevents AudioTrack leak)
    val tapToneGenerator = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_SYSTEM, 45) }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { tapToneGenerator?.release() }
        }
    }

    BackHandler(enabled = isFocusMode) {
        isFocusMode = false
    }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "tasbih_scale"
    )

    val presetDhikrs = listOf(
        "سُبْحَانَ اللَّهِ",
        "الْحَمْدُ لِلَّهِ",
        "اللَّهُ أَكْبَرُ",
        "لَا إِلَٰهَ إِلَّا اللَّهُ",
        "أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ وَأَتُوبُ إِلَيْهِ",
        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ",
        "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ",
        "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ",
        "حَسْبُنَا اللَّهُ وَنِعْمَ الْوَكِيلُ"
    )

    val targetOptions = listOf(33, 34, 100, 1000)

    fun triggerFeedback(isMilestone: Boolean) {
        val shouldVibrateMilestone = isMilestone && settings.tasbihMilestoneVibration
        val shouldVibrateTap = settings.tasbihVibration
        if (shouldVibrateMilestone || shouldVibrateTap) {
            try {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                    vm.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    if (shouldVibrateMilestone) {
                        // Distinct celebratory double-pulse when completing a round (33 / 34 / 100)
                        vibrator.vibrate(
                            VibrationEffect.createWaveform(
                                longArrayOf(0L, 90L, 70L, 140L),
                                intArrayOf(0, 210, 0, 255),
                                -1
                            )
                        )
                    } else {
                        vibrator.vibrate(VibrationEffect.createOneShot(28L, 120))
                    }
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(if (shouldVibrateMilestone) 140L else 28L)
                }
            } catch (_: Exception) {
            }
        }
        if (settings.tasbihSound) {
            try {
                tapToneGenerator?.startTone(
                    if (isMilestone) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_BEEP,
                    if (isMilestone) 90 else 28
                )
            } catch (_: Exception) {
            }
        }
    }

    val activeTarget = if (isFatimahMode) {
        TasbihSequenceHelper.fatimahStages[fatimahStageIdx].targetCount
    } else {
        settings.tasbihTarget.coerceAtLeast(1)
    }

    val activeDhikrText = if (isFatimahMode) {
        TasbihSequenceHelper.fatimahStages[fatimahStageIdx].dhikrText
    } else {
        settings.currentDhikr
    }

    fun onTasbihTap() {
        fatimahCompletedBanner = false
        userPrefs.incrementTasbih()
        // Read authoritative incremented count directly from repository to avoid rapid-tap drift
        val newCount = userPrefs.settings.value.tasbihCount
        val isMilestone = activeTarget > 0 && newCount % activeTarget == 0
        triggerFeedback(isMilestone)

        if (isFatimahMode) {
            val (nextStage, completedAll) = TasbihSequenceHelper.resolveNextStage(fatimahStageIdx, newCount)
            if (completedAll) {
                fatimahStageIdx = 0
                fatimahCompletedBanner = true
                val firstStage = TasbihSequenceHelper.fatimahStages.first()
                userPrefs.resetTasbihCount()
                userPrefs.setCurrentDhikr(firstStage.dhikrText)
                userPrefs.setTasbihTarget(firstStage.targetCount)
            } else if (nextStage != fatimahStageIdx) {
                fatimahStageIdx = nextStage
                val stage = TasbihSequenceHelper.fatimahStages[nextStage]
                userPrefs.resetTasbihCount()
                userPrefs.setCurrentDhikr(stage.dhikrText)
                userPrefs.setTasbihTarget(stage.targetCount)
            }
        }

        coroutineScope.launch {
            isPressed = true
            delay(85)
            isPressed = false
        }
    }

    val cycleCount = settings.tasbihCount % activeTarget
    val progressFraction = if (settings.tasbihCount > 0 && cycleCount == 0) {
        1f
    } else {
        cycleCount.toFloat() / activeTarget.toFloat()
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "tasbih_ring_progress"
    )
    val completedRounds = settings.tasbihCount / activeTarget

    // Full-screen serene Focus Mode (tap anywhere to count)
    if (isFocusMode) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF0A2419), Color(0xFF0F3D29), Color(0xFF071B13))
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onTasbihTap() }
                .testTag("tasbih_focus_surface")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "وضع الخشوع الهادئ • المس في أي مكان",
                        color = Color(0xFFD1FAE5),
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                FilledTonalIconButton(
                    onClick = { isFocusMode = false },
                    modifier = Modifier.testTag("tasbih_exit_focus_btn")
                ) {
                    Icon(Icons.Filled.FullscreenExit, contentDescription = "إنهاء وضع التركيز")
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = activeDhikrText,
                    fontFamily = AmiriFontFamily,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFDE68A),
                    textAlign = TextAlign.Center,
                    lineHeight = 40.sp
                )
                Spacer(modifier = Modifier.height(28.dp))
                TasbihBeadRingVisual(
                    count = settings.tasbihCount,
                    target = activeTarget,
                    progress = animatedProgress,
                    scale = scale,
                    isDarkSurface = true
                )
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "حصيلة اليوم: ${settings.tasbihDailyCount} تسبيحة",
                    color = Color(0xFFA7F3D0),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("المسبحة الإلكترونية", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("tasbeeh_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { isFocusMode = true },
                        modifier = Modifier.testTag("tasbih_focus_mode_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fullscreen,
                            contentDescription = "وضع التركيز الهادئ",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { userPrefs.toggleTasbihSound(!settings.tasbihSound) },
                        modifier = Modifier.testTag("tasbih_sound_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (settings.tasbihSound) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            contentDescription = "تبديل الصوت",
                            tint = if (settings.tasbihSound) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { userPrefs.toggleTasbihVibration(!settings.tasbihVibration) },
                        modifier = Modifier.testTag("tasbih_vibration_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (settings.tasbihVibration) Icons.Filled.Vibration else Icons.Filled.PhoneAndroid,
                            contentDescription = "تبديل الاهتزاز",
                            tint = if (settings.tasbihVibration) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Mode Switcher: تسبيح حر vs تسبيح فاطمة المتسلسل (33-33-34)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !isFatimahMode,
                        onClick = {
                            isFatimahMode = false
                            fatimahCompletedBanner = false
                        },
                        label = { Text("تسبيح حر ومخصص", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tasbih_free_mode_chip")
                    )
                    FilterChip(
                        selected = isFatimahMode,
                        onClick = {
                            isFatimahMode = true
                            fatimahStageIdx = 0
                            fatimahCompletedBanner = false
                            val first = TasbihSequenceHelper.fatimahStages.first()
                            userPrefs.resetTasbihCount()
                            userPrefs.setCurrentDhikr(first.dhikrText)
                            userPrefs.setTasbihTarget(first.targetCount)
                        },
                        label = { Text("تسبيح فاطمة (33-33-34)", fontWeight = FontWeight.Bold, fontSize = 11.5.sp) },
                        leadingIcon = { Icon(Icons.Filled.Loop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tasbih_fatimah_mode_chip")
                    )
                }
            }

            // Fatimah 3-stage progress pills
            if (isFatimahMode) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TasbihSequenceHelper.fatimahStages.forEach { stage ->
                            val isActive = stage.index == fatimahStageIdx
                            val isDone = stage.index < fatimahStageIdx
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = when {
                                    isActive -> IslamicGreenPrimary
                                    isDone -> IslamicGreenLight
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = stage.dhikrText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            isActive -> Color.White
                                            isDone -> IslamicGreenPrimary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    Text(
                                        text = if (isDone) "تم ✓" else "${stage.targetCount}",
                                        fontSize = 10.sp,
                                        color = if (isActive) Color(0xFFFDE68A) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Fatimah Completion Banner
            item {
                AnimatedVisibility(visible = fatimahCompletedBanner, enter = fadeIn(), exit = fadeOut()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = IslamicGreenPrimary),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "تقبل الله ذكرك — أتممت تمام المائة!",
                                color = Color(0xFFFDE68A),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = TasbihSequenceHelper.COMPLETION_DHIKR,
                                fontFamily = AmiriFontFamily,
                                color = Color.White,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 24.sp
                            )
                        }
                    }
                }
            }

            // Stats Row (Today / Rounds / Lifetime)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TasbihStatCard(
                        label = "اليوم",
                        value = "${settings.tasbihDailyCount}",
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    TasbihStatCard(
                        label = "الدورات",
                        value = "$completedRounds",
                        accentColor = IslamicGoldPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TasbihStatCard(
                        label = "الإجمالي",
                        value = "${settings.tasbihLifetimeCount}",
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Active Dhikr Display Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { if (!isFatimahMode) showDhikrDialog = true }
                        .testTag("tasbih_dhikr_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = if (isFatimahMode) "الذكر الحالي (تسبيح فاطمة)" else "الذكر الحالي (اضغط للتغيير)",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!isFatimahMode) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = null,
                                    tint = IslamicGoldPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = activeDhikrText,
                            fontFamily = AmiriFontFamily,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            lineHeight = 34.sp
                        )
                    }
                }
            }

            // Target Selector Pills (Free Mode)
            if (!isFatimahMode) {
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(targetOptions) { target ->
                            val isSelected = settings.tasbihTarget == target
                            FilterChip(
                                selected = isSelected,
                                onClick = { userPrefs.setTasbihTarget(target) },
                                label = { Text("الهدف: $target", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { showCustomTargetDialog = true },
                                label = { Text("هدف مخصص", fontSize = 12.sp) },
                                leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(15.dp)) }
                            )
                        }
                    }
                }
            }

            // Tactile 33-Bead Animated Canvas Tasbih Counter
            item {
                Box(
                    modifier = Modifier
                        .size(276.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onTasbihTap() }
                        .testTag("tasbih_counter_button"),
                    contentAlignment = Alignment.Center
                ) {
                    TasbihBeadRingVisual(
                        count = settings.tasbihCount,
                        target = activeTarget,
                        progress = animatedProgress,
                        scale = scale,
                        isDarkSurface = false
                    )
                }
            }

            // Bottom Control Row: Undo (-1), Reset, Change Dhikr
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { userPrefs.decrementTasbih() },
                        enabled = settings.tasbihCount > 0,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("tasbih_undo_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.Undo, contentDescription = "تراجع", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تراجع", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            if (settings.tasbihCount > 0) {
                                showResetConfirmDialog = true
                            } else {
                                if (isFatimahMode) fatimahStageIdx = 0
                                fatimahCompletedBanner = false
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("tasbih_reset_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "تصفير", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تصفير", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }

                    FilledTonalButton(
                        onClick = { showDhikrDialog = true },
                        modifier = Modifier
                            .weight(1.1f)
                            .height(48.dp)
                            .testTag("tasbih_change_dhikr_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.FormatListBulleted, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("الأذكار", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    // Dhikr Picker & Custom Dhikr Dialog
    if (showDhikrDialog) {
        var customDhikr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDhikrDialog = false },
            title = { Text("اختر الذكر أو أضف ذكراً خاصاً", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customDhikr,
                            onValueChange = { customDhikr = it },
                            placeholder = { Text("اكتب ذكراً مخصصاً...", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                if (customDhikr.isNotBlank()) {
                                    isFatimahMode = false
                                    userPrefs.setCurrentDhikr(customDhikr.trim())
                                    showDhikrDialog = false
                                }
                            },
                            enabled = customDhikr.isNotBlank()
                        ) {
                            Text("حفظ")
                        }
                    }

                    HorizontalDivider()

                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(presetDhikrs) { dhikr ->
                            val isSelected = settings.currentDhikr == dhikr
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = dhikr,
                                        fontFamily = AmiriFontFamily,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                trailingContent = {
                                    if (isSelected) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                modifier = Modifier.clickable {
                                    isFatimahMode = false
                                    userPrefs.setCurrentDhikr(dhikr)
                                    showDhikrDialog = false
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDhikrDialog = false }) {
                    Text("إغلاق")
                }
            }
        )
    }

    // Custom Target Dialog
    if (showCustomTargetDialog) {
        var customTargetInput by remember { mutableStateOf("${settings.tasbihTarget}") }
        AlertDialog(
            onDismissRequest = { showCustomTargetDialog = false },
            title = { Text("تحديد هدف مخصص للتسبيح", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = customTargetInput,
                    onValueChange = { customTargetInput = it.filter { ch -> ch.isDigit() }.take(5) },
                    label = { Text("العدد المستهدف (مثال: 70 أو 500)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = customTargetInput.toIntOrNull()?.coerceIn(1, 99999)
                        if (parsed != null) {
                            userPrefs.setTasbihTarget(parsed)
                            showCustomTargetDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Text("اعتماد")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomTargetDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Reset Confirmation Dialog (prevents accidental count loss)
    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text("تأكيد تصفير العداد", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "هل تريد تصفير عداد التسبيح الحالي (${settings.tasbihCount})؟ سيبقى إجمالي اليوم والإجمالي الكلي محفوظَين.",
                    fontSize = 14.sp,
                    lineHeight = 21.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        userPrefs.resetTasbihCount()
                        if (isFatimahMode) fatimahStageIdx = 0
                        fatimahCompletedBanner = false
                        showResetConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                    modifier = Modifier.testTag("tasbih_confirm_reset_btn")
                ) {
                    Text("نعم، صفّر العداد")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun TasbihStatCard(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = accentColor)
        }
    }
}

/**
 * Custom Canvas 33-Bead Luminous Tasbih Ring with smooth radial sweep arc & animated active bead.
 */
@Composable
private fun TasbihBeadRingVisual(
    count: Int,
    target: Int,
    progress: Float,
    scale: Float,
    isDarkSurface: Boolean
) {
    val beadCount = 33
    val filledBeads = (progress * beadCount).toInt().coerceIn(0, beadCount)
    val trackColor = if (isDarkSurface) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val goldColor = IslamicGoldPrimary

    Box(
        modifier = Modifier
            .size(270.dp)
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = (size.minDimension / 2f) - 14.dp.toPx()
            val arcRadius = outerRadius - 14.dp.toPx()

            // Outer Bead Track (33 tactile beads)
            for (i in 0 until beadCount) {
                val angleDeg = -90.0 + (i.toDouble() / beadCount.toDouble()) * 360.0
                val angleRad = Math.toRadians(angleDeg)
                val bx = center.x + (outerRadius * cos(angleRad)).toFloat()
                val by = center.y + (outerRadius * sin(angleRad)).toFloat()
                val isFilled = i < filledBeads
                val isCurrentHead = i == (filledBeads - 1).coerceAtLeast(0) && count > 0

                val beadRadius = when {
                    isCurrentHead -> 7.2.dp.toPx()
                    isFilled -> 5.2.dp.toPx()
                    else -> 4.0.dp.toPx()
                }
                if (isCurrentHead) {
                    drawCircle(
                        color = goldColor.copy(alpha = 0.35f),
                        radius = 11.dp.toPx(),
                        center = Offset(bx, by)
                    )
                }
                drawCircle(
                    color = when {
                        isCurrentHead -> Color(0xFFFDE68A)
                        isFilled -> goldColor
                        else -> trackColor
                    },
                    radius = beadRadius,
                    center = Offset(bx, by)
                )
            }

            // Inner Progress Ring
            drawCircle(
                color = trackColor,
                radius = arcRadius,
                center = center,
                style = Stroke(width = 6.dp.toPx())
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(goldColor, Color(0xFFFDE68A), Color(0xFF10B981), goldColor)
                ),
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Tactile Center Emerald Medallion
        Box(
            modifier = Modifier
                .size(182.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF1B7A4E),
                            IslamicGreenPrimary,
                            Color(0xFF0A3823)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$count",
                    fontSize = 58.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Surface(
                    color = Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "الهدف $target • ${(progress * 100).toInt()}%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFDE68A),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "اضغط للتسبيح",
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}
