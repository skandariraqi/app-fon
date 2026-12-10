package com.example.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

private const val TAJWEED_AUDIO_TAG = "TajweedAudioPlayer"

data class TajweedAudioUiState(
    val playingSnippetId: String? = null,
    val isBuffering: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val errorMessage: String? = null
)

/**
 * Audio player for Tajweed examples & Sheikh model recitations.
 * Supports:
 * - Local disk caching in cacheDir/tajweed_ayah_cache (instant offline replay once downloaded)
 * - Adjustable teaching playback speed (0.75x / 0.85x / 1.0x)
 * - Buffering indicator & clear Arabic error reporting
 * - Clean Android AudioFocus handling
 */
class TajweedAudioPlayer private constructor() {
    private var mediaPlayer: MediaPlayer? = null
    private var isPrepared: Boolean = false
    private var loadJob: Job? = null
    private var appContext: Context? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val _playingSnippet = MutableStateFlow<String?>(null)
    val playingSnippet: StateFlow<String?> = _playingSnippet.asStateFlow()

    private val _audioState = MutableStateFlow(TajweedAudioUiState())
    val audioState: StateFlow<TajweedAudioUiState> = _audioState.asStateFlow()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            stop()
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: TajweedAudioPlayer? = null

        fun getInstance(): TajweedAudioPlayer {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: TajweedAudioPlayer().also { INSTANCE = it }
            }
        }

        fun cacheFileNameForUrl(url: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
            val hex = digest.take(12).joinToString("") { "%02x".format(it) }
            return "ayah_$hex.mp3"
        }
    }

    fun attachContext(context: Context) {
        appContext = context.applicationContext
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.65f, 1.25f)
        _audioState.value = _audioState.value.copy(playbackSpeed = clamped)
        val mp = mediaPlayer
        if (mp != null && isPrepared && runCatching { mp.isPlaying }.getOrDefault(false)) {
            applySpeedSafely(mp, clamped)
        }
    }

    fun clearError() {
        if (_audioState.value.errorMessage != null) {
            _audioState.value = _audioState.value.copy(errorMessage = null)
        }
    }

    fun playSnippet(
        snippetId: String,
        audioUrl: String,
        context: Context? = null,
        speed: Float = _audioState.value.playbackSpeed
    ) {
        if (context != null) {
            appContext = context.applicationContext
        }
        val clampedSpeed = speed.coerceIn(0.65f, 1.25f)
        if (_playingSnippet.value == snippetId && (_audioState.value.isBuffering || mediaPlayer?.isPlaying == true)) {
            stop()
            return
        }

        QuranAudioController.getInstance().stop()
        AthanPlayerController.getInstance().stopAthan()
        stop()

        _playingSnippet.value = snippetId
        _audioState.value = TajweedAudioUiState(
            playingSnippetId = snippetId,
            isBuffering = true,
            playbackSpeed = clampedSpeed,
            errorMessage = null
        )

        loadJob = scope.launch {
            val resolvedSource: String = withContext(Dispatchers.IO) {
                resolveCachedOrDownload(audioUrl) ?: audioUrl
            }
            if (_playingSnippet.value != snippetId) return@launch
            startMediaPlayer(snippetId, resolvedSource, clampedSpeed)
        }
    }

    private fun resolveCachedOrDownload(audioUrl: String): String? {
        val ctx = appContext ?: return null
        return try {
            val cacheDir = File(ctx.cacheDir, "tajweed_ayah_cache").apply { mkdirs() }
            val targetFile = File(cacheDir, cacheFileNameForUrl(audioUrl))
            if (targetFile.exists() && targetFile.length() > 2048L) {
                return targetFile.absolutePath
            }
            val conn = (URL(audioUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "SadafAndroidApp/1.2")
            }
            try {
                if (conn.responseCode in 200..299) {
                    val tempFile = File(cacheDir, "${targetFile.name}.tmp")
                    conn.inputStream.use { input ->
                        tempFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    if (tempFile.length() > 2048L) {
                        if (targetFile.exists()) targetFile.delete()
                        tempFile.renameTo(targetFile)
                        targetFile.absolutePath
                    } else {
                        tempFile.delete()
                        null
                    }
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            Log.w(TAJWEED_AUDIO_TAG, "Caching failed; falling back to direct stream: ${e.message}")
            null
        }
    }

    private fun startMediaPlayer(snippetId: String, source: String, speed: Float) {
        requestAudioFocus()
        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(source)
                setOnPreparedListener { mp ->
                    if (_playingSnippet.value != snippetId) {
                        runCatching { mp.release() }
                        return@setOnPreparedListener
                    }
                    isPrepared = true
                    mp.start()
                    if (kotlin.math.abs(speed - 1.0f) > 0.02f) {
                        applySpeedSafely(mp, speed)
                    }
                    _audioState.value = _audioState.value.copy(
                        playingSnippetId = snippetId,
                        isBuffering = false,
                        errorMessage = null
                    )
                }
                setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    if (mediaPlayer === mp) mediaPlayer = null
                    abandonAudioFocus()
                    _playingSnippet.value = null
                    _audioState.value = _audioState.value.copy(
                        playingSnippetId = null,
                        isBuffering = false
                    )
                }
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    if (mediaPlayer === mp) mediaPlayer = null
                    abandonAudioFocus()
                    _playingSnippet.value = null
                    _audioState.value = _audioState.value.copy(
                        playingSnippetId = null,
                        isBuffering = false,
                        errorMessage = "تعذر تشغيل صوت القارئ. تحقق من الاتصال بالإنترنت أو جرّب قارئاً آخر."
                    )
                    true
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            Log.e(TAJWEED_AUDIO_TAG, "Failed to start MediaPlayer", e)
            mediaPlayer = null
            abandonAudioFocus()
            _playingSnippet.value = null
            _audioState.value = _audioState.value.copy(
                playingSnippetId = null,
                isBuffering = false,
                errorMessage = "تعذر تشغيل التلاوة حالياً. يرجى المحاولة مرة أخرى."
            )
        }
    }

    private fun applySpeedSafely(mp: MediaPlayer, speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val params: PlaybackParams = mp.playbackParams
                params.speed = speed
                mp.playbackParams = params
            }
        }
    }

    private fun requestAudioFocus() {
        val ctx = appContext ?: return
        val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusListener)
                .build()
            audioFocusRequest = req
            audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            )
        }
    }

    private fun abandonAudioFocus() {
        val ctx = appContext ?: return
        val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(focusListener)
        }
    }

    fun stop() {
        isPrepared = false
        loadJob?.cancel()
        loadJob = null
        try {
            mediaPlayer?.let {
                try {
                    if (it.isPlaying) it.stop()
                } catch (_: IllegalStateException) {}
                it.release()
            }
        } catch (_: Exception) {}
        mediaPlayer = null
        abandonAudioFocus()
        _playingSnippet.value = null
        _audioState.value = _audioState.value.copy(
            playingSnippetId = null,
            isBuffering = false
        )
    }
}
