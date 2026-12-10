package com.example.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VoiceRecitationListenerState(
    val isListening: Boolean = false,
    val isSpeechAvailable: Boolean = true,
    val rmsDb: Float = 0f,
    val partialTranscript: String = "",
    val statusMessage: String? = null
)

/**
 * Continuous On-Device Arabic Speech Recognition Controller for Maher-style live Quran recitation.
 * Automatically restarts listening cleanly between pauses and emits ONLY newly recognized delta
 * words within each utterance pass so repeated words inside an Ayah never double-match.
 */
class QuranVoiceRecitationController(
    context: Context,
    private val onTranscript: (transcript: String, isFinal: Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var shouldKeepListening = false
    private var isRestartScheduled = false
    private var emittedPrefixInCurrentPass: String = ""

    private val _state = MutableStateFlow(
        VoiceRecitationListenerState(
            isSpeechAvailable = runCatching {
                SpeechRecognizer.isRecognitionAvailable(appContext)
            }.getOrDefault(false)
        )
    )
    val state: StateFlow<VoiceRecitationListenerState> = _state.asStateFlow()

    companion object {
        /**
         * Extracts only the newly appended suffix words from a cumulative SpeechRecognizer
         * partial/final hypothesis relative to what was already emitted in the same pass.
         * Prevents repeated Quranic words (e.g. "الله", "لا", "ربكما") from re-triggering alignment.
         */
        fun computeTranscriptDelta(
            previousCumulative: String,
            currentCumulative: String
        ): String {
            val currentWords = currentCumulative.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (currentWords.isEmpty()) return ""
            val prevWords = previousCumulative.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (prevWords.isEmpty()) return currentWords.joinToString(" ")

            // Find longest normalized prefix shared between previous and current hypothesis
            val maxShared = minOf(prevWords.size, currentWords.size)
            var commonCount = 0
            while (commonCount < maxShared) {
                val pNorm = QuranRecitationMatcher.normalizeWord(prevWords[commonCount])
                val cNorm = QuranRecitationMatcher.normalizeWord(currentWords[commonCount])
                if (pNorm == cNorm || QuranRecitationMatcher.wordsMatch(pNorm, cNorm)) {
                    commonCount++
                } else {
                    break
                }
            }
            if (commonCount >= currentWords.size) return ""
            return currentWords.subList(commonCount, currentWords.size).joinToString(" ")
        }
    }

    private val restartRunnable = Runnable {
        isRestartScheduled = false
        if (shouldKeepListening) {
            startSingleRecognitionPass()
        }
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            emittedPrefixInCurrentPass = ""
            _state.value = _state.value.copy(
                isListening = true,
                statusMessage = "استمع لتلاوتك الآن..."
            )
        }

        override fun onBeginningOfSpeech() {
            _state.value = _state.value.copy(
                isListening = true,
                statusMessage = "جاري متابعة التلاوة..."
            )
        }

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _state.value = _state.value.copy(rmsDb = normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _state.value = _state.value.copy(rmsDb = 0f)
        }

        override fun onError(error: Int) {
            emittedPrefixInCurrentPass = ""
            _state.value = _state.value.copy(rmsDb = 0f)
            if (!shouldKeepListening) return

            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    shouldKeepListening = false
                    _state.value = _state.value.copy(
                        isListening = false,
                        statusMessage = "يرجى منح إذن الميكروفون للاستماع إلى تلاوتك"
                    )
                }
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    scheduleRestart(delayMs = 260L)
                }
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                    _state.value = _state.value.copy(
                        statusMessage = "جاري إعادة محاولة التعرف الصوتي (تحقق من الإنترنت أو حزمة العربية على الجهاز)"
                    )
                    scheduleRestart(delayMs = 900L)
                }
                else -> {
                    scheduleRestart(delayMs = 500L)
                }
            }
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = matches?.firstOrNull().orEmpty().trim()
            if (best.isNotBlank()) {
                val delta = computeTranscriptDelta(emittedPrefixInCurrentPass, best)
                _state.value = _state.value.copy(partialTranscript = best)
                if (delta.isNotBlank()) {
                    onTranscript(delta, true)
                }
            }
            emittedPrefixInCurrentPass = ""
            if (shouldKeepListening) {
                scheduleRestart(delayMs = 220L)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val partial = matches?.firstOrNull().orEmpty().trim()
            if (partial.isNotBlank()) {
                val delta = computeTranscriptDelta(emittedPrefixInCurrentPass, partial)
                _state.value = _state.value.copy(partialTranscript = partial)
                if (delta.isNotBlank()) {
                    emittedPrefixInCurrentPass = partial
                    onTranscript(delta, false)
                }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    fun startListening() {
        mainHandler.post {
            val available = runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)
            if (!available) {
                _state.value = _state.value.copy(
                    isListening = false,
                    isSpeechAvailable = false,
                    statusMessage = "خدمة التعرف الصوتي (Google Speech) غير مفعلة على هذا الجهاز — يمكنك النقر على الكلمات للكشف اليدوي"
                )
                return@post
            }

            QuranAudioController.getInstance().stop()
            AthanPlayerController.getInstance().stopAthan()
            TajweedAudioPlayer.getInstance().stop()

            emittedPrefixInCurrentPass = ""
            shouldKeepListening = true
            _state.value = _state.value.copy(
                isListening = true,
                isSpeechAvailable = true,
                statusMessage = "ابدأ التلاوة الآن..."
            )
            startSingleRecognitionPass()
        }
    }

    fun stopListening() {
        mainHandler.post {
            shouldKeepListening = false
            isRestartScheduled = false
            emittedPrefixInCurrentPass = ""
            mainHandler.removeCallbacks(restartRunnable)
            destroyRecognizer()
            _state.value = _state.value.copy(
                isListening = false,
                rmsDb = 0f,
                statusMessage = null
            )
        }
    }

    fun release() {
        stopListening()
    }

    private fun scheduleRestart(delayMs: Long) {
        if (!shouldKeepListening || isRestartScheduled) return
        isRestartScheduled = true
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    private fun startSingleRecognitionPass() {
        if (!shouldKeepListening) return
        emittedPrefixInCurrentPass = ""
        try {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(recognitionListener)
                }
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-SA")
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1500L)
            }
            speechRecognizer?.startListening(intent)
        } catch (_: Exception) {
            destroyRecognizer()
            scheduleRestart(delayMs = 600L)
        }
    }

    private fun destroyRecognizer() {
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }
}
