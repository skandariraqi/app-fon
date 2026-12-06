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
    val asrMadhabId: String = AsrMadhab.SHAFI.id
)

class UserPreferencesRepository(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("zad_al_muslim_prefs", Context.MODE_PRIVATE)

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
            asrMadhabId = prefs.getString("prayer_asr_madhab", AsrMadhab.SHAFI.id) ?: AsrMadhab.SHAFI.id
        )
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
        prefs.edit().putString("current_dhikr", dhikr).apply()
        _settings.value = _settings.value.copy(currentDhikr = dhikr, tasbihCount = 0)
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
    }

    fun setCalculationMethod(methodId: String) {
        prefs.edit().putString("prayer_calc_method", methodId).apply()
        _settings.value = _settings.value.copy(calculationMethodId = methodId)
    }

    fun setAsrMadhab(madhabId: String) {
        prefs.edit().putString("prayer_asr_madhab", madhabId).apply()
        _settings.value = _settings.value.copy(asrMadhabId = madhabId)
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
                countryCode = current.autoLocationCountryCode
            )
        }
        return PrayerTimeCalculator.predefinedCities.find { it.id == current.selectedCityId }
            ?: PrayerTimeCalculator.predefinedCities.first()
    }

    fun setPrayerNotifications(enabled: Boolean) {
        prefs.edit().putBoolean("prayer_notifs", enabled).apply()
        _settings.value = _settings.value.copy(prayerNotifications = enabled)
    }

    fun setMorningReminder(enabled: Boolean) {
        prefs.edit().putBoolean("morning_adhkar_rem", enabled).apply()
        _settings.value = _settings.value.copy(morningAdhkarReminder = enabled)
    }

    fun setEveningReminder(enabled: Boolean) {
        prefs.edit().putBoolean("evening_adhkar_rem", enabled).apply()
        _settings.value = _settings.value.copy(eveningAdhkarReminder = enabled)
    }

    fun setFridayReminder(enabled: Boolean) {
        prefs.edit().putBoolean("friday_kahf_rem", enabled).apply()
        _settings.value = _settings.value.copy(fridayKahfReminder = enabled)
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
    }

    fun setPrePrayerReminder(enabled: Boolean) {
        prefs.edit().putBoolean("pre_prayer_rem", enabled).apply()
        _settings.value = _settings.value.copy(prePrayerReminder = enabled)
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
    }

    fun setEveningReminderTime(time: String) {
        prefs.edit().putString("evening_reminder_time", time).apply()
        _settings.value = _settings.value.copy(eveningReminderTime = time)
    }

    fun setKhatmahReminder(enabled: Boolean) {
        prefs.edit().putBoolean("khatmah_reminder", enabled).apply()
        _settings.value = _settings.value.copy(khatmahReminder = enabled)
    }

    fun setTasbihMilestoneVibration(enabled: Boolean) {
        prefs.edit().putBoolean("tasbih_milestone_vib", enabled).apply()
        _settings.value = _settings.value.copy(tasbihMilestoneVibration = enabled)
    }

    fun resetKhatmahProgress() {
        prefs.edit().putInt("khatmah_pages_read", 0).apply()
        _settings.value = _settings.value.copy(khatmahPagesRead = 0)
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
}
