package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MutashabihMatch
import com.example.data.MutashabihatEngine
import com.example.data.TajweedColorizer
import com.example.service.AudioPlayerState
import com.example.service.LivePrayerCountdown
import com.example.service.UserSettings
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlin.math.roundToInt

private val WahyEmeraldBarLight = Color(0xF21B5E3A)
private val WahyEmeraldBarNight = Color(0xF20D3220)

fun toArabicDigits(number: Int): String {
    val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
    return number.toString().map { ch ->
        if (ch in '0'..'9') arabicDigits[ch - '0'] else ch
    }.joinToString("")
}

/**
 * Wahy-inspired Floating Rounded Emerald Top HUD Pill with live Next-Prayer countdown,
 * 1-tap Night/Day Mushaf switch, Bookmarks, Index, and Settings.
 */
@Composable
fun WahyFloatingTopBar(
    isNightTheme: Boolean,
    isBookmarked: Boolean,
    prayerCountdown: LivePrayerCountdown?,
    onBack: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenPageTafseer: () -> Unit,
    onToggleNightMode: () -> Unit,
    onOpenIndex: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val barColor = if (isNightTheme) WahyEmeraldBarNight else WahyEmeraldBarLight
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("wahy_floating_top_bar"),
        shape = RoundedCornerShape(22.dp),
        color = barColor,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, Color(0x55FDE68A))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("reader_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "رجوع",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }

            IconButton(
                onClick = onOpenBookmarks,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("wahy_top_bookmark_btn")
            ) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "الفواصل والعلامات",
                    tint = if (isBookmarked) Color(0xFFFDE68A) else Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }

            // Quick Page Tafseer & Ayah Picker (works directly in Medina Image Mode!)
            IconButton(
                onClick = onOpenPageTafseer,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("wahy_page_tafseer_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoStories,
                    contentDescription = "تفسير آيات الصفحة",
                    tint = Color(0xFFFDE68A),
                    modifier = Modifier.size(20.dp)
                )
            }

            // Live Next-Prayer Pill (Wahy signature touch — compact so it never clips on narrow phones)
            if (prayerCountdown != null) {
                val hoursStr = prayerCountdown.hours.toString().padStart(2, '0')
                val minsStr = prayerCountdown.minutes.toString().padStart(2, '0')
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0x45C99A3B),
                    border = BorderStroke(0.8.dp, Color(0x88FDE68A)),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp)
                        .testTag("wahy_prayer_countdown_pill")
                ) {
                    Text(
                        text = "${prayerCountdown.nextPrayerName} • -$hoursStr:$minsStr",
                        color = Color(0xFFFFFBEB),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 5.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            // One-tap Night/Day Mushaf Toggle
            IconButton(
                onClick = onToggleNightMode,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("wahy_night_toggle_btn")
            ) {
                Icon(
                    imageVector = if (isNightTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                    contentDescription = if (isNightTheme) "الوضع النهاري للمصحف" else "الوضع الليلي للمصحف",
                    tint = if (isNightTheme) Color(0xFFFDE68A) else Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onOpenIndex,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("jump_page_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.FormatListBulleted,
                    contentDescription = "فهرس السور والأجزاء",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("theme_picker_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "إعدادات العرض والتجويد",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Wahy-inspired Docked Bottom Stack (sits cleanly BELOW the Mushaf — never overlaps Quran text):
 * 1) Optional integrated single-row Audio Recitation Strip (when a recitation is active)
 * 2) Sleek 604-page Scrubber Slider capsule
 * 3) Rounded emerald 5-action dock with center ornate octagonal Mushaf/Hifz emblem & Full-Screen toggle.
 */
@Composable
fun WahyFloatingBottomBar(
    isNightTheme: Boolean,
    isImageMode: Boolean,
    scrubPageValue: Float,
    audioState: AudioPlayerState,
    isPlaying: Boolean,
    isBookmarked: Boolean,
    isCurrentPageRead: Boolean,
    activeHifzMask: HifzMaskMode,
    onScrubChange: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    onTogglePlay: () -> Unit,
    onPreviousAyah: () -> Unit,
    onNextAyah: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleViewMode: () -> Unit,
    onStopAudio: () -> Unit,
    onOpenReciters: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenQuickTools: () -> Unit,
    onEnterFullScreen: () -> Unit,
    onOpenJumpSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val barColor = if (isNightTheme) WahyEmeraldBarNight else WahyEmeraldBarLight
    val shownPage = scrubPageValue.roundToInt().coerceIn(1, 604)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Integrated Compact Audio Strip (merged inside bottom bar — never floats over Mushaf text)
        val activeSurah = audioState.currentSurah
        if (activeSurah != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = barColor,
                border = BorderStroke(0.9.dp, Color(0x66FDE68A)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mushaf_audio_mini_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Surah, Active Ayah & Reciter info (tap to switch reciter)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenReciters)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (audioState.isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = Color(0xFFFDE68A),
                                strokeWidth = 1.8.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "سورة ${activeSurah.nameArabic} • آية ${toArabicDigits(audioState.activeAyahNumber.coerceAtLeast(1))}/${toArabicDigits(activeSurah.ayahCount)}",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (audioState.isInTalqeenPause) {
                                    "وقفة تلقين • ${toArabicDigits(audioState.talqeenRemainingSec)}ث"
                                } else {
                                    audioState.currentReciter.name
                                },
                                color = Color(0xFFD1FAE5),
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // 1-Tap Switch between Medina Image Mode & Exact Word-Highlighted Uthmani Text Mode
                    Surface(
                        color = if (!isImageMode) IslamicGoldPrimary.copy(alpha = 0.32f) else Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clickable(onClick = onToggleViewMode)
                            .testTag("mushaf_audio_mode_toggle_btn")
                    ) {
                        Text(
                            text = if (isImageMode) "نصي" else "مصوّر",
                            color = Color(0xFFFDE68A),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }

                    // Compact Speed Chip
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clickable(onClick = onCycleSpeed)
                            .testTag("mushaf_audio_speed_btn")
                    ) {
                        Text(
                            text = String.format(java.util.Locale.US, "%.2gx", audioState.playbackSpeed),
                            color = Color(0xFFFDE68A),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }

                    // Previous / Next Ayah & Stop Controls
                    IconButton(
                        onClick = onPreviousAyah,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("mushaf_prev_ayah_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = "الآية السابقة",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = onNextAyah,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("mushaf_next_ayah_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = "الآية التالية",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = onStopAudio,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("mushaf_stop_audio_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "إغلاق شريط التلاوة",
                            tint = Color(0xFFFECACA),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }

        // Docked Page Scrubber Capsule (1..604)
        Surface(
            shape = RoundedCornerShape(50),
            color = barColor.copy(alpha = 0.92f),
            border = BorderStroke(0.8.dp, Color(0x55FDE68A)),
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "ص ${toArabicDigits(shownPage)}",
                    color = Color(0xFFFDE68A),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Slider(
                    value = scrubPageValue,
                    onValueChange = onScrubChange,
                    onValueChangeFinished = onScrubFinished,
                    valueRange = 1f..604f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFFFDE68A),
                        activeTrackColor = Color(0xFF86EFAC),
                        inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp)
                        .testTag("mushaf_page_scrubber")
                )
                Text(
                    text = toArabicDigits(604),
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Main 5-Action Emerald Pill Dock
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = barColor,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, Color(0x55FDE68A)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wahy_floating_bottom_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Play / Pause Recitation (synced to current page & Ayah-by-Ayah)
                IconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("surah_listen_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل التلاوة من هذه الصفحة",
                        tint = if (isPlaying) Color(0xFFFDE68A) else Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                // 2. Bookmarks / Khatmah with status dot
                Box(contentAlignment = Alignment.TopEnd) {
                    IconButton(
                        onClick = onOpenBookmarks,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mushaf_bookmarks_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bookmarks,
                            contentDescription = "الفواصل والختمة",
                            tint = Color.White,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    if (isBookmarked || isCurrentPageRead) {
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp, end = 8.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (isCurrentPageRead) Color(0xFF4ADE80) else Color(0xFFEF4444))
                        )
                    }
                }

                // 3. Center Ornate Islamic Emblem (Quick Tools: Tajweed, Hifz Mask, View Mode, Reciter)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(onClick = onOpenQuickTools)
                        .testTag("wahy_center_tools_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .rotate(45f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFFE5B94E), Color(0xFF0F5132))
                                )
                            )
                            .border(1.5.dp, Color(0xFFFDE68A), RoundedCornerShape(8.dp))
                    )
                    Icon(
                        imageVector = if (activeHifzMask != HifzMaskMode.SHOW_ALL) Icons.Filled.VisibilityOff else Icons.Filled.MenuBook,
                        contentDescription = "أدوات المصحف والحفظ والتجويد",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // 4. Full-Screen Immersive Mushaf Mode (hides top & bottom bars cleanly!)
                IconButton(
                    onClick = onEnterFullScreen,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("wahy_fullscreen_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Fullscreen,
                        contentDescription = "عرض المصحف بملء الشاشة",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }

                // 5. Quick Jump & Search
                IconButton(
                    onClick = onOpenJumpSearch,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("wahy_search_jump_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "البحث والانتقال السريع",
                        tint = Color.White,
                        modifier = Modifier.size(25.dp)
                    )
                }
            }
        }
    }
}

/**
 * Ornate Wahy-style Surah Header Banner for Text Mushaf mode.
 */
@Composable
fun WahyOrnateSurahBanner(
    surahName: String,
    revelationType: String,
    ayahCount: Int,
    palette: MushafThemePalette
) {
    val isNight = palette.id == "night"
    val borderGreen = if (isNight) Color(0xFF4ADE80) else Color(0xFF15803D)
    val ornamentTint = if (isNight) Color(0xFFFDE68A) else Color(0xFFC49A45)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        borderGreen.copy(alpha = if (isNight) 0.25f else 0.16f),
                        palette.headerBannerBg,
                        borderGreen.copy(alpha = if (isNight) 0.25f else 0.16f)
                    )
                )
            )
            .border(1.5.dp, borderGreen.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = Icons.Filled.Flare,
                contentDescription = null,
                tint = ornamentTint,
                modifier = Modifier.size(20.dp)
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "سُورَةُ $surahName",
                    fontFamily = AmiriFontFamily,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.headerBannerText
                )
                Text(
                    text = "$revelationType • ${toArabicDigits(ayahCount)} آية",
                    fontFamily = AmiriFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.headerBannerText.copy(alpha = 0.8f)
                )
            }
            Icon(
                imageVector = Icons.Filled.Flare,
                contentDescription = null,
                tint = ornamentTint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Ornate Wahy-style bottom corner Page Number cartouche.
 */
@Composable
fun WahyPageNumberOrnament(
    pageNumber: Int,
    palette: MushafThemePalette,
    modifier: Modifier = Modifier
) {
    val isNight = palette.id == "night"
    val borderColor = if (isNight) Color(0xFF4ADE80).copy(alpha = 0.6f) else Color(0xFF15803D).copy(alpha = 0.7f)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = palette.headerBannerBg.copy(alpha = 0.85f),
        border = BorderStroke(1.2.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Spa,
                contentDescription = null,
                tint = borderColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = toArabicDigits(pageNumber),
                fontFamily = AmiriFontFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = palette.headerBannerText
            )
            Icon(
                imageVector = Icons.Filled.Spa,
                contentDescription = null,
                tint = borderColor,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

/**
 * Unified Wahy + Maher Quick Tools Dialog opened from the center ornate Mushaf button:
 * View Mode, Tajweed Colors + Legend, In-Mushaf Hifz Masking, Auto-Scroll, Talqeen Pause,
 * Reciter picker, Sleep timer, Khatmah Mark-Read, and Weekly Reading Stats.
 */
@Composable
fun WahyQuickToolsDialog(
    settings: UserSettings,
    audioState: AudioPlayerState,
    currentPageNumber: Int,
    isCurrentPageRead: Boolean,
    activeHifzMask: HifzMaskMode,
    repeatCountMode: Int,
    onToggleViewMode: () -> Unit,
    onToggleTajweedColor: (Boolean) -> Unit,
    onSelectHifzMask: (HifzMaskMode) -> Unit,
    onSelectAutoScrollSpeed: (Int) -> Unit,
    onToggleTalqeenPause: (Boolean) -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleMarkPageRead: () -> Unit,
    onOpenReciters: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    val weekPages = settings.quranWeeklyPagesHistory.sumOf { it.second }
    val weekMins = settings.quranWeeklyMinutesHistory.sumOf { it.second }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = IslamicGoldPrimary)
                Text("أدوات القراءة والتحفيظ (وحي + ماهر)", fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Weekly Reading Stats Banner
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = IslamicGreenLight.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, IslamicGreenPrimary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$weekPages", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = IslamicGreenPrimary)
                                Text("صفحة هذا الأسبوع", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$weekMins د", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = IslamicGoldDark)
                                Text("دقائق التلاوة", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${settings.mushafReadPages.size}/604", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = IslamicGreenPrimary)
                                Text("تقدم الختمة", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // 1. View Mode + Mark Page Read
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = onToggleViewMode,
                            modifier = Modifier.weight(1f).testTag("toggle_mushaf_mode_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                if (settings.mushafViewMode == "mushaf_page") Icons.Filled.Description else Icons.Filled.MenuBook,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                if (settings.mushafViewMode == "mushaf_page") "المصحف النصي" else "المصحف المصور",
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }
                        Button(
                            onClick = onToggleMarkPageRead,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isCurrentPageRead) Color(0xFF15803D) else IslamicGreenPrimary
                            ),
                            modifier = Modifier.weight(1f).testTag("mushaf_mark_read_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                if (isCurrentPageRead) Icons.Filled.CheckCircle else Icons.Filled.CheckCircleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                if (isCurrentPageRead) "ص $currentPageNumber ✓" else "أتممت ص $currentPageNumber",
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                }

                // 2. Color-coded Tajweed Toggle & Mini Legend
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("مصحف التجويد الملوّن", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("تلوين الغنّة والقلقلة والمدود والتفخيم (الوضع النصي)", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = settings.mushafTajweedColorEnabled,
                                    onCheckedChange = onToggleTajweedColor,
                                    modifier = Modifier.testTag("wahy_tajweed_color_switch")
                                )
                            }
                            if (settings.mushafTajweedColorEnabled) {
                                val isDarkSurface = MaterialTheme.colorScheme.surface.red < 0.35f
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(TajweedColorizer.legendItems) { item ->
                                        val swatch = if (isDarkSurface) item.nightColor else item.lightColor
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = swatch.copy(alpha = 0.16f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(swatch)
                                                )
                                                Text(
                                                    text = item.title.substringBefore(" ("),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = swatch
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. In-Mushaf Progressive Hifz Masking (Maher) — LazyRow prevents narrow-dialog clipping
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("التسميع البصري (إخفاء الكلمات داخل المصحف):", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = IslamicGreenPrimary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            items(HifzMaskMode.entries) { mode ->
                                FilterChip(
                                    selected = activeHifzMask == mode,
                                    onClick = { onSelectHifzMask(mode) },
                                    label = { Text(mode.label, fontSize = 11.5.sp, maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                    }
                }

                // 4. Smooth Auto-Scroll / Auto-Flip Speed — works in BOTH Image & Text modes
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("التمرير / التقليب التلقائي الهادئ:", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = IslamicGreenPrimary)
                        val speeds = listOf(0 to "إيقاف", 1 to "بطيء", 2 to "متوسط", 3 to "سريع")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            items(speeds) { (spd, lbl) ->
                                FilterChip(
                                    selected = settings.mushafAutoScrollSpeed == spd,
                                    onClick = { onSelectAutoScrollSpeed(spd) },
                                    label = { Text(lbl, fontSize = 11.5.sp, maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                    }
                }

                // 5. Recitation & Talqeen Pause Controls
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = IslamicGoldLight.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("وقفة التلقين الصوتي (ماهر)", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = IslamicGoldDark)
                                    Text("فترة صمت بعد كل آية للترديد خلف القارئ", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = audioState.talqeenPauseEnabled,
                                    onCheckedChange = onToggleTalqeenPause,
                                    modifier = Modifier.testTag("wahy_talqeen_switch")
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = onCycleRepeat,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (repeatCountMode == 99) "تكرار ∞" else "تكرار ${repeatCountMode}×",
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                                OutlinedButton(
                                    onClick = onOpenReciters,
                                    modifier = Modifier.weight(1f).testTag("choose_reciter_button"),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Text("القارئ", fontSize = 11.sp, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onOpenSleepTimer,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Text("مؤقت النوم", fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
            ) {
                Text("تم")
            }
        }
    )
}

/**
 * Interactive Mutashabihat (Similar Verses) comparison panel for Ayah Details & Hifz Studio.
 */
@Composable
fun MutashabihatComparisonSection(
    matches: List<MutashabihMatch>,
    onJumpToMatch: (MutashabihMatch) -> Unit
) {
    if (matches.isEmpty()) {
        Text(
            text = "لا توجد آيات متشابهة قريبة مسجّلة لهذه الآية؛ ألفاظها مميزة في موضعها.",
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 20.sp
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "المتشابهات اللفظية (تمييز مواضع الاختلاف بالبرتقالي):",
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = IslamicGoldDark
        )
        matches.forEach { m ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onJumpToMatch(m) }
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "سورة ${m.surah.nameArabic} • آية ${m.ayah.number}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = IslamicGreenPrimary
                        )
                        Surface(shape = RoundedCornerShape(6.dp), color = IslamicGoldLight) {
                            Text(
                                text = m.similarityLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGoldDark,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = MutashabihatEngine.highlightDifferences(
                            ayahText = m.ayah.text,
                            sharedNormalizedWords = m.sharedWords,
                            baseColor = MaterialTheme.colorScheme.onSurface,
                            diffColor = Color(0xFFD97706)
                        ),
                        fontFamily = AmiriFontFamily,
                        fontSize = 15.5.sp,
                        lineHeight = 25.sp
                    )
                    Text(
                        text = m.differenceHint,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}
