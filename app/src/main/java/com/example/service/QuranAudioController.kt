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
    val currentPositionMs: Int = 0,
    val durationMs: Int = 0,
    val errorMessage: String? = null
)

class QuranAudioController private constructor() {
    private var mediaPlayer: MediaPlayer? = null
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
    }

    fun selectReciter(reciter: Reciter) {
        val wasPlaying = _state.value.isPlaying
        val curSurah = _state.value.currentSurah
        _state.value = _state.value.copy(currentReciter = reciter)
        if (wasPlaying && curSurah != null) {
            playSurah(curSurah, reciter)
        }
    }

    fun playSurah(surah: Surah, reciter: Reciter = _state.value.currentReciter) {
        val url = reciter.getSurahAudioUrl(surah.id)
        _state.value = _state.value.copy(
            currentSurah = surah,
            currentReciter = reciter,
            isLoading = true,
            errorMessage = null,
            currentPositionMs = 0
        )

        stopProgressLoop()
        try {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(url)
                setOnPreparedListener { mp ->
                    mp.start()
                    _state.value = _state.value.copy(
                        isPlaying = true,
                        isLoading = false,
                        durationMs = mp.duration
                    )
                    startProgressLoop()
                }
                setOnCompletionListener {
                    _state.value = _state.value.copy(isPlaying = false, currentPositionMs = 0)
                    stopProgressLoop()
                    playNextSurah()
                }
                setOnErrorListener { _, what, extra ->
                    Log.e("QuranAudio", "Playback error: what=$what, extra=$extra")
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        isLoading = false,
                        errorMessage = "تعذر تشغيل التلاوة. يرجى التحقق من اتصال الإنترنت."
                    )
                    false
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            Log.e("QuranAudio", "Failed to start player", e)
            _state.value = _state.value.copy(
                isPlaying = false,
                isLoading = false,
                errorMessage = "حدث خطأ أثناء تحميل الصوت."
            )
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer
        if (mp != null) {
            if (mp.isPlaying) {
                mp.pause()
                _state.value = _state.value.copy(isPlaying = false)
                stopProgressLoop()
            } else {
                mp.start()
                _state.value = _state.value.copy(isPlaying = true)
                startProgressLoop()
            }
        } else {
            // Start playing first surah or current surah
            val surah = _state.value.currentSurah ?: QuranData.surahs.first()
            playSurah(surah)
        }
    }

    fun seekTo(positionMs: Int) {
        try {
            mediaPlayer?.let { mp ->
                val clamped = positionMs.coerceIn(0, mp.duration.coerceAtLeast(0))
                mp.seekTo(clamped)
                _state.value = _state.value.copy(currentPositionMs = clamped)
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
        try {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        } catch (_: Exception) {}
        mediaPlayer = null
        _state.value = _state.value.copy(isPlaying = false, isLoading = false, currentPositionMs = 0)
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (true) {
                delay(1000)
                mediaPlayer?.let { mp ->
                    if (mp.isPlaying) {
                        _state.value = _state.value.copy(
                            currentPositionMs = mp.currentPosition,
                            durationMs = mp.duration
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
