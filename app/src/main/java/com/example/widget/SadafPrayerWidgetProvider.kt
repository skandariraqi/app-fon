package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.service.AsrMadhab
import com.example.service.PrayerCalculationMethod
import com.example.service.PrayerTimeCalculator
import com.example.service.UserPreferencesRepository
import java.util.Calendar

data class SadafWidgetSnapshot(
    val cityName: String,
    val nextPrayerName: String,
    val nextPrayerTime: String,
    val countdownText: String,
    val dailyAyah: String,
    val wirdSummary: String = ""
)

/**
 * Android Home Screen Widget for «سَدْف» displaying the active city,
 * next prayer time, live countdown, rotating daily Quranic Ayah/Dhikr,
 * and live Khatmah + Daily Wird progress summary.
 */
class SadafPrayerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        private val dailyAyat = listOf(
            "﴿أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ﴾ [الرعد: 28]",
            "﴿إِنَّ الصَّلَاةَ كَانَتْ عَلَى الْمُؤْمِنِينَ كِتَابًا مَّوْقُوتًا﴾ [النساء: 103]",
            "﴿فَاذْكُرُونِي أَذْكُرْكُمْ وَاشْكُرُوا لِي وَلَا تَكْفُرُونِ﴾ [البقرة: 152]",
            "﴿وَمَن يَتَّقِ اللَّهَ يَجْعَل لَّهُ مَخْرَجًا ۝ وَيَرْزُقْهُ مِنْ حَيْثُ لَا يَحْتَسِبُ﴾ [الطلاق: 2-3]",
            "﴿رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ﴾ [البقرة: 201]",
            "﴿وَقُل رَّبِّ زِدْنِي عِلْمًا﴾ [طه: 114]",
            "﴿إِنَّ مَعَ الْعُسْرِ يُسْرًا﴾ [الشرح: 6]",
            "﴿حَافِظُوا عَلَى الصَّلَوَاتِ وَالصَّلَاةِ الْوُسْطَىٰ وَقُومُوا لِلَّهِ قَانِتِينَ﴾ [البقرة: 238]",
            "﴿وَمَن يَتَوَكَّلْ عَلَى اللَّهِ فَهُوَ حَسْبُهُ﴾ [الطلاق: 3]",
            "﴿لَئِن شَكَرْتُمْ لَأَزِيدَنَّكُمْ﴾ [إبراهيم: 7]"
        )

        fun dailyAyahForDayOfYear(dayOfYear: Int): String {
            val idx = ((dayOfYear - 1).coerceAtLeast(0)) % dailyAyat.size
            return dailyAyat[idx]
        }

        fun resolveSnapshot(context: Context): SadafWidgetSnapshot {
            val prefs = UserPreferencesRepository(context.applicationContext)
            val settings = prefs.settings.value
            val city = prefs.resolveActiveCity(settings)
            val schedule = PrayerTimeCalculator.calculateTimes(
                city = city,
                method = PrayerCalculationMethod.fromId(settings.calculationMethodId),
                asrMadhab = AsrMadhab.fromId(settings.asrMadhabId),
                adjustments = settings.prayerTimeAdjustments()
            )
            val nextPrayer = listOf(
                schedule.fajr,
                schedule.dhuhr,
                schedule.asr,
                schedule.maghrib,
                schedule.isha
            ).firstOrNull { it.isNext } ?: schedule.fajr

            val readPages = maxOf(settings.khatmahPagesRead, settings.mushafReadPages.size).coerceIn(0, 604)
            val khatmahPct = ((readPages.toFloat() / 604f) * 100f).toInt().coerceIn(0, 100)
            val wirdDone = settings.dailyWirdChecked.size.coerceAtMost(6)
            val wirdLine = "الختمة $khatmahPct% • ورد اليوم $wirdDone/6 • تسبيح اليوم ${settings.tasbihDailyCount}"

            val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
            val hijriToday = try {
                val h = com.example.service.HijriSeasonsCalendar.convertGregorianToHijri(
                    java.time.LocalDate.now(),
                    settings.hijriDayOffset
                )
                "${h.day} ${h.monthNameArabic} ${h.year} هـ"
            } catch (_: Exception) {
                ""
            }
            val cityHeader = if (hijriToday.isNotBlank()) "${city.nameArabic} • $hijriToday" else city.nameArabic
            return SadafWidgetSnapshot(
                cityName = cityHeader,
                nextPrayerName = schedule.nextPrayerName,
                nextPrayerTime = nextPrayer.timeFormatted,
                countdownText = "المتبقي ${schedule.timeRemainingFormatted}",
                dailyAyah = dailyAyahForDayOfYear(dayOfYear),
                wirdSummary = wirdLine
            )
        }

        fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val snapshot = resolveSnapshot(context)
            val views = RemoteViews(context.packageName, R.layout.widget_sadaf_prayer)
            views.setTextViewText(R.id.widget_city_name, snapshot.cityName)
            views.setTextViewText(R.id.widget_next_prayer_label, "الصلاة القادمة: ${snapshot.nextPrayerName}")
            views.setTextViewText(R.id.widget_next_prayer_time, snapshot.nextPrayerTime)
            views.setTextViewText(R.id.widget_countdown, snapshot.countdownText)
            views.setTextViewText(R.id.widget_daily_ayah, snapshot.dailyAyah)
            views.setTextViewText(R.id.widget_wird_summary, snapshot.wirdSummary)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        fun updateAllWidgets(context: Context) {
            try {
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val componentName = ComponentName(context, SadafPrayerWidgetProvider::class.java)
                val widgetIds = appWidgetManager.getAppWidgetIds(componentName)
                if (widgetIds.isNotEmpty()) {
                    for (id in widgetIds) {
                        updateSingleWidget(context, appWidgetManager, id)
                    }
                }
            } catch (_: Exception) {
                // Ignore safely if AppWidget service is unavailable in unit tests
            }
        }
    }
}
