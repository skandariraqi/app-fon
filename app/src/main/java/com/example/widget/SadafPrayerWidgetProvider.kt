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
    val dailyAyah: String
)

/**
 * Android Home Screen Widget for «سَدْف» displaying the active city,
 * next prayer time, live countdown, and rotating daily Quranic Ayah/Dhikr.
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
            "﴿حَافِظُوا عَلَى الصَّلَوَاتِ وَالصَّلَاةِ الْوُسْطَىٰ وَقُومُوا لِلَّهِ قَانِتِينَ﴾ [البقرة: 238]"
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
                asrMadhab = AsrMadhab.fromId(settings.asrMadhabId)
            )
            val nextPrayer = listOf(
                schedule.fajr,
                schedule.dhuhr,
                schedule.asr,
                schedule.maghrib,
                schedule.isha
            ).firstOrNull { it.isNext } ?: schedule.fajr

            val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
            return SadafWidgetSnapshot(
                cityName = city.nameArabic,
                nextPrayerName = schedule.nextPrayerName,
                nextPrayerTime = nextPrayer.timeFormatted,
                countdownText = "المتبقي ${schedule.timeRemainingFormatted}",
                dailyAyah = dailyAyahForDayOfYear(dayOfYear)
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
