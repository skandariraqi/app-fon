package com.example.ui.screens

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.UserPreferencesRepository
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasbeehScreen(
    userPrefs: UserPreferencesRepository
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val settings by userPrefs.settings.collectAsState()

    var showCustomDhikrDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var isPressed by remember { mutableStateOf(false) }

    val vibrator = remember {
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    val presetDhikrs = listOf(
        "أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ وَأَتُوبُ إِلَيْهِ",
        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ ، سُبْحَانَ اللَّهِ الْعَظِيمِ",
        "سُبْحَانَ اللَّهِ",
        "الْحَمْدُ لِلَّهِ",
        "اللَّهُ أَكْبَرُ",
        "لاَ إِلَهَ إِلاَّ اللَّهُ وَحْدَهُ لاَ شَرِيكَ لَهُ",
        "لاَ حَوْلَ وَلاَ قُوَّةَ إِلاَّ بِاللَّهِ الْعَلِيِّ الْعَظِيمِ",
        "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ",
        "سَيِّدُ الاسْتِغْفَارِ: اللَّهُمَّ أَنْتَ رَبِّي لاَ إِلَهَ إِلاَّ أَنْتَ"
    )

    val targetOptions = listOf(33, 100, 1000, 0) // 0 means open/infinite

    val animatedScale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1.0f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label = "bead_pulse"
    )

    fun onCounterTap() {
        val isGoalReached = settings.tasbihTarget > 0 && (settings.tasbihCount + 1) % settings.tasbihTarget == 0
        if (settings.tasbihSound) {
            view.playSoundEffect(SoundEffectConstants.CLICK)
        }
        // Trigger haptics
        if (settings.tasbihVibration || (isGoalReached && settings.tasbihMilestoneVibration)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val duration = if (isGoalReached && settings.tasbihMilestoneVibration) 120L else 30L
                vibrator?.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            }
        }
        userPrefs.incrementTasbih()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "مسبحة الاستغفار والذكر",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                },
                actions = {
                    // Vibration toggle
                    IconButton(
                        onClick = { userPrefs.toggleTasbihVibration(!settings.tasbihVibration) },
                        modifier = Modifier.testTag("tasbih_vibrate_toggle")
                    ) {
                        Icon(
                            imageVector = if (settings.tasbihVibration) Icons.Filled.Vibration else Icons.Filled.Smartphone,
                            contentDescription = "الاهتزاز",
                            tint = if (settings.tasbihVibration) IslamicGoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Reset button
                    IconButton(
                        onClick = { showResetDialog = true },
                        modifier = Modifier.testTag("tasbih_reset_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "تصفير العداد")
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
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(4.dp))

                // Dhikr Horizontal Selector Chips
                Text(
                    text = "اختر صيغة الاستغفار أو الذكر:",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(presetDhikrs) { dhikr ->
                        val isSelected = settings.currentDhikr == dhikr
                        FilterChip(
                            selected = isSelected,
                            onClick = { userPrefs.setCurrentDhikr(dhikr) },
                            label = {
                                Text(
                                    text = dhikr.take(24) + if (dhikr.length > 24) "..." else "",
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IslamicGreenLight,
                                selectedLabelColor = IslamicGreenPrimary
                            )
                        )
                    }

                    item {
                        AssistChip(
                            onClick = { showCustomDhikrDialog = true },
                            label = { Text("+ إضافة ذكر مخصص") }
                        )
                    }
                }
            }

            // Current Selected Dhikr Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(IslamicGreenPrimary, IslamicGoldPrimary)))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "﴿فَقُلْتُ اسْتَغْفِرُوا رَبَّكُمْ إِنَّهُ كَانَ غَفَّارًا﴾",
                            fontSize = 12.sp,
                            color = IslamicGoldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = settings.currentDhikr,
                            fontFamily = AmiriFontFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = IslamicGreenPrimary,
                            textAlign = TextAlign.Center,
                            lineHeight = 28.sp
                        )
                    }
                }
            }

            // Target Selector Chips (33, 100, 1000, Open)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الهدف:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        softWrap = false
                    )

                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(targetOptions) { target ->
                            val isSelected = settings.tasbihTarget == target
                            val label = if (target == 0) "حر" else "$target"
                            FilterChip(
                                selected = isSelected,
                                onClick = { userPrefs.setTasbihTarget(target) },
                                label = { Text(label, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("target_chip_$target")
                            )
                        }
                    }
                }
            }

            // Big Interactive Digital Bead Button
            item {
                Spacer(modifier = Modifier.height(10.dp))

                val target = settings.tasbihTarget
                val count = settings.tasbihCount
                val progressFraction = if (target > 0) ((count % target).toFloat() / target.toFloat()).coerceIn(0f, 1f) else 1f

                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .scale(animatedScale)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF156E4E), IslamicGreenPrimary, Color(0xFF072719))
                            )
                        )
                        .border(6.dp, IslamicGoldPrimary, CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                onCounterTap()
                                scope.launch {
                                    isPressed = true
                                    delay(90)
                                    isPressed = false
                                }
                            }
                        )
                        .testTag("tasbih_main_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "$count",
                            color = Color.White,
                            fontSize = 58.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AmiriFontFamily
                        )

                        if (target > 0) {
                            Text(
                                text = "من أصل $target",
                                color = IslamicGoldLight,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            Text(
                                text = "ذكر مفتوح",
                                color = IslamicGoldLight,
                                fontSize = 14.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "اضغط للتسبيح",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Statistics Row: Today's count & Lifetime Total
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "استغفار اليوم",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${settings.tasbihDailyCount}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = IslamicGreenPrimary
                            )
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "الإجمالي الكلي",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${settings.tasbihLifetimeCount}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = IslamicGoldPrimary
                            )
                        }
                    }
                }
            }

            // Weekly Dhikr Activity & Badges Card
            item {
                val weeklyHistory = settings.tasbihWeeklyHistory.ifEmpty {
                    listOf("اليوم" to settings.tasbihDailyCount)
                }
                val lifetime = settings.tasbihLifetimeCount
                val maxBar = (weeklyHistory.maxOfOrNull { it.second } ?: 0).coerceAtLeast(33).toFloat()

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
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
                            Text(
                                text = "نشاط الأسبوع ووسام الذاكرين",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = IslamicGreenPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = IslamicGoldLight
                            ) {
                                Text(
                                    text = if (lifetime >= 1000) "🏆 ذاكر متميز" else "🌿 في بداية الطريق",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IslamicGoldDark,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Genuine Recorded 7-Day Bar Chart
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(92.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            weeklyHistory.forEachIndexed { idx, (dayLabel, recordedCount) ->
                                val isToday = idx == weeklyHistory.lastIndex
                                val heightFraction = if (recordedCount == 0) 0.08f else (recordedCount.toFloat() / maxBar).coerceIn(0.15f, 1f)

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "$recordedCount",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isToday) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(16.dp)
                                            .fillMaxHeight(heightFraction)
                                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                            .background(
                                                when {
                                                    isToday -> IslamicGreenPrimary
                                                    recordedCount > 0 -> IslamicGoldPrimary.copy(alpha = 0.7f)
                                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                                }
                                            )
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = dayLabel.take(5),
                                        fontSize = 10.sp,
                                        color = if (isToday) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Divider()
                        Spacer(modifier = Modifier.height(10.dp))

                        // Badges Row (scrollable on narrow phones)
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                BadgePill(
                                    label = "100 استغفار",
                                    isUnlocked = lifetime >= 100,
                                    icon = Icons.Filled.Star
                                )
                            }
                            item {
                                BadgePill(
                                    label = "500 تسبيحة",
                                    isUnlocked = lifetime >= 500,
                                    icon = Icons.Filled.MilitaryTech
                                )
                            }
                            item {
                                BadgePill(
                                    label = "1,000 ذكر",
                                    isUnlocked = lifetime >= 1000,
                                    icon = Icons.Filled.WorkspacePremium
                                )
                            }
                        }
                    }
                }
            }

            // Virtues of Istighfar Collapsible Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = IslamicGreenLight)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = IslamicGoldPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ثمرات وكنوز الاستغفار",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = IslamicGreenPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "• «من لزم الاستغفار جعل الله له من كل هم فرجاً، ومن كل ضيق مخرجاً، ورزقه من حيث لا يحتسب»\n• سبب رئيسي لغيث السماء وبركة الأموال والبنين وتفريج الكروب.\n• طمأنينة القلب وانشراح الصدر وطرد وساوس الشيطان.",
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Custom Dhikr Dialog
    if (showCustomDhikrDialog) {
        var customInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCustomDhikrDialog = false },
            title = { Text("أدخل صيغة ذكر مخصصة", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = customInput,
                    onValueChange = { customInput = it },
                    placeholder = { Text("مثال: رَبِّ اغْفِرْ لِي وَتُبْ عَلَيَّ...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_dhikr_input"),
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (customInput.isNotBlank()) {
                            userPrefs.setCurrentDhikr(customInput.trim())
                            showCustomDhikrDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Text("حفظ والبدء")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDhikrDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Reset Confirmation Dialog
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("تصفير العداد", fontWeight = FontWeight.Bold) },
            text = { Text("هل ترغب في إعادة ضبط العداد الحالي إلى الصفر؟") },
            confirmButton = {
                Button(
                    onClick = {
                        userPrefs.resetTasbihCount()
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("نعم، صفّر العداد")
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

@Composable
fun BadgePill(
    label: String,
    isUnlocked: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isUnlocked) IslamicGoldLight else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isUnlocked) IslamicGoldDark else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (isUnlocked) FontWeight.Bold else FontWeight.Normal,
                color = if (isUnlocked) IslamicGoldDark else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
