package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity

object NotificationHelper {
    const val CHANNEL_ID = "zad_al_muslim_channel"
    const val CHANNEL_NAME = "تنبيهات سَدْف"
    const val CHANNEL_DESC = "تنبيهات الصلوات الخمس وأذكار الصباح والمساء والورد القرآني"

    const val CHANNEL_ID_PRAYER_HIGH = "sadaf_prayer_alerts_high"
    const val CHANNEL_NAME_PRAYER_HIGH = "مواقيت الصلاة والأذان"
    const val CHANNEL_DESC_PRAYER_HIGH = "تنبيهات فورية عالية الأولوية لمواعيد الصلوات الخمس والتنبيه قبل الإقامة"

    const val CHANNEL_ID_PRAYER_SILENT = "sadaf_prayer_alerts_silent"
    const val CHANNEL_NAME_PRAYER_SILENT = "تنبيهات الصلاة الصامتة"

    const val CHANNEL_ID_MEDIA = "sadaf_quran_media_controls"
    const val CHANNEL_NAME_MEDIA = "مشغّل التلاوة القرآنية"

    const val CHANNEL_ID_BROADCAST = "sadaf_admin_broadcasts"
    const val CHANNEL_NAME_BROADCAST = "تنبيهات المواسم وإدارة سَدْف"

    const val CHANNEL_ID_ATHAN_PLAYBACK = "sadaf_athan_foreground_playback"
    const val CHANNEL_NAME_ATHAN_PLAYBACK = "رفع الأذان الحي والتحكم بالصوت"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val defaultChannel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = CHANNEL_DESC
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(defaultChannel)

            val highPrayerChannel = NotificationChannel(
                CHANNEL_ID_PRAYER_HIGH,
                CHANNEL_NAME_PRAYER_HIGH,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESC_PRAYER_HIGH
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 280, 160, 280)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
            notificationManager.createNotificationChannel(highPrayerChannel)

            val silentPrayerChannel = NotificationChannel(
                CHANNEL_ID_PRAYER_SILENT,
                CHANNEL_NAME_PRAYER_SILENT,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "إشعارات مواقيت الصلاة بدون صوت"
                setSound(null, null)
                enableVibration(false)
            }
            notificationManager.createNotificationChannel(silentPrayerChannel)

            val mediaChannel = NotificationChannel(
                CHANNEL_ID_MEDIA,
                CHANNEL_NAME_MEDIA,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "التحكم في تلاوة القرآن الكريم من شاشة القفل وشريط الإشعارات"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(mediaChannel)

            val athanPlaybackChannel = NotificationChannel(
                CHANNEL_ID_ATHAN_PLAYBACK,
                CHANNEL_NAME_ATHAN_PLAYBACK,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "عرض إشعار الأذان مع زر إيقاف الأذان الفوري من شاشة القفل"
                setSound(null, null)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 220, 140, 220)
            }
            notificationManager.createNotificationChannel(athanPlaybackChannel)

            val broadcastChannel = NotificationChannel(
                CHANNEL_ID_BROADCAST,
                CHANNEL_NAME_BROADCAST,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تنبيهات الأيام البيض والمواسم الإيمانية وتنبيهات إدارة سَدْف"
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(broadcastChannel)
        }
    }

    fun showBroadcastNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String
    ) {
        createNotificationChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID_BROADCAST)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            notificationManager.notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS permission not granted
        }
    }

    fun showReminderNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String
    ) {
        showPrayerNotification(
            context = context,
            notificationId = notificationId,
            title = title,
            message = message,
            silent = false,
            highPriority = false
        )
    }

    fun showPrayerNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        silent: Boolean = false,
        highPriority: Boolean = true
    ) {
        createNotificationChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent: PendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val channel = when {
            silent -> CHANNEL_ID_PRAYER_SILENT
            highPriority -> CHANNEL_ID_PRAYER_HIGH
            else -> CHANNEL_ID
        }

        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(
                when {
                    silent -> NotificationCompat.PRIORITY_LOW
                    highPriority -> NotificationCompat.PRIORITY_HIGH
                    else -> NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        if (silent) {
            builder.setSilent(true)
        }

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            notificationManager.notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS permission not granted on Android 13+
        }
    }
}
