package com.example.service

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.example.data.QuranData
import com.example.data.Reciter
import com.example.data.Surah
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AudioPlayerState(
    val currentSurah: Surah? = null,
    val currentReciter: Reciter = QuranData.reciters.first(),
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val isOfflinePlayback: Boolean = false,
    val activeAyahNumber: Int = 0,
    val loopStartAyah: Int = 0,
    val loopEndAyah: Int = 0,
    val loopRepeatTarget: Int = 1,
    val loopCurrentPass: Int = 0,
    val currentPositionMs: Int = 0,
    val durationMs: Int = 0,
    val errorMessage: String? = null
)

class QuranAudioController private constructor() {
    private var mediaPlayer: MediaPlayer? = null
    private var appContext: Context? = null
    private var pendingSeekAyah: Int? = null
    private var activeLoopRange: Triple<Int, Int, Int>? = null // startAyah, endAyah, repeatTarget (99 = infinite)
    private var activeLoopPass: Int = 1
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    companion object {
        @Volatile
        private var INSTANCE: QuranAudioController? = null

        fun getInstance(): QuranAudioController {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: QuranAudioController().also { INSTANCE = it }
            }
        }

        /**
         * Maps playback position proportionally across the Surah's Ayah range (1..ayahCount)
         * for smooth synchronized highlighting and tap-to-seek navigation.
         */
        fun computeActiveAyah(currentPositionMs: Int, durationMs: Int, ayahCount: Int): Int {
            if (ayahCount <= 0 || durationMs <= 0) return 0
            val fraction = (currentPositionMs.toDouble() / durationMs.toDouble()).coerceIn(0.0, 0.9999)
            return (fraction * ayahCount).toInt().coerceIn(0, ayahCount - 1) + 1
        }

        fun computeTargetMsForAyah(ayahNumber: Int, ayahCount: Int, durationMs: Int): Int {
            if (ayahCount <= 0 || durationMs <= 0) return 0
            val clampedAyah = ayahNumber.coerceIn(1, ayahCount)
            val fraction = (clampedAyah - 1).toDouble() / ayahCount.toDouble()
            return (fraction * durationMs).toInt().coerceIn(0, (durationMs - 500).coerceAtLeast(0))
        }
    }

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun selectReciter(reciter: Reciter) {
        val wasPlaying = _state.value.isPlaying
        val curSurah = _state.value.currentSurah
        _state.value = _state.value.copy(currentReciter = reciter)
        if (wasPlaying && curSurah != null) {
            playSurah(curSurah, reciter)
        }
    }

    fun playSurah(
        surah: Surah,
        reciter: Reciter = _state.value.currentReciter,
        context: Context? = null
    ) {
        // Stop competing players so audio does not overlap
        AthanPlayerController.getInstance().stopAthan()
        TajweedAudioPlayer.getInstance().stop()

        val resolvedCtx = context?.applicationContext ?: appContext
        val localFile = resolvedCtx?.let {
            OfflineStorageManager.getLocalSurahAudioFile(it, reciter.id, surah.id)
        }
        val dataSource = localFile?.absolutePath ?: reciter.getSurahAudioUrl(surah.id)
        val offline = localFile != null

        _state.value = _state.value.copy(
            currentSurah = surah,
            currentReciter = reciter,
            isLoading = true,
            isOfflinePlayback = offline,
            activeAyahNumber = pendingSeekAyah ?: 1,
            errorMessage = null,
            currentPositionMs = 0
        )

        stopProgressLoop()
        try {
            mediaPlayer?.release()
            mediaPlayer = null
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(dataSource)
                setOnPreparedListener { mp ->
                    val dur = mp.duration.coerceAtLeast(0)
                    val pendingAyah = pendingSeekAyah
                    pendingSeekAyah = null
                    var startPos = 0
                    if (pendingAyah != null && dur > 0) {
                        startPos = computeTargetMsForAyah(pendingAyah, surah.ayahCount, dur)
                        try {
                            mp.seekTo(startPos)
                        } catch (_: Exception) {}
                    }
                    mp.start()
                    _state.value = _state.value.copy(
                        isPlaying = true,
                        isLoading = false,
                        isOfflinePlayback = offline,
                        durationMs = dur,
                        currentPositionMs = startPos,
                        activeAyahNumber = computeActiveAyah(startPos, dur, surah.ayahCount)
                    )
                    startProgressLoop()
                }
                setOnCompletionListener {
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        currentPositionMs = 0,
                        activeAyahNumber = 0
                    )
                    stopProgressLoop()
                    playNextSurah()
                }
                setOnErrorListener { mp, what, extra ->
                    Log.e("QuranAudio", "Playback error ($dataSource): what=$what, extra=$extra")
                    stopProgressLoop()
                    try {
                        mp.release()
                    } catch (_: Exception) {}
                    if (mediaPlayer === mp) {
                        mediaPlayer = null
                    }
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        isLoading = false,
                        isOfflinePlayback = false,
                        activeAyahNumber = 0,
                        errorMessage = "تعذر تشغيل التلاوة. يرجى التحقق من اتصال الإنترنت أو تجربة قارئ آخر."
                    )
                    true
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            Log.e("QuranAudio", "Failed to start player", e)
            mediaPlayer = null
            _state.value = _state.value.copy(
                isPlaying = false,
                isLoading = false,
                isOfflinePlayback = false,
                activeAyahNumber = 0,
                errorMessage = "حدث خطأ أثناء تحميل الصوت."
            )
        }
    }

    fun seekToAyah(surah: Surah, ayahNumber: Int) {
        clearAyahRangeLoop()
        val current = _state.value
        val mp = mediaPlayer
        if (current.currentSurah?.id == surah.id && mp != null && current.durationMs > 0) {
            val targetMs = computeTargetMsForAyah(ayahNumber, surah.ayahCount, current.durationMs)
            seekTo(targetMs)
            _state.value = _state.value.copy(activeAyahNumber = ayahNumber.coerceIn(1, surah.ayahCount))
            if (!current.isPlaying) {
                togglePlayPause()
            }
        } else {
            pendingSeekAyah = ayahNumber.coerceIn(1, surah.ayahCount)
            playSurah(surah)
        }
    }

    /**
     * Loops recitation strictly between [startAyah]..[endAyah] for [repeatTarget] passes (99 = infinite)
     * to power the Hifz Memorization Studio.
     */
    fun playAyahRangeLoop(surah: Surah, startAyah: Int, endAyah: Int, repeatTarget: Int = 3) {
        val from = startAyah.coerceIn(1, surah.ayahCount)
        val to = endAyah.coerceIn(from, surah.ayahCount)
        val repeats = repeatTarget.coerceIn(1, 99)
        activeLoopRange = Triple(from, to, repeats)
        activeLoopPass = 1
        _state.value = _state.value.copy(
            loopStartAyah = from,
            loopEndAyah = to,
            loopRepeatTarget = repeats,
            loopCurrentPass = 1
        )

        val current = _state.value
        val mp = mediaPlayer
        if (current.currentSurah?.id == surah.id && mp != null && current.durationMs > 0) {
            val startMs = computeTargetMsForAyah(from, surah.ayahCount, current.durationMs)
            seekTo(startMs)
            if (!current.isPlaying) {
                togglePlayPause()
            }
        } else {
            pendingSeekAyah = from
            playSurah(surah)
        }
    }

    fun clearAyahRangeLoop() {
        activeLoopRange = null
        activeLoopPass = 1
        _state.value = _state.value.copy(
            loopStartAyah = 0,
            loopEndAyah = 0,
            loopRepeatTarget = 1,
            loopCurrentPass = 0
        )
    }

    fun togglePlayPause() {
        if (_state.value.isLoading) return
        val mp = mediaPlayer
        if (mp != null) {
            try {
                if (mp.isPlaying) {
                    mp.pause()
                    _state.value = _state.value.copy(isPlaying = false)
                    stopProgressLoop()
                } else {
                    AthanPlayerController.getInstance().stopAthan()
                    TajweedAudioPlayer.getInstance().stop()
                    mp.start()
                    _state.value = _state.value.copy(isPlaying = true)
                    startProgressLoop()
                }
            } catch (e: IllegalStateException) {
                Log.e("QuranAudio", "Illegal state on togglePlayPause", e)
                val surah = _state.value.currentSurah ?: QuranData.surahs.first()
                playSurah(surah)
            }
        } else {
            val surah = _state.value.currentSurah ?: QuranData.surahs.first()
            playSurah(surah)
        }
    }

    fun seekTo(positionMs: Int) {
        try {
            mediaPlayer?.let { mp ->
                val dur = mp.duration.coerceAtLeast(0)
                val clamped = positionMs.coerceIn(0, dur)
                mp.seekTo(clamped)
                val count = _state.value.currentSurah?.ayahCount ?: 0
                _state.value = _state.value.copy(
                    currentPositionMs = clamped,
                    activeAyahNumber = computeActiveAyah(clamped, dur, count)
                )
            }
        } catch (_: Exception) {}
    }

    fun seekForward10s() {
        val target = _state.value.currentPositionMs + 10_000
        seekTo(target)
    }

    fun seekBackward10s() {
        val target = (_state.value.currentPositionMs - 10_000).coerceAtLeast(0)
        seekTo(target)
    }

    fun playNextSurah() {
        val current = _state.value.currentSurah ?: return
        val nextIndex = (current.id % 114)
        val nextSurah = QuranData.surahs[nextIndex]
        playSurah(nextSurah)
    }

    fun playPreviousSurah() {
        val current = _state.value.currentSurah ?: return
        val prevIndex = if (current.id > 1) current.id - 2 else 113
        val prevSurah = QuranData.surahs[prevIndex]
        playSurah(prevSurah)
    }

    fun stop() {
        stopProgressLoop()
        pendingSeekAyah = null
        activeLoopRange = null
        activeLoopPass = 1
        try {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        } catch (_: Exception) {}
        mediaPlayer = null
        _state.value = _state.value.copy(
            isPlaying = false,
            isLoading = false,
            isOfflinePlayback = false,
            activeAyahNumber = 0,
            loopStartAyah = 0,
            loopEndAyah = 0,
            loopCurrentPass = 0,
            currentPositionMs = 0
        )
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (true) {
                delay(450)
                mediaPlayer?.let { mp ->
                    if (mp.isPlaying) {
                        val pos = mp.currentPosition
                        val dur = mp.duration.coerceAtLeast(0)
                        val curSurah = _state.value.currentSurah
                        val ayahCount = curSurah?.ayahCount ?: 0
                        val activeAyah = computeActiveAyah(pos, dur, ayahCount)

                        val loop = activeLoopRange
                        if (loop != null && curSurah != null && dur > 0) {
                            val (fromAyah, toAyah, repeatTarget) = loop
                            val endMs = if (toAyah >= ayahCount) {
                                (dur - 400).coerceAtLeast(0)
                            } else {
                                computeTargetMsForAyah(toAyah + 1, ayahCount, dur)
                            }
                            if (pos >= endMs) {
                                if (repeatTarget == 99 || activeLoopPass < repeatTarget) {
                                    activeLoopPass += 1
                                    val startMs = computeTargetMsForAyah(fromAyah, ayahCount, dur)
                                    try {
                                        mp.seekTo(startMs)
                                    } catch (_: Exception) {}
                                    _state.value = _state.value.copy(
                                        currentPositionMs = startMs,
                                        durationMs = dur,
                                        activeAyahNumber = fromAyah,
                                        loopCurrentPass = activeLoopPass
                                    )
                                    return@let
                                } else {
                                    // Completed all requested loop passes
                                    try { mp.pause() } catch (_: Exception) {}
                                    clearAyahRangeLoop()
                                    _state.value = _state.value.copy(isPlaying = false)
                                    stopProgressLoop()
                                    return@let
                                }
                            }
                        }

                        _state.value = _state.value.copy(
                            currentPositionMs = pos,
                            durationMs = dur,
                            activeAyahNumber = activeAyah
                        )
                    }
                }
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }
}
