package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.widget.Toast
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.*
import com.example.service.AsrMadhab
import com.example.service.LivePrayerCountdown
import com.example.service.OfflineStorageManager
import com.example.service.PrayerCalculationMethod
import com.example.service.PrayerTimeCalculator
import com.example.service.QuranAudioController
import com.example.service.SadafCloudRepository
import com.example.service.UserPreferencesRepository
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class MushafThemePalette(
    val id: String,
    val name: String,
    val pageBackground: Color,
    val frameColor: Color,
    val innerLineColor: Color,
    val textColor: Color,
    val ayahNumberColor: Color,
    val headerBannerBg: Color,
    val headerBannerText: Color
)

object MushafPalettes {
    val parchment = MushafThemePalette(
        id = "parchment",
        name = "ورق المدينة العاجي",
        pageBackground = Color(0xFFFBF7EC), // Warm Medina cream parchment
        frameColor = Color(0xFFC49A45),     // Classic Islamic Gold
        innerLineColor = Color(0xFFE2C98A),
        textColor = Color(0xFF1E1B18),      // Traditional black ink
        ayahNumberColor = Color(0xFFB47F28),
        headerBannerBg = Color(0xFFF1E6C8),
        headerBannerText = Color(0xFF6E4D13)
    )

    val night = MushafThemePalette(
        id = "night",
        name = "المصحف الليلي",
        pageBackground = Color(0xFF0F1A15), // Deep eye-comfort night
        frameColor = Color(0xFF947A3A),
        innerLineColor = Color(0xFF324A3F),
        textColor = Color(0xFFE7EFEA),      // Moonlight off-white
        ayahNumberColor = Color(0xFFE2B755),
        headerBannerBg = Color(0xFF182B23),
        headerBannerText = Color(0xFFE2B755)
    )

    val sepia = MushafThemePalette(
        id = "sepia",
        name = "السيبيا الهادئ",
        pageBackground = Color(0xFFF0E5D0), // Warm sepia
        frameColor = Color(0xFFA58045),
        innerLineColor = Color(0xFFD4C09B),
        textColor = Color(0xFF261F17),
        ayahNumberColor = Color(0xFF8C6422),
        headerBannerBg = Color(0xFFE0D0B0),
        headerBannerText = Color(0xFF573E14)
    )

    val emerald = MushafThemePalette(
        id = "emerald",
        name = "المصحف الزمردي",
        pageBackground = Color(0xFFF2F7F4), // Light tinted sage
        frameColor = Color(0xFF0F5132),
        innerLineColor = Color(0xFFA7D4BE),
        textColor = Color(0xFF09291D),
        ayahNumberColor = Color(0xFF0F5132),
        headerBannerBg = Color(0xFFE0EFE6),
        headerBannerText = Color(0xFF0F5132)
    )

    fun get(id: String): MushafThemePalette {
        return when (id) {
            "night" -> night
            "sepia" -> sepia
            "emerald" -> emerald
            else -> parchment
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurahReaderScreen(
    surahId: Int,
    initialAyahNumber: Int = 1,
    initialPageNumber: Int? = null,
    userPrefs: UserPreferencesRepository,
    onShareAsCard: (text: String, source: String) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val targetSurah = remember(surahId) {
        QuranData.surahs.find { it.id == surahId } ?: QuranData.surahs.first()
    }

    // Observe full 6,236-Ayah offline Quran loading state reactively
    val isFullQuranLoaded by QuranData.fullQuranLoaded.collectAsState()
    LaunchedEffect(Unit) {
        if (!QuranData.isFullOfflineQuranLoaded()) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                QuranData.ensureFullQuranLoaded(context.applicationContext)
            }
        }
    }

    // 604 pages in Medina Mushaf — honor initialAyahNumber accurately!
    val startPage = remember(surahId, initialAyahNumber, initialPageNumber) {
        initialPageNumber ?: if (initialAyahNumber > 1) {
            QuranData.getApproxPageForAyah(surahId, initialAyahNumber)
        } else {
            targetSurah.page
        }
    }
    val initialPageZeroIndexed = (startPage - 1).coerceIn(0, 603)
    val pagerState = rememberPagerState(
        initialPage = initialPageZeroIndexed,
        pageCount = { 604 }
    )

    // If full Quran finishes loading shortly after opening on a specific Ayah, snap to its exact page
    LaunchedEffect(isFullQuranLoaded, surahId, initialAyahNumber, initialPageNumber) {
        if (isFullQuranLoaded && initialPageNumber == null && initialAyahNumber > 1) {
            val exactPage = QuranData.getApproxPageForAyah(surahId, initialAyahNumber)
            val exactIdx = (exactPage - 1).coerceIn(0, 603)
            if (pagerState.currentPage != exactIdx) {
                pagerState.scrollToPage(exactIdx)
            }
        }
    }

    val settings by userPrefs.settings.collectAsState()
    val audioController = remember { QuranAudioController.getInstance() }
    val audioState by audioController.state.collectAsState()
    val view = LocalView.current

    // Keep screen awake while reading Mushaf when enabled
    DisposableEffect(view, settings.mushafKeepScreenOn) {
        val prev = view.keepScreenOn
        view.keepScreenOn = settings.mushafKeepScreenOn
        onDispose { view.keepScreenOn = prev }
    }

    val fontSizeSp = settings.mushafFontSizeSp
    var selectedAyahForDetails by remember { mutableStateOf<Pair<Surah, Ayah>?>(null) }
    var ayahForTadabbur by remember { mutableStateOf<Pair<Surah, Ayah>?>(null) }
    var bookmarkMessage by remember { mutableStateOf<String?>(null) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showBookmarksDialog by remember { mutableStateOf(false) }
    var showRecitersSheet by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showQuickToolsDialog by remember { mutableStateOf(false) }
    var showPageTafseerDialog by remember { mutableStateOf(false) }
    var isImmersiveMode by remember { mutableStateOf(false) }
    var activeHifzMask by remember { mutableStateOf(HifzMaskMode.SHOW_ALL) }
    var lastDayThemeId by remember { mutableStateOf(if (settings.mushafPaperTheme == "night") "parchment" else settings.mushafPaperTheme) }
    val repeatCountMode = audioState.ayahRepeatTarget
    var isPageZoomed by remember { mutableStateOf(false) }

    // True Full-Screen Mode: hide Android status bar & navigation bar via WindowInsetsControllerCompat
    // and ALWAYS restore them when exiting immersive mode or leaving the Mushaf screen.
    DisposableEffect(isImmersiveMode, view) {
        val window = context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (controller != null) {
            if (isImmersiveMode) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    androidx.activity.compose.BackHandler {
        when {
            selectedAyahForDetails != null -> selectedAyahForDetails = null
            ayahForTadabbur != null -> ayahForTadabbur = null
            showPageTafseerDialog -> showPageTafseerDialog = false
            showQuickToolsDialog -> showQuickToolsDialog = false
            showJumpDialog -> showJumpDialog = false
            showBookmarksDialog -> showBookmarksDialog = false
            showThemeDialog -> showThemeDialog = false
            showRecitersSheet -> showRecitersSheet = false
            showSleepTimerDialog -> showSleepTimerDialog = false
            isImmersiveMode -> isImmersiveMode = false
            else -> onBack()
        }
    }

    // Live Next-Prayer Countdown Pill inside Wahy Top Bar
    val activeCity = remember(
        settings.selectedCityId,
        settings.useAutoLocation,
        settings.autoLocationLat,
        settings.autoLocationLon
    ) {
        userPrefs.resolveActiveCity(settings)
    }
    val prayerAdjustments = settings.prayerTimeAdjustments()
    val prayerSchedule = remember(activeCity, settings.calculationMethodId, settings.asrMadhabId, prayerAdjustments) {
        PrayerTimeCalculator.calculateTimes(
            city = activeCity,
            method = PrayerCalculationMethod.fromId(settings.calculationMethodId),
            asrMadhab = AsrMadhab.fromId(settings.asrMadhabId),
            adjustments = prayerAdjustments
        )
    }
    var livePrayerCountdown by remember(prayerSchedule) {
        mutableStateOf<LivePrayerCountdown?>(PrayerTimeCalculator.calculateLiveCountdown(prayerSchedule))
    }
    LaunchedEffect(prayerSchedule) {
        while (true) {
            livePrayerCountdown = PrayerTimeCalculator.calculateLiveCountdown(prayerSchedule)
            delay(30_000L)
        }
    }

    // Track weekly Quran reading minutes automatically while user reads
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            userPrefs.recordQuranReadingMinute()
        }
    }

    LaunchedEffect(bookmarkMessage) {
        if (bookmarkMessage != null) {
            delay(2400L)
            bookmarkMessage = null
        }
    }

    val currentPalette = remember(settings.mushafPaperTheme) {
        MushafPalettes.get(settings.mushafPaperTheme)
    }

    // Current page data based on pagerState
    val currentPageNumber = pagerState.currentPage + 1
    var isScrubbingPage by remember { mutableStateOf(false) }
    var scrubPageValue by remember { mutableFloatStateOf(currentPageNumber.toFloat()) }

    LaunchedEffect(currentPageNumber) {
        isPageZoomed = false
        if (!isScrubbingPage) {
            scrubPageValue = currentPageNumber.toFloat()
        }
    }

    // Auto-follow recited Ayah across Mushaf pages ONLY when audio is actively playing (never jump ahead during buffering!)
    LaunchedEffect(
        audioState.currentSurah?.id,
        audioState.activeAyahNumber,
        audioState.isPlaying,
        audioState.isBuffering,
        isFullQuranLoaded
    ) {
        val activeS = audioState.currentSurah
        if (activeS != null && audioState.isPlaying && !audioState.isBuffering && !isScrubbingPage) {
            val ayahNum = audioState.activeAyahNumber.coerceAtLeast(1)
            val targetPage = QuranData.getApproxPageForAyah(activeS.id, ayahNum)
            val targetIdx = (targetPage - 1).coerceIn(0, 603)
            if (pagerState.currentPage != targetIdx) {
                pagerState.animateScrollToPage(targetIdx)
            }
        }
    }

    // Hands-free Auto-Page-Flip in Medina Image Mode (without EVER switching away from image mode!)
    LaunchedEffect(settings.mushafAutoScrollSpeed, settings.mushafViewMode, pagerState.currentPage, isPageZoomed, isScrubbingPage) {
        if (settings.mushafViewMode == "mushaf_page" && settings.mushafAutoScrollSpeed > 0 && !isPageZoomed && !isScrubbingPage) {
            val intervalMs = when (settings.mushafAutoScrollSpeed) {
                1 -> 45_000L
                2 -> 30_000L
                else -> 18_000L
            }
            delay(intervalMs)
            if (pagerState.currentPage < 603) {
                pagerState.animateScrollToPage(pagerState.currentPage + 1)
            }
        }
    }

    val currentPageData = remember(currentPageNumber, isFullQuranLoaded) {
        QuranData.getPageData(currentPageNumber)
    }
    val currentSurah = currentPageData.surahs.firstOrNull()?.surah ?: targetSurah

    val pageBookmarks = remember(settings.mushafBookmarks, currentPageNumber) {
        settings.mushafBookmarks.filter { it.pageNumber == currentPageNumber }
    }
    val isBookmarkedPage = pageBookmarks.isNotEmpty() || settings.bookmark?.pageNumber == currentPageNumber
    val isCurrentPageRead = currentPageNumber in settings.mushafReadPages

    fun copyAyahText(surahName: String, ayah: Ayah) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Ayah", "${ayah.text} ﴿${ayah.number}﴾ [سورة $surahName]")
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "تم نسخ الآية الكريمة", Toast.LENGTH_SHORT).show()
    }

    fun shareAyah(surahName: String, ayah: Ayah) {
        val shareText = """
            « ${ayah.text} » ﴿${ayah.number}﴾
            
            سورة $surahName - الآية ${ayah.number}
            تفسير: ${ayah.tafseer}
        """.trimIndent()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة الآية"))
    }

    // Smart helper: Play / Pause synced directly to the current Mushaf page & Ayah-by-Ayah highlighting
    val togglePlayFromCurrentPage: () -> Unit = {
        val activeS = audioState.currentSurah
        val isActiveOnCurrentPage = activeS != null && currentPageData.surahs.any { sOnPage ->
            sOnPage.surah.id == activeS.id &&
                (audioState.activeAyahNumber <= 0 || sOnPage.ayat.any { it.number == audioState.activeAyahNumber })
        }
        when {
            audioState.isPlaying -> audioController.togglePlayPause()
            isActiveOnCurrentPage -> audioController.togglePlayPause()
            else -> {
                val firstSurahOnPage = currentPageData.surahs.firstOrNull()?.surah ?: currentSurah
                val firstAyahOnPage = currentPageData.surahs.firstOrNull()?.ayat?.firstOrNull()?.number ?: 1
                audioController.seekToAyah(firstSurahOnPage, firstAyahOnPage)
            }
        }
    }

    val isAudioHighlightingActive = audioState.currentSurah != null &&
        (audioState.isPlaying || audioState.isBuffering || audioState.activeAyahNumber > 0)
    val highlightedSurahId = if (isAudioHighlightingActive) audioState.currentSurah?.id else null
    val highlightedAyahNumber = if (isAudioHighlightingActive) audioState.activeAyahNumber.coerceAtLeast(1) else 0

    // Zero-Overlap Mushaf Architecture:
    // Normal Mode: Top Bar -> Mushaf Canvas (weight 1f) -> Docked Bottom Bar (with integrated Audio Strip)
    // Full-Screen Mode: Top & Bottom bars collapse smoothly so the Mushaf fills 100% of the screen!
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(currentPalette.pageBackground)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Docked Top Bar (sits cleanly ABOVE Mushaf — never overlaps Quran verses)
            AnimatedVisibility(
                visible = !isImmersiveMode,
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
            ) {
                WahyFloatingTopBar(
                    isNightTheme = currentPalette.id == "night",
                    isBookmarked = isBookmarkedPage,
                    prayerCountdown = livePrayerCountdown,
                    onBack = onBack,
                    onOpenBookmarks = { showBookmarksDialog = true },
                    onToggleNightMode = {
                        if (currentPalette.id == "night") {
                            userPrefs.setMushafPaperTheme(lastDayThemeId.ifBlank { "parchment" })
                        } else {
                            lastDayThemeId = currentPalette.id
                            userPrefs.setMushafPaperTheme("night")
                        }
                    },
                    onOpenPageTafseer = { showPageTafseerDialog = true },
                    onOpenIndex = { showJumpDialog = true },
                    onOpenSettings = { showThemeDialog = true }
                )
            }

            // 2. Mushaf Canvas (fills 100% of remaining space in normal mode, or full screen in immersive mode!)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !isPageZoomed,
                    beyondViewportPageCount = 1,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("mushaf_horizontal_pager")
                ) { pageIdx ->
                    val pageNumber = pageIdx + 1
                    val pageData = remember(pageNumber, isFullQuranLoaded) {
                        QuranData.getPageData(pageNumber)
                    }
                    val pageOffset = ((pagerState.currentPage - pageIdx) + pagerState.currentPageOffsetFraction)
                    val absOffset = abs(pageOffset).coerceIn(0f, 1f)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .graphicsLayer {
                                val scale = 1f - (0.03f * absOffset)
                                scaleX = scale
                                scaleY = scale
                                alpha = 1f - (0.18f * absOffset)
                            }
                    ) {
                        // Medina Mushaf Page Card with Gold Double Frame
                        Card(
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = currentPalette.pageBackground),
                            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(currentPalette.frameColor))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(3.dp)
                                    .border(1.dp, currentPalette.innerLineColor, RoundedCornerShape(10.dp))
                                    .padding(if (settings.mushafViewMode == "mushaf_page") 2.dp else 8.dp)
                            ) {
                                if (settings.mushafViewMode == "mushaf_page") {
                                    var zoomScale by remember(pageNumber) { mutableFloatStateOf(1f) }
                                    var panOffset by remember(pageNumber) { mutableStateOf(Offset.Zero) }

                                    LaunchedEffect(pagerState.currentPage) {
                                        if (pagerState.currentPage != pageIdx && zoomScale != 1f) {
                                            zoomScale = 1f
                                            panOffset = Offset.Zero
                                        }
                                    }

                                    BoxWithConstraints(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clipToBounds()
                                            .pointerInput(pageNumber) {
                                                awaitEachGesture {
                                                    awaitFirstDown(requireUnconsumed = false)
                                                    do {
                                                        val event = awaitPointerEvent()
                                                        val pressedCount = event.changes.count { it.pressed }
                                                        val zoomChange = event.calculateZoom()
                                                        val panChange = event.calculatePan()

                                                        if (pressedCount >= 2) {
                                                            // Two-finger pinch zoom & pan
                                                            val newScale = (zoomScale * zoomChange).coerceIn(1f, 3.5f)
                                                            zoomScale = newScale
                                                            isPageZoomed = newScale > 1.05f
                                                            if (newScale > 1.05f) {
                                                                val maxX = (size.width * (newScale - 1f)) / 2f
                                                                val maxY = (size.height * (newScale - 1f)) / 2f
                                                                panOffset = Offset(
                                                                    x = (panOffset.x + panChange.x).coerceIn(-maxX, maxX),
                                                                    y = (panOffset.y + panChange.y).coerceIn(-maxY, maxY)
                                                                )
                                                            } else {
                                                                panOffset = Offset.Zero
                                                            }
                                                            event.changes.forEach { it.consume() }
                                                        } else if (zoomScale > 1.05f && panChange != Offset.Zero) {
                                                            // One-finger pan ONLY when zoomed in
                                                            val maxX = (size.width * (zoomScale - 1f)) / 2f
                                                            val maxY = (size.height * (zoomScale - 1f)) / 2f
                                                            panOffset = Offset(
                                                                x = (panOffset.x + panChange.x).coerceIn(-maxX, maxX),
                                                                y = (panOffset.y + panChange.y).coerceIn(-maxY, maxY)
                                                            )
                                                            event.changes.forEach { it.consume() }
                                                        }
                                                        // When not zoomed and 1 finger: do NOT consume so HorizontalPager swipes seamlessly!
                                                    } while (event.changes.any { it.pressed })
                                                }
                                            }
                                            .pointerInput(pageNumber) {
                                                detectTapGestures(
                                                    onTap = {
                                                        if (zoomScale <= 1.05f) {
                                                            isImmersiveMode = !isImmersiveMode
                                                        }
                                                    },
                                                    onDoubleTap = {
                                                        val nextScale = if (zoomScale > 1.2f) 1f else 2f
                                                        zoomScale = nextScale
                                                        panOffset = Offset.Zero
                                                        isPageZoomed = nextScale > 1.05f
                                                    },
                                                    onLongPress = {
                                                        showPageTafseerDialog = true
                                                    }
                                                )
                                            }
                                    ) {
                                        val isDualPageWide = maxWidth >= 700.dp && pageNumber < 604
                                        val nightFilter = if (currentPalette.id == "night") {
                                            ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
                                                -1f, 0f, 0f, 0f, 255f,
                                                0f, -1f, 0f, 0f, 255f,
                                                0f, 0f, -1f, 0f, 255f,
                                                0f, 0f, 0f, 1f, 0f
                                            )))
                                        } else null

                                        if (isDualPageWide) {
                                            // 📖 Adaptive Dual-Page Spread for Tablets / Landscape
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .graphicsLayer(
                                                        scaleX = zoomScale,
                                                        scaleY = zoomScale,
                                                        translationX = panOffset.x,
                                                        translationY = panOffset.y
                                                    )
                                            ) {
                                                MushafMirrorImage(
                                                    pageNumber = pageNumber,
                                                    pageData = pageData,
                                                    currentPalette = currentPalette,
                                                    fontSizeSp = fontSizeSp,
                                                    nightFilter = nightFilter,
                                                    activeAudioSurahId = highlightedSurahId,
                                                    activeAudioAyahNumber = highlightedAyahNumber,
                                                    isAudioPlaying = audioState.isPlaying,
                                                    onAyahClick = { s, a -> selectedAyahForDetails = s to a },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .testTag("mushaf_page_image_$pageNumber")
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .width(2.dp)
                                                        .fillMaxHeight()
                                                        .background(currentPalette.frameColor.copy(alpha = 0.45f))
                                                )
                                                val nextPageData = remember(pageNumber + 1, isFullQuranLoaded) { QuranData.getPageData(pageNumber + 1) }
                                                MushafMirrorImage(
                                                    pageNumber = pageNumber + 1,
                                                    pageData = nextPageData,
                                                    currentPalette = currentPalette,
                                                    fontSizeSp = fontSizeSp,
                                                    nightFilter = nightFilter,
                                                    activeAudioSurahId = highlightedSurahId,
                                                    activeAudioAyahNumber = highlightedAyahNumber,
                                                    isAudioPlaying = audioState.isPlaying,
                                                    onAyahClick = { s, a -> selectedAyahForDetails = s to a },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .testTag("mushaf_page_image_${pageNumber + 1}")
                                                )
                                            }
                                        } else {
                                            // 📖 King Fahd Complex Official Medina Mushaf Page with automatic CDN mirror fallback & live Ayah highlighting
                                            MushafMirrorImage(
                                                pageNumber = pageNumber,
                                                pageData = pageData,
                                                currentPalette = currentPalette,
                                                fontSizeSp = fontSizeSp,
                                                nightFilter = nightFilter,
                                                activeAudioSurahId = highlightedSurahId,
                                                activeAudioAyahNumber = highlightedAyahNumber,
                                                isAudioPlaying = audioState.isPlaying,
                                                onAyahClick = { s, a -> selectedAyahForDetails = s to a },
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .graphicsLayer(
                                                        scaleX = zoomScale,
                                                        scaleY = zoomScale,
                                                        translationX = panOffset.x,
                                                        translationY = panOffset.y
                                                    )
                                                    .testTag("mushaf_page_image_$pageNumber")
                                            )
                                        }

                                        if (zoomScale > 1.05f) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = Color.Black.copy(alpha = 0.7f),
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(10.dp)
                                                    .clickable {
                                                        zoomScale = 1f
                                                        panOffset = Offset.Zero
                                                        isPageZoomed = false
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Filled.ZoomOut, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "${(zoomScale * 100).toInt()}% • نقرتين للإرجاع",
                                                        fontSize = 10.sp,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    // 📝 Wahy Color-Coded Tajweed Text & Hifz Masking Mode with smooth Auto-Scroll
                                    MushafTextLayout(
                                        pageData = pageData,
                                        pageNumber = pageNumber,
                                        currentPalette = currentPalette,
                                        fontSizeSp = fontSizeSp,
                                        tajweedColorEnabled = settings.mushafTajweedColorEnabled,
                                        hifzMaskMode = activeHifzMask,
                                        mistakeMarks = settings.hifzMistakeMarks,
                                        autoScrollSpeed = if (pagerState.currentPage == pageIdx) settings.mushafAutoScrollSpeed else 0,
                                        isHudVisible = !isImmersiveMode,
                                        hasActiveAudioBanner = audioState.currentSurah != null,
                                        initialFocusSurahId = if (initialAyahNumber > 1) surahId else null,
                                        initialFocusAyahNumber = if (initialAyahNumber > 1) initialAyahNumber else 0,
                                        activeAudioSurahId = if (audioState.isPlaying || audioState.isBuffering || audioState.activeAyahNumber > 0) audioState.currentSurah?.id else null,
                                        activeAudioAyahNumber = if (audioState.currentSurah != null) audioState.activeAyahNumber else 0,
                                        onToggleHud = { isImmersiveMode = !isImmersiveMode },
                                        onAyahClick = { s, a -> selectedAyahForDetails = s to a },
                                        onPlayFromAyah = { s, a -> audioController.seekToAyah(s, a.number) },
                                        onAutoScrollReachedEnd = {
                                            if (pagerState.currentPage == pageIdx && pageIdx < 603) {
                                                coroutineScope.launch {
                                                    pagerState.animateScrollToPage(pageIdx + 1)
                                                }
                                            }
                                        }
                                    )
                                }

                            // Realistic book spine shadow along inner binding
                            val isRightPage = pageNumber % 2 == 1
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(18.dp)
                                    .align(if (isRightPage) Alignment.CenterStart else Alignment.CenterEnd)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = if (isRightPage) {
                                                listOf(Color.Black.copy(alpha = 0.07f), Color.Transparent)
                                            } else {
                                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.07f))
                                            }
                                        )
                                    )
                            )

                            // Colored Silk Ribbon Bookmarks Stack (supports multiple colored ribbons per page!)
                            val ribbonsOnPage = settings.mushafBookmarks.filter { it.pageNumber == pageNumber }
                            val showLegacyRibbon = ribbonsOnPage.isEmpty() && settings.bookmark?.pageNumber == pageNumber
                            if (ribbonsOnPage.isNotEmpty() || showLegacyRibbon) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = (-6).dp, y = (-6).dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val ribbonColors = if (ribbonsOnPage.isNotEmpty()) {
                                        ribbonsOnPage.map { MushafProHelpers.colorForId(it.colorId) }
                                    } else {
                                        listOf(Color(0xFFDC2626))
                                    }
                                    ribbonColors.forEach { ribbonColor ->
                                        Surface(
                                            modifier = Modifier
                                                .width(20.dp)
                                                .height(32.dp)
                                                .clickable { showBookmarksDialog = true },
                                            color = ribbonColor,
                                            shape = RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp),
                                            shadowElevation = 3.dp
                                        ) {
                                            Box(contentAlignment = Alignment.BottomCenter) {
                                                Text(
                                                    text = "★",
                                                    color = Color(0xFFFDE68A),
                                                    fontSize = 10.sp,
                                                    modifier = Modifier.padding(bottom = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Subtle Read Checkmark Pill on top-start if page was completed
                            if (pageNumber in settings.mushafReadPages) {
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp),
                                    color = Color(0xFF15803D).copy(alpha = 0.85f),
                                    shape = CircleShape
                                ) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = "صفحة مقروءة",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .padding(3.dp)
                                            .size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                }

                // Ultra-slim Full-Screen floating mini-pill (ONLY in Full-Screen mode, tucked at bottom edge)
                androidx.compose.animation.AnimatedVisibility(
                    visible = isImmersiveMode && !isScrubbingPage,
                    enter = fadeIn() + slideInVertically { it },
                    exit = fadeOut() + slideOutVertically { it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = IslamicGreenPrimary.copy(alpha = 0.86f),
                        border = BorderStroke(0.9.dp, Color(0x88FDE68A)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.testTag("mushaf_fullscreen_mini_bar")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { togglePlayFromCurrentPage() },
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("mushaf_fullscreen_play_btn")
                            ) {
                                Icon(
                                    imageVector = if (audioState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (audioState.isPlaying) "إيقاف مؤقت" else "تشغيل التلاوة",
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            val playingSurah = audioState.currentSurah
                            if (audioState.isPlaying && playingSurah != null) {
                                Text(
                                    text = "♫ ${playingSurah.nameArabic} • آية ${toArabicDigits(audioState.activeAyahNumber.coerceAtLeast(1))}",
                                    color = Color(0xFFFDE68A),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            } else {
                                Text(
                                    text = "ص ${toArabicDigits(currentPageNumber)} / ٦٠٤",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            }
                            IconButton(
                                onClick = { isImmersiveMode = false },
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("mushaf_exit_fullscreen_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FullscreenExit,
                                    contentDescription = "إنهاء وضع ملء الشاشة",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Floating Drag-and-Drop Page Preview Pill while scrubbing slider
                val previewPageNum = scrubPageValue.roundToInt().coerceIn(1, 604)
                val previewData = remember(previewPageNum) { QuranData.getPageData(previewPageNum) }
                val previewSurahName = previewData.surahs.firstOrNull()?.surah?.nameArabic ?: ""

                androidx.compose.animation.AnimatedVisibility(
                    visible = isScrubbingPage,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.Center)
                ) {
                    Surface(
                        color = IslamicGreenPrimary.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 10.dp,
                        border = BorderStroke(1.5.dp, IslamicGoldPrimary),
                        modifier = Modifier.testTag("mushaf_scrubber_preview")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "صفحة ${toArabicDigits(previewPageNum)} من ٦٠٤",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                            Text(
                                text = "سورة $previewSurahName • الجزء ${previewData.juz} • الحزب ${previewData.hizb}",
                                color = Color(0xFFFDE68A),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "أفلت للانتقال الفوري",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 10.5.sp
                            )
                        }
                    }
                }
            }

            // 3. Docked Bottom Bar with Merged Audio Strip + Scrubber + 5-Action Pill Dock (NEVER overlaps Mushaf!)
            AnimatedVisibility(
                visible = !isImmersiveMode,
                enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
            ) {
                val speedSteps = remember { listOf(0.75f, 1.0f, 1.25f) }
                WahyFloatingBottomBar(
                    isNightTheme = currentPalette.id == "night",
                    isImageMode = settings.mushafViewMode == "mushaf_page",
                    scrubPageValue = scrubPageValue,
                    audioState = audioState,
                    isPlaying = audioState.isPlaying,
                    isBookmarked = isBookmarkedPage,
                    isCurrentPageRead = isCurrentPageRead,
                    activeHifzMask = activeHifzMask,
                    onScrubChange = { newVal ->
                        isScrubbingPage = true
                        scrubPageValue = newVal
                    },
                    onScrubFinished = {
                        val targetIdx = (scrubPageValue.roundToInt() - 1).coerceIn(0, 603)
                        isScrubbingPage = false
                        coroutineScope.launch {
                            pagerState.scrollToPage(targetIdx)
                        }
                    },
                    onTogglePlay = { togglePlayFromCurrentPage() },
                    onPreviousAyah = { audioController.previousAyah() },
                    onNextAyah = { audioController.nextAyah() },
                    onCycleSpeed = {
                        val idx = speedSteps.indexOfFirst { kotlin.math.abs(it - audioState.playbackSpeed) < 0.05f }
                        audioController.setPlaybackSpeed(speedSteps[(idx + 1) % speedSteps.size])
                    },
                    onToggleViewMode = {
                        val nextMode = if (settings.mushafViewMode == "mushaf_page") "mushaf_text" else "mushaf_page"
                        userPrefs.setMushafViewMode(nextMode)
                        bookmarkMessage = if (nextMode == "mushaf_text") {
                            "تم التبديل للمصحف النصي بتظليل دقيق لكل آية"
                        } else {
                            "تم التبديل للمصحف الورقي المصوّر"
                        }
                    },
                    onStopAudio = { audioController.stop() },
                    onOpenReciters = { showRecitersSheet = true },
                    onOpenBookmarks = { showBookmarksDialog = true },
                    onOpenQuickTools = { showQuickToolsDialog = true },
                    onEnterFullScreen = {
                        isImmersiveMode = true
                        bookmarkMessage = "وضع ملء الشاشة • اسحب للتنقل بين الصفحات أو اضغط لإظهار الأشرطة"
                    },
                    onOpenJumpSearch = { showJumpDialog = true }
                )
            }
        }

        // Floating Toast / Feedback Pill
        androidx.compose.animation.AnimatedVisibility(
            visible = bookmarkMessage != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = if (isImmersiveMode) 10.dp else 64.dp, start = 20.dp, end = 20.dp)
        ) {
            bookmarkMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = IslamicGreenPrimary.copy(alpha = 0.95f),
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, Color(0x88FDE68A))
                ) {
                    Text(
                        text = msg,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }

    // 4-Tab Specialized Mushaf Index & Jump Dialog (Surahs / 30 Juz / Bookmarks / Page)
    if (showJumpDialog) {
        MushafProIndexDialog(
            currentPageNumber = currentPageNumber,
            bookmarks = settings.mushafBookmarks,
            readPages = settings.mushafReadPages,
            onJumpToPage = { page ->
                coroutineScope.launch {
                    pagerState.scrollToPage((page - 1).coerceIn(0, 603))
                }
            },
            onDismiss = { showJumpDialog = false }
        )
    }

    // Multi-Bookmark Manager Dialog
    if (showBookmarksDialog) {
        MushafMultiBookmarkDialog(
            currentPageNumber = currentPageNumber,
            currentSurahName = currentSurah.nameArabic,
            existingBookmarks = settings.mushafBookmarks,
            onSaveToSlot = { preset ->
                userPrefs.saveNamedMushafBookmark(
                    slotId = preset.id,
                    label = preset.label,
                    colorId = preset.colorId,
                    pageNumber = currentPageNumber,
                    surahId = currentSurah.id
                )
                bookmarkMessage = "تم حفظ «${preset.label}» عند صفحة $currentPageNumber 🔖"
                showBookmarksDialog = false
            },
            onJumpToPage = { page ->
                coroutineScope.launch {
                    pagerState.scrollToPage((page - 1).coerceIn(0, 603))
                }
                showBookmarksDialog = false
            },
            onRemoveBookmark = { slotId ->
                userPrefs.removeMushafBookmark(slotId)
            },
            onDismiss = { showBookmarksDialog = false }
        )
    }

    // Display, Paper Themes, Font Size, Tajweed Colors & Keep-Screen-On Dialog
    if (showThemeDialog) {
        MushafDisplaySettingsDialog(
            currentThemeId = settings.mushafPaperTheme,
            fontSizeSp = settings.mushafFontSizeSp,
            keepScreenOn = settings.mushafKeepScreenOn,
            tajweedColorEnabled = settings.mushafTajweedColorEnabled,
            onSelectTheme = { userPrefs.setMushafPaperTheme(it) },
            onFontSizeChange = { userPrefs.setMushafFontSize(it) },
            onKeepScreenOnChange = { userPrefs.setMushafKeepScreenOn(it) },
            onTajweedColorChange = {
                userPrefs.setMushafTajweedColorEnabled(it)
                if (it && settings.mushafViewMode == "mushaf_page") {
                    userPrefs.setMushafViewMode("mushaf_text")
                }
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    var showKhatmahDuaDialog by remember { mutableStateOf(false) }

    // Wahy + Maher Center Quick Tools Dialog
    if (showQuickToolsDialog) {
        WahyQuickToolsDialog(
            settings = settings,
            audioState = audioState,
            currentPageNumber = currentPageNumber,
            isCurrentPageRead = isCurrentPageRead,
            activeHifzMask = activeHifzMask,
            repeatCountMode = repeatCountMode,
            onToggleViewMode = {
                val nextMode = if (settings.mushafViewMode == "mushaf_page") "mushaf_text" else "mushaf_page"
                userPrefs.setMushafViewMode(nextMode)
                bookmarkMessage = if (nextMode == "mushaf_page") "وضع المصحف الورقي المصوّر" else "وضع المصحف النصي بالتجويد الملوّن"
            },
            onToggleTajweedColor = { enabled ->
                userPrefs.setMushafTajweedColorEnabled(enabled)
                if (enabled && settings.mushafViewMode == "mushaf_page") {
                    userPrefs.setMushafViewMode("mushaf_text")
                }
            },
            onSelectHifzMask = { mode ->
                activeHifzMask = mode
                if (mode != HifzMaskMode.SHOW_ALL && settings.mushafViewMode == "mushaf_page") {
                    userPrefs.setMushafViewMode("mushaf_text")
                }
            },
            onSelectAutoScrollSpeed = { spd ->
                userPrefs.setMushafAutoScrollSpeed(spd)
            },
            onToggleTalqeenPause = { enabled ->
                audioController.setTalqeenPause(enabled)
                bookmarkMessage = if (enabled) "تم تفعيل وقفة التلقين للترديد خلف القارئ 🎙" else "تم إيقاف وقفة التلقين"
            },
            onCycleRepeat = {
                val nextRepeat = when (repeatCountMode) {
                    1 -> 3
                    3 -> 5
                    5 -> 7
                    7 -> 99
                    else -> 1
                }
                audioController.setAyahRepeatCount(nextRepeat)
            },
            onToggleMarkPageRead = {
                val nowRead = userPrefs.toggleMushafPageRead(currentPageNumber)
                if (nowRead) userPrefs.recordDailyQuranPageRead()
                bookmarkMessage = if (nowRead) {
                    "✓ تم احتساب صفحة $currentPageNumber ضمن الختمة (${settings.mushafReadPages.size + 1}/604)"
                } else {
                    "تم إلغاء علامة القراءة عن صفحة $currentPageNumber"
                }
            },
            onOpenReciters = {
                showQuickToolsDialog = false
                showRecitersSheet = true
            },
            onOpenSleepTimer = {
                showQuickToolsDialog = false
                showSleepTimerDialog = true
            },
            onOpenKhatmahDua = {
                showQuickToolsDialog = false
                showKhatmahDuaDialog = true
            },
            onDismiss = { showQuickToolsDialog = false }
        )
    }

    if (showKhatmahDuaDialog) {
        KhatmahDuaDialog(
            onDismiss = { showKhatmahDuaDialog = false },
            onShareAsCard = onShareAsCard
        )
    }

    // 80 Reciters Selection Modal Sheet with Ayah-Sync filter
    if (showRecitersSheet) {
        var reciterSearchQuery by remember { mutableStateOf("") }
        var onlyAyahSync by remember { mutableStateOf(false) }
        val filteredReciters = remember(reciterSearchQuery, onlyAyahSync) {
            QuranData.reciters.filter { r ->
                val matchesQuery = reciterSearchQuery.isBlank() || r.name.contains(reciterSearchQuery.trim())
                val matchesSync = !onlyAyahSync || r.supportsAyahSync
                matchesQuery && matchesSync
            }
        }

        AlertDialog(
            onDismissRequest = { showRecitersSheet = false },
            title = {
                Text("اختر قارئ القرآن الكريم (${QuranData.reciters.size} قارئاً)", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = reciterSearchQuery,
                        onValueChange = { reciterSearchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("ابحث عن القارئ (مثل: العفاسي، الحصري، السديس)...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    FilterChip(
                        selected = onlyAyahSync,
                        onClick = { onlyAyahSync = !onlyAyahSync },
                        label = { Text("قراء المزامنة الدقيقة آية بآية فقط", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    )

                    LazyColumn(modifier = Modifier.heightIn(max = 330.dp)) {
                        items(filteredReciters, key = { it.id }) { reciter ->
                            val isSelected = reciter.id == audioState.currentReciter.id
                            ListItem(
                                headlineContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = reciter.name,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (reciter.supportsAyahSync) {
                                            Surface(
                                                color = IslamicGoldLight,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "آية بآية",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = IslamicGoldDark,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                },
                                supportingContent = {
                                    Text(reciter.description, fontSize = 11.sp)
                                },
                                trailingContent = {
                                    if (isSelected) {
                                        Icon(Icons.Filled.Check, contentDescription = null, tint = IslamicGreenPrimary)
                                    }
                                },
                                modifier = Modifier
                                    .clickable {
                                        audioController.selectReciter(reciter)
                                        showRecitersSheet = false
                                    }
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRecitersSheet = false }) {
                    Text("إغلاق")
                }
            }
        )
    }

    // Ayah Details and Tafseer Modal
    selectedAyahForDetails?.let { (surahObj, ayah) ->
        var selectedTafseerTab by remember { mutableIntStateOf(0) }
        val tafseer = remember(surahObj.id, ayah.number) {
            TafseerData.getTafseer(surahObj.id, ayah.number)
        }

        AlertDialog(
            onDismissRequest = { selectedAyahForDetails = null },
            title = {
                Text(
                    text = "الآية ${ayah.number} - سورة ${surahObj.nameArabic}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = IslamicGreenPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "﴿${ayah.text}﴾",
                        fontFamily = AmiriFontFamily,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslamicGoldPrimary,
                        textAlign = TextAlign.Right,
                        lineHeight = 28.sp,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Interactive Maher Word Mistake Marker Strip (uses canonical tokenizer so indices match Maher Voice)
                    val ayahWords = remember(ayah.text) {
                        QuranData.splitAyahWords(ayah.text)
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(ayahWords.size) { wIdx ->
                            val word = ayahWords[wIdx]
                            val sev = settings.hifzMistakeMarks["${surahObj.id}:${ayah.number}:$wIdx"]
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = when (sev) {
                                    "red" -> Color(0xFFDC2626).copy(alpha = 0.18f)
                                    "amber" -> Color(0xFFD97706).copy(alpha = 0.18f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                },
                                border = when (sev) {
                                    "red" -> BorderStroke(1.dp, Color(0xFFDC2626))
                                    "amber" -> BorderStroke(1.dp, Color(0xFFD97706))
                                    else -> null
                                },
                                modifier = Modifier.clickable {
                                    userPrefs.cycleHifzWordMistake(surahObj.id, ayah.number, wIdx)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    if (sev != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(if (sev == "red") Color(0xFFDC2626) else Color(0xFFD97706))
                                        )
                                    }
                                    Text(
                                        text = word,
                                        fontFamily = AmiriFontFamily,
                                        fontSize = 13.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "اضغط على أي كلمة لتعليم موضع تردد (🟠) أو خطأ حفظ (🔴)",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Tafseer, Lexicon & Mutashabihat Tabs
                    ScrollableTabRow(
                        selectedTabIndex = selectedTafseerTab,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = IslamicGreenPrimary,
                        edgePadding = 4.dp
                    ) {
                        Tab(
                            selected = selectedTafseerTab == 0,
                            onClick = { selectedTafseerTab = 0 },
                            text = { Text("الميسر", fontSize = 11.sp, fontWeight = if (selectedTafseerTab == 0) FontWeight.Bold else FontWeight.Normal) }
                        )
                        Tab(
                            selected = selectedTafseerTab == 1,
                            onClick = { selectedTafseerTab = 1 },
                            text = { Text("السعدي", fontSize = 11.sp, fontWeight = if (selectedTafseerTab == 1) FontWeight.Bold else FontWeight.Normal) }
                        )
                        Tab(
                            selected = selectedTafseerTab == 2,
                            onClick = { selectedTafseerTab = 2 },
                            text = { Text("ابن كثير", fontSize = 11.sp, fontWeight = if (selectedTafseerTab == 2) FontWeight.Bold else FontWeight.Normal) }
                        )
                        Tab(
                            selected = selectedTafseerTab == 3,
                            onClick = { selectedTafseerTab = 3 },
                            text = { Text("غريب القرآن", fontSize = 11.sp, fontWeight = if (selectedTafseerTab == 3) FontWeight.Bold else FontWeight.Normal) }
                        )
                        Tab(
                            selected = selectedTafseerTab == 4,
                            onClick = { selectedTafseerTab = 4 },
                            text = { Text("المتشابهات", fontSize = 11.sp, fontWeight = if (selectedTafseerTab == 4) FontWeight.Bold else FontWeight.Normal) }
                        )
                    }

                    // Content Box
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        LazyColumn(modifier = Modifier.padding(8.dp)) {
                            item {
                                when (selectedTafseerTab) {
                                    0 -> {
                                        Text(text = "التفسير الميسر (مجمع الملك فهد):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = IslamicGreenPrimary)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(text = tafseer.muyassar, fontSize = 13.sp, lineHeight = 21.sp)
                                    }
                                    1 -> {
                                        Text(text = "تيسير الكريم الرحمن (للشيخ السعدي):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = IslamicGreenPrimary)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(text = tafseer.saadi, fontSize = 13.sp, lineHeight = 21.sp)
                                    }
                                    2 -> {
                                        Text(text = "تفسير القرآن العظيم (لابن كثير):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = IslamicGreenPrimary)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(text = tafseer.ibnKathir, fontSize = 13.sp, lineHeight = 21.sp)
                                    }
                                    3 -> {
                                        val lexiconMatches = remember(surahObj.id, ayah.text) {
                                            QuranLexiconData.findLexiconMatchesForAyah(surahObj.id, ayah.text)
                                        }
                                        val asbabList = remember(surahObj.id, ayah.number) {
                                            QuranLexiconData.findAsbabNuzul(surahObj.id, ayah.number)
                                        }
                                        var focusedWord by remember(surahObj.id, ayah.number) {
                                            mutableStateOf(lexiconMatches.firstOrNull())
                                        }

                                        Text(
                                            text = "معجم غريب الآية والإعراب الميسّر:",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            color = IslamicGoldPrimary
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))

                                        if (lexiconMatches.isNotEmpty()) {
                                            LazyRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                items(lexiconMatches) { entry ->
                                                    val isSel = focusedWord?.normalizedMatch == entry.normalizedMatch
                                                    FilterChip(
                                                        selected = isSel,
                                                        onClick = { focusedWord = entry },
                                                        label = {
                                                            Text(
                                                                text = entry.word,
                                                                fontFamily = AmiriFontFamily,
                                                                fontSize = 14.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                            focusedWord?.let { fw ->
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Surface(
                                                    color = IslamicGreenLight.copy(alpha = 0.55f),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Text(
                                                            text = "«${fw.word}»",
                                                            fontFamily = AmiriFontFamily,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 16.sp,
                                                            color = IslamicGreenPrimary
                                                        )
                                                        Text(
                                                            text = "المعنى: ${fw.meaning}",
                                                            fontSize = 12.5.sp,
                                                            lineHeight = 19.sp
                                                        )
                                                        Text(
                                                            text = "فائدة نحوية: ${fw.grammarNote}",
                                                            fontSize = 11.5.sp,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        } else if (tafseer.gharibWords.isNotEmpty()) {
                                            tafseer.gharibWords.forEach { (word, meaning) ->
                                                Text(text = "• $word: $meaning", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                            }
                                        } else {
                                            Text(text = "ألفاظ هذه الآية ميسّرة المعنى وواضحة الدلالة بحمد الله.", fontSize = 12.sp)
                                        }

                                        if (asbabList.isNotEmpty() || tafseer.asbabNuzul != null) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            HorizontalDivider()
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "أسباب النزول والفضائل الموثّقة:",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.5.sp,
                                                color = IslamicGreenPrimary
                                            )
                                            asbabList.forEach { sabab ->
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = sabab.occasionTitle,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = IslamicGoldDark
                                                )
                                                Text(
                                                    text = sabab.occasionText,
                                                    fontSize = 12.sp,
                                                    lineHeight = 19.sp
                                                )
                                                Text(
                                                    text = "المصدر: ${sabab.source}",
                                                    fontSize = 10.5.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (asbabList.isEmpty() && tafseer.asbabNuzul != null) {
                                                Text(text = tafseer.asbabNuzul, fontSize = 12.sp, lineHeight = 19.sp)
                                            }
                                        }
                                    }
                                    4 -> {
                                        var mutashabihat by remember(surahObj.id, ayah.number) {
                                            mutableStateOf<List<MutashabihMatch>?>(null)
                                        }
                                        LaunchedEffect(surahObj.id, ayah.number) {
                                            mutashabihat = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                                MutashabihatEngine.findSimilarVerses(surahObj, ayah)
                                            }
                                        }
                                        val loadedMatches = mutashabihat
                                        if (loadedMatches == null) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 14.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = IslamicGreenPrimary)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("جاري البحث عن المتشابهات اللفظية...", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        } else {
                                            MutashabihatComparisonSection(
                                                matches = loadedMatches,
                                                onJumpToMatch = { match ->
                                                    val targetPg = QuranData.getApproxPageForAyah(match.surah.id, match.ayah.number)
                                                    selectedAyahForDetails = null
                                                    coroutineScope.launch {
                                                        pagerState.animateScrollToPage((targetPg - 1).coerceIn(0, 603))
                                                    }
                                                    bookmarkMessage = "الانتقال إلى سورة ${match.surah.nameArabic} • آية ${match.ayah.number}"
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                audioController.seekToAyah(surahObj, ayah.number)
                                bookmarkMessage = "♫ جاري التلاوة من الآية ${ayah.number} في سورة ${surahObj.nameArabic}"
                                selectedAyahForDetails = null
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("استماع من هنا", fontSize = 11.5.sp, maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = {
                                ayahForTadabbur = surahObj to ayah
                                selectedAyahForDetails = null
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تدوين خاطرة", fontSize = 11.5.sp, maxLines = 1)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TextButton(
                            onClick = {
                                userPrefs.saveBookmark(surahObj.id, ayah.number, currentPageNumber)
                                bookmarkMessage = "تم حفظ علامة القراءة عند الآية ${ayah.number} ✨"
                                selectedAyahForDetails = null
                            }
                        ) {
                            Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("حفظ علامة", fontSize = 12.sp)
                        }

                        TextButton(
                            onClick = {
                                copyAyahText(surahObj.nameArabic, ayah)
                                selectedAyahForDetails = null
                            }
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("نسخ", fontSize = 12.sp)
                        }

                        TextButton(
                            onClick = {
                                shareAyah(surahObj.nameArabic, ayah)
                                selectedAyahForDetails = null
                            }
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("مشاركة", fontSize = 12.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            onShareAsCard("﴿${ayah.text}﴾", "سورة ${surahObj.nameArabic} • الآية ${ayah.number}")
                            selectedAyahForDetails = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ayah_design_card_btn")
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp), tint = IslamicGoldDark)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تصميم بطاقة مصوّرة لهذه الآية", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = IslamicGreenPrimary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedAyahForDetails = null }) {
                    Text("إغلاق")
                }
            }
        )
    }

    // Quick Tadabbur Reflection Dialog tied directly to this Ayah & Page
    ayahForTadabbur?.let { (surahObj, ayah) ->
        AddTadabburDialog(
            defaultTitle = "سورة ${surahObj.nameArabic} • الآية ${ayah.number}",
            onDismiss = { ayahForTadabbur = null },
            onSave = { title, noteText, tag ->
                userPrefs.addLocalTadabburNote(
                    sourceType = "AYAH",
                    referenceTitle = title,
                    surahId = surahObj.id,
                    ayahNumber = ayah.number,
                    pageNumber = currentPageNumber,
                    noteText = noteText,
                    tag = tag
                )
                val uid = com.example.service.safeFirebaseAuthOrNull(context)?.currentUser?.uid
                if (!uid.isNullOrBlank()) {
                    coroutineScope.launch {
                        runCatching {
                            SadafCloudRepository(context.applicationContext).addReflection(
                                userId = uid,
                                sourceType = "AYAH",
                                referenceTitle = title,
                                surahId = surahObj.id,
                                ayahNumber = ayah.number,
                                pageNumber = currentPageNumber,
                                noteText = noteText,
                                tag = tag
                            )
                        }
                    }
                }
                bookmarkMessage = "تم حفظ خاطرتك التدبرية بنجاح في دفتر سَدْف ✨"
                ayahForTadabbur = null
            }
        )
    }

    if (showSleepTimerDialog) {
        QuranSleepTimerDialog(
            audioState = audioState,
            onSelectMinutes = { mins ->
                audioController.setSleepTimerMinutes(mins)
                bookmarkMessage = "تم ضبط مؤقت النوم على $mins دقيقة 🌙"
            },
            onSelectEndOfSurah = {
                audioController.setSleepTimerEndOfSurah()
                bookmarkMessage = "ستتوقف التلاوة تلقائياً عند نهاية السورة 🌙"
            },
            onCancelTimer = {
                audioController.cancelSleepTimer()
                bookmarkMessage = "تم إلغاء مؤقت النوم"
            },
            onDismiss = { showSleepTimerDialog = false }
        )
    }

    // Quick "تفسير واستماع آيات الصفحة" Dialog — accessible in Medina Image Mode via Top Bar button or Long-Press
    if (showPageTafseerDialog) {
        AlertDialog(
            onDismissRequest = { showPageTafseerDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoStories,
                        contentDescription = null,
                        tint = IslamicGreenPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "تفسير آيات صفحة ${toArabicDigits(currentPageNumber)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = IslamicGreenPrimary
                        )
                        Text(
                            text = "اضغط على أي آية للتفسير أو زر التشغيل للاستماع منها",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    currentPageData.surahs.forEach { surahOnPage ->
                        item(key = "page_tafseer_header_${surahOnPage.surah.id}") {
                            Surface(
                                color = IslamicGreenPrimary.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "سورة ${surahOnPage.surah.nameArabic}",
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = IslamicGreenPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        items(
                            items = surahOnPage.ayat,
                            key = { "page_tafseer_${surahOnPage.surah.id}_${it.number}" }
                        ) { ayah ->
                            val isActiveAyah = audioState.currentSurah?.id == surahOnPage.surah.id &&
                                audioState.activeAyahNumber == ayah.number
                            val briefTafseer = remember(surahOnPage.surah.id, ayah.number) {
                                TafseerData.getTafseer(surahOnPage.surah.id, ayah.number).muyassar
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isActiveAyah) {
                                    IslamicGoldLight.copy(alpha = 0.35f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = if (isActiveAyah) BorderStroke(1.dp, IslamicGoldPrimary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showPageTafseerDialog = false
                                        selectedAyahForDetails = surahOnPage.surah to ayah
                                    }
                                    .testTag("page_tafseer_ayah_${surahOnPage.surah.id}_${ayah.number}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${ayah.text} ﴿${toArabicDigits(ayah.number)}﴾",
                                            fontFamily = AmiriFontFamily,
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 24.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (briefTafseer.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = briefTafseer,
                                                fontSize = 11.5.sp,
                                                lineHeight = 17.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    FilledTonalIconButton(
                                        onClick = {
                                            audioController.seekToAyah(surahOnPage.surah, ayah.number)
                                            showPageTafseerDialog = false
                                        },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("page_tafseer_play_${surahOnPage.surah.id}_${ayah.number}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = "استماع من الآية ${ayah.number}",
                                            tint = IslamicGreenPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPageTafseerDialog = false }) {
                    Text("إغلاق")
                }
            }
        )
    }
}

@Composable
fun MushafTextLayout(
    pageData: MushafPageData,
    pageNumber: Int,
    currentPalette: MushafThemePalette,
    fontSizeSp: Int,
    tajweedColorEnabled: Boolean = true,
    hifzMaskMode: HifzMaskMode = HifzMaskMode.SHOW_ALL,
    mistakeMarks: Map<String, String> = emptyMap(),
    autoScrollSpeed: Int = 0,
    isHudVisible: Boolean = true,
    hasActiveAudioBanner: Boolean = false,
    initialFocusSurahId: Int? = null,
    initialFocusAyahNumber: Int = 0,
    activeAudioSurahId: Int? = null,
    activeAudioAyahNumber: Int = 0,
    onToggleHud: () -> Unit = {},
    onAyahClick: (Surah, Ayah) -> Unit,
    onPlayFromAyah: ((Surah, Ayah) -> Unit)? = null,
    onAutoScrollReachedEnd: () -> Unit = {}
) {
    val listState = rememberLazyListState()
    val isNight = currentPalette.id == "night"
    var revealedAyahKeys by remember(pageNumber, hifzMaskMode) { mutableStateOf(setOf<String>()) }

    // Smooth Hands-Free Auto-Scroll when enabled (speed 1=slow, 2=medium, 3=fast), auto-flipping at page end
    LaunchedEffect(autoScrollSpeed, pageNumber) {
        if (autoScrollSpeed > 0) {
            val pxPerTick = when (autoScrollSpeed) {
                1 -> 0.85f
                2 -> 1.75f
                else -> 3.0f
            }
            var stalledTicks = 0
            while (true) {
                delay(32L)
                val consumed = listState.scrollBy(pxPerTick)
                if (consumed < 0.05f && !listState.canScrollForward) {
                    stalledTicks++
                    if (stalledTicks >= 45) { // ~1.5s pause at page end before smooth page turn
                        onAutoScrollReachedEnd()
                        break
                    }
                } else {
                    stalledTicks = 0
                }
            }
        }
    }

    // Build flat item index map so we can auto-scroll smoothly right to the active recited Ayah
    val flatItems = remember(pageData) {
        buildList<Any> {
            pageData.surahs.forEach { surahOnPage ->
                if (surahOnPage.isStartingOnThisPage) {
                    add("HEADER_${surahOnPage.surah.id}")
                    if (surahOnPage.surah.id != 1 && surahOnPage.surah.id != 9) {
                        add("BISMILLAH_${surahOnPage.surah.id}")
                    }
                }
                surahOnPage.ayat.forEach { ayah ->
                    add(surahOnPage.surah to ayah)
                }
            }
        }
    }

    // Scroll to initial target Ayah when opened from search/Mutashabihat/Hifz
    LaunchedEffect(initialFocusSurahId, initialFocusAyahNumber, flatItems) {
        if (initialFocusSurahId != null && initialFocusAyahNumber > 0) {
            val targetIdx = flatItems.indexOfFirst { entry ->
                entry is Pair<*, *> &&
                    (entry.first as? Surah)?.id == initialFocusSurahId &&
                    (entry.second as? Ayah)?.number == initialFocusAyahNumber
            }
            if (targetIdx >= 0) {
                listState.scrollToItem(targetIdx)
            }
        }
    }

    LaunchedEffect(activeAudioSurahId, activeAudioAyahNumber, pageNumber) {
        if (activeAudioSurahId != null && activeAudioAyahNumber > 0) {
            val targetIdx = flatItems.indexOfFirst { entry ->
                entry is Pair<*, *> &&
                    (entry.first as? Surah)?.id == activeAudioSurahId &&
                    (entry.second as? Ayah)?.number == activeAudioAyahNumber
            }
            if (targetIdx >= 0) {
                listState.animateScrollToItem((targetIdx - 1).coerceAtLeast(0))
            }
        }
    }

    // Bars sit cleanly outside the Mushaf pager now, so no inflated overlap padding is needed!
    val topContentPadding = 6.dp
    val bottomContentPadding = if (isHudVisible) 14.dp else 44.dp

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Tappable Page Header (cleanly toggles Immersive HUD on tap!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleHud)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "الجزء ${toArabicDigits(pageData.juz)}، الحزب ${toArabicDigits(pageData.hizb)}",
                fontFamily = AmiriFontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = currentPalette.ayahNumberColor
            )
            val surahTitle = pageData.surahs.firstOrNull()?.surah?.nameArabic ?: ""
            Text(
                text = "$surahTitle • اضغط لإخفاء الأشرطة",
                fontFamily = AmiriFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = currentPalette.ayahNumberColor
            )
        }

        HorizontalDivider(color = currentPalette.innerLineColor.copy(alpha = 0.6f), thickness = 0.8.dp)

        if (flatItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(onClick = onToggleHud),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(color = IslamicGreenPrimary, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                    Text(
                        text = "جاري تجهيز آيات الصفحة...",
                        fontFamily = AmiriFontFamily,
                        fontSize = 14.sp,
                        color = currentPalette.ayahNumberColor
                    )
                }
            }
        } else {
            // Scrollable item-per-Ayah content with generous top/bottom inset clearance so HUD never covers verses!
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(onClick = onToggleHud),
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = topContentPadding, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                items(flatItems.size) { idx ->
                    when (val entry = flatItems[idx]) {
                        is String -> {
                            if (entry.startsWith("HEADER_")) {
                                val sId = entry.removePrefix("HEADER_").toIntOrNull()
                                val s = pageData.surahs.find { it.surah.id == sId }?.surah
                                if (s != null) {
                                    WahyOrnateSurahBanner(
                                        surahName = s.nameArabic,
                                        revelationType = s.revelationType,
                                        ayahCount = s.ayahCount,
                                        palette = currentPalette
                                    )
                                }
                            } else if (entry.startsWith("BISMILLAH_")) {
                            Text(
                                text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                                fontFamily = AmiriFontFamily,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = currentPalette.textColor,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }

                    is Pair<*, *> -> {
                        val s = entry.first as? Surah ?: return@items
                        val ayah = entry.second as? Ayah ?: return@items
                        val ayahKey = "${s.id}_${ayah.number}"
                        val isActiveAyah = activeAudioSurahId == s.id && activeAudioAyahNumber == ayah.number
                        val isMasked = hifzMaskMode != HifzMaskMode.SHOW_ALL && ayahKey !in revealedAyahKeys

                        val mistakePrefix = "${s.id}:${ayah.number}:"
                        val redMistakes = mistakeMarks.count { it.key.startsWith(mistakePrefix) && it.value == "red" }
                        val amberMistakes = mistakeMarks.count { it.key.startsWith(mistakePrefix) && it.value == "amber" }

                        val softHighlightBg = when {
                            isActiveAyah && isNight -> Color(0x42FDE68A)
                            isActiveAyah -> Color(0x3CF59E0B) // Warm golden-amber live recitation highlighter!
                            isMasked -> currentPalette.headerBannerBg.copy(alpha = 0.45f)
                            else -> Color.Transparent
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = softHighlightBg,
                            border = if (isActiveAyah) BorderStroke(1.3.dp, if (isNight) Color(0xAAFDE68A) else Color(0xAA15803D)) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (hifzMaskMode != HifzMaskMode.SHOW_ALL && ayahKey !in revealedAyahKeys) {
                                        revealedAyahKeys = revealedAyahKeys + ayahKey
                                    } else {
                                        onAyahClick(s, ayah)
                                    }
                                }
                                .testTag("mushaf_ayah_${s.id}_${ayah.number}")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                if (isMasked) {
                                    val maskedStr = remember(ayah.text, hifzMaskMode) {
                                        HifzTextMasker.maskAyahText(ayah.text, hifzMaskMode)
                                    }
                                    Text(
                                        text = "$maskedStr ﴿${toArabicDigits(ayah.number)}﴾",
                                        fontFamily = AmiriFontFamily,
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp * 1.65).sp,
                                        color = currentPalette.textColor.copy(alpha = 0.65f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else if (tajweedColorEnabled) {
                                    val coloredText = remember(ayah.text, currentPalette.textColor, isNight) {
                                        TajweedColorizer.colorize(
                                            text = "${ayah.text} ﴿${toArabicDigits(ayah.number)}﴾",
                                            baseTextColor = currentPalette.textColor,
                                            isNight = isNight
                                        )
                                    }
                                    Text(
                                        text = coloredText,
                                        fontFamily = AmiriFontFamily,
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp * 1.65).sp,
                                        fontWeight = if (isActiveAyah) FontWeight.SemiBold else FontWeight.Normal,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    Text(
                                        text = "${ayah.text} ﴿${toArabicDigits(ayah.number)}﴾",
                                        fontFamily = AmiriFontFamily,
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp * 1.65).sp,
                                        fontWeight = if (isActiveAyah) FontWeight.Bold else FontWeight.Normal,
                                        color = currentPalette.textColor,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (isActiveAyah || redMistakes > 0 || amberMistakes > 0) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (isActiveAyah) {
                                            Surface(
                                                color = IslamicGreenPrimary,
                                                shape = RoundedCornerShape(20.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        Icons.Filled.GraphicEq,
                                                        contentDescription = null,
                                                        tint = Color(0xFFFDE68A),
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "الآية ${toArabicDigits(ayah.number)}",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                        }
                                        if (redMistakes > 0) {
                                            Surface(
                                                color = Color(0xFFDC2626).copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(20.dp)
                                            ) {
                                                Text(
                                                    text = "● $redMistakes خطأ حفظ",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFDC2626),
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (amberMistakes > 0) {
                                            Surface(
                                                color = Color(0xFFD97706).copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(20.dp)
                                            ) {
                                                Text(
                                                    text = "● $amberMistakes تردد",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFD97706),
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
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
            }
        }

        // Wahy Ornate Corner Page Number Footer (also toggles HUD on tap)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleHud)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = if (pageNumber % 2 == 1) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            WahyPageNumberOrnament(
                pageNumber = pageNumber,
                palette = currentPalette
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Calibrated highlight rectangle in normalized PNG image coordinates (0f..1f relative to the actual
 * rendered ContentScale.Fit Medina Mushaf page image, NOT the surrounding container).
 */
private data class MushafHighlightRect(
    val topFrac: Float,
    val bottomFrac: Float,
    val leftFrac: Float = 0.03f,
    val rightFrac: Float = 0.97f
)

/**
 * Computes the exact calibrated highlight rectangle (relative to the rendered Medina Mushaf PNG)
 * for [targetAyahNumber] of [targetSurahId] on [pageNumber].
 *
 * - Page 1 (Al-Fatihah) uses exact pixel-calibrated line/column bounds verified directly against
 *   the top-aligned Medina Mushaf 001.png (where the 7 lines span y = 0.128..0.500 and the bottom
 *   half is blank decorative margin).
 * - Page 2 (Al-Baqarah 1-5) uses the matching top-aligned compact 6-line Medina 002.png frame.
 * - Pages 3-604 use the 15-line Medina Mushaf calligraphy grid (0.018..0.968) weighted by Surah
 *   headers, Bismillah lines, and real Ayah character lengths.
 */
private fun computeAyahHighlightRect(
    pageNumber: Int,
    pageData: MushafPageData,
    targetSurahId: Int?,
    targetAyahNumber: Int
): MushafHighlightRect? {
    if (targetSurahId == null || targetAyahNumber <= 0) return null

    // Exact pixel-calibrated coordinates for Page 1 (Surah Al-Fatihah, 001.png)
    if (pageNumber == 1 && targetSurahId == 1) {
        return when (targetAyahNumber) {
            1 -> MushafHighlightRect(topFrac = 0.128f, bottomFrac = 0.184f, leftFrac = 0.24f, rightFrac = 0.76f)
            2 -> MushafHighlightRect(topFrac = 0.184f, bottomFrac = 0.238f, leftFrac = 0.20f, rightFrac = 0.80f)
            3 -> MushafHighlightRect(topFrac = 0.238f, bottomFrac = 0.292f, leftFrac = 0.45f, rightFrac = 0.86f)
            4 -> MushafHighlightRect(topFrac = 0.238f, bottomFrac = 0.292f, leftFrac = 0.14f, rightFrac = 0.46f)
            5 -> MushafHighlightRect(topFrac = 0.292f, bottomFrac = 0.344f, leftFrac = 0.26f, rightFrac = 0.86f)
            6 -> MushafHighlightRect(topFrac = 0.340f, bottomFrac = 0.394f, leftFrac = 0.38f, rightFrac = 0.86f)
            7 -> MushafHighlightRect(topFrac = 0.392f, bottomFrac = 0.502f, leftFrac = 0.14f, rightFrac = 0.86f)
            else -> null
        }
    }

    // Calibrated compact top-aligned layout for Page 2 (Surah Al-Baqarah 1-5, 002.png)
    if (pageNumber == 2 && targetSurahId == 2) {
        return when (targetAyahNumber) {
            1 -> MushafHighlightRect(topFrac = 0.145f, bottomFrac = 0.202f, leftFrac = 0.56f, rightFrac = 0.86f)
            2 -> MushafHighlightRect(topFrac = 0.145f, bottomFrac = 0.258f, leftFrac = 0.14f, rightFrac = 0.86f)
            3 -> MushafHighlightRect(topFrac = 0.258f, bottomFrac = 0.340f, leftFrac = 0.14f, rightFrac = 0.86f)
            4 -> MushafHighlightRect(topFrac = 0.338f, bottomFrac = 0.422f, leftFrac = 0.14f, rightFrac = 0.86f)
            5 -> MushafHighlightRect(topFrac = 0.420f, bottomFrac = 0.505f, leftFrac = 0.14f, rightFrac = 0.86f)
            else -> null
        }
    }

    // Standard 15-line Medina Mushaf pages (Pages 3..604)
    val contentTop = 0.018f
    val contentBottom = 0.968f
    val contentSpan = contentBottom - contentTop
    val singleLineHeight = contentSpan / 15f

    var totalWeight = 0f
    var targetStartWeight = -1f
    var targetEndWeight = -1f

    pageData.surahs.forEach { surahOnPage ->
        if (surahOnPage.isStartingOnThisPage) {
            totalWeight += 72f // Ornate Surah header banner (~1.5 lines)
            if (surahOnPage.surah.id != 1 && surahOnPage.surah.id != 9) {
                totalWeight += 44f // Bismillah line (~1 line)
            }
        }
        surahOnPage.ayat.forEach { ayah ->
            val w = ayah.text.length.coerceAtLeast(16).toFloat()
            if (surahOnPage.surah.id == targetSurahId && ayah.number == targetAyahNumber) {
                targetStartWeight = totalWeight
                targetEndWeight = totalWeight + w
            }
            totalWeight += w
        }
    }

    if (targetStartWeight < 0f || totalWeight <= 0f) return null
    val rawStart = contentTop + (targetStartWeight / totalWeight) * contentSpan
    val rawEnd = contentTop + (targetEndWeight / totalWeight) * contentSpan
    val adjustedEnd = maxOf(rawEnd, rawStart + singleLineHeight).coerceAtMost(contentBottom)
    val adjustedStart = (adjustedEnd - maxOf(adjustedEnd - rawStart, singleLineHeight)).coerceAtLeast(contentTop)
    return MushafHighlightRect(
        topFrac = adjustedStart,
        bottomFrac = adjustedEnd,
        leftFrac = 0.03f,
        rightFrac = 0.97f
    )
}

@Composable
private fun MushafMirrorImage(
    pageNumber: Int,
    pageData: MushafPageData,
    currentPalette: MushafThemePalette,
    fontSizeSp: Int,
    nightFilter: ColorFilter?,
    activeAudioSurahId: Int? = null,
    activeAudioAyahNumber: Int = 0,
    isAudioPlaying: Boolean = false,
    onAyahClick: (Surah, Ayah) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val localOfflineFile = remember(pageNumber) {
        OfflineStorageManager.getLocalMushafPageFile(context, pageNumber)
    }
    val urls = remember(pageNumber) { QuranData.getMushafPageImageUrls(pageNumber) }
    var localFileFailed by remember(pageNumber) { mutableStateOf(false) }
    var mirrorIndex by remember(pageNumber) { mutableIntStateOf(0) }
    var allFailed by remember(pageNumber) { mutableStateOf(false) }
    // Track actual loaded PNG intrinsic aspect ratio so ContentScale.Fit highlight maps 1:1 to image pixels
    var imageAspectRatio by remember(pageNumber) { mutableFloatStateOf(0.64f) }

    if (allFailed) {
        MushafTextLayout(
            pageData = pageData,
            pageNumber = pageNumber,
            currentPalette = currentPalette,
            fontSizeSp = fontSizeSp,
            activeAudioSurahId = activeAudioSurahId,
            activeAudioAyahNumber = activeAudioAyahNumber,
            onAyahClick = onAyahClick
        )
    } else {
        val useLocal = localOfflineFile != null && !localFileFailed
        val imageData: Any = if (useLocal) localOfflineFile!! else urls[mirrorIndex.coerceIn(0, urls.lastIndex)]
        val highlightRect = remember(pageNumber, pageData, activeAudioSurahId, activeAudioAyahNumber) {
            computeAyahHighlightRect(pageNumber, pageData, activeAudioSurahId, activeAudioAyahNumber)
        }
        val animatedTop by animateFloatAsState(
            targetValue = highlightRect?.topFrac ?: 0f,
            animationSpec = tween(durationMillis = 220),
            label = "ayah_highlight_top"
        )
        val animatedBottom by animateFloatAsState(
            targetValue = highlightRect?.bottomFrac ?: 0f,
            animationSpec = tween(durationMillis = 220),
            label = "ayah_highlight_bottom"
        )
        val animatedLeft by animateFloatAsState(
            targetValue = highlightRect?.leftFrac ?: 0.03f,
            animationSpec = tween(durationMillis = 220),
            label = "ayah_highlight_left"
        )
        val animatedRight by animateFloatAsState(
            targetValue = highlightRect?.rightFrac ?: 0.97f,
            animationSpec = tween(durationMillis = 220),
            label = "ayah_highlight_right"
        )
        val isNight = currentPalette.id == "night"

        Box(modifier = modifier) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(imageData)
                    .crossfade(!useLocal)
                    .build(),
                contentDescription = "صفحة $pageNumber من مصحف المدينة المنورة",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                colorFilter = nightFilter,
                onSuccess = { state ->
                    val d = state.result.drawable
                    if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
                        imageAspectRatio = d.intrinsicWidth.toFloat() / d.intrinsicHeight.toFloat()
                    }
                },
                onError = {
                    if (useLocal) {
                        // Corrupted local offline image: gracefully fall back to online CDN mirrors!
                        localFileFailed = true
                    } else if (mirrorIndex < urls.lastIndex) {
                        mirrorIndex += 1
                    } else {
                        allFailed = true
                    }
                },
                loading = {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                color = IslamicGoldPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "جاري فتح صفحة المصحف $pageNumber...",
                                fontFamily = AmiriFontFamily,
                                fontSize = 14.sp,
                                color = currentPalette.ayahNumberColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "مصحف المدينة المنورة برواية حفص",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                error = {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = IslamicGoldPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            )

            // Live Translucent Recited-Ayah Highlighter mapped strictly to the exact rendered ContentScale.Fit image rectangle
            if (highlightRect != null) {
                val bandFill = if (isNight) {
                    Color(0x38FDE68A)
                } else {
                    if (isAudioPlaying) Color(0x3DF59E0B) else Color(0x2815803D)
                }
                val accentColor = if (isNight) Color(0xCCFDE68A) else IslamicGreenPrimary.copy(alpha = 0.85f)
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("mushaf_image_ayah_highlight")
                ) {
                    val safeRatio = imageAspectRatio.coerceIn(0.35f, 1.5f)
                    val boxRatio = if (size.height > 0f) size.width / size.height else safeRatio
                    val imgW: Float
                    val imgH: Float
                    if (boxRatio > safeRatio) {
                        imgH = size.height
                        imgW = imgH * safeRatio
                    } else {
                        imgW = size.width
                        imgH = imgW / safeRatio
                    }
                    val imgLeft = (size.width - imgW) / 2f
                    val imgTop = (size.height - imgH) / 2f

                    val rectLeft = imgLeft + imgW * animatedLeft
                    val rectRight = imgLeft + imgW * animatedRight
                    val rectTop = imgTop + imgH * animatedTop
                    val rectBottom = imgTop + imgH * animatedBottom
                    val bandWidth = (rectRight - rectLeft).coerceAtLeast(16f)
                    val bandHeight = (rectBottom - rectTop).coerceAtLeast(20f)

                    drawRoundRect(
                        color = bandFill,
                        topLeft = Offset(rectLeft, rectTop),
                        size = Size(bandWidth, bandHeight),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                    // Subtle right-edge emerald/gold reading marker bar
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(rectLeft + bandWidth - 6f, rectTop + 3f),
                        size = Size(5f, (bandHeight - 6f).coerceAtLeast(10f)),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }

            if (localOfflineFile != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = IslamicGreenPrimary.copy(alpha = 0.82f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "محفوظ محلياً ✓",
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}


