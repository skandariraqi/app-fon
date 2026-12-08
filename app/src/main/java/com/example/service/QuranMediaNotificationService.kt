package com.example.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity

/**
 * Play-Policy compliant foreground media playback service (`foregroundServiceType="mediaPlayback"`).
 * Renders persistent lock-screen & notification-shade MediaStyle controls backed by MediaSession
 * so Bluetooth earbuds/headsets and lock-screen buttons control Quran recitation & Talqeen loops
 * (Previous Ayah, Play/Pause, Next Ayah, Stop).
 */
class QuranMediaNotificationService : Service() {

    private var mediaSession: MediaSession? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        initMediaSession()
    }

    private fun initMediaSession() {
        if (mediaSession != null) return
        val session = MediaSession(this, "SadafQuranRecitationSession")
        session.setCallback(object : MediaSession.Callback() {
            override fun onPlay() {
                val controller = QuranAudioController.getInstance()
                controller.attachContext(applicationContext)
                if (!controller.state.value.isPlaying) {
                    controller.togglePlayPause()
                }
            }

            override fun onPause() {
                val controller = QuranAudioController.getInstance()
                controller.attachContext(applicationContext)
                if (controller.state.value.isPlaying) {
                    controller.togglePlayPause()
                }
            }

            override fun onSkipToNext() {
                val controller = QuranAudioController.getInstance()
                controller.attachContext(applicationContext)
                controller.nextAyah()
            }

            override fun onSkipToPrevious() {
                val controller = QuranAudioController.getInstance()
                controller.attachContext(applicationContext)
                controller.previousAyah()
            }

            override fun onStop() {
                val controller = QuranAudioController.getInstance()
                controller.attachContext(applicationContext)
                controller.stop()
                stopForegroundCompat()
                stopSelf()
            }
        })
        session.isActive = true
        mediaSession = session
    }

    private fun updateMediaSessionState(state: AudioPlayerState) {
        val session = mediaSession ?: return
        val surah = state.currentSurah
        val title = if (surah != null) {
            val ayahPart = if (state.activeAyahNumber > 0) " • آية ${state.activeAyahNumber}/${surah.ayahCount}" else ""
            "سورة ${surah.nameArabic}$ayahPart"
        } else {
            "سَدْف — التلاوة القرآنية"
        }

        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, state.currentReciter.name)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, "المصحف المرتل — سَدْف")
            .build()
        session.setMetadata(metadata)

        val pbStateCode = when {
            state.isBuffering -> PlaybackState.STATE_BUFFERING
            state.isPlaying || state.isInTalqeenPause -> PlaybackState.STATE_PLAYING
            else -> PlaybackState.STATE_PAUSED
        }
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_STOP

        val pbState = PlaybackState.Builder()
            .setActions(actions)
            .setState(pbStateCode, PlaybackState.PLAYBACK_POSITION_UNKNOWN, state.playbackSpeed)
            .build()
        session.setPlaybackState(pbState)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        initMediaSession()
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

        updateMediaSessionState(state)
        val notification = buildMediaNotification(applicationContext, state, mediaSession?.sessionToken)
        try {
            if (state.isPlaying || state.isBuffering || state.isInTalqeenPause) {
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
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        mediaSession = null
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && (state.isPlaying || state.isBuffering || state.isInTalqeenPause)) {
                    appCtx.startForegroundService(intent)
                } else {
                    appCtx.startService(intent)
                }
            }
        }

        fun buildMediaNotification(
            context: Context,
            state: AudioPlayerState,
            sessionToken: MediaSession.Token? = null
        ): Notification {
            NotificationHelper.createNotificationChannel(context)
            val surah = state.currentSurah
            val title = if (surah != null) {
                val ayahPart = if (state.activeAyahNumber > 0) " • آية ${state.activeAyahNumber}/${surah.ayahCount}" else ""
                "سورة ${surah.nameArabic}$ayahPart"
            } else {
                "سَدْف — التلاوة القرآنية"
            }

            val badges = buildList {
                if (state.isInTalqeenPause) {
                    add("وقفة تلقين: ردّد الآن (${state.talqeenRemainingSec}ث)")
                }
                if (state.loopStartAyah > 0 && state.loopEndAyah >= state.loopStartAyah) {
                    val passLbl = if (state.loopRepeatTarget >= 99) "∞" else "${state.loopRepeatTarget}"
                    add("تكرار ${state.loopCurrentPass}/$passLbl")
                }
                when {
                    state.sleepTimerRemainingSec > 0 -> add("نوم ${QuranAudioController.formatSleepTimer(state.sleepTimerRemainingSec)}")
                    state.sleepTimerStopAfterSurah -> add("إيقاف نهاية السورة")
                }
            }
            val subtitle = if (badges.isEmpty()) {
                state.currentReciter.name
            } else {
                "${state.currentReciter.name} • ${badges.joinToString(" • ")}"
            }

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

            val isActivePlayback = state.isPlaying || state.isInTalqeenPause
            val playPauseIcon = if (isActivePlayback) {
                android.R.drawable.ic_media_pause
            } else {
                android.R.drawable.ic_media_play
            }
            val playPauseLabel = if (isActivePlayback) "إيقاف مؤقت" else "تشغيل"

            val statusText = when {
                state.isInTalqeenPause -> "وقفة التلقين — ردّد الآية"
                state.isPlaying -> "جاري التلاوة"
                state.isBuffering -> "جاري التحميل..."
                else -> "متوقف مؤقتاً"
            }

            // Use native Android MediaStyle with MediaSession token on API 26+ for sleek lock-screen transport card
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && sessionToken != null) {
                val style = Notification.MediaStyle()
                    .setMediaSession(sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)

                return Notification.Builder(context, NotificationHelper.CHANNEL_ID_MEDIA)
                    .setSmallIcon(android.R.drawable.ic_media_play)
                    .setContentTitle(title)
                    .setContentText(subtitle)
                    .setSubText(statusText)
                    .setContentIntent(openAppPending)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setCategory(Notification.CATEGORY_TRANSPORT)
                    .setOnlyAlertOnce(true)
                    .setOngoing(isActivePlayback || state.isBuffering)
                    .setStyle(style)
                    .addAction(
                        Notification.Action.Builder(
                            android.R.drawable.ic_media_previous,
                            "السابق",
                            serviceActionPending(ACTION_PREV_AYAH, 401)
                        ).build()
                    )
                    .addAction(
                        Notification.Action.Builder(
                            playPauseIcon,
                            playPauseLabel,
                            serviceActionPending(ACTION_PLAY_PAUSE, 402)
                        ).build()
                    )
                    .addAction(
                        Notification.Action.Builder(
                            android.R.drawable.ic_media_next,
                            "التالي",
                            serviceActionPending(ACTION_NEXT_AYAH, 403)
                        ).build()
                    )
                    .addAction(
                        Notification.Action.Builder(
                            android.R.drawable.ic_menu_close_clear_cancel,
                            "إغلاق",
                            serviceActionPending(ACTION_STOP, 404)
                        ).build()
                    )
                    .build()
            }

            return NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID_MEDIA)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(title)
                .setContentText(subtitle)
                .setSubText(statusText)
                .setContentIntent(openAppPending)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setOngoing(isActivePlayback || state.isBuffering)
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
