package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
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
import com.example.service.SadafAdminRepository
import com.example.service.SadafRemoteConfigStore
import com.example.service.SadafUpdateChecker
import com.example.service.UserPreferencesRepository
import com.example.service.attemptAutoSignIn
import com.example.service.safeAuthStateFlow
import com.example.service.safeFirebaseAuthOrNull
import com.example.ui.components.MainDestination
import com.example.ui.screens.*
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.MyApplicationTheme
import com.example.widget.SadafPrayerWidgetProvider
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.service.configureAppCheck(this, intent)
        enableEdgeToEdge()

        // Preload complete 6,236-Ayah offline Uthmani Quran & 604 Medina page map off the main thread
        Thread {
            com.example.data.QuranData.ensureFullQuranLoaded(applicationContext)
        }.apply {
            isDaemon = true
            start()
        }

        // Create notification channel & initialize audio/widget/prayer/adhkar reminders & Khushu recovery
        NotificationHelper.createNotificationChannel(this)
        QuranAudioController.getInstance().init(this)
        com.example.service.AthanPlayerController.getInstance().attachContext(applicationContext)
        com.example.service.KhushuSilentController.getInstance().restoreIfExpiredOnStartup(applicationContext)
        PrayerReminderScheduler.scheduleAllReminders(this)
        SadafPrayerWidgetProvider.updateAllWidgets(this)
        SadafRemoteConfigStore.loadCachedSocialChannels(applicationContext)
        SadafRemoteConfigStore.loadCachedAppConfig(applicationContext)

        val userPrefs = UserPreferencesRepository(this)

        setContent {
            val settings by userPrefs.settings.collectAsState()
            val isDarkTheme = when (settings.themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }

            DisposableEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
                onDispose {}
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
    var isAdminConsoleOpen by remember { mutableStateOf(false) }
    var adminInitialTab by remember { mutableIntStateOf(0) }
    var isSupportSadafOpen by remember { mutableStateOf(false) }
    var isWorshipTrackerOpen by remember { mutableStateOf(false) }
    var isKhatmahCirclesOpen by remember { mutableStateOf(false) }
    var isLearningPathsOpen by remember { mutableStateOf(false) }
    var isHajjMirasOpen by remember { mutableStateOf(false) }
    var isMaherVoiceOpen by remember { mutableStateOf(false) }
    var isTajweedCoachOpen by remember { mutableStateOf(false) }
    var isIslamicQuizOpen by remember { mutableStateOf(false) }
    var activeWhatsNewDialog by remember { mutableStateOf<com.example.service.ReleaseNotesConfig?>(null) }
    var showDawnSplash by remember { mutableStateOf(true) }
    var adhkarCategory by remember { mutableStateOf(AdhkarCategory.MORNING) }

    val authUser by remember(context) { safeAuthStateFlow(context) }
        .collectAsState(initial = safeFirebaseAuthOrNull(context)?.currentUser)

    LaunchedEffect(authUser?.uid) {
        if (authUser == null || safeFirebaseAuthOrNull(context) == null) {
            SadafRemoteConfigStore.reset()
            SadafRemoteConfigStore.loadCachedAppConfig(context.applicationContext)
        } else {
            val adminRepo = runCatching { SadafAdminRepository(context.applicationContext) }.getOrNull()
            if (adminRepo != null) {
                launch {
                    adminRepo.observeAppConfig().collect { config ->
                        SadafRemoteConfigStore.saveCachedAppConfig(context.applicationContext, config)
                        SadafUpdateChecker.evaluateAdminConfigUpdate(config)
                    }
                }
                launch {
                    adminRepo.observePublishedRemoteQuizQuestions().collect { remoteQuestions ->
                        SadafRemoteConfigStore.updateRemoteQuizQuestions(remoteQuestions)
                    }
                }
                launch {
                    adminRepo.observeSupportConfig().collect { supportCfg ->
                        SadafRemoteConfigStore.updateSupportConfig(supportCfg)
                    }
                }
                launch {
                    adminRepo.observePublishedSupportMethods().collect { methods ->
                        SadafRemoteConfigStore.updateSupportMethods(methods)
                    }
                }
                launch {
                    adminRepo.observePublishedDawahCards().collect { cards ->
                        SadafRemoteConfigStore.updateRemoteDawahCards(cards)
                    }
                }
                launch {
                    adminRepo.observeSocialChannels().collect { channels ->
                        SadafRemoteConfigStore.saveCachedSocialChannels(context.applicationContext, channels)
                    }
                }
            }
            val communityRepo = runCatching { com.example.service.SadafCommunityRepository(context.applicationContext) }.getOrNull()
            if (communityRepo != null) {
                launch {
                    communityRepo.observePublishedBroadcasts().collect { broadcasts ->
                        val newest = broadcasts.firstOrNull() ?: return@collect
                        val seenId = userPrefs.settings.value.lastSeenBroadcastId
                        if (newest.id.isNotBlank() && newest.id != seenId) {
                            NotificationHelper.showBroadcastNotification(
                                context = context.applicationContext,
                                notificationId = 5500 + (newest.id.hashCode() and 0xFF),
                                title = "🕌 ${newest.title}",
                                message = newest.body
                            )
                            userPrefs.markBroadcastSeen(newest.id)
                        }
                    }
                }
                launch {
                    communityRepo.observeReleaseNotes().collect { notes ->
                        val seenVersion = userPrefs.settings.value.lastSeenReleaseVersion
                        if (notes.published && notes.versionName.isNotBlank() && notes.versionName != seenVersion && notes.highlights.isNotEmpty()) {
                            activeWhatsNewDialog = notes
                        }
                    }
                }
            }
        }
    }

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
        // Silently check GitHub Releases & Remote Config for newer app versions in background
        launch {
            SadafUpdateChecker.checkForUpdates(context.applicationContext, userInitiated = false)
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
        isSpiritualWirdOpen ||
        isAdminConsoleOpen ||
        isSupportSadafOpen ||
        isWorshipTrackerOpen ||
        isKhatmahCirclesOpen ||
        isLearningPathsOpen ||
        isHajjMirasOpen ||
        isMaherVoiceOpen ||
        isTajweedCoachOpen

    // Comprehensive BackHandler logic
    BackHandler(enabled = isAnySubScreenOpen || currentDestination != MainDestination.HOME) {
        when {
            isCardCreatorOpen -> {
                isCardCreatorOpen = false
                cardCreatorPrefill = null
            }
            activeSurahForReading != null -> {
                activeSurahForReading = null
                activePageForReading = null
            }
            isAdminConsoleOpen -> isAdminConsoleOpen = false
            isSupportSadafOpen -> isSupportSadafOpen = false
            isWorshipTrackerOpen -> isWorshipTrackerOpen = false
            isKhatmahCirclesOpen -> isKhatmahCirclesOpen = false
            isLearningPathsOpen -> isLearningPathsOpen = false
            isHajjMirasOpen -> isHajjMirasOpen = false
            isMaherVoiceOpen -> isMaherVoiceOpen = false
            isTajweedCoachOpen -> isTajweedCoachOpen = false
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
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = if (activeSurahForReading != null) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier
                            .fillMaxHeight()
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                    }
                ) {
            when {
                // Custom Dawah & Visual Tadabbur Card Studio Screen (overlays Mushaf/Tadabbur cleanly)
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

                // Detailed Quran verse reader screen
                activeSurahForReading != null -> {
                    SurahReaderScreen(
                        surahId = activeSurahForReading!!,
                        initialPageNumber = activePageForReading,
                        userPrefs = userPrefs,
                        onShareAsCard = { ayahText, refTitle ->
                            cardCreatorPrefill = ayahText to refTitle
                            isCardCreatorOpen = true
                        },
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

                // Hidden Sadaf Admin Management Console (restricted to verified admins)
                isAdminConsoleOpen -> {
                    SadafAdminScreen(
                        initialTab = adminInitialTab,
                        onBack = { isAdminConsoleOpen = false }
                    )
                }

                // Voluntary Support & Donation Screen for «سَدْف»
                isSupportSadafOpen -> {
                    SupportSadafScreen(
                        onOpenSettingsForSignIn = {
                            isSupportSadafOpen = false
                            currentDestination = MainDestination.SETTINGS
                        },
                        onOpenAdminSupportManager = {
                            isSupportSadafOpen = false
                            adminInitialTab = 5
                            isAdminConsoleOpen = true
                        },
                        onBack = { isSupportSadafOpen = false }
                    )
                }

                // Daily Worship & Voluntary Fasting Tracker
                isWorshipTrackerOpen -> {
                    WorshipTrackerScreen(
                        onBack = { isWorshipTrackerOpen = false }
                    )
                }

                // Multi-User Group & Family Khatmah Circles
                isKhatmahCirclesOpen -> {
                    KhatmahCirclesScreen(
                        onOpenJuzPage = { pageNum ->
                            val surah = com.example.data.QuranData.getSurahForPage(pageNum)
                            isKhatmahCirclesOpen = false
                            activePageForReading = pageNum
                            activeSurahForReading = surah.id
                        },
                        onOpenCloudAccount = {
                            isKhatmahCirclesOpen = false
                            currentDestination = MainDestination.SETTINGS
                        },
                        onBack = { isKhatmahCirclesOpen = false }
                    )
                }

                // Structured Islamic Learning Paths with Completion Certificates
                isLearningPathsOpen -> {
                    LearningPathsScreen(
                        userPrefs = userPrefs,
                        onBack = { isLearningPathsOpen = false }
                    )
                }

                // Interactive Hajj & Umrah Manasik Guide + Miras Inheritance Calculator
                isHajjMirasOpen -> {
                    HajjAndMirasScreen(
                        onBack = { isHajjMirasOpen = false }
                    )
                }

                // Direct Maher Live Voice Recitation Screen
                isMaherVoiceOpen -> {
                    MaherVoiceRecitationScreen(
                        userPrefs = userPrefs,
                        initialPage = userPrefs.settings.value.bookmark?.pageNumber ?: 1,
                        onBack = { isMaherVoiceOpen = false }
                    )
                }

                // Direct Interactive Tajweed Coach Screen
                isTajweedCoachOpen -> {
                    TajweedCoachScreen(
                        userPrefs = userPrefs,
                        onBack = { isTajweedCoachOpen = false }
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
                                onOpenSupportSadaf = { isSupportSadafOpen = true },
                                onOpenWorshipTracker = { isWorshipTrackerOpen = true },
                                onOpenKhatmahCircles = { isKhatmahCirclesOpen = true },
                                onOpenLearningPaths = { isLearningPathsOpen = true },
                                onOpenHajjMiras = { isHajjMirasOpen = true },
                                onOpenMaherVoice = { isMaherVoiceOpen = true },
                                onOpenTajweedCoach = { isTajweedCoachOpen = true },
                                onOpenIslamicQuiz = { isIslamicQuizOpen = true },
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
                                onOpenHifzStudio = { isHifzStudioOpen = true },
                                onShareAsCard = { ayahText, refTitle ->
                                    cardCreatorPrefill = ayahText to refTitle
                                    isCardCreatorOpen = true
                                }
                            )
                        }
                        MainDestination.TASBEEH -> {
                            TasbeehScreen(
                                userPrefs = userPrefs
                            )
                        }
                        MainDestination.ADHKAR -> {
                            AdhkarScreen(
                                initialCategory = adhkarCategory,
                                userPrefs = userPrefs,
                                onShareAsCard = { dhikrText, sourceLabel ->
                                    cardCreatorPrefill = dhikrText to sourceLabel
                                    isCardCreatorOpen = true
                                }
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
                                onOpenSupportSadaf = { isSupportSadafOpen = true },
                                onOpenAdminConsole = {
                                    adminInitialTab = 0
                                    isAdminConsoleOpen = true
                                },
                                onOpenAdminSocialChannels = {
                                    adminInitialTab = 9
                                    isAdminConsoleOpen = true
                                },
                                onBack = { currentDestination = MainDestination.HOME }
                            )
                        }
                    }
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

    // Direct Islamic Quiz Game Dialog (launched from Home)
    if (isIslamicQuizOpen) {
        IslamicQuizGameDialog(
            userPrefs = userPrefs,
            onDismiss = { isIslamicQuizOpen = false }
        )
    }

    // What's New Release Notes Dialog (auto-shown once per published version)
    activeWhatsNewDialog?.let { notes ->
        AlertDialog(
            onDismissRequest = {
                userPrefs.markReleaseVersionSeen(notes.versionName)
                activeWhatsNewDialog = null
            },
            title = {
                Column {
                    Text(notes.title.ifBlank { "ما الجديد في تطبيق سَدْف" }, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("الإصدار ${notes.versionName}", fontSize = 12.sp, color = IslamicGreenPrimary, fontWeight = FontWeight.SemiBold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    notes.highlights.forEach { bullet ->
                        Text("• $bullet", fontSize = 13.5.sp, lineHeight = 20.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        userPrefs.markReleaseVersionSeen(notes.versionName)
                        activeWhatsNewDialog = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Text("رائع، ابدأ التصفح", fontWeight = FontWeight.Bold)
                }
            }
        )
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
