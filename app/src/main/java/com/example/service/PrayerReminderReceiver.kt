package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/**
 * BroadcastReceiver that delivers both pre-prayer preparation reminders and prayer-time
 * alerts (respecting per-prayer switches, alert mode, and selected muadhin), then
 * automatically schedules the following enabled prayer.
 */
class PrayerReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED) {
            PrayerReminderScheduler.scheduleNextPrayerReminder(context)
            return
        }
        if (action != ACTION_PRAYER_REMINDER && action != ACTION_PRE_PRAYER_REMINDER) {
            return
        }

        val prayerName = intent.getStringExtra(EXTRA_PRAYER_NAME) ?: "الصلاة"
        val prayerTime = intent.getStringExtra(EXTRA_PRAYER_TIME) ?: ""
        val cityName = intent.getStringExtra(EXTRA_CITY_NAME) ?: ""
        val isPrePrayer = intent.getBooleanExtra(EXTRA_IS_PRE_PRAYER, false)
        val leadMinutes = intent.getIntExtra(EXTRA_LEAD_MINUTES, 10)
        val alertMode = intent.getStringExtra(EXTRA_ALERT_MODE) ?: "athan"
        val muadhinId = intent.getStringExtra(EXTRA_MUADHIN_ID) ?: "makkah"

        val title = if (isPrePrayer) {
            "اقترب وقت صلاة $prayerName (بعد $leadMinutes د)"
        } else {
            "حان الآن موعد أذان $prayerName"
        }

        val message = if (isPrePrayer) {
            "الموعد الساعة $prayerTime في $cityName — تهيأ للوضوء والاستعداد للصلاة."
        } else {
            if (cityName.isNotBlank()) {
                "موعد صلاة $prayerName الساعة $prayerTime حسب توقيت $cityName. حافظ على صلاتك في وقتها."
            } else {
                "موعد صلاة $prayerName الساعة $prayerTime. حيّ على الصلاة."
            }
        }

        val notificationId = if (isPrePrayer) NOTIF_ID_PRE_PRAYER else NOTIF_ID_PRAYER_TIME
        NotificationHelper.showPrayerNotification(
            context = context,
            notificationId = notificationId,
            title = title,
            message = message,
            silent = alertMode == "silent",
            highPriority = alertMode != "silent"
        )

        // Play configured Muadhin voice when prayer arrives and user chose full Athan mode
        if (!isPrePrayer && alertMode == "athan") {
            val muadhin = AthanData.muadhins.find { it.id == muadhinId }
                ?: AthanData.muadhins.first()
            runCatching {
                AthanPlayerController.getInstance().playAthan(muadhin)
            }
        }

        // Automatically schedule the next upcoming enabled prayer
        PrayerReminderScheduler.scheduleNextPrayerReminder(context)
    }

    companion object {
        const val ACTION_PRAYER_REMINDER = "com.example.ACTION_PRAYER_REMINDER"
        const val ACTION_PRE_PRAYER_REMINDER = "com.example.ACTION_PRE_PRAYER_REMINDER"
        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_PRAYER_TIME = "extra_prayer_time"
        const val EXTRA_CITY_NAME = "extra_city_name"
        const val EXTRA_IS_PRE_PRAYER = "extra_is_pre_prayer"
        const val EXTRA_LEAD_MINUTES = "extra_lead_minutes"
        const val EXTRA_ALERT_MODE = "extra_alert_mode"
        const val EXTRA_MUADHIN_ID = "extra_muadhin_id"
        const val NOTIF_ID_PRAYER_TIME = 1001
        const val NOTIF_ID_PRE_PRAYER = 1002
    }
}

object PrayerReminderScheduler {
    private const val REQUEST_CODE_NEXT_PRAYER = 4010
    private const val REQUEST_CODE_PRE_PRAYER = 4011

    fun scheduleNext(context: Context) = scheduleNextPrayerReminder(context)

    fun scheduleNextPrayerReminder(context: Context) {
        val userPrefs = UserPreferencesRepository(context)
        val settings = userPrefs.settings.value
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        if (!settings.prayerNotifications) {
            cancelScheduledReminders(context, alarmManager)
            return
        }

        val city = userPrefs.resolveActiveCity(settings)
        val method = PrayerCalculationMethod.fromId(settings.calculationMethodId)
        val madhab = AsrMadhab.fromId(settings.asrMadhabId)
        val schedule = PrayerTimeCalculator.calculateTimes(city, method = method, asrMadhab = madhab)

        val enabledPrayers = listOfNotNull(
            schedule.fajr.takeIf { settings.athanFajr },
            schedule.dhuhr.takeIf { settings.athanDhuhr },
            schedule.asr.takeIf { settings.athanAsr },
            schedule.maghrib.takeIf { settings.athanMaghrib },
            schedule.isha.takeIf { settings.athanIsha }
        )

        if (enabledPrayers.isEmpty()) {
            cancelScheduledReminders(context, alarmManager)
            return
        }

        val now = Calendar.getInstance()
        var targetCal: Calendar? = null
        var targetPrayer: PrayerTime? = null

        for (p in enabledPrayers) {
            val candidate = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, p.hour24)
                set(Calendar.MINUTE, p.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (candidate.after(now)) {
                targetCal = candidate
                targetPrayer = p
                break
            }
        }

        // If all today's enabled prayers have passed, schedule the first enabled prayer for tomorrow
        if (targetCal == null || targetPrayer == null) {
            val tomorrowFirst = enabledPrayers.first()
            targetPrayer = tomorrowFirst
            targetCal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, tomorrowFirst.hour24)
                set(Calendar.MINUTE, tomorrowFirst.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }

        // 1. Schedule exact prayer-time alarm (Play-Policy compliant setAndAllowWhileIdle)
        val mainIntent = Intent(context, PrayerReminderReceiver::class.java).apply {
            action = PrayerReminderReceiver.ACTION_PRAYER_REMINDER
            putExtra(PrayerReminderReceiver.EXTRA_PRAYER_NAME, targetPrayer.arabicName)
            putExtra(PrayerReminderReceiver.EXTRA_PRAYER_TIME, targetPrayer.timeFormatted)
            putExtra(PrayerReminderReceiver.EXTRA_CITY_NAME, city.nameArabic)
            putExtra(PrayerReminderReceiver.EXTRA_IS_PRE_PRAYER, false)
            putExtra(PrayerReminderReceiver.EXTRA_ALERT_MODE, settings.prayerAlertMode)
            putExtra(PrayerReminderReceiver.EXTRA_MUADHIN_ID, settings.selectedMuadhinId)
        }
        val mainPi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_NEXT_PRAYER,
            mainIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleCompatAlarm(alarmManager, targetCal.timeInMillis, mainPi)

        // 2. Schedule pre-prayer preparation reminder if enabled and still ahead of now
        val preIntent = Intent(context, PrayerReminderReceiver::class.java).apply {
            action = PrayerReminderReceiver.ACTION_PRE_PRAYER_REMINDER
            putExtra(PrayerReminderReceiver.EXTRA_PRAYER_NAME, targetPrayer.arabicName)
            putExtra(PrayerReminderReceiver.EXTRA_PRAYER_TIME, targetPrayer.timeFormatted)
            putExtra(PrayerReminderReceiver.EXTRA_CITY_NAME, city.nameArabic)
            putExtra(PrayerReminderReceiver.EXTRA_IS_PRE_PRAYER, true)
            putExtra(PrayerReminderReceiver.EXTRA_LEAD_MINUTES, settings.prePrayerLeadMinutes)
            putExtra(PrayerReminderReceiver.EXTRA_ALERT_MODE, settings.prayerAlertMode)
            putExtra(PrayerReminderReceiver.EXTRA_MUADHIN_ID, settings.selectedMuadhinId)
        }
        val prePi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_PRE_PRAYER,
            preIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val leadMillis = settings.prePrayerLeadMinutes.coerceIn(5, 30) * 60_000L
        val preTriggerAt = targetCal.timeInMillis - leadMillis
        if (settings.prePrayerReminder && preTriggerAt > System.currentTimeMillis() + 10_000L) {
            scheduleCompatAlarm(alarmManager, preTriggerAt, prePi)
        } else {
            alarmManager.cancel(prePi)
        }
    }

    private fun scheduleCompatAlarm(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    private fun cancelScheduledReminders(context: Context, alarmManager: AlarmManager) {
        val mainPi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_NEXT_PRAYER,
            Intent(context, PrayerReminderReceiver::class.java).apply {
                action = PrayerReminderReceiver.ACTION_PRAYER_REMINDER
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val prePi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_PRE_PRAYER,
            Intent(context, PrayerReminderReceiver::class.java).apply {
                action = PrayerReminderReceiver.ACTION_PRE_PRAYER_REMINDER
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(mainPi)
        alarmManager.cancel(prePi)
    }
}
