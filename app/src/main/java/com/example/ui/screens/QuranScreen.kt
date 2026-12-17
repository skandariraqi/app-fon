package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.example.data.QuranData
import com.example.data.Reciter
import com.example.data.Surah
import com.example.service.MemorizeStatus
import com.example.service.QuranAudioController
import com.example.service.UserPreferencesRepository
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.SadafErrorContainer
import com.example.ui.theme.SadafOnErrorContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranScreen(
    userPrefs: UserPreferencesRepository,
    onOpenSurah: (Int) -> Unit,
    onOpenPage: (Int) -> Unit = { page -> onOpenSurah(QuranData.getSurahForPage(page).id) },
    onOpenQiyamMushaf: () -> Unit = {},
    onOpenOfflineDownloads: () -> Unit = {},
    onOpenTadabburJournal: () -> Unit = {},
    onOpenHifzStudio: () -> Unit = {},
    onShareAsCard: (text: String, source: String) -> Unit = { _, _ -> }
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("قراءة المصحف", "سماع القرآن", "متابعة الحفظ")

    val settings by userPrefs.settings.collectAsState()
    val memoMap by userPrefs.memorizeMap.collectAsState()
    val audioController = remember { QuranAudioController.getInstance() }
    val audioState by audioController.state.collectAsState()

    var searchQuery by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top App Bar
        TopAppBar(
            title = {
                Text(
                    text = "القرآن الكريم",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            },
            actions = {
                IconButton(
                    onClick = onOpenQiyamMushaf,
                    modifier = Modifier.testTag("quran_qiyam_top_btn")
                ) {
                    Icon(
                        Icons.Filled.NightsStay,
                        contentDescription = "مصحف القيام التلقائي",
                        tint = IslamicGoldPrimary
                    )
                }
                IconButton(
                    onClick = onOpenHifzStudio,
                    modifier = Modifier.testTag("quran_hifz_studio_btn")
                ) {
                    Icon(
                        Icons.Filled.Psychology,
                        contentDescription = "استوديو التحفيظ والمراجعة الذكية",
                        tint = IslamicGreenPrimary
                    )
                }
                IconButton(
                    onClick = onOpenTadabburJournal,
                    modifier = Modifier.testTag("quran_tadabbur_btn")
                ) {
                    Icon(
                        Icons.Filled.EditNote,
                        contentDescription = "دفتر الخواطر والتدبرات",
                        tint = IslamicGoldPrimary
                    )
                }
                IconButton(
                    onClick = onOpenOfflineDownloads,
                    modifier = Modifier.testTag("quran_offline_btn")
                ) {
                    Icon(
                        Icons.Filled.CloudDownload,
                        contentDescription = "التحميل دون إنترنت",
                        tint = IslamicGreenPrimary
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )

        // Sub-tabs
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = IslamicGreenPrimary
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 14.sp
                        )
                    },
                    modifier = Modifier.testTag("quran_tab_$index")
                )
            }
        }

        when (selectedTab) {
            0 -> QuranReadingTab(
                searchQuery = searchQuery,
                onSearchChange = { searchQuery = it },
                bookmark = settings.bookmark,
                mushafBookmarks = settings.mushafBookmarks,
                readPagesCount = settings.mushafReadPages.size,
                qiyamSurahNumber = settings.qiyamSurahNumber,
                onOpenQiyamMushaf = onOpenQiyamMushaf,
                onOpenSurah = onOpenSurah,
                onOpenPage = onOpenPage,
                onShareAsCard = onShareAsCard
            )
            1 -> QuranAudioTab(
                audioController = audioController,
                audioState = audioState,
                onOpenSurah = onOpenSurah
            )
            2 -> QuranMemorizationTab(
                memoMap = memoMap,
                onStatusChange = { surahId, newStatus ->
                    userPrefs.updateMemorizationStatus(surahId, newStatus)
                },
                onOpenSurah = onOpenSurah
            )
        }
    }
}

@Composable
fun QuranReadingTab(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    bookmark: com.example.service.Bookmark?,
    mushafBookmarks: List<com.example.service.MushafBookmark> = emptyList(),
    readPagesCount: Int = 0,
    qiyamSurahNumber: Int = 1,
    onOpenQiyamMushaf: () -> Unit = {},
    onOpenSurah: (Int) -> Unit,
    onOpenPage: (Int) -> Unit = { page -> onOpenSurah(QuranData.getSurahForPage(page).id) },
    onShareAsCard: (text: String, source: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val isFullQuranLoaded by QuranData.fullQuranLoaded.collectAsState()
    LaunchedEffect(Unit) {
        QuranData.ensureFullQuranLoaded(context.applicationContext)
    }

    var indexMode by remember { mutableIntStateOf(0) } // 0 = Surahs (114), 1 = Ajzaa (30), 2 = Thematic Index
    var selectedTopicId by remember { mutableStateOf(com.example.data.QuranThematicIndexData.topics.first().id) }

    val filteredSurahs = remember(searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) {
            QuranData.surahs
        } else {
            val normQ = QuranData.normalizeArabicForSearch(q)
            QuranData.surahs.filter {
                QuranData.normalizeArabicForSearch(it.nameArabic).contains(normQ) ||
                it.nameEnglish.contains(q, ignoreCase = true) ||
                it.id.toString() == q
            }
        }
    }

    val matchingAyat = remember(searchQuery, isFullQuranLoaded) {
        val q = searchQuery.trim()
        if (q.length < 2 || q.all { it.isDigit() }) emptyList()
        else QuranData.searchAyat(q, limit = 30)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))

            // Search TextField (Surahs + full 6,236 Ayat text search)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("surah_search_input"),
                placeholder = { Text("ابحث عن سورة أو كلمة في أي آية...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "مسح")
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                singleLine = true
            )

            // Quick Entry Card for «مصحف القيام التلقائي»
            Spacer(modifier = Modifier.height(10.dp))
            val qiyamSurahName = remember(qiyamSurahNumber) {
                QuranData.surahs.find { it.id == qiyamSurahNumber }?.nameArabic ?: "الفاتحة"
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenQiyamMushaf() }
                    .testTag("quran_qiyam_entry_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF0A2A22)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(IslamicGoldPrimary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NightsStay,
                                contentDescription = null,
                                tint = IslamicGoldPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "مصحف القيام التلقائي",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp
                            )
                            Text(
                                text = "تحريك سلس بضغطة وإيقاف بضغطة • آخر موضع: سورة $qiyamSurahName",
                                color = Color(0xFFE7D3A1),
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = IslamicGoldPrimary
                    ) {
                        Text(
                            text = "ابدأ",
                            color = Color(0xFF082018),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Quick Resume & Khatmah Progress Card
            bookmark?.let { bm ->
                Spacer(modifier = Modifier.height(10.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPage(bm.pageNumber) }
                        .testTag("resume_bookmark_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = IslamicGreenLight
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(IslamicGreenPrimary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Bookmark, contentDescription = null, tint = IslamicGoldPrimary)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "متابعة القراءة: سورة ${bm.surahName}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = IslamicGreenPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "صفحة ${bm.pageNumber} من 604 • أُنجز $readPagesCount صفحة",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = IslamicGreenPrimary
                            )
                        }
                        if (readPagesCount > 0) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = (readPagesCount / 604f).coerceIn(0f, 1f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = IslamicGreenPrimary,
                                trackColor = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }

            // Colored Multi-Bookmarks Strip (Khatmah / Hifz / Tadabbur / Review)
            if (mushafBookmarks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "فواصل المصحف المحفوظة",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = IslamicGreenPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(mushafBookmarks, key = { it.id }) { bm ->
                        val chipColor = MushafProHelpers.colorForId(bm.colorId)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = chipColor.copy(alpha = 0.12f),
                            modifier = Modifier
                                .clickable { onOpenPage(bm.pageNumber) }
                                .testTag("quran_home_bookmark_${bm.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Bookmark, contentDescription = null, tint = chipColor, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(bm.label, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = chipColor)
                                    Text("${bm.surahName} • ص ${bm.pageNumber}", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            // Index Mode Toggle (Surahs 114 vs Ajzaa 30 vs Thematic Topics)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = indexMode == 0,
                    onClick = { indexMode = 0 },
                    label = { Text("السور (114)", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quran_index_surahs")
                )
                FilterChip(
                    selected = indexMode == 1,
                    onClick = { indexMode = 1 },
                    label = { Text("الأجزاء (30)", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quran_index_ajzaa")
                )
                FilterChip(
                    selected = indexMode == 2,
                    onClick = { indexMode = 2 },
                    label = { Text("المواضيع", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quran_index_topics")
                )
            }
        }

        if (matchingAyat.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "نتائج الآيات المطابقة (${matchingAyat.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = IslamicGreenPrimary
                    )
                    Text(
                        text = "اضغط لفتح الصفحة",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(
                items = matchingAyat,
                key = { "ayah_res_${it.surah.id}_${it.ayah.number}" }
            ) { res ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPage(res.pageNumber) }
                        .testTag("quran_ayah_search_result_${res.surah.id}_${res.ayah.number}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = IslamicGreenLight
                            ) {
                                Text(
                                    text = "سورة ${res.surah.nameArabic} • آية ${res.ayah.number}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IslamicGreenPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = "صفحة ${res.pageNumber}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = IslamicGoldDark
                            )
                        }
                        Text(
                            text = res.ayah.text,
                            fontFamily = AmiriFontFamily,
                            fontSize = 18.sp,
                            lineHeight = 30.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (indexMode == 0) {
            if (matchingAyat.isNotEmpty() && filteredSurahs.isNotEmpty()) {
                item {
                    Text(
                        text = "السور المطابقة (${filteredSurahs.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
            // Surah Items List
            items(filteredSurahs) { surah ->
                SurahListItem(
                    surah = surah,
                    isBookmarked = bookmark?.surahId == surah.id || mushafBookmarks.any { it.surahId == surah.id },
                    onClick = { onOpenSurah(surah.id) }
                )
            }
        } else if (indexMode == 2) {
            // Thematic Quran Index (الفهرس الموضوعي)
            val activeTopic = com.example.data.QuranThematicIndexData.topics.find { it.id == selectedTopicId }
                ?: com.example.data.QuranThematicIndexData.topics.first()
            item {
                QuranThematicTopicSelector(
                    selectedTopicId = activeTopic.id,
                    onSelectTopic = { selectedTopicId = it }
                )
            }
            item {
                QuranThematicHeaderBanner(topic = activeTopic)
            }
            items(activeTopic.verses, key = { "${activeTopic.id}_${it.surahId}_${it.ayahNumber}" }) { ref ->
                QuranThematicVerseCard(
                    ref = ref,
                    onOpenPage = onOpenPage,
                    onShareAsCard = onShareAsCard
                )
            }
        } else {
            // 30 Juz Index List
            items(MushafProHelpers.juzList) { juz ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPage(juz.startPage) }
                        .testTag("juz_list_item_${juz.number}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(IslamicGreenLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${juz.number}", fontWeight = FontWeight.ExtraBold, color = IslamicGreenPrimary, fontSize = 14.sp)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(juz.arabicName, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                                Text("بداية من سورة ${juz.startSurah}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Surface(color = IslamicGoldLight, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "صفحة ${juz.startPage}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGoldDark,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun SurahListItem(
    surah: Surah,
    isBookmarked: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("surah_item_${surah.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Number badge
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isBookmarked) IslamicGoldPrimary else MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${surah.id}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (isBookmarked) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "سورة ${surah.nameArabic}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            fontFamily = AmiriFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isBookmarked) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                Icons.Filled.Bookmark,
                                contentDescription = null,
                                tint = IslamicGoldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "${surah.revelationType} • ${surah.ayahCount} آية • جزء ${surah.juz}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                color = if (surah.revelationType == "مكية") IslamicGreenLight else IslamicGoldLight,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "صفحة ${surah.page}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (surah.revelationType == "مكية") IslamicGreenPrimary else IslamicGoldDark,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun QuranAudioTab(
    audioController: QuranAudioController,
    audioState: com.example.service.AudioPlayerState,
    onOpenSurah: (Int) -> Unit
) {
    var showRecitersDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))

            // Current Reciter Selector Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showRecitersDialog = true }
                    .testTag("select_reciter_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(IslamicGoldPrimary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = IslamicGoldPrimary)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "القارئ الحالي",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = audioState.currentReciter.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = { showRecitersDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("تغيير", fontSize = 12.sp, maxLines = 1, softWrap = false)
                    }
                }
            }

            // Active Player Bar
            var showSleepTimerDialog by remember { mutableStateOf(false) }
            audioState.currentSurah?.let { activeSurah ->
                Spacer(modifier = Modifier.height(10.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = IslamicGreenPrimary)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "جاري الاستماع الآن",
                                fontSize = 12.sp,
                                color = Color(0xFFA7F3D0)
                            )
                            Surface(
                                color = if (audioState.hasActiveSleepTimer) IslamicGoldPrimary.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .clickable { showSleepTimerDialog = true }
                                    .testTag("quran_tab_sleep_timer_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.Bedtime, contentDescription = "مؤقت النوم", tint = Color(0xFFFDE68A), modifier = Modifier.size(14.dp))
                                    Text(
                                        text = when {
                                            audioState.sleepTimerRemainingSec > 0 -> QuranAudioController.formatSleepTimer(audioState.sleepTimerRemainingSec)
                                            audioState.sleepTimerStopAfterSurah -> "نهاية السورة"
                                            else -> "مؤقت النوم"
                                        },
                                        color = Color(0xFFFDE68A),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (audioState.isAyahByAyahMode && audioState.activeAyahNumber > 0) {
                                "سورة ${activeSurah.nameArabic} • الآية ${audioState.activeAyahNumber}"
                            } else {
                                "سورة ${activeSurah.nameArabic}"
                            },
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AmiriFontFamily,
                            color = Color.White
                        )
                        Text(
                            text = if (audioState.isAyahByAyahMode && audioState.activeAyahNumber > 0) {
                                "${audioState.currentReciter.name} • تلاوة آية من المصحف"
                            } else {
                                "${audioState.currentReciter.name} (${activeSurah.revelationType})"
                            },
                            fontSize = 13.sp,
                            color = Color(0xFFD1FAE5)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Progress Slider
                        val totalMs = audioState.durationMs.coerceAtLeast(1)
                        val progressFraction = (audioState.currentPositionMs.toFloat() / totalMs).coerceIn(0f, 1f)
                        Slider(
                            value = progressFraction,
                            onValueChange = { frac ->
                                audioController.seekTo((frac * totalMs).toInt())
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = IslamicGoldPrimary,
                                activeTrackColor = IslamicGoldPrimary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                            )
                        )

                        // Timestamps
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val curSec = audioState.currentPositionMs / 1000
                            val durSec = audioState.durationMs / 1000
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", curSec / 60, curSec % 60),
                                color = Color.White,
                                fontSize = 11.sp
                            )
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", durSec / 60, durSec % 60),
                                color = Color.White,
                                fontSize = 11.sp
                            )
                        }

                        // Playback Controls
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { audioController.playPreviousSurah() }) {
                                Icon(Icons.Filled.SkipPrevious, contentDescription = "السابق", tint = Color.White, modifier = Modifier.size(26.dp))
                            }

                            IconButton(
                                onClick = { audioController.seekBackward10s() },
                                modifier = Modifier.testTag("audio_seek_back_10s")
                            ) {
                                Icon(Icons.Filled.Replay10, contentDescription = "تأخير 10 ثوانٍ", tint = Color.White, modifier = Modifier.size(24.dp))
                            }

                            FilledIconButton(
                                onClick = { audioController.togglePlayPause() },
                                modifier = Modifier.size(54.dp),
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = IslamicGoldPrimary)
                            ) {
                                if (audioState.isLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        imageVector = if (audioState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = "تشغيل/إيقاف",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = { audioController.seekForward10s() },
                                modifier = Modifier.testTag("audio_seek_forward_10s")
                            ) {
                                Icon(Icons.Filled.Forward10, contentDescription = "تقديم 10 ثوانٍ", tint = Color.White, modifier = Modifier.size(24.dp))
                            }

                            IconButton(onClick = { audioController.playNextSurah() }) {
                                Icon(Icons.Filled.SkipNext, contentDescription = "التالي", tint = Color.White, modifier = Modifier.size(28.dp))
                            }
                        }

                        if (audioState.errorMessage != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = audioState.errorMessage!!,
                                color = Color(0xFFFCA5A5),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
            if (showSleepTimerDialog) {
                QuranSleepTimerDialog(
                    audioState = audioState,
                    onSelectMinutes = { audioController.setSleepTimerMinutes(it) },
                    onSelectEndOfSurah = { audioController.setSleepTimerEndOfSurah() },
                    onCancelTimer = { audioController.cancelSleepTimer() },
                    onDismiss = { showSleepTimerDialog = false }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "قائمة سور القرآن الكريم للاستماع",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Surahs audio list
        items(QuranData.surahs) { surah ->
            val isCurrent = audioState.currentSurah?.id == surah.id
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { audioController.playSurah(surah) }
                    .testTag("audio_surah_${surah.id}"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isCurrent) IslamicGreenLight else MaterialTheme.colorScheme.surface
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledIconButton(
                            onClick = {
                                if (isCurrent && audioState.isPlaying) {
                                    audioController.togglePlayPause()
                                } else {
                                    audioController.playSurah(surah)
                                }
                            },
                            modifier = Modifier.size(36.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (isCurrent) IslamicGreenPrimary else MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Icon(
                                imageVector = if (isCurrent && audioState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = "تشغيل",
                                tint = if (isCurrent) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "سورة ${surah.nameArabic}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                fontFamily = AmiriFontFamily,
                                color = if (isCurrent) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${surah.revelationType} • ${surah.ayahCount} آية",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    TextButton(onClick = { onOpenSurah(surah.id) }) {
                        Text("قراءة", fontSize = 12.sp, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    // 80 Reciters Dialog
    if (showRecitersDialog) {
        var reciterSearchQuery by remember { mutableStateOf("") }
        val filteredReciters = remember(reciterSearchQuery) {
            if (reciterSearchQuery.isBlank()) QuranData.reciters
            else QuranData.reciters.filter { it.name.contains(reciterSearchQuery.trim()) }
        }

        AlertDialog(
            onDismissRequest = { showRecitersDialog = false },
            title = {
                Text("اختر قارئ القرآن الكريم (${QuranData.reciters.size} قارئاً)", fontWeight = FontWeight.Bold, fontSize = 17.sp)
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
                                        showRecitersDialog = false
                                    }
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRecitersDialog = false }) {
                    Text("إغلاق")
                }
            }
        )
    }
}

@Composable
fun QuranMemorizationTab(
    memoMap: Map<Int, MemorizeStatus>,
    onStatusChange: (Int, MemorizeStatus) -> Unit,
    onOpenSurah: (Int) -> Unit
) {
    var selectedFilter by remember { mutableStateOf<MemorizeStatus?>(null) }
    var showQuizDialog by remember { mutableStateOf(false) }

    val memorizedCount = remember(memoMap) {
        memoMap.count { it.value == MemorizeStatus.MEMORIZED }
    }
    val inProgressCount = remember(memoMap) {
        memoMap.count { it.value == MemorizeStatus.MEMORIZING }
    }

    val progressFraction = remember(memorizedCount) {
        (memorizedCount.toFloat() / 114f).coerceIn(0f, 1f)
    }

    val filteredSurahs = remember(selectedFilter, memoMap) {
        if (selectedFilter == null) {
            QuranData.surahs
        } else {
            QuranData.surahs.filter { memoMap[it.id] == selectedFilter }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))

            // Progress Summary Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "إنجازك في حفظ القرآن",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "حفظت $memorizedCount من 114 سورة",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = IslamicGreenPrimary
                            )
                        }

                        Surface(
                            color = IslamicGreenLight,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "${(progressFraction * 100).toInt()}%",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = IslamicGreenPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                        color = IslamicGoldPrimary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("تم الحفظ", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$memorizedCount", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = IslamicGreenPrimary)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("قيد الحفظ", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$inProgressCount", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = IslamicGoldPrimary)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("المتبقي", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${114 - memorizedCount - inProgressCount}", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { showQuizDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_memorization_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGoldPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Quiz, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("اختبر حفظك الآن (تحدي الآيات)", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Filter Chips (scrollable on narrow screens)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text("الكل", maxLines = 1, softWrap = false) }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == MemorizeStatus.MEMORIZED,
                        onClick = { selectedFilter = MemorizeStatus.MEMORIZED },
                        label = { Text("تم الحفظ", maxLines = 1, softWrap = false) }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == MemorizeStatus.MEMORIZING,
                        onClick = { selectedFilter = MemorizeStatus.MEMORIZING },
                        label = { Text("قيد الحفظ", maxLines = 1, softWrap = false) }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == MemorizeStatus.NOT_STARTED,
                        onClick = { selectedFilter = MemorizeStatus.NOT_STARTED },
                        label = { Text("لم يبدأ", maxLines = 1, softWrap = false) }
                    )
                }
            }
        }

        // Surah memorization status cards
        items(filteredSurahs) { surah ->
            val status = memoMap[surah.id] ?: MemorizeStatus.NOT_STARTED
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("memo_surah_${surah.id}"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenSurah(surah.id) }
                    ) {
                        Text(
                            text = "سورة ${surah.nameArabic}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            fontFamily = AmiriFontFamily
                        )
                        Text(
                            text = "${surah.ayahCount} آية • جزء ${surah.juz}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Cycle Status button
                    OutlinedButton(
                        onClick = {
                            val nextStatus = when (status) {
                                MemorizeStatus.NOT_STARTED -> MemorizeStatus.MEMORIZING
                                MemorizeStatus.MEMORIZING -> MemorizeStatus.MEMORIZED
                                MemorizeStatus.MEMORIZED -> MemorizeStatus.NEEDS_REVIEW
                                MemorizeStatus.NEEDS_REVIEW -> MemorizeStatus.NOT_STARTED
                            }
                            onStatusChange(surah.id, nextStatus)
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = when (status) {
                                MemorizeStatus.MEMORIZED -> IslamicGreenLight
                                MemorizeStatus.MEMORIZING -> IslamicGoldLight
                                MemorizeStatus.NEEDS_REVIEW -> SadafErrorContainer
                                else -> MaterialTheme.colorScheme.surface
                            }
                        )
                    ) {
                        Text(
                            text = status.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = when (status) {
                                MemorizeStatus.MEMORIZED -> IslamicGreenPrimary
                                MemorizeStatus.MEMORIZING -> IslamicGoldDark
                                MemorizeStatus.NEEDS_REVIEW -> SadafOnErrorContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showQuizDialog) {
        QuranQuizDialog(onDismiss = { showQuizDialog = false })
    }
}

@Composable
fun QuranQuizDialog(onDismiss: () -> Unit) {
    var currentQuestionIndex by remember { mutableIntStateOf(0) }
    var selectedAnswerIndex by remember { mutableStateOf<Int?>(null) }
    var score by remember { mutableIntStateOf(0) }
    var quizFinished by remember { mutableStateOf(false) }

    data class QuizQuestion(
        val questionText: String,
        val options: List<String>,
        val correctIndex: Int,
        val explanation: String
    )

    val questions = remember {
        listOf(
            QuizQuestion(
                questionText = "أكمل الآية الكريمة: «قُلْ هُوَ اللَّهُ أَحَدٌ * اللَّهُ ...»",
                options = listOf("الْعَظِيمُ", "الصَّمَدُ", "الْقَدِيرُ", "الْغَفُورُ"),
                correctIndex = 1,
                explanation = "سورة الإخلاص: ﴿اللَّهُ الصَّمَدُ﴾."
            ),
            QuizQuestion(
                questionText = "ما هي السورة التي تسمى «عروس القرآن»؟",
                options = listOf("سورة يس", "سورة الرحمن", "سورة الكهف", "سورة الملك"),
                correctIndex = 1,
                explanation = "سورة الرحمن لجمال نظمها وعظيم نعمها."
            ),
            QuizQuestion(
                questionText = "أكمل الآية: «إِنَّ مَعَ الْعُسْرِ ...»",
                options = listOf("فَرَجًا", "يُسْرًا", "صَبْرًا", "أَجْرًا"),
                correctIndex = 1,
                explanation = "سورة الشرح: ﴿إِنَّ مَعَ الْعُسْرِ يُسْرًا﴾."
            ),
            QuizQuestion(
                questionText = "ما هي السورة التي تمنع وتنجي من عذاب القبر؟",
                options = listOf("سورة الواقعة", "سورة الدخان", "سورة الملك (تبارك)", "سورة الفتح"),
                correctIndex = 2,
                explanation = "سورة الملك هي المانعة المنجية من عذاب القبر."
            )
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (quizFinished) "نتيجة اختبار الحفظ 🏆" else "اختبار الحفظ - سؤال ${currentQuestionIndex + 1}/${questions.size}",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = IslamicGreenPrimary
            )
        },
        text = {
            if (quizFinished) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "ما شاء الله تبارك الله!",
                        fontFamily = AmiriFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslamicGoldPrimary
                    )
                    Text(
                        text = "أحسنت! نتيجتك: $score من ${questions.size}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "استمر في مراجعة وتثبيت حفظك لكتاب الله يومياً لتكون مع السفرة الكرام البررة.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val q = questions[currentQuestionIndex]
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = q.questionText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        fontFamily = AmiriFontFamily,
                        lineHeight = 24.sp
                    )

                    q.options.forEachIndexed { optIndex, optionText ->
                        val isSelected = selectedAnswerIndex == optIndex
                        val isCorrect = optIndex == q.correctIndex
                        val showResult = selectedAnswerIndex != null

                        Button(
                            onClick = {
                                if (selectedAnswerIndex == null) {
                                    selectedAnswerIndex = optIndex
                                    if (isCorrect) score++
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when {
                                    showResult && isCorrect -> IslamicGreenPrimary
                                    showResult && isSelected && !isCorrect -> Color(0xFFDC2626)
                                    isSelected -> IslamicGoldPrimary
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                        ) {
                            Text(
                                text = optionText,
                                color = if (showResult && (isCorrect || isSelected)) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }

                    if (selectedAnswerIndex != null) {
                        Text(
                            text = q.explanation,
                            color = IslamicGreenPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (quizFinished) {
                TextButton(onClick = onDismiss) {
                    Text("تم", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = {
                        if (currentQuestionIndex < questions.size - 1) {
                            currentQuestionIndex++
                            selectedAnswerIndex = null
                        } else {
                            quizFinished = true
                        }
                    },
                    enabled = selectedAnswerIndex != null,
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Text(if (currentQuestionIndex < questions.size - 1) "السؤال التالي" else "عرض النتيجة")
                }
            }
        },
        dismissButton = {
            if (!quizFinished) {
                TextButton(onClick = onDismiss) {
                    Text("إلغاء")
                }
            }
        }
    )
}
