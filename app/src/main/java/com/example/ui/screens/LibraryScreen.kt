package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.service.SadafRemoteConfigStore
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
fun LibraryScreen(
    userPrefs: UserPreferencesRepository? = null,
    initialTab: Int = 0,
    onOpenTajweedCoach: ((String?) -> Unit)? = null,
    onOpenCardCreator: () -> Unit = {}
) {
    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 11)) }
    LaunchedEffect(initialTab) {
        selectedTab = initialTab.coerceIn(0, 11)
    }
    var globalSearchQuery by rememberSaveable { mutableStateOf("") }
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var showQuizDialog by remember { mutableStateOf(false) }
    var showSavedDialog by remember { mutableStateOf(false) }
    var showUpdatesDialog by remember { mutableStateOf(false) }
    var showSectionsPicker by remember { mutableStateOf(false) }
    val remoteConfig by SadafRemoteConfigStore.appConfig.collectAsState()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    BackHandler(enabled = isSearchExpanded || globalSearchQuery.isNotEmpty()) {
        globalSearchQuery = ""
        isSearchExpanded = false
    }

    // Persistent saved bookmarks when userPrefs is supplied, with graceful in-memory fallback
    val fallbackSaved = remember { mutableStateOf(emptySet<String>()) }
    val settingsState = userPrefs?.settings?.collectAsState()
    val savedIds = settingsState?.value?.savedLibraryIds ?: fallbackSaved.value

    val onToggleSave: (String) -> Unit = { id ->
        if (userPrefs != null) {
            userPrefs.toggleSavedLibraryItem(id)
        } else {
            val next = fallbackSaved.value.toMutableSet()
            if (!next.add(id)) next.remove(id)
            fallbackSaved.value = next
        }
    }

    val tabs = listOf(
        "التوحيد والعقيدة",
        "الفقه الميسر",
        "الحديث والسنة",
        "أحكام التلاوة",
        "علوم القرآن والأصول",
        "فتاوى معاصرة",
        "السيرة والتزكية",
        "قصص الأنبياء والأقوام",
        "الصحابة والتابعون",
        "الكتيبات العملية",
        "أسماء الله الحسنى",
        "كارتات دعوية"
    )

    if (showQuizDialog) {
        IslamicQuizGameDialog(
            userPrefs = userPrefs,
            onDismiss = { showQuizDialog = false }
        )
    }

    if (showSavedDialog) {
        SavedLibraryDialog(
            savedIds = savedIds,
            onToggleSave = onToggleSave,
            onDismiss = { showSavedDialog = false }
        )
    }

    var showTajweedCoach by remember { mutableStateOf(false) }
    var tajweedCoachRuleId by remember { mutableStateOf<String?>(null) }

    if (showTajweedCoach) {
        TajweedCoachScreen(
            userPrefs = userPrefs,
            initialRuleId = tajweedCoachRuleId,
            onBack = { showTajweedCoach = false }
        )
        return
    }

    if (showUpdatesDialog) {
        LibraryUpdatesDialog(
            onDismiss = { showUpdatesDialog = false }
        )
    }

    if (showSectionsPicker) {
        val tabIcons = listOf(
            Icons.Filled.AutoAwesome,
            Icons.Filled.MenuBook,
            Icons.Filled.FormatQuote,
            Icons.Filled.RecordVoiceOver,
            Icons.Filled.School,
            Icons.Filled.HelpOutline,
            Icons.Filled.HistoryEdu,
            Icons.Filled.Public,
            Icons.Filled.Groups,
            Icons.Filled.LibraryBooks,
            Icons.Filled.Stars,
            Icons.Filled.Palette
        )
        AlertDialog(
            onDismissRequest = { showSectionsPicker = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.GridView, contentDescription = null, tint = IslamicGreenPrimary)
                    Text("فهرس أقسام المكتبة (١٢ قسماً)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val rows = tabs.indices.chunked(2)
                    items(rows) { rowIndices ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowIndices.forEach { idx ->
                                val isCurrent = selectedTab == idx
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isCurrent) IslamicGreenPrimary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = if (isCurrent) {
                                        androidx.compose.foundation.BorderStroke(1.2.dp, IslamicGoldPrimary)
                                    } else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 58.dp)
                                        .clickable {
                                            selectedTab = idx
                                            globalSearchQuery = ""
                                            isSearchExpanded = false
                                            showSectionsPicker = false
                                        }
                                        .testTag("library_picker_tab_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = tabIcons.getOrElse(idx) { Icons.Filled.MenuBook },
                                            contentDescription = null,
                                            tint = if (isCurrent) Color(0xFFFDE68A) else IslamicGreenPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = tabs[idx],
                                            fontSize = 12.sp,
                                            fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (isCurrent) Color.White else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            lineHeight = 16.sp,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            if (rowIndices.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSectionsPicker = false }) {
                    Text("إغلاق")
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                TopAppBar(
                    scrollBehavior = scrollBehavior,
                    title = {
                        Text(
                            text = "المكتبة الإسلامية",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { showSectionsPicker = true },
                            modifier = Modifier.testTag("library_sections_grid_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GridView,
                                contentDescription = "فهرس أقسام المكتبة السريع",
                                tint = IslamicGreenPrimary
                            )
                        }
                        IconButton(
                            onClick = {
                                if (isSearchExpanded) {
                                    isSearchExpanded = false
                                    globalSearchQuery = ""
                                } else {
                                    isSearchExpanded = true
                                }
                            },
                            modifier = Modifier.testTag("library_search_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (isSearchExpanded || globalSearchQuery.isNotEmpty()) Icons.Filled.SearchOff else Icons.Filled.Search,
                                contentDescription = "بحث في المكتبة",
                                tint = IslamicGreenPrimary
                            )
                        }
                        IconButton(
                            onClick = { showUpdatesDialog = true },
                            modifier = Modifier.testTag("library_updates_btn")
                        ) {
                            Icon(
                                Icons.Filled.Verified,
                                contentDescription = "تحديثات علمية موثقة",
                                tint = IslamicGoldPrimary
                            )
                        }
                        IconButton(
                            onClick = { showSavedDialog = true },
                            modifier = Modifier.testTag("library_saved_btn")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (savedIds.isNotEmpty()) {
                                        Badge(containerColor = IslamicGoldPrimary) {
                                            Text("${savedIds.size}", color = Color.White, fontSize = 10.sp)
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Filled.Bookmarks,
                                    contentDescription = "المفضلة العلمية",
                                    tint = IslamicGreenPrimary
                                )
                            }
                        }
                        if (remoteConfig.enableQuizGame) {
                            IconButton(
                                onClick = { showQuizDialog = true },
                                modifier = Modifier.testTag("library_quiz_btn")
                            ) {
                                Icon(
                                    Icons.Filled.EmojiEvents,
                                    contentDescription = "مسابقة علمية",
                                    tint = IslamicGoldPrimary
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surface
                    )
                )

                // On-demand Global Cross-Science Search Bar (occupies 0dp while reading)
                AnimatedVisibility(visible = isSearchExpanded || globalSearchQuery.isNotEmpty()) {
                    OutlinedTextField(
                        value = globalSearchQuery,
                        onValueChange = { globalSearchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .testTag("library_global_search_field"),
                        placeholder = {
                            Text(
                                "ابحث في العقيدة، الفقه، الحديث، الأنبياء، الصحابة...",
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = IslamicGreenPrimary, modifier = Modifier.size(20.dp))
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    if (globalSearchQuery.isNotEmpty()) {
                                        globalSearchQuery = ""
                                    } else {
                                        isSearchExpanded = false
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "إغلاق البحث", modifier = Modifier.size(18.dp))
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                if (globalSearchQuery.trim().length < 2) {
                    ScrollableTabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = IslamicGreenPrimary,
                        edgePadding = 12.dp,
                        divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)) }
                    ) {
                        tabs.forEachIndexed { index, title ->
                            Tab(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("library_tab_$index"),
                                text = {
                                    Text(
                                        text = title,
                                        fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (globalSearchQuery.trim().length >= 2) {
                    GlobalLibrarySearchResults(
                        query = globalSearchQuery,
                        savedIds = savedIds,
                        onToggleSave = onToggleSave
                    )
                } else {
                    when (selectedTab) {
                        0 -> AqeedahTab(savedIds = savedIds, onToggleSave = onToggleSave)
                        1 -> FiqhTab(savedIds = savedIds, onToggleSave = onToggleSave)
                        2 -> HadithTab(savedIds = savedIds, onToggleSave = onToggleSave)
                        3 -> TajweedTab(
                            savedIds = savedIds,
                            onToggleSave = onToggleSave,
                            onOpenTajweedCoach = { ruleId ->
                                if (onOpenTajweedCoach != null) {
                                    onOpenTajweedCoach(ruleId)
                                } else {
                                    tajweedCoachRuleId = ruleId
                                    showTajweedCoach = true
                                }
                            }
                        )
                        4 -> QuranSciencesAndUsulTab(savedIds = savedIds, onToggleSave = onToggleSave)
                        5 -> ContemporaryFatwasTab(savedIds = savedIds, onToggleSave = onToggleSave)
                        6 -> SeerahAndTazkiyahTab(savedIds = savedIds, onToggleSave = onToggleSave)
                        7 -> ProphetsAndNationsTab(savedIds = savedIds, onToggleSave = onToggleSave)
                        8 -> CompanionsAndSalafTab(savedIds = savedIds, onToggleSave = onToggleSave)
                        9 -> BookletsTab()
                        10 -> NamesOfAllahTab()
                        11 -> DawahCardsTab(onOpenCardCreator = onOpenCardCreator)
                    }
                }
            }

            LibraryAudioMiniPlayerBar()
        }
    }
}

// ==================== 1. Aqeedah & Tawheed Tab ====================

@Composable
fun AqeedahTab(
    savedIds: Set<String> = emptySet(),
    onToggleSave: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var subTab by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    val filteredSections = remember(selectedCategory) {
        if (selectedCategory == null) AqeedahData.sections
        else AqeedahData.sections.filter { it.category == selectedCategory }
    }

    val subTabHeader: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                label = {
                    Text(
                        "متون العقيدة (${AqeedahData.sections.size})",
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("aqeedah_subtab_0")
            )
            FilterChip(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                label = {
                    Text(
                        "سؤال وجواب (${AqeedahData.questionsAndAnswers.size})",
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("aqeedah_subtab_1")
            )
        }
    }

    if (subTab == 0) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { subTabHeader() }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("جميع الأبواب", fontSize = 12.sp) }
                        )
                    }
                    items(AqeedahData.categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, fontSize = 12.sp) }
                        )
                    }
                }
            }

                items(filteredSections, key = { it.id }) { section ->
                    var isExpanded by remember { mutableStateOf(false) }
                    val saveKey = "aq_${section.id}"
                    val isSaved = saveKey in savedIds

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isExpanded = !isExpanded }
                            .testTag("aqeedah_sec_${section.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(color = IslamicGreenLight, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = section.category,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = IslamicGreenPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onToggleSave(saveKey) },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                            contentDescription = "حفظ",
                                            tint = if (isSaved) IslamicGoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = null,
                                        tint = IslamicGoldPrimary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = section.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = IslamicGreenPrimary
                            )
                            Text(
                                text = section.subtitle,
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = section.content,
                                fontSize = 13.5.sp,
                                lineHeight = 21.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = IslamicGoldLight,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = section.quranProof,
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 15.5.sp,
                                    lineHeight = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IslamicGoldDark,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column(modifier = Modifier.padding(top = 10.dp)) {
                                    if (section.hadithProof.isNotBlank()) {
                                        Surface(
                                            color = IslamicGreenLight.copy(alpha = 0.7f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "الشاهد من السنة: ${section.hadithProof}",
                                                fontSize = 13.sp,
                                                lineHeight = 20.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = IslamicGreenPrimary,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                    }

                                    Text(
                                        text = "المحاور والضوابط العقدية:",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = IslamicGreenPrimary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    section.points.forEach { pt ->
                                        Text(
                                            text = "• $pt",
                                            fontSize = 13.sp,
                                            lineHeight = 20.sp,
                                            modifier = Modifier.padding(vertical = 2.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "المصدر: ${section.sourceRef}",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = IslamicGoldPrimary
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LibraryListenButton(
                                            itemId = saveKey,
                                            title = section.title,
                                            fullText = "${section.content}. ${section.quranProof}. ${section.hadithProof}. ${section.points.joinToString(". ")}"
                                        )
                                        TextButton(
                                            onClick = {
                                                shareLibraryText(
                                                    context,
                                                    section.title,
                                                    "${section.content}\n\n${section.quranProof}\n${section.hadithProof}"
                                                )
                                            }
                                        ) {
                                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("مشاركة", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { subTabHeader() }
                items(AqeedahData.questionsAndAnswers) { qa ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Surface(color = IslamicGreenLight, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = qa.category,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IslamicGreenPrimary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "س: ${qa.question}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = IslamicGreenPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "ج: ${qa.answer}",
                                fontSize = 13.5.sp,
                                lineHeight = 21.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = IslamicGoldLight,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "الدليل: ${qa.proof}",
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = IslamicGoldDark,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LibraryListenButton(
                                itemId = "aq_qa_${qa.question.hashCode()}",
                                title = qa.question,
                                fullText = "السؤال: ${qa.question}. الجواب: ${qa.answer}. الدليل: ${qa.proof}"
                            )
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
}

// ==================== 2. Hadith & Sunnah Tab ====================

@Composable
fun HadithTab(
    savedIds: Set<String> = emptySet(),
    onToggleSave: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var subTab by remember { mutableIntStateOf(0) }
    var filterQuery by remember { mutableStateOf("") }

    val subTabs = listOf(
        "الأربعون النووية (${HadithData.nawawiHadiths.size})",
        "رياض الصالحين (${HadithData.riyadSalihinHadiths.size})",
        "الصحيحين (${HadithData.bukhariHadiths.size})",
        "الأحاديث القدسية (${HadithData.qudsiHadiths.size})",
        "مصطلح الحديث (${HadithData.terminologyLessons.size})",
        "السنن اليومية (${HadithData.dailySunnahs.size})"
    )

    val subTabStrip: @Composable () -> Unit = {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(subTabs.size) { idx ->
                FilterChip(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    label = { Text(subTabs[idx], fontSize = 12.sp, maxLines = 1) },
                    modifier = Modifier.testTag("hadith_subtab_$idx")
                )
            }
        }
    }

    if (subTab <= 3) {
        val baseList = when (subTab) {
            0 -> HadithData.nawawiHadiths
            1 -> HadithData.riyadSalihinHadiths
            2 -> HadithData.bukhariHadiths
            else -> HadithData.qudsiHadiths
        }
        val list = remember(baseList, filterQuery) {
            val q = filterQuery.trim()
            if (q.isEmpty()) baseList
            else baseList.filter {
                it.title.contains(q, true) || it.arabicText.contains(q, true) ||
                    it.narrator.contains(q, true) || it.topic.contains(q, true)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { subTabStrip() }
            item {
                    OutlinedTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("تصفية الأحاديث بالعنوان أو الراوي أو الموضوع...", fontSize = 12.5.sp) },
                        leadingIcon = { Icon(Icons.Filled.FilterList, contentDescription = null, tint = IslamicGreenPrimary) },
                        trailingIcon = {
                            if (filterQuery.isNotEmpty()) {
                                IconButton(onClick = { filterQuery = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "مسح")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                items(list, key = { it.id }) { hadith ->
                    var isExpanded by remember { mutableStateOf(false) }
                    val saveKey = "hadith_${hadith.id}"
                    val isSaved = saveKey in savedIds

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isExpanded = !isExpanded }
                            .testTag("hadith_card_${hadith.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(color = IslamicGreenLight, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = hadith.grade,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGreenPrimary,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Surface(color = IslamicGoldLight, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = hadith.topic,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGoldDark,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onToggleSave(saveKey) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                        contentDescription = "حفظ الحديث",
                                        tint = if (isSaved) IslamicGoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = hadith.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.5.sp,
                                color = IslamicGreenPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = hadith.arabicText,
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 17.5.sp,
                                    lineHeight = 29.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "الراوي: ${hadith.narrator}",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (hadith.hadithNumber.isNotBlank()) "${hadith.source} • ${hadith.hadithNumber}" else hadith.source,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = IslamicGoldPrimary
                                    )
                                }
                                Text(
                                    text = if (isExpanded) "إخفاء الشرح ▲" else "الشرح والفوائد ▼",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IslamicGreenPrimary
                                )
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column(modifier = Modifier.padding(top = 12.dp)) {
                                    Divider()
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "الشرح الميسر:",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        color = IslamicGreenPrimary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = hadith.explanation,
                                        fontSize = 13.5.sp,
                                        lineHeight = 21.sp
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "أهم الفوائد التربوية والعملية:",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        color = IslamicGreenPrimary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    hadith.benefits.forEach { b ->
                                        Text(
                                            text = "• $b",
                                            fontSize = 13.sp,
                                            lineHeight = 20.sp,
                                            modifier = Modifier.padding(vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        LibraryListenButton(
                                            itemId = saveKey,
                                            title = hadith.title,
                                            fullText = "${hadith.arabicText}. الشرح: ${hadith.explanation}. الفوائد: ${hadith.benefits.joinToString(". ")}"
                                        )
                                        FilledTonalButton(
                                            onClick = {
                                                copyLibraryText(
                                                    context,
                                                    "${hadith.arabicText}\n[${hadith.source} ${hadith.hadithNumber}]"
                                                )
                                            },
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("نسخ", fontSize = 12.sp)
                                        }
                                        Button(
                                            onClick = {
                                                shareLibraryText(
                                                    context,
                                                    hadith.title,
                                                    "${hadith.arabicText}\n\nالتخريج: ${hadith.source} (${hadith.hadithNumber})\n\nالشرح: ${hadith.explanation}"
                                                )
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                                        ) {
                                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("مشاركة", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        } else if (subTab == 4) {
            // Hadith Terminology (مصطلح الحديث)
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { subTabStrip() }
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = IslamicGreenPrimary)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "علم مصطلح الحديث ومنهج التثبت",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "قواعد المحدثين لتمييز الصحيح والحسن من الضعيف والموضوع، وحماية السنة النبوية من الأخبار المكذوبة.",
                                fontSize = 12.5.sp,
                                color = Color(0xFFD1FAE5)
                            )
                        }
                    }
                }

                items(HadithData.terminologyLessons, key = { it.id }) { lesson ->
                    var isExpanded by remember { mutableStateOf(false) }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isExpanded = !isExpanded }
                            .testTag("terminology_${lesson.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = lesson.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = IslamicGreenPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = null,
                                    tint = IslamicGoldPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = lesson.summary,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AnimatedVisibility(visible = isExpanded) {
                                Column(modifier = Modifier.padding(top = 10.dp)) {
                                    Divider()
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = lesson.details,
                                        fontSize = 13.5.sp,
                                        lineHeight = 22.sp
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Surface(
                                        color = IslamicGoldLight,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = lesson.example,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = IslamicGoldDark,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "المراجع: ${lesson.sourceRef}",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGoldPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        LibraryListenButton(
                                            itemId = "term_${lesson.id}",
                                            title = lesson.title,
                                            fullText = "${lesson.details}. ${lesson.example}"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        } else {
            // Daily Sunnahs
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { subTabStrip() }
                items(HadithData.dailySunnahs, key = { it.id }) { sunnah ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "${sunnah.id}. ${sunnah.title}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = IslamicGreenPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = sunnah.description,
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "الأجر والثمرة: ${sunnah.reward}",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = IslamicGoldPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                color = IslamicGreenLight,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = sunnah.hadithProof,
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 14.5.sp,
                                    color = IslamicGreenPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LibraryListenButton(
                                itemId = "sunnah_${sunnah.id}",
                                title = sunnah.title,
                                fullText = "${sunnah.description}. الأجر والثمرة: ${sunnah.reward}. الدليل: ${sunnah.hadithProof}"
                            )
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
}

// ==================== 3. Tajweed Tab ====================

@Composable
fun TajweedTab(
    savedIds: Set<String> = emptySet(),
    onToggleSave: (String) -> Unit = {},
    onOpenTajweedCoach: (String?) -> Unit = {}
) {
    val context = LocalContext.current
    val audioPlayer = remember { com.example.service.TajweedAudioPlayer.getInstance() }
    val playingSnippet by audioPlayer.playingSnippet.collectAsState()

    var selectedCategory by remember { mutableStateOf<String?>(null) }
    val rules = remember(selectedCategory) {
        if (selectedCategory == null) TajweedData.rules else TajweedData.rules.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(listOf(IslamicGreenPrimary, Color(0xFF0B3D24)))
                        )
                        .padding(14.dp)
                ) {
                    Column {
                        Text(
                            text = "أحكام التلاوة والتجويد برواية حفص عن عاصم",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "شروح مفصلة، شواهد تحفة الأطفال والجزرية، وتدريب صوتي تفاعلي مع القارئ وتصحيح فوري لأخطاء التجويد.",
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = Color(0xFFD1FAE5)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { onOpenTajweedCoach(null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("library_open_tajweed_coach_btn"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = IslamicGoldPrimary,
                                contentColor = Color(0xFF1A1205)
                            )
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ابدأ المُعلِّم التفاعلي للتجويد (استمع واقرأ للتصحيح)",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("جميع الأحكام (${TajweedData.rules.size})") }
                    )
                }
                items(TajweedData.categories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        items(rules, key = { it.id }) { rule ->
            var isExpanded by remember { mutableStateOf(false) }
            val saveKey = "taj_${rule.id}"
            val isSaved = saveKey in savedIds

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .testTag("tajweed_rule_${rule.id}"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = IslamicGreenLight,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = rule.category,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGreenPrimary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onToggleSave(saveKey) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    contentDescription = "حفظ حكم التجويد",
                                    tint = if (isSaved) IslamicGoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Icon(
                                imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null,
                                tint = IslamicGoldPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = rule.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "الحروف / الضابط: ${rule.letters}",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = IslamicGoldPrimary
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = rule.summary,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 19.sp
                    )

                    AnimatedVisibility(visible = isExpanded) {
                        val isDarkTheme = MaterialTheme.colorScheme.surface.red < 0.35f
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            Divider()
                            Spacer(modifier = Modifier.height(10.dp))

                            if (rule.linguisticDef.isNotBlank() || rule.technicalDef.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tajweed_rule_definitions_${rule.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "التعريف لغةً واصطلاحاً:",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            color = if (isDarkTheme) Color(0xFF6EE7B7) else IslamicGreenPrimary
                                        )
                                        if (rule.linguisticDef.isNotBlank()) {
                                            Text(
                                                text = "• لغةً: ${rule.linguisticDef}",
                                                fontSize = 13.sp,
                                                lineHeight = 20.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (rule.technicalDef.isNotBlank()) {
                                            Text(
                                                text = "• اصطلاحاً: ${rule.technicalDef}",
                                                fontSize = 13.sp,
                                                lineHeight = 20.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                            }

                            Text(
                                text = "التفصيل والقواعد:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (isDarkTheme) Color(0xFF6EE7B7) else IslamicGreenPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = rule.detail,
                                fontSize = 13.5.sp,
                                lineHeight = 22.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LibraryListenButton(
                                itemId = saveKey,
                                title = rule.title,
                                fullText = buildString {
                                    if (rule.linguisticDef.isNotBlank()) append("لغة: ${rule.linguisticDef}. ")
                                    if (rule.technicalDef.isNotBlank()) append("اصطلاحاً: ${rule.technicalDef}. ")
                                    append("${rule.summary}. ${rule.detail}. ${rule.commonMistake}")
                                }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { onOpenTajweedCoach(rule.id) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("tajweed_rule_practice_${rule.id}"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                            ) {
                                Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "تدرّب على هذا الحكم بصوتك مع القارئ",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }

                            if (rule.poemVerse.isNotBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    color = IslamicGoldLight,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "الشاهد من المنظومة:",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFB45309)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = rule.poemVerse,
                                            fontFamily = AmiriFontFamily,
                                            fontSize = 15.5.sp,
                                            lineHeight = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF78350F)
                                        )
                                    }
                                }
                            }

                            if (rule.commonMistake.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    color = SadafErrorContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            Icons.Filled.Warning,
                                            contentDescription = null,
                                            tint = Color(0xFFB91C1C),
                                            modifier = Modifier
                                                .size(18.dp)
                                                .padding(top = 2.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "تنبيه على خطأ شائع: ${rule.commonMistake}",
                                            fontSize = 12.5.sp,
                                            lineHeight = 19.sp,
                                            color = Color(0xFF7F1D1D)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "أمثلة قرآنية تطبيقية:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = IslamicGreenPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            rule.examples.forEachIndexed { exIdx, ex ->
                                val snippetKey = "${rule.id}_$exIdx"
                                val isPlayingThis = playingSnippet == snippetKey

                                Surface(
                                    color = if (isPlayingThis) IslamicGreenLight else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    border = if (isPlayingThis) CardDefaults.outlinedCardBorder().copy(brush = SolidColor(IslamicGreenPrimary)) else null
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "﴿${ex.ayahSnippet}﴾",
                                                fontFamily = AmiriFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                color = IslamicGreenPrimary
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "${ex.ruleApplication} (${ex.surahName})",
                                                fontSize = 11.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        if (ex.audioUrl != null) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            IconButton(
                                                onClick = {
                                                    audioPlayer.playSnippet(snippetKey, ex.audioUrl)
                                                },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isPlayingThis) Icons.Filled.StopCircle else Icons.Filled.VolumeUp,
                                                    contentDescription = "استماع للمثال بصوت الشيخ الحصري",
                                                    tint = if (isPlayingThis) Color(0xFFDC2626) else IslamicGreenPrimary,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = {
                                    val shareBody = buildString {
                                        if (rule.linguisticDef.isNotBlank()) appendLine("• لغةً: ${rule.linguisticDef}")
                                        if (rule.technicalDef.isNotBlank()) appendLine("• اصطلاحاً: ${rule.technicalDef}")
                                        if (rule.linguisticDef.isNotBlank() || rule.technicalDef.isNotBlank()) appendLine()
                                        appendLine(rule.detail)
                                        if (rule.poemVerse.isNotBlank()) {
                                            appendLine()
                                            append(rule.poemVerse)
                                        }
                                    }
                                    shareLibraryText(
                                        context,
                                        "أحكام التجويد — ${rule.title}",
                                        shareBody
                                    )
                                }
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("مشاركة القاعدة التجويدية", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
