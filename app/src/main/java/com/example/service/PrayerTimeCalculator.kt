package com.example.service

import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.*

enum class PrayerCalculationMethod(
    val id: String,
    val titleArabic: String,
    val descriptionArabic: String,
    val fajrAngle: Double,
    val ishaAngle: Double,
    val ishaFixedMinutesAfterMaghrib: Int? = null,
    val dhuhrMarginMinutes: Int = 1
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

data class PrayerTimeAdjustments(
    val fajr: Int = 0,
    val sunrise: Int = 0,
    val dhuhr: Int = 0,
    val asr: Int = 0,
    val maghrib: Int = 0,
    val isha: Int = 0
) {
    val hasAnyAdjustment: Boolean
        get() = fajr != 0 || sunrise != 0 || dhuhr != 0 || asr != 0 || maghrib != 0 || isha != 0

    fun clamped(): PrayerTimeAdjustments = copy(
        fajr = fajr.coerceIn(-15, 15),
        sunrise = sunrise.coerceIn(-15, 15),
        dhuhr = dhuhr.coerceIn(-15, 15),
        asr = asr.coerceIn(-15, 15),
        maghrib = maghrib.coerceIn(-15, 15),
        isha = isha.coerceIn(-15, 15)
    )
}

data class IslamicCity(
    val id: String,
    val nameArabic: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val timezoneOffset: Double, // fallback standard offset in hours
    val countryCode: String = "",
    val timeZoneId: String = "" // IANA TimeZone ID for automatic DST & accurate city clock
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
    val effectiveMethod: PrayerCalculationMethod = PrayerCalculationMethod.IRAQ_EGYPT,
    val tomorrowFajr: PrayerTime? = null,
    val cityTimeZoneId: String = "",
    val isDstActive: Boolean = false
)

object PrayerTimeCalculator {
    val predefinedCities = listOf(
        // === جميع محافظات العراق الـ 18 ===
        IslamicCity("baghdad", "بغداد", "العراق", 33.3152, 44.3661, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("basra", "البصرة", "العراق", 30.5085, 47.7804, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("mosul", "الموصل (نينوى)", "العراق", 36.3489, 43.1577, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("erbil", "أربيل", "العراق", 36.1911, 44.0092, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("sulaymaniyah", "السليمانية", "العراق", 35.5650, 45.4329, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("duhok", "دهوك", "العراق", 36.8679, 42.9489, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("kirkuk", "كركوك", "العراق", 35.4681, 44.3922, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("najaf", "النجف الأشرف", "العراق", 31.9996, 44.3267, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("karbala", "كربلاء المقدسة", "العراق", 32.6160, 44.0249, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("hilla", "الحلة (بابل)", "العراق", 32.4637, 44.4196, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("ramadi", "الرمادي (الأنبار)", "العراق", 33.4258, 43.2992, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("baqubah", "بعقوبة (ديالى)", "العراق", 33.7486, 44.6059, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("kut", "الكوت (واسط)", "العراق", 32.5128, 45.8182, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("nasiriyah", "الناصرية (ذي قار)", "العراق", 31.0439, 46.2573, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("amarah", "العمارة (ميسان)", "العراق", 31.8356, 47.1448, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("samawah", "السماوة (المثنى)", "العراق", 31.3320, 45.2944, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("diwaniyah", "الديوانية (القادسية)", "العراق", 31.9929, 44.9255, 3.0, "IQ", "Asia/Baghdad"),
        IslamicCity("tikrit", "تكريت (صلاح الدين)", "العراق", 34.6158, 43.6786, 3.0, "IQ", "Asia/Baghdad"),

        // === المملكة العربية السعودية ===
        IslamicCity("makkah", "مكة المكرمة", "السعودية", 21.4225, 39.8262, 3.0, "SA", "Asia/Riyadh"),
        IslamicCity("madinah", "المدينة المنورة", "السعودية", 24.4672, 39.6111, 3.0, "SA", "Asia/Riyadh"),
        IslamicCity("riyadh", "الرياض", "السعودية", 24.7136, 46.6753, 3.0, "SA", "Asia/Riyadh"),
        IslamicCity("jeddah", "جدة", "السعودية", 21.4858, 39.1925, 3.0, "SA", "Asia/Riyadh"),
        IslamicCity("dammam", "الدمام", "السعودية", 26.4207, 50.0888, 3.0, "SA", "Asia/Riyadh"),
        IslamicCity("abha", "أبها", "السعودية", 18.2164, 42.5053, 3.0, "SA", "Asia/Riyadh"),

        // === مصر ===
        IslamicCity("cairo", "القاهرة", "مصر", 30.0444, 31.2357, 2.0, "EG", "Africa/Cairo"),
        IslamicCity("alexandria", "الإسكندرية", "مصر", 31.2001, 29.9187, 2.0, "EG", "Africa/Cairo"),
        IslamicCity("giza", "الجيزة", "مصر", 30.0131, 31.2089, 2.0, "EG", "Africa/Cairo"),
        IslamicCity("mansoura", "المنصورة", "مصر", 31.0409, 31.3785, 2.0, "EG", "Africa/Cairo"),
        IslamicCity("aswan", "أسوان", "مصر", 24.0889, 32.8998, 2.0, "EG", "Africa/Cairo"),

        // === بلاد الشام ===
        IslamicCity("jerusalem", "القدس الشريف", "فلسطين", 31.7683, 35.2137, 2.0, "PS", "Asia/Jerusalem"),
        IslamicCity("gaza", "غزة", "فلسطين", 31.5017, 34.4668, 2.0, "PS", "Asia/Gaza"),
        IslamicCity("amman", "عمّان", "الأردن", 31.9454, 35.9284, 3.0, "JO", "Asia/Amman"),
        IslamicCity("irbid", "إربد", "الأردن", 32.5568, 35.8469, 3.0, "JO", "Asia/Amman"),
        IslamicCity("damascus", "دمشق", "سوريا", 33.5138, 36.2765, 3.0, "SY", "Asia/Damascus"),
        IslamicCity("aleppo", "حلب", "سوريا", 36.2021, 37.1343, 3.0, "SY", "Asia/Damascus"),
        IslamicCity("beirut", "بيروت", "لبنان", 33.8938, 35.5018, 2.0, "LB", "Asia/Beirut"),

        // === الخليج واليمن ===
        IslamicCity("dubai", "دبي", "الإمارات", 25.2048, 55.2708, 4.0, "AE", "Asia/Dubai"),
        IslamicCity("abudhabi", "أبوظبي", "الإمارات", 24.4539, 54.3773, 4.0, "AE", "Asia/Dubai"),
        IslamicCity("kuwait", "مدينة الكويت", "الكويت", 29.3759, 47.9774, 3.0, "KW", "Asia/Kuwait"),
        IslamicCity("doha", "الدوحة", "قطر", 25.2854, 51.5310, 3.0, "QA", "Asia/Qatar"),
        IslamicCity("manama", "المنامة", "البحرين", 26.2285, 50.5860, 3.0, "BH", "Asia/Bahrain"),
        IslamicCity("muscat", "مسقط", "عُمان", 23.5880, 58.3829, 4.0, "OM", "Asia/Muscat"),
        IslamicCity("sanaa", "صنعاء", "اليمن", 15.3694, 44.1910, 3.0, "YE", "Asia/Aden"),
        IslamicCity("aden", "عدن", "اليمن", 12.7855, 45.0187, 3.0, "YE", "Asia/Aden"),

        // === المغرب العربي والسودان ===
        IslamicCity("algiers", "الجزائر", "الجزائر", 36.7538, 3.0588, 1.0, "DZ", "Africa/Algiers"),
        IslamicCity("oran", "وهران", "الجزائر", 35.6969, -0.6331, 1.0, "DZ", "Africa/Algiers"),
        IslamicCity("rabat", "الرباط", "المغرب", 34.0209, -6.8416, 1.0, "MA", "Africa/Casablanca"),
        IslamicCity("casablanca", "الدار البيضاء", "المغرب", 33.5731, -7.5898, 1.0, "MA", "Africa/Casablanca"),
        IslamicCity("tunis", "تونس", "تونس", 36.8065, 10.1815, 1.0, "TN", "Africa/Tunis"),
        IslamicCity("tripoli", "طرابلس", "ليبيا", 32.8872, 13.1913, 2.0, "LY", "Africa/Tripoli"),
        IslamicCity("khartoum", "الخرطوم", "السودان", 15.5007, 32.5599, 2.0, "SD", "Africa/Khartoum"),

        // === مدن إسلامية وعالمية ===
        IslamicCity("istanbul", "إسطنبول", "تركيا", 41.0082, 28.9784, 3.0, "TR", "Europe/Istanbul"),
        IslamicCity("ankara", "أنقرة", "تركيا", 39.9334, 32.8597, 3.0, "TR", "Europe/Istanbul"),
        IslamicCity("london", "لندن", "المملكة المتحدة", 51.5072, -0.1276, 0.0, "GB", "Europe/London"),
        IslamicCity("paris", "باريس", "فرنسا", 48.8566, 2.3522, 1.0, "FR", "Europe/Paris"),
        IslamicCity("berlin", "برلين", "ألمانيا", 52.5200, 13.4050, 1.0, "DE", "Europe/Berlin"),
        IslamicCity("newyork", "نيويورك", "الولايات المتحدة", 40.7128, -74.0060, -5.0, "US", "America/New_York"),
        IslamicCity("kualalumpur", "كوالالمبور", "ماليزيا", 3.1390, 101.6869, 8.0, "MY", "Asia/Kuala_Lumpur")
    )

    fun resolveTimeZone(city: IslamicCity): TimeZone {
        if (city.timeZoneId.isNotBlank()) {
            return TimeZone.getTimeZone(city.timeZoneId)
        }
        val sign = if (city.timezoneOffset >= 0) "+" else "-"
        val absMinutes = (abs(city.timezoneOffset) * 60.0).roundToInt()
        val hours = absMinutes / 60
        val mins = absMinutes % 60
        return TimeZone.getTimeZone(String.format(Locale.US, "GMT%s%02d:%02d", sign, hours, mins))
    }

    fun resolveTimeZoneOffsetHours(city: IslamicCity, date: Date): Double {
        val tz = resolveTimeZone(city)
        return tz.getOffset(date.time) / 3_600_000.0
    }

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

    private data class SolarPosition(
        val declinationRad: Double,
        val equationOfTimeHours: Double
    )

    private data class RawDayPrayers(
        val fajrMinutes: Int,
        val sunriseMinutes: Int,
        val dhuhrMinutes: Int,
        val asrMinutes: Int,
        val maghribMinutes: Int,
        val ishaMinutes: Int,
        val isDstActive: Boolean
    )

    private fun fixAngle(a: Double): Double {
        var r = a - 360.0 * floor(a / 360.0)
        if (r < 0.0) r += 360.0
        return r
    }

    private fun fixHour(h: Double): Double {
        var r = h - 24.0 * floor(h / 24.0)
        if (r < 0.0) r += 24.0
        return r
    }

    private fun sinDeg(d: Double): Double = sin(Math.toRadians(d))
    private fun cosDeg(d: Double): Double = cos(Math.toRadians(d))
    private fun atan2Deg(y: Double, x: Double): Double = Math.toDegrees(atan2(y, x))

    private fun julianDay(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    /**
     * High-precision USNO / Jean Meeus solar ephemeris (< 0.01° declination accuracy).
     */
    private fun sunPosition(jd: Double): SolarPosition {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2.0 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = atan2Deg(cosDeg(e) * sinDeg(l), cosDeg(l)) / 15.0
        val eqt = q / 15.0 - fixHour(ra)
        val declRad = asin((sinDeg(e) * sinDeg(l)).coerceIn(-1.0, 1.0))
        return SolarPosition(declRad, eqt)
    }

    private fun computeRawDayPrayers(
        city: IslamicCity,
        date: Date,
        effectiveMethod: PrayerCalculationMethod,
        asrMadhab: AsrMadhab,
        adjustments: PrayerTimeAdjustments
    ): RawDayPrayers {
        val tz = resolveTimeZone(city)
        val cal = Calendar.getInstance(tz).apply { time = date }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)

        // Evaluate DST at noon of the target date in the city's timezone
        val noonCal = Calendar.getInstance(tz).apply {
            set(year, month - 1, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val timeZoneHours = tz.getOffset(noonCal.timeInMillis) / 3_600_000.0
        val isDst = tz.inDaylightTime(noonCal.time)

        val jDate = julianDay(year, month, day) - city.longitude / (15.0 * 24.0)
        val latRad = Math.toRadians(city.latitude)

        fun midDay(dayPortion: Double): Double {
            val eqt = sunPosition(jDate + dayPortion).equationOfTimeHours
            return fixHour(12.0 - eqt)
        }

        fun sunAngleTime(angleDegrees: Double, dayPortion: Double, ccw: Boolean): Double {
            val decl = sunPosition(jDate + dayPortion).declinationRad
            val noon = midDay(dayPortion)
            val altRad = Math.toRadians(-angleDegrees)
            val cosHA = (sin(altRad) - sin(latRad) * sin(decl)) / (cos(latRad) * cos(decl))
            val clamped = cosHA.coerceIn(-1.0, 1.0)
            val t = Math.toDegrees(acos(clamped)) / 15.0
            return noon + if (ccw) -t else t
        }

        fun asrTime(dayPortion: Double): Double {
            val decl = sunPosition(jDate + dayPortion).declinationRad
            val noon = midDay(dayPortion)
            val shadow = tan(abs(latRad - decl))
            val asrAlt = atan(1.0 / (asrMadhab.shadowFactor + shadow))
            val cosHA = (sin(asrAlt) - sin(latRad) * sin(decl)) / (cos(latRad) * cos(decl))
            val clamped = cosHA.coerceIn(-1.0, 1.0)
            val t = Math.toDegrees(acos(clamped)) / 15.0
            return noon + t
        }

        // Two-pass iterative astronomical calculation for exact solar declination at each prayer hour
        var fajrH = 5.0 / 24.0
        var sunriseH = 6.0 / 24.0
        var dhuhrH = 12.0 / 24.0
        var asrH = 13.0 / 24.0
        var maghribH = 18.0 / 24.0
        var ishaH = 18.0 / 24.0

        repeat(2) {
            fajrH = sunAngleTime(effectiveMethod.fajrAngle, fajrH, ccw = true) / 24.0
            sunriseH = sunAngleTime(0.833, sunriseH, ccw = true) / 24.0
            dhuhrH = midDay(dhuhrH) / 24.0
            asrH = asrTime(asrH) / 24.0
            maghribH = sunAngleTime(0.833, maghribH, ccw = false) / 24.0
            ishaH = if (effectiveMethod.ishaFixedMinutesAfterMaghrib != null) {
                maghribH + (effectiveMethod.ishaFixedMinutesAfterMaghrib / (24.0 * 60.0))
            } else {
                sunAngleTime(effectiveMethod.ishaAngle, ishaH, ccw = false) / 24.0
            }
        }

        val tzShift = timeZoneHours - city.longitude / 15.0
        val safeAdj = adjustments.clamped()

        fun toAdjustedMinutes(dayFraction: Double, extraMinutes: Int): Int {
            val localHours = dayFraction * 24.0 + tzShift
            val rounded = (localHours * 60.0).roundToInt() + extraMinutes
            return ((rounded % (24 * 60)) + (24 * 60)) % (24 * 60)
        }

        val fajrMin = toAdjustedMinutes(fajrH, safeAdj.fajr)
        val sunriseMin = toAdjustedMinutes(sunriseH, safeAdj.sunrise)
        val dhuhrMin = toAdjustedMinutes(dhuhrH, effectiveMethod.dhuhrMarginMinutes + safeAdj.dhuhr)
        val asrMin = toAdjustedMinutes(asrH, safeAdj.asr)
        val maghribMin = toAdjustedMinutes(maghribH, safeAdj.maghrib)
        val ishaMin = if (effectiveMethod.ishaFixedMinutesAfterMaghrib != null) {
            ((maghribMin + effectiveMethod.ishaFixedMinutesAfterMaghrib + safeAdj.isha) % (24 * 60) + (24 * 60)) % (24 * 60)
        } else {
            toAdjustedMinutes(ishaH, safeAdj.isha)
        }

        return RawDayPrayers(
            fajrMinutes = fajrMin,
            sunriseMinutes = sunriseMin,
            dhuhrMinutes = dhuhrMin,
            asrMinutes = asrMin,
            maghribMinutes = maghribMin,
            ishaMinutes = ishaMin,
            isDstActive = isDst
        )
    }

    private fun buildPrayerTime(name: String, arabicName: String, totalMinutes: Int, isNext: Boolean): PrayerTime {
        val norm = ((totalMinutes % (24 * 60)) + (24 * 60)) % (24 * 60)
        val h = norm / 60
        val m = norm % 60
        val formatted = String.format(Locale.US, "%02d:%02d", h, m)
        return PrayerTime(name, arabicName, formatted, h, m, isNext)
    }

    fun calculateTimes(
        city: IslamicCity,
        date: Date = Date(),
        method: PrayerCalculationMethod = PrayerCalculationMethod.AUTO,
        asrMadhab: AsrMadhab = AsrMadhab.SHAFI,
        adjustments: PrayerTimeAdjustments = PrayerTimeAdjustments()
    ): PrayerSchedule {
        val effectiveMethod = resolveMethodForCity(city, method)
        val tz = resolveTimeZone(city)
        val rawToday = computeRawDayPrayers(city, date, effectiveMethod, asrMadhab, adjustments)

        // Compute tomorrow's exact Fajr for accurate post-Isha countdown
        val tomorrowCal = Calendar.getInstance(tz).apply {
            time = date
            add(Calendar.DAY_OF_YEAR, 1)
        }
        val rawTomorrow = computeRawDayPrayers(city, tomorrowCal.time, effectiveMethod, asrMadhab, adjustments)
        val tomorrowFajr = buildPrayerTime("Fajr", "الفجر", rawTomorrow.fajrMinutes, isNext = false)

        // Evaluate current time in the SELECTED CITY'S timezone so countdown matches city clock!
        val currentCal = Calendar.getInstance(tz)
        val currentMinutes = currentCal.get(Calendar.HOUR_OF_DAY) * 60 + currentCal.get(Calendar.MINUTE)

        val timesList = listOf(
            "الفجر" to rawToday.fajrMinutes,
            "الشروق" to rawToday.sunriseMinutes,
            "الظهر" to rawToday.dhuhrMinutes,
            "العصر" to rawToday.asrMinutes,
            "المغرب" to rawToday.maghribMinutes,
            "العشاء" to rawToday.ishaMinutes
        )

        var nextEntry = timesList.firstOrNull { it.second > currentMinutes }
        val diffMinutes: Int
        if (nextEntry != null) {
            diffMinutes = nextEntry.second - currentMinutes
        } else {
            nextEntry = "الفجر" to rawTomorrow.fajrMinutes
            diffMinutes = (24 * 60 - currentMinutes) + rawTomorrow.fajrMinutes
        }

        val remainingHours = diffMinutes / 60
        val remainingMins = diffMinutes % 60
        val remainingFormatted = if (remainingHours > 0) {
            "$remainingHours ساعة و $remainingMins دقيقة"
        } else {
            "$remainingMins دقيقة"
        }

        val nextName = nextEntry.first

        return PrayerSchedule(
            fajr = buildPrayerTime("Fajr", "الفجر", rawToday.fajrMinutes, nextName == "الفجر"),
            sunrise = buildPrayerTime("Sunrise", "الشروق", rawToday.sunriseMinutes, nextName == "الشروق"),
            dhuhr = buildPrayerTime("Dhuhr", "الظهر", rawToday.dhuhrMinutes, nextName == "الظهر"),
            asr = buildPrayerTime("Asr", "العصر", rawToday.asrMinutes, nextName == "العصر"),
            maghrib = buildPrayerTime("Maghrib", "المغرب", rawToday.maghribMinutes, nextName == "المغرب"),
            isha = buildPrayerTime("Isha", "العشاء", rawToday.ishaMinutes, nextName == "العشاء"),
            nextPrayerName = nextName,
            timeRemainingFormatted = remainingFormatted,
            qiblaAngle = calculateQibla(city.latitude, city.longitude),
            effectiveMethod = effectiveMethod,
            tomorrowFajr = tomorrowFajr,
            cityTimeZoneId = tz.id,
            isDstActive = rawToday.isDstActive
        )
    }

    /**
     * Computes Sunnah & Night prayer milestones from the day's schedule:
     * - Duha start: 15 minutes after sunrise
     * - Islamic Midnight: midpoint between Maghrib and next Fajr (uses tomorrowFajr if available)
     * - Last Third of Night (Tahajjud): Maghrib + 2/3 of the night duration
     */
    fun calculateSunnahNightTimes(schedule: PrayerSchedule): SunnahNightTimes {
        val sunriseMins = schedule.sunrise.hour24 * 60 + schedule.sunrise.minute
        val duhaStartMins = (sunriseMins + 15) % (24 * 60)

        val maghribMins = schedule.maghrib.hour24 * 60 + schedule.maghrib.minute
        val nextFajr = schedule.tomorrowFajr ?: schedule.fajr
        val fajrMins = nextFajr.hour24 * 60 + nextFajr.minute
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
     * Computes a live second-by-second countdown to the next prayer in the schedule's timezone,
     * using tomorrow's actual Fajr when after Isha.
     */
    fun calculateLiveCountdown(schedule: PrayerSchedule, nowMillis: Long = System.currentTimeMillis()): LivePrayerCountdown {
        val tz = if (schedule.cityTimeZoneId.isNotBlank()) {
            TimeZone.getTimeZone(schedule.cityTimeZoneId)
        } else {
            TimeZone.getDefault()
        }
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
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
        val nextPrayer: PrayerTime
        if (nextIdx >= 0) {
            val prevSec = if (nextIdx == 0) entrySeconds.last() - 86400 else entrySeconds[nextIdx - 1]
            remainingSec = (entrySeconds[nextIdx] - nowSec).coerceAtLeast(0)
            spanSec = (entrySeconds[nextIdx] - prevSec).coerceAtLeast(1)
            nextPrayer = entries[nextIdx]
        } else {
            val tomFajr = schedule.tomorrowFajr ?: schedule.fajr
            val prevSec = entrySeconds.last()
            val targetSec = (tomFajr.hour24 * 3600 + tomFajr.minute * 60) + 86400
            remainingSec = (targetSec - nowSec).coerceAtLeast(0)
            spanSec = (targetSec - prevSec).coerceAtLeast(1)
            nextPrayer = tomFajr
        }

        val hours = remainingSec / 3600
        val minutes = (remainingSec % 3600) / 60
        val seconds = remainingSec % 60
        val progress = (1f - (remainingSec.toFloat() / spanSec.toFloat())).coerceIn(0f, 1f)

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
