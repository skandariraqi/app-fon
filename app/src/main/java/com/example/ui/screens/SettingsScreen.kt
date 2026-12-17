package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.AsrMadhab
import com.example.service.AthanData
import com.example.service.AthanPlayerController
import com.example.service.LocationHelper
import com.example.service.PrayerCalculationMethod
import com.example.service.PrayerTimeCalculator
import com.example.BuildConfig
import com.example.service.SadafAdminRepository
import com.example.service.SadafRemoteConfigStore
import com.example.service.SadafUpdateChecker
import com.example.service.SadafUpdateState
import com.example.service.UserPreferencesRepository
import com.example.service.safeAuthStateFlow
import com.example.service.safeFirebaseAuthOrNull
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    userPrefs: UserPreferencesRepository,
    onOpenOfflineDownloads: () -> Unit = {},
    onOpenSupportSadaf: () -> Unit = {},
    onOpenAdminConsole: () -> Unit = {},
    onOpenAdminSocialChannels: () -> Unit = onOpenAdminConsole,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by userPrefs.settings.collectAsState()
    val supportConfig by SadafRemoteConfigStore.supportConfig.collectAsState()
    val socialChannels by SadafRemoteConfigStore.socialChannels.collectAsState()
    val updateState by SadafUpdateChecker.updateState.collectAsState()
    val athanController = remember { AthanPlayerController.getInstance() }
    val isAthanPlaying by athanController.isPlaying.collectAsState()
    val activeMuadhin by athanController.currentMuadhin.collectAsState()

    val authUser by remember(context) { safeAuthStateFlow(context) }
        .collectAsState(initial = safeFirebaseAuthOrNull(context)?.currentUser)
    var isAdminUser by remember(authUser?.uid) {
        mutableStateOf(SadafAdminRepository.isOwnerAdminEmail(authUser?.email))
    }
    LaunchedEffect(authUser?.uid) {
        if (authUser == null || safeFirebaseAuthOrNull(context) == null) {
            isAdminUser = false
        } else if (SadafAdminRepository.isOwnerAdminEmail(authUser?.email)) {
            isAdminUser = true
        } else {
            val repo = runCatching { SadafAdminRepository(context.applicationContext) }.getOrNull()
            isAdminUser = repo?.verifyIsAdmin(authUser) == true
        }
    }

    var showAboutDialog by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showDuaDialog by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var feedbackText by remember { mutableStateOf("") }
    var showResetKhatmahDialog by remember { mutableStateOf(false) }
    var showResetTasbihDialog by remember { mutableStateOf(false) }
    var showCityDialog by remember { mutableStateOf(false) }
    var showMethodDialog by remember { mutableStateOf(false) }
    var showMuadhinDialog by remember { mutableStateOf(false) }
    var isDetectingGps by remember { mutableStateOf(false) }

    val currentCity = remember(
        settings.selectedCityId,
        settings.useAutoLocation,
        settings.autoLocationName,
        settings.autoLocationLat,
        settings.autoLocationLon
    ) {
        userPrefs.resolveActiveCity(settings)
    }

    val requestedMethod = remember(settings.calculationMethodId) {
        PrayerCalculationMethod.fromId(settings.calculationMethodId)
    }
    val effectiveMethod = remember(currentCity, requestedMethod) {
        PrayerTimeCalculator.resolveMethodForCity(currentCity, requestedMethod)
    }
    val asrMadhab = remember(settings.asrMadhabId) {
        AsrMadhab.fromId(settings.asrMadhabId)
    }

    fun detectGpsInSettings() {
        if (isDetectingGps) return
        scope.launch {
            isDetectingGps = true
            val resolved = LocationHelper.detectAndResolveLocation(context)
            isDetectingGps = false
            if (resolved != null) {
                userPrefs.saveAutoDetectedLocation(resolved)
                Toast.makeText(
                    context,
                    "تم تحديد موقعك: ${resolved.displayTitle} (${resolved.countryName}) 📍",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(context, "تعذر جلب إشارة GPS، يمكنك اختيار محافظتك من القائمة", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            detectGpsInSettings()
        } else {
            Toast.makeText(context, "يمكنك اختيار المحافظة يدوياً من القائمة", Toast.LENGTH_SHORT).show()
        }
    }

    val currentMuadhin = remember(settings.selectedMuadhinId) {
        AthanData.getMuadhin(settings.selectedMuadhinId)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val json = com.example.service.LocalBackupManager.buildBackupJson(userPrefs)
            val saved = com.example.service.LocalBackupManager.writeToUri(context, uri, json)
            Toast.makeText(
                context,
                if (saved) "تم تصدير النسخة الاحتياطية بنجاح على جهازك ✅" else "تعذر حفظ ملف النسخة الاحتياطية",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = com.example.service.LocalBackupManager.readFromUri(context, uri)
            if (raw.isNullOrBlank()) {
                Toast.makeText(context, "تعذر قراءة الملف المختار", Toast.LENGTH_LONG).show()
            } else {
                val res = com.example.service.LocalBackupManager.restoreFromBackupJson(raw, userPrefs)
                Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "الإعدادات والضبط",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("settings_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }

            // 0. Cloud Sync & Offline Storage
            item {
                SettingsSectionHeader(title = "المزامنة السحابية والتخزين المحلي", icon = Icons.Filled.CloudSync)
                Spacer(modifier = Modifier.height(8.dp))
                CloudSyncAccountSection(userPrefs = userPrefs)
                if (isAdminUser) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenAdminConsole() }
                            .testTag("settings_admin_console_card"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = IslamicGreenLight),
                        border = androidx.compose.foundation.BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = IslamicGreenPrimary,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.AdminPanelSettings,
                                        contentDescription = "لوحة الإدارة",
                                        tint = Color.White
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "لوحة إدارة تطبيق سَدْف",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.5.sp,
                                        color = IslamicGreenPrimary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = IslamicGoldPrimary
                                    ) {
                                        Text(
                                            "مشرف",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    "إدارة الإعلانات والميزات والمكتبة العلمية وبنك الأسئلة عن بُعد",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                Icons.Filled.ChevronLeft,
                                contentDescription = null,
                                tint = IslamicGreenPrimary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenOfflineDownloads() }
                        .testTag("settings_offline_downloads_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = IslamicGoldLight,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = IslamicGoldDark)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("إدارة التحميل دون إنترنت", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(
                                "تحميل صفحات المصحف حسب الأجزاء وتلاوات السور للاستخدام بدون اتصال",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Filled.ChevronLeft, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_local_json_backup_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = IslamicGreenLight,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.SaveAlt, contentDescription = null, tint = IslamicGreenPrimary)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("النسخ الاحتياطي المحلي (ملف JSON)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    "تصدير واستعادة حفظك وعلامات الأخطاء والفواصل والختمة والخواطر بدون إنترنت",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    exportBackupLauncher.launch(
                                        com.example.service.LocalBackupManager.suggestedFileName()
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_export_json_btn")
                            ) {
                                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تصدير نسخة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_import_json_btn")
                            ) {
                                Icon(Icons.Filled.DownloadForOffline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("استعادة ملف", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 1. Theme & Appearance
            item {
                SettingsSectionHeader(title = "المظهر وثيم التطبيق", icon = Icons.Filled.Palette)
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "وضع الإضاءة (السمة):",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        // 3 Theme Modes: Light / Dark / System
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeModeButton(
                                label = "الصباحي (فاتح)",
                                icon = Icons.Filled.LightMode,
                                isSelected = settings.themeMode == "light",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    userPrefs.setThemeMode("light")
                                    Toast.makeText(context, "تم تفعيل الوضع الصباحي الفاتح ☀️", Toast.LENGTH_SHORT).show()
                                }
                            )

                            ThemeModeButton(
                                label = "المسائي (داكن)",
                                icon = Icons.Filled.DarkMode,
                                isSelected = settings.themeMode == "dark",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    userPrefs.setThemeMode("dark")
                                    Toast.makeText(context, "تم تفعيل الوضع المسائي الليلي 🌙", Toast.LENGTH_SHORT).show()
                                }
                            )

                            ThemeModeButton(
                                label = "حسب النظام",
                                icon = Icons.Filled.SettingsBrightness,
                                isSelected = settings.themeMode == "system",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    userPrefs.setThemeMode("system")
                                    Toast.makeText(context, "تم ضبط المظهر حسب النظام ⚙️", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(14.dp))

                        // Accent Color Choices
                        Text(
                            text = "اللون الرئيسي المفضل للتطبيق:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AccentColorChip(
                                label = "الزمردي",
                                color = IslamicGreenPrimary,
                                isSelected = settings.accentColor == "emerald",
                                modifier = Modifier.weight(1f),
                                onClick = { userPrefs.setAccentColor("emerald") }
                            )

                            AccentColorChip(
                                label = "الذهبي",
                                color = IslamicGoldPrimary,
                                isSelected = settings.accentColor == "gold",
                                modifier = Modifier.weight(1f),
                                onClick = { userPrefs.setAccentColor("gold") }
                            )

                            AccentColorChip(
                                label = "الكحلي",
                                color = Color(0xFF1E3A8A),
                                isSelected = settings.accentColor == "navy",
                                modifier = Modifier.weight(1f),
                                onClick = { userPrefs.setAccentColor("navy") }
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(14.dp))

                        // Default Mushaf Paper Palette
                        Text(
                            text = "خلفية ورق المصحف الافتراضية:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        val paperPalettes = listOf(
                            "parchment" to "ورق المدينة العاجي",
                            "sepia" to "السيبيا الهادئ",
                            "emerald" to "المصحف الزمردي",
                            "night" to "المصحف الليلي"
                        )

                        paperPalettes.forEach { (id, name) ->
                            val isSelected = settings.mushafPaperTheme == id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { userPrefs.setMushafPaperTheme(id) }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = name,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { userPrefs.setMushafPaperTheme(id) },
                                    colors = RadioButtonDefaults.colors(selectedColor = IslamicGreenPrimary)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(14.dp))

                        // Default Mushaf View Mode
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "طريقة عرض المصحف الافتراضية",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = if (settings.mushafViewMode == "mushaf_page") "المصحف الورقي المصور (مجمع الملك فهد)" else "وضع الآيات والتفسير الميسر",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Switch(
                                checked = settings.mushafViewMode == "mushaf_page",
                                onCheckedChange = { isChecked ->
                                    userPrefs.setMushafViewMode(if (isChecked) "mushaf_page" else "mushaf_text")
                                }
                            )
                        }
                    }
                }
            }

            // 2. Prayer & Athān Controls
            item {
                SettingsSectionHeader(title = "مواقيت الصلاة والأذان", icon = Icons.Filled.Mosque)
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // City Selection Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCityDialog = true },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "المدينة / المحافظة للمواقيت", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    text = "${currentCity.nameArabic} (${currentCity.country})" +
                                        if (settings.useAutoLocation && currentCity.id == "gps_auto") " • تلقائي GPS" else "",
                                    fontSize = 12.sp,
                                    color = IslamicGreenPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = IslamicGoldPrimary)
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(14.dp))

                        // Calculation Method & Asr Madhab Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showMethodDialog = true },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "طريقة الحساب ومذهب العصر", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    text = "${effectiveMethod.titleArabic} • ${if (asrMadhab == AsrMadhab.HANAFI) "حنفي" else "الجمهور"}",
                                    fontSize = 12.sp,
                                    color = IslamicGoldPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.Filled.Tune, contentDescription = null, tint = IslamicGoldPrimary)
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(14.dp))

                        // Muadhin Voice Row with Preview
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showMuadhinDialog = true },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "صوت المؤذن المعتمد", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(text = "${currentMuadhin.name} • ${currentMuadhin.description}", fontSize = 12.sp, color = IslamicGoldPrimary)
                            }

                            FilledTonalIconButton(
                                onClick = {
                                    if (isAthanPlaying && activeMuadhin.id == currentMuadhin.id) {
                                        com.example.service.AthanPlaybackService.stopAthan(context)
                                    } else {
                                        athanController.playAthan(currentMuadhin, context.applicationContext)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (isAthanPlaying && activeMuadhin.id == currentMuadhin.id) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "استماع للأذان",
                                    tint = IslamicGreenPrimary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(14.dp))

                        SettingToggleRow(
                            title = "احترام الوضع الصامت للهاتف عند الأذان",
                            subtitle = if (settings.respectSilentModeForAthan) {
                                "لا يصدح الأذان صوتياً إذا كان الهاتف صامتاً أو على الاهتزاز"
                            } else {
                                "يصدح الأذان كمنبّه حتى لو كان الهاتف صامتاً"
                            },
                            checked = settings.respectSilentModeForAthan,
                            onCheckedChange = { userPrefs.setRespectSilentModeForAthan(it) }
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(14.dp))

                        // Pre-Prayer Early Reminder (reflects dynamic user lead minutes)
                        SettingToggleRow(
                            title = "تنبيه قبل الصلاة بـ ${settings.prePrayerLeadMinutes} دقائق",
                            subtitle = "تذكير بالاستعداد والوضوء والذهاب للمسجد",
                            checked = settings.prePrayerReminder,
                            onCheckedChange = { userPrefs.setPrePrayerReminder(it) }
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "تشغيل الأذان عند دخول الوقت لكل صلاة:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(title = "أذان الفجر", checked = settings.athanFajr) { userPrefs.setPrayerAthan("fajr", it) }
                        SettingToggleRow(title = "أذان الظهر", checked = settings.athanDhuhr) { userPrefs.setPrayerAthan("dhuhr", it) }
                        SettingToggleRow(title = "أذان العصر", checked = settings.athanAsr) { userPrefs.setPrayerAthan("asr", it) }
                        SettingToggleRow(title = "أذان المغرب", checked = settings.athanMaghrib) { userPrefs.setPrayerAthan("maghrib", it) }
                        SettingToggleRow(title = "أذان العشاء", checked = settings.athanIsha) { userPrefs.setPrayerAthan("isha", it) }
                    }
                }
            }

            // 3. Daily Reminders & Adhkar
            item {
                SettingsSectionHeader(title = "التنبيهات والأوراد اليومية", icon = Icons.Filled.NotificationsActive)
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SettingToggleRow(
                            title = "تذكير أذكار الصباح",
                            subtitle = "حصنك اليومي عند الشروق (${formatArabicReminderTime(settings.morningReminderTime)})",
                            checked = settings.morningAdhkarReminder,
                            onCheckedChange = { userPrefs.setMorningReminder(it) }
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(12.dp))

                        SettingToggleRow(
                            title = "تذكير أذكار المساء",
                            subtitle = "أمان وسكينة قبل الغروب (${formatArabicReminderTime(settings.eveningReminderTime)})",
                            checked = settings.eveningAdhkarReminder,
                            onCheckedChange = { userPrefs.setEveningReminder(it) }
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(12.dp))

                        SettingToggleRow(
                            title = "تذكير سورة الكهف يوم الجمعة",
                            subtitle = "نور ما بين الجمعتين",
                            checked = settings.fridayKahfReminder,
                            onCheckedChange = { userPrefs.setFridayReminder(it) }
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(12.dp))

                        SettingToggleRow(
                            title = "تذكير الورد اليومي للختمة",
                            subtitle = "إشعار بمتابعة القراءة لتحقيق هدف ختمتك",
                            checked = settings.khatmahReminder,
                            onCheckedChange = { userPrefs.setKhatmahReminder(it) }
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(12.dp))

                        SettingToggleRow(
                            title = "تذكير صيام التطوع (الأيام البيض والاثنين والخميس)",
                            subtitle = "إشعار عشية الصيام الساعة ٨ مساءً لتذكيرك بالنية والسحور",
                            checked = settings.fastingSunnahReminder,
                            onCheckedChange = { enabled ->
                                userPrefs.setFastingSunnahReminder(enabled)
                                com.example.service.PrayerReminderScheduler.scheduleDailySpiritualReminders(context)
                            }
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(12.dp))

                        val adjustedHijri = remember(settings.hijriDayOffset) {
                            com.example.service.HijriSeasonsCalendar.convertGregorianToHijri(
                                java.time.LocalDate.now(),
                                settings.hijriDayOffset
                            )
                        }
                        Text(
                            text = "معايرة رؤية الهلال للتقويم الهجري",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "التاريخ المعتمد حالياً: ${adjustedHijri.day} ${adjustedHijri.monthNameArabic} ${adjustedHijri.year} هـ",
                            fontSize = 12.sp,
                            color = IslamicGreenPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(-2, -1, 0, 1, 2).forEach { off ->
                                val selected = settings.hijriDayOffset == off
                                val label = when {
                                    off > 0 -> "+$off"
                                    off == 0 -> "تلقائي"
                                    else -> "$off"
                                }
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        userPrefs.setHijriDayOffset(off)
                                        com.example.service.PrayerReminderScheduler.scheduleDailySpiritualReminders(context)
                                        com.example.widget.SadafPrayerWidgetProvider.updateAllWidgets(context)
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_hijri_offset_$off")
                                )
                            }
                        }
                    }
                }
            }

            // 4. Digital Tasbeeh Settings
            item {
                SettingsSectionHeader(title = "مسبحة الاستغفار", icon = Icons.Filled.SelfImprovement)
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SettingToggleRow(
                            title = "الاهتزاز عند كل تسبيحة",
                            subtitle = "شعور فيزيائي تفاعلي بحبات المسبحة",
                            checked = settings.tasbihVibration,
                            onCheckedChange = { userPrefs.toggleTasbihVibration(it) }
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(12.dp))

                        SettingToggleRow(
                            title = "صوت النقر عند التسبيح",
                            subtitle = "نقرة هادئة متجاوبة مع اللمس",
                            checked = settings.tasbihSound,
                            onCheckedChange = { userPrefs.toggleTasbihSound(it) }
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(12.dp))

                        SettingToggleRow(
                            title = "اهتزاز مميز عند إتمام الدورة (33 / 100)",
                            subtitle = "تنبيهك بإتمام عدد التسبيحات المستهدف",
                            checked = settings.tasbihMilestoneVibration,
                            onCheckedChange = { userPrefs.setTasbihMilestoneVibration(it) }
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "إجمالي تسبيحاتك المسجلة", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(text = "${settings.tasbihLifetimeCount} تسبيحة واستغفار", fontSize = 12.sp, color = IslamicGreenPrimary)
                            }

                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { showResetTasbihDialog = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626))
                            ) {
                                Text("تصفير السجل", fontSize = 12.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            // 5. Quran Khatmah Settings
            item {
                SettingsSectionHeader(title = "ختمة القرآن الكريم", icon = Icons.Filled.AutoStories)
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "مدة خطة الختم المستهدفة:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        val daysOptions = listOf(15, 30, 60, 90)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            daysOptions.forEach { d ->
                                val isSelected = settings.khatmahDays == d
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { userPrefs.setKhatmahDays(d) },
                                    color = if (isSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = "$d يوم",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "سجل صفحات الختمة الحالية", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(text = "قرأت ${settings.khatmahPagesRead} صفحة من 604", fontSize = 12.sp, color = IslamicGreenPrimary)
                            }

                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { showResetKhatmahDialog = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626))
                            ) {
                                Text("بدء ختمة جديدة", fontSize = 12.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            // 5b. Official Social Media Channels (قنوات وحسابات سَدْف الرسمية)
            if (socialChannels.activeChannels().isNotEmpty() || isAdminUser) {
                item {
                    SettingsSectionHeader(title = "قنواتنا وحساباتنا الرسمية", icon = Icons.Filled.Public)
                    Spacer(modifier = Modifier.height(8.dp))
                    com.example.ui.components.OfficialSocialChannelsCard(
                        config = socialChannels,
                        showAdminSetupWhenEmpty = isAdminUser,
                        onOpenAdminSetup = onOpenAdminSocialChannels
                    )
                }
            }

            // 6. About Us & App Information (من نحن وعن التطبيق)
            item {
                SettingsSectionHeader(title = "عن التطبيق ومن نحن", icon = Icons.Filled.Info)
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(IslamicGreenLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Mosque, contentDescription = null, tint = IslamicGreenPrimary, modifier = Modifier.size(28.dp))
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "تطبيق سَدْف",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = IslamicGreenPrimary
                                )
                                Text(
                                    text = "الإصدار ${BuildConfig.VERSION_NAME} • صدقة جارية لكل مسلم",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "سَدْف رفيقك الإسلامي اليومي؛ يجمع بين أصالة صفحات مصحف المدينة المنورة برسم مجمع الملك فهد، والتلاوات الخاشعة لـ 80 قارئاً مع التظليل والتحميل دون إنترنت، ودقة مواقيت الصلاة والأذان، ودفتر التدبر والمزامنة السحابية، والمكتبة الشرعية المسندة.",
                            fontSize = 13.sp,
                            lineHeight = 21.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(12.dp))

                        // In-App Update Status & Check Button
                        val isCheckingUpdate = updateState is SadafUpdateState.Checking
                        val availableUpdateInfo = (updateState as? SadafUpdateState.UpdateAvailable)?.info

                        if (availableUpdateInfo != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = IslamicGoldLight,
                                border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.NewReleases,
                                            contentDescription = null,
                                            tint = IslamicGoldDark,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "يتوفر تحديث جديد (${availableUpdateInfo.latestVersionLabel})",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.5.sp,
                                            color = IslamicGreenPrimary
                                        )
                                    }
                                    Text(
                                        text = availableUpdateInfo.releaseNotes,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Button(
                                        onClick = {
                                            SadafUpdateChecker.openUpdateDownload(context, availableUpdateInfo.downloadUrl)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("settings_download_update_btn")
                                    ) {
                                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("تحميل وتثبيت آخر نسخة الآن", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        // Action Buttons: Check Updates / About Us Dialog / Website / Privacy / Share / Feedback / Dua
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    showUpdateDialog = true
                                    scope.launch {
                                        SadafUpdateChecker.checkForUpdates(
                                            context = context.applicationContext,
                                            userInitiated = true
                                        )
                                    }
                                },
                                enabled = !isCheckingUpdate,
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_check_updates_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (isCheckingUpdate) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("جارٍ التحقق من وجود تحديثات...", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                } else {
                                    Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("التحقق من تحديثات التطبيق (تحديث لآخر نسخة)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }

                            FilledTonalButton(
                                onClick = { showAboutDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("منهجية التطبيق ومصادر المحتوى المعتمدة", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }

                            OutlinedButton(
                                onClick = {
                                    com.example.service.SadafSocialPublisher.openSocialChannelUrl(
                                        context = context,
                                        rawUrl = "https://skandariraqi.github.io/app-fon/",
                                        platformTitle = "موقع سَدْف التعريفي"
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_official_website_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp), tint = IslamicGreenPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("زيارة موقع سَدْف التعريفي الرسمي (الويب)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }

                            OutlinedButton(
                                onClick = { showPrivacyDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_privacy_policy_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp), tint = IslamicGreenPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("سياسة الخصوصية وحماية البيانات", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "أدعوك لتجربة تطبيق «سَدْف» 🕊️ - رفيقك الشامل لمصحف المدينة، وتلاوات 80 قارئاً، ومواقيت الصلاة والأذان، ودفتر التدبر، والمكتبة الإسلامية المسندة. الدال على الخير كفاعله!"
                                            )
                                        }
                                        context.startActivity(Intent.createChooser(intent, "مشاركة تطبيق سَدْف"))
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("مشاركة التطبيق", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }

                                OutlinedButton(
                                    onClick = { showFeedbackDialog = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Filled.Feedback, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("تواصل وملاحظات", fontSize = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            if (supportConfig.enabled) {
                                Button(
                                    onClick = onOpenSupportSadaf,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("settings_support_sadaf_btn"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGoldPrimary)
                                ) {
                                    Icon(Icons.Filled.VolunteerActivism, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("دعم ومساهمة في تطبيق سَدْف", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                }
                            }

                            OutlinedButton(
                                onClick = { showDuaDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = IslamicGoldPrimary)
                            ) {
                                Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("دعاء لمن نشر التطبيق واستخدمه", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(28.dp)) }
        }
    }

    // Dialog 0: In-App Update Check & Download Dialog
    if (showUpdateDialog) {
        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            icon = {
                Icon(
                    imageVector = when (updateState) {
                        is SadafUpdateState.UpdateAvailable -> Icons.Filled.SystemUpdate
                        is SadafUpdateState.UpToDate -> Icons.Filled.CheckCircle
                        is SadafUpdateState.Error -> Icons.Filled.CloudOff
                        else -> Icons.Filled.Sync
                    },
                    contentDescription = null,
                    tint = when (updateState) {
                        is SadafUpdateState.UpdateAvailable -> IslamicGoldPrimary
                        is SadafUpdateState.UpToDate -> IslamicGreenPrimary
                        is SadafUpdateState.Error -> Color(0xFFDC2626)
                        else -> IslamicGreenPrimary
                    }
                )
            },
            title = {
                Text(
                    text = when (updateState) {
                        is SadafUpdateState.Checking -> "جارٍ فحص التحديثات..."
                        is SadafUpdateState.UpdateAvailable -> "تحديث جديد متاح لسَدْف"
                        is SadafUpdateState.UpToDate -> "تطبيقك على أحدث نسخة"
                        is SadafUpdateState.Error -> "تعذر التحقق التلقائي"
                        else -> "تحديثات تطبيق سَدْف"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = IslamicGreenPrimary,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "الإصدار المثبّت حالياً: ${BuildConfig.VERSION_NAME}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    when (val state = updateState) {
                        is SadafUpdateState.Checking, SadafUpdateState.Idle -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = IslamicGreenPrimary
                                )
                                Text(
                                    text = "جارٍ التحقق من أحدث إصدار منشور على الخادم الرسمي...",
                                    fontSize = 13.sp
                                )
                            }
                        }
                        is SadafUpdateState.UpdateAvailable -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = IslamicGreenLight,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "النسخة المتوفرة: ${state.info.latestVersionLabel}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = IslamicGreenPrimary
                                    )
                                    Text(
                                        text = "تاريخ النشر: ${state.info.publishedDateFormatted}",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = state.info.releaseNotes,
                                fontSize = 13.sp,
                                lineHeight = 20.sp
                            )
                            Text(
                                text = "بعد تحميل ملف APK اضغط عليه للتثبيت مباشرة؛ ستبقى جميع بياناتك وإعداداتك محفوظة دون فقدان.",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is SadafUpdateState.UpToDate -> {
                            Text(
                                text = "أنت تستخدم أحدث إصدار من تطبيق سَدْف (${state.currentVersion}). آخر فحص الساعة ${state.checkedAtLabel}.",
                                fontSize = 13.sp,
                                lineHeight = 20.sp
                            )
                            TextButton(
                                onClick = {
                                    SadafUpdateChecker.openUpdateDownload(context, SadafUpdateChecker.DEFAULT_APK_DOWNLOAD_URL)
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إعادة تحميل آخر ملف APK رسمي", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        is SadafUpdateState.Error -> {
                            Text(
                                text = state.message,
                                fontSize = 13.sp,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                when (val state = updateState) {
                    is SadafUpdateState.UpdateAvailable -> {
                        Button(
                            onClick = {
                                showUpdateDialog = false
                                SadafUpdateChecker.openUpdateDownload(context, state.info.downloadUrl)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تحميل التحديث الآن", fontWeight = FontWeight.Bold)
                        }
                    }
                    is SadafUpdateState.Error -> {
                        Button(
                            onClick = {
                                showUpdateDialog = false
                                SadafUpdateChecker.openUpdateDownload(context, SadafUpdateChecker.OFFICIAL_WEBSITE_URL)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                        ) {
                            Text("فتح صفحة التحميل الرسمية", fontWeight = FontWeight.Bold)
                        }
                    }
                    else -> {
                        Button(
                            onClick = { showUpdateDialog = false },
                            colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                        ) {
                            Text("حسناً")
                        }
                    }
                }
            },
            dismissButton = {
                if (updateState is SadafUpdateState.UpdateAvailable || updateState is SadafUpdateState.Error) {
                    TextButton(onClick = { showUpdateDialog = false }) {
                        Text("إغلاق")
                    }
                }
            }
        )
    }

    // Dialog 1: About Us & Sources Methodology
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = {
                Text(
                    text = "من نحن ومنهجية المحتوى",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = IslamicGreenPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "• نصوص وصفحات القرآن الكريم: مأخوذة بدقة تامة ومطابقة لمصحف المدينة النبوية برواية حفص عن عاصم المطبوع بمجمع الملك فهد لطباعة المصحف الشريف.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Text(
                        text = "• الأحاديث النبوية الشريفة: مخرجة ومعتمدة من صحيحي الإمامين البخاري ومسلم، مع شرح ميسر وفوائد عملية للأربعين النووية.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Text(
                        text = "• مواقيت الصلاة: محسوبة بدقة فلكية وفق إحداثيات كل مدينة وتقويم أم القرى المعتمد.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Text(
                        text = "• أصوات التلاوات والأذان: مسجلة بأعلى درجات النقاء من خيرة قراء ومؤذني العالم الإسلامي.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "هدف التطبيق خالص لوجه الله تعالى دون أي إعلانات مزعجة أو تشتيت.",
                        fontWeight = FontWeight.Bold,
                        color = IslamicGoldPrimary,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showAboutDialog = false }) {
                    Text("إغلاق")
                }
            }
        )
    }

    // Dialog 1b: Privacy Policy & Data Safety (سياسة الخصوصية وحماية البيانات)
    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = {
                Text(
                    text = "سياسة الخصوصية وحماية البيانات",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = IslamicGreenPrimary
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = "يلتزم تطبيق «سَدْف» بأعلى معايير الخصوصية والأمان؛ التطبيق مجاني بالكامل وخالٍ تماماً من الإعلانات أو أدوات التتبع الإعلانية.",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 19.sp
                        )
                    }
                    item {
                        Text(
                            text = "1. البيانات المحلية على جهازك:\nتُحفظ إعدادات المصحف، والفواصل، وتقدم الختمة، وسجل الحفظ والتسبيح، والنسخة الاحتياطية (JSON) محلياً على جهازك دون إرسالها لأي جهة خارجية.",
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp
                        )
                    }
                    item {
                        Text(
                            text = "2. الموقع الجغرافي (اختياري):\nيُستخدم إذن الموقع الجغرافي فقط لحساب مواقيت الصلاة بدقة، وتحديد اتجاه القبلة، وإظهار أقرب المساجد من حولك. لا يتم بيع أو مشاركة موقعك مع أي طرف ثالث، ويمكنك اختيار مدينتك يدوياً دون تفعيل GPS.",
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp
                        )
                    }
                    item {
                        Text(
                            text = "3. الحساب السحابي والمزامنة (اختياري):\nعند اختيارك تسجيل الدخول بحساب جوجل، تُحفظ بيانات المزامنة (الاسم، البريد، تقدم الختمة، الفواصل، دفتر التدبر، وحلقات الختمة الجماعية) بشكل مشفّر وخاص بحسابك في خوادم Firebase الآمنة.",
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp
                        )
                    }
                    item {
                        Text(
                            text = "4. حقك الكامل في حذف بياناتك:\nيمكنك في أي وقت حذف حسابك وجميع بياناتك السحابية نهائياً مباشرة من قسم «المزامنة السحابية» أعلى صفحة الإعدادات عبر زر «حذف الحساب والبيانات»، أو عبر صفحة الويب:\nhttps://skandariraqi.github.io/app-fon/delete-account.html\nأو بمراسلتنا على:\n${SadafAdminRepository.OWNER_ADMIN_EMAIL}",
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                            color = IslamicGreenPrimary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showPrivacyDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Text("فهمت")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        com.example.service.SadafSocialPublisher.openSocialChannelUrl(
                            context = context,
                            rawUrl = "https://skandariraqi.github.io/app-fon/privacy-policy.html",
                            platformTitle = "صفحة الخصوصية على الويب"
                        )
                    }
                ) {
                    Text("فتح في المتصفح")
                }
            }
        )
    }

    // Dialog 2: Dua for Contributors & Users
    if (showDuaDialog) {
        AlertDialog(
            onDismissRequest = { showDuaDialog = false },
            title = {
                Text(
                    text = "دعاء صدقة جارية",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = IslamicGoldPrimary,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "« اللَّهُمَّ اغْفِرْ لَنَا وَلِوَالِدَيْنَا وَلِكُلِّ مَنْ سَاهَمَ فِي نَشْرِ هَذَا الْعَمَلِ أَوِ اسْتَفَادَ مِنْهُ، وَاجْعَلْهُ شَاهِدًا لَنَا لَا عَلَيْنَا، وَأَنْزِلِ السَّكِينَةَ فِي قُلُوبِنَا، وَثَبِّتْنَا عَلَى كِتَابِكَ وَسُنَّةِ نَبِيِّكَ ﷺ »",
                        fontFamily = AmiriFontFamily,
                        fontSize = 18.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslamicGreenPrimary,
                        textAlign = TextAlign.Center
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showDuaDialog = false }) {
                    Text("آمين يا رب العالمين")
                }
            }
        )
    }

    // Dialog 3: Feedback, Suggestions & Text Corrections (Firestore Inbox + User Reply Viewer)
    if (showFeedbackDialog) {
        val signedUser = com.example.service.safeFirebaseAuthOrNull(context)?.currentUser
        val communityRepo = remember(context) { com.example.service.SadafCommunityRepository(context.applicationContext) }
        val myTickets by remember(signedUser?.uid, communityRepo) {
            if (signedUser != null) communityRepo.observeMyTickets(signedUser.uid)
            else kotlinx.coroutines.flow.flowOf(emptyList())
        }.collectAsState(initial = emptyList())
        var selectedCategory by remember { mutableStateOf("اقتراح") }
        var isSubmittingTicket by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showFeedbackDialog = false },
            title = { Text("تواصل مع إدارة سَدْف وبلاغات التصحيح", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = if (signedUser != null) {
                                "أرسل اقتراحك أو أي ملاحظة لتصحيح نص، وستصل مباشرة لصندوق الإدارة مع إمكانية متابعة الرد هنا:"
                            } else {
                                "سجّل الدخول بحساب جوجل في الأعلى لحفظ رسالتك في صندوق الإدارة ومتابعة الرد، أو أرسلها مباشرة كمشاركة نصية:"
                            },
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        )
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("اقتراح", "تصحيح نص", "مشكلة تقنية", "استفسار")) { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat, fontSize = 11.5.sp) }
                                )
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = feedbackText,
                            onValueChange = { feedbackText = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .testTag("settings_feedback_input"),
                            placeholder = { Text("اكتب رسالتك أو الملاحظة هنا بالتفصيل...") },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    if (myTickets.isNotEmpty()) {
                        item {
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "رسائلي السابقة وردود الإدارة (${myTickets.size}):",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = IslamicGreenPrimary
                            )
                        }
                        items(myTickets.take(5)) { t ->
                            val statusText = when (t.status) {
                                "RESOLVED" -> "تم التنفيذ ✓"
                                "IN_REVIEW" -> "قيد المراجعة"
                                else -> "تم الاستلام"
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(t.category, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = IslamicGoldDark)
                                        Text(statusText, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = IslamicGreenPrimary)
                                    }
                                    Text(t.message, fontSize = 12.sp)
                                    if (t.adminReply.isNotBlank()) {
                                        Surface(color = IslamicGreenLight, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                text = "رد الإدارة: ${t.adminReply}",
                                                fontSize = 11.5.sp,
                                                color = IslamicGreenPrimary,
                                                modifier = Modifier.padding(6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSubmittingTicket && feedbackText.trim().length >= 5,
                    onClick = {
                        val user = signedUser
                        if (user != null) {
                            scope.launch {
                                isSubmittingTicket = true
                                val res = communityRepo.submitFeedbackTicket(
                                    userId = user.uid,
                                    userName = user.displayName ?: user.email?.substringBefore("@") ?: "مستخدم سَدْف",
                                    userEmail = user.email.orEmpty(),
                                    category = selectedCategory,
                                    message = feedbackText
                                )
                                isSubmittingTicket = false
                                if (res.isSuccess) {
                                    feedbackText = ""
                                    Toast.makeText(context, "وصلت رسالتك لصندوق إدارة سَدْف بنجاح! جزاك الله خيراً ✨", Toast.LENGTH_LONG).show()
                                } else {
                                    Toast.makeText(context, res.exceptionOrNull()?.message ?: "تعذر إرسال الرسالة", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "$selectedCategory — تطبيق سَدْف")
                                putExtra(Intent.EXTRA_TEXT, feedbackText)
                            }
                            context.startActivity(Intent.createChooser(intent, "إرسال الملاحظة"))
                            showFeedbackDialog = false
                            feedbackText = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Text(if (isSubmittingTicket) "جاري الإرسال..." else "إرسال للإدارة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFeedbackDialog = false }) {
                    Text("إغلاق")
                }
            }
        )
    }

    // Dialog 4: Reset Khatmah Confirmation
    if (showResetKhatmahDialog) {
        AlertDialog(
            onDismissRequest = { showResetKhatmahDialog = false },
            title = { Text("بدء ختمة جديدة؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم إعادة تعيين عداد الصفحات المقروءة إلى الصفر لبدء ختمة قرآنية مباركة جديدة.") },
            confirmButton = {
                Button(
                    onClick = {
                        userPrefs.resetKhatmahProgress()
                        showResetKhatmahDialog = false
                        Toast.makeText(context, "تمت إعادة ضبط الختمة بنجاح، بالتوفيق في ختمتك الجديدة!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("تأكيد البدء من جديد")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetKhatmahDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Dialog 5: Reset Tasbeeh Confirmation
    if (showResetTasbihDialog) {
        AlertDialog(
            onDismissRequest = { showResetTasbihDialog = false },
            title = { Text("تصفير سجل التسبيح التراكمي؟", fontWeight = FontWeight.Bold) },
            text = { Text("هل أنت متأكد من رغبتك في تصفير إجمالي التسبيحات والاستغفارات التراكمية؟") },
            confirmButton = {
                Button(
                    onClick = {
                        userPrefs.resetTasbihLifetime()
                        showResetTasbihDialog = false
                        Toast.makeText(context, "تم تصفير إجمالي التسبيحات", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("تصفير")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetTasbihDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Dialog 6: Searchable City & Governorates Picker
    if (showCityDialog) {
        CitySearchPickerDialog(
            selectedCity = currentCity,
            useAutoLocation = settings.useAutoLocation,
            isDetectingGps = isDetectingGps,
            onRequestAutoGps = {
                showCityDialog = false
                if (LocationHelper.hasLocationPermission(context)) {
                    detectGpsInSettings()
                } else {
                    gpsPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            },
            onSelectCity = { city ->
                userPrefs.setSelectedCity(city.id)
                showCityDialog = false
                Toast.makeText(context, "تم ضبط المدينة: ${city.nameArabic}", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showCityDialog = false }
        )
    }

    // Dialog 6b: Calculation Method & Asr Madhab Picker
    if (showMethodDialog) {
        CalculationMethodDialog(
            selectedMethod = requestedMethod,
            effectiveMethod = effectiveMethod,
            selectedAsrMadhab = asrMadhab,
            onSelectMethod = { userPrefs.setCalculationMethod(it.id) },
            onSelectAsrMadhab = { userPrefs.setAsrMadhab(it.id) },
            onDismiss = { showMethodDialog = false }
        )
    }

    // Dialog 7: Muadhin Picker
    if (showMuadhinDialog) {
        AlertDialog(
            onDismissRequest = { showMuadhinDialog = false },
            title = { Text("اختر صوت المؤذن للأذان", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 350.dp)) {
                    items(AthanData.muadhins.size) { idx ->
                        val m = AthanData.muadhins[idx]
                        val isSelected = m.id == currentMuadhin.id
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = m.name,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            supportingContent = { Text(m.description, fontSize = 11.sp) },
                            trailingContent = {
                                if (isSelected) Icon(Icons.Filled.Check, contentDescription = null, tint = IslamicGreenPrimary)
                            },
                            modifier = Modifier.clickable {
                                userPrefs.setSelectedMuadhin(m.id)
                                com.example.service.AthanPlaybackService.stopAthan(context)
                                showMuadhinDialog = false
                                Toast.makeText(context, "تم اختيار مؤذن: ${m.name}", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMuadhinDialog = false }) {
                    Text("إغلاق")
                }
            }
        )
    }
}

@Composable
fun SettingsSectionHeader(title: String, icon: ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = IslamicGoldPrimary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun SettingToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            if (subtitle != null) {
                Text(text = subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
fun ThemeModeButton(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = if (isSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AccentColorChip(
    label: String,
    color: Color,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = if (isSelected) color.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
        border = if (isSelected) CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(color)) else null
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) color else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatArabicReminderTime(time24: String): String {
    val parts = time24.trim().split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull()?.takeIf { it in 0..23 } ?: 6
    val minute = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..59 } ?: 30
    val period = if (hour < 12) "ص" else "م"
    val hour12 = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return String.format(java.util.Locale.US, "%02d:%02d %s", hour12, minute, period)
}

