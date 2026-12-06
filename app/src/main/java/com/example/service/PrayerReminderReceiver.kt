package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.widget.SadafPrayerWidgetProvider
import java.util.Calendar

/**
 * Reliable, Play-Policy-compliant background prayer reminder receiver.
 * Uses AlarmManager.setAndAllowWhileIdle (no restricted SCHEDULE_EXACT_ALARM permission required)
 * and automatically refreshes the Home Screen Widget and schedules the following prayer.
 */
class PrayerReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prayerName = intent?.getStringExtra(EXTRA_PRAYER_NAME) ?: "الصلاة"
        val prayerTime = intent?.getStringExtra(EXTRA_PRAYER_TIME) ?: ""
        val cityName = intent?.getStringExtra(EXTRA_CITY_NAME) ?: ""

        val prefs = UserPreferencesRepository(context.applicationContext)
        if (prefs.settings.value.prayerNotifications) {
            val body = buildString {
                append("حان الآن موعد أذان صلاة $prayerName")
                if (prayerTime.isNotBlank()) append(" ($prayerTime)")
                if (cityName.isNotBlank()) append(" في $cityName")
                append(" — ﴿حَافِظُوا عَلَى الصَّلَوَاتِ﴾")
            }
            NotificationHelper.showReminderNotification(
                context = context.applicationContext,
                notificationId = 4100 + prayerName.hashCode().and(0xFF),
                title = "سَدْف • حان وقت صلاة $prayerName",
                message = body
            )
        }

        SadafPrayerWidgetProvider.updateAllWidgets(context.applicationContext)
        PrayerReminderScheduler.scheduleNext(context.applicationContext)
    }

    companion object {
        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_PRAYER_TIME = "extra_prayer_time"
        const val EXTRA_CITY_NAME = "extra_city_name"
    }
}

object PrayerReminderScheduler {
    private const val REQUEST_CODE_NEXT_PRAYER = 7701

    fun scheduleNext(context: Context) {
        try {
            val appCtx = context.applicationContext
            val prefs = UserPreferencesRepository(appCtx)
            val settings = prefs.settings.value
            val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

            if (!settings.prayerNotifications) {
                cancel(appCtx)
                return
            }

            val city = prefs.resolveActiveCity(settings)
            val schedule = PrayerTimeCalculator.calculateTimes(
                city = city,
                method = PrayerCalculationMethod.fromId(settings.calculationMethodId),
                asrMadhab = AsrMadhab.fromId(settings.asrMadhabId)
            )
            val prayers = listOf(schedule.fajr, schedule.dhuhr, schedule.asr, schedule.maghrib, schedule.isha)
            val now = Calendar.getInstance()
            val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)

            var nextPrayer = prayers.firstOrNull { (it.hour24 * 60 + it.minute) > nowMinutes }
            val triggerCal = Calendar.getInstance().apply {
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (nextPrayer != null) {
                triggerCal.set(Calendar.HOUR_OF_DAY, nextPrayer.hour24)
                triggerCal.set(Calendar.MINUTE, nextPrayer.minute)
            } else {
                // Schedule tomorrow's Fajr
                nextPrayer = schedule.fajr
                triggerCal.add(Calendar.DAY_OF_YEAR, 1)
                triggerCal.set(Calendar.HOUR_OF_DAY, nextPrayer.hour24)
                triggerCal.set(Calendar.MINUTE, nextPrayer.minute)
            }

            val intent = Intent(appCtx, PrayerReminderReceiver::class.java).apply {
                putExtra(PrayerReminderReceiver.EXTRA_PRAYER_NAME, nextPrayer.arabicName)
                putExtra(PrayerReminderReceiver.EXTRA_PRAYER_TIME, nextPrayer.timeFormatted)
                putExtra(PrayerReminderReceiver.EXTRA_CITY_NAME, city.nameArabic)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                appCtx,
                REQUEST_CODE_NEXT_PRAYER,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Standard battery-friendly Doze-aware alarm (no restricted SCHEDULE_EXACT_ALARM permission)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerCal.timeInMillis,
                pendingIntent
            )
        } catch (_: Exception) {
            // Safe no-op in non-device environments
        }
    }

    fun cancel(context: Context) {
        try {
            val appCtx = context.applicationContext
            val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(appCtx, PrayerReminderReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                appCtx,
                REQUEST_CODE_NEXT_PRAYER,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
        } catch (_: Exception) {
        }
    }
}
