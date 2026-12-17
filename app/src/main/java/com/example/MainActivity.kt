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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
        if (!isChangingConfigurations) {
            // Preserve active background Quran recitation controlled by QuranMediaNotificationService
            val quranAudio = QuranAudioController.getInstance()
            if (!quranAudio.state.value.isPlaying) {
                quranAudio.stop()
            }
            com.example.service.AthanPlaybackService.stopAthan(this)
            com.example.service.TajweedAudioPlayer.getInstance().stop()
            com.example.service.LibraryTtsController.shutdownIfInitialized()
        }
    }
}

@Composable
fun IslamicMainApp(userPrefs: UserPreferencesRepository) {
    val context = LocalContext.current

    var currentDestinationName by rememberSaveable { mutableStateOf(MainDestination.HOME.name) }
    val currentDestination = runCatching { MainDestination.valueOf(currentDestinationName) }.getOrDefault(MainDestination.HOME)
    fun navigateToDestination(dest: MainDestination) {
        currentDestinationName = dest.name
    }

    var activeSurahForReading by rememberSaveable { mutableStateOf<Int?>(null) }
    var activePageForReading by rememberSaveable { mutableStateOf<Int?>(null) }
    var returnToScreenAfterMushaf by rememberSaveable { mutableStateOf<String?>(null) }
    var returnToPrayerAfterMosque by rememberSaveable { mutableStateOf(false) }

    var isPrayerTimesOpen by rememberSaveable { mutableStateOf(false) }
    var isNearestMosqueOpen by rememberSaveable { mutableStateOf(false) }
    var isKhatmahPlannerOpen by rememberSaveable { mutableStateOf(false) }
    var isCardCreatorOpen by rememberSaveable { mutableStateOf(false) }
    var cardCreatorPrefillText by rememberSaveable { mutableStateOf<String?>(null) }
    var cardCreatorPrefillSource by rememberSaveable { mutableStateOf<String?>(null) }
    var isOfflineDownloadsOpen by rememberSaveable { mutableStateOf(false) }
    var isTadabburJournalOpen by rememberSaveable { mutableStateOf(false) }
    var isHifzStudioOpen by rememberSaveable { mutableStateOf(false) }
    var isZakatSeasonsOpen by rememberSaveable { mutableStateOf(false) }
    var isHijriCalendarOpen by rememberSaveable { mutableStateOf(false) }
    var hijriCalendarInitialTab by rememberSaveable { mutableIntStateOf(0) }
    var isSpiritualWirdOpen by rememberSaveable { mutableStateOf(false) }
    var isAdminConsoleOpen by rememberSaveable { mutableStateOf(false) }
    var adminInitialTab by rememberSaveable { mutableIntStateOf(0) }
    var isSupportSadafOpen by rememberSaveable { mutableStateOf(false) }
    var isWorshipTrackerOpen by rememberSaveable { mutableStateOf(false) }
    var isKhatmahCirclesOpen by rememberSaveable { mutableStateOf(false) }
    var isLearningPathsOpen by rememberSaveable { mutableStateOf(false) }
    var isHajjMirasOpen by rememberSaveable { mutableStateOf(false) }
    var isMaherVoiceOpen by rememberSaveable { mutableStateOf(false) }
    var isTajweedCoachOpen by rememberSaveable { mutableStateOf(false) }
    var tajweedCoachInitialRuleId by rememberSaveable { mutableStateOf<String?>(null) }
    var isQiyamMushafOpen by rememberSaveable { mutableStateOf(false) }
    var isIslamicQuizOpen by rememberSaveable { mutableStateOf(false) }
    var activeWhatsNewDialog by remember { mutableStateOf<com.example.service.ReleaseNotesConfig?>(null) }
    var showDawnSplash by rememberSaveable { mutableStateOf(true) }
    var launchPromptsCompleted by rememberSaveable { mutableStateOf(false) }
    var adhkarCategoryName by rememberSaveable { mutableStateOf(AdhkarCategory.MORNING.name) }
    val adhkarCategory = runCatching { AdhkarCategory.valueOf(adhkarCategoryName) }.getOrDefault(AdhkarCategory.MORNING)
    var adhkarOpenPersonalDuas by rememberSaveable { mutableStateOf(false) }
    var libraryInitialTab by rememberSaveable { mutableIntStateOf(0) }

    fun closeMushafAndRestoreParent() {
        activeSurahForReading = null
        activePageForReading = null
        when (returnToScreenAfterMushaf) {
            "hifz" -> isHifzStudioOpen = true
            "khatmah_planner" -> isKhatmahPlannerOpen = true
            "khatmah_circles" -> isKhatmahCirclesOpen = true
            "tadabbur" -> isTadabburJournalOpen = true
            "offline" -> isOfflineDownloadsOpen = true
        }
        returnToScreenAfterMushaf = null
    }

    fun closeNearestMosqueAndRestoreParent() {
        isNearestMosqueOpen = false
        if (returnToPrayerAfterMosque) {
            returnToPrayerAfterMosque = false
            isPrayerTimesOpen = true
        }
    }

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
            launch {
                runCatching {
                    val s = userPrefs.settings.value
                    val hint = s.autoLocationCountry.ifBlank { s.autoLocationCountryCode }
                    com.example.service.SadafAdminAnalyticsRepository(context.applicationContext)
                        .recordSessionHeartbeat(countryHint = hint)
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

    val coroutineScope = rememberCoroutineScope()
    val onboardingLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            coroutineScope.launch {
                val resolved = LocationHelper.detectAndResolveLocation(context)
                if (resolved != null) {
                    userPrefs.saveAutoDetectedLocation(resolved)
                    SadafPrayerWidgetProvider.updateAllWidgets(context)
                    PrayerReminderScheduler.scheduleNext(context)
                }
            }
        }
    }

    val userSettingsState by userPrefs.settings.collectAsState()
    val needsOnboarding = !userSettingsState.onboardingCompleted

    LaunchedEffect(Unit) {
        if (showDawnSplash) {
            kotlinx.coroutines.delay(1500L)
            showDawnSplash = false
        }
        // Automatically detect and reverse-geocode user location if permission is granted (silent background work)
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

    // Defer interactive system prompts (notification permission + Google One-Tap) until after Dawn Splash & onboarding finish
    LaunchedEffect(showDawnSplash, needsOnboarding) {
        if (!showDawnSplash && !needsOnboarding && !launchPromptsCompleted) {
            launchPromptsCompleted = true
            kotlinx.coroutines.delay(300L)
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
        }
    }

    val isAnySubScreenOpen = activeSurahForReading != null ||
        isQiyamMushafOpen ||
        isPrayerTimesOpen ||
        isNearestMosqueOpen ||
        isKhatmahPlannerOpen ||
        isCardCreatorOpen ||
        isOfflineDownloadsOpen ||
        isTadabburJournalOpen ||
        isHifzStudioOpen ||
        isZakatSeasonsOpen ||
        isHijriCalendarOpen ||
        isSpiritualWirdOpen ||
        isAdminConsoleOpen ||
        isSupportSadafOpen ||
        isWorshipTrackerOpen ||
        isKhatmahCirclesOpen ||
        isLearningPathsOpen ||
        isHajjMirasOpen ||
        isMaherVoiceOpen ||
        isTajweedCoachOpen

    // Comprehensive BackHandler logic with parent-screen restoration
    BackHandler(enabled = isAnySubScreenOpen || currentDestination != MainDestination.HOME) {
        when {
            isCardCreatorOpen -> {
                isCardCreatorOpen = false
                cardCreatorPrefillText = null
                cardCreatorPrefillSource = null
            }
            isQiyamMushafOpen -> {
                isQiyamMushafOpen = false
            }
            activeSurahForReading != null -> {
                closeMushafAndRestoreParent()
            }
            isAdminConsoleOpen -> isAdminConsoleOpen = false
            isSupportSadafOpen -> isSupportSadafOpen = false
            isWorshipTrackerOpen -> isWorshipTrackerOpen = false
            isKhatmahCirclesOpen -> isKhatmahCirclesOpen = false
            isLearningPathsOpen -> isLearningPathsOpen = false
            isHajjMirasOpen -> isHajjMirasOpen = false
            isMaherVoiceOpen -> isMaherVoiceOpen = false
            isTajweedCoachOpen -> {
                isTajweedCoachOpen = false
                tajweedCoachInitialRuleId = null
            }
            isHifzStudioOpen -> isHifzStudioOpen = false
            isHijriCalendarOpen -> isHijriCalendarOpen = false
            isZakatSeasonsOpen -> isZakatSeasonsOpen = false
            isSpiritualWirdOpen -> isSpiritualWirdOpen = false
            isOfflineDownloadsOpen -> isOfflineDownloadsOpen = false
            isTadabburJournalOpen -> isTadabburJournalOpen = false
            isNearestMosqueOpen -> closeNearestMosqueAndRestoreParent()
            isPrayerTimesOpen -> isPrayerTimesOpen = false
            isKhatmahPlannerOpen -> isKhatmahPlannerOpen = false
            currentDestination != MainDestination.HOME -> navigateToDestination(MainDestination.HOME)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp
        val showPrimaryNav = !isAnySubScreenOpen && currentDestination != MainDestination.SETTINGS

        Row(modifier = Modifier.fillMaxSize()) {
            // Adaptive NavigationRail for Tablets / Foldables (>= 600.dp)
            if (isWideScreen && showPrimaryNav) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
                        .testTag("main_nav_rail")
                ) {
                    Spacer(Modifier.height(12.dp))
                    MainDestination.bottomNavItems.forEach { destination ->
                        val isSelected = currentDestination == destination
                        NavigationRailItem(
                            selected = isSelected,
                            onClick = {
                                if (destination == MainDestination.LIBRARY && currentDestination != MainDestination.LIBRARY) {
                                    libraryInitialTab = 0
                                }
                                if (destination == MainDestination.ADHKAR) {
                                    adhkarOpenPersonalDuas = false
                                }
                                navigateToDestination(destination)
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
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = IslamicGreenPrimary,
                                selectedTextColor = IslamicGreenPrimary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("nav_rail_item_${destination.name.lowercase()}")
                        )
                    }
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                bottomBar = {
                    // Compact phone bottom navigation
                    if (!isWideScreen && showPrimaryNav) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.testTag("main_bottom_nav")
                        ) {
                            MainDestination.bottomNavItems.forEach { destination ->
                                val isSelected = currentDestination == destination
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = {
                                        if (destination == MainDestination.LIBRARY && currentDestination != MainDestination.LIBRARY) {
                                            libraryInitialTab = 0
                                        }
                                        if (destination == MainDestination.ADHKAR) {
                                            adhkarOpenPersonalDuas = false
                                        }
                                        navigateToDestination(destination)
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
                            modifier = if (activeSurahForReading != null || isQiyamMushafOpen) {
                                Modifier.fillMaxSize()
                            } else {
                                Modifier
                                    .fillMaxHeight()
                                    .widthIn(max = if (isWideScreen) 840.dp else 760.dp)
                                    .fillMaxWidth()
                            }
                        ) {
            when {
                // Dedicated Qiyam al-Layl Auto-Scroll Mushaf Screen
                isQiyamMushafOpen -> {
                    QiyamMushafScreen(
                        userPrefs = userPrefs,
                        onBack = { isQiyamMushafOpen = false }
                    )
                }

                // Custom Dawah & Visual Tadabbur Card Studio Screen (overlays Mushaf/Tadabbur cleanly)
                isCardCreatorOpen -> {
                    DawahCardCreatorScreen(
                        initialText = cardCreatorPrefillText,
                        initialSource = cardCreatorPrefillSource,
                        onBack = {
                            isCardCreatorOpen = false
                            cardCreatorPrefillText = null
                            cardCreatorPrefillSource = null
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
                            cardCreatorPrefillText = ayahText
                            cardCreatorPrefillSource = refTitle
                            isCardCreatorOpen = true
                        },
                        onBack = { closeMushafAndRestoreParent() }
                    )
                }

                // Nearest Mosque Radar & GPS Map Screen
                isNearestMosqueOpen -> {
                    NearestMosqueScreen(
                        userPrefs = userPrefs,
                        onBack = { closeNearestMosqueAndRestoreParent() }
                    )
                }

                // Smart Khatmah Planner Screen
                isKhatmahPlannerOpen -> {
                    KhatmahPlannerScreen(
                        userPrefs = userPrefs,
                        onOpenSurahPage = { pageNum ->
                            val surah = com.example.data.QuranData.getSurahForPage(pageNum)
                            returnToScreenAfterMushaf = "khatmah_planner"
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
                            returnToScreenAfterMushaf = "hifz"
                            isHifzStudioOpen = false
                            activePageForReading = null
                            activeSurahForReading = surahId
                        },
                        onBack = { isHifzStudioOpen = false }
                    )
                }

                // Dedicated Interactive Hijri Calendar, Monthly/Ramadan Imsakiya & Converter
                isHijriCalendarOpen -> {
                    HijriCalendarScreen(
                        userPrefs = userPrefs,
                        initialTab = hijriCalendarInitialTab,
                        onShareAsCard = { text, source ->
                            isHijriCalendarOpen = false
                            cardCreatorPrefillText = text
                            cardCreatorPrefillSource = source
                            isCardCreatorOpen = true
                        },
                        onBack = { isHijriCalendarOpen = false }
                    )
                }

                // Zakat Calculator & Hijri Sacred Seasons Screen
                isZakatSeasonsOpen -> {
                    ZakatAndSeasonsScreen(
                        hijriDayOffset = userPrefs.settings.collectAsState().value.hijriDayOffset,
                        onOpenFullCalendar = {
                            isZakatSeasonsOpen = false
                            hijriCalendarInitialTab = 0
                            isHijriCalendarOpen = true
                        },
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
                            returnToScreenAfterMushaf = "offline"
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
                            returnToScreenAfterMushaf = "tadabbur"
                            isTadabburJournalOpen = false
                            activePageForReading = pageNum
                            activeSurahForReading = surah.id
                        },
                        onShareAsCard = { noteText, refTitle ->
                            cardCreatorPrefillText = noteText
                            cardCreatorPrefillSource = refTitle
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
                            returnToPrayerAfterMosque = true
                            isPrayerTimesOpen = false
                            isNearestMosqueOpen = true
                        },
                        onOpenHijriCalendar = { tabIdx ->
                            isPrayerTimesOpen = false
                            hijriCalendarInitialTab = tabIdx
                            isHijriCalendarOpen = true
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
                            navigateToDestination(MainDestination.SETTINGS)
                        },
                        onOpenAdminSupportManager = {
                            isSupportSadafOpen = false
                            adminInitialTab = SadafAdminTab.SUPPORT
                            isAdminConsoleOpen = true
                        },
                        onBack = { isSupportSadafOpen = false }
                    )
                }

                // Daily Worship, Monthly Heatmap & Qada Tracker
                isWorshipTrackerOpen -> {
                    WorshipTrackerScreen(
                        userPrefs = userPrefs,
                        onOpenDailyWird = {
                            isWorshipTrackerOpen = false
                            isSpiritualWirdOpen = true
                        },
                        onBack = { isWorshipTrackerOpen = false }
                    )
                }

                // Multi-User Group & Family Khatmah Circles
                isKhatmahCirclesOpen -> {
                    KhatmahCirclesScreen(
                        onOpenJuzPage = { pageNum ->
                            val surah = com.example.data.QuranData.getSurahForPage(pageNum)
                            returnToScreenAfterMushaf = "khatmah_circles"
                            isKhatmahCirclesOpen = false
                            activePageForReading = pageNum
                            activeSurahForReading = surah.id
                        },
                        onOpenCloudAccount = {
                            isKhatmahCirclesOpen = false
                            navigateToDestination(MainDestination.SETTINGS)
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
                        userPrefs = userPrefs,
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
                        initialRuleId = tajweedCoachInitialRuleId,
                        onBack = {
                            isTajweedCoachOpen = false
                            tajweedCoachInitialRuleId = null
                        }
                    )
                }

                // Main destinations
                else -> {
                    when (currentDestination) {
                        MainDestination.HOME -> {
                            HomeScreen(
                                userPrefs = userPrefs,
                                onNavigateDestination = { dest ->
                                    if (dest == MainDestination.LIBRARY) libraryInitialTab = 0
                                    navigateToDestination(dest)
                                },
                                onOpenNamesOfAllah = {
                                    libraryInitialTab = 10
                                    navigateToDestination(MainDestination.LIBRARY)
                                },
                                onOpenPrayerTimes = { isPrayerTimesOpen = true },
                                onOpenNearestMosques = {
                                    returnToPrayerAfterMosque = false
                                    isNearestMosqueOpen = true
                                },
                                onOpenKhatmahPlanner = { isKhatmahPlannerOpen = true },
                                onOpenCardCreator = {
                                    cardCreatorPrefillText = null
                                    cardCreatorPrefillSource = null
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
                                onOpenTajweedCoach = {
                                    tajweedCoachInitialRuleId = null
                                    isTajweedCoachOpen = true
                                },
                                onOpenIslamicQuiz = { isIslamicQuizOpen = true },
                                onOpenHijriCalendar = { tabIdx ->
                                    hijriCalendarInitialTab = tabIdx
                                    isHijriCalendarOpen = true
                                },
                                onOpenPersonalDuas = {
                                    adhkarOpenPersonalDuas = true
                                    navigateToDestination(MainDestination.ADHKAR)
                                },
                                onOpenQiyamMushaf = { isQiyamMushafOpen = true },
                                onOpenSurah = { surahId ->
                                    returnToScreenAfterMushaf = null
                                    activePageForReading = null
                                    activeSurahForReading = surahId
                                },
                                onOpenPage = { pageNum ->
                                    val surah = com.example.data.QuranData.getSurahForPage(pageNum)
                                    returnToScreenAfterMushaf = null
                                    activePageForReading = pageNum
                                    activeSurahForReading = surah.id
                                },
                                onOpenAdhkarCategory = { cat ->
                                    adhkarOpenPersonalDuas = false
                                    adhkarCategoryName = cat.name
                                }
                            )
                        }
                        MainDestination.QURAN -> {
                            QuranScreen(
                                userPrefs = userPrefs,
                                onOpenSurah = { surahId ->
                                    returnToScreenAfterMushaf = null
                                    activePageForReading = null
                                    activeSurahForReading = surahId
                                },
                                onOpenPage = { pageNum ->
                                    val surah = com.example.data.QuranData.getSurahForPage(pageNum)
                                    returnToScreenAfterMushaf = null
                                    activePageForReading = pageNum
                                    activeSurahForReading = surah.id
                                },
                                onOpenQiyamMushaf = { isQiyamMushafOpen = true },
                                onOpenOfflineDownloads = { isOfflineDownloadsOpen = true },
                                onOpenTadabburJournal = { isTadabburJournalOpen = true },
                                onOpenHifzStudio = { isHifzStudioOpen = true },
                                onShareAsCard = { ayahText, refTitle ->
                                    cardCreatorPrefillText = ayahText
                                    cardCreatorPrefillSource = refTitle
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
                                openPersonalDuasInitially = adhkarOpenPersonalDuas,
                                userPrefs = userPrefs,
                                onShareAsCard = { dhikrText, sourceLabel ->
                                    cardCreatorPrefillText = dhikrText
                                    cardCreatorPrefillSource = sourceLabel
                                    isCardCreatorOpen = true
                                }
                            )
                        }
                        MainDestination.LIBRARY -> {
                            LibraryScreen(
                                userPrefs = userPrefs,
                                initialTab = libraryInitialTab,
                                onOpenTajweedCoach = { ruleId ->
                                    tajweedCoachInitialRuleId = ruleId
                                    isTajweedCoachOpen = true
                                },
                                onOpenCardCreator = {
                                    cardCreatorPrefillText = null
                                    cardCreatorPrefillSource = null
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
                                    adminInitialTab = SadafAdminTab.OVERVIEW
                                    isAdminConsoleOpen = true
                                },
                                onOpenAdminSocialChannels = {
                                    adminInitialTab = SadafAdminTab.SOCIAL
                                    isAdminConsoleOpen = true
                                },
                                onBack = { navigateToDestination(MainDestination.HOME) }
                            )
                        }
                    }
                }
            }
                }
            }
        }
        }
        }

        // Global Floating Stop-Athan Banner visible on ANY screen while Athan is playing
        val athanController = remember { com.example.service.AthanPlayerController.getInstance() }
        val isAthanPlayingGlobal by athanController.isPlaying.collectAsState()
        val activeAthanPrayer by athanController.activePrayerName.collectAsState()
        val activeAthanMuadhin by athanController.currentMuadhin.collectAsState()
        AnimatedVisibility(
            visible = isAthanPlayingGlobal,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF991B1B),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .testTag("global_athan_stop_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = if (activeAthanPrayer.isNotBlank()) "يُرفع الآن أذان $activeAthanPrayer" else "الأذان يعمل الآن",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeAthanMuadhin.name,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Button(
                        onClick = { com.example.service.AthanPlaybackService.stopAthan(context) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF991B1B)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("global_athan_stop_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إيقاف الأذان", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                }
            }
        }

    // First-run 3-step Onboarding Overlay for brand-new installs
    if (needsOnboarding && !showDawnSplash) {
        SadafOnboardingScreen(
            userPrefs = userPrefs,
            onRequestGpsLocation = {
                onboardingLocationLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            },
            onCompleted = { /* onboardingCompleted StateFlow updates automatically */ }
        )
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
