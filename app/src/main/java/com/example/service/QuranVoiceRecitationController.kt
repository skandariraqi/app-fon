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
    val speechEngineStalled: Boolean = false,
    val rmsDb: Float = 0f,
    val partialTranscript: String = "",
    val statusMessage: String? = null
)

/**
 * Continuous Arabic Speech Recognition Controller for Maher-style live Quran recitation.
 *
 * Key reliability guarantees:
 * - Tracks [consumedPrefixInCurrentPass] ONLY when the matcher actually consumes/matches words
 *   so an early noisy partial hypothesis never swallows the refined final hypothesis.
 * - Passes all top-N recognition hypotheses on final results so the Quran matcher can pick
 *   the most accurate Quranic phrasing.
 * - Destroys & recreates [SpeechRecognizer] on OEM busy/client/audio/repeated no-match errors
 *   and falls back cleanly from "ar-SA" to "ar" on language errors.
 */
class QuranVoiceRecitationController(
    context: Context,
    private val onTranscriptHypotheses: (hypotheses: List<String>, isFinal: Boolean) -> Boolean
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var shouldKeepListening = false
    private var isRestartScheduled = false
    private var consumedPrefixInCurrentPass: String = ""
    private var consecutiveNoMatchCount = 0
    private var consecutiveErrorCount = 0
    private var hasReceivedAnyTranscript = false
    private var languageTag: String = "ar-SA"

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
         * partial/final hypothesis relative to what was already consumed in the same pass.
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
            consumedPrefixInCurrentPass = ""
            consecutiveErrorCount = 0
            _state.value = _state.value.copy(
                isListening = true,
                statusMessage = "استمع لتلاوتك الآن..."
            )
        }

        override fun onBeginningOfSpeech() {
            consecutiveNoMatchCount = 0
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
            consumedPrefixInCurrentPass = ""
            _state.value = _state.value.copy(rmsDb = 0f)
            if (!shouldKeepListening) return

            consecutiveErrorCount++
            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    shouldKeepListening = false
                    destroyRecognizer()
                    _state.value = _state.value.copy(
                        isListening = false,
                        statusMessage = "يرجى منح إذن الميكروفون للاستماع إلى تلاوتك"
                    )
                }
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    consecutiveNoMatchCount++
                    if (consecutiveNoMatchCount >= 2) {
                        consecutiveNoMatchCount = 0
                        destroyRecognizer()
                        _state.value = _state.value.copy(
                            speechEngineStalled = !hasReceivedAnyTranscript,
                            statusMessage = if (!hasReceivedAnyTranscript) {
                                "محرك الصوت المباشر لم يلتقط كلاماً — يمكنك التبديل للتسميع الذكي الدقيق (AI)"
                            } else {
                                "لم يُلتقط صوت واضح — اقرأ بصوت مسموع وقريب من الميكروفون"
                            }
                        )
                        scheduleRestart(delayMs = 360L)
                    } else {
                        scheduleRestart(delayMs = 200L)
                    }
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                SpeechRecognizer.ERROR_CLIENT,
                SpeechRecognizer.ERROR_AUDIO -> {
                    destroyRecognizer()
                    _state.value = _state.value.copy(
                        speechEngineStalled = consecutiveErrorCount >= 2 && !hasReceivedAnyTranscript,
                        statusMessage = "جاري إعادة تنشيط الميكروفون..."
                    )
                    scheduleRestart(delayMs = 400L)
                }
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> {
                    destroyRecognizer()
                    if (languageTag != "ar") {
                        languageTag = "ar"
                        _state.value = _state.value.copy(
                            statusMessage = "جاري التحويل إلى حزمة التعرف الصوتي العربية العامة..."
                        )
                        scheduleRestart(delayMs = 400L)
                    } else {
                        shouldKeepListening = false
                        _state.value = _state.value.copy(
                            isListening = false,
                            isSpeechAvailable = false,
                            speechEngineStalled = true,
                            statusMessage = "حزمة التعرف الصوتي المباشر للعربية غير متوفرة — تم تفعيل التسميع الذكي (AI)"
                        )
                    }
                }
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                SpeechRecognizer.ERROR_SERVER -> {
                    destroyRecognizer()
                    _state.value = _state.value.copy(
                        speechEngineStalled = !hasReceivedAnyTranscript,
                        statusMessage = "تعذر الاتصال بالتعرف الصوتي المباشر — جرّب التسميع الذكي الدقيق (AI)"
                    )
                    scheduleRestart(delayMs = 950L)
                }
                else -> {
                    destroyRecognizer()
                    if (consecutiveErrorCount >= 3) {
                        _state.value = _state.value.copy(
                            speechEngineStalled = true,
                            statusMessage = "محرك التعرف المباشر لا يستجيب على هذا الجهاز — بدّل للتسميع الذكي (AI)"
                        )
                        scheduleRestart(delayMs = 1200L)
                    } else {
                        scheduleRestart(delayMs = 450L)
                    }
                }
            }
        }

        override fun onResults(results: Bundle?) {
            consecutiveNoMatchCount = 0
            consecutiveErrorCount = 0
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                .orEmpty()

            if (matches.isNotEmpty()) {
                hasReceivedAnyTranscript = true
                val best = matches.first()
                _state.value = _state.value.copy(
                    speechEngineStalled = false,
                    partialTranscript = best,
                    statusMessage = "تم سماع: $best"
                )
                val deltaHypotheses = matches
                    .map { computeTranscriptDelta(consumedPrefixInCurrentPass, it) }
                    .filter { it.isNotBlank() }
                    .distinct()

                if (deltaHypotheses.isNotEmpty()) {
                    onTranscriptHypotheses(deltaHypotheses, true)
                }
            }
            consumedPrefixInCurrentPass = ""
            if (shouldKeepListening) {
                scheduleRestart(delayMs = 160L)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                .orEmpty()
            val partial = matches.firstOrNull().orEmpty()
            if (partial.isNotBlank()) {
                hasReceivedAnyTranscript = true
                consecutiveNoMatchCount = 0
                _state.value = _state.value.copy(
                    speechEngineStalled = false,
                    partialTranscript = partial,
                    statusMessage = "يُسمع الآن: $partial"
                )
                val deltaHypotheses = matches
                    .map { computeTranscriptDelta(consumedPrefixInCurrentPass, it) }
                    .filter { it.isNotBlank() }
                    .distinct()

                if (deltaHypotheses.isNotEmpty()) {
                    // Advance consumedPrefixInCurrentPass ONLY when words actually matched/consumed
                    val consumed = onTranscriptHypotheses(deltaHypotheses, false)
                    if (consumed) {
                        consumedPrefixInCurrentPass = partial
                    }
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
                    speechEngineStalled = true,
                    statusMessage = "التعرف المباشر غير متوفر على الجهاز — استخدم التسميع الذكي الدقيق (AI)"
                )
                return@post
            }

            QuranAudioController.getInstance().stop()
            AthanPlayerController.getInstance().stopAthan()
            TajweedAudioPlayer.getInstance().stop()

            consumedPrefixInCurrentPass = ""
            consecutiveNoMatchCount = 0
            consecutiveErrorCount = 0
            hasReceivedAnyTranscript = false
            shouldKeepListening = true
            _state.value = _state.value.copy(
                isListening = true,
                isSpeechAvailable = true,
                speechEngineStalled = false,
                partialTranscript = "",
                statusMessage = "ابدأ التلاوة الآن..."
            )
            startSingleRecognitionPass()
        }
    }

    fun stopListening() {
        mainHandler.post {
            shouldKeepListening = false
            isRestartScheduled = false
            consumedPrefixInCurrentPass = ""
            consecutiveNoMatchCount = 0
            consecutiveErrorCount = 0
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
        consumedPrefixInCurrentPass = ""
        try {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(recognitionListener)
                }
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 950L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 800L)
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
