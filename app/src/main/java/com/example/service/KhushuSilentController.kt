package com.example.service

import android.app.NotificationManager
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
 * Safely silences the device during mosque prayer (using DND/RINGER_MODE_SILENT when
 * Notification Policy Access is granted, or graceful RINGER_MODE_VIBRATE fallback otherwise)
 * and automatically restores the user's previous ringer mode when the timer completes or is cancelled.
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

    fun startKhushuMode(context: Context, durationMinutes: Int) {
        val ctx = context.applicationContext
        appContext = ctx
        val safeMinutes = durationMinutes.coerceIn(5, 120)
        val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager

        if (previousRingerMode == null) {
            previousRingerMode = runCatching { audioManager.ringerMode }.getOrDefault(AudioManager.RINGER_MODE_NORMAL)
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

        timerJob?.cancel()
        val totalSec = safeMinutes * 60
        _state.value = KhushuTimerState(
            isActive = true,
            remainingSec = totalSec,
            totalDurationMinutes = safeMinutes,
            usedVibrateFallback = vibrateFallback,
            statusMessage = statusMsg
        )

        timerJob = scope.launch {
            var rem = totalSec
            while (isActive && rem > 0) {
                delay(1000L)
                rem -= 1
                _state.value = _state.value.copy(remainingSec = rem)
            }
            if (isActive) {
                restoreAndStop(completedNaturally = true)
            }
        }
    }

    fun cancelKhushuMode() {
        restoreAndStop(completedNaturally = false)
    }

    private fun restoreAndStop(completedNaturally: Boolean) {
        timerJob?.cancel()
        timerJob = null
        val ctx = appContext
        val prev = previousRingerMode
        if (ctx != null && prev != null) {
            runCatching {
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.ringerMode = prev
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

    companion object {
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
