package com.example.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

private const val RECORDER_TAG = "TajweedAudioRecorder"

data class TajweedRecorderState(
    val isRecording: Boolean = false,
    val isPlayingBackOwnVoice: Boolean = false,
    val amplitude: Float = 0f,
    val elapsedSeconds: Int = 0,
    val maxDurationSeconds: Int = 45,
    val hasRecordedClip: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Records the user's Quran recitation to a compact 16 kHz mono AAC ADTS file (`audio/aac`)
 * for Gemini multimodal Tajweed evaluation and self-comparison playback.
 * Uses `AAC_ADTS` instead of `MPEG_4` so short clips always produce valid, Gemini-supported
 * `audio/aac` frames without MP4 container `moov` atom corruption.
 */
class TajweedAudioRecorder(
    context: Context,
    private val onMaxDurationReached: ((ByteArray) -> Unit)? = null
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private var recorder: MediaRecorder? = null
    private var playbackPlayer: MediaPlayer? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var meterJob: Job? = null
    private var currentOutputFile: File? = null

    private val _state = MutableStateFlow(TajweedRecorderState())
    val state: StateFlow<TajweedRecorderState> = _state.asStateFlow()

    fun startRecording(): Boolean {
        stopPlayback()
        QuranAudioController.getInstance().stop()
        TajweedAudioPlayer.getInstance().stop()
        AthanPlayerController.getInstance().stopAthan()

        stopRecordingInternal(discard = true)

        return try {
            val outFile = File(appContext.cacheDir, "tajweed_coach_attempt.aac")
            if (outFile.exists()) outFile.delete()
            currentOutputFile = outFile

            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.AAC_ADTS)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(16_000)
                setAudioEncodingBitRate(64_000)
                setAudioChannels(1)
                setMaxDuration(45_000)
                setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                        scope.launch {
                            val bytes = stopRecordingAndGetAudioBytes()
                            if (bytes != null) {
                                onMaxDurationReached?.invoke(bytes)
                            }
                        }
                    }
                }
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = mr
            _state.value = TajweedRecorderState(
                isRecording = true,
                isPlayingBackOwnVoice = false,
                amplitude = 0.08f,
                elapsedSeconds = 0,
                maxDurationSeconds = 45,
                hasRecordedClip = false,
                errorMessage = null
            )

            val startMs = System.currentTimeMillis()
            meterJob?.cancel()
            meterJob = scope.launch {
                while (isActive && _state.value.isRecording) {
                    val rawAmp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    val normalized = (rawAmp / 18_000f).coerceIn(0.05f, 1.0f)
                    val secs = ((System.currentTimeMillis() - startMs) / 1000L).toInt()
                    _state.value = _state.value.copy(
                        amplitude = normalized,
                        elapsedSeconds = secs
                    )
                    delay(120L)
                }
            }
            true
        } catch (e: Exception) {
            Log.e(RECORDER_TAG, "Failed to start audio recording", e)
            stopRecordingInternal(discard = true)
            _state.value = _state.value.copy(
                isRecording = false,
                errorMessage = "تعذر تشغيل الميكروفون للتسجيل. تأكد من عدم استخدامه في تطبيق آخر."
            )
            false
        }
    }

    /**
     * Stops recording and returns the captured audio bytes (`audio/aac`) or null if too short/failed.
     */
    fun stopRecordingAndGetAudioBytes(): ByteArray? {
        meterJob?.cancel()
        meterJob = null

        val wasRecording = _state.value.isRecording
        if (!wasRecording && recorder == null) return null

        val outFile = currentOutputFile
        try {
            recorder?.stop()
        } catch (e: Exception) {
            Log.w(RECORDER_TAG, "MediaRecorder stop threw (recording may be very short)", e)
        } finally {
            runCatching { recorder?.release() }
            recorder = null
        }

        val bytes = if (outFile != null && outFile.exists() && outFile.length() > 1536L) {
            runCatching { outFile.readBytes() }.getOrNull()
        } else {
            null
        }

        _state.value = _state.value.copy(
            isRecording = false,
            amplitude = 0f,
            hasRecordedClip = bytes != null,
            errorMessage = if (bytes == null) "التسجيل قصير جداً، اضغط الميكروفون واقرأ الآية بصوت واضح." else null
        )
        return bytes
    }

    private fun stopRecordingInternal(discard: Boolean) {
        meterJob?.cancel()
        meterJob = null
        try {
            recorder?.stop()
        } catch (_: Exception) {
        } finally {
            runCatching { recorder?.release() }
            recorder = null
        }
        if (discard) {
            runCatching { currentOutputFile?.delete() }
        }
    }

    fun togglePlaybackOwnRecording() {
        if (_state.value.isPlayingBackOwnVoice) {
            stopPlayback()
            return
        }
        val file = currentOutputFile
        if (file == null || !file.exists() || file.length() <= 1536L) return

        TajweedAudioPlayer.getInstance().stop()
        QuranAudioController.getInstance().stop()
        stopPlayback()
        requestPlaybackFocus()

        try {
            _state.value = _state.value.copy(isPlayingBackOwnVoice = true)
            playbackPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    if (playbackPlayer === mp) playbackPlayer = null
                    abandonPlaybackFocus()
                    _state.value = _state.value.copy(isPlayingBackOwnVoice = false)
                }
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    if (playbackPlayer === mp) playbackPlayer = null
                    abandonPlaybackFocus()
                    _state.value = _state.value.copy(isPlayingBackOwnVoice = false)
                    true
                }
                prepare()
                start()
            }
        } catch (e: Exception) {
            Log.e(RECORDER_TAG, "Failed to play back own voice recording", e)
            stopPlayback()
        }
    }

    private fun requestPlaybackFocus() {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .build()
            audioFocusRequest = req
            audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        }
    }

    private fun abandonPlaybackFocus() {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
        }
    }

    fun stopPlayback() {
        runCatching {
            playbackPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        playbackPlayer = null
        abandonPlaybackFocus()
        if (_state.value.isPlayingBackOwnVoice) {
            _state.value = _state.value.copy(isPlayingBackOwnVoice = false)
        }
    }

    fun clearClip() {
        stopPlayback()
        stopRecordingInternal(discard = true)
        _state.value = TajweedRecorderState()
    }

    fun release() {
        stopPlayback()
        stopRecordingInternal(discard = true)
        scope.cancel()
    }
}
