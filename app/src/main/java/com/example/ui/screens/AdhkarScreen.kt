package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AdhkarCategory
import com.example.data.AdhkarData
import com.example.data.DhikrItem
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdhkarScreen(
    initialCategory: AdhkarCategory = AdhkarCategory.MORNING,
    openPersonalDuasInitially: Boolean = false,
    userPrefs: com.example.service.UserPreferencesRepository? = null,
    onShareAsCard: (text: String, source: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val view = LocalView.current
    var selectedCategory by remember { mutableStateOf(initialCategory) }
    var isPersonalDuasMode by remember(openPersonalDuasInitially) { mutableStateOf(openPersonalDuasInitially) }
    var showAddPersonalDuaDialog by remember { mutableStateOf(false) }
    LaunchedEffect(initialCategory) {
        selectedCategory = initialCategory
    }
    var searchQuery by remember { mutableStateOf("") }

    val settingsState = userPrefs?.settings?.collectAsState()
    val personalDuas = settingsState?.value?.personalDuas ?: emptyList()

    val ttsState by com.example.service.LibraryTtsController.state.collectAsState()
    val isAdhkarTtsActive = ttsState.activeItemId?.startsWith("adhkar_") == true &&
        (ttsState.isSpeaking || ttsState.isPaused)

    // Track completed counts per dhikr id and persist for today so tab switches keep progress
    val countsMap = remember(userPrefs) {
        mutableStateMapOf<Int, Int>().apply {
            userPrefs?.getTodayAdhkarCounts()?.let { putAll(it) }
        }
    }

    val isSearching = searchQuery.isNotBlank()
    val searchResults = remember(searchQuery) {
        if (isSearching) AdhkarData.searchDhikr(searchQuery) else emptyList()
    }

    val currentDhikrs = remember(selectedCategory, isSearching, searchResults) {
        if (isSearching) searchResults else AdhkarData.getByCategory(selectedCategory)
    }

    val totalDhikrs = currentDhikrs.size
    val completedDhikrs = currentDhikrs.count { dhikr ->
        (countsMap[dhikr.id] ?: dhikr.count) == 0
    }
    val progressFraction = if (totalDhikrs > 0) (completedDhikrs.toFloat() / totalDhikrs).coerceIn(0f, 1f) else 0f

    val vibrator = remember {
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    // Sleep / Ruqyah Audio Auto-Stop Timer (seconds remaining; 0 = off)
    var sleepTimerSeconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(sleepTimerSeconds, isAdhkarTtsActive) {
        if (sleepTimerSeconds > 0 && isAdhkarTtsActive) {
            kotlinx.coroutines.delay(1000L)
            val next = sleepTimerSeconds - 1
            sleepTimerSeconds = next
            if (next == 0) {
                com.example.service.LibraryTtsController.stop()
                Toast.makeText(context, "انتهى مؤقت النوم — تم إيقاف القراءة الصوتية تلقائياً 🌙", Toast.LENGTH_SHORT).show()
            }
        } else if (!isAdhkarTtsActive && sleepTimerSeconds > 0) {
            sleepTimerSeconds = 0
        }
    }

    fun onDhikrTap(dhikr: DhikrItem) {
        val currentRemaining = countsMap[dhikr.id] ?: dhikr.count
        if (currentRemaining > 0) {
            val newRemaining = currentRemaining - 1
            countsMap[dhikr.id] = newRemaining
            userPrefs?.setTodayAdhkarRemaining(dhikr.id, newRemaining)

            // Auto-check Daily Wird when all Morning or Evening Adhkar are completed
            if (newRemaining == 0 && userPrefs != null) {
                if (dhikr.category == AdhkarCategory.MORNING) {
                    val morningAllDone = AdhkarData.getByCategory(AdhkarCategory.MORNING)
                        .all { (countsMap[it.id] ?: it.count) == 0 }
                    if (morningAllDone) userPrefs.markDailyWirdItemCompleted("morning_adhkar")
                } else if (dhikr.category == AdhkarCategory.EVENING) {
                    val eveningAllDone = AdhkarData.getByCategory(AdhkarCategory.EVENING)
                        .all { (countsMap[it.id] ?: it.count) == 0 }
                    if (eveningAllDone) userPrefs.markDailyWirdItemCompleted("evening_adhkar")
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val duration = if (newRemaining == 0) 80L else 25L
                vibrator?.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            }
        }
    }

    fun copyToClipboard(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Dhikr", text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "تم نسخ الذكر إلى الحافظة", Toast.LENGTH_SHORT).show()
    }

    fun shareDhikr(dhikr: DhikrItem) {
        val shareText = """
            ✨ ${dhikr.category.title} ✨
            
            « ${dhikr.text} »
            
            📌 الفضل: ${dhikr.virtue} (${dhikr.reference})
            
            🕊️ تطبيق سَدْف 🕊️
        """.trimIndent()

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة الذكر"))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isPersonalDuasMode) "أدعيتي الخاصة" else "حصن المسلم والأذكار",
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                },
                actions = {
                    if (isPersonalDuasMode && userPrefs != null) {
                        IconButton(
                            onClick = { showAddPersonalDuaDialog = true },
                            modifier = Modifier.testTag("add_personal_dua_top_btn")
                        ) {
                            Icon(Icons.Filled.AddCircle, contentDescription = "إضافة دعاء خاص", tint = IslamicGreenPrimary)
                        }
                    } else if (!isSearching) {
                        // Continuous Audio Playback for entire active Adhkar / Ruqyah category
                        val sectionItemId = "adhkar_cat_${selectedCategory.name}"
                        val isPlayingThisSection = ttsState.activeItemId == sectionItemId && ttsState.isSpeaking
                        IconButton(
                            onClick = {
                                if (isPlayingThisSection) {
                                    com.example.service.LibraryTtsController.stop()
                                } else {
                                    val fullScript = currentDhikrs.joinToString("\n\n") { d ->
                                        if (d.count > 1) "${d.text}. يُكرّر ${d.count} مرات." else d.text
                                    }
                                    com.example.service.LibraryTtsController.speakRawText(
                                        context = context,
                                        itemId = sectionItemId,
                                        title = selectedCategory.title,
                                        text = fullScript
                                    )
                                }
                            },
                            modifier = Modifier.testTag("adhkar_listen_all_btn")
                        ) {
                            Icon(
                                imageVector = if (isPlayingThisSection) Icons.Filled.StopCircle else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isPlayingThisSection) "إيقاف القراءة الصوتية" else "استماع صوتي للقسم بالكامل",
                                tint = if (isPlayingThisSection) IslamicGoldPrimary else IslamicGreenPrimary
                            )
                        }
                        IconButton(
                            onClick = {
                                val categoryDhikrs = AdhkarData.getByCategory(selectedCategory)
                                categoryDhikrs.forEach { dhikr -> countsMap[dhikr.id] = dhikr.count }
                                userPrefs?.resetTodayAdhkarCounts(categoryDhikrs.map { it.id })
                                Toast.makeText(context, "تمت إعادة ضبط عدادات ${selectedCategory.title}", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("reset_adhkar_button")
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = "إعادة ضبط أذكار القسم الحالي")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(4.dp))

                // Live Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adhkar_search_input"),
                    placeholder = { Text("ابحث في حصن المسلم (مثلاً: الكرب، النوم، السفر، الاستغفار)...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = IslamicGreenPrimary) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "مسح")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (isSearching) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = IslamicGreenLight,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "نتائج البحث: عُثر على ${searchResults.size} ذكر ودعاء",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = IslamicGreenPrimary
                            )
                            TextButton(onClick = { searchQuery = "" }) {
                                Text("إلغاء البحث", fontSize = 11.sp, color = IslamicGoldPrimary)
                            }
                        }
                    }
                } else {
                    // Categories Row (starts with "أدعيتي الخاصة" Personal Duas chip + all 12 Hisn Al-Muslim categories)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (userPrefs != null) {
                            item(key = "personal_duas_chip") {
                                FilterChip(
                                    selected = isPersonalDuasMode,
                                    onClick = { isPersonalDuasMode = true },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.BookmarkAdded,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = "أدعيتي الخاصة (${personalDuas.size})",
                                            fontWeight = if (isPersonalDuasMode) FontWeight.Bold else FontWeight.SemiBold
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = IslamicGoldLight,
                                        selectedLabelColor = IslamicGoldDark
                                    ),
                                    modifier = Modifier.testTag("adhkar_category_PERSONAL_DUAS")
                                )
                            }
                        }
                        items(AdhkarCategory.values()) { category ->
                            val isSelected = !isPersonalDuasMode && selectedCategory == category
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    isPersonalDuasMode = false
                                    selectedCategory = category
                                },
                                label = {
                                    Text(
                                        text = category.title,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = IslamicGreenLight,
                                    selectedLabelColor = IslamicGreenPrimary
                                ),
                                modifier = Modifier.testTag("adhkar_category_${category.name}")
                            )
                        }
                    }
                }

                // Active Audio Narrator Control Bar (for Adhkar, Ruqyah & Personal Duas)
                AnimatedVisibility(visible = isAdhkarTtsActive) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .testTag("adhkar_audio_player_bar"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = IslamicGreenPrimary)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ttsState.activeTitle.ifBlank { "القراءة الصوتية" },
                                        color = Color(0xFFFDE68A),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (ttsState.currentChunkText.isNotBlank()) {
                                        Text(
                                            text = ttsState.currentChunkText,
                                            color = Color.White.copy(alpha = 0.88f),
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { com.example.service.LibraryTtsController.togglePlayPause() },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = if (ttsState.isSpeaking) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (ttsState.isSpeaking) "إيقاف مؤقت" else "متابعة",
                                        tint = Color.White
                                    )
                                }
                                IconButton(
                                    onClick = { com.example.service.LibraryTtsController.stop() },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "إغلاق المشغل", tint = Color.White.copy(alpha = 0.85f))
                                }
                            }
                            LinearProgressIndicator(
                                progress = { ttsState.progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = Color(0xFFFDE68A),
                                trackColor = Color.White.copy(alpha = 0.22f)
                            )
                            // Sleep / Ruqyah Auto-Stop Timer Strip
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Bedtime,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (sleepTimerSeconds > 0) {
                                        val m = sleepTimerSeconds / 60
                                        val s = sleepTimerSeconds % 60
                                        "إيقاف تلقائي: %02d:%02d".format(m, s)
                                    } else {
                                        "مؤقت النوم:"
                                    },
                                    color = Color(0xFFFDE68A),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                listOf(0 to "إلغاء", 5 to "5د", 10 to "10د", 15 to "15د", 30 to "30د").forEach { (mins, lbl) ->
                                    val isActive = (mins == 0 && sleepTimerSeconds == 0) ||
                                        (mins > 0 && sleepTimerSeconds in ((mins - 1) * 60 + 1)..(mins * 60))
                                    if (mins > 0 || sleepTimerSeconds > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isActive && mins > 0) Color(0xFFFDE68A) else Color.White.copy(alpha = 0.16f),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { sleepTimerSeconds = mins * 60 }
                                                .testTag("adhkar_sleep_timer_$mins")
                                        ) {
                                            Text(
                                                text = lbl,
                                                color = if (isActive && mins > 0) Color(0xFF1A1205) else Color.White,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!isPersonalDuasMode || isSearching) {
                    // Progress Bar & Listen-All Strip Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                                Text(
                                    text = if (isSearching) "التقدم في نتائج البحث" else "التقدم في ${selectedCategory.title}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "$completedDhikrs من $totalDhikrs مكتمل",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = IslamicGreenPrimary
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            LinearProgressIndicator(
                                progress = { progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = IslamicGreenPrimary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }

            // Personal Duas Journal Mode ("أدعيتي الخاصة")
            if (isPersonalDuasMode && !isSearching && userPrefs != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = IslamicGoldLight.copy(alpha = 0.45f)),
                        border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = IslamicGoldDark, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "دفتر أدعيتي الخاصة",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = IslamicGoldDark
                                )
                            }
                            Text(
                                text = "اجمع هنا أدعيتك الخاصة لنفسك ولوالديك وأهلك لتدعو بها في ساعة الاستجابة يوم الجمعة، وفي الثلث الأخير من الليل، وعند الإفطار.",
                                fontSize = 12.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { showAddPersonalDuaDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("add_personal_dua_btn")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("إضافة دعاء جديد", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                if (personalDuas.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = {
                                            val allScript = personalDuas.joinToString("\n\n") { "${it.title}. ${it.text}" }
                                            com.example.service.LibraryTtsController.speakRawText(
                                                context = context,
                                                itemId = "adhkar_personal_all",
                                                title = "أدعيتي الخاصة",
                                                text = allScript
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("listen_personal_duas_btn")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("استماع", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                if (personalDuas.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.VolunteerActivism, contentDescription = null, tint = IslamicGreenPrimary.copy(alpha = 0.6f), modifier = Modifier.size(44.dp))
                                Text("لم تضف أي دعاء خاص بعد", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    "اضغط على «إضافة دعاء جديد» لحفظ أدعيتك القريبة من قلبك والرجوع إليها كل يوم.",
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(personalDuas, key = { it.id }) { dua ->
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = if (dua.isFavorite) BorderStroke(1.2.dp, IslamicGoldPrimary) else null,
                            modifier = Modifier.fillMaxWidth().testTag("personal_dua_card_${dua.id}")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(color = IslamicGreenLight, shape = RoundedCornerShape(8.dp)) {
                                            Text(
                                                text = dua.category,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = IslamicGreenPrimary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = dua.title,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row {
                                        IconButton(
                                            onClick = { userPrefs.togglePersonalDuaFavorite(dua.id) },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (dua.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                                contentDescription = "تثبيت في المفضلة",
                                                tint = if (dua.isFavorite) IslamicGoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                com.example.service.LibraryTtsController.speakRawText(
                                                    context = context,
                                                    itemId = "adhkar_pdua_${dua.id}",
                                                    title = dua.title,
                                                    text = dua.text
                                                )
                                            },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "استماع", tint = IslamicGreenPrimary)
                                        }
                                        IconButton(
                                            onClick = { onShareAsCard(dua.text, dua.title) },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(Icons.Filled.Image, contentDescription = "تصميم بطاقة", tint = IslamicGoldDark)
                                        }
                                        IconButton(
                                            onClick = {
                                                userPrefs.deletePersonalDua(dua.id)
                                                Toast.makeText(context, "تم حذف الدعاء", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                                Text(
                                    text = dua.text,
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 19.sp,
                                    lineHeight = 30.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            } else {

            // Dhikr Items
            items(currentDhikrs) { dhikr ->
                val remaining = countsMap[dhikr.id] ?: dhikr.count
                val isCompleted = remaining == 0

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dhikr_card_${dhikr.id}"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCompleted) IslamicGreenLight.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface
                    ),
                    border = if (isCompleted) CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(IslamicGreenPrimary)) else null
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        // Top row with source tag & share/copy icons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isSearching) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = dhikr.category.title,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Surface(
                                    color = IslamicGreenLight,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = dhikr.reference,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = IslamicGreenPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))

                            Row {
                                val dhikrTtsId = "adhkar_item_${dhikr.id}"
                                val isThisSpeaking = ttsState.activeItemId == dhikrTtsId && ttsState.isSpeaking
                                IconButton(
                                    onClick = {
                                        if (isThisSpeaking) {
                                            com.example.service.LibraryTtsController.stop()
                                        } else {
                                            com.example.service.LibraryTtsController.speakRawText(
                                                context = context,
                                                itemId = dhikrTtsId,
                                                title = dhikr.category.title,
                                                text = dhikr.text
                                            )
                                        }
                                    },
                                    modifier = Modifier.size(44.dp).testTag("dhikr_speak_btn_${dhikr.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isThisSpeaking) Icons.Filled.StopCircle else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = if (isThisSpeaking) "إيقاف القراءة" else "استماع صوتي للذكر",
                                        tint = if (isThisSpeaking) IslamicGoldPrimary else IslamicGreenPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { copyToClipboard(dhikr.text) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.ContentCopy,
                                        contentDescription = "نسخ",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        onShareAsCard(dhikr.text, "${dhikr.category.title} • ${dhikr.reference}")
                                    },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Image,
                                        contentDescription = "تصميم بطاقة",
                                        tint = IslamicGoldDark,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { shareDhikr(dhikr) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Share,
                                        contentDescription = "مشاركة",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Dhikr Arabic Text
                        Text(
                            text = dhikr.text,
                            fontFamily = AmiriFontFamily,
                            fontSize = 20.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Right,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Virtue box
                        Surface(
                            color = IslamicGoldLight,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Filled.Lightbulb,
                                    contentDescription = null,
                                    tint = IslamicGoldPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = dhikr.virtue,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = IslamicGoldDark
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Counter Button
                        Button(
                            onClick = { onDhikrTap(dhikr) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("dhikr_counter_button_${dhikr.id}"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isCompleted) IslamicGreenPrimary else MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            if (isCompleted) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("تم إكمال الذكر بحمد الله", color = Color.White, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Filled.TouchApp, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "اضغط للعد: بقي $remaining من ${dhikr.count}",
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }
            }

            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showAddPersonalDuaDialog && userPrefs != null) {
        var duaTitle by remember { mutableStateOf("") }
        var duaText by remember { mutableStateOf("") }
        var duaCategory by remember { mutableStateOf("لنفسي") }
        val categories = listOf("لنفسي", "لوالديّ", "لأهلي وأبنائي", "للرزق والبركة", "للشفاء والعافية", "للمسلمين")

        AlertDialog(
            onDismissRequest = { showAddPersonalDuaDialog = false },
            title = { Text("إضافة دعاء خاص", fontWeight = FontWeight.Bold, color = IslamicGreenPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = duaTitle,
                        onValueChange = { duaTitle = it },
                        label = { Text("عنوان الدعاء (مثلاً: دعاء التوفيق)", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("personal_dua_title_input")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categories) { cat ->
                            FilterChip(
                                selected = duaCategory == cat,
                                onClick = { duaCategory = cat },
                                label = { Text(cat, fontSize = 11.5.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = duaText,
                        onValueChange = { duaText = it },
                        label = { Text("نص الدعاء...", fontSize = 12.sp) },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("personal_dua_text_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (duaText.isNotBlank()) {
                            userPrefs.addPersonalDua(duaTitle, duaText, duaCategory)
                            Toast.makeText(context, "تم حفظ دعائك الخاص بنجاح ✨", Toast.LENGTH_SHORT).show()
                            showAddPersonalDuaDialog = false
                        }
                    },
                    enabled = duaText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                    modifier = Modifier.testTag("save_personal_dua_btn")
                ) {
                    Text("حفظ الدعاء", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPersonalDuaDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}
