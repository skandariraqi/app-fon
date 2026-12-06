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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.AdhkarCategory
import com.example.service.LocationHelper
import com.example.service.NotificationHelper
import com.example.service.QuranAudioController
import com.example.service.UserPreferencesRepository
import com.example.ui.components.MainDestination
import com.example.ui.screens.*
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Create notification channel
        NotificationHelper.createNotificationChannel(this)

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
    var adhkarCategory by remember { mutableStateOf(AdhkarCategory.MORNING) }

    // Request POST_NOTIFICATIONS on Android 13+
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* result handled gracefully */ }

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
        // Automatically detect and reverse-geocode user location if permission is granted
        if (userPrefs.settings.value.useAutoLocation && LocationHelper.hasLocationPermission(context)) {
            val resolved = LocationHelper.detectAndResolveLocation(context)
            if (resolved != null) {
                userPrefs.saveAutoDetectedLocation(resolved)
            }
        }
    }

    // Comprehensive BackHandler logic
    BackHandler(
        enabled = activeSurahForReading != null || isPrayerTimesOpen || isNearestMosqueOpen || isKhatmahPlannerOpen || isCardCreatorOpen || currentDestination != MainDestination.HOME
    ) {
        when {
            activeSurahForReading != null -> {
                activeSurahForReading = null
                activePageForReading = null
            }
            isPrayerTimesOpen -> isPrayerTimesOpen = false
            isNearestMosqueOpen -> isNearestMosqueOpen = false
            isKhatmahPlannerOpen -> isKhatmahPlannerOpen = false
            isCardCreatorOpen -> isCardCreatorOpen = false
            currentDestination != MainDestination.HOME -> currentDestination = MainDestination.HOME
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            // Only show bottom navigation when not in full-screen reader, prayer times, mosque radar, khatmah, or card creator
            if (activeSurahForReading == null && !isPrayerTimesOpen && !isNearestMosqueOpen && !isKhatmahPlannerOpen && !isCardCreatorOpen) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.testTag("main_bottom_nav")
                ) {
                    MainDestination.values().forEach { destination ->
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

                // Custom Dawah Card Creator Screen
                isCardCreatorOpen -> {
                    DawahCardCreatorScreen(
                        onBack = { isCardCreatorOpen = false }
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
                                onOpenCardCreator = { isCardCreatorOpen = true },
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
                                initialCategory = adhkarCategory
                            )
                        }
                        MainDestination.LIBRARY -> {
                            LibraryScreen(
                                onOpenCardCreator = { isCardCreatorOpen = true }
                            )
                        }
                        MainDestination.SETTINGS -> {
                            SettingsScreen(
                                userPrefs = userPrefs,
                                onBack = { currentDestination = MainDestination.HOME }
                            )
                        }
                    }
                }
            }
        }
    }
}
