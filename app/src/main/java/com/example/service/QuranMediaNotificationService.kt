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
import com.example.MainActivity

/**
 * Play-Policy compliant foreground media playback service (`foregroundServiceType="mediaPlayback"`).
 * Renders persistent lock-screen & notification-shade playback controls for Quran recitation
 * (Previous Ayah, Play/Pause, Next Ayah, Stop) plus active Sleep Timer countdown.
 */
class QuranMediaNotificationService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = QuranAudioController.getInstance()
        controller.attachContext(applicationContext)

        when (intent?.action) {
            ACTION_PLAY_PAUSE -> controller.togglePlayPause()
            ACTION_PREV_AYAH -> controller.previousAyah()
            ACTION_NEXT_AYAH -> controller.nextAyah()
            ACTION_STOP -> {
                controller.stop()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SYNC -> {
                val state = controller.state.value
                if (state.currentSurah == null) {
                    stopForegroundCompat()
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
        }

        val state = controller.state.value
        val surah = state.currentSurah
        if (surah == null) {
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildMediaNotification(applicationContext, state)
        try {
            if (state.isPlaying || state.isBuffering) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            } else {
                // Keep paused notification visible cleanly while releasing foreground lock
                stopForegroundCompat(removeNotification = false)
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            // Gracefully handle Android 13+/14+ notification or FGS restrictions without crashing
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopForegroundCompat()
        super.onDestroy()
    }

    private fun stopForegroundCompat(removeNotification: Boolean = true) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(if (removeNotification) STOP_FOREGROUND_REMOVE else STOP_FOREGROUND_DETACH)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(removeNotification)
        }
    }

    companion object {
        const val NOTIFICATION_ID = 4099
        const val ACTION_SYNC = "com.example.service.QURAN_MEDIA_SYNC"
        const val ACTION_PLAY_PAUSE = "com.example.service.QURAN_MEDIA_PLAY_PAUSE"
        const val ACTION_PREV_AYAH = "com.example.service.QURAN_MEDIA_PREV_AYAH"
        const val ACTION_NEXT_AYAH = "com.example.service.QURAN_MEDIA_NEXT_AYAH"
        const val ACTION_STOP = "com.example.service.QURAN_MEDIA_STOP"

        fun syncWithState(context: Context, state: AudioPlayerState) {
            runCatching {
                val appCtx = context.applicationContext
                if (state.currentSurah == null) {
                    appCtx.stopService(Intent(appCtx, QuranMediaNotificationService::class.java))
                    val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.cancel(NOTIFICATION_ID)
                    return
                }
                val intent = Intent(appCtx, QuranMediaNotificationService::class.java).apply {
                    action = ACTION_SYNC
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && (state.isPlaying || state.isBuffering)) {
                    appCtx.startForegroundService(intent)
                } else {
                    appCtx.startService(intent)
                }
            }
        }

        fun buildMediaNotification(context: Context, state: AudioPlayerState): Notification {
            NotificationHelper.createNotificationChannel(context)
            val surah = state.currentSurah
            val title = if (surah != null) {
                val ayahPart = if (state.activeAyahNumber > 0) " • آية ${state.activeAyahNumber}/${surah.ayahCount}" else ""
                "سورة ${surah.nameArabic}$ayahPart"
            } else {
                "سَدْف — التلاوة القرآنية"
            }

            val timerBadge = when {
                state.sleepTimerRemainingSec > 0 -> " • مؤقت النوم ${QuranAudioController.formatSleepTimer(state.sleepTimerRemainingSec)}"
                state.sleepTimerStopAfterSurah -> " • إيقاف عند نهاية السورة"
                else -> ""
            }
            val subtitle = "${state.currentReciter.name}$timerBadge"

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                400,
                openAppIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            fun serviceActionPending(action: String, reqCode: Int): PendingIntent {
                val i = Intent(context, QuranMediaNotificationService::class.java).apply {
                    this.action = action
                }
                return PendingIntent.getService(
                    context,
                    reqCode,
                    i,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            }

            val playPauseIcon = if (state.isPlaying) {
                android.R.drawable.ic_media_pause
            } else {
                android.R.drawable.ic_media_play
            }
            val playPauseLabel = if (state.isPlaying) "إيقاف مؤقت" else "تشغيل"

            return NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID_MEDIA)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(title)
                .setContentText(subtitle)
                .setSubText(if (state.isPlaying) "جاري التلاوة" else if (state.isBuffering) "جاري التحميل..." else "متوقف مؤقتاً")
                .setContentIntent(openAppPending)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setOngoing(state.isPlaying || state.isBuffering)
                .addAction(
                    android.R.drawable.ic_media_previous,
                    "السابق",
                    serviceActionPending(ACTION_PREV_AYAH, 401)
                )
                .addAction(
                    playPauseIcon,
                    playPauseLabel,
                    serviceActionPending(ACTION_PLAY_PAUSE, 402)
                )
                .addAction(
                    android.R.drawable.ic_media_next,
                    "التالي",
                    serviceActionPending(ACTION_NEXT_AYAH, 403)
                )
                .addAction(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "إغلاق",
                    serviceActionPending(ACTION_STOP, 404)
                )
                .build()
        }
    }
}
