package com.example.service

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity

/**
 * Foreground MediaPlayback Service that reliably plays the Athan even when the screen is
 * locked or the device was in Doze mode, displaying a live notification with a direct
 * «إيقاف الأذان» (Stop Athan) action button.
 */
class AthanPlaybackService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START_ATHAN

        if (action == ACTION_STOP_ATHAN) {
            AthanPlayerController.getInstance().stopAthan()
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        val prayerName = intent?.getStringExtra(EXTRA_PRAYER_NAME)?.ifBlank { "الصلاة" } ?: "الصلاة"
        val prayerTime = intent?.getStringExtra(EXTRA_PRAYER_TIME).orEmpty()
        val cityName = intent?.getStringExtra(EXTRA_CITY_NAME).orEmpty()
        val muadhinId = intent?.getStringExtra(EXTRA_MUADHIN_ID) ?: "makkah"
        val muadhin = AthanData.getMuadhin(muadhinId)

        NotificationHelper.createNotificationChannel(this)
        val notification = buildAthanNotification(
            prayerName = prayerName,
            prayerTime = prayerTime,
            cityName = cityName,
            muadhinName = muadhin.name
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID_ATHAN_FOREGROUND,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID_ATHAN_FOREGROUND, notification)
            }
        } catch (_: Exception) {
            // Fall back safely if foreground start is restricted on some OEM states
        }

        val controller = AthanPlayerController.getInstance()
        controller.attachContext(applicationContext)
        controller.playAthan(
            muadhin = muadhin,
            context = applicationContext,
            onPlaybackEnded = {
                stopForegroundCompat()
                stopSelf()
            }
        )

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        AthanPlayerController.getInstance().stopAthan()
        super.onDestroy()
    }

    private fun stopForegroundCompat() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        } catch (_: Exception) {
            // ignore
        }
    }

    private fun buildAthanNotification(
        prayerName: String,
        prayerTime: String,
        cityName: String,
        muadhinName: String
    ) = run {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            this,
            5101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, AthanPlaybackService::class.java).apply {
            action = ACTION_STOP_ATHAN
        }
        val stopPi = PendingIntent.getService(
            this,
            5102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val subtitle = buildString {
            append("بصوت ")
            append(muadhinName)
            if (prayerTime.isNotBlank()) {
                append(" • ")
                append(prayerTime)
            }
            if (cityName.isNotBlank()) {
                append(" (")
                append(cityName)
                append(")")
            }
        }

        NotificationCompat.Builder(this, NotificationHelper.CHANNEL_ID_ATHAN_PLAYBACK)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("يُرفع الآن أذان $prayerName")
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$subtitle\nحيّ على الصلاة — اضغط «إيقاف الأذان» لكتم الصوت فوراً."))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setSilent(true) // Audio comes from MediaPlayer, not duplicate system chime
            .setContentIntent(openPi)
            .addAction(
                android.R.drawable.ic_media_pause,
                "إيقاف الأذان",
                stopPi
            )
            .build()
    }

    companion object {
        const val ACTION_START_ATHAN = "com.example.ACTION_START_ATHAN"
        const val ACTION_STOP_ATHAN = "com.example.ACTION_STOP_ATHAN"
        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_PRAYER_TIME = "extra_prayer_time"
        const val EXTRA_CITY_NAME = "extra_city_name"
        const val EXTRA_MUADHIN_ID = "extra_muadhin_id"
        const val NOTIFICATION_ID_ATHAN_FOREGROUND = 1090

        fun startAthan(
            context: Context,
            prayerName: String,
            prayerTime: String,
            cityName: String,
            muadhinId: String
        ) {
            val intent = Intent(context, AthanPlaybackService::class.java).apply {
                action = ACTION_START_ATHAN
                putExtra(EXTRA_PRAYER_NAME, prayerName)
                putExtra(EXTRA_PRAYER_TIME, prayerTime)
                putExtra(EXTRA_CITY_NAME, cityName)
                putExtra(EXTRA_MUADHIN_ID, muadhinId)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
                // Fallback direct playback if OEM restricts FGS from background
                val muadhin = AthanData.getMuadhin(muadhinId)
                AthanPlayerController.getInstance().playAthan(muadhin, context.applicationContext)
            }
        }

        fun stopAthan(context: Context) {
            AthanPlayerController.getInstance().stopAthan()
            runCatching {
                val intent = Intent(context, AthanPlaybackService::class.java).apply {
                    action = ACTION_STOP_ATHAN
                }
                context.startService(intent)
            }
        }
    }
}
