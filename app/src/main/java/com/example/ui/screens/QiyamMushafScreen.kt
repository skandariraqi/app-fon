package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.QuranData
import com.example.data.Surah
import com.example.service.UserPreferencesRepository
import com.example.ui.theme.AmiriFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Pure math helper for Qiyam Mushaf frame-rate-independent smooth vertical scrolling.
 */
object QiyamScrollEngine {
    const val BASE_DP_PER_SECOND = 34f
    const val MIN_SPEED = 0.4f
    const val MAX_SPEED = 2.5f

    fun clampSpeed(speed: Float): Float = speed.coerceIn(MIN_SPEED, MAX_SPEED)

    fun computeDeltaPx(speedMultiplier: Float, deltaSeconds: Float, density: Float): Float {
        if (deltaSeconds <= 0f || density <= 0f) return 0f
        val safeDt = deltaSeconds.coerceAtMost(0.1f) // guard against frame-drop jumps
        return clampSpeed(speedMultiplier) * BASE_DP_PER_SECOND * density * safeDt
    }

    fun toArabicIndicDigits(number: Int): String {
        val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        return number.toString().map { ch ->
            if (ch in '0'..'9') arabicDigits[ch - '0'] else ch
        }.joinToString("")
    }
}

private data class QiyamPalette(
    val id: String,
    val label: String,
    val background: Color,
    val surface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color
)

private val qiyamPalettes = listOf(
    QiyamPalette(
        id = "oled",
        label = "ليلي OLED",
        background = Color(0xFF000000),
        surface = Color(0xFF101312),
        textPrimary = Color(0xFFEFE8D6),
        textSecondary = Color(0xFFA7A295),
        accent = Color(0xFFD8B256)
    ),
    QiyamPalette(
        id = "emerald",
        label = "زمردي هادئ",
        background = Color(0xFF051814),
        surface = Color(0xFF0B2720),
        textPrimary = Color(0xFFF5F0E1),
        textSecondary = Color(0xFF9FC4B8),
        accent = Color(0xFFE3BE64)
    ),
    QiyamPalette(
        id = "warm",
        label = "ورقي دافئ",
        background = Color(0xFF1C1610),
        surface = Color(0xFF282017),
        textPrimary = Color(0xFFF3E4C6),
        textSecondary = Color(0xFFC2AE8C),
        accent = Color(0xFFE5B559)
    )
)

/**
 * Dedicated Qiyam al-Layl (Night Prayer) Mushaf screen featuring:
 * - Frame-rate-independent buttery-smooth vertical auto-scroll
 * - Single tap anywhere on the reading canvas to pause or resume immediately
 * - Keep-screen-on awake lock while active
 * - Seamless auto-advance across consecutive surahs & automatic last-position saving
 * - Night-comfort palettes (OLED / Deep Emerald / Warm Sepia) and crisp large Uthmani typography
 */
@Composable
fun QiyamMushafScreen(
    userPrefs: UserPreferencesRepository,
    initialSurahId: Int? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current.density
    val coroutineScope = rememberCoroutineScope()

    val settings by userPrefs.settings.collectAsState()
    val isFullQuranLoaded by QuranData.fullQuranLoaded.collectAsState()

    LaunchedEffect(Unit) {
        if (!QuranData.isFullOfflineQuranLoaded()) {
            withContext(Dispatchers.IO) {
                QuranData.ensureFullQuranLoaded(context.applicationContext)
            }
        }
    }

    // Always keep screen awake during Qiyam prayer reading
    DisposableEffect(view) {
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = previous
        }
    }

    var currentSurahId by remember {
        mutableIntStateOf((initialSurahId ?: settings.qiyamSurahNumber).coerceIn(1, 114))
    }
    var isAutoScrolling by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var showSurahPicker by remember { mutableStateOf(false) }
    var tapStatusToast by remember { mutableStateOf<String?>(null) }
    var scrollSpeed by remember(settings.qiyamScrollSpeed) {
        mutableFloatStateOf(QiyamScrollEngine.clampSpeed(settings.qiyamScrollSpeed))
    }
    var fontSizeSp by remember(settings.qiyamFontSizeSp) {
        mutableIntStateOf(settings.qiyamFontSizeSp.coerceIn(20, 42))
    }
    val palette = remember(settings.qiyamThemeId) {
        qiyamPalettes.find { it.id == settings.qiyamThemeId } ?: qiyamPalettes.first()
    }

    val currentSurah = remember(currentSurahId) {
        QuranData.surahs.find { it.id == currentSurahId } ?: QuranData.surahs.first()
    }
    val surahAyat = remember(currentSurahId, isFullQuranLoaded) {
        QuranData.getAyatForSurah(currentSurahId)
    }

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (initialSurahId == null && currentSurahId == settings.qiyamSurahNumber) {
            settings.qiyamAyahIndex.coerceAtMost((surahAyat.size).coerceAtLeast(0))
        } else {
            0
        }
    )

    // Persist reading position whenever user leaves or changes surah/pauses
    DisposableEffect(currentSurahId) {
        onDispose {
            userPrefs.setQiyamPosition(currentSurahId, listState.firstVisibleItemIndex)
        }
    }

    BackHandler {
        userPrefs.setQiyamPosition(currentSurahId, listState.firstVisibleItemIndex)
        onBack()
    }

    // Auto-hide controls & transient tap pill shortly after auto-scroll starts
    LaunchedEffect(isAutoScrolling) {
        if (isAutoScrolling) {
            delay(2200L)
            showControls = false
        } else {
            userPrefs.setQiyamPosition(currentSurahId, listState.firstVisibleItemIndex)
        }
    }

    LaunchedEffect(tapStatusToast) {
        if (tapStatusToast != null) {
            delay(1500L)
            tapStatusToast = null
        }
    }

    // Buttery-smooth frame-synced auto-scroll loop + seamless next-surah continuation
    LaunchedEffect(isAutoScrolling, scrollSpeed, currentSurahId, surahAyat.size) {
        if (!isAutoScrolling || surahAyat.isEmpty()) return@LaunchedEffect
        var lastFrameNanos = 0L
        var endReachedHoldSec = 0f
        while (isActive && isAutoScrolling) {
            withFrameNanos { frameTimeNanos ->
                if (lastFrameNanos != 0L) {
                    val dt = (frameTimeNanos - lastFrameNanos) / 1_000_000_000f
                    val deltaPx = QiyamScrollEngine.computeDeltaPx(scrollSpeed, dt, density)
                    if (listState.canScrollForward) {
                        listState.dispatchRawDelta(deltaPx)
                        endReachedHoldSec = 0f
                    } else {
                        endReachedHoldSec += dt
                    }
                }
                lastFrameNanos = frameTimeNanos
            }
            // Seamless continuation to the next Surah after brief 1.2s breath at end of Surah
            if (endReachedHoldSec >= 1.2f) {
                if (currentSurahId < 114) {
                    val nextSurah = currentSurahId + 1
                    currentSurahId = nextSurah
                    userPrefs.setQiyamPosition(nextSurah, 0)
                    listState.scrollToItem(0)
                    tapStatusToast = "الانتقال تلقائياً إلى سورة ${QuranData.surahs.find { it.id == nextSurah }?.nameArabic.orEmpty()}"
                    break
                } else {
                    isAutoScrolling = false
                    showControls = true
                    tapStatusToast = "تقبّل الله قيامك — وصلت إلى ختام المصحف الشريف"
                    break
                }
            }
        }
    }

    fun toggleScrollByTap() {
        val next = !isAutoScrolling
        isAutoScrolling = next
        if (next) {
            tapStatusToast = "يتحرك تلقائياً • اضغط في أي مكان للإيقاف"
        } else {
            showControls = true
            tapStatusToast = "متوقف مؤقتاً • اضغط في أي مكان للمتابعة"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        // Reading Canvas — SINGLE TAP ANYWHERE toggles Play / Pause immediately!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { toggleScrollByTap() }
                    )
                }
                .testTag("qiyam_reading_canvas"),
            contentAlignment = Alignment.TopCenter
        ) {
            if (surahAyat.isEmpty() && !isFullQuranLoaded) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = palette.accent)
                    Text(
                        text = "جاري تجهيز آيات المصحف للقيام...",
                        color = palette.textSecondary,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 92.dp,
                        bottom = 260.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Ornamental Surah Header
                    item(key = "header_$currentSurahId") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = palette.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, palette.accent.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "سورة ${currentSurah.nameArabic}",
                                        fontFamily = AmiriFontFamily,
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "${currentSurah.revelationType} • ${currentSurah.ayahCount} آية • الجزء ${currentSurah.juz}",
                                        fontSize = 12.sp,
                                        color = palette.textSecondary
                                    )
                                }
                            }

                            if (currentSurahId != 1 && currentSurahId != 9) {
                                Text(
                                    text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                                    fontFamily = AmiriFontFamily,
                                    fontSize = (fontSizeSp - 2).coerceAtLeast(20).sp,
                                    color = palette.accent.copy(alpha = 0.92f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                    }

                    // Continuous readable Ayah blocks for smooth Qiyam recitation
                    itemsIndexed(
                        items = surahAyat,
                        key = { _, ayah -> "${currentSurahId}_${ayah.number}" }
                    ) { _, ayah ->
                        val annotatedAyah = remember(ayah.text, ayah.number, palette.id) {
                            buildAnnotatedString {
                                append(ayah.text.trim())
                                append("  ")
                                withStyle(
                                    SpanStyle(
                                        color = palette.accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                ) {
                                    append("﴿${QiyamScrollEngine.toArabicIndicDigits(ayah.number)}﴾")
                                }
                            }
                        }
                        Text(
                            text = annotatedAyah,
                            fontFamily = AmiriFontFamily,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.95f).sp,
                            color = palette.textPrimary,
                            textAlign = TextAlign.Justify,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // End-of-surah footer indicator
                    item(key = "footer_$currentSurahId") {
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = palette.accent.copy(alpha = 0.25f))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (currentSurahId < 114) {
                                "نهاية سورة ${currentSurah.nameArabic} — سينتقل تلقائياً للسورة التالية"
                            } else {
                                "صدَق الله العظيم — نهاية المصحف الشريف"
                            },
                            color = palette.accent,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Subtle Top Status Pill (always visible briefly on tap, or small unobtrusive toggle when HUD hidden)
        AnimatedVisibility(
            visible = tapStatusToast != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = if (showControls) 72.dp else 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = palette.surface.copy(alpha = 0.94f),
                modifier = Modifier.border(1.dp, palette.accent.copy(alpha = 0.5f), RoundedCornerShape(50))
            ) {
                Text(
                    text = tapStatusToast.orEmpty(),
                    color = palette.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Minimal corner Controls reveal button when HUD is hidden during auto-scroll
        AnimatedVisibility(
            visible = !showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = palette.surface.copy(alpha = 0.78f),
                modifier = Modifier
                    .border(1.dp, palette.accent.copy(alpha = 0.4f), CircleShape)
            ) {
                IconButton(
                    onClick = { showControls = true },
                    modifier = Modifier.testTag("qiyam_show_controls_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "إظهار أدوات مصحف القيام",
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Top Bar (Auto-hides while scrolling)
        AnimatedVisibility(
            visible = showControls,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.surface.copy(alpha = 0.96f),
                                palette.background.copy(alpha = 0.75f),
                                Color.Transparent
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            userPrefs.setQiyamPosition(currentSurahId, listState.firstVisibleItemIndex)
                            onBack()
                        },
                        modifier = Modifier.testTag("qiyam_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = palette.textPrimary
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NightsStay,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "مصحف القيام • سورة ${currentSurah.nameArabic}",
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (isAutoScrolling) "يتحرك تلقائياً — اضغط على النص للإيقاف" else "اضغط في أي مكان على النص للتحريك التلقائي",
                            color = palette.accent.copy(alpha = 0.9f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = {
                            isAutoScrolling = false
                            showSurahPicker = true
                        },
                        modifier = Modifier.testTag("qiyam_surah_picker_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                            contentDescription = "اختيار السورة",
                            tint = palette.accent
                        )
                    }
                }
            }
        }

        // Bottom Control Dock (Auto-hides while scrolling)
        AnimatedVisibility(
            visible = showControls,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                color = palette.surface.copy(alpha = 0.97f),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .border(
                        width = 1.dp,
                        color = palette.accent.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Main Play / Pause + Prev / Next Surah Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (currentSurahId > 1) {
                                    currentSurahId -= 1
                                    userPrefs.setQiyamPosition(currentSurahId, 0)
                                    coroutineScope.launch { listState.scrollToItem(0) }
                                }
                            },
                            enabled = currentSurahId > 1,
                            modifier = Modifier.testTag("qiyam_prev_surah_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipPrevious,
                                contentDescription = "السورة السابقة",
                                tint = if (currentSurahId > 1) palette.textPrimary else palette.textSecondary.copy(alpha = 0.4f)
                            )
                        }

                        Button(
                            onClick = { toggleScrollByTap() },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isAutoScrolling) Color(0xFFB91C1C) else palette.accent,
                                contentColor = if (isAutoScrolling) Color.White else Color(0xFF0A1410)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("qiyam_play_pause_btn")
                        ) {
                            Icon(
                                imageVector = if (isAutoScrolling) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isAutoScrolling) "إيقاف التحريك التلقائي" else "بدء التحريك التلقائي",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                        }

                        IconButton(
                            onClick = {
                                if (currentSurahId < 114) {
                                    currentSurahId += 1
                                    userPrefs.setQiyamPosition(currentSurahId, 0)
                                    coroutineScope.launch { listState.scrollToItem(0) }
                                }
                            },
                            enabled = currentSurahId < 114,
                            modifier = Modifier.testTag("qiyam_next_surah_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipNext,
                                contentDescription = "السورة التالية",
                                tint = if (currentSurahId < 114) palette.textPrimary else palette.textSecondary.copy(alpha = 0.4f)
                            )
                        }
                    }

                    // Speed Control Slider + Speed Presets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "السرعة ${String.format(Locale.US, "%.1fx", scrollSpeed)}",
                            color = palette.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.width(74.dp)
                        )
                        Slider(
                            value = scrollSpeed,
                            onValueChange = {
                                scrollSpeed = QiyamScrollEngine.clampSpeed(it)
                            },
                            onValueChangeFinished = {
                                userPrefs.setQiyamScrollSpeed(scrollSpeed)
                            },
                            valueRange = QiyamScrollEngine.MIN_SPEED..QiyamScrollEngine.MAX_SPEED,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accent,
                                activeTrackColor = palette.accent,
                                inactiveTrackColor = palette.textSecondary.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("qiyam_speed_slider")
                        )
                    }

                    // Bottom Tools Row: Font Size + Night Themes
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Font size stepper (48dp IconButtons!)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    val next = (fontSizeSp - 2).coerceIn(20, 42)
                                    fontSizeSp = next
                                    userPrefs.setQiyamFontSizeSp(next)
                                },
                                modifier = Modifier.testTag("qiyam_font_minus_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Remove,
                                    contentDescription = "تصغير الخط",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "أ ${fontSizeSp}",
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            IconButton(
                                onClick = {
                                    val next = (fontSizeSp + 2).coerceIn(20, 42)
                                    fontSizeSp = next
                                    userPrefs.setQiyamFontSizeSp(next)
                                },
                                modifier = Modifier.testTag("qiyam_font_plus_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "تكبير الخط",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Theme chips
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(qiyamPalettes) { p ->
                                FilterChip(
                                    selected = p.id == palette.id,
                                    onClick = { userPrefs.setQiyamThemeId(p.id) },
                                    label = { Text(p.label, fontSize = 11.5.sp, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accent.copy(alpha = 0.25f),
                                        selectedLabelColor = palette.accent,
                                        labelColor = palette.textSecondary
                                    ),
                                    modifier = Modifier.testTag("qiyam_theme_${p.id}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Surah & Popular Qiyam Surahs Picker Dialog
    if (showSurahPicker) {
        QiyamSurahPickerDialog(
            currentSurahId = currentSurahId,
            onSelectSurah = { selected ->
                currentSurahId = selected.id
                userPrefs.setQiyamPosition(selected.id, 0)
                showSurahPicker = false
                coroutineScope.launch { listState.scrollToItem(0) }
            },
            onDismiss = { showSurahPicker = false }
        )
    }
}

@Composable
private fun QiyamSurahPickerDialog(
    currentSurahId: Int,
    onSelectSurah: (Surah) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val popularQiyamIds = remember { listOf(2, 3, 18, 36, 55, 56, 67, 73, 78) }
    val popularSurahs = remember {
        popularQiyamIds.mapNotNull { id -> QuranData.surahs.find { it.id == id } }
    }
    val filtered = remember(searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) QuranData.surahs
        else QuranData.surahs.filter {
            it.nameArabic.contains(q) || it.id.toString() == q
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "اختر السورة للقيام",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث باسم السورة أو رقمها...", fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("qiyam_surah_search_input")
                )

                if (searchQuery.isBlank()) {
                    Text(
                        text = "سور مختارة لقيام الليل:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(popularSurahs) { surah ->
                            FilterChip(
                                selected = surah.id == currentSurahId,
                                onClick = { onSelectSurah(surah) },
                                label = { Text(surah.nameArabic, fontSize = 12.sp) }
                            )
                        }
                    }
                }

                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(filtered, key = { it.id }) { surah ->
                        val isSelected = surah.id == currentSurahId
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = "${surah.id}. سورة ${surah.nameArabic}",
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = "${surah.revelationType} • ${surah.ayahCount} آية • الجزء ${surah.juz}",
                                    fontSize = 11.sp
                                )
                            },
                            modifier = Modifier.clickable { onSelectSurah(surah) }
                        )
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
