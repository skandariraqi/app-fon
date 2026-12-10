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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
    userPrefs: com.example.service.UserPreferencesRepository? = null,
    onShareAsCard: (text: String, source: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val view = LocalView.current
    var selectedCategory by remember { mutableStateOf(initialCategory) }
    LaunchedEffect(initialCategory) {
        selectedCategory = initialCategory
    }
    var searchQuery by remember { mutableStateOf("") }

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
                        text = "حصن المسلم والأذكار",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                },
                actions = {
                    if (!isSearching) {
                        IconButton(
                            onClick = {
                                // Reset ONLY current category counts (never across other categories during search)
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
                    // Categories Row
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(AdhkarCategory.values()) { category ->
                            val isSelected = selectedCategory == category
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCategory = category },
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

                Spacer(modifier = Modifier.height(10.dp))

                // Progress Bar Card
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
                                IconButton(
                                    onClick = { copyToClipboard(dhikr.text) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.ContentCopy,
                                        contentDescription = "نسخ",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        onShareAsCard(dhikr.text, "${dhikr.category.title} • ${dhikr.reference}")
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Image,
                                        contentDescription = "تصميم بطاقة",
                                        tint = IslamicGoldDark,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { shareDhikr(dhikr) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Share,
                                        contentDescription = "مشاركة",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp)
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

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
