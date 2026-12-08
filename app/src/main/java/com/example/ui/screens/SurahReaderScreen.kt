package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.geometry.Offset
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

    // 604 pages in Medina Mushaf
    val startPage = initialPageNumber ?: targetSurah.page
    val initialPageZeroIndexed = (startPage - 1).coerceIn(0, 603)
    val pagerState = rememberPagerState(
        initialPage = initialPageZeroIndexed,
        pageCount = { 604 }
    )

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
    var isImmersiveMode by remember { mutableStateOf(false) }
    var activeHifzMask by remember { mutableStateOf(HifzMaskMode.SHOW_ALL) }
    var lastDayThemeId by remember { mutableStateOf(if (settings.mushafPaperTheme == "night") "parchment" else settings.mushafPaperTheme) }
    var repeatCountMode by remember { mutableIntStateOf(1) } // 1x, 3x, 7x, 99 (infinite)
    var isPageZoomed by remember { mutableStateOf(false) }

    // Live Next-Prayer Countdown Pill inside Wahy Top Bar
    val activeCity = remember(
        settings.selectedCityId,
        settings.useAutoLocation,
        settings.autoLocationLat,
        settings.autoLocationLon
    ) {
        userPrefs.resolveActiveCity(settings)
    }
    val prayerSchedule = remember(activeCity, settings.calculationMethodId, settings.asrMadhabId) {
        PrayerTimeCalculator.calculateTimes(
            city = activeCity,
            method = PrayerCalculationMethod.fromId(settings.calculationMethodId),
            asrMadhab = AsrMadhab.fromId(settings.asrMadhabId)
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

    // Auto-follow recited Ayah across Mushaf pages seamlessly
    LaunchedEffect(audioState.currentSurah?.id, audioState.activeAyahNumber, audioState.isPlaying) {
        val activeS = audioState.currentSurah
        if (activeS != null && audioState.isPlaying && audioState.activeAyahNumber > 0 && !isScrubbingPage) {
            val targetPage = QuranData.getApproxPageForAyah(activeS.id, audioState.activeAyahNumber)
            val targetIdx = (targetPage - 1).coerceIn(0, 603)
            if (pagerState.currentPage != targetIdx) {
                pagerState.animateScrollToPage(targetIdx)
            }
        }
    }

    val currentPageData = remember(currentPageNumber) {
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

    // Full-Screen Immersive Wahy Canvas with Tap-to-Reveal Floating Top & Bottom Emerald Pills
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(currentPalette.pageBackground)
    ) {
        // Real 604-Page Horizontal Flip Pager filling edge-to-edge cleanly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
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
                    val pageData = remember(pageNumber) {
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
                                                val nextPageData = remember(pageNumber + 1) { QuranData.getPageData(pageNumber + 1) }
                                                MushafMirrorImage(
                                                    pageNumber = pageNumber + 1,
                                                    pageData = nextPageData,
                                                    currentPalette = currentPalette,
                                                    fontSizeSp = fontSizeSp,
                                                    nightFilter = nightFilter,
                                                    onAyahClick = { s, a -> selectedAyahForDetails = s to a },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .testTag("mushaf_page_image_${pageNumber + 1}")
                                                )
                                            }
                                        } else {
                                            // 📖 King Fahd Complex Official Medina Mushaf Page with automatic CDN mirror fallback
                                            MushafMirrorImage(
                                                pageNumber = pageNumber,
                                                pageData = pageData,
                                                currentPalette = currentPalette,
                                                fontSizeSp = fontSizeSp,
                                                nightFilter = nightFilter,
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
                                        activeAudioSurahId = if (audioState.isPlaying || audioState.isBuffering || audioState.activeAyahNumber > 0) audioState.currentSurah?.id else null,
                                        activeAudioAyahNumber = if (audioState.currentSurah != null) audioState.activeAyahNumber else 0,
                                        onToggleHud = { isImmersiveMode = !isImmersiveMode },
                                        onAyahClick = { s, a -> selectedAyahForDetails = s to a },
                                        onPlayFromAyah = { s, a -> audioController.seekToAyah(s, a.number) }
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

                // Live Highlighted Active-Ayah Verse Overlay in Medina Mushaf Page Mode
                val recitedSurah = audioState.currentSurah
                val recitedAyahObj = remember(recitedSurah?.id, audioState.activeAyahNumber) {
                    if (recitedSurah != null && audioState.activeAyahNumber > 0) {
                        QuranData.getAyatForSurah(recitedSurah.id).find { it.number == audioState.activeAyahNumber }
                    } else null
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = settings.mushafViewMode == "mushaf_page" && recitedSurah != null && recitedAyahObj != null && !isScrubbingPage,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    if (recitedSurah != null && recitedAyahObj != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = currentPalette.pageBackground.copy(alpha = 0.96f),
                            shadowElevation = 8.dp,
                            border = androidx.compose.foundation.BorderStroke(1.8.dp, IslamicGoldPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedAyahForDetails = recitedSurah to recitedAyahObj }
                                .testTag("mushaf_live_ayah_overlay")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = IslamicGreenPrimary.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "♫ الآية ${recitedAyahObj.number} • سورة ${recitedSurah.nameArabic}",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGreenPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = "اضغط للتفسير",
                                        fontSize = 10.sp,
                                        color = IslamicGoldDark,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${recitedAyahObj.text} ﴿${recitedAyahObj.number}﴾",
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 17.sp,
                                    lineHeight = 27.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = currentPalette.textColor,
                                    textAlign = TextAlign.Center,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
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

            // Floating Toast / Feedback Pill
            androidx.compose.animation.AnimatedVisibility(
                visible = bookmarkMessage != null,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = if (isImmersiveMode) 10.dp else 68.dp, start = 20.dp, end = 20.dp)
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

            // Wahy Floating Top Bar + Active Audio Banner (Tap page to toggle cleanly)
            androidx.compose.animation.AnimatedVisibility(
                visible = !isImmersiveMode,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it },
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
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
                        onOpenIndex = { showJumpDialog = true },
                        onOpenSettings = { showThemeDialog = true }
                    )
                    if (audioState.currentSurah != null) {
                        val speedSteps = listOf(0.75f, 1.0f, 1.25f)
                        Box(modifier = Modifier.padding(horizontal = 10.dp)) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                shadowElevation = 6.dp
                            ) {
                                MushafActiveAudioBanner(
                                    audioState = audioState,
                                    repeatMode = repeatCountMode,
                                    onTogglePlayPause = { audioController.togglePlayPause() },
                                    onPreviousAyah = { audioController.previousAyah() },
                                    onNextAyah = { audioController.nextAyah() },
                                    onCycleSpeed = {
                                        val idx = speedSteps.indexOfFirst { kotlin.math.abs(it - audioState.playbackSpeed) < 0.05f }
                                        audioController.setPlaybackSpeed(speedSteps[(idx + 1) % speedSteps.size])
                                    },
                                    onOpenSleepTimer = { showSleepTimerDialog = true },
                                    onStop = { audioController.stop() },
                                    onOpenReciters = { showRecitersSheet = true }
                                )
                            }
                        }
                    }
                }
            }

            // Wahy Floating Bottom Stack (Scrubber Slider + 5-Action Emerald Pill Dock)
            androidx.compose.animation.AnimatedVisibility(
                visible = !isImmersiveMode,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                WahyFloatingBottomBar(
                    isNightTheme = currentPalette.id == "night",
                    scrubPageValue = scrubPageValue,
                    isPlaying = audioState.currentSurah?.id == currentSurah.id && audioState.isPlaying,
                    isBookmarked = isBookmarkedPage,
                    isCurrentPageRead = isCurrentPageRead,
                    autoScrollSpeed = settings.mushafAutoScrollSpeed,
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
                    onTogglePlay = {
                        if (audioState.currentSurah?.id == currentSurah.id && audioState.isPlaying) {
                            audioController.togglePlayPause()
                        } else {
                            audioController.playSurah(currentSurah)
                        }
                    },
                    onOpenReciters = { showRecitersSheet = true },
                    onOpenBookmarks = { showBookmarksDialog = true },
                    onOpenQuickTools = { showQuickToolsDialog = true },
                    onCycleAutoScroll = {
                        val nextSpeed = (settings.mushafAutoScrollSpeed + 1) % 4
                        if (nextSpeed > 0 && settings.mushafViewMode == "mushaf_page") {
                            userPrefs.setMushafViewMode("mushaf_text")
                        }
                        userPrefs.setMushafAutoScrollSpeed(nextSpeed)
                        bookmarkMessage = when (nextSpeed) {
                            1 -> "تم تفعيل التمرير التلقائي (بطيء) ⬇"
                            2 -> "التمرير التلقائي (متوسط) ⬇⬇"
                            3 -> "التمرير التلقائي (سريع) ⬇⬇⬇"
                            else -> "تم إيقاف التمرير التلقائي"
                        }
                    },
                    onOpenJumpSearch = { showJumpDialog = true }
                )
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
                if (spd > 0 && settings.mushafViewMode == "mushaf_page") {
                    userPrefs.setMushafViewMode("mushaf_text")
                }
                userPrefs.setMushafAutoScrollSpeed(spd)
            },
            onToggleTalqeenPause = { enabled ->
                audioController.setTalqeenPause(enabled)
                bookmarkMessage = if (enabled) "تم تفعيل وقفة التلقين للترديد خلف القارئ 🎙" else "تم إيقاف وقفة التلقين"
            },
            onCycleRepeat = {
                repeatCountMode = when (repeatCountMode) {
                    1 -> 3
                    3 -> 5
                    5 -> 7
                    7 -> 99
                    else -> 1
                }
                audioController.setAyahRepeatCount(repeatCountMode)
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
            onDismiss = { showQuickToolsDialog = false }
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

                    // Interactive Maher Word Mistake Marker Strip (tap any word to mark amber/red)
                    val ayahWords = remember(ayah.text) {
                        ayah.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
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
                                        val mutashabihat = remember(surahObj.id, ayah.number) {
                                            MutashabihatEngine.findSimilarVerses(surahObj, ayah)
                                        }
                                        MutashabihatComparisonSection(
                                            matches = mutashabihat,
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
    activeAudioSurahId: Int? = null,
    activeAudioAyahNumber: Int = 0,
    onToggleHud: () -> Unit = {},
    onAyahClick: (Surah, Ayah) -> Unit,
    onPlayFromAyah: ((Surah, Ayah) -> Unit)? = null
) {
    val listState = rememberLazyListState()
    val isNight = currentPalette.id == "night"
    var revealedAyahKeys by remember(pageNumber, hifzMaskMode) { mutableStateOf(setOf<String>()) }

    // Smooth Hands-Free Auto-Scroll when enabled (speed 1=slow, 2=medium, 3=fast)
    LaunchedEffect(autoScrollSpeed, pageNumber) {
        if (autoScrollSpeed > 0) {
            val pxPerTick = when (autoScrollSpeed) {
                1 -> 0.85f
                2 -> 1.75f
                else -> 3.0f
            }
            while (true) {
                delay(32L)
                val consumed = listState.scrollBy(pxPerTick)
                if (consumed < 0.05f) {
                    delay(400L)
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onToggleHud),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Minimal Wahy Page Header: Juz/Hizb on Start | Surah Name on End
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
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
                text = surahTitle,
                fontFamily = AmiriFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = currentPalette.ayahNumberColor
            )
        }

        HorizontalDivider(color = currentPalette.innerLineColor.copy(alpha = 0.6f), thickness = 0.8.dp)
        Spacer(modifier = Modifier.height(4.dp))

        // Scrollable item-per-Ayah content with Wahy Tajweed Colors, Hifz Masking, & Mint Active Highlight
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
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
                            isActiveAyah && isNight -> Color(0x36FDE68A)
                            isActiveAyah -> Color(0x2815803D) // Wahy soft mint/sage highlight!
                            isMasked -> currentPalette.headerBannerBg.copy(alpha = 0.45f)
                            else -> Color.Transparent
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = softHighlightBg,
                            border = if (isActiveAyah) BorderStroke(1.dp, if (isNight) Color(0x88FDE68A) else Color(0x6615803D)) else null,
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

        // Wahy Ornate Corner Page Number Footer
        Box(
            modifier = Modifier
                .fillMaxWidth()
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

@Composable
private fun MushafMirrorImage(
    pageNumber: Int,
    pageData: MushafPageData,
    currentPalette: MushafThemePalette,
    fontSizeSp: Int,
    nightFilter: ColorFilter?,
    onAyahClick: (Surah, Ayah) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val localOfflineFile = remember(pageNumber) {
        OfflineStorageManager.getLocalMushafPageFile(context, pageNumber)
    }
    val urls = remember(pageNumber) { QuranData.getMushafPageImageUrls(pageNumber) }
    var mirrorIndex by remember(pageNumber) { mutableIntStateOf(0) }
    var allFailed by remember(pageNumber) { mutableStateOf(false) }

    if (allFailed) {
        MushafTextLayout(
            pageData = pageData,
            pageNumber = pageNumber,
            currentPalette = currentPalette,
            fontSizeSp = fontSizeSp,
            onAyahClick = onAyahClick
        )
    } else {
        val imageData: Any = localOfflineFile ?: urls[mirrorIndex.coerceIn(0, urls.lastIndex)]
        Box(modifier = modifier) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(imageData)
                    .crossfade(localOfflineFile == null)
                    .build(),
                contentDescription = "صفحة $pageNumber من مصحف المدينة المنورة",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                colorFilter = nightFilter,
                onError = {
                    if (localOfflineFile == null && mirrorIndex < urls.lastIndex) {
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


