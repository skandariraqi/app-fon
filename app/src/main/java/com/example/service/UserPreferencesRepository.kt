package com.example.service

import android.content.Context
import android.content.SharedPreferences
import com.example.data.QuranData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MemorizeStatus(val label: String) {
    NOT_STARTED("لم يبدأ"),
    MEMORIZING("قيد الحفظ"),
    MEMORIZED("تم الحفظ بنجاح"),
    NEEDS_REVIEW("يحتاج مراجعة")
}

data class Bookmark(
    val surahId: Int,
    val surahName: String,
    val ayahNumber: Int,
    val dateFormatted: String,
    val pageNumber: Int = 1
)

data class MushafBookmark(
    val id: String,          // e.g. "khatmah", "hifz", "tadabbur", "review", or custom
    val label: String,       // e.g. "فاصل الختمة"
    val colorId: String,     // "red" | "emerald" | "blue" | "gold"
    val pageNumber: Int,
    val surahId: Int,
    val surahName: String,
    val ayahNumber: Int,
    val dateFormatted: String
)

data class LocalTadabburEntry(
    val id: String,
    val sourceType: String,   // "AYAH", "LIBRARY", "GENERAL"
    val referenceTitle: String,
    val surahId: Int = 0,
    val ayahNumber: Int = 0,
    val pageNumber: Int = 0,
    val noteText: String,
    val tag: String = "تدبر",
    val dateFormatted: String
)

data class HifzReviewRecord(
    val surahId: Int,
    val reviewCount: Int = 1,
    val intervalDays: Int = 1,
    val nextDueEpochDay: Long = 0L,
    val lastReviewedDate: String = ""
)

data class PersonalDuaEntry(
    val id: String,
    val title: String,
    val text: String,
    val category: String = "دعاء خاص",
    val isFavorite: Boolean = false,
    val createdDate: String = ""
)

data class UserSettings(
    val selectedCityId: String = "makkah",
    val bookmark: Bookmark? = null,
    val tasbihCount: Int = 0,
    val tasbihTarget: Int = 33,
    val tasbihDailyCount: Int = 0,
    val tasbihLifetimeCount: Int = 0,
    val currentDhikr: String = "أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ وَأَتُوبُ إِلَيْهِ",
    val tasbihVibration: Boolean = true,
    val tasbihSound: Boolean = true,
    val prayerNotifications: Boolean = true,
    val morningAdhkarReminder: Boolean = true,
    val eveningAdhkarReminder: Boolean = true,
    val fridayKahfReminder: Boolean = true,
    val mushafPaperTheme: String = "parchment",
    val mushafViewMode: String = "mushaf_page",
    val khatmahDays: Int = 30,
    val khatmahPagesRead: Int = 0,
    val selectedMuadhinId: String = "makkah",
    val athanFajr: Boolean = true,
    val athanDhuhr: Boolean = true,
    val athanAsr: Boolean = true,
    val athanMaghrib: Boolean = true,
    val athanIsha: Boolean = true,
    val prePrayerReminder: Boolean = true,
    val prePrayerLeadMinutes: Int = 10,
    val prayerAlertMode: String = "athan", // "athan", "chime", "silent"
    val themeMode: String = "system", // "light", "dark", "system"
    val accentColor: String = "emerald", // "emerald", "gold", "navy"
    val morningReminderTime: String = "06:30",
    val eveningReminderTime: String = "17:30",
    val khatmahReminder: Boolean = true,
    val tasbihMilestoneVibration: Boolean = true,
    val tasbihWeeklyHistory: List<Pair<String, Int>> = emptyList(),
    val useAutoLocation: Boolean = true,
    val autoLocationLat: Double = Double.NaN,
    val autoLocationLon: Double = Double.NaN,
    val autoLocationName: String = "",
    val autoLocationCountry: String = "",
    val autoLocationCountryCode: String = "",
    val autoLocationTzOffset: Double = 3.0,
    val calculationMethodId: String = PrayerCalculationMethod.AUTO.id,
    val asrMadhabId: String = AsrMadhab.SHAFI.id,
    val savedLibraryIds: Set<String> = emptySet(),
    val quizTotalXp: Int = 0,
    val quizHighScore: Int = 0,
    val quizBestStreak: Int = 0,
    val quizGamesPlayed: Int = 0,
    val quizCorrectTotal: Int = 0,
    val quizSoundEnabled: Boolean = true,
    val mushafBookmarks: List<MushafBookmark> = emptyList(),
    val mushafReadPages: Set<Int> = emptySet(),
    val mushafFontSizeSp: Int = 22,
    val mushafKeepScreenOn: Boolean = true,
    val localTadabburNotes: List<LocalTadabburEntry> = emptyList(),
    val hifzReviewRecords: Map<Int, HifzReviewRecord> = emptyMap(),
    val dailyWirdChecked: Set<String> = emptySet(),
    val dailyWirdWeeklyHistory: List<Pair<String, Int>> = emptyList(),
    val dailyWirdStreakDays: Int = 0,
    val completedLearningLessons: Set<String> = emptySet(),
    val lastSeenBroadcastId: String = "",
    val lastSeenReleaseVersion: String = "",
    val mushafTajweedColorEnabled: Boolean = true,
    val mushafAutoScrollSpeed: Int = 0, // 0=off, 1=slow, 2=medium, 3=fast
    val hifzMistakeMarks: Map<String, String> = emptyMap(), // "surahId:ayahNum:wordIdx" -> "amber" | "red"
    val quranWeeklyPagesHistory: List<Pair<String, Int>> = emptyList(),
    val quranWeeklyMinutesHistory: List<Pair<String, Int>> = emptyList(),
    val hifzDailyNewPagesTarget: Int = 1,
    val hifzNearReviewPages: Int = 5,
    val hifzFarReviewPages: Int = 10,
    val tajweedReviewLessonIds: Set<String> = emptySet(),
    val hifzDailyPlanDone: Set<String> = emptySet(),
    val khatmahDailyPrayersDone: Set<String> = emptySet(),
    val hajjModeIsTawaf: Boolean = true,
    val hajjTawafRound: Int = 0,
    val hajjSaiRound: Int = 0,
    val hijriDayOffset: Int = 0, // -2..+2 manual moon-sighting adjustment
    val fastingSunnahReminder: Boolean = true, // Eve of White Days & Mon/Thu reminders
    val personalDuas: List<PersonalDuaEntry> = emptyList(),
    val qadaFastingTotal: Int = 0,
    val qadaFastingCompleted: Int = 0,
    val qadaFajr: Int = 0,
    val qadaDhuhr: Int = 0,
    val qadaAsr: Int = 0,
    val qadaMaghrib: Int = 0,
    val qadaIsha: Int = 0,
    val maherSessionsCompleted: Int = 0,
    val maherBestAccuracy: Int = 0,
    val onboardingCompleted: Boolean = true,
    val pinnedHomeShortcutIds: List<String> = DEFAULT_HOME_SHORTCUT_IDS,
    val respectSilentModeForAthan: Boolean = true,
    val prayerAdjustFajr: Int = 0,
    val prayerAdjustSunrise: Int = 0,
    val prayerAdjustDhuhr: Int = 0,
    val prayerAdjustAsr: Int = 0,
    val prayerAdjustMaghrib: Int = 0,
    val prayerAdjustIsha: Int = 0,
    val qiyamSurahNumber: Int = 1,
    val qiyamAyahIndex: Int = 0,
    val qiyamScrollSpeed: Float = 1.0f,
    val qiyamFontSizeSp: Int = 28,
    val qiyamThemeId: String = "oled" // "oled", "emerald", "warm"
) {
    fun prayerTimeAdjustments(): PrayerTimeAdjustments = PrayerTimeAdjustments(
        fajr = prayerAdjustFajr,
        sunrise = prayerAdjustSunrise,
        dhuhr = prayerAdjustDhuhr,
        asr = prayerAdjustAsr,
        maghrib = prayerAdjustMaghrib,
        isha = prayerAdjustIsha
    )

    companion object {
        val DEFAULT_HOME_SHORTCUT_IDS: List<String> = listOf(
            "mushaf",
            "qiyam",
            "tajweed",
            "maher",
            "prayer",
            "adhkar"
        )
    }
}

class UserPreferencesRepository(context: Context) {
    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences("zad_al_muslim_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    private val _memorizeMap = MutableStateFlow(loadMemorizationMap())
    val memorizeMap: StateFlow<Map<Int, MemorizeStatus>> = _memorizeMap.asStateFlow()

    init {
        // Reset daily count if date changed
        checkDailyReset()
    }

    private fun todayKey(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    private fun buildWeeklyTasbihHistory(todayCountOverride: Int? = null): List<Pair<String, Int>> {
        val keyFormat = SimpleDateFormat("yyyyMMdd", Locale.US)
        val dayFormat = SimpleDateFormat("EEE", Locale("ar"))
        val cal = java.util.Calendar.getInstance()
        val result = mutableListOf<Pair<String, Int>>()
        for (offset in 6 downTo 0) {
            cal.time = Date()
            cal.add(java.util.Calendar.DAY_OF_YEAR, -offset)
            val key = keyFormat.format(cal.time)
            val label = if (offset == 0) "اليوم" else dayFormat.format(cal.time)
            val count = if (offset == 0 && todayCountOverride != null) {
                todayCountOverride
            } else {
                prefs.getInt("tasbih_day_$key", 0)
            }
            result.add(label to count)
        }
        return result
    }

    private fun buildWeeklyWirdHistory(todayOverrideCount: Int? = null): List<Pair<String, Int>> {
        val keyFormat = SimpleDateFormat("yyyyMMdd", Locale.US)
        val dayFormat = SimpleDateFormat("EEE", Locale("ar"))
        val cal = java.util.Calendar.getInstance()
        val result = mutableListOf<Pair<String, Int>>()
        for (offset in 6 downTo 0) {
            cal.time = Date()
            cal.add(java.util.Calendar.DAY_OF_YEAR, -offset)
            val key = keyFormat.format(cal.time)
            val label = if (offset == 0) "اليوم" else dayFormat.format(cal.time)
            val count = if (offset == 0 && todayOverrideCount != null) {
                todayOverrideCount
            } else {
                prefs.getInt("wird_day_count_$key", 0)
            }
            result.add(label to count)
        }
        return result
    }

    private fun buildWeeklyQuranMetricHistory(prefix: String, todayOverride: Int? = null): List<Pair<String, Int>> {
        val keyFormat = SimpleDateFormat("yyyyMMdd", Locale.US)
        val dayFormat = SimpleDateFormat("EEE", Locale("ar"))
        val cal = java.util.Calendar.getInstance()
        val result = mutableListOf<Pair<String, Int>>()
        for (offset in 6 downTo 0) {
            cal.time = Date()
            cal.add(java.util.Calendar.DAY_OF_YEAR, -offset)
            val key = keyFormat.format(cal.time)
            val label = if (offset == 0) "اليوم" else dayFormat.format(cal.time)
            val count = if (offset == 0 && todayOverride != null) {
                todayOverride
            } else {
                prefs.getInt("${prefix}_$key", 0)
            }
            result.add(label to count)
        }
        return result
    }

    private fun computeWirdStreak(todayCount: Int): Int {
        val keyFormat = SimpleDateFormat("yyyyMMdd", Locale.US)
        val cal = java.util.Calendar.getInstance()
        var streak = 0
        for (offset in 0..60) {
            cal.time = Date()
            cal.add(java.util.Calendar.DAY_OF_YEAR, -offset)
            val key = keyFormat.format(cal.time)
            val count = if (offset == 0) todayCount else prefs.getInt("wird_day_count_$key", 0)
            if (count >= 3) {
                streak++
            } else if (offset > 0) {
                break
            }
        }
        return streak
    }

    private fun loadSettings(): UserSettings {
        val hasBookmark = prefs.contains("bookmark_surah_id")
        val bookmark = if (hasBookmark) {
            Bookmark(
                surahId = prefs.getInt("bookmark_surah_id", 1),
                surahName = prefs.getString("bookmark_surah_name", "الفاتحة") ?: "الفاتحة",
                ayahNumber = prefs.getInt("bookmark_ayah_num", 1),
                dateFormatted = prefs.getString("bookmark_date", "") ?: "",
                pageNumber = prefs.getInt("bookmark_page", 1)
            )
        } else {
            Bookmark(1, "الفاتحة", 1, "البداية", 1)
        }

        val daily = prefs.getInt("tasbih_daily", 0)
        return UserSettings(
            selectedCityId = prefs.getString("selected_city_id", "makkah") ?: "makkah",
            bookmark = bookmark,
            tasbihCount = prefs.getInt("tasbih_count", 0),
            tasbihTarget = prefs.getInt("tasbih_target", 33),
            tasbihDailyCount = daily,
            tasbihLifetimeCount = prefs.getInt("tasbih_lifetime", 0),
            currentDhikr = prefs.getString("current_dhikr", "أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ وَأَتُوبُ إِلَيْهِ") ?: "أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ وَأَتُوبُ إِلَيْهِ",
            tasbihVibration = prefs.getBoolean("tasbih_vibrate", true),
            tasbihSound = prefs.getBoolean("tasbih_sound", true),
            prayerNotifications = prefs.getBoolean("prayer_notifs", true),
            morningAdhkarReminder = prefs.getBoolean("morning_adhkar_rem", true),
            eveningAdhkarReminder = prefs.getBoolean("evening_adhkar_rem", true),
            fridayKahfReminder = prefs.getBoolean("friday_kahf_rem", true),
            mushafPaperTheme = prefs.getString("mushaf_paper_theme", "parchment") ?: "parchment",
            mushafViewMode = prefs.getString("mushaf_view_mode", "mushaf_page") ?: "mushaf_page",
            khatmahDays = prefs.getInt("khatmah_days", 30),
            khatmahPagesRead = prefs.getInt("khatmah_pages_read", 0),
            selectedMuadhinId = prefs.getString("selected_muadhin_id", "makkah") ?: "makkah",
            athanFajr = prefs.getBoolean("athan_fajr", true),
            athanDhuhr = prefs.getBoolean("athan_dhuhr", true),
            athanAsr = prefs.getBoolean("athan_asr", true),
            athanMaghrib = prefs.getBoolean("athan_maghrib", true),
            athanIsha = prefs.getBoolean("athan_isha", true),
            prePrayerReminder = prefs.getBoolean("pre_prayer_rem", true),
            prePrayerLeadMinutes = prefs.getInt("pre_prayer_lead_min", 10).coerceIn(5, 30),
            prayerAlertMode = prefs.getString("prayer_alert_mode", "athan") ?: "athan",
            themeMode = prefs.getString("app_theme_mode", "system") ?: "system",
            accentColor = prefs.getString("app_accent_color", "emerald") ?: "emerald",
            morningReminderTime = prefs.getString("morning_reminder_time", "06:30") ?: "06:30",
            eveningReminderTime = prefs.getString("evening_reminder_time", "17:30") ?: "17:30",
            khatmahReminder = prefs.getBoolean("khatmah_reminder", true),
            tasbihMilestoneVibration = prefs.getBoolean("tasbih_milestone_vib", true),
            tasbihWeeklyHistory = buildWeeklyTasbihHistory(daily),
            useAutoLocation = prefs.getBoolean("use_auto_location", true),
            autoLocationLat = prefs.getString("auto_loc_lat", null)?.toDoubleOrNull() ?: Double.NaN,
            autoLocationLon = prefs.getString("auto_loc_lon", null)?.toDoubleOrNull() ?: Double.NaN,
            autoLocationName = prefs.getString("auto_loc_name", "") ?: "",
            autoLocationCountry = prefs.getString("auto_loc_country", "") ?: "",
            autoLocationCountryCode = prefs.getString("auto_loc_cc", "") ?: "",
            autoLocationTzOffset = prefs.getString("auto_loc_tz", null)?.toDoubleOrNull() ?: 3.0,
            calculationMethodId = prefs.getString("prayer_calc_method", PrayerCalculationMethod.AUTO.id)
                ?: PrayerCalculationMethod.AUTO.id,
            asrMadhabId = prefs.getString("prayer_asr_madhab", AsrMadhab.SHAFI.id) ?: AsrMadhab.SHAFI.id,
            savedLibraryIds = prefs.getStringSet("saved_library_ids", emptySet())?.toSet() ?: emptySet(),
            quizTotalXp = prefs.getInt("quiz_total_xp", 0),
            quizHighScore = prefs.getInt("quiz_high_score", 0),
            quizBestStreak = prefs.getInt("quiz_best_streak", 0),
            quizGamesPlayed = prefs.getInt("quiz_games_played", 0),
            quizCorrectTotal = prefs.getInt("quiz_correct_total", 0),
            quizSoundEnabled = prefs.getBoolean("quiz_sound_enabled", true),
            mushafBookmarks = parseMushafBookmarks(prefs.getStringSet("mushaf_multi_bookmarks", emptySet()) ?: emptySet()),
            mushafReadPages = (prefs.getStringSet("mushaf_read_pages", emptySet()) ?: emptySet())
                .mapNotNull { it.toIntOrNull() }
                .filter { it in 1..604 }
                .toSet(),
            mushafFontSizeSp = prefs.getInt("mushaf_font_size_sp", 22).coerceIn(16, 32),
            mushafKeepScreenOn = prefs.getBoolean("mushaf_keep_screen_on", true),
            localTadabburNotes = parseLocalTadabburNotes(prefs.getStringSet("local_tadabbur_notes", emptySet()) ?: emptySet()),
            hifzReviewRecords = parseHifzReviewRecords(prefs.getStringSet("hifz_review_records", emptySet()) ?: emptySet()),
            dailyWirdChecked = prefs.getStringSet("wird_checked_${todayKey()}", emptySet())?.toSet() ?: emptySet(),
            dailyWirdWeeklyHistory = buildWeeklyWirdHistory(
                prefs.getStringSet("wird_checked_${todayKey()}", emptySet())?.size ?: 0
            ),
            dailyWirdStreakDays = computeWirdStreak(
                prefs.getStringSet("wird_checked_${todayKey()}", emptySet())?.size ?: 0
            ),
            completedLearningLessons = prefs.getStringSet("completed_learning_lessons", emptySet())?.toSet() ?: emptySet(),
            lastSeenBroadcastId = prefs.getString("last_seen_broadcast_id", "") ?: "",
            lastSeenReleaseVersion = prefs.getString("last_seen_release_version", "") ?: "",
            mushafTajweedColorEnabled = prefs.getBoolean("mushaf_tajweed_color_enabled", true),
            mushafAutoScrollSpeed = prefs.getInt("mushaf_auto_scroll_speed", 0).coerceIn(0, 3),
            hifzMistakeMarks = parseHifzMistakeMarks(prefs.getStringSet("hifz_mistake_marks", emptySet()) ?: emptySet()),
            quranWeeklyPagesHistory = buildWeeklyQuranMetricHistory("quran_pages_day"),
            quranWeeklyMinutesHistory = buildWeeklyQuranMetricHistory("quran_mins_day"),
            hifzDailyNewPagesTarget = prefs.getInt("hifz_plan_new_pages", 1).coerceIn(1, 5),
            hifzNearReviewPages = prefs.getInt("hifz_plan_near_pages", 5).coerceIn(1, 20),
            hifzFarReviewPages = prefs.getInt("hifz_plan_far_pages", 10).coerceIn(2, 40),
            tajweedReviewLessonIds = prefs.getStringSet("tajweed_review_lessons", emptySet())?.toSet() ?: emptySet(),
            hifzDailyPlanDone = prefs.getStringSet("hifz_plan_done_${todayKey()}", emptySet())?.toSet() ?: emptySet(),
            khatmahDailyPrayersDone = prefs.getStringSet("khatmah_prayers_${todayKey()}", emptySet())?.toSet() ?: emptySet(),
            hajjModeIsTawaf = prefs.getBoolean("hajj_mode_is_tawaf", true),
            hajjTawafRound = prefs.getInt("hajj_tawaf_round", 0).coerceIn(0, 7),
            hajjSaiRound = prefs.getInt("hajj_sai_round", 0).coerceIn(0, 7),
            hijriDayOffset = prefs.getInt("hijri_day_offset", 0).coerceIn(-2, 2),
            fastingSunnahReminder = prefs.getBoolean("fasting_sunnah_reminder", true),
            personalDuas = parsePersonalDuas(prefs.getStringSet("personal_duas_v1", emptySet()) ?: emptySet()),
            qadaFastingTotal = prefs.getInt("qada_fasting_total", 0).coerceAtLeast(0),
            qadaFastingCompleted = prefs.getInt("qada_fasting_completed", 0).coerceAtLeast(0),
            qadaFajr = prefs.getInt("qada_prayer_fajr", 0).coerceAtLeast(0),
            qadaDhuhr = prefs.getInt("qada_prayer_dhuhr", 0).coerceAtLeast(0),
            qadaAsr = prefs.getInt("qada_prayer_asr", 0).coerceAtLeast(0),
            qadaMaghrib = prefs.getInt("qada_prayer_maghrib", 0).coerceAtLeast(0),
            qadaIsha = prefs.getInt("qada_prayer_isha", 0).coerceAtLeast(0),
            maherSessionsCompleted = prefs.getInt("maher_sessions_completed", 0).coerceAtLeast(0),
            maherBestAccuracy = prefs.getInt("maher_best_accuracy", 0).coerceIn(0, 100),
            onboardingCompleted = resolveOnboardingCompleted(),
            pinnedHomeShortcutIds = loadPinnedHomeShortcuts(),
            respectSilentModeForAthan = prefs.getBoolean("respect_silent_mode_athan", true),
            prayerAdjustFajr = prefs.getInt("prayer_adj_fajr", 0).coerceIn(-15, 15),
            prayerAdjustSunrise = prefs.getInt("prayer_adj_sunrise", 0).coerceIn(-15, 15),
            prayerAdjustDhuhr = prefs.getInt("prayer_adj_dhuhr", 0).coerceIn(-15, 15),
            prayerAdjustAsr = prefs.getInt("prayer_adj_asr", 0).coerceIn(-15, 15),
            prayerAdjustMaghrib = prefs.getInt("prayer_adj_maghrib", 0).coerceIn(-15, 15),
            prayerAdjustIsha = prefs.getInt("prayer_adj_isha", 0).coerceIn(-15, 15),
            qiyamSurahNumber = prefs.getInt("qiyam_surah_number", 1).coerceIn(1, 114),
            qiyamAyahIndex = prefs.getInt("qiyam_ayah_index", 0).coerceAtLeast(0),
            qiyamScrollSpeed = prefs.getFloat("qiyam_scroll_speed", 1.0f).coerceIn(0.4f, 2.5f),
            qiyamFontSizeSp = prefs.getInt("qiyam_font_size_sp", 28).coerceIn(20, 42),
            qiyamThemeId = prefs.getString("qiyam_theme_id", "oled")?.takeIf { it in listOf("oled", "emerald", "warm") } ?: "oled"
        )
    }

    private fun resolveOnboardingCompleted(): Boolean {
        if (prefs.contains("onboarding_completed_v1")) {
            return prefs.getBoolean("onboarding_completed_v1", true)
        }
        // Treat returning users who already configured city/bookmarks/reading as already onboarded
        val hasExistingUserActivity = prefs.contains("selected_city_id") ||
            prefs.contains("bookmark_surah_id") ||
            prefs.contains("mushaf_read_pages") ||
            prefs.contains("tasbih_lifetime")
        return hasExistingUserActivity
    }

    private fun loadPinnedHomeShortcuts(): List<String> {
        val raw = prefs.getString("pinned_home_shortcuts_v1", null) ?: return UserSettings.DEFAULT_HOME_SHORTCUT_IDS
        val parsed = raw.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
        return if (parsed.isEmpty()) UserSettings.DEFAULT_HOME_SHORTCUT_IDS else parsed
    }

    fun markOnboardingCompleted() {
        prefs.edit().putBoolean("onboarding_completed_v1", true).apply()
        _settings.value = _settings.value.copy(onboardingCompleted = true)
    }

    fun setPinnedHomeShortcuts(shortcutIds: List<String>) {
        val safe = shortcutIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(8)
        val finalList = if (safe.isEmpty()) UserSettings.DEFAULT_HOME_SHORTCUT_IDS else safe
        prefs.edit().putString("pinned_home_shortcuts_v1", finalList.joinToString(",")).apply()
        _settings.value = _settings.value.copy(pinnedHomeShortcutIds = finalList)
    }

    fun recordMaherPageCompleted(accuracyPercent: Int) {
        val cur = _settings.value
        val nextCount = cur.maherSessionsCompleted + 1
        val nextBest = maxOf(cur.maherBestAccuracy, accuracyPercent.coerceIn(0, 100))
        prefs.edit()
            .putInt("maher_sessions_completed", nextCount)
            .putInt("maher_best_accuracy", nextBest)
            .apply()
        _settings.value = cur.copy(
            maherSessionsCompleted = nextCount,
            maherBestAccuracy = nextBest
        )
    }

    fun setHijriDayOffset(offset: Int) {
        val safe = offset.coerceIn(-2, 2)
        prefs.edit().putInt("hijri_day_offset", safe).apply()
        _settings.value = _settings.value.copy(hijriDayOffset = safe)
    }

    fun setFastingSunnahReminder(enabled: Boolean) {
        prefs.edit().putBoolean("fasting_sunnah_reminder", enabled).apply()
        _settings.value = _settings.value.copy(fastingSunnahReminder = enabled)
    }

    fun addPersonalDua(title: String, text: String, category: String = "دعاء خاص") {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return
        val cleanTitle = title.trim().ifEmpty { "دعاء خاص" }
        val entry = PersonalDuaEntry(
            id = System.currentTimeMillis().toString(),
            title = cleanTitle,
            text = cleanText,
            category = category.trim().ifEmpty { "دعاء خاص" },
            isFavorite = false,
            createdDate = SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date())
        )
        val next = listOf(entry) + _settings.value.personalDuas
        prefs.edit().putStringSet("personal_duas_v1", next.map { serializePersonalDua(it) }.toSet()).apply()
        _settings.value = _settings.value.copy(personalDuas = next)
    }

    fun deletePersonalDua(id: String) {
        val next = _settings.value.personalDuas.filterNot { it.id == id }
        prefs.edit().putStringSet("personal_duas_v1", next.map { serializePersonalDua(it) }.toSet()).apply()
        _settings.value = _settings.value.copy(personalDuas = next)
    }

    fun togglePersonalDuaFavorite(id: String) {
        val next = _settings.value.personalDuas.map {
            if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it
        }
        prefs.edit().putStringSet("personal_duas_v1", next.map { serializePersonalDua(it) }.toSet()).apply()
        _settings.value = _settings.value.copy(personalDuas = next)
    }

    fun setQadaFastingPlan(totalDays: Int, completedDays: Int = _settings.value.qadaFastingCompleted) {
        val safeTotal = totalDays.coerceIn(0, 365)
        val safeCompleted = completedDays.coerceIn(0, safeTotal)
        prefs.edit()
            .putInt("qada_fasting_total", safeTotal)
            .putInt("qada_fasting_completed", safeCompleted)
            .apply()
        _settings.value = _settings.value.copy(
            qadaFastingTotal = safeTotal,
            qadaFastingCompleted = safeCompleted
        )
    }

    fun adjustQadaFastingCompleted(delta: Int) {
        val cur = _settings.value
        val nextCompleted = (cur.qadaFastingCompleted + delta).coerceIn(0, cur.qadaFastingTotal)
        prefs.edit().putInt("qada_fasting_completed", nextCompleted).apply()
        _settings.value = cur.copy(qadaFastingCompleted = nextCompleted)
    }

    fun adjustQadaPrayer(prayerKey: String, delta: Int) {
        val cur = _settings.value
        val prefKey: String
        val nextVal: Int
        val updated = when (prayerKey) {
            "fajr" -> {
                prefKey = "qada_prayer_fajr"
                nextVal = (cur.qadaFajr + delta).coerceIn(0, 5000)
                cur.copy(qadaFajr = nextVal)
            }
            "dhuhr" -> {
                prefKey = "qada_prayer_dhuhr"
                nextVal = (cur.qadaDhuhr + delta).coerceIn(0, 5000)
                cur.copy(qadaDhuhr = nextVal)
            }
            "asr" -> {
                prefKey = "qada_prayer_asr"
                nextVal = (cur.qadaAsr + delta).coerceIn(0, 5000)
                cur.copy(qadaAsr = nextVal)
            }
            "maghrib" -> {
                prefKey = "qada_prayer_maghrib"
                nextVal = (cur.qadaMaghrib + delta).coerceIn(0, 5000)
                cur.copy(qadaMaghrib = nextVal)
            }
            "isha" -> {
                prefKey = "qada_prayer_isha"
                nextVal = (cur.qadaIsha + delta).coerceIn(0, 5000)
                cur.copy(qadaIsha = nextVal)
            }
            else -> return
        }
        prefs.edit().putInt(prefKey, nextVal).apply()
        _settings.value = updated
    }

    fun markLearningLessonCompleted(lessonId: String) {
        if (lessonId.isBlank()) return
        val next = _settings.value.completedLearningLessons + lessonId
        prefs.edit().putStringSet("completed_learning_lessons", next).apply()
        _settings.value = _settings.value.copy(completedLearningLessons = next)
    }

    fun markTajweedLessonNeedsReview(lessonId: String) {
        if (lessonId.isBlank()) return
        val next = _settings.value.tajweedReviewLessonIds + lessonId
        prefs.edit().putStringSet("tajweed_review_lessons", next).apply()
        _settings.value = _settings.value.copy(tajweedReviewLessonIds = next)
    }

    fun clearTajweedLessonNeedsReview(lessonId: String) {
        if (lessonId.isBlank()) return
        val next = _settings.value.tajweedReviewLessonIds - lessonId
        prefs.edit().putStringSet("tajweed_review_lessons", next).apply()
        _settings.value = _settings.value.copy(tajweedReviewLessonIds = next)
    }

    fun toggleHifzDailyPlanPillar(pillarId: String) {
        if (pillarId.isBlank()) return
        val key = "hifz_plan_done_${todayKey()}"
        val current = _settings.value.hifzDailyPlanDone
        val next = if (pillarId in current) current - pillarId else current + pillarId
        prefs.edit().putStringSet(key, next).apply()
        _settings.value = _settings.value.copy(hifzDailyPlanDone = next)
    }

    fun markBroadcastSeen(broadcastId: String) {
        if (broadcastId.isBlank()) return
        prefs.edit().putString("last_seen_broadcast_id", broadcastId).apply()
        _settings.value = _settings.value.copy(lastSeenBroadcastId = broadcastId)
    }

    fun markReleaseVersionSeen(versionName: String) {
        if (versionName.isBlank()) return
        prefs.edit().putString("last_seen_release_version", versionName).apply()
        _settings.value = _settings.value.copy(lastSeenReleaseVersion = versionName)
    }

    private fun loadMemorizationMap(): Map<Int, MemorizeStatus> {
        val map = mutableMapOf<Int, MemorizeStatus>()
        QuranData.surahs.forEach { surah ->
            val statusName = prefs.getString("memo_surah_${surah.id}", null)
            val status = if (statusName != null) {
                try {
                    MemorizeStatus.valueOf(statusName)
                } catch (e: Exception) {
                    MemorizeStatus.NOT_STARTED
                }
            } else {
                // Pre-mark Al-Fatiha and Al-Ikhlas as memorized for pleasant first launch
                if (surah.id == 1 || surah.id >= 112) MemorizeStatus.MEMORIZED else MemorizeStatus.NOT_STARTED
            }
            map[surah.id] = status
        }
        return map
    }

    private fun checkDailyReset() {
        val todayStr = todayKey()
        val lastDay = prefs.getString("last_tasbih_day", "")
        if (todayStr != lastDay) {
            prefs.edit()
                .putString("last_tasbih_day", todayStr)
                .putInt("tasbih_daily", 0)
                .apply()
            _settings.value = _settings.value.copy(
                tasbihDailyCount = 0,
                tasbihWeeklyHistory = buildWeeklyTasbihHistory(0)
            )
        }
    }

    fun saveBookmark(surahId: Int, ayahNumber: Int, pageNumber: Int? = null) {
        val surah = QuranData.surahs.find { it.id == surahId } ?: QuranData.surahs.first()
        val page = pageNumber ?: surah.page
        val dateStr = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(Date())
        prefs.edit()
            .putInt("bookmark_surah_id", surahId)
            .putString("bookmark_surah_name", surah.nameArabic)
            .putInt("bookmark_ayah_num", ayahNumber)
            .putString("bookmark_date", dateStr)
            .putInt("bookmark_page", page)
            .apply()

        val newBookmark = Bookmark(surahId, surah.nameArabic, ayahNumber, dateStr, page)
        _settings.value = _settings.value.copy(bookmark = newBookmark)
    }

    fun savePageBookmark(pageNumber: Int) {
        val pageData = QuranData.getPageData(pageNumber)
        val surah = pageData.surahs.firstOrNull()?.surah ?: QuranData.surahs.first()
        saveBookmark(surah.id, 1, pageNumber)
    }

    fun setKhatmahDays(days: Int) {
        prefs.edit().putInt("khatmah_days", days).apply()
        _settings.value = _settings.value.copy(khatmahDays = days)
    }

    fun recordPageRead() {
        recordPagesRead(1)
    }

    fun recordPagesRead(count: Int) {
        if (count <= 0) return
        val current = (_settings.value.khatmahPagesRead + count).coerceAtMost(604)
        prefs.edit().putInt("khatmah_pages_read", current).apply()
        _settings.value = _settings.value.copy(khatmahPagesRead = current)
        markDailyWirdItemCompleted("quran_wird")
    }

    fun toggleKhatmahPrayerDone(prayerName: String): Boolean {
        val key = "khatmah_prayers_${todayKey()}"
        val updated = _settings.value.khatmahDailyPrayersDone.toMutableSet()
        val nowChecked = if (prayerName in updated) {
            updated.remove(prayerName)
            false
        } else {
            updated.add(prayerName)
            true
        }
        prefs.edit().putStringSet(key, updated).apply()
        _settings.value = _settings.value.copy(khatmahDailyPrayersDone = updated)
        return nowChecked
    }

    fun setHajjModeIsTawaf(isTawaf: Boolean) {
        prefs.edit().putBoolean("hajj_mode_is_tawaf", isTawaf).apply()
        _settings.value = _settings.value.copy(hajjModeIsTawaf = isTawaf)
    }

    fun setHajjRound(isTawaf: Boolean, round: Int) {
        val clamped = round.coerceIn(0, 7)
        if (isTawaf) {
            prefs.edit().putInt("hajj_tawaf_round", clamped).apply()
            _settings.value = _settings.value.copy(hajjTawafRound = clamped)
        } else {
            prefs.edit().putInt("hajj_sai_round", clamped).apply()
            _settings.value = _settings.value.copy(hajjSaiRound = clamped)
        }
    }

    fun incrementTasbih() {
        checkDailyReset()
        val current = _settings.value.tasbihCount + 1
        val daily = _settings.value.tasbihDailyCount + 1
        val lifetime = _settings.value.tasbihLifetimeCount + 1
        val today = todayKey()

        prefs.edit()
            .putInt("tasbih_count", current)
            .putInt("tasbih_daily", daily)
            .putInt("tasbih_lifetime", lifetime)
            .putInt("tasbih_day_$today", daily)
            .apply()

        _settings.value = _settings.value.copy(
            tasbihCount = current,
            tasbihDailyCount = daily,
            tasbihLifetimeCount = lifetime,
            tasbihWeeklyHistory = buildWeeklyTasbihHistory(daily)
        )
        if (daily >= 33) {
            markDailyWirdItemCompleted("tasbih_wird")
        }
    }

    fun decrementTasbih() {
        val current = (_settings.value.tasbihCount - 1).coerceAtLeast(0)
        val daily = (_settings.value.tasbihDailyCount - 1).coerceAtLeast(0)
        val lifetime = (_settings.value.tasbihLifetimeCount - 1).coerceAtLeast(0)
        val today = todayKey()
        prefs.edit()
            .putInt("tasbih_count", current)
            .putInt("tasbih_daily", daily)
            .putInt("tasbih_lifetime", lifetime)
            .putInt("tasbih_day_$today", daily)
            .apply()
        _settings.value = _settings.value.copy(
            tasbihCount = current,
            tasbihDailyCount = daily,
            tasbihLifetimeCount = lifetime,
            tasbihWeeklyHistory = buildWeeklyTasbihHistory(daily)
        )
    }

    fun resetTasbihCount() {
        prefs.edit().putInt("tasbih_count", 0).apply()
        _settings.value = _settings.value.copy(tasbihCount = 0)
    }

    fun setTasbihTarget(target: Int) {
        prefs.edit().putInt("tasbih_target", target).apply()
        _settings.value = _settings.value.copy(tasbihTarget = target)
    }

    fun setCurrentDhikr(dhikr: String) {
        prefs.edit()
            .putString("current_dhikr", dhikr)
            .putInt("tasbih_count", 0)
            .apply()
        _settings.value = _settings.value.copy(currentDhikr = dhikr, tasbihCount = 0)
    }

    fun getTodayAdhkarCounts(): Map<Int, Int> {
        val raw = prefs.getStringSet("adhkar_counts_${todayKey()}", emptySet()) ?: emptySet()
        return parseAdhkarCounts(raw)
    }

    fun setTodayAdhkarRemaining(dhikrId: Int, remaining: Int) {
        val key = "adhkar_counts_${todayKey()}"
        val updated = getTodayAdhkarCounts().toMutableMap()
        updated[dhikrId] = remaining.coerceAtLeast(0)
        prefs.edit().putStringSet(key, serializeAdhkarCounts(updated)).apply()
    }

    fun resetTodayAdhkarCounts(dhikrIds: Collection<Int>) {
        val key = "adhkar_counts_${todayKey()}"
        val updated = getTodayAdhkarCounts().toMutableMap()
        dhikrIds.forEach { updated.remove(it) }
        prefs.edit().putStringSet(key, serializeAdhkarCounts(updated)).apply()
    }

    fun toggleTasbihVibration(enabled: Boolean) {
        prefs.edit().putBoolean("tasbih_vibrate", enabled).apply()
        _settings.value = _settings.value.copy(tasbihVibration = enabled)
    }

    fun toggleTasbihSound(enabled: Boolean) {
        prefs.edit().putBoolean("tasbih_sound", enabled).apply()
        _settings.value = _settings.value.copy(tasbihSound = enabled)
    }

    fun setSelectedCity(cityId: String) {
        prefs.edit()
            .putString("selected_city_id", cityId)
            .putBoolean("use_auto_location", false)
            .apply()
        _settings.value = _settings.value.copy(
            selectedCityId = cityId,
            useAutoLocation = false
        )
        PrayerReminderScheduler.scheduleNextPrayerReminder(appContext)
        com.example.widget.SadafPrayerWidgetProvider.updateAllWidgets(appContext)
    }

    fun saveAutoDetectedLocation(resolved: ResolvedLocation) {
        val displayName = resolved.displayTitle
        prefs.edit()
            .putBoolean("use_auto_location", true)
            .putString("auto_loc_lat", resolved.latitude.toString())
            .putString("auto_loc_lon", resolved.longitude.toString())
            .putString("auto_loc_name", displayName)
            .putString("auto_loc_country", resolved.countryName)
            .putString("auto_loc_cc", resolved.countryCode)
            .putString("auto_loc_tz", resolved.timezoneOffsetHours.toString())
            .apply()

        _settings.value = _settings.value.copy(
            useAutoLocation = true,
            autoLocationLat = resolved.latitude,
            autoLocationLon = resolved.longitude,
            autoLocationName = displayName,
            autoLocationCountry = resolved.countryName,
            autoLocationCountryCode = resolved.countryCode,
            autoLocationTzOffset = resolved.timezoneOffsetHours
        )
    }

    fun setUseAutoLocation(enabled: Boolean) {
        prefs.edit().putBoolean("use_auto_location", enabled).apply()
        _settings.value = _settings.value.copy(useAutoLocation = enabled)
        PrayerReminderScheduler.scheduleNextPrayerReminder(appContext)
        com.example.widget.SadafPrayerWidgetProvider.updateAllWidgets(appContext)
    }

    fun setCalculationMethod(methodId: String) {
        prefs.edit().putString("prayer_calc_method", methodId).apply()
        _settings.value = _settings.value.copy(calculationMethodId = methodId)
        PrayerReminderScheduler.scheduleNextPrayerReminder(appContext)
        com.example.widget.SadafPrayerWidgetProvider.updateAllWidgets(appContext)
    }

    fun setAsrMadhab(madhabId: String) {
        prefs.edit().putString("prayer_asr_madhab", madhabId).apply()
        _settings.value = _settings.value.copy(asrMadhabId = madhabId)
        PrayerReminderScheduler.scheduleNextPrayerReminder(appContext)
        com.example.widget.SadafPrayerWidgetProvider.updateAllWidgets(appContext)
    }

    fun resolveActiveCity(current: UserSettings = _settings.value): IslamicCity {
        if (current.useAutoLocation &&
            current.autoLocationName.isNotBlank() &&
            !current.autoLocationLat.isNaN() &&
            !current.autoLocationLon.isNaN()
        ) {
            return IslamicCity(
                id = "gps_auto",
                nameArabic = current.autoLocationName,
                country = current.autoLocationCountry.ifBlank { "الموقع التلقائي" },
                latitude = current.autoLocationLat,
                longitude = current.autoLocationLon,
                timezoneOffset = current.autoLocationTzOffset,
                countryCode = current.autoLocationCountryCode,
                timeZoneId = java.util.TimeZone.getDefault().id
            )
        }
        return PrayerTimeCalculator.predefinedCities.find { it.id == current.selectedCityId }
            ?: PrayerTimeCalculator.predefinedCities.first()
    }

    fun setPrayerNotifications(enabled: Boolean) {
        prefs.edit().putBoolean("prayer_notifs", enabled).apply()
        _settings.value = _settings.value.copy(prayerNotifications = enabled)
        PrayerReminderScheduler.scheduleNextPrayerReminder(appContext)
    }

    fun setMorningReminder(enabled: Boolean) {
        prefs.edit().putBoolean("morning_adhkar_rem", enabled).apply()
        _settings.value = _settings.value.copy(morningAdhkarReminder = enabled)
        PrayerReminderScheduler.scheduleDailySpiritualReminders(appContext)
    }

    fun setEveningReminder(enabled: Boolean) {
        prefs.edit().putBoolean("evening_adhkar_rem", enabled).apply()
        _settings.value = _settings.value.copy(eveningAdhkarReminder = enabled)
        PrayerReminderScheduler.scheduleDailySpiritualReminders(appContext)
    }

    fun setFridayReminder(enabled: Boolean) {
        prefs.edit().putBoolean("friday_kahf_rem", enabled).apply()
        _settings.value = _settings.value.copy(fridayKahfReminder = enabled)
        PrayerReminderScheduler.scheduleDailySpiritualReminders(appContext)
    }

    fun updateMemorizationStatus(surahId: Int, status: MemorizeStatus) {
        prefs.edit().putString("memo_surah_$surahId", status.name).apply()
        val current = _memorizeMap.value.toMutableMap()
        current[surahId] = status
        _memorizeMap.value = current
    }

    fun setMushafPaperTheme(theme: String) {
        prefs.edit().putString("mushaf_paper_theme", theme).apply()
        _settings.value = _settings.value.copy(mushafPaperTheme = theme)
    }

    fun setMushafViewMode(mode: String) {
        prefs.edit().putString("mushaf_view_mode", mode).apply()
        _settings.value = _settings.value.copy(mushafViewMode = mode)
    }

    fun setSelectedMuadhin(muadhinId: String) {
        prefs.edit().putString("selected_muadhin_id", muadhinId).apply()
        _settings.value = _settings.value.copy(selectedMuadhinId = muadhinId)
        PrayerReminderScheduler.scheduleNextPrayerReminder(appContext)
    }

    fun setPrayerAthan(prayerName: String, enabled: Boolean) {
        when (prayerName.lowercase()) {
            "fajr", "الفجر" -> {
                prefs.edit().putBoolean("athan_fajr", enabled).apply()
                _settings.value = _settings.value.copy(athanFajr = enabled)
            }
            "dhuhr", "الظهر" -> {
                prefs.edit().putBoolean("athan_dhuhr", enabled).apply()
                _settings.value = _settings.value.copy(athanDhuhr = enabled)
            }
            "asr", "العصر" -> {
                prefs.edit().putBoolean("athan_asr", enabled).apply()
                _settings.value = _settings.value.copy(athanAsr = enabled)
            }
            "maghrib", "المغرب" -> {
                prefs.edit().putBoolean("athan_maghrib", enabled).apply()
                _settings.value = _settings.value.copy(athanMaghrib = enabled)
            }
            "isha", "العشاء" -> {
                prefs.edit().putBoolean("athan_isha", enabled).apply()
                _settings.value = _settings.value.copy(athanIsha = enabled)
            }
        }
        PrayerReminderScheduler.scheduleNextPrayerReminder(appContext)
    }

    fun setPrePrayerReminder(enabled: Boolean) {
        prefs.edit().putBoolean("pre_prayer_rem", enabled).apply()
        _settings.value = _settings.value.copy(prePrayerReminder = enabled)
        PrayerReminderScheduler.scheduleNextPrayerReminder(appContext)
    }

    fun setPrePrayerLeadMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(5, 30)
        prefs.edit().putInt("pre_prayer_lead_min", clamped).apply()
        _settings.value = _settings.value.copy(prePrayerLeadMinutes = clamped)
        PrayerReminderScheduler.scheduleNextPrayerReminder(appContext)
    }

    fun setPrayerAlertMode(mode: String) {
        val safe = if (mode in listOf("athan", "chime", "silent")) mode else "athan"
        prefs.edit().putString("prayer_alert_mode", safe).apply()
        _settings.value = _settings.value.copy(prayerAlertMode = safe)
        PrayerReminderScheduler.scheduleNextPrayerReminder(appContext)
    }

    fun setRespectSilentModeForAthan(respect: Boolean) {
        prefs.edit().putBoolean("respect_silent_mode_athan", respect).apply()
        _settings.value = _settings.value.copy(respectSilentModeForAthan = respect)
        PrayerReminderScheduler.scheduleNextPrayerReminder(appContext)
    }

    fun setPrayerAdjustment(prayerKey: String, offsetMinutes: Int) {
        val clamped = offsetMinutes.coerceIn(-15, 15)
        when (prayerKey.lowercase()) {
            "fajr", "الفجر" -> {
                prefs.edit().putInt("prayer_adj_fajr", clamped).apply()
                _settings.value = _settings.value.copy(prayerAdjustFajr = clamped)
            }
            "sunrise", "الشروق" -> {
                prefs.edit().putInt("prayer_adj_sunrise", clamped).apply()
                _settings.value = _settings.value.copy(prayerAdjustSunrise = clamped)
            }
            "dhuhr", "الظهر" -> {
                prefs.edit().putInt("prayer_adj_dhuhr", clamped).apply()
                _settings.value = _settings.value.copy(prayerAdjustDhuhr = clamped)
            }
            "asr", "العصر" -> {
                prefs.edit().putInt("prayer_adj_asr", clamped).apply()
                _settings.value = _settings.value.copy(prayerAdjustAsr = clamped)
            }
            "maghrib", "المغرب" -> {
                prefs.edit().putInt("prayer_adj_maghrib", clamped).apply()
                _settings.value = _settings.value.copy(prayerAdjustMaghrib = clamped)
            }
            "isha", "العشاء" -> {
                prefs.edit().putInt("prayer_adj_isha", clamped).apply()
                _settings.value = _settings.value.copy(prayerAdjustIsha = clamped)
            }
        }
        PrayerReminderScheduler.scheduleNextPrayerReminder(appContext)
        com.example.widget.SadafPrayerWidgetProvider.updateAllWidgets(appContext)
    }

    fun resetAllPrayerAdjustments() {
        prefs.edit()
            .putInt("prayer_adj_fajr", 0)
            .putInt("prayer_adj_sunrise", 0)
            .putInt("prayer_adj_dhuhr", 0)
            .putInt("prayer_adj_asr", 0)
            .putInt("prayer_adj_maghrib", 0)
            .putInt("prayer_adj_isha", 0)
            .apply()
        _settings.value = _settings.value.copy(
            prayerAdjustFajr = 0,
            prayerAdjustSunrise = 0,
            prayerAdjustDhuhr = 0,
            prayerAdjustAsr = 0,
            prayerAdjustMaghrib = 0,
            prayerAdjustIsha = 0
        )
        PrayerReminderScheduler.scheduleNextPrayerReminder(appContext)
        com.example.widget.SadafPrayerWidgetProvider.updateAllWidgets(appContext)
    }

    fun setQiyamPosition(surahNumber: Int, ayahIndex: Int) {
        val safeSurah = surahNumber.coerceIn(1, 114)
        val safeAyah = ayahIndex.coerceAtLeast(0)
        prefs.edit()
            .putInt("qiyam_surah_number", safeSurah)
            .putInt("qiyam_ayah_index", safeAyah)
            .apply()
        _settings.value = _settings.value.copy(
            qiyamSurahNumber = safeSurah,
            qiyamAyahIndex = safeAyah
        )
    }

    fun setQiyamScrollSpeed(speed: Float) {
        val safe = speed.coerceIn(0.4f, 2.5f)
        prefs.edit().putFloat("qiyam_scroll_speed", safe).apply()
        _settings.value = _settings.value.copy(qiyamScrollSpeed = safe)
    }

    fun setQiyamFontSizeSp(sizeSp: Int) {
        val safe = sizeSp.coerceIn(20, 42)
        prefs.edit().putInt("qiyam_font_size_sp", safe).apply()
        _settings.value = _settings.value.copy(qiyamFontSizeSp = safe)
    }

    fun setQiyamThemeId(themeId: String) {
        val safe = if (themeId in listOf("oled", "emerald", "warm")) themeId else "oled"
        prefs.edit().putString("qiyam_theme_id", safe).apply()
        _settings.value = _settings.value.copy(qiyamThemeId = safe)
    }

    fun setThemeMode(mode: String) {
        prefs.edit().putString("app_theme_mode", mode).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun setAccentColor(accent: String) {
        prefs.edit().putString("app_accent_color", accent).apply()
        _settings.value = _settings.value.copy(accentColor = accent)
    }

    fun setMorningReminderTime(time: String) {
        prefs.edit().putString("morning_reminder_time", time).apply()
        _settings.value = _settings.value.copy(morningReminderTime = time)
        PrayerReminderScheduler.scheduleDailySpiritualReminders(appContext)
    }

    fun setEveningReminderTime(time: String) {
        prefs.edit().putString("evening_reminder_time", time).apply()
        _settings.value = _settings.value.copy(eveningReminderTime = time)
        PrayerReminderScheduler.scheduleDailySpiritualReminders(appContext)
    }

    fun setKhatmahReminder(enabled: Boolean) {
        prefs.edit().putBoolean("khatmah_reminder", enabled).apply()
        _settings.value = _settings.value.copy(khatmahReminder = enabled)
        PrayerReminderScheduler.scheduleDailySpiritualReminders(appContext)
    }

    fun setTasbihMilestoneVibration(enabled: Boolean) {
        prefs.edit().putBoolean("tasbih_milestone_vib", enabled).apply()
        _settings.value = _settings.value.copy(tasbihMilestoneVibration = enabled)
    }

    fun resetKhatmahProgress() {
        val todayPrayersKey = "khatmah_prayers_${todayKey()}"
        prefs.edit()
            .putInt("khatmah_pages_read", 0)
            .remove(todayPrayersKey)
            .putStringSet("mushaf_read_pages", emptySet())
            .apply()
        _settings.value = _settings.value.copy(
            khatmahPagesRead = 0,
            khatmahDailyPrayersDone = emptySet(),
            mushafReadPages = emptySet()
        )
        saveBookmark(1, 1, 1)
    }

    fun resetTasbihLifetime() {
        val keyFormat = SimpleDateFormat("yyyyMMdd", Locale.US)
        val cal = java.util.Calendar.getInstance()
        val editor = prefs.edit()
            .putInt("tasbih_count", 0)
            .putInt("tasbih_daily", 0)
            .putInt("tasbih_lifetime", 0)
        for (offset in 0..6) {
            cal.time = Date()
            cal.add(java.util.Calendar.DAY_OF_YEAR, -offset)
            editor.remove("tasbih_day_${keyFormat.format(cal.time)}")
        }
        editor.apply()
        _settings.value = _settings.value.copy(
            tasbihCount = 0,
            tasbihDailyCount = 0,
            tasbihLifetimeCount = 0,
            tasbihWeeklyHistory = buildWeeklyTasbihHistory(0)
        )
    }

    fun toggleSavedLibraryItem(itemId: String) {
        val current = _settings.value.savedLibraryIds.toMutableSet()
        if (!current.add(itemId)) {
            current.remove(itemId)
        }
        prefs.edit().putStringSet("saved_library_ids", current.toSet()).apply()
        _settings.value = _settings.value.copy(savedLibraryIds = current.toSet())
    }

    fun recordQuizSession(
        xpEarned: Int,
        sessionScore: Int,
        sessionBestStreak: Int,
        correctAnswers: Int
    ) {
        val current = _settings.value
        val newXp = current.quizTotalXp + xpEarned.coerceAtLeast(0)
        val newHighScore = maxOf(current.quizHighScore, sessionScore)
        val newBestStreak = maxOf(current.quizBestStreak, sessionBestStreak)
        val newGamesPlayed = current.quizGamesPlayed + 1
        val newCorrectTotal = current.quizCorrectTotal + correctAnswers.coerceAtLeast(0)

        prefs.edit()
            .putInt("quiz_total_xp", newXp)
            .putInt("quiz_high_score", newHighScore)
            .putInt("quiz_best_streak", newBestStreak)
            .putInt("quiz_games_played", newGamesPlayed)
            .putInt("quiz_correct_total", newCorrectTotal)
            .apply()

        _settings.value = current.copy(
            quizTotalXp = newXp,
            quizHighScore = newHighScore,
            quizBestStreak = newBestStreak,
            quizGamesPlayed = newGamesPlayed,
            quizCorrectTotal = newCorrectTotal
        )
    }

    fun setQuizSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("quiz_sound_enabled", enabled).apply()
        _settings.value = _settings.value.copy(quizSoundEnabled = enabled)
    }

    fun saveNamedMushafBookmark(
        slotId: String,
        label: String,
        colorId: String,
        pageNumber: Int,
        surahId: Int? = null,
        ayahNumber: Int = 1
    ) {
        val safePage = pageNumber.coerceIn(1, 604)
        val surah = if (surahId != null) {
            QuranData.surahs.find { it.id == surahId } ?: QuranData.getSurahForPage(safePage)
        } else {
            QuranData.getSurahForPage(safePage)
        }
        val dateStr = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(Date())
        val entry = MushafBookmark(
            id = slotId,
            label = label,
            colorId = colorId,
            pageNumber = safePage,
            surahId = surah.id,
            surahName = surah.nameArabic,
            ayahNumber = ayahNumber,
            dateFormatted = dateStr
        )
        val updated = _settings.value.mushafBookmarks.filterNot { it.id == slotId } + entry
        prefs.edit()
            .putStringSet("mushaf_multi_bookmarks", updated.map { serializeMushafBookmark(it) }.toSet())
            .apply()
        _settings.value = _settings.value.copy(mushafBookmarks = updated)
        // Also update primary quick-resume bookmark
        saveBookmark(surah.id, ayahNumber, safePage)
    }

    fun removeMushafBookmark(slotId: String) {
        val updated = _settings.value.mushafBookmarks.filterNot { it.id == slotId }
        prefs.edit()
            .putStringSet("mushaf_multi_bookmarks", updated.map { serializeMushafBookmark(it) }.toSet())
            .apply()
        _settings.value = _settings.value.copy(mushafBookmarks = updated)
    }

    fun toggleMushafPageRead(pageNumber: Int): Boolean {
        val safePage = pageNumber.coerceIn(1, 604)
        val currentSet = _settings.value.mushafReadPages.toMutableSet()
        val added = if (safePage in currentSet) {
            currentSet.remove(safePage)
            false
        } else {
            currentSet.add(safePage)
            true
        }
        val newKhatmahCount = maxOf(currentSet.size, if (added) _settings.value.khatmahPagesRead + 1 else currentSet.size).coerceAtMost(604)
        prefs.edit()
            .putStringSet("mushaf_read_pages", currentSet.map { it.toString() }.toSet())
            .putInt("khatmah_pages_read", newKhatmahCount)
            .apply()
        _settings.value = _settings.value.copy(
            mushafReadPages = currentSet.toSet(),
            khatmahPagesRead = newKhatmahCount
        )
        if (added) {
            markDailyWirdItemCompleted("quran_wird")
        }
        return added
    }

    fun setMushafFontSize(sizeSp: Int) {
        val clamped = sizeSp.coerceIn(16, 32)
        prefs.edit().putInt("mushaf_font_size_sp", clamped).apply()
        _settings.value = _settings.value.copy(mushafFontSizeSp = clamped)
    }

    fun setMushafKeepScreenOn(enabled: Boolean) {
        prefs.edit().putBoolean("mushaf_keep_screen_on", enabled).apply()
        _settings.value = _settings.value.copy(mushafKeepScreenOn = enabled)
    }

    fun setMushafTajweedColorEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("mushaf_tajweed_color_enabled", enabled).apply()
        _settings.value = _settings.value.copy(mushafTajweedColorEnabled = enabled)
    }

    fun setMushafAutoScrollSpeed(speed: Int) {
        val clamped = speed.coerceIn(0, 3)
        prefs.edit().putInt("mushaf_auto_scroll_speed", clamped).apply()
        _settings.value = _settings.value.copy(mushafAutoScrollSpeed = clamped)
    }

    /**
     * Cycles a Hifz word self-assessment marker:
     * none -> "amber" (تردد/تشكيل) -> "red" (خطأ حفظ) -> none.
     */
    fun cycleHifzWordMistake(surahId: Int, ayahNumber: Int, wordIndex: Int): String? {
        val key = "$surahId:$ayahNumber:$wordIndex"
        val updated = _settings.value.hifzMistakeMarks.toMutableMap()
        val nextSeverity = when (updated[key]) {
            null -> "amber"
            "amber" -> "red"
            else -> null
        }
        if (nextSeverity == null) {
            updated.remove(key)
        } else {
            updated[key] = nextSeverity
        }
        prefs.edit()
            .putStringSet("hifz_mistake_marks", serializeHifzMistakeMarks(updated))
            .apply()
        _settings.value = _settings.value.copy(hifzMistakeMarks = updated)
        return nextSeverity
    }

    /**
     * Explicitly sets or clears a Hifz word mistake marker ("amber", "red", or null to remove).
     * Used by the live voice recitation engine to automatically log detected mistakes.
     */
    fun setHifzWordMistake(surahId: Int, ayahNumber: Int, wordIndex: Int, severity: String?) {
        val key = "$surahId:$ayahNumber:$wordIndex"
        val updated = _settings.value.hifzMistakeMarks.toMutableMap()
        if (severity.isNullOrBlank()) {
            updated.remove(key)
        } else {
            updated[key] = severity
        }
        prefs.edit()
            .putStringSet("hifz_mistake_marks", serializeHifzMistakeMarks(updated))
            .apply()
        _settings.value = _settings.value.copy(hifzMistakeMarks = updated)
    }

    fun clearHifzMistakesForSurah(surahId: Int) {
        val prefix = "$surahId:"
        val updated = _settings.value.hifzMistakeMarks.filterKeys { !it.startsWith(prefix) }
        prefs.edit()
            .putStringSet("hifz_mistake_marks", serializeHifzMistakeMarks(updated))
            .apply()
        _settings.value = _settings.value.copy(hifzMistakeMarks = updated)
    }

    fun recordQuranReadingMinute() {
        val today = todayKey()
        val nextMins = prefs.getInt("quran_mins_day_$today", 0) + 1
        prefs.edit().putInt("quran_mins_day_$today", nextMins).apply()
        _settings.value = _settings.value.copy(
            quranWeeklyMinutesHistory = buildWeeklyQuranMetricHistory("quran_mins_day", nextMins)
        )
    }

    fun recordDailyQuranPageRead() {
        val today = todayKey()
        val nextPages = prefs.getInt("quran_pages_day_$today", 0) + 1
        prefs.edit().putInt("quran_pages_day_$today", nextPages).apply()
        _settings.value = _settings.value.copy(
            quranWeeklyPagesHistory = buildWeeklyQuranMetricHistory("quran_pages_day", nextPages)
        )
        markDailyWirdItemCompleted("quran_wird")
    }

    fun updateHifzDailyPlan(newPages: Int, nearPages: Int, farPages: Int) {
        val sNew = newPages.coerceIn(1, 5)
        val sNear = nearPages.coerceIn(1, 20)
        val sFar = farPages.coerceIn(2, 40)
        prefs.edit()
            .putInt("hifz_plan_new_pages", sNew)
            .putInt("hifz_plan_near_pages", sNear)
            .putInt("hifz_plan_far_pages", sFar)
            .apply()
        _settings.value = _settings.value.copy(
            hifzDailyNewPagesTarget = sNew,
            hifzNearReviewPages = sNear,
            hifzFarReviewPages = sFar
        )
    }

    fun addLocalTadabburNote(
        sourceType: String,
        referenceTitle: String,
        surahId: Int = 0,
        ayahNumber: Int = 0,
        pageNumber: Int = 0,
        noteText: String,
        tag: String = "تدبر"
    ): LocalTadabburEntry {
        val dateStr = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(Date())
        val entry = LocalTadabburEntry(
            id = "tad_${System.currentTimeMillis()}",
            sourceType = sourceType,
            referenceTitle = referenceTitle.trim().take(140),
            surahId = surahId.coerceIn(0, 114),
            ayahNumber = ayahNumber.coerceIn(0, 286),
            pageNumber = pageNumber.coerceIn(0, 604),
            noteText = noteText.trim().take(2000),
            tag = tag.trim().take(40),
            dateFormatted = dateStr
        )
        val updated = listOf(entry) + _settings.value.localTadabburNotes
        prefs.edit()
            .putStringSet("local_tadabbur_notes", updated.map { serializeLocalTadabbur(it) }.toSet())
            .apply()
        _settings.value = _settings.value.copy(localTadabburNotes = updated)
        return entry
    }

    fun deleteLocalTadabburNote(noteId: String) {
        val updated = _settings.value.localTadabburNotes.filterNot { it.id == noteId }
        prefs.edit()
            .putStringSet("local_tadabbur_notes", updated.map { serializeLocalTadabbur(it) }.toSet())
            .apply()
        _settings.value = _settings.value.copy(localTadabburNotes = updated)
    }

    fun recordHifzReview(surahId: Int, masteryLevel: Int) {
        val todayEpoch = System.currentTimeMillis() / 86_400_000L
        val existing = _settings.value.hifzReviewRecords[surahId]
        val nextInterval = computeNextSpacedIntervalDays(existing?.intervalDays ?: 0, masteryLevel)
        val dateStr = SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date())
        val record = HifzReviewRecord(
            surahId = surahId,
            reviewCount = (existing?.reviewCount ?: 0) + 1,
            intervalDays = nextInterval,
            nextDueEpochDay = todayEpoch + nextInterval,
            lastReviewedDate = dateStr
        )
        val updated = _settings.value.hifzReviewRecords.toMutableMap().apply {
            this[surahId] = record
        }
        prefs.edit()
            .putStringSet("hifz_review_records", updated.values.map { serializeHifzReview(it) }.toSet())
            .apply()
        _settings.value = _settings.value.copy(hifzReviewRecords = updated)
        if (masteryLevel >= 2 && _memorizeMap.value[surahId] == MemorizeStatus.NOT_STARTED) {
            updateMemorizationStatus(surahId, MemorizeStatus.MEMORIZING)
        } else if (masteryLevel == 3 && record.reviewCount >= 2) {
            updateMemorizationStatus(surahId, MemorizeStatus.MEMORIZED)
        }
    }

    fun toggleDailyWirdItem(itemId: String): Boolean {
        val isCurrentlyChecked = itemId in _settings.value.dailyWirdChecked
        return setDailyWirdItemCompleted(itemId, !isCurrentlyChecked)
    }

    fun markDailyWirdItemCompleted(itemId: String) {
        if (itemId !in _settings.value.dailyWirdChecked) {
            setDailyWirdItemCompleted(itemId, true)
        }
    }

    fun setDailyWirdItemCompleted(itemId: String, completed: Boolean): Boolean {
        val today = todayKey()
        val updated = _settings.value.dailyWirdChecked.toMutableSet()
        val changed = if (completed) updated.add(itemId) else updated.remove(itemId)
        if (!changed) return completed
        val count = updated.size
        prefs.edit()
            .putStringSet("wird_checked_$today", updated)
            .putInt("wird_day_count_$today", count)
            .apply()
        _settings.value = _settings.value.copy(
            dailyWirdChecked = updated,
            dailyWirdWeeklyHistory = buildWeeklyWirdHistory(count),
            dailyWirdStreakDays = computeWirdStreak(count)
        )
        return completed
    }

    fun restoreFromCloudSnapshot(
        khatmahDays: Int,
        khatmahPagesRead: Int,
        readPages: Set<Int>,
        serializedBookmarks: Set<String>,
        savedLibraryIds: Set<String>,
        quizXp: Int,
        quizHighScore: Int,
        quizBestStreak: Int,
        quizGamesPlayed: Int,
        tasbihLifetimeCount: Int,
        serializedPersonalDuas: Set<String> = emptySet(),
        qadaFastingTotal: Int = 0,
        qadaFastingCompleted: Int = 0,
        qadaFajr: Int = 0,
        qadaDhuhr: Int = 0,
        qadaAsr: Int = 0,
        qadaMaghrib: Int = 0,
        qadaIsha: Int = 0,
        hijriDayOffset: Int? = null,
        maherSessionsCompleted: Int = 0,
        maherBestAccuracy: Int = 0,
        calculationMethodId: String? = null,
        respectSilentModeForAthan: Boolean? = null,
        prayerAdjustments: PrayerTimeAdjustments? = null,
        qiyamSurahNumber: Int? = null,
        qiyamScrollSpeed: Float? = null,
        mushafPaperTheme: String? = null,
        pinnedHomeShortcutIds: List<String>? = null
    ) {
        val current = _settings.value
        val mergedReadPages = (current.mushafReadPages + readPages).filter { it in 1..604 }.toSet()
        val mergedPagesRead = maxOf(current.khatmahPagesRead, khatmahPagesRead, mergedReadPages.size).coerceIn(0, 604)
        val cloudBookmarks = parseMushafBookmarks(serializedBookmarks)
        val mergedBookmarksMap = linkedMapOf<String, MushafBookmark>()
        current.mushafBookmarks.forEach { mergedBookmarksMap[it.id] = it }
        cloudBookmarks.forEach { mergedBookmarksMap[it.id] = it }
        val mergedBookmarks = mergedBookmarksMap.values.toList()
        val mergedSavedLib = current.savedLibraryIds + savedLibraryIds
        val mergedXp = maxOf(current.quizTotalXp, quizXp)
        val mergedHigh = maxOf(current.quizHighScore, quizHighScore)
        val mergedStreak = maxOf(current.quizBestStreak, quizBestStreak)
        val mergedGames = maxOf(current.quizGamesPlayed, quizGamesPlayed)
        val mergedLifetime = maxOf(current.tasbihLifetimeCount, tasbihLifetimeCount)
        val safeDays = khatmahDays.coerceIn(1, 365)

        val cloudDuas = parsePersonalDuas(serializedPersonalDuas)
        val mergedDuasMap = linkedMapOf<String, PersonalDuaEntry>()
        current.personalDuas.forEach { mergedDuasMap[it.id] = it }
        cloudDuas.forEach { mergedDuasMap[it.id] = it }
        val mergedDuas = mergedDuasMap.values.sortedWith(compareByDescending<PersonalDuaEntry> { it.isFavorite }.thenByDescending { it.id })

        val mergedQadaFastTotal = maxOf(current.qadaFastingTotal, qadaFastingTotal.coerceIn(0, 365))
        val mergedQadaFastDone = maxOf(current.qadaFastingCompleted, qadaFastingCompleted.coerceAtLeast(0)).coerceIn(0, mergedQadaFastTotal)
        val mergedQadaFajr = maxOf(current.qadaFajr, qadaFajr.coerceAtLeast(0))
        val mergedQadaDhuhr = maxOf(current.qadaDhuhr, qadaDhuhr.coerceAtLeast(0))
        val mergedQadaAsr = maxOf(current.qadaAsr, qadaAsr.coerceAtLeast(0))
        val mergedQadaMaghrib = maxOf(current.qadaMaghrib, qadaMaghrib.coerceAtLeast(0))
        val mergedQadaIsha = maxOf(current.qadaIsha, qadaIsha.coerceAtLeast(0))
        val resolvedHijriOffset = hijriDayOffset?.coerceIn(-2, 2) ?: current.hijriDayOffset
        val mergedMaherSessions = maxOf(current.maherSessionsCompleted, maherSessionsCompleted.coerceAtLeast(0))
        val mergedMaherBest = maxOf(current.maherBestAccuracy, maherBestAccuracy.coerceIn(0, 100))

        val resolvedMethod = calculationMethodId?.takeIf { it.isNotBlank() }
            ?.let { PrayerCalculationMethod.fromId(it).id }
            ?: current.calculationMethodId
        val resolvedRespectSilent = respectSilentModeForAthan ?: current.respectSilentModeForAthan
        val resolvedAdj = prayerAdjustments?.clamped() ?: current.prayerTimeAdjustments()
        val resolvedQiyamSurah = qiyamSurahNumber?.coerceIn(1, 114) ?: current.qiyamSurahNumber
        val resolvedQiyamSpeed = qiyamScrollSpeed?.coerceIn(0.4f, 2.5f) ?: current.qiyamScrollSpeed
        val resolvedPaperTheme = mushafPaperTheme?.takeIf { it.isNotBlank() } ?: current.mushafPaperTheme
        val resolvedShortcuts = pinnedHomeShortcutIds?.filter { it.isNotBlank() }?.distinct()?.take(8)
            ?.takeIf { it.isNotEmpty() } ?: current.pinnedHomeShortcutIds

        prefs.edit()
            .putInt("khatmah_days", safeDays)
            .putInt("khatmah_pages_read", mergedPagesRead)
            .putStringSet("mushaf_read_pages", mergedReadPages.map { it.toString() }.toSet())
            .putStringSet("mushaf_multi_bookmarks", mergedBookmarks.map { serializeMushafBookmark(it) }.toSet())
            .putStringSet("saved_library_ids", mergedSavedLib)
            .putInt("quiz_total_xp", mergedXp)
            .putInt("quiz_high_score", mergedHigh)
            .putInt("quiz_best_streak", mergedStreak)
            .putInt("quiz_games_played", mergedGames)
            .putInt("tasbih_lifetime", mergedLifetime)
            .putStringSet("personal_duas_v1", mergedDuas.map { serializePersonalDua(it) }.toSet())
            .putInt("qada_fasting_total", mergedQadaFastTotal)
            .putInt("qada_fasting_completed", mergedQadaFastDone)
            .putInt("qada_prayer_fajr", mergedQadaFajr)
            .putInt("qada_prayer_dhuhr", mergedQadaDhuhr)
            .putInt("qada_prayer_asr", mergedQadaAsr)
            .putInt("qada_prayer_maghrib", mergedQadaMaghrib)
            .putInt("qada_prayer_isha", mergedQadaIsha)
            .putInt("hijri_day_offset", resolvedHijriOffset)
            .putInt("maher_sessions_completed", mergedMaherSessions)
            .putInt("maher_best_accuracy", mergedMaherBest)
            .putString("prayer_calc_method", resolvedMethod)
            .putBoolean("respect_silent_mode_athan", resolvedRespectSilent)
            .putInt("prayer_adj_fajr", resolvedAdj.fajr)
            .putInt("prayer_adj_sunrise", resolvedAdj.sunrise)
            .putInt("prayer_adj_dhuhr", resolvedAdj.dhuhr)
            .putInt("prayer_adj_asr", resolvedAdj.asr)
            .putInt("prayer_adj_maghrib", resolvedAdj.maghrib)
            .putInt("prayer_adj_isha", resolvedAdj.isha)
            .putInt("qiyam_surah_number", resolvedQiyamSurah)
            .putFloat("qiyam_scroll_speed", resolvedQiyamSpeed)
            .putString("mushaf_paper_theme", resolvedPaperTheme)
            .putString("pinned_home_shortcuts_v1", resolvedShortcuts.joinToString(","))
            .apply()

        _settings.value = current.copy(
            khatmahDays = safeDays,
            khatmahPagesRead = mergedPagesRead,
            mushafReadPages = mergedReadPages,
            mushafBookmarks = mergedBookmarks,
            savedLibraryIds = mergedSavedLib,
            quizTotalXp = mergedXp,
            quizHighScore = mergedHigh,
            quizBestStreak = mergedStreak,
            quizGamesPlayed = mergedGames,
            tasbihLifetimeCount = mergedLifetime,
            personalDuas = mergedDuas,
            qadaFastingTotal = mergedQadaFastTotal,
            qadaFastingCompleted = mergedQadaFastDone,
            qadaFajr = mergedQadaFajr,
            qadaDhuhr = mergedQadaDhuhr,
            qadaAsr = mergedQadaAsr,
            qadaMaghrib = mergedQadaMaghrib,
            qadaIsha = mergedQadaIsha,
            hijriDayOffset = resolvedHijriOffset,
            maherSessionsCompleted = mergedMaherSessions,
            maherBestAccuracy = mergedMaherBest,
            calculationMethodId = resolvedMethod,
            respectSilentModeForAthan = resolvedRespectSilent,
            prayerAdjustFajr = resolvedAdj.fajr,
            prayerAdjustSunrise = resolvedAdj.sunrise,
            prayerAdjustDhuhr = resolvedAdj.dhuhr,
            prayerAdjustAsr = resolvedAdj.asr,
            prayerAdjustMaghrib = resolvedAdj.maghrib,
            prayerAdjustIsha = resolvedAdj.isha,
            qiyamSurahNumber = resolvedQiyamSurah,
            qiyamScrollSpeed = resolvedQiyamSpeed,
            mushafPaperTheme = resolvedPaperTheme,
            pinnedHomeShortcutIds = resolvedShortcuts
        )
        PrayerReminderScheduler.scheduleNextPrayerReminder(appContext)
    }

    /**
     * Restores a full local JSON backup safely by merging collections and updating preferences atomically.
     */
    fun restoreFullLocalBackup(
        khatmahDays: Int,
        khatmahPagesRead: Int,
        readPages: Set<Int>,
        serializedBookmarks: Set<String>,
        memorizationStatuses: Map<Int, MemorizeStatus>,
        serializedHifzReviews: Set<String>,
        mistakeMarks: Map<String, String>,
        hifzNewPages: Int,
        hifzNearPages: Int,
        hifzFarPages: Int,
        serializedTadabburNotes: Set<String>,
        savedLibraryIds: Set<String>,
        completedLearningLessons: Set<String>,
        tasbihLifetimeCount: Int,
        quizXp: Int,
        quizHighScore: Int,
        quizBestStreak: Int,
        quizGamesPlayed: Int,
        serializedPersonalDuas: Set<String> = emptySet(),
        qadaFastingTotal: Int = 0,
        qadaFastingCompleted: Int = 0,
        qadaFajr: Int = 0,
        qadaDhuhr: Int = 0,
        qadaAsr: Int = 0,
        qadaMaghrib: Int = 0,
        qadaIsha: Int = 0,
        hijriDayOffset: Int? = null,
        fastingSunnahReminder: Boolean? = null,
        maherSessionsCompleted: Int = 0,
        maherBestAccuracy: Int = 0,
        tajweedReviewLessonIds: Set<String> = emptySet()
    ) {
        val current = _settings.value
        val mergedReadPages = (current.mushafReadPages + readPages).filter { it in 1..604 }.toSet()
        val mergedPagesRead = maxOf(current.khatmahPagesRead, khatmahPagesRead, mergedReadPages.size).coerceIn(0, 604)

        val restoredBookmarks = parseMushafBookmarks(serializedBookmarks)
        val mergedBookmarksMap = linkedMapOf<String, MushafBookmark>()
        current.mushafBookmarks.forEach { mergedBookmarksMap[it.id] = it }
        restoredBookmarks.forEach { mergedBookmarksMap[it.id] = it }
        val mergedBookmarks = mergedBookmarksMap.values.toList()

        val restoredReviews = parseHifzReviewRecords(serializedHifzReviews)
        val mergedReviews = current.hifzReviewRecords.toMutableMap().apply {
            restoredReviews.forEach { (surahId, rec) ->
                val existing = this[surahId]
                if (existing == null || rec.reviewCount >= existing.reviewCount) {
                    this[surahId] = rec
                }
            }
        }

        val mergedMistakes = current.hifzMistakeMarks.toMutableMap().apply {
            mistakeMarks.forEach { (k, v) ->
                if (v == "amber" || v == "red") this[k] = v
            }
        }

        val restoredNotes = parseLocalTadabburNotes(serializedTadabburNotes)
        val mergedNotesMap = linkedMapOf<String, LocalTadabburEntry>()
        current.localTadabburNotes.forEach { mergedNotesMap[it.id] = it }
        restoredNotes.forEach { mergedNotesMap[it.id] = it }
        val mergedNotes = mergedNotesMap.values.sortedByDescending { it.id }

        val restoredDuas = parsePersonalDuas(serializedPersonalDuas)
        val mergedDuasMap = linkedMapOf<String, PersonalDuaEntry>()
        current.personalDuas.forEach { mergedDuasMap[it.id] = it }
        restoredDuas.forEach { mergedDuasMap[it.id] = it }
        val mergedDuas = mergedDuasMap.values.sortedWith(compareByDescending<PersonalDuaEntry> { it.isFavorite }.thenByDescending { it.id })

        val mergedSavedLib = current.savedLibraryIds + savedLibraryIds
        val mergedLessons = current.completedLearningLessons + completedLearningLessons
        val mergedTajweedReview = current.tajweedReviewLessonIds + tajweedReviewLessonIds
        val safeDays = khatmahDays.coerceIn(1, 365)
        val safeNew = hifzNewPages.coerceIn(1, 5)
        val safeNear = hifzNearPages.coerceIn(1, 20)
        val safeFar = hifzFarPages.coerceIn(2, 40)
        val mergedXp = maxOf(current.quizTotalXp, quizXp)
        val mergedHigh = maxOf(current.quizHighScore, quizHighScore)
        val mergedStreak = maxOf(current.quizBestStreak, quizBestStreak)
        val mergedGames = maxOf(current.quizGamesPlayed, quizGamesPlayed)
        val mergedLifetime = maxOf(current.tasbihLifetimeCount, tasbihLifetimeCount)
        val mergedQadaFastTotal = maxOf(current.qadaFastingTotal, qadaFastingTotal.coerceIn(0, 365))
        val mergedQadaFastDone = maxOf(current.qadaFastingCompleted, qadaFastingCompleted.coerceAtLeast(0)).coerceIn(0, mergedQadaFastTotal)
        val mergedQadaFajr = maxOf(current.qadaFajr, qadaFajr.coerceAtLeast(0))
        val mergedQadaDhuhr = maxOf(current.qadaDhuhr, qadaDhuhr.coerceAtLeast(0))
        val mergedQadaAsr = maxOf(current.qadaAsr, qadaAsr.coerceAtLeast(0))
        val mergedQadaMaghrib = maxOf(current.qadaMaghrib, qadaMaghrib.coerceAtLeast(0))
        val mergedQadaIsha = maxOf(current.qadaIsha, qadaIsha.coerceAtLeast(0))
        val resolvedHijriOffset = hijriDayOffset?.coerceIn(-2, 2) ?: current.hijriDayOffset
        val resolvedFastingReminder = fastingSunnahReminder ?: current.fastingSunnahReminder
        val mergedMaherSessions = maxOf(current.maherSessionsCompleted, maherSessionsCompleted.coerceAtLeast(0))
        val mergedMaherBest = maxOf(current.maherBestAccuracy, maherBestAccuracy.coerceIn(0, 100))

        val editor = prefs.edit()
            .putInt("khatmah_days", safeDays)
            .putInt("khatmah_pages_read", mergedPagesRead)
            .putStringSet("mushaf_read_pages", mergedReadPages.map { it.toString() }.toSet())
            .putStringSet("mushaf_multi_bookmarks", mergedBookmarks.map { serializeMushafBookmark(it) }.toSet())
            .putStringSet("hifz_review_records", mergedReviews.values.map { serializeHifzReview(it) }.toSet())
            .putStringSet("hifz_mistake_marks", serializeHifzMistakeMarks(mergedMistakes))
            .putInt("hifz_plan_new_pages", safeNew)
            .putInt("hifz_plan_near_pages", safeNear)
            .putInt("hifz_plan_far_pages", safeFar)
            .putStringSet("local_tadabbur_notes", mergedNotes.map { serializeLocalTadabbur(it) }.toSet())
            .putStringSet("saved_library_ids", mergedSavedLib)
            .putStringSet("completed_learning_lessons", mergedLessons)
            .putStringSet("tajweed_review_lessons", mergedTajweedReview)
            .putInt("quiz_total_xp", mergedXp)
            .putInt("quiz_high_score", mergedHigh)
            .putInt("quiz_best_streak", mergedStreak)
            .putInt("quiz_games_played", mergedGames)
            .putInt("tasbih_lifetime", mergedLifetime)
            .putStringSet("personal_duas_v1", mergedDuas.map { serializePersonalDua(it) }.toSet())
            .putInt("qada_fasting_total", mergedQadaFastTotal)
            .putInt("qada_fasting_completed", mergedQadaFastDone)
            .putInt("qada_prayer_fajr", mergedQadaFajr)
            .putInt("qada_prayer_dhuhr", mergedQadaDhuhr)
            .putInt("qada_prayer_asr", mergedQadaAsr)
            .putInt("qada_prayer_maghrib", mergedQadaMaghrib)
            .putInt("qada_prayer_isha", mergedQadaIsha)
            .putInt("hijri_day_offset", resolvedHijriOffset)
            .putBoolean("fasting_sunnah_reminder", resolvedFastingReminder)
            .putInt("maher_sessions_completed", mergedMaherSessions)
            .putInt("maher_best_accuracy", mergedMaherBest)

        val updatedMemo = _memorizeMap.value.toMutableMap()
        memorizationStatuses.forEach { (surahId, status) ->
            if (surahId in 1..114) {
                updatedMemo[surahId] = status
                editor.putString("memo_surah_$surahId", status.name)
            }
        }
        editor.apply()

        _memorizeMap.value = updatedMemo
        _settings.value = current.copy(
            khatmahDays = safeDays,
            khatmahPagesRead = mergedPagesRead,
            mushafReadPages = mergedReadPages,
            mushafBookmarks = mergedBookmarks,
            hifzReviewRecords = mergedReviews,
            hifzMistakeMarks = mergedMistakes,
            hifzDailyNewPagesTarget = safeNew,
            hifzNearReviewPages = safeNear,
            hifzFarReviewPages = safeFar,
            localTadabburNotes = mergedNotes,
            savedLibraryIds = mergedSavedLib,
            completedLearningLessons = mergedLessons,
            tajweedReviewLessonIds = mergedTajweedReview,
            quizTotalXp = mergedXp,
            quizHighScore = mergedHigh,
            quizBestStreak = mergedStreak,
            quizGamesPlayed = mergedGames,
            tasbihLifetimeCount = mergedLifetime,
            personalDuas = mergedDuas,
            qadaFastingTotal = mergedQadaFastTotal,
            qadaFastingCompleted = mergedQadaFastDone,
            qadaFajr = mergedQadaFajr,
            qadaDhuhr = mergedQadaDhuhr,
            qadaAsr = mergedQadaAsr,
            qadaMaghrib = mergedQadaMaghrib,
            qadaIsha = mergedQadaIsha,
            hijriDayOffset = resolvedHijriOffset,
            fastingSunnahReminder = resolvedFastingReminder,
            maherSessionsCompleted = mergedMaherSessions,
            maherBestAccuracy = mergedMaherBest
        )
    }

    companion object {
        fun serializeMushafBookmark(bm: MushafBookmark): String {
            val safeLabel = bm.label.replace("|", " ")
            val safeSurah = bm.surahName.replace("|", " ")
            val safeDate = bm.dateFormatted.replace("|", " ")
            return "${bm.id}|$safeLabel|${bm.colorId}|${bm.pageNumber}|${bm.surahId}|$safeSurah|${bm.ayahNumber}|$safeDate"
        }

        fun parseMushafBookmarks(rawSet: Set<String>): List<MushafBookmark> {
            return rawSet.mapNotNull { line ->
                val parts = line.split("|")
                if (parts.size < 8) return@mapNotNull null
                MushafBookmark(
                    id = parts[0],
                    label = parts[1],
                    colorId = parts[2],
                    pageNumber = parts[3].toIntOrNull()?.coerceIn(1, 604) ?: 1,
                    surahId = parts[4].toIntOrNull() ?: 1,
                    surahName = parts[5],
                    ayahNumber = parts[6].toIntOrNull() ?: 1,
                    dateFormatted = parts[7]
                )
            }.sortedBy { it.pageNumber }
        }

        fun serializeLocalTadabbur(entry: LocalTadabburEntry): String {
            val cleanTitle = entry.referenceTitle.replace("§", " ").replace("\n", " ")
            val cleanText = entry.noteText.replace("§", " ").replace("\n", "\\n")
            val cleanTag = entry.tag.replace("§", " ")
            return listOf(
                entry.id,
                entry.sourceType,
                cleanTitle,
                entry.surahId.toString(),
                entry.ayahNumber.toString(),
                entry.pageNumber.toString(),
                cleanText,
                cleanTag,
                entry.dateFormatted
            ).joinToString("§")
        }

        fun parseLocalTadabburNotes(rawSet: Set<String>): List<LocalTadabburEntry> {
            return rawSet.mapNotNull { line ->
                val p = line.split("§")
                if (p.size < 9) return@mapNotNull null
                LocalTadabburEntry(
                    id = p[0],
                    sourceType = p[1],
                    referenceTitle = p[2],
                    surahId = p[3].toIntOrNull() ?: 0,
                    ayahNumber = p[4].toIntOrNull() ?: 0,
                    pageNumber = p[5].toIntOrNull() ?: 0,
                    noteText = p[6].replace("\\n", "\n"),
                    tag = p[7],
                    dateFormatted = p[8]
                )
            }.sortedByDescending { it.id }
        }

        /**
         * Spaced repetition interval scheduler for Hifz review:
         * masteryLevel 1 (يحتاج تثبيت) -> 1 day
         * masteryLevel 2 (جيد) -> 3 -> 7 -> 14 -> 30 days
         * masteryLevel 3 (متقن) -> 5 -> 12 -> 25 -> 45 days
         */
        fun computeNextSpacedIntervalDays(previousIntervalDays: Int, masteryLevel: Int): Int {
            return when (masteryLevel) {
                1 -> 1
                2 -> when {
                    previousIntervalDays < 3 -> 3
                    previousIntervalDays < 7 -> 7
                    previousIntervalDays < 14 -> 14
                    else -> 30
                }
                else -> when {
                    previousIntervalDays < 5 -> 5
                    previousIntervalDays < 12 -> 12
                    previousIntervalDays < 25 -> 25
                    else -> 45
                }
            }
        }

        fun serializeHifzReview(record: HifzReviewRecord): String {
            return "${record.surahId}|${record.reviewCount}|${record.intervalDays}|${record.nextDueEpochDay}|${record.lastReviewedDate}"
        }

        fun parseHifzReviewRecords(rawSet: Set<String>): Map<Int, HifzReviewRecord> {
            val map = mutableMapOf<Int, HifzReviewRecord>()
            rawSet.forEach { line ->
                val p = line.split("|")
                if (p.size >= 5) {
                    val surahId = p[0].toIntOrNull() ?: return@forEach
                    map[surahId] = HifzReviewRecord(
                        surahId = surahId,
                        reviewCount = p[1].toIntOrNull() ?: 1,
                        intervalDays = p[2].toIntOrNull() ?: 1,
                        nextDueEpochDay = p[3].toLongOrNull() ?: 0L,
                        lastReviewedDate = p[4]
                    )
                }
            }
            return map
        }

        fun serializeHifzMistakeMarks(marks: Map<String, String>): Set<String> {
            return marks.entries.map { (k, v) -> "$k|$v" }.toSet()
        }

        fun parseHifzMistakeMarks(rawSet: Set<String>): Map<String, String> {
            val map = mutableMapOf<String, String>()
            rawSet.forEach { entry ->
                val parts = entry.split("|")
                if (parts.size == 2 && parts[0].isNotBlank() && (parts[1] == "amber" || parts[1] == "red")) {
                    map[parts[0]] = parts[1]
                }
            }
            return map
        }

        fun serializeAdhkarCounts(counts: Map<Int, Int>): Set<String> {
            return counts.entries.map { (id, remaining) -> "$id:${remaining.coerceAtLeast(0)}" }.toSet()
        }

        fun parseAdhkarCounts(rawSet: Set<String>): Map<Int, Int> {
            val map = mutableMapOf<Int, Int>()
            rawSet.forEach { entry ->
                val parts = entry.split(":")
                if (parts.size == 2) {
                    val id = parts[0].toIntOrNull()
                    val rem = parts[1].toIntOrNull()
                    if (id != null && rem != null && rem >= 0) {
                        map[id] = rem
                    }
                }
            }
            return map
        }

        fun serializePersonalDua(entry: PersonalDuaEntry): String {
            val cleanTitle = entry.title.replace("§", " ").replace("\n", " ")
            val cleanText = entry.text.replace("§", " ").replace("\n", "\\n")
            val cleanCat = entry.category.replace("§", " ")
            return listOf(
                entry.id,
                cleanTitle,
                cleanText,
                cleanCat,
                if (entry.isFavorite) "1" else "0",
                entry.createdDate
            ).joinToString("§")
        }

        fun parsePersonalDuas(rawSet: Set<String>): List<PersonalDuaEntry> {
            return rawSet.mapNotNull { line ->
                val p = line.split("§")
                if (p.size < 6) return@mapNotNull null
                PersonalDuaEntry(
                    id = p[0],
                    title = p[1],
                    text = p[2].replace("\\n", "\n"),
                    category = p[3],
                    isFavorite = p[4] == "1",
                    createdDate = p[5]
                )
            }.sortedWith(compareByDescending<PersonalDuaEntry> { it.isFavorite }.thenByDescending { it.id })
        }
    }
}
