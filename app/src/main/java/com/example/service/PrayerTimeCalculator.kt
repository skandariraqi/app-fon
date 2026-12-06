package com.example.service

import java.util.Calendar
import java.util.Date
import kotlin.math.*

data class IslamicCity(
    val id: String,
    val nameArabic: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val timezoneOffset: Double // in hours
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
    val qiblaAngle: Float
)

object PrayerTimeCalculator {
    val predefinedCities = listOf(
        IslamicCity("makkah", "مكة المكرمة", "المملكة العربية السعودية", 21.4225, 39.8262, 3.0),
        IslamicCity("madinah", "المدينة المنورة", "المملكة العربية السعودية", 24.4672, 39.6111, 3.0),
        IslamicCity("riyadh", "الرياض", "المملكة العربية السعودية", 24.7136, 46.6753, 3.0),
        IslamicCity("cairo", "القاهرة", "مصر", 30.0444, 31.2357, 2.0),
        IslamicCity("baghdad", "بغداد", "العراق", 33.3152, 44.3661, 3.0),
        IslamicCity("jerusalem", "القدس الشريف", "فلسطين", 31.7683, 35.2137, 2.0),
        IslamicCity("dubai", "دبي", "الإمارات العربية المتحدة", 25.2048, 55.2708, 4.0),
        IslamicCity("amman", "عمان", "الأردن", 31.9454, 35.9284, 3.0),
        IslamicCity("algiers", "الجزائر", "الجزائر", 36.7538, 3.0588, 1.0),
        IslamicCity("rabat", "الرباط", "المغرب", 34.0209, -6.8416, 1.0),
        IslamicCity("istanbul", "إسطنبول", "تركيا", 41.0082, 28.9784, 3.0)
    )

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

    fun calculateTimes(city: IslamicCity, date: Date = Date()): PrayerSchedule {
        val calendar = Calendar.getInstance().apply { time = date }
        val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)

        // Solar Declination Angle approximation (Cooper 1969)
        val b = 2 * Math.PI * (dayOfYear - 81) / 365.0
        val declination = Math.toRadians(23.45 * sin(b))

        // Equation of Time (minutes)
        val eotMinutes = 9.87 * sin(2 * b) - 7.53 * cos(b) - 1.5 * sin(b)

        // Solar Noon (hours in UTC)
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

        // Asr hour angle (Shafi'i: shadow = length + noon shadow)
        fun asrHourAngle(): Double {
            val noonShadow = tan(abs(latRad - declination))
            val asrAlt = atan(1.0 / (1.0 + noonShadow))
            val cosHA = (sin(asrAlt) - sin(latRad) * sin(declination)) / (cos(latRad) * cos(declination))
            val clamped = cosHA.coerceIn(-1.0, 1.0)
            return Math.toDegrees(acos(clamped)) / 15.0
        }

        // Standard angles: Fajr 18.5 deg, Sunrise 0.833 deg, Isha 17.5 deg
        val fajrHA = hourAngle(18.5)
        val sunriseHA = hourAngle(0.833)
        val asrHA = asrHourAngle()
        val ishaHA = hourAngle(17.5)

        val fajrDec = (solarNoonLocal - fajrHA + 24.0) % 24.0
        val sunriseDec = (solarNoonLocal - sunriseHA + 24.0) % 24.0
        val dhuhrDec = solarNoonLocal
        val asrDec = (solarNoonLocal + asrHA) % 24.0
        val maghribDec = (solarNoonLocal + sunriseHA) % 24.0
        val ishaDec = (solarNoonLocal + ishaHA) % 24.0

        fun formatTime(decHours: Double): Pair<String, Pair<Int, Int>> {
            val totalMinutes = (decHours * 60).roundToInt() % (24 * 60)
            val h = totalMinutes / 60
            val m = totalMinutes % 60
            val formatted = String.format(java.util.Locale.US, "%02d:%02d", h, m)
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
        var diffMinutes: Int
        if (nextPrayer != null) {
            diffMinutes = nextPrayer.second - currentMinutes
        } else {
            // Next is tomorrow's Fajr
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
            qiblaAngle = calculateQibla(city.latitude, city.longitude)
        )
    }
}
