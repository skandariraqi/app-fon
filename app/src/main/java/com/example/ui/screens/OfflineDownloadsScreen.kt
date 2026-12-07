package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Brush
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
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.SadafErrorContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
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
    var showClearAllDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        OfflineStorageManager.refreshStats(context)
    }

    val juzRanges = remember {
        MushafProHelpers.juzList.mapIndexed { idx, juz ->
            val nextStart = MushafProHelpers.juzList.getOrNull(idx + 1)?.startPage ?: 605
            Triple(juz, juz.startPage, (nextStart - 1).coerceAtMost(604))
        }
    }

    val filteredSurahs = remember(surahSearch) {
        if (surahSearch.isBlank()) QuranData.surahs
        else QuranData.surahs.filter {
            it.nameArabic.contains(surahSearch.trim()) || it.id.toString() == surahSearch.trim()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "إدارة التحميل دون إنترنت",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "تخزين محلي آمن لصفحات المصحف والتلاوات الصوتية",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("offline_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "رجوع")
                    }
                },
                actions = {
                    if (stats.totalBytes > 0L) {
                        IconButton(
                            onClick = { showClearAllDialog = true },
                            modifier = Modifier.testTag("offline_clear_all_btn")
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "حذف جميع التنزيلات", tint = Color(0xFFDC2626))
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Storage Overview Header Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(18.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(IslamicGreenPrimary, Color(0xFF0A3823))
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = IslamicGoldPrimary.copy(alpha = 0.22f)
                                ) {
                                    Icon(
                                        Icons.Filled.CloudDone,
                                        contentDescription = null,
                                        tint = Color(0xFFFDE68A),
                                        modifier = Modifier.padding(8.dp).size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "مساحة التنزيلات في سَدْف",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = "لا يتطلب أي أذونات تخزين • يعمل دون اتصال",
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = OfflineStorageManager.formatBytesArabic(stats.totalBytes),
                                    color = Color(0xFFFDE68A),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StorageStatChip(
                                title = "صفحات المصحف",
                                value = "${stats.downloadedPageNumbers.size} / 604",
                                subtitle = OfflineStorageManager.formatBytesArabic(stats.mushafBytes),
                                modifier = Modifier.weight(1f)
                            )
                            StorageStatChip(
                                title = "التلاوات المحفوظة",
                                value = "${stats.downloadedAudioKeys.size} سورة",
                                subtitle = OfflineStorageManager.formatBytesArabic(stats.audioBytes),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Active Download Progress Banner
            if (progress.isDownloading || progress.errorMessage != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (progress.errorMessage != null) SadafErrorContainer else IslamicGoldLight
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = progress.errorMessage ?: progress.taskLabel,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (progress.errorMessage != null) Color(0xFF991B1B) else IslamicGoldDark,
                                modifier = Modifier.weight(1f)
                            )
                            if (progress.isDownloading) {
                                TextButton(
                                    onClick = { OfflineStorageManager.cancelOngoingDownload() },
                                    modifier = Modifier.testTag("offline_cancel_download_btn")
                                ) {
                                    Text("إيقاف", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                        if (progress.isDownloading) {
                            val fraction = if (progress.totalItems > 0) {
                                (progress.completedItems.toFloat() / progress.totalItems.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = IslamicGreenPrimary,
                                trackColor = Color.White.copy(alpha = 0.6f)
                            )
                            Text(
                                text = "${progress.completedItems} من ${progress.totalItems} عنصر",
                                fontSize = 11.sp,
                                color = IslamicGoldDark
                            )
                        }
                    }
                }
            }

            // Section Tabs
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = IslamicGreenPrimary
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("صفحات المصحف (30 جزءاً)", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                    modifier = Modifier.testTag("offline_tab_mushaf")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("تلاوات السور الصوتية", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                    modifier = Modifier.testTag("offline_tab_audio")
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        // Quick Download Entire Juz Amma or Full Mushaf shortcut
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        OfflineStorageManager.downloadMushafPageRange(
                                            context,
                                            "تحميل جزء عمّ (ص 582 - 604)",
                                            582,
                                            604
                                        )
                                    }
                                },
                                enabled = !progress.isDownloading,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("offline_dl_juz30_btn")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تحميل جزء عمّ", fontSize = 12.sp, maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        OfflineStorageManager.downloadMushafPageRange(
                                            context,
                                            "تحميل المصحف كاملاً (604 صفحة)",
                                            1,
                                            604
                                        )
                                    }
                                },
                                enabled = !progress.isDownloading && stats.downloadedPageNumbers.size < 604,
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("offline_dl_full_mushaf_btn")
                            ) {
                                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("المصحف كاملاً", fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }

                    items(juzRanges, key = { it.first.number }) { (juz, startPage, endPage) ->
                        val totalInJuz = (endPage - startPage + 1).coerceAtLeast(1)
                        val downloadedInJuz = (startPage..endPage).count { it in stats.downloadedPageNumbers }
                        val isComplete = downloadedInJuz >= totalInJuz

                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isComplete) IslamicGreenLight.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isComplete) IslamicGreenPrimary.copy(alpha = 0.35f)
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenPage(startPage) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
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
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = juz.arabicName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "الصفحات $startPage - $endPage • المحفوظ: $downloadedInJuz/$totalInJuz",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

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
                                            tint = Color(0xFFDC2626)
                                        )
                                    }
                                }

                                if (isComplete) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = "محمل بالكامل",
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
            } else {
                // Audio Surahs Tab
                Column(modifier = Modifier.fillMaxSize()) {
                    // Featured Reciters Horizontal Selector
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(QuranData.reciters.take(15), key = { it.id }) { reciter ->
                            val isSelected = reciter.id == selectedReciter.id
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedReciter = reciter },
                                label = { Text(reciter.name, fontSize = 12.sp) },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                } else null
                            )
                        }
                    }

                    OutlinedTextField(
                        value = surahSearch,
                        onValueChange = { surahSearch = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag("offline_surah_search"),
                        placeholder = { Text("ابحث عن سورة لتحميل تلاوتها (مثل: الكهف، يس، الملك)...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredSurahs, key = { "${selectedReciter.id}_${it.id}" }) { surah ->
                            val key = OfflineStorageManager.audioKey(selectedReciter.id, surah.id)
                            val isDownloaded = key in stats.downloadedAudioKeys

                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isDownloaded) IslamicGreenLight.copy(alpha = 0.42f)
                                    else MaterialTheme.colorScheme.surface
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (isDownloaded) IslamicGreenPrimary.copy(alpha = 0.35f)
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "سورة ${surah.nameArabic}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "${surah.revelationType} • ${surah.ayahCount} آية" +
                                                if (isDownloaded) " • جاهزة دون إنترنت ✓" else "",
                                            fontSize = 11.sp,
                                            color = if (isDownloaded) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (isDownloaded) {
                                        IconButton(
                                            onClick = {
                                                audioController.playSurah(surah, selectedReciter, context)
                                                Toast.makeText(context, "تشغيل محلي لسورة ${surah.nameArabic}", Toast.LENGTH_SHORT).show()
                                            }
                                        ) {
                                            Icon(Icons.Filled.PlayCircle, contentDescription = "تشغيل دون إنترنت", tint = IslamicGreenPrimary)
                                        }
                                        IconButton(
                                            onClick = {
                                                scope.launch {
                                                    OfflineStorageManager.deleteSurahAudio(context, selectedReciter.id, surah.id)
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف التلاوة", tint = Color(0xFFDC2626))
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
    }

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
private fun StorageStatChip(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.13f)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(text = title, color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp)
            Text(text = value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(text = subtitle, color = Color(0xFFFDE68A), fontSize = 11.sp)
        }
    }
}
