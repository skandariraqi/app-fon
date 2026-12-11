package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.service.PrayerReminderScheduler
import com.example.service.PrayerTimeCalculator
import com.example.service.UserPreferencesRepository
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.SadafTheme

/**
 * First-run 3-step serene Arabic onboarding experience for brand-new «سَدْف» users:
 *  Step 0: Welcome & City / Auto-GPS selection for accurate Prayer Times & Hijri Imsakiya
 *  Step 1: Prayer Athan & Daily Adhkar Notifications setup
 *  Step 2: Monthly Khatmah Goal selection & ready to launch
 */
@Composable
fun SadafOnboardingScreen(
    userPrefs: UserPreferencesRepository,
    onRequestGpsLocation: () -> Unit,
    onCompleted: () -> Unit
) {
    val context = LocalContext.current
    val settings by userPrefs.settings.collectAsState()
    var step by remember { mutableIntStateOf(0) }
    var selectedCityId by remember { mutableStateOf(settings.selectedCityId) }
    var useAutoGps by remember { mutableStateOf(settings.useAutoLocation) }
    var enablePrayerNotifs by remember { mutableStateOf(settings.prayerNotifications) }
    var enableAdhkarNotifs by remember { mutableStateOf(settings.morningAdhkarReminder) }
    var khatmahDays by remember { mutableIntStateOf(settings.khatmahDays) }

    val quickCities = remember {
        val preferredIds = listOf("baghdad", "makkah", "madinah", "riyadh", "cairo", "amman", "basra", "erbil", "dubai", "kuwait")
        val byId = PrayerTimeCalculator.predefinedCities.associateBy { it.id }
        preferredIds.mapNotNull { byId[it] }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* preference already saved */ }

    fun finishOnboarding() {
        userPrefs.setUseAutoLocation(useAutoGps)
        if (!useAutoGps) {
            userPrefs.setSelectedCity(selectedCityId)
        } else {
            onRequestGpsLocation()
        }
        userPrefs.setPrayerNotifications(enablePrayerNotifs)
        userPrefs.setMorningReminder(enableAdhkarNotifs)
        userPrefs.setEveningReminder(enableAdhkarNotifs)
        userPrefs.setKhatmahDays(khatmahDays)
        userPrefs.markOnboardingCompleted()
        PrayerReminderScheduler.scheduleAllReminders(context)
        onCompleted()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("sadaf_onboarding_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 620.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Step dots + Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0..2) {
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(if (step == i) 26.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (step == i) IslamicGreenPrimary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }
                TextButton(
                    onClick = {
                        userPrefs.markOnboardingCompleted()
                        onCompleted()
                    },
                    modifier = Modifier.testTag("onboarding_skip_btn")
                ) {
                    Text(
                        text = "تخطي",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Middle content
            AnimatedContent(
                targetState = step,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "onboarding_step_anim"
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (currentStep) {
                        0 -> {
                            // Hero emblem
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                SadafTheme.colors.heroGradientStart,
                                                SadafTheme.colors.heroGradientEnd
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.sadaf_icon_foreground),
                                    contentDescription = "شعار سَدْف",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(84.dp)
                                )
                            }
                            Text(
                                text = "أهلاً بك في «سَدْف»",
                                fontFamily = AmiriFontFamily,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGreenPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "رفيقك المجاني والخالي من الإعلانات للقرآن، التجويد، التقويم الهجري، ومواقيت الصلاة.\nاختر مدينتك لضبط مواقيت الأذان بدقة:",
                                fontSize = 13.5.sp,
                                lineHeight = 22.sp,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            // Auto GPS option
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { useAutoGps = true }
                                    .testTag("onboarding_gps_card"),
                                shape = RoundedCornerShape(16.dp),
                                color = if (useAutoGps) IslamicGreenLight else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (useAutoGps) 1.5.dp else 1.dp,
                                    color = if (useAutoGps) IslamicGreenPrimary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.MyLocation,
                                        contentDescription = null,
                                        tint = IslamicGreenPrimary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "تحديد موقعي تلقائياً (GPS)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            "يحسب المواقيت والقبلة وأقرب المساجد تلقائياً",
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    RadioButton(selected = useAutoGps, onClick = { useAutoGps = true })
                                }
                            }

                            Text(
                                text = "أو اختر مدينتك يدوياً:",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            )

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(quickCities, key = { it.id }) { city ->
                                    val selected = !useAutoGps && selectedCityId == city.id
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                useAutoGps = false
                                                selectedCityId = city.id
                                            },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) IslamicGreenPrimary else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) IslamicGreenPrimary else MaterialTheme.colorScheme.outlineVariant
                                        )
                                    ) {
                                        Text(
                                            text = city.nameArabic,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 11.dp, horizontal = 8.dp)
                                        )
                                    }
                                }
                            }
                        }

                        1 -> {
                            Surface(
                                shape = CircleShape,
                                color = IslamicGoldLight,
                                modifier = Modifier.size(78.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.NotificationsActive,
                                        contentDescription = null,
                                        tint = IslamicGoldPrimary,
                                        modifier = Modifier.size(38.dp)
                                    )
                                }
                            }
                            Text(
                                text = "تنبيهات الأذان والأذكار",
                                fontFamily = AmiriFontFamily,
                                fontSize = 27.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGreenPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "اضبط تذكيراتك الإيمانية اليومية ويمكنك تعديلها أو إيقافها في أي وقت من الإعدادات.",
                                fontSize = 13.5.sp,
                                lineHeight = 22.sp,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OnboardingToggleCard(
                                icon = Icons.Filled.VolumeUp,
                                title = "تنبيهات مواقيت الصلاة والأذان",
                                subtitle = "إشعارات دقيقة عند دخول وقت كل صلاة وقبلها بـ 10 دقائق",
                                checked = enablePrayerNotifs,
                                onCheckedChange = { enablePrayerNotifs = it }
                            )
                            OnboardingToggleCard(
                                icon = Icons.Filled.WbSunny,
                                title = "أذكار الصباح والمساء وسورة الكهف",
                                subtitle = "تذكير لطيف بأوراد اليوم والليلة وصيام الاثنين والخميس والأيام البيض",
                                checked = enableAdhkarNotifs,
                                onCheckedChange = { enableAdhkarNotifs = it }
                            )

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted) {
                                    OutlinedButton(
                                        onClick = {
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("السماح بإرسال إشعارات الأذان", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        else -> {
                            Surface(
                                shape = CircleShape,
                                color = IslamicGreenLight,
                                modifier = Modifier.size(78.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.AutoStories,
                                        contentDescription = null,
                                        tint = IslamicGreenPrimary,
                                        modifier = Modifier.size(38.dp)
                                    )
                                }
                            }
                            Text(
                                text = "حدّد هدف ختمتك القرآنية",
                                fontFamily = AmiriFontFamily,
                                fontSize = 27.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGreenPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "سيحسب «سَدْف» لك وردك اليومي من صفحات المصحف تلقائياً ويتابع إنجازك دون الحاجة لإنترنت.",
                                fontSize = 13.5.sp,
                                lineHeight = 22.sp,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            val plans = listOf(
                                Triple(15, "ختمة سريعة (15 يوماً)", "40 صفحة يومياً — 8 صفحات بعد كل صلاة"),
                                Triple(30, "ختمة شهرية متوازنة (30 يوماً)", "20 صفحة يومياً — 4 صفحات بعد كل صلاة"),
                                Triple(60, "ختمة هادئة مع التدبر (60 يوماً)", "10 صفحات يومياً — صفحتان بعد كل صلاة")
                            )
                            plans.forEach { (days, title, desc) ->
                                val isSel = khatmahDays == days
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { khatmahDays = days },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSel) IslamicGreenLight else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        if (isSel) 1.5.dp else 1.dp,
                                        if (isSel) IslamicGreenPrimary else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Text(
                                                desc,
                                                fontSize = 11.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        RadioButton(selected = isSel, onClick = { khatmahDays = days })
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Navigation Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        modifier = Modifier
                            .weight(0.38f)
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("السابق", fontWeight = FontWeight.Bold)
                    }
                }
                Button(
                    onClick = {
                        if (step < 2) {
                            step += 1
                        } else {
                            finishOnboarding()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("onboarding_next_btn"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Text(
                        text = if (step < 2) "التالي" else "ابدأ رحلتك مع سَدْف",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingToggleCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = IslamicGreenPrimary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                Text(
                    subtitle,
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
