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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.QuranData
import com.example.service.MushafBookmark
import com.example.service.AudioPlayerState
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

data class JuzEntry(
    val number: Int,
    val arabicName: String,
    val startPage: Int,
    val startSurah: String
)

data class BookmarkSlotPreset(
    val id: String,
    val label: String,
    val colorId: String,
    val color: Color,
    val description: String
)

object MushafProHelpers {
    val bookmarkPresets: List<BookmarkSlotPreset> = listOf(
        BookmarkSlotPreset("khatmah", "فاصل الختمة", "red", Color(0xFFDC2626), "متابعة ورد التلاوة اليومي"),
        BookmarkSlotPreset("hifz", "فاصل الحفظ", "emerald", Color(0xFF0F5132), "موضع الحفظ والتسميع الحالي"),
        BookmarkSlotPreset("tadabbur", "فاصل التدبر", "blue", Color(0xFF1D4ED8), "آيات للتأمل والعودة لتفسيرها"),
        BookmarkSlotPreset("review", "فاصل المراجعة", "gold", Color(0xFFD97706), "تثبيت المحفوظ ومراجعته")
    )

    fun colorForId(colorId: String): Color = when (colorId) {
        "red" -> Color(0xFFDC2626)
        "emerald" -> Color(0xFF0F5132)
        "blue" -> Color(0xFF1D4ED8)
        "gold" -> Color(0xFFD97706)
        else -> Color(0xFFDC2626)
    }

    /** Standard King Fahd Complex Medina Mushaf (604 pages) 30 Juz index */
    val juzList: List<JuzEntry> = listOf(
        JuzEntry(1, "الجزء الأول (آلم)", 1, "الفاتحة"),
        JuzEntry(2, "الجزء الثاني (سيقول)", 22, "البقرة"),
        JuzEntry(3, "الجزء الثالث (تلك الرسل)", 42, "البقرة"),
        JuzEntry(4, "الجزء الرابع (لن تنالوا)", 62, "آل عمران"),
        JuzEntry(5, "الجزء الخامس (والمحصنات)", 82, "النساء"),
        JuzEntry(6, "الجزء السادس (لا يحب الله)", 102, "النساء"),
        JuzEntry(7, "الجزء السابع (وإذا سمعوا)", 121, "المائدة"),
        JuzEntry(8, "الجزء الثامن (ولو أننا)", 142, "الأنعام"),
        JuzEntry(9, "الجزء التاسع (قال الملأ)", 162, "الأعراف"),
        JuzEntry(10, "الجزء العاشر (واعلموا)", 182, "الأنفال"),
        JuzEntry(11, "الجزء الحادي عشر (يعتذرون)", 201, "التوبة"),
        JuzEntry(12, "الجزء الثاني عشر (وما من دابة)", 222, "هود"),
        JuzEntry(13, "الجزء الثالث عشر (وما أبرئ)", 242, "يوسف"),
        JuzEntry(14, "الجزء الرابع عشر (ربما)", 262, "الحجر"),
        JuzEntry(15, "الجزء الخامس عشر (سبحان الذي)", 282, "الإسراء"),
        JuzEntry(16, "الجزء السادس عشر (قال ألم)", 302, "الكهف"),
        JuzEntry(17, "الجزء السابع عشر (اقترب للناس)", 322, "الأنبياء"),
        JuzEntry(18, "الجزء الثامن عشر (قد أفلح)", 342, "المؤمنون"),
        JuzEntry(19, "الجزء التاسع عشر (وقال الذين)", 362, "الفرقان"),
        JuzEntry(20, "الجزء العشرون (أمن خلق)", 382, "النمل"),
        JuzEntry(21, "الجزء الحادي والعشرون (اتل ما أوحي)", 402, "العنكبوت"),
        JuzEntry(22, "الجزء الثاني والعشرون (ومن يقنت)", 422, "الأحزاب"),
        JuzEntry(23, "الجزء الثالث والعشرون (وما لي)", 442, "يس"),
        JuzEntry(24, "الجزء الرابع والعشرون (فمن أظلم)", 462, "الزمر"),
        JuzEntry(25, "الجزء الخامس والعشرون (إليه يرد)", 482, "فصلت"),
        JuzEntry(26, "الجزء السادس والعشرون (حم)", 502, "الأحقاف"),
        JuzEntry(27, "الجزء السابع والعشرون (قال فما خطبكم)", 522, "الذاريات"),
        JuzEntry(28, "الجزء الثامن والعشرون (قد سمع الله)", 542, "المجادلة"),
        JuzEntry(29, "الجزء التاسع والعشرون (تبارك الذي)", 562, "الملك"),
        JuzEntry(30, "الجزء الثلاثون (عم يتساءلون)", 582, "النبأ")
    )
}

/**
 * Multi-Bookmark Manager Dialog for saving colored named ribbons (Khatmah, Hifz, Tadabbur, Review)
 * on the current page or jumping to any existing bookmark.
 */
@Composable
fun MushafMultiBookmarkDialog(
    currentPageNumber: Int,
    currentSurahName: String,
    existingBookmarks: List<MushafBookmark>,
    onSaveToSlot: (BookmarkSlotPreset) -> Unit,
    onJumpToPage: (Int) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("فواصل وإشارات المصحف المرجعية", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(
                    "الصفحة الحالية: $currentPageNumber • سورة $currentSurahName",
                    fontSize = 12.sp,
                    color = IslamicGreenPrimary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "اضغط لحفظ الصفحة الحالية في أي فاصل ملون، أو اضغط على رمز الانتقال للذهاب إليه:",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MushafProHelpers.bookmarkPresets.forEach { preset ->
                    val saved = existingBookmarks.find { it.id == preset.id }
                    val isHere = saved?.pageNumber == currentPageNumber
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isHere) preset.color.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(if (isHere) 1.5.dp else 1.dp, if (isHere) preset.color else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSaveToSlot(preset) }
                            .testTag("bookmark_slot_${preset.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(preset.color),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Bookmark, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(preset.label, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                Text(
                                    text = if (saved != null) "سورة ${saved.surahName} • صفحة ${saved.pageNumber}" else preset.description,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (saved != null && !isHere) {
                                IconButton(
                                    onClick = { onJumpToPage(saved.pageNumber) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Filled.OpenInNew, contentDescription = "الانتقال للفاصل", tint = preset.color, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (saved != null) {
                                IconButton(
                                    onClick = { onRemoveBookmark(saved.id) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف الفاصل", tint = Color(0xFFDC2626), modifier = Modifier.size(17.dp))
                                }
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
 * 4-Tab Specialized Mushaf Index Dialog: Surahs (114), Juz (30), Saved Bookmarks, Direct Page (1..604).
 */
@Composable
fun MushafProIndexDialog(
    currentPageNumber: Int,
    bookmarks: List<MushafBookmark>,
    readPages: Set<Int>,
    onJumpToPage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var searchSurah by remember { mutableStateOf("") }
    var pageInput by remember { mutableStateOf("$currentPageNumber") }

    val filteredSurahs = remember(searchSurah) {
        if (searchSurah.isBlank()) QuranData.surahs
        else QuranData.surahs.filter {
            it.nameArabic.contains(searchSurah.trim()) || it.id.toString() == searchSurah.trim()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("فهرس المصحف الشريف والانتقال السريع", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    "تقدم الختمة: ${readPages.size} من 604 صفحة (${(readPages.size * 100) / 604}%)",
                    fontSize = 11.5.sp,
                    color = IslamicGreenPrimary
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                ScrollableTabRow(
                    selectedTabIndex = tab,
                    edgePadding = 0.dp,
                    containerColor = Color.Transparent,
                    contentColor = IslamicGreenPrimary
                ) {
                    listOf("السور (114)", "الأجزاء (30)", "الفواصل (${bookmarks.size})", "صفحة").forEachIndexed { idx, title ->
                        Tab(
                            selected = tab == idx,
                            onClick = { tab = idx },
                            text = { Text(title, fontSize = 12.sp, fontWeight = if (tab == idx) FontWeight.Bold else FontWeight.Medium) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                when (tab) {
                    0 -> {
                        OutlinedTextField(
                            value = searchSurah,
                            onValueChange = { searchSurah = it },
                            placeholder = { Text("ابحث عن سورة...", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyColumn(modifier = Modifier.height(270.dp)) {
                            items(filteredSurahs) { s ->
                                ListItem(
                                    headlineContent = {
                                        Text("${s.id}. سورة ${s.nameArabic}", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
                                    },
                                    supportingContent = {
                                        Text("${s.revelationType} • ${s.ayahCount} آية • الجزء ${s.juz}", fontSize = 11.sp)
                                    },
                                    trailingContent = {
                                        Surface(color = IslamicGreenLight, shape = RoundedCornerShape(8.dp)) {
                                            Text(
                                                "ص ${s.page}",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = IslamicGreenPrimary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    },
                                    modifier = Modifier.clickable {
                                        onJumpToPage(s.page)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }

                    1 -> {
                        LazyColumn(modifier = Modifier.height(310.dp)) {
                            items(MushafProHelpers.juzList) { juz ->
                                ListItem(
                                    headlineContent = { Text(juz.arabicName, fontWeight = FontWeight.Bold, fontSize = 14.sp) },
                                    supportingContent = { Text("يبدأ من سورة ${juz.startSurah}", fontSize = 11.5.sp) },
                                    trailingContent = {
                                        Surface(color = IslamicGoldLight, shape = RoundedCornerShape(8.dp)) {
                                            Text(
                                                "ص ${juz.startPage}",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = IslamicGoldDark,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    },
                                    modifier = Modifier.clickable {
                                        onJumpToPage(juz.startPage)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }

                    2 -> {
                        if (bookmarks.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "لا توجد فواصل محفوظة بعد.\nاضغط على زر «الفواصل» لحفظ موضع الختمة أو الحفظ.",
                                    textAlign = TextAlign.Center,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(modifier = Modifier.height(260.dp)) {
                                items(bookmarks) { bm ->
                                    ListItem(
                                        leadingContent = {
                                            Icon(Icons.Filled.Bookmark, contentDescription = null, tint = MushafProHelpers.colorForId(bm.colorId))
                                        },
                                        headlineContent = { Text(bm.label, fontWeight = FontWeight.Bold, fontSize = 14.sp) },
                                        supportingContent = { Text("سورة ${bm.surahName} • صفحة ${bm.pageNumber}", fontSize = 11.5.sp) },
                                        modifier = Modifier.clickable {
                                            onJumpToPage(bm.pageNumber)
                                            onDismiss()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    3 -> {
                        var jumpSurahId by remember { mutableIntStateOf(QuranData.getSurahForPage(currentPageNumber).id) }
                        var jumpAyahInput by remember { mutableStateOf("1") }
                        val selectedSurahObj = remember(jumpSurahId) {
                            QuranData.surahs.find { it.id == jumpSurahId } ?: QuranData.surahs.first()
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("الانتقال برقم الصفحة (1 إلى 604):", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = pageInput,
                                    onValueChange = { pageInput = it.filter { ch -> ch.isDigit() } },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    placeholder = { Text("مثال: 293") },
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Button(
                                    onClick = {
                                        val p = pageInput.toIntOrNull()
                                        if (p != null && p in 1..604) {
                                            onJumpToPage(p)
                                            onDismiss()
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                                ) {
                                    Text("انتقال", fontWeight = FontWeight.Bold)
                                }
                            }

                            HorizontalDivider()

                            Text("أو الانتقال السريع لآية في سورة ${selectedSurahObj.nameArabic} (1 - ${selectedSurahObj.ayahCount}):", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = jumpAyahInput,
                                    onValueChange = { jumpAyahInput = it.filter { ch -> ch.isDigit() } },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    placeholder = { Text("رقم الآية") },
                                    shape = RoundedCornerShape(12.dp)
                                )
                                FilledTonalButton(
                                    onClick = {
                                        val ayahNum = jumpAyahInput.toIntOrNull()?.coerceIn(1, selectedSurahObj.ayahCount) ?: 1
                                        val approxPage = QuranData.getApproxPageForAyah(selectedSurahObj.id, ayahNum)
                                        onJumpToPage(approxPage)
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("للآية", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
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

/**
 * Display Settings Dialog: 4 Paper Themes + Font Size Slider (16–32sp) with live preview + Keep Screen On.
 */
@Composable
fun MushafDisplaySettingsDialog(
    currentThemeId: String,
    fontSizeSp: Int,
    keepScreenOn: Boolean,
    tajweedColorEnabled: Boolean = true,
    onSelectTheme: (String) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onTajweedColorChange: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إعدادات العرض والخط والتجويد", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("خلفية الورق:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = IslamicGreenPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        MushafPalettes.parchment,
                        MushafPalettes.sepia,
                        MushafPalettes.emerald,
                        MushafPalettes.night
                    ).forEach { palette ->
                        val selected = currentThemeId == palette.id
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clickable { onSelectTheme(palette.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = palette.pageBackground,
                            border = BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) IslamicGoldPrimary else palette.frameColor.copy(alpha = 0.5f))
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
                                Text(
                                    text = when (palette.id) {
                                        "parchment" -> "عاجي"
                                        "sepia" -> "سيبيا"
                                        "emerald" -> "زمردي"
                                        else -> "ليلي"
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textColor
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("حجم خط الآيات (وضع التفسير):", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("$fontSizeSp", fontWeight = FontWeight.ExtraBold, color = IslamicGreenPrimary)
                }
                Slider(
                    value = fontSizeSp.toFloat(),
                    onValueChange = { onFontSizeChange(it.toInt()) },
                    valueRange = 16f..32f,
                    colors = SliderDefaults.colors(thumbColor = IslamicGoldPrimary, activeTrackColor = IslamicGreenPrimary)
                )
                Surface(
                    color = MushafPalettes.get(currentThemeId).pageBackground,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MushafPalettes.get(currentThemeId).innerLineColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                        fontFamily = AmiriFontFamily,
                        fontSize = fontSizeSp.sp,
                        textAlign = TextAlign.Center,
                        color = MushafPalettes.get(currentThemeId).textColor,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("مصحف التجويد الملوّن", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        Text("تلوين الغنّة والمدود والقلقلة والتفخيم (الوضع النصي)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = tajweedColorEnabled,
                        onCheckedChange = onTajweedColorChange
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("إبقاء الشاشة مضيئة", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        Text("منع انطفاء الشاشة أثناء التلاوة", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = keepScreenOn,
                        onCheckedChange = onKeepScreenOnChange
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
            ) {
                Text("حفظ وإغلاق")
            }
        }
    )
}

/**
 * Enhanced active recitation mini-bar inside the Mushaf Reader with exact Ayah badge,
 * Prev/Next Ayah skipping, speed cycling, and repetition status.
 */
@Composable
fun MushafActiveAudioBanner(
    audioState: AudioPlayerState,
    repeatMode: Int,
    onTogglePlayPause: () -> Unit,
    onPreviousAyah: () -> Unit = {},
    onNextAyah: () -> Unit = {},
    onCycleSpeed: () -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
    onStop: () -> Unit,
    onOpenReciters: () -> Unit
) {
    val activeSurah = audioState.currentSurah ?: return
    val ayahFraction = if (activeSurah.ayahCount > 0 && audioState.activeAyahNumber > 0) {
        (audioState.activeAyahNumber.toFloat() / activeSurah.ayahCount.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        color = IslamicGreenPrimary,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mushaf_audio_mini_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Row 1: Compact Surah, Ayah, Reciter & Mode Badge (never squeezes or wraps vertically)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenReciters)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (audioState.isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color(0xFFFDE68A),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = Color(0xFFFDE68A),
                        modifier = Modifier.size(16.dp)
                    )
                }

                Text(
                    text = "سورة ${activeSurah.nameArabic} • آية ${toArabicDigits(audioState.activeAyahNumber.coerceAtLeast(1))}/${toArabicDigits(activeSurah.ayahCount)}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = audioState.currentReciter.name,
                    color = Color(0xFFD1FAE5),
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 110.dp)
                )

                if (audioState.isInTalqeenPause) {
                    Surface(
                        color = Color(0xFFD97706),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "ردّد • ${toArabicDigits(audioState.talqeenRemainingSec)}ث",
                            color = Color.White,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else if (audioState.isAyahByAyahMode) {
                    Surface(
                        color = IslamicGoldPrimary.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (repeatMode > 1) {
                                if (repeatMode == 99) "تكرار ∞" else "${toArabicDigits(audioState.currentAyahRepeatIteration)}/${toArabicDigits(repeatMode)}"
                            } else "آية بآية",
                            color = Color(0xFFFDE68A),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Row 2: Clean Playback Controls Strip (compact height, comfortable touch targets)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = if (audioState.hasActiveSleepTimer) IslamicGoldPrimary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clickable(onClick = onOpenSleepTimer)
                            .testTag("mushaf_sleep_timer_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bedtime,
                                contentDescription = "مؤقت النوم",
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(13.dp)
                            )
                            if (audioState.sleepTimerRemainingSec > 0) {
                                Text(
                                    text = com.example.service.QuranAudioController.formatSleepTimer(audioState.sleepTimerRemainingSec),
                                    color = Color(0xFFFDE68A),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            } else if (audioState.sleepTimerStopAfterSurah) {
                                Text(
                                    text = "نهاية السورة",
                                    color = Color(0xFFFDE68A),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clickable(onClick = onCycleSpeed)
                            .testTag("mushaf_audio_speed_btn")
                    ) {
                        Text(
                            text = "${String.format(java.util.Locale.US, "%.2gx", audioState.playbackSpeed)}",
                            color = Color(0xFFFDE68A),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onPreviousAyah,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("mushaf_prev_ayah_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = "الآية السابقة",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("mushaf_play_pause_btn")
                    ) {
                        Icon(
                            imageVector = if (audioState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (audioState.isPlaying) "إيقاف مؤقت" else "تشغيل",
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    IconButton(
                        onClick = onNextAyah,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("mushaf_next_ayah_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = "الآية التالية",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onStop,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("mushaf_stop_audio_btn")
                    ) {
                        Icon(
                            Icons.Filled.Stop,
                            contentDescription = "إيقاف التلاوة",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { ayahFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = IslamicGoldPrimary,
                trackColor = Color.White.copy(alpha = 0.2f)
            )
        }
    }
}

/**
 * Quran Audio Sleep Timer Dialog: 10/15/30/45/60 min + End of Surah + Cancel,
 * with smooth 5-second audio fade-out and lock-screen notification status.
 */
@Composable
fun QuranSleepTimerDialog(
    audioState: AudioPlayerState,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfSurah: () -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    val presets = listOf(10, 15, 30, 45, 60)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Bedtime, contentDescription = null, tint = IslamicGoldPrimary)
                Text("مؤقت النوم للتلاوة", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "تتوقف التلاوة تلقائياً بتدرّج صوتي هادئ مع استمرار التحكم من شاشة القفل.",
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (audioState.hasActiveSleepTimer) {
                    Surface(
                        color = IslamicGreenLight,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (audioState.sleepTimerStopAfterSurah) {
                                    "المؤقت نشط: التوقف عند نهاية السورة"
                                } else {
                                    "الوقت المتبقي: ${com.example.service.QuranAudioController.formatSleepTimer(audioState.sleepTimerRemainingSec)}"
                                },
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGreenPrimary
                            )
                            TextButton(
                                onClick = {
                                    onCancelTimer()
                                    onDismiss()
                                }
                            ) {
                                Text("إلغاء", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.take(3).forEach { mins ->
                            FilledTonalButton(
                                onClick = {
                                    onSelectMinutes(mins)
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sleep_timer_${mins}m"),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(vertical = 10.dp)
                            ) {
                                Text("$mins د", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.drop(3).forEach { mins ->
                            FilledTonalButton(
                                onClick = {
                                    onSelectMinutes(mins)
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sleep_timer_${mins}m"),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(vertical = 10.dp)
                            ) {
                                Text("$mins د", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                onSelectEndOfSurah()
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("sleep_timer_end_surah"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 10.dp)
                        ) {
                            Text("نهاية السورة", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                        }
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

