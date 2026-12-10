package com.example.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import com.example.data.QuranData
import com.example.data.Reciter
import com.example.data.Surah
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

data class AudioPlayerState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentSurah: Surah? = null,
    val currentReciter: Reciter = QuranData.reciters.first(),
    val currentPositionMs: Int = 0,
    val durationMs: Int = 0,
    val activeAyahNumber: Int = 0,
    val isAyahByAyahMode: Boolean = false,
    val ayahRepeatTarget: Int = 1, // 1, 3, 5, 7, or 99 (infinite)
    val currentAyahRepeatIteration: Int = 1,
    val loopStartAyah: Int = 0,
    val loopEndAyah: Int = 0,
    val loopRepeatTarget: Int = 1,
    val loopCurrentPass: Int = 1,
    val loopPerAyahRepeat: Int = 1,
    val talqeenPauseEnabled: Boolean = false,
    val talqeenPauseMultiplier: Float = 1.0f,
    val isInTalqeenPause: Boolean = false,
    val talqeenRemainingSec: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingSec: Int = 0,
    val sleepTimerStopAfterSurah: Boolean = false,
    val errorMessage: String? = null
) {
    val isLoading: Boolean get() = isBuffering
    val hasActiveSleepTimer: Boolean get() = sleepTimerRemainingSec > 0 || sleepTimerStopAfterSurah
}

/**
 * Enhanced Quran Recitation Controller for سَدْف.
 *
 * Supports:
 * 1. Exact Ayah-by-Ayah recitation (via verified EveryAyah.com streams) with 100% accurate
 *    active-Ayah tracking, per-Ayah memorization repetition (1x/3x/5x/7x/∞), instant Next/Prev
 *    Ayah navigation, and automatic progression to the next Ayah and next Surah.
 * 2. Full-Surah streaming & local offline MP3 fallback for reciters without per-Ayah files
 *    or when the Surah is downloaded offline.
 * 3. Adjustable recitation speed (0.75x / 1.0x / 1.25x).
 */
class QuranAudioController {
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var talqeenPauseJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var appContext: Context? = null
    private var playbackToken: Long = 0L
    private var audioFocusRequest: AudioFocusRequest? = null
    private var pausedByTransientFocusLoss: Boolean = false
    private var isPlayerPrepared: Boolean = false
    private var stopAfterSingleAyah: Boolean = false

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                pausedByTransientFocusLoss = false
                pauseForAudioFocus()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                val wasPlaying = _state.value.isPlaying
                if (wasPlaying) {
                    pausedByTransientFocusLoss = true
                    pauseForAudioFocus()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                runCatching { mediaPlayer?.setVolume(0.25f, 0.25f) }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                runCatching { mediaPlayer?.setVolume(1.0f, 1.0f) }
                if (pausedByTransientFocusLoss) {
                    pausedByTransientFocusLoss = false
                    val player = mediaPlayer
                    if (player != null && isPlayerPrepared && !runCatching { player.isPlaying }.getOrDefault(false)) {
                        runCatching {
                            player.start()
                            applyPlaybackSpeedToPlayer(player, _state.value.playbackSpeed)
                            _state.value = _state.value.copy(isPlaying = true)
                            startProgressTracking()
                            syncNotification()
                        }
                    }
                }
            }
        }
    }

    private fun pauseForAudioFocus() {
        val player = mediaPlayer ?: return
        runCatching {
            if (player.isPlaying) {
                player.pause()
                _state.value = _state.value.copy(isPlaying = false)
                progressJob?.cancel()
                syncNotification()
            }
        }
    }

    private fun buildMediaAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .build()

    private fun requestQuranAudioFocus(): Boolean {
        val ctx = appContext ?: return true
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return true
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(buildMediaAudioAttributes())
                    .setOnAudioFocusChangeListener(audioFocusChangeListener)
                    .setWillPauseWhenDucked(false)
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    audioFocusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        } catch (_: Exception) {
            true
        }
    }

    private fun abandonQuranAudioFocus() {
        val ctx = appContext ?: return
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusChangeListener)
            }
        }
    }

    private fun syncNotification() {
        val ctx = appContext ?: return
        QuranMediaNotificationService.syncWithState(ctx, _state.value)
    }

    fun setSleepTimerMinutes(minutes: Int) {
        val safeMinutes = minutes.coerceIn(1, 180)
        sleepTimerJob?.cancel()
        val totalSec = safeMinutes * 60
        _state.value = _state.value.copy(
            sleepTimerRemainingSec = totalSec,
            sleepTimerStopAfterSurah = false
        )
        runCatching { mediaPlayer?.setVolume(1f, 1f) }
        syncNotification()

        sleepTimerJob = scope.launch {
            var remaining = totalSec
            while (isActive && remaining > 0) {
                delay(1000L)
                remaining -= 1
                // Smooth 5-second audio fade-out before pausing at 0
                if (remaining in 1..5) {
                    val vol = (remaining / 5f).coerceIn(0.15f, 1f)
                    runCatching { mediaPlayer?.setVolume(vol, vol) }
                }
                _state.value = _state.value.copy(sleepTimerRemainingSec = remaining)
                if (remaining % 15 == 0 || remaining <= 5) {
                    syncNotification()
                }
            }
            if (isActive) {
                runCatching {
                    mediaPlayer?.pause()
                    mediaPlayer?.setVolume(1f, 1f)
                }
                progressJob?.cancel()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    sleepTimerRemainingSec = 0,
                    sleepTimerStopAfterSurah = false
                )
                syncNotification()
            }
        }
    }

    fun setSleepTimerEndOfSurah() {
        sleepTimerJob?.cancel()
        runCatching { mediaPlayer?.setVolume(1f, 1f) }
        _state.value = _state.value.copy(
            sleepTimerRemainingSec = 0,
            sleepTimerStopAfterSurah = true
        )
        syncNotification()
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        runCatching { mediaPlayer?.setVolume(1f, 1f) }
        _state.value = _state.value.copy(
            sleepTimerRemainingSec = 0,
            sleepTimerStopAfterSurah = false
        )
        syncNotification()
    }

    fun init(context: Context) {
        attachContext(context)
    }

    fun attachContext(context: Context) {
        appContext = context.applicationContext
    }

    fun selectReciter(reciter: Reciter) {
        val current = _state.value
        val wasActive = current.currentSurah != null && (current.isPlaying || current.isBuffering)
        val resumeSurah = current.currentSurah
        val resumeAyah = current.activeAyahNumber.coerceAtLeast(1)
        _state.value = current.copy(currentReciter = reciter, errorMessage = null)
        if (wasActive && resumeSurah != null) {
            if (reciter.supportsAyahSync) {
                playAyahByAyah(resumeSurah, resumeAyah)
            } else {
                playSurah(resumeSurah, preferAyahMode = false)
            }
        }
    }

    fun setAyahRepeatCount(repeatCount: Int) {
        val safe = repeatCount.coerceIn(1, 99)
        _state.value = _state.value.copy(
            ayahRepeatTarget = safe,
            currentAyahRepeatIteration = 1
        )
    }

    fun setTalqeenPause(enabled: Boolean, multiplier: Float = _state.value.talqeenPauseMultiplier) {
        val safeMult = multiplier.coerceIn(0.6f, 1.5f)
        if (!enabled) {
            talqeenPauseJob?.cancel()
            talqeenPauseJob = null
        }
        _state.value = _state.value.copy(
            talqeenPauseEnabled = enabled,
            talqeenPauseMultiplier = safeMult,
            isInTalqeenPause = if (!enabled) false else _state.value.isInTalqeenPause,
            talqeenRemainingSec = if (!enabled) 0 else _state.value.talqeenRemainingSec
        )
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 1.5f)
        _state.value = _state.value.copy(playbackSpeed = clamped)
        val mp = mediaPlayer
        // Only apply immediately if actively playing; MediaPlayer.setPlaybackParams() auto-starts paused players on Android.
        if (mp != null && isPlayerPrepared && runCatching { mp.isPlaying }.getOrDefault(false)) {
            applyPlaybackSpeedToPlayer(mp, clamped)
        }
    }

    private fun applyPlaybackSpeedToPlayer(mp: MediaPlayer, speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val params = mp.playbackParams
                params.speed = speed
                mp.playbackParams = params
            }
        }
    }

    fun playSurah(surah: Surah, reciter: Reciter, context: Context? = null) {
        if (context != null) attachContext(context)
        _state.value = _state.value.copy(
            currentReciter = reciter,
            loopStartAyah = 0,
            loopEndAyah = 0,
            loopCurrentPass = 1,
            errorMessage = null
        )
        playSurah(surah, preferAyahMode = true)
    }

    /**
     * Plays a Surah. If the selected reciter supports exact Ayah-by-Ayah sync and no local
     * whole-Surah offline MP3 is forced, uses Ayah-by-Ayah mode for 100% accurate highlighting.
     */
    fun playSurah(surah: Surah, preferAyahMode: Boolean = true) {
        stopAfterSingleAyah = false
        val reciter = _state.value.currentReciter
        _state.value = _state.value.copy(loopStartAyah = 0, loopEndAyah = 0, loopCurrentPass = 1)
        val localFile: File? = appContext?.let { ctx ->
            OfflineStorageManager.getLocalSurahAudioFile(ctx, reciter.id, surah.id)
        }
        if (localFile != null) {
            playSurahStream(surah, localFile.absolutePath)
            return
        }
        if (preferAyahMode && reciter.supportsAyahSync) {
            playAyahByAyah(surah, startAyah = 1)
        } else {
            playSurahStream(surah, reciter.getSurahAudioUrl(surah.id))
        }
    }

    /**
     * Hifz Studio Ayah-Range Loop (Maher method): repeats each Ayah [perAyahRepeat] times and
     * repeats the range [startAyah..endAyah] for [repeatTarget] passes (99 = infinite), optionally
     * inserting a silent Talqeen pause after each Ayah so the learner recites aloud.
     */
    fun playAyahRangeLoop(
        surah: Surah,
        startAyah: Int,
        endAyah: Int,
        repeatTarget: Int = 3,
        perAyahRepeat: Int = 1
    ) {
        val maxAyah = surah.ayahCount.coerceAtLeast(1)
        val safeStart = startAyah.coerceIn(1, maxAyah)
        val safeEnd = endAyah.coerceIn(safeStart, maxAyah)
        val safeTarget = repeatTarget.coerceIn(1, 99)
        val safePerAyah = perAyahRepeat.coerceIn(1, 10)

        // Ensure an EveryAyah-capable reciter for exact Hifz looping if current reciter lacks per-Ayah audio
        val activeReciter = if (_state.value.currentReciter.supportsAyahSync) {
            _state.value.currentReciter
        } else {
            QuranData.reciters.firstOrNull { it.supportsAyahSync } ?: _state.value.currentReciter
        }

        val token = ++playbackToken
        stopAfterSingleAyah = false
        stopMediaPlayerOnly()
        _state.value = _state.value.copy(
            currentReciter = activeReciter,
            currentSurah = surah,
            isBuffering = true,
            isPlaying = false,
            isAyahByAyahMode = activeReciter.supportsAyahSync,
            activeAyahNumber = safeStart,
            currentAyahRepeatIteration = 1,
            loopStartAyah = safeStart,
            loopEndAyah = safeEnd,
            loopRepeatTarget = safeTarget,
            loopCurrentPass = 1,
            loopPerAyahRepeat = safePerAyah,
            isInTalqeenPause = false,
            talqeenRemainingSec = 0,
            errorMessage = null
        )
        startSingleAyahStream(surah = surah, ayahNumber = safeStart, iteration = 1, token = token)
    }

    /**
     * Plays ONLY a single exact Ayah once (used for instant Maher mistake audio correction),
     * then stops cleanly without continuing to subsequent verses.
     */
    fun playSingleAyahOnce(surah: Surah, ayahNumber: Int) {
        val safeAyah = ayahNumber.coerceIn(1, surah.ayahCount.coerceAtLeast(1))
        val activeReciter = if (_state.value.currentReciter.supportsAyahSync) {
            _state.value.currentReciter
        } else {
            QuranData.reciters.firstOrNull { it.supportsAyahSync } ?: _state.value.currentReciter
        }

        val token = ++playbackToken
        stopAfterSingleAyah = true
        stopMediaPlayerOnly()

        _state.value = _state.value.copy(
            currentReciter = activeReciter,
            currentSurah = surah,
            isBuffering = true,
            isPlaying = false,
            isAyahByAyahMode = true,
            activeAyahNumber = safeAyah,
            currentAyahRepeatIteration = 1,
            loopStartAyah = 0,
            loopEndAyah = 0,
            loopCurrentPass = 1,
            isInTalqeenPause = false,
            talqeenRemainingSec = 0,
            currentPositionMs = 0,
            durationMs = 0,
            errorMessage = null
        )
        startSingleAyahStream(surah = surah, ayahNumber = safeAyah, iteration = 1, token = token)
    }

    /**
     * Plays exact Ayah-by-Ayah recitation starting at [startAyah] with automatic repetition & progression.
     */
    fun playAyahByAyah(surah: Surah, startAyah: Int = 1) {
        val safeAyah = startAyah.coerceIn(1, surah.ayahCount.coerceAtLeast(1))
        val reciter = _state.value.currentReciter
        val ayahUrl = reciter.getAyahAudioUrl(surah.id, safeAyah)
        if (ayahUrl == null) {
            // Reciter doesn't have per-Ayah files: fallback to Surah stream + proportional seek
            seekToAyahInSurahStream(surah, safeAyah)
            return
        }

        val token = ++playbackToken
        stopAfterSingleAyah = false
        stopMediaPlayerOnly()

        _state.value = _state.value.copy(
            currentSurah = surah,
            isBuffering = true,
            isPlaying = false,
            isAyahByAyahMode = true,
            activeAyahNumber = safeAyah,
            currentAyahRepeatIteration = 1,
            loopStartAyah = 0,
            loopEndAyah = 0,
            loopCurrentPass = 1,
            currentPositionMs = 0,
            durationMs = 0,
            errorMessage = null
        )

        startSingleAyahStream(surah = surah, ayahNumber = safeAyah, iteration = 1, token = token)
    }

    private fun startSingleAyahStream(
        surah: Surah,
        ayahNumber: Int,
        iteration: Int,
        token: Long,
        updateActiveAyahImmediately: Boolean = true
    ) {
        val reciter = _state.value.currentReciter
        val ayahUrl = reciter.getAyahAudioUrl(surah.id, ayahNumber)
        if (ayahUrl == null) {
            playSurahStream(surah, reciter.getSurahAudioUrl(surah.id))
            return
        }

        stopMediaPlayerOnly()
        val prev = _state.value
        _state.value = prev.copy(
            currentSurah = surah,
            isBuffering = true,
            isPlaying = false,
            isAyahByAyahMode = true,
            // During automatic Ayah-to-Ayah advance, keep the previous Ayah highlighted while buffering
            // so the highlight NEVER jumps ahead of the reciter before audio actually starts!
            activeAyahNumber = if (updateActiveAyahImmediately || prev.currentSurah?.id != surah.id) {
                ayahNumber
            } else {
                prev.activeAyahNumber.coerceAtLeast(1)
            },
            currentAyahRepeatIteration = iteration,
            errorMessage = null
        )

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(ayahUrl)
                setOnPreparedListener { player ->
                    if (token != playbackToken) {
                        runCatching { player.release() }
                        return@setOnPreparedListener
                    }
                    isPlayerPrepared = true
                    requestQuranAudioFocus()
                    pausedByTransientFocusLoss = false
                    player.start()
                    if (kotlin.math.abs(_state.value.playbackSpeed - 1.0f) > 0.02f) {
                        applyPlaybackSpeedToPlayer(player, _state.value.playbackSpeed)
                    }
                    _state.value = _state.value.copy(
                        isBuffering = false,
                        isPlaying = true,
                        isAyahByAyahMode = true,
                        activeAyahNumber = ayahNumber,
                        durationMs = player.duration.coerceAtLeast(1),
                        currentPositionMs = 0,
                        errorMessage = null
                    )
                    syncNotification()
                    startProgressTracking()
                }
                setOnCompletionListener {
                    if (token != playbackToken) return@setOnCompletionListener
                    isPlayerPrepared = false
                    handleAyahCompleted(surah, ayahNumber, iteration, token)
                }
                setOnErrorListener { _, _, _ ->
                    if (token != playbackToken) return@setOnErrorListener true
                    isPlayerPrepared = false
                    // Do NOT hijack Hifz range loops or single-Ayah correction into whole-Surah playback
                    if (_state.value.loopStartAyah > 0 || stopAfterSingleAyah) {
                        stopMediaPlayerOnly()
                        _state.value = _state.value.copy(
                            isBuffering = false,
                            isPlaying = false,
                            isInTalqeenPause = false,
                            talqeenRemainingSec = 0,
                            errorMessage = "تعذر تحميل صوت الآية ($ayahNumber). تحقق من الاتصال بالإنترنت أو جرّب قارئاً آخر."
                        )
                    } else {
                        playSurahStream(surah, reciter.getSurahAudioUrl(surah.id))
                    }
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (_: Exception) {
            if (token == playbackToken) {
                isPlayerPrepared = false
                if (_state.value.loopStartAyah > 0 || stopAfterSingleAyah) {
                    _state.value = _state.value.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = "تعذر تشغيل صوت الآية حالياً."
                    )
                } else {
                    playSurahStream(surah, reciter.getSurahAudioUrl(surah.id))
                }
            }
        }
    }

    private fun scheduleWithOptionalTalqeenPause(
        lastDurationMs: Int,
        token: Long,
        onResumeAction: () -> Unit
    ) {
        val st = _state.value
        if (!st.talqeenPauseEnabled) {
            onResumeAction()
            return
        }
        talqeenPauseJob?.cancel()
        val rawPauseMs = (lastDurationMs.coerceAtLeast(2500) * st.talqeenPauseMultiplier).toLong()
        val pauseMs = rawPauseMs.coerceIn(2500L, 18000L)
        val totalSecs = ((pauseMs + 999L) / 1000L).toInt().coerceAtLeast(2)

        _state.value = _state.value.copy(
            isPlaying = true,
            isBuffering = false,
            isInTalqeenPause = true,
            talqeenRemainingSec = totalSecs
        )
        talqeenPauseJob = scope.launch {
            var remaining = totalSecs
            while (isActive && remaining > 0) {
                if (token != playbackToken) return@launch
                _state.value = _state.value.copy(
                    isInTalqeenPause = true,
                    talqeenRemainingSec = remaining
                )
                delay(1000L)
                remaining -= 1
            }
            if (isActive && token == playbackToken) {
                _state.value = _state.value.copy(
                    isInTalqeenPause = false,
                    talqeenRemainingSec = 0
                )
                onResumeAction()
            }
        }
    }

    private fun handleAyahCompleted(
        surah: Surah,
        completedAyah: Int,
        completedIteration: Int,
        token: Long
    ) {
        val st = _state.value
        val lastDur = st.durationMs

        // Single-Ayah one-shot playback (e.g., Maher correction audio) stops cleanly after finishing
        if (stopAfterSingleAyah) {
            stopAfterSingleAyah = false
            stopMediaPlayerOnly()
            abandonQuranAudioFocus()
            _state.value = st.copy(
                isPlaying = false,
                isBuffering = false,
                isInTalqeenPause = false,
                talqeenRemainingSec = 0,
                currentPositionMs = st.durationMs
            )
            syncNotification()
            return
        }

        // Hifz Studio Range Loop mode (with optional per-Ayah repetition & Talqeen pause)
        if (st.loopStartAyah > 0 && st.loopEndAyah >= st.loopStartAyah) {
            if (completedIteration < st.loopPerAyahRepeat) {
                scheduleWithOptionalTalqeenPause(lastDur, token) {
                    startSingleAyahStream(surah, completedAyah, completedIteration + 1, token)
                }
                return
            }
            if (completedAyah < st.loopEndAyah) {
                scheduleWithOptionalTalqeenPause(lastDur, token) {
                    startSingleAyahStream(
                        surah = surah,
                        ayahNumber = completedAyah + 1,
                        iteration = 1,
                        token = token,
                        updateActiveAyahImmediately = false
                    )
                }
            } else {
                val shouldNextPass = st.loopRepeatTarget == 99 || st.loopCurrentPass < st.loopRepeatTarget
                if (shouldNextPass) {
                    scheduleWithOptionalTalqeenPause(lastDur, token) {
                        _state.value = _state.value.copy(loopCurrentPass = _state.value.loopCurrentPass + 1)
                        startSingleAyahStream(
                            surah = surah,
                            ayahNumber = st.loopStartAyah,
                            iteration = 1,
                            token = token,
                            updateActiveAyahImmediately = false
                        )
                    }
                } else {
                    _state.value = st.copy(
                        isPlaying = false,
                        isBuffering = false,
                        isInTalqeenPause = false,
                        talqeenRemainingSec = 0,
                        loopStartAyah = 0,
                        loopEndAyah = 0,
                        loopCurrentPass = 1,
                        loopPerAyahRepeat = 1
                    )
                    progressJob?.cancel()
                }
            }
            return
        }

        val repeatTarget = st.ayahRepeatTarget
        val shouldRepeatSameAyah = repeatTarget == 99 || completedIteration < repeatTarget
        if (shouldRepeatSameAyah) {
            val nextIter = if (repeatTarget == 99) completedIteration + 1 else (completedIteration + 1).coerceAtMost(repeatTarget)
            scheduleWithOptionalTalqeenPause(lastDur, token) {
                startSingleAyahStream(surah, completedAyah, nextIter, token)
            }
            return
        }

        if (completedAyah < surah.ayahCount) {
            scheduleWithOptionalTalqeenPause(lastDur, token) {
                startSingleAyahStream(
                    surah = surah,
                    ayahNumber = completedAyah + 1,
                    iteration = 1,
                    token = token,
                    updateActiveAyahImmediately = false
                )
            }
        } else if (st.sleepTimerStopAfterSurah) {
            // Respect End-of-Surah sleep timer
            _state.value = _state.value.copy(
                isPlaying = false,
                isBuffering = false,
                isInTalqeenPause = false,
                talqeenRemainingSec = 0,
                sleepTimerStopAfterSurah = false,
                currentPositionMs = _state.value.durationMs
            )
            progressJob?.cancel()
            syncNotification()
        } else {
            // Auto-advance to the next Surah seamlessly
            val nextSurah = QuranData.surahs.find { it.id == surah.id + 1 }
            if (nextSurah != null) {
                scheduleWithOptionalTalqeenPause(lastDur, token) {
                    startSingleAyahStream(
                        surah = nextSurah,
                        ayahNumber = 1,
                        iteration = 1,
                        token = token,
                        updateActiveAyahImmediately = false
                    )
                }
            } else {
                _state.value = _state.value.copy(
                    isPlaying = false,
                    isBuffering = false,
                    isInTalqeenPause = false,
                    talqeenRemainingSec = 0,
                    currentPositionMs = _state.value.durationMs
                )
                progressJob?.cancel()
                syncNotification()
            }
        }
    }

    private fun playSurahStream(surah: Surah, dataSource: String) {
        val token = ++playbackToken
        stopMediaPlayerOnly()

        _state.value = _state.value.copy(
            currentSurah = surah,
            isBuffering = true,
            isPlaying = false,
            isAyahByAyahMode = false,
            activeAyahNumber = 1,
            currentAyahRepeatIteration = 1,
            errorMessage = null,
            currentPositionMs = 0,
            durationMs = 0
        )

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(dataSource)
                setOnPreparedListener { player ->
                    if (token != playbackToken) {
                        runCatching { player.release() }
                        return@setOnPreparedListener
                    }
                    isPlayerPrepared = true
                    requestQuranAudioFocus()
                    pausedByTransientFocusLoss = false
                    player.start()
                    if (kotlin.math.abs(_state.value.playbackSpeed - 1.0f) > 0.02f) {
                        applyPlaybackSpeedToPlayer(player, _state.value.playbackSpeed)
                    }
                    _state.value = _state.value.copy(
                        isBuffering = false,
                        isPlaying = true,
                        isAyahByAyahMode = false,
                        durationMs = player.duration.coerceAtLeast(1),
                        activeAyahNumber = 1
                    )
                    syncNotification()
                    startProgressTracking()
                }
                setOnCompletionListener {
                    if (token != playbackToken) return@setOnCompletionListener
                    if (_state.value.sleepTimerStopAfterSurah) {
                        _state.value = _state.value.copy(
                            isPlaying = false,
                            sleepTimerStopAfterSurah = false,
                            currentPositionMs = 0
                        )
                        progressJob?.cancel()
                        syncNotification()
                        return@setOnCompletionListener
                    }
                    val repeatTarget = _state.value.ayahRepeatTarget
                    if (repeatTarget > 1) {
                        val nextIter = _state.value.currentAyahRepeatIteration + 1
                        if (repeatTarget == 99 || nextIter <= repeatTarget) {
                            _state.value = _state.value.copy(currentAyahRepeatIteration = nextIter)
                            runCatching {
                                mediaPlayer?.seekTo(0)
                                mediaPlayer?.start()
                            }
                            return@setOnCompletionListener
                        }
                    }
                    _state.value = _state.value.copy(isPlaying = false, currentPositionMs = 0)
                    progressJob?.cancel()
                    syncNotification()
                }
                setOnErrorListener { _, _, _ ->
                    if (token != playbackToken) return@setOnErrorListener true
                    _state.value = _state.value.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = "تعذر تحميل التلاوة الصوتية. يرجى التأكد من اتصال الإنترنت."
                    )
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (_: Exception) {
            _state.value = _state.value.copy(
                isBuffering = false,
                isPlaying = false,
                errorMessage = "حدث خطأ أثناء تشغيل الصوت."
            )
        }
    }

    fun nextAyah() {
        val current = _state.value
        val surah = current.currentSurah ?: return
        val nextAyahNum = current.activeAyahNumber + 1
        if (nextAyahNum <= surah.ayahCount) {
            if (current.currentReciter.supportsAyahSync) {
                playAyahByAyah(surah, nextAyahNum)
            } else {
                seekToAyahInSurahStream(surah, nextAyahNum)
            }
        } else {
            val nextSurah = QuranData.surahs.find { it.id == surah.id + 1 } ?: return
            if (current.currentReciter.supportsAyahSync) {
                playAyahByAyah(nextSurah, 1)
            } else {
                playSurah(nextSurah, preferAyahMode = false)
            }
        }
    }

    fun previousAyah() {
        val current = _state.value
        val surah = current.currentSurah ?: return
        val prevAyahNum = (current.activeAyahNumber - 1).coerceAtLeast(1)
        if (current.currentReciter.supportsAyahSync) {
            playAyahByAyah(surah, prevAyahNum)
        } else {
            seekToAyahInSurahStream(surah, prevAyahNum)
        }
    }

    fun togglePlayPause() {
        val st = _state.value
        // If user pauses during the silent Talqeen countdown, cancel the countdown cleanly without double-starting
        if (st.isInTalqeenPause) {
            talqeenPauseJob?.cancel()
            talqeenPauseJob = null
            _state.value = st.copy(
                isPlaying = false,
                isInTalqeenPause = false,
                talqeenRemainingSec = 0
            )
            syncNotification()
            return
        }
        // Ignore toggle while MediaPlayer is still preparing async to avoid IllegalStateException
        if (st.isBuffering) return

        val player = mediaPlayer
        if (player == null || !isPlayerPrepared) {
            st.currentSurah?.let { surah ->
                val ayah = st.activeAyahNumber.coerceAtLeast(1)
                if (st.loopStartAyah > 0 && st.loopEndAyah >= st.loopStartAyah) {
                    playAyahRangeLoop(
                        surah = surah,
                        startAyah = ayah.coerceIn(st.loopStartAyah, st.loopEndAyah),
                        endAyah = st.loopEndAyah,
                        repeatTarget = st.loopRepeatTarget,
                        perAyahRepeat = st.loopPerAyahRepeat
                    )
                } else if (st.currentReciter.supportsAyahSync) {
                    playAyahByAyah(surah, ayah)
                } else {
                    playSurah(surah, preferAyahMode = false)
                }
            }
            return
        }
        val currentlyPlaying = runCatching { player.isPlaying }.getOrDefault(false)
        if (currentlyPlaying) {
            pausedByTransientFocusLoss = false
            runCatching { player.pause() }
            abandonQuranAudioFocus()
            _state.value = st.copy(isPlaying = false)
            progressJob?.cancel()
            syncNotification()
        } else {
            requestQuranAudioFocus()
            pausedByTransientFocusLoss = false
            runCatching {
                player.setVolume(1f, 1f)
                player.start()
                applyPlaybackSpeedToPlayer(player, st.playbackSpeed)
            }
            _state.value = st.copy(isPlaying = true)
            startProgressTracking()
            syncNotification()
        }
    }

    fun seekTo(positionMs: Int) {
        if (!isPlayerPrepared || _state.value.isBuffering) return
        runCatching { mediaPlayer?.seekTo(positionMs) }
        val surah = _state.value.currentSurah
        val updatedAyah = if (_state.value.isAyahByAyahMode) {
            _state.value.activeAyahNumber
        } else if (surah != null && _state.value.durationMs > 0) {
            computeActiveAyah(positionMs, _state.value.durationMs, surah.ayahCount)
        } else {
            _state.value.activeAyahNumber
        }
        _state.value = _state.value.copy(
            currentPositionMs = positionMs,
            activeAyahNumber = updatedAyah
        )
    }

    fun seekForward10s() {
        val dur = _state.value.durationMs
        if (dur <= 0) return
        val nextPos = (_state.value.currentPositionMs + 10_000).coerceAtMost(dur)
        seekTo(nextPos)
    }

    fun seekBackward10s() {
        val prevPos = (_state.value.currentPositionMs - 10_000).coerceAtLeast(0)
        seekTo(prevPos)
    }

    fun playNextSurah() {
        val currentId = _state.value.currentSurah?.id ?: 0
        val next = QuranData.surahs.find { it.id == currentId + 1 } ?: QuranData.surahs.first()
        playSurah(next)
    }

    fun playPreviousSurah() {
        val currentId = _state.value.currentSurah?.id ?: 2
        val prev = QuranData.surahs.find { it.id == currentId - 1 } ?: QuranData.surahs.last()
        playSurah(prev)
    }

    /**
     * Jumps directly to [ayahNumber] in [surah].
     * Uses exact Ayah-by-Ayah playback whenever supported by the active reciter.
     */
    fun seekToAyah(surah: Surah, ayahNumber: Int) {
        val safeAyah = ayahNumber.coerceIn(1, surah.ayahCount.coerceAtLeast(1))
        if (_state.value.currentReciter.supportsAyahSync) {
            playAyahByAyah(surah, safeAyah)
        } else {
            seekToAyahInSurahStream(surah, safeAyah)
        }
    }

    private fun seekToAyahInSurahStream(surah: Surah, safeAyah: Int) {
        val current = _state.value
        if (current.currentSurah?.id == surah.id && mediaPlayer != null && !current.isAyahByAyahMode && current.durationMs > 0) {
            val targetMs = computeTargetMsForAyah(safeAyah, surah.ayahCount, current.durationMs)
            mediaPlayer?.seekTo(targetMs)
            if (mediaPlayer?.isPlaying == false) {
                mediaPlayer?.start()
                startProgressTracking()
            }
            _state.value = current.copy(
                isPlaying = true,
                currentPositionMs = targetMs,
                activeAyahNumber = safeAyah
            )
            return
        }
        playSurahStream(surah, current.currentReciter.getSurahAudioUrl(surah.id))
        scope.launch {
            var attempts = 0
            while (attempts < 40) {
                delay(200L)
                val st = _state.value
                if (st.currentSurah?.id == surah.id && st.durationMs > 0 && !st.isBuffering && !st.isAyahByAyahMode) {
                    val targetMs = computeTargetMsForAyah(safeAyah, surah.ayahCount, st.durationMs)
                    mediaPlayer?.seekTo(targetMs)
                    _state.value = st.copy(currentPositionMs = targetMs, activeAyahNumber = safeAyah)
                    break
                }
                attempts++
            }
        }
    }

    private fun startProgressTracking() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive && mediaPlayer != null) {
                val player = mediaPlayer ?: break
                val playing = runCatching { player.isPlaying }.getOrDefault(false)
                if (playing) {
                    val pos = runCatching { player.currentPosition }.getOrDefault(0)
                    val dur = runCatching { player.duration }.getOrDefault(0)
                    val st = _state.value
                    val activeAyah = if (st.isAyahByAyahMode) {
                        st.activeAyahNumber
                    } else {
                        val surah = st.currentSurah
                        if (surah != null && dur > 0) {
                            computeWeightedActiveAyah(surah.id, pos, dur, surah.ayahCount)
                        } else {
                            st.activeAyahNumber
                        }
                    }
                    _state.value = st.copy(
                        currentPositionMs = pos,
                        durationMs = if (dur > 0) dur else st.durationMs,
                        activeAyahNumber = activeAyah
                    )
                }
                delay(350L)
            }
        }
    }

    private fun stopMediaPlayerOnly() {
        isPlayerPrepared = false
        progressJob?.cancel()
        talqeenPauseJob?.cancel()
        talqeenPauseJob = null
        mediaPlayer?.apply {
            runCatching {
                if (isPlaying) stop()
                reset()
                release()
            }
        }
        mediaPlayer = null
    }

    fun stop() {
        playbackToken++
        pausedByTransientFocusLoss = false
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        stopMediaPlayerOnly()
        abandonQuranAudioFocus()
        _state.value = _state.value.copy(
            isPlaying = false,
            isBuffering = false,
            currentSurah = null,
            currentPositionMs = 0,
            durationMs = 0,
            activeAyahNumber = 0,
            isAyahByAyahMode = false,
            currentAyahRepeatIteration = 1,
            loopStartAyah = 0,
            loopEndAyah = 0,
            loopCurrentPass = 1,
            loopPerAyahRepeat = 1,
            isInTalqeenPause = false,
            talqeenRemainingSec = 0,
            sleepTimerRemainingSec = 0,
            sleepTimerStopAfterSurah = false
        )
        syncNotification()
    }

    companion object {
        @Volatile
        private var instance: QuranAudioController? = null

        fun getInstance(): QuranAudioController {
            return instance ?: synchronized(this) {
                instance ?: QuranAudioController().also { instance = it }
            }
        }

        fun formatSleepTimer(seconds: Int): String {
            val safe = seconds.coerceAtLeast(0)
            val mins = safe / 60
            val secs = safe % 60
            return String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
        }

        fun computeActiveAyah(positionMs: Int, durationMs: Int, ayahCount: Int): Int {
            if (durationMs <= 0 || ayahCount <= 0) return 1
            val fraction = (positionMs.toDouble() / durationMs.toDouble()).coerceIn(0.0, 0.9999)
            return ((fraction * ayahCount).toInt() + 1).coerceIn(1, ayahCount)
        }

        /**
         * Estimates active Ayah in whole-Surah MP3 playback weighted by actual Ayah text lengths
         * and opening Bismillah/breath lead-in so highlighting stays synchronized and does not race ahead.
         */
        fun computeWeightedActiveAyah(surahId: Int, positionMs: Int, durationMs: Int, ayahCount: Int): Int {
            if (durationMs <= 0 || ayahCount <= 0) return 1
            val ayat = QuranData.getAyatForSurah(surahId)
            if (ayat.size != ayahCount) {
                return computeActiveAyah(positionMs, durationMs, ayahCount)
            }
            val introLeadMs = when {
                surahId == 1 -> (durationMs * 0.04).toInt().coerceAtMost(1800)
                surahId == 9 -> (durationMs * 0.02).toInt().coerceAtMost(1200)
                else -> (durationMs * 0.05).toInt().coerceAtMost(5500)
            }
            val effectiveDur = (durationMs - introLeadMs).coerceAtLeast(1)
            val effectivePos = (positionMs - introLeadMs).coerceAtLeast(0)
            val progress = (effectivePos.toDouble() / effectiveDur.toDouble()).coerceIn(0.0, 0.9999)

            var totalWeight = 0.0
            val cumulative = DoubleArray(ayat.size)
            for (i in ayat.indices) {
                totalWeight += (ayat[i].text.length.coerceAtLeast(12) + 8).toDouble()
                cumulative[i] = totalWeight
            }
            val targetWeight = progress * totalWeight
            for (i in cumulative.indices) {
                if (targetWeight <= cumulative[i]) {
                    return ayat[i].number
                }
            }
            return ayahCount
        }

        fun computeTargetMsForAyah(ayahNumber: Int, ayahCount: Int, durationMs: Int): Int {
            if (durationMs <= 0 || ayahCount <= 1) return 0
            val clamped = ayahNumber.coerceIn(1, ayahCount)
            val fraction = (clamped - 1).toDouble() / ayahCount.toDouble()
            return (fraction * durationMs).toInt().coerceIn(0, durationMs)
        }
    }
}
