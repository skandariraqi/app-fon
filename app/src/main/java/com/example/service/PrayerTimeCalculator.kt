package com.example.service

import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.*

enum class PrayerCalculationMethod(
    val id: String,
    val titleArabic: String,
    val descriptionArabic: String,
    val fajrAngle: Double,
    val ishaAngle: Double,
    val ishaFixedMinutesAfterMaghrib: Int? = null
) {
    AUTO(
        id = "auto",
        titleArabic = "تلقائي حسب الدولة والمحافظة",
        descriptionArabic = "يضبط زوايا الفجر والعشاء تلقائياً وفق موقعك الجغرافي",
        fajrAngle = 19.5,
        ishaAngle = 17.5
    ),
    IRAQ_EGYPT(
        id = "iraq_egypt",
        titleArabic = "ديوان الوقف العراقي / الهيئة المصرية",
        descriptionArabic = "الفجر 19.5° • العشاء 17.5° (العراق ومصر وبلاد الشام)",
        fajrAngle = 19.5,
        ishaAngle = 17.5
    ),
    UMM_AL_QURA(
        id = "umm_al_qura",
        titleArabic = "تقويم أم القرى (مكة المكرمة)",
        descriptionArabic = "الفجر 18.5° • العشاء بعد المغرب بـ 90 دقيقة",
        fajrAngle = 18.5,
        ishaAngle = 18.5,
        ishaFixedMinutesAfterMaghrib = 90
    ),
    MWL(
        id = "mwl",
        titleArabic = "رابطة العالم الإسلامي",
        descriptionArabic = "الفجر 18° • العشاء 17° (أوروبا والشرق الأوسط)",
        fajrAngle = 18.0,
        ishaAngle = 17.0
    ),
    KARACHI(
        id = "karachi",
        titleArabic = "جامعة العلوم الإسلامية كراتشي",
        descriptionArabic = "الفجر 18° • العشاء 18°",
        fajrAngle = 18.0,
        ishaAngle = 18.0
    ),
    ISNA(
        id = "isna",
        titleArabic = "الجمعية الإسلامية لأمريكا الشمالية",
        descriptionArabic = "الفجر 15° • العشاء 15°",
        fajrAngle = 15.0,
        ishaAngle = 15.0
    );

    companion object {
        fun fromId(id: String): PrayerCalculationMethod {
            return entries.find { it.id == id } ?: AUTO
        }
    }
}

enum class AsrMadhab(
    val id: String,
    val titleArabic: String,
    val shadowFactor: Double
) {
    SHAFI("shafi", "الجمهور (الشافعي والمالكي والحنبلي)", 1.0),
    HANAFI("hanafi", "المذهب الحنفي", 2.0);

    companion object {
        fun fromId(id: String): AsrMadhab {
            return entries.find { it.id == id } ?: SHAFI
        }
    }
}

data class IslamicCity(
    val id: String,
    val nameArabic: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val timezoneOffset: Double, // in hours
    val countryCode: String = ""
)

data class PrayerTime(
    val name: String,
    val arabicName: String,
    val timeFormatted: String,
    val hour24: Int,
    val minute: Int,
    val isNext: Boolean = false
)

data class PrayerSchedule(
    val fajr: PrayerTime,
    val sunrise: PrayerTime,
    val dhuhr: PrayerTime,
    val asr: PrayerTime,
    val maghrib: PrayerTime,
    val isha: PrayerTime,
    val nextPrayerName: String,
    val timeRemainingFormatted: String,
    val qiblaAngle: Float,
    val effectiveMethod: PrayerCalculationMethod = PrayerCalculationMethod.IRAQ_EGYPT
)

object PrayerTimeCalculator {
    val predefinedCities = listOf(
        // === جميع محافظات العراق الـ 18 ===
        IslamicCity("baghdad", "بغداد", "العراق", 33.3152, 44.3661, 3.0, "IQ"),
        IslamicCity("basra", "البصرة", "العراق", 30.5085, 47.7804, 3.0, "IQ"),
        IslamicCity("mosul", "الموصل (نينوى)", "العراق", 36.3489, 43.1577, 3.0, "IQ"),
        IslamicCity("erbil", "أربيل", "العراق", 36.1911, 44.0092, 3.0, "IQ"),
        IslamicCity("sulaymaniyah", "السليمانية", "العراق", 35.5650, 45.4329, 3.0, "IQ"),
        IslamicCity("duhok", "دهوك", "العراق", 36.8679, 42.9489, 3.0, "IQ"),
        IslamicCity("kirkuk", "كركوك", "العراق", 35.4681, 44.3922, 3.0, "IQ"),
        IslamicCity("najaf", "النجف الأشرف", "العراق", 31.9996, 44.3267, 3.0, "IQ"),
        IslamicCity("karbala", "كربلاء المقدسة", "العراق", 32.6160, 44.0249, 3.0, "IQ"),
        IslamicCity("hilla", "الحلة (بابل)", "العراق", 32.4637, 44.4196, 3.0, "IQ"),
        IslamicCity("ramadi", "الرمادي (الأنبار)", "العراق", 33.4258, 43.2992, 3.0, "IQ"),
        IslamicCity("baqubah", "بعقوبة (ديالى)", "العراق", 33.7486, 44.6059, 3.0, "IQ"),
        IslamicCity("kut", "الكوت (واسط)", "العراق", 32.5128, 45.8182, 3.0, "IQ"),
        IslamicCity("nasiriyah", "الناصرية (ذي قار)", "العراق", 31.0439, 46.2573, 3.0, "IQ"),
        IslamicCity("amarah", "العمارة (ميسان)", "العراق", 31.8356, 47.1448, 3.0, "IQ"),
        IslamicCity("samawah", "السماوة (المثنى)", "العراق", 31.3320, 45.2944, 3.0, "IQ"),
        IslamicCity("diwaniyah", "الديوانية (القادسية)", "العراق", 31.9929, 44.9255, 3.0, "IQ"),
        IslamicCity("tikrit", "تكريت (صلاح الدين)", "العراق", 34.6158, 43.6786, 3.0, "IQ"),

        // === المملكة العربية السعودية ===
        IslamicCity("makkah", "مكة المكرمة", "السعودية", 21.4225, 39.8262, 3.0, "SA"),
        IslamicCity("madinah", "المدينة المنورة", "السعودية", 24.4672, 39.6111, 3.0, "SA"),
        IslamicCity("riyadh", "الرياض", "السعودية", 24.7136, 46.6753, 3.0, "SA"),
        IslamicCity("jeddah", "جدة", "السعودية", 21.4858, 39.1925, 3.0, "SA"),
        IslamicCity("dammam", "الدمام", "السعودية", 26.4207, 50.0888, 3.0, "SA"),
        IslamicCity("abha", "أبها", "السعودية", 18.2164, 42.5053, 3.0, "SA"),

        // === مصر ===
        IslamicCity("cairo", "القاهرة", "مصر", 30.0444, 31.2357, 2.0, "EG"),
        IslamicCity("alexandria", "الإسكندرية", "مصر", 31.2001, 29.9187, 2.0, "EG"),
        IslamicCity("giza", "الجيزة", "مصر", 30.0131, 31.2089, 2.0, "EG"),
        IslamicCity("mansoura", "المنصورة", "مصر", 31.0409, 31.3785, 2.0, "EG"),
        IslamicCity("aswan", "أسوان", "مصر", 24.0889, 32.8998, 2.0, "EG"),

        // === بلاد الشام ===
        IslamicCity("jerusalem", "القدس الشريف", "فلسطين", 31.7683, 35.2137, 2.0, "PS"),
        IslamicCity("gaza", "غزة", "فلسطين", 31.5017, 34.4668, 2.0, "PS"),
        IslamicCity("amman", "عمّان", "الأردن", 31.9454, 35.9284, 3.0, "JO"),
        IslamicCity("irbid", "إربد", "الأردن", 32.5568, 35.8469, 3.0, "JO"),
        IslamicCity("damascus", "دمشق", "سوريا", 33.5138, 36.2765, 3.0, "SY"),
        IslamicCity("aleppo", "حلب", "سوريا", 36.2021, 37.1343, 3.0, "SY"),
        IslamicCity("beirut", "بيروت", "لبنان", 33.8938, 35.5018, 2.0, "LB"),

        // === الخليج واليمن ===
        IslamicCity("dubai", "دبي", "الإمارات", 25.2048, 55.2708, 4.0, "AE"),
        IslamicCity("abudhabi", "أبوظبي", "الإمارات", 24.4539, 54.3773, 4.0, "AE"),
        IslamicCity("kuwait", "مدينة الكويت", "الكويت", 29.3759, 47.9774, 3.0, "KW"),
        IslamicCity("doha", "الدوحة", "قطر", 25.2854, 51.5310, 3.0, "QA"),
        IslamicCity("manama", "المنامة", "البحرين", 26.2285, 50.5860, 3.0, "BH"),
        IslamicCity("muscat", "مسقط", "عُمان", 23.5880, 58.3829, 4.0, "OM"),
        IslamicCity("sanaa", "صنعاء", "اليمن", 15.3694, 44.1910, 3.0, "YE"),
        IslamicCity("aden", "عدن", "اليمن", 12.7855, 45.0187, 3.0, "YE"),

        // === المغرب العربي والسودان ===
        IslamicCity("algiers", "الجزائر", "الجزائر", 36.7538, 3.0588, 1.0, "DZ"),
        IslamicCity("oran", "وهران", "الجزائر", 35.6969, -0.6331, 1.0, "DZ"),
        IslamicCity("rabat", "الرباط", "المغرب", 34.0209, -6.8416, 1.0, "MA"),
        IslamicCity("casablanca", "الدار البيضاء", "المغرب", 33.5731, -7.5898, 1.0, "MA"),
        IslamicCity("tunis", "تونس", "تونس", 36.8065, 10.1815, 1.0, "TN"),
        IslamicCity("tripoli", "طرابلس", "ليبيا", 32.8872, 13.1913, 2.0, "LY"),
        IslamicCity("khartoum", "الخرطوم", "السودان", 15.5007, 32.5599, 2.0, "SD"),

        // === مدن إسلامية وعالمية ===
        IslamicCity("istanbul", "إسطنبول", "تركيا", 41.0082, 28.9784, 3.0, "TR"),
        IslamicCity("ankara", "أنقرة", "تركيا", 39.9334, 32.8597, 3.0, "TR"),
        IslamicCity("london", "لندن", "المملكة المتحدة", 51.5072, -0.1276, 0.0, "GB"),
        IslamicCity("paris", "باريس", "فرنسا", 48.8566, 2.3522, 1.0, "FR"),
        IslamicCity("berlin", "برلين", "ألمانيا", 52.5200, 13.4050, 1.0, "DE"),
        IslamicCity("newyork", "نيويورك", "الولايات المتحدة", 40.7128, -74.0060, -5.0, "US"),
        IslamicCity("kualalumpur", "كوالالمبور", "ماليزيا", 3.1390, 101.6869, 8.0, "MY")
    )

    fun findNearestPredefinedCity(latitude: Double, longitude: Double): IslamicCity {
        return predefinedCities.minByOrNull { city ->
            LocationHelper.calculateDistanceMeters(latitude, longitude, city.latitude, city.longitude)
        } ?: predefinedCities.first()
    }

    fun resolveMethodForCity(
        city: IslamicCity,
        requested: PrayerCalculationMethod
    ): PrayerCalculationMethod {
        if (requested != PrayerCalculationMethod.AUTO) return requested
        val cc = city.countryCode.uppercase(Locale.US)
        val countryAr = city.country
        return when {
            cc in listOf("SA", "YE", "QA", "OM", "BH") || countryAr.contains("السعودية") || countryAr.contains("اليمن") ->
                PrayerCalculationMethod.UMM_AL_QURA
            cc in listOf("IQ", "EG", "SY", "LB", "JO", "PS", "LY", "SD") ||
                countryAr.contains("العراق") || countryAr.contains("مصر") || countryAr.contains("الأردن") || countryAr.contains("فلسطين") ->
                PrayerCalculationMethod.IRAQ_EGYPT
            cc in listOf("PK", "IN", "BD", "AF") ->
                PrayerCalculationMethod.KARACHI
            cc in listOf("US", "CA") || countryAr.contains("الولايات المتحدة") ->
                PrayerCalculationMethod.ISNA
            else -> PrayerCalculationMethod.MWL
        }
    }

    fun calculateQibla(latitude: Double, longitude: Double): Float {
        val makkahLat = Math.toRadians(21.4225)
        val makkahLng = Math.toRadians(39.8262)
        val userLat = Math.toRadians(latitude)
        val userLng = Math.toRadians(longitude)

        val deltaLng = makkahLng - userLng
        val y = sin(deltaLng)
        val x = cos(userLat) * tan(makkahLat) - sin(userLat) * cos(deltaLng)

        var qibla = Math.toDegrees(atan2(y, x))
        if (qibla < 0) qibla += 360.0
        return qibla.toFloat()
    }

    fun calculateTimes(
        city: IslamicCity,
        date: Date = Date(),
        method: PrayerCalculationMethod = PrayerCalculationMethod.AUTO,
        asrMadhab: AsrMadhab = AsrMadhab.SHAFI
    ): PrayerSchedule {
        val effectiveMethod = resolveMethodForCity(city, method)

        val calendar = Calendar.getInstance().apply { time = date }
        val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)

        // Solar Declination Angle approximation (Cooper 1969)
        val b = 2 * Math.PI * (dayOfYear - 81) / 365.0
        val declination = Math.toRadians(23.45 * sin(b))

        // Equation of Time (minutes)
        val eotMinutes = 9.87 * sin(2 * b) - 7.53 * cos(b) - 1.5 * sin(b)

        // Solar Noon (hours in local timezone)
        val timeZone = city.timezoneOffset
        val solarNoonUtc = 12.0 - (city.longitude / 15.0) - (eotMinutes / 60.0)
        val solarNoonLocal = (solarNoonUtc + timeZone + 24.0) % 24.0

        val latRad = Math.toRadians(city.latitude)

        // Helper for hour angle at specific depression angle
        fun hourAngle(angleDegrees: Double): Double {
            val altRad = Math.toRadians(-angleDegrees)
            val cosHA = (sin(altRad) - sin(latRad) * sin(declination)) / (cos(latRad) * cos(declination))
            val clamped = cosHA.coerceIn(-1.0, 1.0)
            return Math.toDegrees(acos(clamped)) / 15.0
        }

        // Asr hour angle (Shafi'i: shadowFactor = 1.0, Hanafi: shadowFactor = 2.0)
        fun asrHourAngle(): Double {
            val noonShadow = tan(abs(latRad - declination))
            val asrAlt = atan(1.0 / (asrMadhab.shadowFactor + noonShadow))
            val cosHA = (sin(asrAlt) - sin(latRad) * sin(declination)) / (cos(latRad) * cos(declination))
            val clamped = cosHA.coerceIn(-1.0, 1.0)
            return Math.toDegrees(acos(clamped)) / 15.0
        }

        val fajrHA = hourAngle(effectiveMethod.fajrAngle)
        val sunriseHA = hourAngle(0.833)
        val asrHA = asrHourAngle()

        val fajrDec = (solarNoonLocal - fajrHA + 24.0) % 24.0
        val sunriseDec = (solarNoonLocal - sunriseHA + 24.0) % 24.0
        val dhuhrDec = solarNoonLocal
        val asrDec = (solarNoonLocal + asrHA) % 24.0
        val maghribDec = (solarNoonLocal + sunriseHA) % 24.0
        val ishaDec = if (effectiveMethod.ishaFixedMinutesAfterMaghrib != null) {
            (maghribDec + effectiveMethod.ishaFixedMinutesAfterMaghrib / 60.0) % 24.0
        } else {
            val ishaHA = hourAngle(effectiveMethod.ishaAngle)
            (solarNoonLocal + ishaHA) % 24.0
        }

        fun formatTime(decHours: Double): Pair<String, Pair<Int, Int>> {
            val totalMinutes = ((decHours * 60).roundToInt() % (24 * 60) + (24 * 60)) % (24 * 60)
            val h = totalMinutes / 60
            val m = totalMinutes % 60
            val formatted = String.format(Locale.US, "%02d:%02d", h, m)
            return Pair(formatted, Pair(h, m))
        }

        val (fajrStr, fajrHm) = formatTime(fajrDec)
        val (sunriseStr, sunriseHm) = formatTime(sunriseDec)
        val (dhuhrStr, dhuhrHm) = formatTime(dhuhrDec)
        val (asrStr, asrHm) = formatTime(asrDec)
        val (maghribStr, maghribHm) = formatTime(maghribDec)
        val (ishaStr, ishaHm) = formatTime(ishaDec)

        // Find current time and next prayer
        val currentCal = Calendar.getInstance()
        val currentMinutes = currentCal.get(Calendar.HOUR_OF_DAY) * 60 + currentCal.get(Calendar.MINUTE)

        val timesList = listOf(
            Triple("الفجر", fajrHm.first * 60 + fajrHm.second, fajrStr),
            Triple("الشروق", sunriseHm.first * 60 + sunriseHm.second, sunriseStr),
            Triple("الظهر", dhuhrHm.first * 60 + dhuhrHm.second, dhuhrStr),
            Triple("العصر", asrHm.first * 60 + asrHm.second, asrStr),
            Triple("المغرب", maghribHm.first * 60 + maghribHm.second, maghribStr),
            Triple("العشاء", ishaHm.first * 60 + ishaHm.second, ishaStr)
        )

        var nextPrayer = timesList.firstOrNull { it.second > currentMinutes }
        val diffMinutes: Int
        if (nextPrayer != null) {
            diffMinutes = nextPrayer.second - currentMinutes
        } else {
            nextPrayer = timesList.first()
            diffMinutes = (24 * 60 - currentMinutes) + nextPrayer.second
        }

        val remainingHours = diffMinutes / 60
        val remainingMins = diffMinutes % 60
        val remainingFormatted = if (remainingHours > 0) {
            "$remainingHours ساعة و $remainingMins دقيقة"
        } else {
            "$remainingMins دقيقة"
        }

        val nextName = nextPrayer.first

        return PrayerSchedule(
            fajr = PrayerTime("Fajr", "الفجر", fajrStr, fajrHm.first, fajrHm.second, nextName == "الفجر"),
            sunrise = PrayerTime("Sunrise", "الشروق", sunriseStr, sunriseHm.first, sunriseHm.second, nextName == "الشروق"),
            dhuhr = PrayerTime("Dhuhr", "الظهر", dhuhrStr, dhuhrHm.first, dhuhrHm.second, nextName == "الظهر"),
            asr = PrayerTime("Asr", "العصر", asrStr, asrHm.first, asrHm.second, nextName == "العصر"),
            maghrib = PrayerTime("Maghrib", "المغرب", maghribStr, maghribHm.first, maghribHm.second, nextName == "المغرب"),
            isha = PrayerTime("Isha", "العشاء", ishaStr, ishaHm.first, ishaHm.second, nextName == "العشاء"),
            nextPrayerName = nextName,
            timeRemainingFormatted = remainingFormatted,
            qiblaAngle = calculateQibla(city.latitude, city.longitude),
            effectiveMethod = effectiveMethod
        )
    }

    /**
     * Computes Sunnah & Night prayer milestones from the day's schedule:
     * - Duha start: 15 minutes after sunrise
     * - Islamic Midnight: midpoint between Maghrib and next Fajr
     * - Last Third of Night (Tahajjud): Maghrib + 2/3 of the night duration
     */
    fun calculateSunnahNightTimes(schedule: PrayerSchedule): SunnahNightTimes {
        val sunriseMins = schedule.sunrise.hour24 * 60 + schedule.sunrise.minute
        val duhaStartMins = (sunriseMins + 15) % (24 * 60)

        val maghribMins = schedule.maghrib.hour24 * 60 + schedule.maghrib.minute
        val fajrMins = schedule.fajr.hour24 * 60 + schedule.fajr.minute
        val nightDurationMins = if (fajrMins > maghribMins) {
            fajrMins - maghribMins
        } else {
            (24 * 60 - maghribMins) + fajrMins
        }
        val midnightMins = (maghribMins + nightDurationMins / 2) % (24 * 60)
        val lastThirdMins = (maghribMins + (nightDurationMins * 2) / 3) % (24 * 60)

        fun fmt(totalMinutes: Int): String {
            val norm = ((totalMinutes % (24 * 60)) + (24 * 60)) % (24 * 60)
            return String.format(Locale.US, "%02d:%02d", norm / 60, norm % 60)
        }

        return SunnahNightTimes(
            duhaStartFormatted = fmt(duhaStartMins),
            islamicMidnightFormatted = fmt(midnightMins),
            lastThirdStartFormatted = fmt(lastThirdMins),
            nightDurationHours = nightDurationMins / 60,
            nightDurationRemainingMins = nightDurationMins % 60
        )
    }

    /**
     * Computes a live second-by-second countdown to the next prayer along with progress
     * fraction between the previous prayer and the upcoming prayer.
     */
    fun calculateLiveCountdown(schedule: PrayerSchedule, nowMillis: Long = System.currentTimeMillis()): LivePrayerCountdown {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowSec = cal.get(Calendar.HOUR_OF_DAY) * 3600 + cal.get(Calendar.MINUTE) * 60 + cal.get(Calendar.SECOND)

        val entries = listOf(
            schedule.fajr,
            schedule.sunrise,
            schedule.dhuhr,
            schedule.asr,
            schedule.maghrib,
            schedule.isha
        )
        val entrySeconds = entries.map { it.hour24 * 3600 + it.minute * 60 }

        var nextIdx = entrySeconds.indexOfFirst { it > nowSec }
        val remainingSec: Int
        val spanSec: Int
        if (nextIdx >= 0) {
            val prevSec = if (nextIdx == 0) entrySeconds.last() - 86400 else entrySeconds[nextIdx - 1]
            remainingSec = (entrySeconds[nextIdx] - nowSec).coerceAtLeast(0)
            spanSec = (entrySeconds[nextIdx] - prevSec).coerceAtLeast(1)
        } else {
            nextIdx = 0
            val prevSec = entrySeconds.last()
            val targetSec = entrySeconds.first() + 86400
            remainingSec = (targetSec - nowSec).coerceAtLeast(0)
            spanSec = (targetSec - prevSec).coerceAtLeast(1)
        }

        val hours = remainingSec / 3600
        val minutes = (remainingSec % 3600) / 60
        val seconds = remainingSec % 60
        val progress = (1f - (remainingSec.toFloat() / spanSec.toFloat())).coerceIn(0f, 1f)
        val nextPrayer = entries[nextIdx]

        return LivePrayerCountdown(
            nextPrayerName = nextPrayer.arabicName,
            nextPrayerTimeFormatted = nextPrayer.timeFormatted,
            hours = hours,
            minutes = minutes,
            seconds = seconds,
            clockFormatted = String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds),
            progressFraction = progress
        )
    }

    /**
     * Formats 24h hour/minute into crisp 12-hour display plus Arabic period marker ("ص" / "م").
     * Example: (5, 14) -> ("5:14", "ص"), (17, 5) -> ("5:05", "م"), (0, 30) -> ("12:30", "ص").
     */
    fun format12HourArabic(hour24: Int, minute: Int): Pair<String, String> {
        val normHour = ((hour24 % 24) + 24) % 24
        val normMin = minute.coerceIn(0, 59)
        val period = if (normHour < 12) "ص" else "م"
        val hour12 = when {
            normHour == 0 -> 12
            normHour > 12 -> normHour - 12
            else -> normHour
        }
        return String.format(Locale.US, "%d:%02d", hour12, normMin) to period
    }
}

data class SunnahNightTimes(
    val duhaStartFormatted: String,
    val islamicMidnightFormatted: String,
    val lastThirdStartFormatted: String,
    val nightDurationHours: Int,
    val nightDurationRemainingMins: Int
)

data class LivePrayerCountdown(
    val nextPrayerName: String,
    val nextPrayerTimeFormatted: String,
    val hours: Int,
    val minutes: Int,
    val seconds: Int,
    val clockFormatted: String,
    val progressFraction: Float
)
