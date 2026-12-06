package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import com.example.data.AdhkarCategory
import com.example.service.LocationHelper
import com.example.service.NotificationHelper
import com.example.service.PrayerReminderScheduler
import com.example.service.QuranAudioController
import com.example.service.UserPreferencesRepository
import com.example.service.attemptAutoSignIn
import com.example.ui.components.MainDestination
import com.example.ui.screens.*
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.MyApplicationTheme
import com.example.widget.SadafPrayerWidgetProvider

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Create notification channel & initialize audio/widget/prayer reminders
        NotificationHelper.createNotificationChannel(this)
        QuranAudioController.getInstance().init(this)
        PrayerReminderScheduler.scheduleNext(this)
        SadafPrayerWidgetProvider.updateAllWidgets(this)

        val userPrefs = UserPreferencesRepository(this)

        setContent {
            val settings by userPrefs.settings.collectAsState()
            val isDarkTheme = when (settings.themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }

            MyApplicationTheme(
                darkTheme = isDarkTheme,
                accentColor = settings.accentColor
            ) {
                // Ensure natural Arabic Right-to-Left Layout Direction
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    IslamicMainApp(userPrefs = userPrefs)
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        QuranAudioController.getInstance().stop()
        com.example.service.AthanPlayerController.getInstance().stopAthan()
        com.example.service.TajweedAudioPlayer.getInstance().stop()
        com.example.service.LibraryTtsController.shutdownIfInitialized()
    }
}

@Composable
fun IslamicMainApp(userPrefs: UserPreferencesRepository) {
    val context = LocalContext.current

    var currentDestination by remember { mutableStateOf(MainDestination.HOME) }
    var activeSurahForReading by remember { mutableStateOf<Int?>(null) }
    var activePageForReading by remember { mutableStateOf<Int?>(null) }
    var isPrayerTimesOpen by remember { mutableStateOf(false) }
    var isNearestMosqueOpen by remember { mutableStateOf(false) }
    var isKhatmahPlannerOpen by remember { mutableStateOf(false) }
    var isCardCreatorOpen by remember { mutableStateOf(false) }
    var cardCreatorPrefill by remember { mutableStateOf<Pair<String, String>?>(null) }
    var isOfflineDownloadsOpen by remember { mutableStateOf(false) }
    var isTadabburJournalOpen by remember { mutableStateOf(false) }
    var isHifzStudioOpen by remember { mutableStateOf(false) }
    var isZakatSeasonsOpen by remember { mutableStateOf(false) }
    var isSpiritualWirdOpen by remember { mutableStateOf(false) }
    var showDawnSplash by remember { mutableStateOf(true) }
    var adhkarCategory by remember { mutableStateOf(AdhkarCategory.MORNING) }

    // Request POST_NOTIFICATIONS on Android 13+
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* result handled gracefully */ }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1500L)
        showDawnSplash = false
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPermission) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        // Silent auto-sign-in for returning Google Cloud Sync users (1 option per request)
        attemptAutoSignIn(
            context = context,
            credentialManager = CredentialManager.create(context),
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = this
        )
        // Automatically detect and reverse-geocode user location if permission is granted
        if (userPrefs.settings.value.useAutoLocation && LocationHelper.hasLocationPermission(context)) {
            val resolved = LocationHelper.detectAndResolveLocation(context)
            if (resolved != null) {
                userPrefs.saveAutoDetectedLocation(resolved)
                SadafPrayerWidgetProvider.updateAllWidgets(context)
                PrayerReminderScheduler.scheduleNext(context)
            }
        }
    }

    val isAnySubScreenOpen = activeSurahForReading != null ||
        isPrayerTimesOpen ||
        isNearestMosqueOpen ||
        isKhatmahPlannerOpen ||
        isCardCreatorOpen ||
        isOfflineDownloadsOpen ||
        isTadabburJournalOpen ||
        isHifzStudioOpen ||
        isZakatSeasonsOpen ||
        isSpiritualWirdOpen

    // Comprehensive BackHandler logic
    BackHandler(enabled = isAnySubScreenOpen || currentDestination != MainDestination.HOME) {
        when {
            activeSurahForReading != null -> {
                activeSurahForReading = null
                activePageForReading = null
            }
            isCardCreatorOpen -> {
                isCardCreatorOpen = false
                cardCreatorPrefill = null
            }
            isHifzStudioOpen -> isHifzStudioOpen = false
            isZakatSeasonsOpen -> isZakatSeasonsOpen = false
            isSpiritualWirdOpen -> isSpiritualWirdOpen = false
            isOfflineDownloadsOpen -> isOfflineDownloadsOpen = false
            isTadabburJournalOpen -> isTadabburJournalOpen = false
            isPrayerTimesOpen -> isPrayerTimesOpen = false
            isNearestMosqueOpen -> isNearestMosqueOpen = false
            isKhatmahPlannerOpen -> isKhatmahPlannerOpen = false
            currentDestination != MainDestination.HOME -> currentDestination = MainDestination.HOME
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            // Only show bottom navigation when not in full-screen sub-pages or settings
            if (!isAnySubScreenOpen && currentDestination != MainDestination.SETTINGS) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.testTag("main_bottom_nav")
                ) {
                    MainDestination.bottomNavItems.forEach { destination ->
                        val isSelected = currentDestination == destination
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                currentDestination = destination
                            },
                            icon = {
                                Icon(
                                    imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
                                    contentDescription = destination.title
                                )
                            },
                            label = {
                                Text(
                                    text = destination.title,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = IslamicGreenPrimary,
                                selectedTextColor = IslamicGreenPrimary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("nav_item_${destination.name.lowercase()}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            color = MaterialTheme.colorScheme.background
        ) {
            when {
                // Detailed Quran verse reader screen
                activeSurahForReading != null -> {
                    SurahReaderScreen(
                        surahId = activeSurahForReading!!,
                        initialPageNumber = activePageForReading,
                        userPrefs = userPrefs,
                        onBack = {
                            activeSurahForReading = null
                            activePageForReading = null
                        }
                    )
                }

                // Nearest Mosque Radar & GPS Map Screen
                isNearestMosqueOpen -> {
                    NearestMosqueScreen(
                        userPrefs = userPrefs,
                        onBack = { isNearestMosqueOpen = false }
                    )
                }

                // Smart Khatmah Planner Screen
                isKhatmahPlannerOpen -> {
                    KhatmahPlannerScreen(
                        userPrefs = userPrefs,
                        onOpenSurahPage = { pageNum ->
                            val surah = com.example.data.QuranData.getSurahForPage(pageNum)
                            isKhatmahPlannerOpen = false
                            activePageForReading = pageNum
                            activeSurahForReading = surah.id
                        },
                        onBack = { isKhatmahPlannerOpen = false }
                    )
                }

                // Custom Dawah & Visual Tadabbur Card Studio Screen
                isCardCreatorOpen -> {
                    DawahCardCreatorScreen(
                        initialText = cardCreatorPrefill?.first,
                        initialSource = cardCreatorPrefill?.second,
                        onBack = {
                            isCardCreatorOpen = false
                            cardCreatorPrefill = null
                        }
                    )
                }

                // Smart Hifz & Spaced Repetition Memorization Studio
                isHifzStudioOpen -> {
                    HifzStudioScreen(
                        userPrefs = userPrefs,
                        onOpenSurahInMushaf = { surahId ->
                            isHifzStudioOpen = false
                            activePageForReading = null
                            activeSurahForReading = surahId
                        },
                        onBack = { isHifzStudioOpen = false }
                    )
                }

                // Zakat Calculator & Hijri Sacred Seasons Screen
                isZakatSeasonsOpen -> {
                    ZakatAndSeasonsScreen(
                        onBack = { isZakatSeasonsOpen = false }
                    )
                }

                // Daily Wird & Spiritual Insights Dashboard
                isSpiritualWirdOpen -> {
                    SpiritualWirdScreen(
                        userPrefs = userPrefs,
                        onBack = { isSpiritualWirdOpen = false }
                    )
                }

                // Offline Mushaf & Reciter Audio Downloads Manager
                isOfflineDownloadsOpen -> {
                    OfflineDownloadsScreen(
                        onOpenPage = { pageNum ->
                            val surah = com.example.data.QuranData.getSurahForPage(pageNum)
                            isOfflineDownloadsOpen = false
                            activePageForReading = pageNum
                            activeSurahForReading = surah.id
                        },
                        onBack = { isOfflineDownloadsOpen = false }
                    )
                }

                // Tadabbur & Reflections Journal Screen
                isTadabburJournalOpen -> {
                    TadabburJournalScreen(
                        userPrefs = userPrefs,
                        onOpenPage = { pageNum ->
                            val surah = com.example.data.QuranData.getSurahForPage(pageNum)
                            isTadabburJournalOpen = false
                            activePageForReading = pageNum
                            activeSurahForReading = surah.id
                        },
                        onShareAsCard = { noteText, refTitle ->
                            cardCreatorPrefill = noteText to refTitle
                            isCardCreatorOpen = true
                        },
                        onBack = { isTadabburJournalOpen = false }
                    )
                }

                // Dedicated Prayer Times & Qibla screen
                isPrayerTimesOpen -> {
                    PrayerTimesScreen(
                        userPrefs = userPrefs,
                        onOpenNearestMosques = {
                            isPrayerTimesOpen = false
                            isNearestMosqueOpen = true
                        },
                        onBack = { isPrayerTimesOpen = false }
                    )
                }

                // Main destinations
                else -> {
                    when (currentDestination) {
                        MainDestination.HOME -> {
                            HomeScreen(
                                userPrefs = userPrefs,
                                onNavigateDestination = { dest -> currentDestination = dest },
                                onOpenPrayerTimes = { isPrayerTimesOpen = true },
                                onOpenNearestMosques = { isNearestMosqueOpen = true },
                                onOpenKhatmahPlanner = { isKhatmahPlannerOpen = true },
                                onOpenCardCreator = {
                                    cardCreatorPrefill = null
                                    isCardCreatorOpen = true
                                },
                                onOpenOfflineDownloads = { isOfflineDownloadsOpen = true },
                                onOpenTadabburJournal = { isTadabburJournalOpen = true },
                                onOpenHifzStudio = { isHifzStudioOpen = true },
                                onOpenZakatSeasons = { isZakatSeasonsOpen = true },
                                onOpenSpiritualWird = { isSpiritualWirdOpen = true },
                                onOpenSurah = { surahId ->
                                    activePageForReading = null
                                    activeSurahForReading = surahId
                                },
                                onOpenPage = { pageNum ->
                                    val surah = com.example.data.QuranData.getSurahForPage(pageNum)
                                    activePageForReading = pageNum
                                    activeSurahForReading = surah.id
                                },
                                onOpenAdhkarCategory = { cat -> adhkarCategory = cat }
                            )
                        }
                        MainDestination.QURAN -> {
                            QuranScreen(
                                userPrefs = userPrefs,
                                onOpenSurah = { surahId ->
                                    activePageForReading = null
                                    activeSurahForReading = surahId
                                },
                                onOpenPage = { pageNum ->
                                    val surah = com.example.data.QuranData.getSurahForPage(pageNum)
                                    activePageForReading = pageNum
                                    activeSurahForReading = surah.id
                                },
                                onOpenOfflineDownloads = { isOfflineDownloadsOpen = true },
                                onOpenTadabburJournal = { isTadabburJournalOpen = true },
                                onOpenHifzStudio = { isHifzStudioOpen = true }
                            )
                        }
                        MainDestination.TASBEEH -> {
                            TasbeehScreen(
                                userPrefs = userPrefs
                            )
                        }
                        MainDestination.ADHKAR -> {
                            AdhkarScreen(
                                initialCategory = adhkarCategory
                            )
                        }
                        MainDestination.LIBRARY -> {
                            LibraryScreen(
                                userPrefs = userPrefs,
                                onOpenCardCreator = {
                                    cardCreatorPrefill = null
                                    isCardCreatorOpen = true
                                }
                            )
                        }
                        MainDestination.SETTINGS -> {
                            SettingsScreen(
                                userPrefs = userPrefs,
                                onOpenOfflineDownloads = { isOfflineDownloadsOpen = true },
                                onBack = { currentDestination = MainDestination.HOME }
                            )
                        }
                    }
                }
            }
        }
    }

    // Serene Dawn Splash Overlay for «سَدْف»
    AnimatedVisibility(
        visible = showDawnSplash,
        exit = fadeOut()
    ) {
        SadafDawnSplashOverlay(onDismiss = { showDawnSplash = false })
    }
    }
}

@Composable
private fun SadafDawnSplashOverlay(onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss)
            .testTag("sadaf_dawn_splash")
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_sadaf_dawn_art),
            contentDescription = "خلفية فجر سَدْف",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xAA062419),
                            Color(0x660B3625),
                            Color(0x99062419)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF0B3625),
                shadowElevation = 12.dp,
                modifier = Modifier.size(104.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.sadaf_icon_foreground),
                    contentDescription = "شعار سَدْف",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
            Text(
                text = "سَـدْف",
                fontFamily = com.example.ui.theme.AmiriFontFamily,
                fontSize = 42.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFDE68A),
                textAlign = TextAlign.Center
            )
            Text(
                text = "نورٌ في سَدْف الليل • قرآنٌ وعلمٌ وذكرٌ وتدبر",
                fontFamily = com.example.ui.theme.AmiriFontFamily,
                fontSize = 16.sp,
                color = Color.White.copy(alpha = 0.92f),
                textAlign = TextAlign.Center
            )
        }
    }
}
