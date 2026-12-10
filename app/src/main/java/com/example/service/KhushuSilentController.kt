package com.example.service

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class KhushuTimerState(
    val isActive: Boolean = false,
    val remainingSec: Int = 0,
    val totalDurationMinutes: Int = 0,
    val usedVibrateFallback: Boolean = false,
    val statusMessage: String? = null
)

/**
 * Mosque Khushu (Silent Mode) Timer Controller.
 * Persists ringer restoration state to SharedPreferences and schedules an AlarmManager
 * failsafe broadcast (ACTION_KHUSHU_RESTORE) so the phone NEVER stays stuck on silent
 * even if the Android system kills the app process during prayer.
 */
class KhushuSilentController {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var timerJob: Job? = null
    private var previousRingerMode: Int? = null
    private var appContext: Context? = null

    private val _state = MutableStateFlow(KhushuTimerState())
    val state: StateFlow<KhushuTimerState> = _state.asStateFlow()

    fun hasDndPolicyAccess(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.isNotificationPolicyAccessGranted
    }

    fun openDndPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    /**
     * Checks persisted Khushu state on app launch or device reboot:
     * - If the scheduled end time has already passed, restores ringer mode immediately.
     * - If still active, resumes the UI countdown cleanly.
     */
    fun restoreIfExpiredOnStartup(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ACTIVE, false)) return

        val endAtMillis = prefs.getLong(KEY_END_AT_MILLIS, 0L)
        val savedPrevMode = prefs.getInt(KEY_PREV_RINGER_MODE, AudioManager.RINGER_MODE_NORMAL)
        val totalMinutes = prefs.getInt(KEY_TOTAL_MINUTES, 15)
        val vibrateFallback = prefs.getBoolean(KEY_VIBRATE_FALLBACK, false)
        val remainingMs = endAtMillis - System.currentTimeMillis()

        if (remainingMs <= 1000L) {
            previousRingerMode = savedPrevMode
            restoreAndStop(completedNaturally = true, contextOverride = ctx)
        } else if (timerJob?.isActive != true) {
            previousRingerMode = savedPrevMode
            val remainingSec = (remainingMs / 1000L).toInt().coerceAtLeast(1)
            _state.value = KhushuTimerState(
                isActive = true,
                remainingSec = remainingSec,
                totalDurationMinutes = totalMinutes,
                usedVibrateFallback = vibrateFallback,
                statusMessage = "وضع الخشوع نشط — سيعود الصوت تلقائياً عند انتهاء المؤقت"
            )
            startCountdownCoroutine(endAtMillis)
        }
    }

    /**
     * Invoked by PrayerReminderReceiver when the AlarmManager failsafe fires.
     */
    fun handleScheduledRestoreBroadcast(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ACTIVE, false)) return
        previousRingerMode = prefs.getInt(KEY_PREV_RINGER_MODE, AudioManager.RINGER_MODE_NORMAL)
        restoreAndStop(completedNaturally = true, contextOverride = ctx)
    }

    fun startKhushuMode(context: Context, durationMinutes: Int) {
        val ctx = context.applicationContext
        appContext = ctx
        val safeMinutes = durationMinutes.coerceIn(5, 120)
        val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        if (previousRingerMode == null) {
            previousRingerMode = if (prefs.getBoolean(KEY_ACTIVE, false)) {
                prefs.getInt(KEY_PREV_RINGER_MODE, AudioManager.RINGER_MODE_NORMAL)
            } else {
                runCatching { audioManager.ringerMode }.getOrDefault(AudioManager.RINGER_MODE_NORMAL)
            }
        }

        val hasDnd = hasDndPolicyAccess(ctx)
        var vibrateFallback = false
        val statusMsg = try {
            if (hasDnd) {
                audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
                "تم تفعيل وضع الخشوع (صامت) لمدة $safeMinutes دقيقة — سيعود الصوت تلقائياً"
            } else {
                audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                vibrateFallback = true
                "تم تفعيل وضع الاهتزاز لمدة $safeMinutes دقيقة (امنح إذن «عدم الإزعاج» للصمت الكامل)"
            }
        } catch (_: SecurityException) {
            vibrateFallback = true
            "مؤقت الخشوع نشط لمدة $safeMinutes دقيقة — امنح إذن «عدم الإزعاج» لتفعيل الصامت تلقائياً"
        } catch (_: Exception) {
            vibrateFallback = true
            "مؤقت الخشوع نشط لمدة $safeMinutes دقيقة"
        }

        val totalSec = safeMinutes * 60
        val endAtMillis = System.currentTimeMillis() + (totalSec * 1000L)

        // Persist active Khushu session + schedule system AlarmManager failsafe
        prefs.edit()
            .putBoolean(KEY_ACTIVE, true)
            .putLong(KEY_END_AT_MILLIS, endAtMillis)
            .putInt(KEY_PREV_RINGER_MODE, previousRingerMode ?: AudioManager.RINGER_MODE_NORMAL)
            .putInt(KEY_TOTAL_MINUTES, safeMinutes)
            .putBoolean(KEY_VIBRATE_FALLBACK, vibrateFallback)
            .apply()
        scheduleRestoreAlarm(ctx, endAtMillis)

        _state.value = KhushuTimerState(
            isActive = true,
            remainingSec = totalSec,
            totalDurationMinutes = safeMinutes,
            usedVibrateFallback = vibrateFallback,
            statusMessage = statusMsg
        )

        startCountdownCoroutine(endAtMillis)
    }

    private fun startCountdownCoroutine(endAtMillis: Long) {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive) {
                val remSec = ((endAtMillis - System.currentTimeMillis()) / 1000L).toInt()
                if (remSec <= 0) break
                _state.value = _state.value.copy(remainingSec = remSec)
                delay(1000L)
            }
            if (isActive) {
                restoreAndStop(completedNaturally = true)
            }
        }
    }

    fun cancelKhushuMode() {
        restoreAndStop(completedNaturally = false)
    }

    private fun restoreAndStop(completedNaturally: Boolean, contextOverride: Context? = null) {
        timerJob?.cancel()
        timerJob = null
        val ctx = contextOverride ?: appContext
        val prefs = ctx?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prev = previousRingerMode
            ?: prefs?.takeIf { it.getBoolean(KEY_ACTIVE, false) }
                ?.getInt(KEY_PREV_RINGER_MODE, AudioManager.RINGER_MODE_NORMAL)

        if (ctx != null) {
            cancelRestoreAlarm(ctx)
            prefs?.edit()?.clear()?.apply()
            if (prev != null) {
                runCatching {
                    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    am.ringerMode = prev
                }
            }
        }

        previousRingerMode = null
        _state.value = KhushuTimerState(
            isActive = false,
            remainingSec = 0,
            totalDurationMinutes = 0,
            usedVibrateFallback = false,
            statusMessage = if (completedNaturally) {
                "تقبّل الله صلاتك! تمت إعادة صوت الهاتف تلقائياً ✨"
            } else {
                "تم إنهاء وضع الخشوع وإعادة وضع الصوت السابق"
            }
        )
    }

    private fun buildRestorePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, PrayerReminderReceiver::class.java).apply {
            action = PrayerReminderReceiver.ACTION_KHUSHU_RESTORE
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_KHUSHU_RESTORE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleRestoreAlarm(context: Context, triggerAtMillis: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildRestorePendingIntent(context)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                am.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }
    }

    private fun cancelRestoreAlarm(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { am.cancel(buildRestorePendingIntent(context)) }
    }

    companion object {
        private const val PREFS_NAME = "sadaf_khushu_state"
        private const val KEY_ACTIVE = "khushu_active"
        private const val KEY_END_AT_MILLIS = "khushu_end_at"
        private const val KEY_PREV_RINGER_MODE = "khushu_prev_ringer"
        private const val KEY_TOTAL_MINUTES = "khushu_total_min"
        private const val KEY_VIBRATE_FALLBACK = "khushu_vibrate_fallback"
        private const val REQUEST_CODE_KHUSHU_RESTORE = 4035

        @Volatile
        private var instance: KhushuSilentController? = null

        fun getInstance(): KhushuSilentController {
            return instance ?: synchronized(this) {
                instance ?: KhushuSilentController().also { instance = it }
            }
        }

        fun formatRemaining(sec: Int): String {
            val safe = sec.coerceAtLeast(0)
            return String.format(java.util.Locale.US, "%02d:%02d", safe / 60, safe % 60)
        }
    }
}
