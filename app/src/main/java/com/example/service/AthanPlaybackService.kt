package com.example.service

import android.app.Notification
import android.app.NotificationManager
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
import com.example.ui.AthanAlertActivity

/**
 * Foreground MediaPlayback Service that reliably plays the Athan even when the screen is
 * locked or the device was in Doze mode, displaying:
 * - A Full-Screen lock-screen alert (AthanAlertActivity) with a large Stop-Athan button
 * - A live notification with a guaranteed BroadcastReceiver «إيقاف الأذان» action & swipe-to-stop
 */
class AthanPlaybackService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START_ATHAN

        if (action == ACTION_STOP_ATHAN) {
            AthanPlayerController.getInstance().stopAthan()
            cancelAthanNotification(this)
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
            context = this,
            prayerName = prayerName,
            prayerTime = prayerTime,
            cityName = cityName,
            muadhinId = muadhin.id,
            muadhinName = muadhin.name
        )

        var foregroundStarted = false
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
            foregroundStarted = true
        } catch (_: Exception) {
            // Fall back safely if foreground start is restricted on some OEM states
        }

        if (!foregroundStarted) {
            postNotificationFallback(this, notification)
        }

        val controller = AthanPlayerController.getInstance()
        controller.attachContext(applicationContext)
        controller.playAthan(
            muadhin = muadhin,
            context = applicationContext,
            prayerName = prayerName,
            prayerTime = prayerTime,
            cityName = cityName,
            onPlaybackEnded = {
                cancelAthanNotification(applicationContext)
                stopForegroundCompat()
                stopSelf()
            }
        )

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        AthanPlayerController.getInstance().stopAthan()
        cancelAthanNotification(this)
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

    companion object {
        const val ACTION_START_ATHAN = "com.example.ACTION_START_ATHAN"
        const val ACTION_STOP_ATHAN = "com.example.ACTION_STOP_ATHAN"
        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_PRAYER_TIME = "extra_prayer_time"
        const val EXTRA_CITY_NAME = "extra_city_name"
        const val EXTRA_MUADHIN_ID = "extra_muadhin_id"
        const val NOTIFICATION_ID_ATHAN_FOREGROUND = 1090

        fun buildAthanNotification(
            context: Context,
            prayerName: String,
            prayerTime: String,
            cityName: String,
            muadhinId: String,
            muadhinName: String
        ): Notification {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPi = PendingIntent.getActivity(
                context,
                5101,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Full-screen lock-screen alert intent with huge Stop button & volume-key mute
            val fullScreenIntent = Intent(context, AthanAlertActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_NO_USER_ACTION or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_PRAYER_NAME, prayerName)
                putExtra(EXTRA_PRAYER_TIME, prayerTime)
                putExtra(EXTRA_CITY_NAME, cityName)
                putExtra(EXTRA_MUADHIN_ID, muadhinId)
            }
            val fullScreenPi = PendingIntent.getActivity(
                context,
                5103,
                fullScreenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Use BroadcastReceiver (AthanStopReceiver) so stopping NEVER fails on Android 12–15
            val stopBroadcastIntent = Intent(context, AthanStopReceiver::class.java).apply {
                action = ACTION_STOP_ATHAN
            }
            val stopPi = PendingIntent.getBroadcast(
                context,
                5102,
                stopBroadcastIntent,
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

            return NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID_ATHAN_PLAYBACK)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("يُرفع الآن أذان $prayerName")
                .setContentText(subtitle)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText("$subtitle\nحيّ على الصلاة — اضغط «إيقاف الأذان» أو اسحب الإشعار لكتم الصوت فوراً.")
                )
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setSilent(true) // Audio comes from MediaPlayer, not duplicate system chime
                .setContentIntent(openPi)
                .setFullScreenIntent(fullScreenPi, true)
                .setDeleteIntent(stopPi) // Swiping notification away on Android 14+ immediately stops Athan!
                .addAction(
                    android.R.drawable.ic_media_pause,
                    "إيقاف الأذان",
                    stopPi
                )
                .build()
        }

        private fun postNotificationFallback(context: Context, notification: Notification) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            runCatching {
                nm.notify(NOTIFICATION_ID_ATHAN_FOREGROUND, notification)
            }
        }

        fun cancelAthanNotification(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            runCatching {
                nm.cancel(NOTIFICATION_ID_ATHAN_FOREGROUND)
            }
        }

        fun canUseFullScreenIntentCompat(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
            return runCatching { nm.canUseFullScreenIntent() }.getOrDefault(false)
        }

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
                // Fallback direct playback if OEM restricts FGS from background — STILL post Stop notification!
                val muadhin = AthanData.getMuadhin(muadhinId)
                NotificationHelper.createNotificationChannel(context)
                val fallbackNotification = buildAthanNotification(
                    context = context,
                    prayerName = prayerName,
                    prayerTime = prayerTime,
                    cityName = cityName,
                    muadhinId = muadhin.id,
                    muadhinName = muadhin.name
                )
                postNotificationFallback(context, fallbackNotification)
                AthanPlayerController.getInstance().playAthan(
                    muadhin = muadhin,
                    context = context.applicationContext,
                    prayerName = prayerName,
                    prayerTime = prayerTime,
                    cityName = cityName,
                    onPlaybackEnded = { cancelAthanNotification(context.applicationContext) }
                )
            }
        }

        fun stopAthan(context: Context) {
            AthanPlayerController.getInstance().stopAthan()
            cancelAthanNotification(context)
            runCatching {
                context.stopService(Intent(context, AthanPlaybackService::class.java))
            }
        }
    }
}
