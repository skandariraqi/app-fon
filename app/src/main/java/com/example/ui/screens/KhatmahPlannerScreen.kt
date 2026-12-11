package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.service.UserPreferencesRepository
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KhatmahPlannerScreen(
    userPrefs: UserPreferencesRepository,
    onOpenSurahPage: (Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val settings by userPrefs.settings.collectAsState()

    var selectedDays by remember { mutableIntStateOf(settings.khatmahDays) }
    LaunchedEffect(settings.khatmahDays) {
        selectedDays = settings.khatmahDays
    }
    var strategyMode by rememberSaveable { mutableStateOf("prayers") } // "prayers" or "single"
    var showResetDialog by remember { mutableStateOf(false) }
    var showKhatmahDuaDialog by remember { mutableStateOf(false) }

    // Persisted completed prayers today across navigation & restarts
    val prayersChecked = settings.khatmahDailyPrayersDone

    val currentPage = settings.bookmark?.pageNumber ?: 1
    val pagesReadTotal = maxOf(settings.khatmahPagesRead, currentPage)
    val totalQuranPages = 604

    val progressFraction = (pagesReadTotal.toFloat() / totalQuranPages).coerceIn(0f, 1f)
    val percentage = (progressFraction * 100).toInt()
    val pagesRemaining = (totalQuranPages - pagesReadTotal).coerceAtLeast(0)

    val dailyQuotaPages = ceil(totalQuranPages.toDouble() / selectedDays).toInt()
    val perPrayerPages = ceil(dailyQuotaPages.toDouble() / 5).toInt()

    val targetDateFormatted = remember(selectedDays, pagesRemaining) {
        val daysNeeded = ceil(pagesRemaining.toDouble() / dailyQuotaPages).toInt()
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, daysNeeded)
        val sdf = SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar"))
        sdf.format(cal.time)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "مخطط ختمة القرآن الذكي",
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("khatmah_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showKhatmahDuaDialog = true },
                        modifier = Modifier.testTag("khatmah_top_dua_btn")
                    ) {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = "دعاء ختم القرآن الكريم",
                            tint = IslamicGoldPrimary
                        )
                    }
                    IconButton(
                        onClick = { showResetDialog = true },
                        modifier = Modifier.testTag("reset_khatmah_btn")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = "بدء ختمة جديدة")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(4.dp))

                // Progress Banner Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = IslamicGreenPrimary)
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
                                    text = "إنجاز الختمة الحالية",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "قرأت $pagesReadTotal من 604 صفحة",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = IslamicGoldPrimary
                            ) {
                                Text(
                                    text = "$percentage%",
                                    color = Color.Black,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        LinearProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(9.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = IslamicGoldPrimary,
                            trackColor = Color.White.copy(alpha = 0.25f)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "المتبقي: $pagesRemaining صفحة",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "الختم المتوقع: $targetDateFormatted",
                                color = Color(0xFFFDE68A),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Guided Seasonal Challenges & Sunnah Daily/Weekly Wirds
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("khatmah_seasonal_challenges_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "ختمات موجّهة وأوراد نبوية سريعة:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = IslamicGreenPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    selectedDays = 30
                                    userPrefs.setKhatmahDays(30)
                                    Toast.makeText(context, "تم تفعيل خطة ختمة رمضان (جزء يومياً لمدة ٣٠ يوماً) 🌙", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Text("ختمة رمضان (٣٠ يوم)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = {
                                    selectedDays = 10
                                    userPrefs.setKhatmahDays(10)
                                    Toast.makeText(context, "تم تفعيل تحدي العشر الأواخر (٣ أجزاء يومياً) ✨", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Text("العشر الأواخر (١٠ أيام)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                        HorizontalDivider()
                        val quickWirds = listOf(
                            Triple("ورد سورة الكهف (يوم الجمعة)", "نور ما بين الجمعتين • ص ٢٩٣", 293),
                            Triple("ورد سورة الملك (قبل النوم)", "المنجية المانعة من عذاب القبر • ص ٥٦٢", 562),
                            Triple("آية الكرسي وخواتيم البقرة", "التحصين الليلي وكفاية المؤمن • ص ٤٢", 42)
                        )
                        quickWirds.forEach { (title, sub, targetPage) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = IslamicGoldLight.copy(alpha = 0.42f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenSurahPage(targetPage) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = IslamicGreenPrimary)
                                        Text(sub, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Icon(Icons.Filled.MenuBook, contentDescription = "فتح الورد", tint = IslamicGreenPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Choose Khatmah Duration Period
            item {
                Text(
                    text = "حدد المدة الزمنية للختمة:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))

                val durationOptions = listOf(
                    Triple(10, "10 أيام", "60 صفحة/يوم"),
                    Triple(15, "15 يوماً", "40 صفحة/يوم"),
                    Triple(30, "شهر (30 يوماً)", "20 صفحة (جزء/يوم)"),
                    Triple(60, "شهران (60 يوماً)", "10 صفحات (حزب/يوم)")
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    durationOptions.forEach { (days, label, detail) ->
                        val isSelected = selectedDays == days
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedDays = days
                                    userPrefs.setKhatmahDays(days)
                                    Toast.makeText(context, "تم ضبط الخطة: ختمة خلال $label", Toast.LENGTH_SHORT).show()
                                },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) IslamicGreenLight else MaterialTheme.colorScheme.surface
                            ),
                            border = if (isSelected) CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(IslamicGreenPrimary)) else null
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = {
                                            selectedDays = days
                                            userPrefs.setKhatmahDays(days)
                                        },
                                        colors = RadioButtonDefaults.colors(selectedColor = IslamicGreenPrimary)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text(
                                            text = label,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = detail,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (isSelected) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = IslamicGreenPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // Daily Distribution Strategy (Prayers vs Single)
            item {
                Text(
                    text = "خطة ورد اليوم ($dailyQuotaPages صفحة):",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = strategyMode == "prayers",
                        onClick = { strategyMode = "prayers" },
                        label = {
                            Text(
                                text = "دبر الصلوات ($perPrayerPages ص)",
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IslamicGreenLight,
                            selectedLabelColor = IslamicGreenPrimary
                        )
                    )
                    FilterChip(
                        selected = strategyMode == "single",
                        onClick = { strategyMode = "single" },
                        label = {
                            Text(
                                text = "ورد متصل ($dailyQuotaPages ص)",
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IslamicGreenLight,
                            selectedLabelColor = IslamicGreenPrimary
                        )
                    )
                }
            }

            // Daily Prayer Check-Off List (if strategy is prayers)
            if (strategyMode == "prayers") {
                item {
                    val prayerNames = listOf(
                        "الفجر" to "دبر صلاة الفجر",
                        "الظهر" to "دبر صلاة الظهر",
                        "العصر" to "دبر صلاة العصر",
                        "المغرب" to "دبر صلاة المغرب",
                        "العشاء" to "دبر صلاة العشاء"
                    )

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            prayerNames.forEach { (name, label) ->
                                val isChecked = name in prayersChecked
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val nowChecked = userPrefs.toggleKhatmahPrayerDone(name)
                                            if (nowChecked) {
                                                userPrefs.recordPagesRead(perPrayerPages)
                                            }
                                        }
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                if (checked != isChecked) {
                                                    val nowChecked = userPrefs.toggleKhatmahPrayerDone(name)
                                                    if (nowChecked) userPrefs.recordPagesRead(perPrayerPages)
                                                }
                                            },
                                            colors = CheckboxDefaults.colors(checkedColor = IslamicGreenPrimary)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column {
                                            Text(
                                                text = label,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = if (isChecked) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "مقدار $perPrayerPages صفحات",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    if (isChecked) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = IslamicGreenLight
                                        ) {
                                            Text(
                                                text = "أُنجز بحمد الله ✓",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = IslamicGreenPrimary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                Divider(color = MaterialTheme.colorScheme.surfaceVariant)
                            }
                        }
                    }
                }
            }

            // Quick Open Quran Reader Button
            item {
                Button(
                    onClick = { onOpenSurahPage(currentPage) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("khatmah_open_mushaf_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Icon(Icons.Filled.AutoStories, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "فتح المصحف عند صفحة $currentPage ومتابعة التلاوة",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                FilledTonalButton(
                    onClick = { showKhatmahDuaDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("khatmah_planner_dua_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = IslamicGoldLight,
                        contentColor = Color(0xFF78350F)
                    )
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "قراءة دعاء ختم القرآن الكريم",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showKhatmahDuaDialog) {
        KhatmahDuaDialog(onDismiss = { showKhatmahDuaDialog = false })
    }

    // Reset Confirmation Dialog
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("بدء ختمة قرآنية جديدة؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم تصفير عدد الصفحات المقروءة في الختمة لتبدأ ختمة مباركة جديدة من الصفحة الأولى.") },
            confirmButton = {
                Button(
                    onClick = {
                        userPrefs.resetKhatmahProgress()
                        showResetDialog = false
                        Toast.makeText(context, "تمت إعادة ضبط الختمة بنجاح، تقبل الله منا ومنكم", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("نعم، ابدأ ختمة جديدة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}
