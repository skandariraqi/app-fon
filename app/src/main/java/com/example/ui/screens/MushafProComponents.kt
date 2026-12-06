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
                                        Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(8.dp)) {
                                            Text(
                                                "ص ${juz.startPage}",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF92400E),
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
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("أدخل رقم الصفحة (1 إلى 604):", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = pageInput,
                                onValueChange = { pageInput = it.filter { ch -> ch.isDigit() } },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                placeholder = { Text("مثال: 293 (سورة الكهف)") },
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
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                            ) {
                                Text("الانتقال إلى الصفحة", fontWeight = FontWeight.Bold)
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
    onSelectTheme: (String) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إعدادات العرض والخط في المصحف", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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

                Divider()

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

                Divider()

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
 * Compact active recitation mini-bar inside the Mushaf Reader when audio is playing.
 */
@Composable
fun MushafActiveAudioBanner(
    audioState: AudioPlayerState,
    repeatMode: Int,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    onOpenReciters: () -> Unit
) {
    val activeSurah = audioState.currentSurah ?: return
    Surface(
        color = IslamicGreenPrimary,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mushaf_audio_mini_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenReciters)
            ) {
                Text(
                    text = "تلاوة سورة ${activeSurah.nameArabic} ${if (repeatMode > 1) "• تكرار ${if (repeatMode == 99) "∞" else "${repeatMode}x"}" else ""}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = audioState.currentReciter.name,
                    color = Color(0xFFD1FAE5),
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (audioState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (audioState.isPlaying) "إيقاف مؤقت" else "تشغيل",
                    tint = Color(0xFFFDE68A)
                )
            }
            IconButton(onClick = onStop, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Stop, contentDescription = "إيقاف التلاوة", tint = Color.White)
            }
        }
    }
}
