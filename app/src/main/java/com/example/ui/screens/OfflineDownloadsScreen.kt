package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.QuranData
import com.example.service.OfflineStorageManager
import com.example.service.QuranAudioController
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlinx.coroutines.launch

private enum class OfflineFilter { ALL, NOT_DOWNLOADED, DOWNLOADED }

private val POPULAR_SURAH_IDS = setOf(1, 2, 18, 36, 55, 56, 67)
private val JUZ_AMMA_SURAH_IDS = (78..114).toSet()
private val SHORT_SURAH_IDS = (93..114).toSet()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun OfflineDownloadsScreen(
    onOpenPage: (Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stats by OfflineStorageManager.stats.collectAsState()
    val progress by OfflineStorageManager.progress.collectAsState()
    val audioController = remember { QuranAudioController.getInstance() }
    val audioState by audioController.state.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Mushaf Pages, 1 = Audio Surahs
    var selectedReciter by remember { mutableStateOf(audioState.currentReciter) }
    var surahSearch by remember { mutableStateOf("") }
    var mushafFilter by remember { mutableStateOf(OfflineFilter.ALL) }
    var audioFilter by remember { mutableStateOf(OfflineFilter.ALL) }

    // Selection states for selective batch download/delete
    var isMushafSelectionMode by remember { mutableStateOf(false) }
    var selectedJuzNumbers by remember { mutableStateOf(setOf<Int>()) }

    var isAudioSelectionMode by remember { mutableStateOf(false) }
    var selectedSurahIds by remember { mutableStateOf(setOf<Int>()) }

    // Modals & confirmation dialogs
    var showReciterSheet by remember { mutableStateOf(false) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var showDownloadAllAudioDialog by remember { mutableStateOf(false) }
    var showDownloadAllMushafDialog by remember { mutableStateOf(false) }

    // Intercept system back to clear selection mode cleanly before closing screen
    BackHandler(enabled = (selectedTab == 0 && isMushafSelectionMode) || (selectedTab == 1 && isAudioSelectionMode)) {
        if (selectedTab == 0) {
            isMushafSelectionMode = false
            selectedJuzNumbers = emptySet()
        } else {
            isAudioSelectionMode = false
            selectedSurahIds = emptySet()
        }
    }

    LaunchedEffect(Unit) {
        OfflineStorageManager.refreshStats(context)
    }

    val juzRanges = remember {
        MushafProHelpers.juzList.mapIndexed { idx, juz ->
            val nextStart = MushafProHelpers.juzList.getOrNull(idx + 1)?.startPage ?: 605
            Triple(juz, juz.startPage, (nextStart - 1).coerceAtMost(604))
        }
    }

    val downloadedCountsByReciter = remember(stats.downloadedAudioKeys) {
        val map = mutableMapOf<String, Int>()
        stats.downloadedAudioKeys.forEach { key ->
            val reciterId = key.substringBeforeLast("_")
            map[reciterId] = (map[reciterId] ?: 0) + 1
        }
        map
    }

    val currentReciterDownloadedIds = remember(stats.downloadedAudioKeys, selectedReciter.id) {
        QuranData.surahs
            .filter { OfflineStorageManager.audioKey(selectedReciter.id, it.id) in stats.downloadedAudioKeys }
            .map { it.id }
            .toSet()
    }

    val filteredJuzRanges = remember(juzRanges, stats.downloadedPageNumbers, mushafFilter) {
        juzRanges.filter { (_, startPage, endPage) ->
            val total = (endPage - startPage + 1).coerceAtLeast(1)
            val downloaded = (startPage..endPage).count { it in stats.downloadedPageNumbers }
            val isComplete = downloaded >= total
            when (mushafFilter) {
                OfflineFilter.ALL -> true
                OfflineFilter.DOWNLOADED -> isComplete
                OfflineFilter.NOT_DOWNLOADED -> !isComplete
            }
        }
    }

    val filteredSurahs = remember(surahSearch, audioFilter, currentReciterDownloadedIds) {
        val query = surahSearch.trim()
        QuranData.surahs.filter { surah ->
            val matchesQuery = query.isBlank() ||
                surah.nameArabic.contains(query) ||
                surah.id.toString() == query
            val isDownloaded = surah.id in currentReciterDownloadedIds
            val matchesFilter = when (audioFilter) {
                OfflineFilter.ALL -> true
                OfflineFilter.DOWNLOADED -> isDownloaded
                OfflineFilter.NOT_DOWNLOADED -> !isDownloaded
            }
            matchesQuery && matchesFilter
        }
    }

    // Selected batch metadata
    val selectedJuzPages = remember(selectedJuzNumbers, juzRanges) {
        juzRanges
            .filter { it.first.number in selectedJuzNumbers }
            .flatMap { (_, s, e) -> (s..e).toList() }
            .distinct()
    }
    val selectedJuzMissingPagesCount = remember(selectedJuzPages, stats.downloadedPageNumbers) {
        selectedJuzPages.count { it !in stats.downloadedPageNumbers }
    }
    val selectedJuzDownloadedPagesCount = selectedJuzPages.size - selectedJuzMissingPagesCount

    val selectedSurahsMissing = remember(selectedSurahIds, currentReciterDownloadedIds) {
        QuranData.surahs.filter { it.id in selectedSurahIds && it.id !in currentReciterDownloadedIds }
    }
    val selectedSurahsDownloaded = remember(selectedSurahIds, currentReciterDownloadedIds) {
        selectedSurahIds.filter { it in currentReciterDownloadedIds }
    }

    val showBatchBar = (selectedTab == 0 && selectedJuzNumbers.isNotEmpty()) ||
        (selectedTab == 1 && selectedSurahIds.isNotEmpty())

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "إدارة التحميل دون إنترنت",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${stats.downloadedPageNumbers.size} صفحة • ${stats.downloadedAudioKeys.size} تلاوة • ${OfflineStorageManager.formatBytesArabic(stats.totalBytes)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (selectedTab == 0 && isMushafSelectionMode) {
                                isMushafSelectionMode = false
                                selectedJuzNumbers = emptySet()
                            } else if (selectedTab == 1 && isAudioSelectionMode) {
                                isAudioSelectionMode = false
                                selectedSurahIds = emptySet()
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.testTag("offline_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    if (stats.totalBytes > 0L) {
                        IconButton(
                            onClick = { showClearAllDialog = true },
                            modifier = Modifier.testTag("offline_clear_all_btn")
                        ) {
                            Icon(
                                Icons.Filled.DeleteSweep,
                                contentDescription = "حذف جميع التنزيلات",
                                tint = Color(0xFFDC2626)
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Compact Tab Switcher — only fixed element so 100% of remaining height scrolls freely!
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = IslamicGreenPrimary
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Text(
                                "صفحات المصحف (${stats.downloadedPageNumbers.size}/604)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("offline_tab_mushaf")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text(
                                "تلاوات السور (${currentReciterDownloadedIds.size}/114)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("offline_tab_audio")
                    )
                }

                // Active Download Progress / Error Banner (auto-hides when idle)
                OfflineDownloadProgressBanner(
                    progress = progress,
                    onCancel = { OfflineStorageManager.cancelOngoingDownload() },
                    onDismissError = { OfflineStorageManager.dismissError() }
                )

                // Spacious Fully-Scrollable Content Area
                if (selectedTab == 0) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = if (showBatchBar) 104.dp else 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Scrollable Storage Overview Card (scrolls out of view naturally!)
                        item(key = "mushaf_overview") {
                            OfflineStorageOverviewCard(stats = stats)
                        }

                        // Primary Batch Controls & Selection Mode Toggle
                        item(key = "mushaf_controls") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { showDownloadAllMushafDialog = true },
                                        enabled = !progress.isDownloading && stats.downloadedPageNumbers.size < 604,
                                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("offline_dl_full_mushaf_btn")
                                    ) {
                                        Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (stats.downloadedPageNumbers.size >= 604) "المصحف مكتمل ✓" else "تحميل الكل (604 ص)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            isMushafSelectionMode = !isMushafSelectionMode
                                            if (!isMushafSelectionMode) selectedJuzNumbers = emptySet()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = if (isMushafSelectionMode) IslamicGreenPrimary.copy(alpha = 0.16f)
                                            else MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = if (isMushafSelectionMode) IslamicGreenPrimary
                                            else MaterialTheme.colorScheme.onSecondaryContainer
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier.testTag("offline_mushaf_select_mode_btn")
                                    ) {
                                        Icon(
                                            if (isMushafSelectionMode) Icons.Filled.DoneAll else Icons.Filled.Checklist,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (isMushafSelectionMode) "إنهاء التحديد" else "تحديد أجزاء",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                // Quick Presets & Selection Helpers
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isMushafSelectionMode) {
                                        item {
                                            AssistChip(
                                                onClick = { selectedJuzNumbers = juzRanges.map { it.first.number }.toSet() },
                                                label = { Text("تحديد الكل (30)", fontSize = 11.5.sp) },
                                                leadingIcon = { Icon(Icons.Filled.SelectAll, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                                modifier = Modifier.testTag("offline_mushaf_select_all_chip")
                                            )
                                        }
                                        item {
                                            AssistChip(
                                                onClick = {
                                                    selectedJuzNumbers = juzRanges.filter { (_, s, e) ->
                                                        (s..e).any { it !in stats.downloadedPageNumbers }
                                                    }.map { it.first.number }.toSet()
                                                },
                                                label = { Text("تحديد غير المحمّل", fontSize = 11.5.sp) },
                                                leadingIcon = { Icon(Icons.Filled.DownloadForOffline, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                            )
                                        }
                                        item {
                                            AssistChip(
                                                onClick = { selectedJuzNumbers = emptySet() },
                                                label = { Text("مسح التحديد", fontSize = 11.5.sp) }
                                            )
                                        }
                                    } else {
                                        item {
                                            AssistChip(
                                                onClick = {
                                                    isMushafSelectionMode = true
                                                    selectedJuzNumbers = setOf(28, 29, 30)
                                                },
                                                label = { Text("آخر 3 أجزاء (28-30)", fontSize = 11.5.sp) },
                                                leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                                modifier = Modifier.testTag("offline_dl_juz30_btn")
                                            )
                                        }
                                    }

                                    item {
                                        FilterChip(
                                            selected = mushafFilter == OfflineFilter.ALL,
                                            onClick = { mushafFilter = OfflineFilter.ALL },
                                            label = { Text("الكل (30)", fontSize = 11.5.sp) }
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = mushafFilter == OfflineFilter.NOT_DOWNLOADED,
                                            onClick = { mushafFilter = OfflineFilter.NOT_DOWNLOADED },
                                            label = { Text("غير محمّل", fontSize = 11.5.sp) }
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = mushafFilter == OfflineFilter.DOWNLOADED,
                                            onClick = { mushafFilter = OfflineFilter.DOWNLOADED },
                                            label = { Text("محمّل", fontSize = 11.5.sp) }
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredJuzRanges.isEmpty()) {
                            item(key = "mushaf_empty") {
                                EmptyOfflineStateCard(
                                    message = if (mushafFilter == OfflineFilter.DOWNLOADED) "لا توجد أجزاء مكتملة التحميل بعد"
                                    else "ما شاء الله! جميع أجزاء المصحف محمّلة بالكامل"
                                )
                            }
                        }

                        items(filteredJuzRanges, key = { it.first.number }) { (juz, startPage, endPage) ->
                            val totalInJuz = (endPage - startPage + 1).coerceAtLeast(1)
                            val downloadedInJuz = (startPage..endPage).count { it in stats.downloadedPageNumbers }
                            val isComplete = downloadedInJuz >= totalInJuz
                            val isChecked = juz.number in selectedJuzNumbers

                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = when {
                                        isChecked -> IslamicGreenPrimary.copy(alpha = 0.12f)
                                        isComplete -> IslamicGreenLight.copy(alpha = 0.42f)
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                ),
                                border = BorderStroke(
                                    width = if (isChecked) 1.5.dp else 1.dp,
                                    color = when {
                                        isChecked -> IslamicGreenPrimary
                                        isComplete -> IslamicGreenPrimary.copy(alpha = 0.35f)
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                if (isMushafSelectionMode) {
                                                    selectedJuzNumbers = if (isChecked) selectedJuzNumbers - juz.number
                                                    else selectedJuzNumbers + juz.number
                                                } else {
                                                    onOpenPage(startPage)
                                                }
                                            },
                                            onLongClick = {
                                                isMushafSelectionMode = true
                                                selectedJuzNumbers = selectedJuzNumbers + juz.number
                                            }
                                        )
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isMushafSelectionMode) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                selectedJuzNumbers = if (checked) selectedJuzNumbers + juz.number
                                                else selectedJuzNumbers - juz.number
                                            },
                                            colors = CheckboxDefaults.colors(checkedColor = IslamicGreenPrimary),
                                            modifier = Modifier.testTag("offline_juz_checkbox_${juz.number}")
                                        )
                                    } else {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isComplete) IslamicGreenPrimary else IslamicGoldLight,
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "${juz.number}",
                                                    color = if (isComplete) Color.White else IslamicGoldDark,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.5.sp
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = juz.arabicName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "ص $startPage - $endPage • المحفوظ $downloadedInJuz/$totalInJuz",
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (downloadedInJuz in 1 until totalInJuz) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            LinearProgressIndicator(
                                                progress = { downloadedInJuz.toFloat() / totalInJuz.toFloat() },
                                                modifier = Modifier
                                                    .fillMaxWidth(0.75f)
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(2.dp)),
                                                color = IslamicGreenPrimary
                                            )
                                        }
                                    }

                                    if (!isMushafSelectionMode) {
                                        if (downloadedInJuz > 0) {
                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        OfflineStorageManager.deleteMushafPageRange(context, startPage, endPage)
                                                        Toast.makeText(context, "تم حذف صفحات الجزء ${juz.number}", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                enabled = !progress.isDownloading
                                            ) {
                                                Icon(
                                                    Icons.Filled.DeleteOutline,
                                                    contentDescription = "حذف الجزء",
                                                    tint = Color(0xFFDC2626),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }

                                        if (isComplete) {
                                            Icon(
                                                Icons.Filled.CheckCircle,
                                                contentDescription = "محمّل بالكامل",
                                                tint = IslamicGreenPrimary,
                                                modifier = Modifier.padding(horizontal = 8.dp)
                                            )
                                        } else {
                                            FilledTonalButton(
                                                onClick = {
                                                    scope.launch {
                                                        OfflineStorageManager.downloadMushafPageRange(
                                                            context,
                                                            "تحميل ${juz.arabicName}",
                                                            startPage,
                                                            endPage
                                                        )
                                                    }
                                                },
                                                enabled = !progress.isDownloading,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier.testTag("offline_dl_juz_${juz.number}")
                                            ) {
                                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("تحميل", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Tab 1: Audio Surahs — Everything scrolls cleanly for maximum browsing space!
                    val remainingForReciter = 114 - currentReciterDownloadedIds.size

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = if (showBatchBar) 104.dp else 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Scrollable Storage Overview Card
                        item(key = "audio_overview") {
                            OfflineStorageOverviewCard(stats = stats)
                        }

                        // Compact Reciter Picker Card (opens full searchable bottom sheet with ALL reciters)
                        item(key = "audio_reciter_selector") {
                            Surface(
                                onClick = { showReciterSheet = true },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, IslamicGreenPrimary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("offline_reciter_picker_btn")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = IslamicGreenPrimary.copy(alpha = 0.14f),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Filled.RecordVoiceOver,
                                                contentDescription = null,
                                                tint = IslamicGreenPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "القارئ: ${selectedReciter.name}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "محفوظ ${currentReciterDownloadedIds.size} من 114 سورة • اضغط لتغيير القارئ",
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        Icons.Filled.KeyboardArrowDown,
                                        contentDescription = "تغيير القارئ",
                                        tint = IslamicGreenPrimary
                                    )
                                }
                            }
                        }

                        // Download All + Multi-Select Controls + Quick Presets + Search & Filter
                        item(key = "audio_controls") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { showDownloadAllAudioDialog = true },
                                        enabled = !progress.isDownloading && remainingForReciter > 0,
                                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("offline_dl_all_audio_btn")
                                    ) {
                                        Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (remainingForReciter == 0) "جميع السور محمّلة ✓" else "تحميل الكل ($remainingForReciter سورة)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            isAudioSelectionMode = !isAudioSelectionMode
                                            if (!isAudioSelectionMode) selectedSurahIds = emptySet()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = if (isAudioSelectionMode) IslamicGreenPrimary.copy(alpha = 0.16f)
                                            else MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = if (isAudioSelectionMode) IslamicGreenPrimary
                                            else MaterialTheme.colorScheme.onSecondaryContainer
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier.testTag("offline_audio_select_mode_btn")
                                    ) {
                                        Icon(
                                            if (isAudioSelectionMode) Icons.Filled.DoneAll else Icons.Filled.Checklist,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (isAudioSelectionMode) "إنهاء التحديد" else "تحديد سور",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                // Quick Selection Presets & Selection Helpers
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isAudioSelectionMode) {
                                        item {
                                            AssistChip(
                                                onClick = { selectedSurahIds = filteredSurahs.map { it.id }.toSet() },
                                                label = { Text("تحديد الكل (${filteredSurahs.size})", fontSize = 11.5.sp) },
                                                leadingIcon = { Icon(Icons.Filled.SelectAll, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                                modifier = Modifier.testTag("offline_audio_select_all_chip")
                                            )
                                        }
                                        item {
                                            AssistChip(
                                                onClick = {
                                                    selectedSurahIds = filteredSurahs
                                                        .filter { it.id !in currentReciterDownloadedIds }
                                                        .map { it.id }
                                                        .toSet()
                                                },
                                                label = { Text("تحديد غير المحمّلة", fontSize = 11.5.sp) },
                                                leadingIcon = { Icon(Icons.Filled.DownloadForOffline, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                            )
                                        }
                                        item {
                                            AssistChip(
                                                onClick = { selectedSurahIds = emptySet() },
                                                label = { Text("مسح التحديد", fontSize = 11.5.sp) }
                                            )
                                        }
                                    }
                                    item {
                                        AssistChip(
                                            onClick = {
                                                isAudioSelectionMode = true
                                                selectedSurahIds = POPULAR_SURAH_IDS
                                            },
                                            label = { Text("سور مختارة (7)", fontSize = 11.5.sp) },
                                            leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                            modifier = Modifier.testTag("offline_audio_preset_popular")
                                        )
                                    }
                                    item {
                                        AssistChip(
                                            onClick = {
                                                isAudioSelectionMode = true
                                                selectedSurahIds = JUZ_AMMA_SURAH_IDS
                                            },
                                            label = { Text("جزء عمّ (37)", fontSize = 11.5.sp) },
                                            modifier = Modifier.testTag("offline_audio_preset_juz_amma")
                                        )
                                    }
                                    item {
                                        AssistChip(
                                            onClick = {
                                                isAudioSelectionMode = true
                                                selectedSurahIds = SHORT_SURAH_IDS
                                            },
                                            label = { Text("قصار السور (22)", fontSize = 11.5.sp) }
                                        )
                                    }
                                }

                                // Compact Search + Filter Chips
                                OutlinedTextField(
                                    value = surahSearch,
                                    onValueChange = { surahSearch = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("offline_surah_search"),
                                    placeholder = { Text("ابحث عن سورة (مثل: الكهف، يس، الملك، أو الرقم)...", fontSize = 12.sp) },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                    trailingIcon = {
                                        if (surahSearch.isNotEmpty()) {
                                            IconButton(onClick = { surahSearch = "" }) {
                                                Icon(Icons.Filled.Close, contentDescription = "مسح البحث", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp)
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = audioFilter == OfflineFilter.ALL,
                                        onClick = { audioFilter = OfflineFilter.ALL },
                                        label = { Text("الكل (114)", fontSize = 11.5.sp) }
                                    )
                                    FilterChip(
                                        selected = audioFilter == OfflineFilter.NOT_DOWNLOADED,
                                        onClick = { audioFilter = OfflineFilter.NOT_DOWNLOADED },
                                        label = { Text("غير محمّلة ($remainingForReciter)", fontSize = 11.5.sp) }
                                    )
                                    FilterChip(
                                        selected = audioFilter == OfflineFilter.DOWNLOADED,
                                        onClick = { audioFilter = OfflineFilter.DOWNLOADED },
                                        label = { Text("محمّلة (${currentReciterDownloadedIds.size})", fontSize = 11.5.sp) }
                                    )
                                }
                            }
                        }

                        if (filteredSurahs.isEmpty()) {
                            item(key = "audio_empty") {
                                EmptyOfflineStateCard(
                                    message = when {
                                        surahSearch.isNotBlank() -> "لا توجد سورة مطابقة للبحث \"$surahSearch\""
                                        audioFilter == OfflineFilter.DOWNLOADED -> "لم تُحمّل أي تلاوة لهذا القارئ بعد"
                                        else -> "جميع سور هذا القارئ محمّلة بالكامل ✓"
                                    }
                                )
                            }
                        }

                        items(filteredSurahs, key = { "${selectedReciter.id}_${it.id}" }) { surah ->
                            val isDownloaded = surah.id in currentReciterDownloadedIds
                            val isChecked = surah.id in selectedSurahIds

                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = when {
                                        isChecked -> IslamicGreenPrimary.copy(alpha = 0.12f)
                                        isDownloaded -> IslamicGreenLight.copy(alpha = 0.42f)
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                ),
                                border = BorderStroke(
                                    width = if (isChecked) 1.5.dp else 1.dp,
                                    color = when {
                                        isChecked -> IslamicGreenPrimary
                                        isDownloaded -> IslamicGreenPrimary.copy(alpha = 0.35f)
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                if (isAudioSelectionMode) {
                                                    selectedSurahIds = if (isChecked) selectedSurahIds - surah.id
                                                    else selectedSurahIds + surah.id
                                                } else if (isDownloaded) {
                                                    audioController.playSurah(surah, selectedReciter, context)
                                                    Toast.makeText(context, "تشغيل محلي لسورة ${surah.nameArabic}", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            onLongClick = {
                                                isAudioSelectionMode = true
                                                selectedSurahIds = selectedSurahIds + surah.id
                                            }
                                        )
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isAudioSelectionMode) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                selectedSurahIds = if (checked) selectedSurahIds + surah.id
                                                else selectedSurahIds - surah.id
                                            },
                                            colors = CheckboxDefaults.colors(checkedColor = IslamicGreenPrimary),
                                            modifier = Modifier.testTag("offline_surah_checkbox_${surah.id}")
                                        )
                                    } else {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isDownloaded) IslamicGreenPrimary else MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "${surah.id}",
                                                    color = if (isDownloaded) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "سورة ${surah.nameArabic}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "${surah.revelationType} • ${surah.ayahCount} آية" +
                                                if (isDownloaded) " • جاهزة دون إنترنت ✓" else "",
                                            fontSize = 11.5.sp,
                                            color = if (isDownloaded) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (!isAudioSelectionMode) {
                                        if (isDownloaded) {
                                            IconButton(
                                                onClick = {
                                                    audioController.playSurah(surah, selectedReciter, context)
                                                    Toast.makeText(context, "تشغيل محلي لسورة ${surah.nameArabic}", Toast.LENGTH_SHORT).show()
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Filled.PlayCircle,
                                                    contentDescription = "تشغيل دون إنترنت",
                                                    tint = IslamicGreenPrimary,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        OfflineStorageManager.deleteSurahAudio(context, selectedReciter.id, surah.id)
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Filled.DeleteOutline,
                                                    contentDescription = "حذف التلاوة",
                                                    tint = Color(0xFFDC2626),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        } else {
                                            FilledTonalButton(
                                                onClick = {
                                                    scope.launch {
                                                        val ok = OfflineStorageManager.downloadSurahAudio(context, selectedReciter, surah)
                                                        if (ok) {
                                                            Toast.makeText(context, "تم حفظ سورة ${surah.nameArabic} للاستماع دون إنترنت", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                },
                                                enabled = !progress.isDownloading,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("تحميل", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating Bottom Batch Action Bar for Selective Download / Delete
            if (selectedTab == 0) {
                OfflineBatchActionBar(
                    visible = selectedJuzNumbers.isNotEmpty(),
                    title = "تم تحديد ${selectedJuzNumbers.size} أجزاء (${selectedJuzPages.size} صفحة)",
                    subtitle = if (selectedJuzMissingPagesCount > 0) "متبقي للتحميل: $selectedJuzMissingPagesCount صفحة" else "جميع الصفحات المحددة محمّلة",
                    downloadLabel = "تحميل المحدد",
                    canDownload = selectedJuzMissingPagesCount > 0,
                    canDelete = selectedJuzDownloadedPagesCount > 0,
                    isBusy = progress.isDownloading,
                    onDownloadSelected = {
                        val pagesToDownload = selectedJuzPages.filter { it !in stats.downloadedPageNumbers }
                        val count = selectedJuzNumbers.size
                        isMushafSelectionMode = false
                        selectedJuzNumbers = emptySet()
                        scope.launch {
                            OfflineStorageManager.downloadMushafPages(
                                context = context,
                                label = "تحميل $count أجزاء محددة (${pagesToDownload.size} صفحة)",
                                pageNumbers = pagesToDownload
                            )
                        }
                    },
                    onDeleteSelected = {
                        val pagesToDelete = selectedJuzPages
                        val count = selectedJuzNumbers.size
                        isMushafSelectionMode = false
                        selectedJuzNumbers = emptySet()
                        scope.launch {
                            OfflineStorageManager.deleteMushafPages(context, pagesToDelete)
                            Toast.makeText(context, "تم حذف $count أجزاء محددة", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onClearSelection = {
                        isMushafSelectionMode = false
                        selectedJuzNumbers = emptySet()
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            } else {
                OfflineBatchActionBar(
                    visible = selectedSurahIds.isNotEmpty(),
                    title = "تم تحديد ${selectedSurahIds.size} سورة • ${selectedReciter.name}",
                    subtitle = if (selectedSurahsMissing.isNotEmpty()) "متبقي للتحميل: ${selectedSurahsMissing.size} سورة" else "جميع السور المحددة محمّلة",
                    downloadLabel = "تحميل (${selectedSurahsMissing.size})",
                    canDownload = selectedSurahsMissing.isNotEmpty(),
                    canDelete = selectedSurahsDownloaded.isNotEmpty(),
                    isBusy = progress.isDownloading,
                    onDownloadSelected = {
                        val toDownload = selectedSurahsMissing
                        isAudioSelectionMode = false
                        selectedSurahIds = emptySet()
                        scope.launch {
                            val ok = OfflineStorageManager.downloadSurahsAudio(
                                context = context,
                                reciter = selectedReciter,
                                surahs = toDownload
                            )
                            if (ok) {
                                Toast.makeText(context, "تم تحميل التلاوات المحددة بنجاح", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onDeleteSelected = {
                        val toDelete = selectedSurahsDownloaded
                        isAudioSelectionMode = false
                        selectedSurahIds = emptySet()
                        scope.launch {
                            OfflineStorageManager.deleteSurahsAudio(context, selectedReciter.id, toDelete)
                            Toast.makeText(context, "تم حذف ${toDelete.size} تلاوة محددة", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onClearSelection = {
                        isAudioSelectionMode = false
                        selectedSurahIds = emptySet()
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }

    // Searchable Full Reciter Picker Bottom Sheet
    if (showReciterSheet) {
        ReciterPickerBottomSheet(
            reciters = QuranData.reciters,
            selectedReciter = selectedReciter,
            downloadedCountsByReciter = downloadedCountsByReciter,
            onSelect = { reciter ->
                selectedReciter = reciter
                selectedSurahIds = emptySet()
                isAudioSelectionMode = false
            },
            onDismiss = { showReciterSheet = false }
        )
    }

    // Confirm Download All Mushaf Pages
    if (showDownloadAllMushafDialog) {
        val remainingPages = (1..604).filter { it !in stats.downloadedPageNumbers }
        AlertDialog(
            onDismissRequest = { showDownloadAllMushafDialog = false },
            title = { Text("تحميل المصحف كاملاً؟", fontWeight = FontWeight.Bold) },
            text = {
                Text("سيتم تحميل ${remainingPages.size} صفحة متبقية من مصحف المدينة للاستخدام دون إنترنت. يمكنك إيقاف التحميل في أي لحظة واستكماله لاحقاً.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDownloadAllMushafDialog = false
                        scope.launch {
                            OfflineStorageManager.downloadMushafPages(
                                context = context,
                                label = "تحميل المصحف كاملاً (${remainingPages.size} صفحة)",
                                pageNumbers = remainingPages
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Text("بدء التحميل")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDownloadAllMushafDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Confirm Download All Audio Surahs for Selected Reciter
    if (showDownloadAllAudioDialog) {
        val missingSurahs = QuranData.surahs.filter { it.id !in currentReciterDownloadedIds }
        AlertDialog(
            onDismissRequest = { showDownloadAllAudioDialog = false },
            title = { Text("تحميل كامل القرآن صوتياً؟", fontWeight = FontWeight.Bold) },
            text = {
                Text("سيتم تحميل ${missingSurahs.size} سورة متبقية بصوت القارئ ${selectedReciter.name}. يُفضّل استخدام شبكة Wi-Fi، ويمكنك إيقاف التحميل في أي وقت واستكماله لاحقاً دون إعادة ما تم تحميله.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDownloadAllAudioDialog = false
                        scope.launch {
                            OfflineStorageManager.downloadSurahsAudio(
                                context = context,
                                reciter = selectedReciter,
                                surahs = missingSurahs
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Text("تحميل الكل (${missingSurahs.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDownloadAllAudioDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Confirm Clear All Local Downloads
    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("حذف جميع التنزيلات المحلية؟", fontWeight = FontWeight.Bold) },
            text = {
                Text("سيتم حذف ${stats.downloadedPageNumbers.size} صفحة مصحف و${stats.downloadedAudioKeys.size} تلاوة صوتية لتحرير ${OfflineStorageManager.formatBytesArabic(stats.totalBytes)}. لن تتأثر ختمتك أو فواصلك.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearAllDialog = false
                        scope.launch {
                            OfflineStorageManager.clearAllOfflineData(context)
                            Toast.makeText(context, "تم تنظيف التنزيلات المحلية بنجاح", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("حذف الكل")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun EmptyOfflineStateCard(message: String) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Filled.CloudDone,
                contentDescription = null,
                tint = IslamicGreenPrimary,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = message,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
