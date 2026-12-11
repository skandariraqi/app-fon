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

data class TajweedLocalSpeechState(
    val isListening: Boolean = false,
    val isAvailable: Boolean = true,
    val amplitude: Float = 0f,
    val partialTranscript: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

/**
 * Single-Ayah Arabic SpeechRecognizer controller for on-device local Tajweed Coach evaluation.
 *
 * Captures the reciter's real spoken Arabic recitation via Android's built-in [SpeechRecognizer]
 * (`ar-SA` with automatic fallback to `ar`), streams live partial text + microphone RMS amplitude,
 * and delivers the top recognition hypotheses when the reciter finishes or taps Stop.
 */
class TajweedLocalSpeechController(
    context: Context,
    private val onHypothesesReady: (List<String>) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var languageTag: String = "ar-SA"
    private var activeSession = false
    private var lastPartialHypotheses: List<String> = emptyList()
    private var manualStopPending = false

    private val _state = MutableStateFlow(
        TajweedLocalSpeechState(
            isAvailable = runCatching {
                SpeechRecognizer.isRecognitionAvailable(appContext)
            }.getOrDefault(false)
        )
    )
    val state: StateFlow<TajweedLocalSpeechState> = _state.asStateFlow()

    private val manualStopFallbackRunnable = Runnable {
        if (manualStopPending) {
            manualStopPending = false
            activeSession = false
            val captured = lastPartialHypotheses
            lastPartialHypotheses = emptyList()
            destroyRecognizer()
            _state.value = _state.value.copy(
                isListening = false,
                amplitude = 0f,
                statusMessage = null
            )
            onHypothesesReady(captured)
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            if (!activeSession) return
            _state.value = _state.value.copy(
                isListening = true,
                errorMessage = null,
                statusMessage = "اقرأ الآية الآن بصوت واضح (تقييم محلي فوري)..."
            )
        }

        override fun onBeginningOfSpeech() {
            if (!activeSession) return
            _state.value = _state.value.copy(
                isListening = true,
                statusMessage = "جاري الاستماع لقراءتك..."
            )
        }

        override fun onRmsChanged(rmsdB: Float) {
            if (!activeSession) return
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _state.value = _state.value.copy(amplitude = normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _state.value = _state.value.copy(
                amplitude = 0f,
                statusMessage = "جاري مطابقة الكلمات..."
            )
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (!activeSession) return
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                .orEmpty()
            if (matches.isNotEmpty()) {
                lastPartialHypotheses = matches
                _state.value = _state.value.copy(
                    partialTranscript = matches.first(),
                    statusMessage = "يُسمع الآن: ${matches.first()}"
                )
            }
        }

        override fun onResults(results: Bundle?) {
            mainHandler.removeCallbacks(manualStopFallbackRunnable)
            val wasActive = activeSession || manualStopPending
            activeSession = false
            manualStopPending = false

            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                .orEmpty()
            val finalHypotheses = if (matches.isNotEmpty()) matches else lastPartialHypotheses
            lastPartialHypotheses = emptyList()
            destroyRecognizer()

            _state.value = _state.value.copy(
                isListening = false,
                amplitude = 0f,
                partialTranscript = finalHypotheses.firstOrNull().orEmpty(),
                statusMessage = null,
                errorMessage = null
            )
            if (wasActive) {
                onHypothesesReady(finalHypotheses)
            }
        }

        override fun onError(error: Int) {
            mainHandler.removeCallbacks(manualStopFallbackRunnable)
            if (!activeSession && !manualStopPending) return

            // If user already spoke partial words before an end-of-utterance error, evaluate them.
            if (lastPartialHypotheses.isNotEmpty() &&
                (manualStopPending || error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
            ) {
                val captured = lastPartialHypotheses
                lastPartialHypotheses = emptyList()
                activeSession = false
                manualStopPending = false
                destroyRecognizer()
                _state.value = _state.value.copy(
                    isListening = false,
                    amplitude = 0f,
                    statusMessage = null,
                    errorMessage = null
                )
                onHypothesesReady(captured)
                return
            }

            // Fallback once from ar-SA to generic ar if the regional pack isn't installed
            if ((error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE) && languageTag != "ar"
            ) {
                languageTag = "ar"
                destroyRecognizer()
                startPassInternal()
                return
            }

            activeSession = false
            manualStopPending = false
            lastPartialHypotheses = emptyList()
            destroyRecognizer()

            val msg = when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                    "يرجى منح إذن الميكروفون للاستماع إلى تلاوتك."
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    "لم يُلتقط نطق واضح للآية. قرّب الميكروفون واقرأ بصوت مسموع ثم أعد المحاولة."
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                    "حزمة التعرف الصوتي للغة العربية غير مثبتة على هذا الجهاز."
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "تعذر الوصول لمحرك التعرف الصوتي على الجهاز. تحقق من الاتصال أو فعّل حزمة العربية دون اتصال."
                else ->
                    "تعذر تشغيل التعرف الصوتي المحلي (رمز $error). أعد المحاولة."
            }
            _state.value = _state.value.copy(
                isListening = false,
                amplitude = 0f,
                statusMessage = null,
                errorMessage = msg
            )
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    fun startListening() {
        mainHandler.post {
            val available = runCatching {
                SpeechRecognizer.isRecognitionAvailable(appContext)
            }.getOrDefault(false)
            if (!available) {
                _state.value = _state.value.copy(
                    isListening = false,
                    isAvailable = false,
                    errorMessage = "خدمة التعرف على الكلام (SpeechRecognizer) غير متوفرة على هذا الجهاز."
                )
                return@post
            }

            QuranAudioController.getInstance().stop()
            AthanPlayerController.getInstance().stopAthan()
            TajweedAudioPlayer.getInstance().stop()

            mainHandler.removeCallbacks(manualStopFallbackRunnable)
            destroyRecognizer()
            lastPartialHypotheses = emptyList()
            manualStopPending = false
            activeSession = true
            _state.value = _state.value.copy(
                isListening = true,
                isAvailable = true,
                amplitude = 0f,
                partialTranscript = "",
                statusMessage = "جاري تجهيز الميكروفون المحلي...",
                errorMessage = null
            )
            startPassInternal()
        }
    }

    fun stopAndEvaluate() {
        mainHandler.post {
            if (!activeSession) return@post
            manualStopPending = true
            _state.value = _state.value.copy(
                amplitude = 0f,
                statusMessage = "جاري إنهاء الاستماع ومطابقة الآية..."
            )
            runCatching { speechRecognizer?.stopListening() }
            mainHandler.removeCallbacks(manualStopFallbackRunnable)
            mainHandler.postDelayed(manualStopFallbackRunnable, 1100L)
        }
    }

    fun cancel() {
        mainHandler.post {
            mainHandler.removeCallbacks(manualStopFallbackRunnable)
            activeSession = false
            manualStopPending = false
            lastPartialHypotheses = emptyList()
            destroyRecognizer()
            _state.value = _state.value.copy(
                isListening = false,
                amplitude = 0f,
                partialTranscript = "",
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    fun release() {
        cancel()
    }

    private fun startPassInternal() {
        try {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                setRecognitionListener(listener)
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1000L)
            }
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            activeSession = false
            destroyRecognizer()
            _state.value = _state.value.copy(
                isListening = false,
                amplitude = 0f,
                statusMessage = null,
                errorMessage = "تعذر تشغيل الميكروفون المحلي: ${e.message ?: "خطأ غير متوقع"}"
            )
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
