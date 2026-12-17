package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.widget.SadafPrayerWidgetProvider
import java.util.Calendar
import java.util.Date

/**
 * BroadcastReceiver that delivers:
 *  - Exact prayer-time alerts (launching AthanPlaybackService foreground service when full Athan is enabled)
 *  - Pre-prayer preparation reminders
 *  - Morning & Evening Adhkar daily reminders
 *  - Friday Surah Al-Kahf weekly reminder
 *  - Daily Khatmah reminder
 *  - Guaranteed Khushu (Silent Mode) ringer restoration even if the app process was killed
 *  - Automatic rescheduling & widget refresh on BOOT, app update (MY_PACKAGE_REPLACED), and timezone/time change
 */
/**
 * Exported BroadcastReceiver restricted STRICTLY to protected system broadcasts
 * (BOOT_COMPLETED, MY_PACKAGE_REPLACED, TIMEZONE_CHANGED, TIME_CHANGED).
 * All internal scheduled prayer/reminder alarms are delivered exclusively to the
 * non-exported [PrayerAlarmReceiver] to prevent external intent spoofing.
 */
class PrayerReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return

        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED -> {
                PrayerReminderScheduler.scheduleAllReminders(context)
                KhushuSilentController.getInstance().restoreIfExpiredOnStartup(context)
                SadafPrayerWidgetProvider.updateAllWidgets(context)
            }
        }
    }

    companion object {
        fun normalizeAlertMode(raw: String?): String {
            return when (raw?.trim()?.lowercase()) {
                "athan" -> "athan"
                "silent" -> "silent"
                "chime", "notification" -> "chime"
                else -> "chime"
            }
        }

        fun isPrayerEnabled(prayerName: String, settings: UserSettings): Boolean {
            return when (prayerName.trim().lowercase()) {
                "fajr", "الفجر" -> settings.athanFajr
                "dhuhr", "الظهر" -> settings.athanDhuhr
                "asr", "العصر" -> settings.athanAsr
                "maghrib", "المغرب" -> settings.athanMaghrib
                "isha", "العشاء" -> settings.athanIsha
                else -> true
            }
        }

        const val ACTION_PRAYER_REMINDER = "com.example.ACTION_PRAYER_REMINDER"
        const val ACTION_PRE_PRAYER_REMINDER = "com.example.ACTION_PRE_PRAYER_REMINDER"
        const val ACTION_MORNING_ADHKAR_REMINDER = "com.example.ACTION_MORNING_ADHKAR_REMINDER"
        const val ACTION_EVENING_ADHKAR_REMINDER = "com.example.ACTION_EVENING_ADHKAR_REMINDER"
        const val ACTION_FRIDAY_KAHF_REMINDER = "com.example.ACTION_FRIDAY_KAHF_REMINDER"
        const val ACTION_KHATMAH_REMINDER = "com.example.ACTION_KHATMAH_REMINDER"
        const val ACTION_FASTING_SUNNAH_REMINDER = "com.example.ACTION_FASTING_SUNNAH_REMINDER"
        const val ACTION_KHUSHU_RESTORE = "com.example.ACTION_KHUSHU_RESTORE"

        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_PRAYER_TIME = "extra_prayer_time"
        const val EXTRA_CITY_NAME = "extra_city_name"
        const val EXTRA_IS_PRE_PRAYER = "extra_is_pre_prayer"
        const val EXTRA_LEAD_MINUTES = "extra_lead_minutes"
        const val EXTRA_ALERT_MODE = "extra_alert_mode"
        const val EXTRA_MUADHIN_ID = "extra_muadhin_id"

        const val NOTIF_ID_PRAYER_TIME = 1001
        const val NOTIF_ID_PRE_PRAYER = 1002
        const val NOTIF_ID_MORNING_ADHKAR = 1003
        const val NOTIF_ID_EVENING_ADHKAR = 1004
        const val NOTIF_ID_FRIDAY_KAHF = 1005
        const val NOTIF_ID_KHATMAH = 1006
        const val NOTIF_ID_FASTING_SUNNAH = 1007
    }
}

/**
 * Non-exported BroadcastReceiver (`android:exported="false"`) that securely handles
 * internal AlarmManager schedules for prayer Athan, pre-prayer alerts, daily Adhkar,
 * Friday Kahf, Khatmah, Sunnah fasting reminders, and Khushu silent-mode restoration.
 */
class PrayerAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return

        when (action) {
            PrayerReminderReceiver.ACTION_KHUSHU_RESTORE -> {
                KhushuSilentController.getInstance().handleScheduledRestoreBroadcast(context)
                return
            }

            PrayerReminderReceiver.ACTION_MORNING_ADHKAR_REMINDER -> {
                NotificationHelper.showReminderNotification(
                    context = context,
                    notificationId = PrayerReminderReceiver.NOTIF_ID_MORNING_ADHKAR,
                    title = "☀️ حان وقت أذكار الصباح",
                    message = "ابدأ يومك بحفظ الله وسكينته؛ افتح حصن المسلم في تطبيق سَدْف."
                )
                PrayerReminderScheduler.scheduleDailySpiritualReminders(context)
                return
            }

            PrayerReminderReceiver.ACTION_EVENING_ADHKAR_REMINDER -> {
                NotificationHelper.showReminderNotification(
                    context = context,
                    notificationId = PrayerReminderReceiver.NOTIF_ID_EVENING_ADHKAR,
                    title = "🌙 حان وقت أذكار المساء",
                    message = "حرزٌ وعافية وبركة في ليلك؛ خصّص دقائق لأذكار المساء في سَدْف."
                )
                PrayerReminderScheduler.scheduleDailySpiritualReminders(context)
                return
            }

            PrayerReminderReceiver.ACTION_FRIDAY_KAHF_REMINDER -> {
                NotificationHelper.showReminderNotification(
                    context = context,
                    notificationId = PrayerReminderReceiver.NOTIF_ID_FRIDAY_KAHF,
                    title = "🕌 جمعة مباركة — سورة الكهف",
                    message = "«من قرأ سورة الكهف في يوم الجمعة أضاء له من النور ما بين الجمعتين» وأكثر من الصلاة على النبي ﷺ."
                )
                PrayerReminderScheduler.scheduleDailySpiritualReminders(context)
                return
            }

            PrayerReminderReceiver.ACTION_KHATMAH_REMINDER -> {
                NotificationHelper.showReminderNotification(
                    context = context,
                    notificationId = PrayerReminderReceiver.NOTIF_ID_KHATMAH,
                    title = "📖 تذكير ورد الختمة اليومي",
                    message = "لا تدع يومك يمضي دون نصيبك من كتاب الله؛ افتح مخطط الختمة في سَدْف."
                )
                PrayerReminderScheduler.scheduleDailySpiritualReminders(context)
                return
            }

            PrayerReminderReceiver.ACTION_FASTING_SUNNAH_REMINDER -> {
                val userPrefs = UserPreferencesRepository(context.applicationContext)
                val settings = userPrefs.settings.value
                if (settings.fastingSunnahReminder) {
                    val tomorrow = java.time.LocalDate.now().plusDays(1)
                    val tomorrowHijri = HijriSeasonsCalendar.convertGregorianToHijri(
                        gregorian = tomorrow,
                        offsetDays = settings.hijriDayOffset
                    )
                    val isEidOrTashreeq = (tomorrowHijri.month == 10 && tomorrowHijri.day == 1) ||
                        (tomorrowHijri.month == 12 && tomorrowHijri.day in 10..13)
                    val fastingTitleAndBody: Pair<String, String>? = when {
                        isEidOrTashreeq -> null
                        tomorrowHijri.month == 12 && tomorrowHijri.day == 9 ->
                            "🌙 غداً يوم عرفة المبارك (${tomorrowHijri.formatted})" to
                                "صيام يوم عرفة يكفّر السنة الماضية والباقية لغير الحاج؛ انوِ الصيام وتهيأ للسحور."
                        tomorrowHijri.month == 1 && tomorrowHijri.day == 10 ->
                            "🌙 غداً يوم عاشوراء (${tomorrowHijri.formatted})" to
                                "صيام يوم عاشوراء يكفّر السنة الماضية؛ انوِ صيام غدٍ واغتنم الأجر."
                        tomorrowHijri.month == 1 && tomorrowHijri.day == 9 ->
                            "🌙 غداً يوم تاسوعاء (${tomorrowHijri.formatted})" to
                                "يُستحب صيام التاسع من محرم مع العاشر اتباعاً لسنة النبي ﷺ."
                        tomorrowHijri.day in 13..15 ->
                            "🌕 غداً من الأيام البيض (${tomorrowHijri.formatted})" to
                                "تذكير بصيام اليوم ${tomorrowHijri.day} من ${tomorrowHijri.monthNameArabic} — صيام 3 أيام من كل شهر كصيام الدهر."
                        tomorrow.dayOfWeek == java.time.DayOfWeek.MONDAY ->
                            "🌙 غداً صيام يوم الإثنين (${tomorrowHijri.formatted})" to
                                "«تُعرض الأعمال يوم الإثنين والخميس فأحب أن يُعرض عملي وأنا صائم»."
                        tomorrow.dayOfWeek == java.time.DayOfWeek.THURSDAY ->
                            "🌙 غداً صيام يوم الخميس (${tomorrowHijri.formatted})" to
                                "تذكير بسنة صيام الخميس؛ جدّد النية واغتنم أجر الصيام."
                        else -> null
                    }
                    if (fastingTitleAndBody != null) {
                        NotificationHelper.showReminderNotification(
                            context = context,
                            notificationId = PrayerReminderReceiver.NOTIF_ID_FASTING_SUNNAH,
                            title = fastingTitleAndBody.first,
                            message = fastingTitleAndBody.second
                        )
                    }
                }
                PrayerReminderScheduler.scheduleDailySpiritualReminders(context)
                return
            }
        }

        if (action != PrayerReminderReceiver.ACTION_PRAYER_REMINDER &&
            action != PrayerReminderReceiver.ACTION_PRE_PRAYER_REMINDER
        ) {
            return
        }

        val activeSettings = UserPreferencesRepository(context.applicationContext).settings.value
        if (!activeSettings.prayerNotifications) {
            return
        }

        val prayerName = (intent.getStringExtra(PrayerReminderReceiver.EXTRA_PRAYER_NAME) ?: "الصلاة")
            .trim().take(40).ifBlank { "الصلاة" }
        val prayerTime = (intent.getStringExtra(PrayerReminderReceiver.EXTRA_PRAYER_TIME) ?: "").trim().take(20)
        val cityName = (intent.getStringExtra(PrayerReminderReceiver.EXTRA_CITY_NAME) ?: "").trim().take(60)
        val isPrePrayer = intent.getBooleanExtra(PrayerReminderReceiver.EXTRA_IS_PRE_PRAYER, false)
        val leadMinutes = intent.getIntExtra(PrayerReminderReceiver.EXTRA_LEAD_MINUTES, 10).coerceIn(1, 60)

        // Verify the specific prayer is still enabled in user settings
        if (!PrayerReminderReceiver.isPrayerEnabled(prayerName, activeSettings)) {
            PrayerReminderScheduler.scheduleNextPrayerReminder(context)
            return
        }

        val rawAlertMode = intent.getStringExtra(PrayerReminderReceiver.EXTRA_ALERT_MODE)?.trim()
            ?: activeSettings.prayerAlertMode
        val alertMode = PrayerReminderReceiver.normalizeAlertMode(rawAlertMode)
        val muadhinId = (intent.getStringExtra(PrayerReminderReceiver.EXTRA_MUADHIN_ID)
            ?: activeSettings.selectedMuadhinId).trim().take(32)
        val silencedByPhoneMode = AthanPlayerController.shouldSilenceAthanForRingerMode(
            context = context,
            respectSilentMode = activeSettings.respectSilentModeForAthan
        )

        if (!isPrePrayer && alertMode == "athan" && !silencedByPhoneMode) {
            // Launch reliable Foreground Service with Full-Screen lockscreen alert & Stop-Athan controls
            AthanPlaybackService.startAthan(
                context = context,
                prayerName = prayerName,
                prayerTime = prayerTime,
                cityName = cityName,
                muadhinId = muadhinId
            )
        } else {
            val title = if (isPrePrayer) {
                "اقترب وقت صلاة $prayerName (بعد $leadMinutes د)"
            } else {
                "حان الآن موعد أذان $prayerName"
            }

            val message = when {
                isPrePrayer ->
                    "الموعد الساعة $prayerTime في $cityName — تهيأ للوضوء والاستعداد للصلاة."
                alertMode == "athan" && silencedByPhoneMode ->
                    "موعد صلاة $prayerName الساعة $prayerTime في $cityName (تم كتم صوت الأذان احتراماً للوضع الصامت للهاتف)."
                cityName.isNotBlank() ->
                    "موعد صلاة $prayerName الساعة $prayerTime حسب توقيت $cityName. حافظ على صلاتك في وقتها."
                else ->
                    "موعد صلاة $prayerName الساعة $prayerTime. حيّ على الصلاة."
            }

            val isSilentDelivery = alertMode == "silent" || silencedByPhoneMode
            val notificationId = if (isPrePrayer) {
                PrayerReminderReceiver.NOTIF_ID_PRE_PRAYER
            } else {
                PrayerReminderReceiver.NOTIF_ID_PRAYER_TIME
            }
            NotificationHelper.showPrayerNotification(
                context = context,
                notificationId = notificationId,
                title = title,
                message = message,
                silent = isSilentDelivery,
                highPriority = !isSilentDelivery
            )
        }

        // Refresh Home Screen widget immediately when prayer arrives & schedule next prayer
        SadafPrayerWidgetProvider.updateAllWidgets(context)
        PrayerReminderScheduler.scheduleNextPrayerReminder(context)
    }
}

object PrayerReminderScheduler {
    private const val REQUEST_CODE_NEXT_PRAYER = 4010
    private const val REQUEST_CODE_PRE_PRAYER = 4011
    private const val REQUEST_CODE_MORNING_ADHKAR = 4020
    private const val REQUEST_CODE_EVENING_ADHKAR = 4021
    private const val REQUEST_CODE_FRIDAY_KAHF = 4022
    private const val REQUEST_CODE_KHATMAH = 4023
    private const val REQUEST_CODE_FASTING_SUNNAH = 4024
    private const val REQUEST_CODE_ALARM_SHOW_INTENT = 4099

    fun scheduleNext(context: Context) = scheduleAllReminders(context)

    /**
     * Schedules both prayer-time alarms and daily/weekly spiritual reminders (Adhkar, Kahf, Khatmah).
     */
    fun scheduleAllReminders(context: Context) {
        scheduleNextPrayerReminder(context)
        scheduleDailySpiritualReminders(context)
    }

    fun scheduleNextPrayerReminder(context: Context) {
        val userPrefs = UserPreferencesRepository(context.applicationContext)
        val settings = userPrefs.settings.value
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        if (!settings.prayerNotifications) {
            cancelScheduledPrayerReminders(context, alarmManager)
            return
        }

        val city = userPrefs.resolveActiveCity(settings)
        val cityTz = PrayerTimeCalculator.resolveTimeZone(city)
        val method = PrayerCalculationMethod.fromId(settings.calculationMethodId)
        val madhab = AsrMadhab.fromId(settings.asrMadhabId)
        val adjustments = settings.prayerTimeAdjustments()
        val todaySchedule = PrayerTimeCalculator.calculateTimes(
            city = city,
            date = Date(),
            method = method,
            asrMadhab = madhab,
            adjustments = adjustments
        )

        fun enabledListFor(schedule: PrayerSchedule): List<PrayerTime> = listOfNotNull(
            schedule.fajr.takeIf { settings.athanFajr },
            schedule.dhuhr.takeIf { settings.athanDhuhr },
            schedule.asr.takeIf { settings.athanAsr },
            schedule.maghrib.takeIf { settings.athanMaghrib },
            schedule.isha.takeIf { settings.athanIsha }
        )

        val todayEnabled = enabledListFor(todaySchedule)
        if (todayEnabled.isEmpty()) {
            cancelScheduledPrayerReminders(context, alarmManager)
            return
        }

        val now = Calendar.getInstance(cityTz)
        var targetCal: Calendar? = null
        var targetPrayer: PrayerTime? = null

        for (p in todayEnabled) {
            val candidate = Calendar.getInstance(cityTz).apply {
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

        // If all today's enabled prayers have passed, calculate TOMORROW's actual astronomical times!
        if (targetCal == null || targetPrayer == null) {
            val tomorrowDateCal = Calendar.getInstance(cityTz).apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val tomorrowSchedule = PrayerTimeCalculator.calculateTimes(
                city = city,
                date = tomorrowDateCal.time,
                method = method,
                asrMadhab = madhab,
                adjustments = adjustments
            )
            val tomorrowFirst = enabledListFor(tomorrowSchedule).firstOrNull() ?: todayEnabled.first()
            targetPrayer = tomorrowFirst
            targetCal = Calendar.getInstance(cityTz).apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, tomorrowFirst.hour24)
                set(Calendar.MINUTE, tomorrowFirst.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }

        // 1. Schedule exact prayer-time alarm to non-exported PrayerAlarmReceiver
        val mainIntent = Intent(context, PrayerAlarmReceiver::class.java).apply {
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
        scheduleExactPrayerAlarmClock(context, alarmManager, targetCal.timeInMillis, mainPi)

        // 2. Schedule pre-prayer preparation reminder if enabled and still ahead of now
        val preIntent = Intent(context, PrayerAlarmReceiver::class.java).apply {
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
            scheduleExactPrayerAlarmClock(context, alarmManager, preTriggerAt, prePi)
        } else {
            alarmManager.cancel(prePi)
        }
    }

    /**
     * Schedules real AlarmManager notifications for Morning Adhkar, Evening Adhkar,
     * Friday Surah Al-Kahf, and daily Khatmah reminders based on the user's Settings toggles.
     */
    fun scheduleDailySpiritualReminders(context: Context) {
        val userPrefs = UserPreferencesRepository(context.applicationContext)
        val settings = userPrefs.settings.value
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        // 1. Morning Adhkar
        val morningPi = buildSimpleBroadcastPi(
            context,
            REQUEST_CODE_MORNING_ADHKAR,
            PrayerReminderReceiver.ACTION_MORNING_ADHKAR_REMINDER
        )
        if (settings.morningAdhkarReminder) {
            val (h, m) = parseHourMinute(settings.morningReminderTime, defaultHour = 6, defaultMinute = 30)
            scheduleCompatAlarm(alarmManager, nextDailyTriggerMillis(h, m), morningPi)
        } else {
            alarmManager.cancel(morningPi)
        }

        // 2. Evening Adhkar
        val eveningPi = buildSimpleBroadcastPi(
            context,
            REQUEST_CODE_EVENING_ADHKAR,
            PrayerReminderReceiver.ACTION_EVENING_ADHKAR_REMINDER
        )
        if (settings.eveningAdhkarReminder) {
            val (h, m) = parseHourMinute(settings.eveningReminderTime, defaultHour = 17, defaultMinute = 30)
            scheduleCompatAlarm(alarmManager, nextDailyTriggerMillis(h, m), eveningPi)
        } else {
            alarmManager.cancel(eveningPi)
        }

        // 3. Friday Surah Al-Kahf (Every Friday at 09:30 AM)
        val kahfPi = buildSimpleBroadcastPi(
            context,
            REQUEST_CODE_FRIDAY_KAHF,
            PrayerReminderReceiver.ACTION_FRIDAY_KAHF_REMINDER
        )
        if (settings.fridayKahfReminder) {
            scheduleCompatAlarm(alarmManager, nextFridayTriggerMillis(hour = 9, minute = 30), kahfPi)
        } else {
            alarmManager.cancel(kahfPi)
        }

        // 4. Daily Khatmah Reminder (Every day at 20:30)
        val khatmahPi = buildSimpleBroadcastPi(
            context,
            REQUEST_CODE_KHATMAH,
            PrayerReminderReceiver.ACTION_KHATMAH_REMINDER
        )
        if (settings.khatmahReminder) {
            scheduleCompatAlarm(alarmManager, nextDailyTriggerMillis(hour = 20, minute = 30), khatmahPi)
        } else {
            alarmManager.cancel(khatmahPi)
        }

        // 5. Smart Sunnah Fasting Eve Check (Every evening at 20:15 -> alerts only if tomorrow is White Day, Mon/Thu, Arafah, Ashura)
        val fastingPi = buildSimpleBroadcastPi(
            context,
            REQUEST_CODE_FASTING_SUNNAH,
            PrayerReminderReceiver.ACTION_FASTING_SUNNAH_REMINDER
        )
        if (settings.fastingSunnahReminder) {
            scheduleCompatAlarm(alarmManager, nextDailyTriggerMillis(hour = 20, minute = 15), fastingPi)
        } else {
            alarmManager.cancel(fastingPi)
        }
    }

    internal fun parseHourMinute(timeStr: String, defaultHour: Int, defaultMinute: Int): Pair<Int, Int> {
        val parts = timeStr.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.takeIf { it in 0..23 } ?: defaultHour
        val m = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..59 } ?: defaultMinute
        return h to m
    }

    internal fun nextDailyTriggerMillis(hour: Int, minute: Int, now: Calendar = Calendar.getInstance()): Long {
        val target = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (!target.after(now)) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return target.timeInMillis
    }

    internal fun nextFridayTriggerMillis(hour: Int, minute: Int, now: Calendar = Calendar.getInstance()): Long {
        val target = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val currentDow = target.get(Calendar.DAY_OF_WEEK)
        var daysUntilFriday = (Calendar.FRIDAY - currentDow + 7) % 7
        if (daysUntilFriday == 0 && !target.after(now)) {
            daysUntilFriday = 7
        }
        target.add(Calendar.DAY_OF_YEAR, daysUntilFriday)
        return target.timeInMillis
    }

    private fun buildSimpleBroadcastPi(context: Context, requestCode: Int, actionName: String): PendingIntent {
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = actionName
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Uses AlarmManager.setAlarmClock when exact alarm permission is granted (Doze-proof),
     * falling back cleanly to setAndAllowWhileIdle when restricted by the user/OS.
     */
    private fun scheduleExactPrayerAlarmClock(
        context: Context,
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        val canUseExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (!canUseExact) {
            scheduleCompatAlarm(alarmManager, triggerAtMillis, pendingIntent)
            return
        }
        try {
            val showIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val showPi = PendingIntent.getActivity(
                context,
                REQUEST_CODE_ALARM_SHOW_INTENT,
                showIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showPi)
            alarmManager.setAlarmClock(info, pendingIntent)
        } catch (_: SecurityException) {
            scheduleCompatAlarm(alarmManager, triggerAtMillis, pendingIntent)
        } catch (_: Exception) {
            scheduleCompatAlarm(alarmManager, triggerAtMillis, pendingIntent)
        }
    }

    private fun scheduleCompatAlarm(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        try {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } catch (_: Exception) {
            // ignore safely
        }
    }

    private fun cancelScheduledPrayerReminders(context: Context, alarmManager: AlarmManager) {
        val mainPi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_NEXT_PRAYER,
            Intent(context, PrayerAlarmReceiver::class.java).apply {
                action = PrayerReminderReceiver.ACTION_PRAYER_REMINDER
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val prePi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_PRE_PRAYER,
            Intent(context, PrayerAlarmReceiver::class.java).apply {
                action = PrayerReminderReceiver.ACTION_PRE_PRAYER_REMINDER
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(mainPi)
        alarmManager.cancel(prePi)
    }
}
