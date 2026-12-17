package com.example

import android.media.AudioManager
import com.example.service.AsrMadhab
import com.example.service.AthanPlayerController
import com.example.service.PrayerCalculationMethod
import com.example.service.PrayerReminderReceiver
import com.example.service.PrayerTimeAdjustments
import com.example.service.PrayerTimeCalculator
import com.example.service.UserSettings
import com.example.ui.screens.QiyamScrollEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PrayerAndQiyamUnitTest {

    @Test
    fun baghdadEquinoxPrayerTimesMatchOfficialRange() {
        val baghdad = PrayerTimeCalculator.predefinedCities.first { it.id == "baghdad" }
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Baghdad")).apply {
            set(2026, Calendar.MARCH, 21, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val schedule = PrayerTimeCalculator.calculateTimes(
            city = baghdad,
            date = cal.time,
            method = PrayerCalculationMethod.IRAQ_EGYPT,
            asrMadhab = AsrMadhab.SHAFI
        )

        val fajrMin = schedule.fajr.hour24 * 60 + schedule.fajr.minute
        val sunriseMin = schedule.sunrise.hour24 * 60 + schedule.sunrise.minute
        val dhuhrMin = schedule.dhuhr.hour24 * 60 + schedule.dhuhr.minute
        val asrMin = schedule.asr.hour24 * 60 + schedule.asr.minute
        val maghribMin = schedule.maghrib.hour24 * 60 + schedule.maghrib.minute
        val ishaMin = schedule.isha.hour24 * 60 + schedule.isha.minute

        // Strict chronological ordering
        assertTrue(fajrMin < sunriseMin)
        assertTrue(sunriseMin < dhuhrMin)
        assertTrue(dhuhrMin < asrMin)
        assertTrue(asrMin < maghribMin)
        assertTrue(maghribMin < ishaMin)

        // Baghdad March 21 official Dhuhr ~12:10 (±3 min) and Maghrib ~18:13 (±3 min)
        assertTrue("Expected Baghdad Dhuhr around 12:10, got ${schedule.dhuhr.timeFormatted}", dhuhrMin in (12 * 60 + 5)..(12 * 60 + 16))
        assertTrue("Expected Baghdad Maghrib around 18:13, got ${schedule.maghrib.timeFormatted}", maghribMin in (18 * 60 + 8)..(18 * 60 + 20))
        assertNotNull(schedule.tomorrowFajr)
        assertEquals("Asia/Baghdad", schedule.cityTimeZoneId)
    }

    @Test
    fun automaticDstShiftsLondonDhuhrInSummer() {
        val london = PrayerTimeCalculator.predefinedCities.first { it.id == "london" }

        val winterCal = Calendar.getInstance(TimeZone.getTimeZone("Europe/London")).apply {
            set(2026, Calendar.JANUARY, 15, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val summerCal = Calendar.getInstance(TimeZone.getTimeZone("Europe/London")).apply {
            set(2026, Calendar.JULY, 15, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val winterSchedule = PrayerTimeCalculator.calculateTimes(london, winterCal.time, PrayerCalculationMethod.MWL)
        val summerSchedule = PrayerTimeCalculator.calculateTimes(london, summerCal.time, PrayerCalculationMethod.MWL)

        assertFalse(winterSchedule.isDstActive)
        assertTrue(summerSchedule.isDstActive)

        val winterDhuhrMin = winterSchedule.dhuhr.hour24 * 60 + winterSchedule.dhuhr.minute
        val summerDhuhrMin = summerSchedule.dhuhr.hour24 * 60 + summerSchedule.dhuhr.minute
        // In BST (UTC+1), London solar noon is around 13:06 vs ~12:10 in GMT (UTC+0)
        assertTrue("Expected summer London Dhuhr >= 13:00 (DST), got ${summerSchedule.dhuhr.timeFormatted}", summerDhuhrMin >= 13 * 60)
        assertTrue("Expected winter London Dhuhr < 12:30 (GMT), got ${winterSchedule.dhuhr.timeFormatted}", winterDhuhrMin < 12 * 60 + 30)
    }

    @Test
    fun manualPrayerMinuteAdjustmentsShiftExactMinutesAndClamp() {
        val makkah = PrayerTimeCalculator.predefinedCities.first { it.id == "makkah" }
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Riyadh")).apply {
            set(2026, Calendar.MAY, 10, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val base = PrayerTimeCalculator.calculateTimes(makkah, cal.time, PrayerCalculationMethod.UMM_AL_QURA)
        val adjusted = PrayerTimeCalculator.calculateTimes(
            city = makkah,
            date = cal.time,
            method = PrayerCalculationMethod.UMM_AL_QURA,
            adjustments = PrayerTimeAdjustments(fajr = 4, dhuhr = -3, maghrib = 2, isha = 99) // 99 clamps to +15
        )

        val baseFajr = base.fajr.hour24 * 60 + base.fajr.minute
        val adjFajr = adjusted.fajr.hour24 * 60 + adjusted.fajr.minute
        assertEquals(4, adjFajr - baseFajr)

        val baseDhuhr = base.dhuhr.hour24 * 60 + base.dhuhr.minute
        val adjDhuhr = adjusted.dhuhr.hour24 * 60 + adjusted.dhuhr.minute
        assertEquals(-3, adjDhuhr - baseDhuhr)

        val baseMaghrib = base.maghrib.hour24 * 60 + base.maghrib.minute
        val adjMaghrib = adjusted.maghrib.hour24 * 60 + adjusted.maghrib.minute
        assertEquals(2, adjMaghrib - baseMaghrib)

        // Umm al-Qura Isha = adjusted Maghrib + 90 + clamped isha adjustment (+15)
        val adjIsha = adjusted.isha.hour24 * 60 + adjusted.isha.minute
        assertEquals((adjMaghrib + 90 + 15) % (24 * 60), adjIsha)
    }

    @Test
    fun athanSilentModeRespectPolicyWorksAsConfigured() {
        // Default (respectSilentMode = true): silences on SILENT and VIBRATE, plays on NORMAL
        assertTrue(AthanPlayerController.shouldSilenceForRingerMode(AudioManager.RINGER_MODE_SILENT, true))
        assertTrue(AthanPlayerController.shouldSilenceForRingerMode(AudioManager.RINGER_MODE_VIBRATE, true))
        assertFalse(AthanPlayerController.shouldSilenceForRingerMode(AudioManager.RINGER_MODE_NORMAL, true))

        // User opted out (respectSilentMode = false): plays even on SILENT/VIBRATE
        assertFalse(AthanPlayerController.shouldSilenceForRingerMode(AudioManager.RINGER_MODE_SILENT, false))
        assertFalse(AthanPlayerController.shouldSilenceForRingerMode(AudioManager.RINGER_MODE_VIBRATE, false))
        assertFalse(AthanPlayerController.shouldSilenceForRingerMode(AudioManager.RINGER_MODE_NORMAL, false))
    }

    @Test
    fun alertModeNormalizationAndPerPrayerToggleValidation() {
        assertEquals("athan", PrayerReminderReceiver.normalizeAlertMode("athan"))
        assertEquals("chime", PrayerReminderReceiver.normalizeAlertMode("chime"))
        assertEquals("chime", PrayerReminderReceiver.normalizeAlertMode("notification"))
        assertEquals("silent", PrayerReminderReceiver.normalizeAlertMode("silent"))
        assertEquals("chime", PrayerReminderReceiver.normalizeAlertMode(null))

        val settings = UserSettings(athanFajr = false, athanDhuhr = true, athanIsha = false)
        assertFalse(PrayerReminderReceiver.isPrayerEnabled("الفجر", settings))
        assertTrue(PrayerReminderReceiver.isPrayerEnabled("الظهر", settings))
        assertFalse(PrayerReminderReceiver.isPrayerEnabled("العشاء", settings))
    }

    @Test
    fun qiyamScrollEngineComputesSmoothBoundedDeltaAndArabicDigits() {
        val delta1x = QiyamScrollEngine.computeDeltaPx(speedMultiplier = 1.0f, deltaSeconds = 0.016f, density = 3.0f)
        val delta2x = QiyamScrollEngine.computeDeltaPx(speedMultiplier = 2.0f, deltaSeconds = 0.016f, density = 3.0f)
        assertTrue(delta1x > 0f)
        assertEquals(delta1x * 2f, delta2x, 0.001f)

        // Frame drop guard caps deltaSeconds at 0.1s
        val hugeDropDelta = QiyamScrollEngine.computeDeltaPx(speedMultiplier = 1.0f, deltaSeconds = 5.0f, density = 2.0f)
        val maxGuardDelta = QiyamScrollEngine.computeDeltaPx(speedMultiplier = 1.0f, deltaSeconds = 0.1f, density = 2.0f)
        assertEquals(maxGuardDelta, hugeDropDelta, 0.001f)

        assertEquals("٢٥٥", QiyamScrollEngine.toArabicIndicDigits(255))
    }
}
