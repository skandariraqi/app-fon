package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.*
import com.example.service.QuranAudioController
import com.example.service.UserPreferencesRepository
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlinx.coroutines.launch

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

    var fontSizeSp by remember { mutableIntStateOf(24) }
    var selectedAyahForDetails by remember { mutableStateOf<Pair<Surah, Ayah>?>(null) }
    var bookmarkMessage by remember { mutableStateOf<String?>(null) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showRecitersSheet by remember { mutableStateOf(false) }
    var repeatCountMode by remember { mutableIntStateOf(1) } // 1x, 3x, 5x, 999 (infinite)

    val currentPalette = remember(settings.mushafPaperTheme) {
        MushafPalettes.get(settings.mushafPaperTheme)
    }

    // Current page data based on pagerState
    val currentPageNumber = pagerState.currentPage + 1
    val currentPageData = remember(currentPageNumber) {
        QuranData.getPageData(currentPageNumber)
    }
    val currentSurah = currentPageData.surahs.firstOrNull()?.surah ?: targetSurah

    val isBookmarkedPage = settings.bookmark?.pageNumber == currentPageNumber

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
            
            🕊️ تطبيق زاد المسلم 🕊️
        """.trimIndent()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة الآية"))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "سورة ${currentSurah.nameArabic}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        Text(
                            text = "صفحة $currentPageNumber من 604 • الجزء ${currentPageData.juz}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("reader_back_button")
                    ) {
                        Icon(Icons.Filled.ArrowForward, contentDescription = "رجوع")
                    }
                },
                actions = {
                    // View Mode Toggle (Mushaf Page Image vs Ayah Text Mode)
                    IconButton(
                        onClick = {
                            val nextMode = if (settings.mushafViewMode == "mushaf_page") "mushaf_text" else "mushaf_page"
                            userPrefs.setMushafViewMode(nextMode)
                            val msg = if (nextMode == "mushaf_page") "المصحف الورقي المصور" else "وضع الآيات والتفسير"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.testTag("toggle_mushaf_mode_button")
                    ) {
                        Icon(
                            imageVector = if (settings.mushafViewMode == "mushaf_page") Icons.Filled.MenuBook else Icons.Filled.Description,
                            contentDescription = "تبديل وضع العرض",
                            tint = IslamicGoldPrimary
                        )
                    }

                    // Quick Jump to Page or Surah
                    IconButton(
                        onClick = { showJumpDialog = true },
                        modifier = Modifier.testTag("jump_page_button")
                    ) {
                        Icon(Icons.Filled.FindInPage, contentDescription = "انتقال لصفحة", tint = IslamicGoldPrimary)
                    }

                    // Theme & Paper Colors
                    IconButton(
                        onClick = { showThemeDialog = true },
                        modifier = Modifier.testTag("theme_picker_button")
                    ) {
                        Icon(Icons.Filled.Palette, contentDescription = "ألوان وخلفية المصحف", tint = IslamicGoldPrimary)
                    }

                    // Reciter selector
                    IconButton(
                        onClick = { showRecitersSheet = true },
                        modifier = Modifier.testTag("choose_reciter_button")
                    ) {
                        Icon(Icons.Filled.RecordVoiceOver, contentDescription = "اختر القارئ", tint = IslamicGreenPrimary)
                    }

                    // Audio play
                    IconButton(
                        onClick = {
                            if (audioState.currentSurah?.id == currentSurah.id && audioState.isPlaying) {
                                audioController.togglePlayPause()
                            } else {
                                audioController.playSurah(currentSurah)
                            }
                        },
                        modifier = Modifier.testTag("surah_listen_button")
                    ) {
                        Icon(
                            imageVector = if (audioState.currentSurah?.id == currentSurah.id && audioState.isPlaying) Icons.Filled.PauseCircle else Icons.Filled.PlayCircle,
                            contentDescription = "استماع",
                            tint = IslamicGreenPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            // Interactive Bottom Toolbar: Page Slider + Reciter Bar + Repeat Loop
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    // Page Progress & Jump Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (currentPageNumber > 1) {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(currentPageNumber - 2)
                                    }
                                }
                            },
                            enabled = currentPageNumber > 1
                        ) {
                            Icon(Icons.Filled.ArrowForward, contentDescription = "الصفحة السابقة", modifier = Modifier.size(20.dp))
                        }

                        Text(
                            text = "صفحة $currentPageNumber من 604",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = currentPalette.ayahNumberColor
                        )

                        // View Mode Pill (مصحف ورقي / آيات وتفسير)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (settings.mushafViewMode == "mushaf_page") IslamicGoldLight else IslamicGreenLight,
                            modifier = Modifier.clickable {
                                val nextMode = if (settings.mushafViewMode == "mushaf_page") "mushaf_text" else "mushaf_page"
                                userPrefs.setMushafViewMode(nextMode)
                                val msg = if (nextMode == "mushaf_page") "المصحف الورقي المصور" else "وضع الآيات والتفسير"
                                Toast.makeText(context, "الوضع: $msg", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (settings.mushafViewMode == "mushaf_page") Icons.Filled.MenuBook else Icons.Filled.Description,
                                    contentDescription = null,
                                    tint = if (settings.mushafViewMode == "mushaf_page") IslamicGoldDark else IslamicGreenPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = if (settings.mushafViewMode == "mushaf_page") "مصحف ورقي" else "آيات وتفسير",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (settings.mushafViewMode == "mushaf_page") IslamicGoldDark else IslamicGreenPrimary
                                )
                            }
                        }

                        // Ribbon Bookmark Button
                        TextButton(
                            onClick = {
                                userPrefs.savePageBookmark(currentPageNumber)
                                userPrefs.recordPageRead()
                                bookmarkMessage = "تم حفظ علامة المصحف عند صفحة $currentPageNumber بنجاح 🔖"
                            }
                        ) {
                            Icon(
                                imageVector = if (isBookmarkedPage) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                tint = if (isBookmarkedPage) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isBookmarkedPage) "محفوظة" else "حفظ الفاصل",
                                fontSize = 12.sp,
                                color = if (isBookmarkedPage) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Loop / Repeat Audio for Memorization (New Suggestion!)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = IslamicGreenLight,
                            modifier = Modifier.clickable {
                                repeatCountMode = when (repeatCountMode) {
                                    1 -> 3
                                    3 -> 7
                                    7 -> 99
                                    else -> 1
                                }
                                val modeLabel = if (repeatCountMode == 99) "تكرار مستمر" else "$repeatCountMode مرات"
                                Toast.makeText(context, "تم تفعيل تكرار التحفيظ: $modeLabel", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Repeat, contentDescription = null, tint = IslamicGreenPrimary, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = if (repeatCountMode == 99) "تكرار ∞" else "${repeatCountMode}x تحفيظ",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IslamicGreenPrimary
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (currentPageNumber < 604) {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(currentPageNumber)
                                    }
                                }
                            },
                            enabled = currentPageNumber < 604
                        ) {
                            Icon(Icons.Filled.ArrowBack, contentDescription = "الصفحة التالية", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(currentPalette.pageBackground)
        ) {
            if (bookmarkMessage != null) {
                Surface(
                    color = Color(0xFFDC2626).copy(alpha = 0.15f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bookmarkMessage!!,
                        color = Color(0xFFDC2626),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }

            // Real 604-Page Horizontal Flip Pager
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("mushaf_horizontal_pager")
            ) { pageIdx ->
                val pageNumber = pageIdx + 1
                val pageData = remember(pageNumber) {
                    QuranData.getPageData(pageNumber)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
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

                                BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clipToBounds()
                                        .pointerInput(pageNumber) {
                                            detectTransformGestures { _, pan, zoom, _ ->
                                                zoomScale = (zoomScale * zoom).coerceIn(1f, 3.5f)
                                                if (zoomScale > 1f) {
                                                    val maxX = (size.width * (zoomScale - 1f)) / 2f
                                                    val maxY = (size.height * (zoomScale - 1f)) / 2f
                                                    panOffset = Offset(
                                                        x = (panOffset.x + pan.x).coerceIn(-maxX, maxX),
                                                        y = (panOffset.y + pan.y).coerceIn(-maxY, maxY)
                                                    )
                                                } else {
                                                    panOffset = Offset.Zero
                                                }
                                            }
                                        }
                                        .pointerInput(pageNumber) {
                                            detectTapGestures(
                                                onDoubleTap = {
                                                    zoomScale = if (zoomScale > 1.2f) 1f else 2f
                                                    panOffset = Offset.Zero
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
                                            SubcomposeAsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data(QuranData.getMushafPageImageUrl(pageNumber))
                                                    .crossfade(true)
                                                    .build(),
                                                contentDescription = "صفحة $pageNumber من مصحف المدينة المنورة",
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                                    .testTag("mushaf_page_image_$pageNumber"),
                                                contentScale = ContentScale.Fit,
                                                colorFilter = nightFilter
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .width(2.dp)
                                                    .fillMaxHeight()
                                                    .background(currentPalette.frameColor.copy(alpha = 0.45f))
                                            )
                                            SubcomposeAsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data(QuranData.getMushafPageImageUrl(pageNumber + 1))
                                                    .crossfade(true)
                                                    .build(),
                                                contentDescription = "صفحة ${pageNumber + 1} من مصحف المدينة المنورة",
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                                    .testTag("mushaf_page_image_${pageNumber + 1}"),
                                                contentScale = ContentScale.Fit,
                                                colorFilter = nightFilter
                                            )
                                        }
                                    } else {
                                        // 📖 King Fahd Complex Official Medina Mushaf Page (Transparent High-Res Scan)
                                        SubcomposeAsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(QuranData.getMushafPageImageUrl(pageNumber))
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = "صفحة $pageNumber من مصحف المدينة المنورة",
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .graphicsLayer(
                                                    scaleX = zoomScale,
                                                    scaleY = zoomScale,
                                                    translationX = panOffset.x,
                                                    translationY = panOffset.y
                                                )
                                                .testTag("mushaf_page_image_$pageNumber"),
                                            contentScale = ContentScale.Fit,
                                            colorFilter = nightFilter,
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
                                                            modifier = Modifier.size(36.dp)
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
                                                MushafTextLayout(
                                                    pageData = pageData,
                                                    pageNumber = pageNumber,
                                                    currentPalette = currentPalette,
                                                    fontSizeSp = fontSizeSp,
                                                    onAyahClick = { s, a -> selectedAyahForDetails = s to a }
                                                )
                                            }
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
                                // 📝 Text & Tafseer Mode
                                MushafTextLayout(
                                    pageData = pageData,
                                    pageNumber = pageNumber,
                                    currentPalette = currentPalette,
                                    fontSizeSp = fontSizeSp,
                                    onAyahClick = { s, a -> selectedAyahForDetails = s to a }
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

                            // Classic Red Silk Ribbon Bookmark Hanging from top edge
                            if (settings.bookmark?.pageNumber == pageNumber) {
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = (-16).dp, y = (-10).dp)
                                        .width(26.dp)
                                        .height(48.dp),
                                    color = Color(0xFFDC2626), // Royal red silk
                                    shape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp),
                                    shadowElevation = 4.dp
                                ) {
                                    Box(contentAlignment = Alignment.BottomCenter) {
                                        Text(
                                            text = "★",
                                            color = IslamicGoldPrimary,
                                            fontSize = 14.sp,
                                            modifier = Modifier.padding(bottom = 4.dp)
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

    // Jump to Page / Surah Dialog
    if (showJumpDialog) {
        var pageInputText by remember { mutableStateOf("$currentPageNumber") }
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = {
                Text("الانتقال السريع في المصحف الشريف", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("أدخل رقم الصفحة من 1 إلى 604:", fontSize = 13.sp)

                    OutlinedTextField(
                        value = pageInputText,
                        onValueChange = { pageInputText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("مثال: 293 (سورة الكهف)") },
                        shape = RoundedCornerShape(12.dp)
                    )

                    Text("أو اختر السورة مباشرة للانتقال لبداية صفحتها:", fontSize = 13.sp, fontWeight = FontWeight.Bold)

                    LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                        items(QuranData.surahs) { s ->
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = "سورة ${s.nameArabic}",
                                        fontFamily = AmiriFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                trailingContent = {
                                    Text("صفحة ${s.page}", fontSize = 12.sp, color = IslamicGreenPrimary)
                                },
                                modifier = Modifier.clickable {
                                    coroutineScope.launch {
                                        pagerState.scrollToPage(s.page - 1)
                                    }
                                    showJumpDialog = false
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val p = pageInputText.toIntOrNull()
                        if (p != null && p in 1..604) {
                            coroutineScope.launch {
                                pagerState.scrollToPage(p - 1)
                            }
                            showJumpDialog = false
                        } else {
                            Toast.makeText(context, "الرجاء إدخال رقم صفحة بين 1 و 604", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Text("انتقال")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Palette & Theme Selector Dialog
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = {
                Text("اختر نمط خلفية المصحف والألوان", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val palettes = listOf(
                        MushafPalettes.parchment,
                        MushafPalettes.night,
                        MushafPalettes.sepia,
                        MushafPalettes.emerald
                    )

                    palettes.forEach { p ->
                        val isSelected = settings.mushafPaperTheme == p.id
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    userPrefs.setMushafPaperTheme(p.id)
                                    showThemeDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = p.pageBackground),
                            border = if (isSelected) CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(p.frameColor)) else null
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(p.frameColor)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = p.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = p.textColor
                                    )
                                }

                                if (isSelected) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = p.frameColor)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("إغلاق")
                }
            }
        )
    }

    // 80 Reciters Selection Modal Sheet
    if (showRecitersSheet) {
        var reciterSearchQuery by remember { mutableStateOf("") }
        val filteredReciters = remember(reciterSearchQuery) {
            if (reciterSearchQuery.isBlank()) QuranData.reciters
            else QuranData.reciters.filter { it.name.contains(reciterSearchQuery.trim()) }
        }

        AlertDialog(
            onDismissRequest = { showRecitersSheet = false },
            title = {
                Text("اختر قارئ القرآن الكريم (80 قارئاً)", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = reciterSearchQuery,
                        onValueChange = { reciterSearchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("ابحث عن القارئ (مثل: السديس، الكردي، الحصري)...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    LazyColumn(modifier = Modifier.heightIn(max = 350.dp)) {
                        items(filteredReciters) { reciter ->
                            val isSelected = reciter.id == audioState.currentReciter.id
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = reciter.name,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface
                                    )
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

                    // Tafseer Source Tabs
                    TabRow(
                        selectedTabIndex = selectedTafseerTab,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = IslamicGreenPrimary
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
                                        Text(text = "معاني مفردات الآية وأسباب النزول:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = IslamicGoldPrimary)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        if (tafseer.gharibWords.isNotEmpty()) {
                                            tafseer.gharibWords.forEach { (word, meaning) ->
                                                Text(text = "• $word: $meaning", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                            }
                                        } else {
                                            Text(text = "كلمات الآية واضحة المعاني بحمد الله.", fontSize = 12.sp)
                                        }
                                        if (tafseer.asbabNuzul != null) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(text = "أسباب النزول والفضائل:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = IslamicGreenPrimary)
                                            Text(text = tafseer.asbabNuzul, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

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
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedAyahForDetails = null }) {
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
    onAyahClick: (Surah, Ayah) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Page Header: Right: Surah | Center: Hizb | Left: Juz
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val surahTitle = pageData.surahs.firstOrNull()?.surah?.nameArabic ?: ""
            Text(
                text = "سُورَةُ $surahTitle",
                fontFamily = AmiriFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = currentPalette.ayahNumberColor
            )
            Text(
                text = "الحِزْبُ ${pageData.hizb}",
                fontFamily = AmiriFontFamily,
                fontSize = 11.sp,
                color = currentPalette.ayahNumberColor
            )
            Text(
                text = "الجُزْءُ ${pageData.juz}",
                fontFamily = AmiriFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = currentPalette.ayahNumberColor
            )
        }

        Divider(color = currentPalette.innerLineColor, thickness = 1.dp)
        Spacer(modifier = Modifier.height(6.dp))

        // Scrollable content for the page
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            pageData.surahs.forEach { surahOnPage ->
                val s = surahOnPage.surah

                // If Surah starts on this page: Surah Header Medallion + Bismillah
                if (surahOnPage.isStartingOnThisPage) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(currentPalette.headerBannerBg)
                                .border(2.dp, currentPalette.frameColor, RoundedCornerShape(14.dp))
                                .padding(vertical = 8.dp, horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "❖ سُورَةُ ${s.nameArabic} ❖",
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = currentPalette.headerBannerText
                                )
                                Text(
                                    text = "آيَاتُهَا ${s.ayahCount} • نَزَلَتْ بِـ${s.revelationType}",
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = currentPalette.headerBannerText.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    // Bismillah
                    if (s.id != 9) {
                        item {
                            Text(
                                text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                                fontFamily = AmiriFontFamily,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = currentPalette.textColor,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                }

                // Page Ayat
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                    ) {
                        surahOnPage.ayat.forEach { ayah ->
                            Text(
                                text = "${ayah.text} ﴿${ayah.number}﴾",
                                fontFamily = AmiriFontFamily,
                                fontSize = fontSizeSp.sp,
                                lineHeight = (fontSizeSp * 1.85).sp,
                                color = currentPalette.textColor,
                                textAlign = TextAlign.Justify,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onAyahClick(s, ayah) }
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Divider(color = currentPalette.innerLineColor, thickness = 1.dp)

        // Page Footer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "- $pageNumber -",
                fontFamily = AmiriFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = currentPalette.ayahNumberColor
            )
        }
    }
}

