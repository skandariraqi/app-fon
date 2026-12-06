package com.example.service

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class LibraryTtsState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val isPaused: Boolean = false,
    val currentItemId: String? = null,
    val currentTitle: String = "",
    val speechRate: Float = 1.0f,
    val currentChunkIndex: Int = 0,
    val totalChunks: Int = 0,
    val errorMessage: String? = null
)

/**
 * Offline Arabic Audio Reader (القارئ الصوتي للمكتبة) backed by Android TextToSpeech.
 * Safely splits long Islamic lessons into clean sentence chunks with Play/Pause/Stop and speed controls.
 */
class LibraryTtsController private constructor(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null

    private val _state = MutableStateFlow(LibraryTtsState())
    val state: StateFlow<LibraryTtsState> = _state.asStateFlow()

    private var activeChunks: List<String> = emptyList()
    private var activeIndex: Int = 0
    private var pendingSpeak: Triple<String, String, String>? = null

    init {
        initEngine()
    }

    private fun initEngine() {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts
                    if (engine != null) {
                        val arabicLocale = Locale("ar")
                        val langRes = engine.setLanguage(arabicLocale)
                        if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                            engine.setLanguage(Locale.getDefault())
                        }
                        engine.setSpeechRate(_state.value.speechRate)
                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                _state.value = _state.value.copy(
                                    isSpeaking = true,
                                    isPaused = false,
                                    errorMessage = null
                                )
                            }

                            override fun onDone(utteranceId: String?) {
                                val nextIdx = activeIndex + 1
                                if (nextIdx < activeChunks.size && !_state.value.isPaused) {
                                    activeIndex = nextIdx
                                    speakChunkAt(nextIdx)
                                } else if (!_state.value.isPaused) {
                                    _state.value = _state.value.copy(
                                        isSpeaking = false,
                                        isPaused = false,
                                        currentItemId = null,
                                        currentTitle = "",
                                        currentChunkIndex = 0,
                                        totalChunks = 0
                                    )
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                _state.value = _state.value.copy(
                                    isSpeaking = false,
                                    isPaused = false,
                                    errorMessage = "تعذر تشغيل القارئ الصوتي على هذا الجهاز"
                                )
                            }
                        })
                        _state.value = _state.value.copy(isReady = true, errorMessage = null)
                        pendingSpeak?.let { (id, title, body) ->
                            pendingSpeak = null
                            speak(id, title, body)
                        }
                    }
                } else {
                    _state.value = _state.value.copy(
                        isReady = false,
                        errorMessage = "محرك القراءة الصوتية غير مفعّل في إعدادات الجهاز"
                    )
                }
            }
        } catch (_: Throwable) {
            _state.value = _state.value.copy(
                isReady = false,
                errorMessage = "تعذر تهيئة القارئ الصوتي"
            )
        }
    }

    fun toggleSpeak(itemId: String, title: String, fullText: String) {
        val current = _state.value
        if (current.currentItemId == itemId && (current.isSpeaking || current.isPaused)) {
            stop()
        } else {
            speak(itemId, title, fullText)
        }
    }

    fun speak(itemId: String, title: String, fullText: String) {
        if (!_state.value.isReady) {
            pendingSpeak = Triple(itemId, title, fullText)
            if (tts == null) initEngine()
            return
        }
        val cleaned = sanitizeForSpeech("$title. $fullText")
        activeChunks = splitTextForTts(cleaned)
        activeIndex = 0
        if (activeChunks.isEmpty()) return

        _state.value = _state.value.copy(
            currentItemId = itemId,
            currentTitle = title,
            isSpeaking = true,
            isPaused = false,
            currentChunkIndex = 1,
            totalChunks = activeChunks.size,
            errorMessage = null
        )
        speakChunkAt(0)
    }

    private fun speakChunkAt(index: Int) {
        val engine = tts ?: return
        val chunk = activeChunks.getOrNull(index) ?: return
        _state.value = _state.value.copy(
            currentChunkIndex = index + 1,
            totalChunks = activeChunks.size,
            isSpeaking = true,
            isPaused = false
        )
        val params = Bundle()
        engine.setSpeechRate(_state.value.speechRate)
        engine.speak(chunk, TextToSpeech.QUEUE_FLUSH, params, "lib_tts_${index}_${System.currentTimeMillis()}")
    }

    fun pauseOrResume() {
        val current = _state.value
        if (current.currentItemId == null || activeChunks.isEmpty()) return
        if (current.isSpeaking && !current.isPaused) {
            _state.value = current.copy(isSpeaking = false, isPaused = true)
            try {
                tts?.stop()
            } catch (_: Throwable) {}
        } else {
            speakChunkAt(activeIndex.coerceIn(0, activeChunks.lastIndex))
        }
    }

    fun cycleSpeed() {
        val speeds = listOf(0.8f, 1.0f, 1.25f, 1.5f)
        val current = _state.value.speechRate
        val next = speeds.firstOrNull { it > current + 0.05f } ?: speeds.first()
        setSpeed(next)
    }

    fun setSpeed(rate: Float) {
        val clamped = rate.coerceIn(0.6f, 2.0f)
        _state.value = _state.value.copy(speechRate = clamped)
        try {
            tts?.setSpeechRate(clamped)
            if (_state.value.isSpeaking && activeChunks.isNotEmpty()) {
                speakChunkAt(activeIndex.coerceIn(0, activeChunks.lastIndex))
            }
        } catch (_: Throwable) {}
    }

    fun stop() {
        pendingSpeak = null
        activeChunks = emptyList()
        activeIndex = 0
        try {
            tts?.stop()
        } catch (_: Throwable) {}
        _state.value = _state.value.copy(
            isSpeaking = false,
            isPaused = false,
            currentItemId = null,
            currentTitle = "",
            currentChunkIndex = 0,
            totalChunks = 0
        )
    }

    private fun shutdown() {
        stop()
        try {
            tts?.shutdown()
        } catch (_: Throwable) {}
        tts = null
    }

    companion object {
        @Volatile
        private var instance: LibraryTtsController? = null

        fun getInstance(context: Context): LibraryTtsController {
            return instance ?: synchronized(this) {
                instance ?: LibraryTtsController(context).also { instance = it }
            }
        }

        fun shutdownIfInitialized() {
            synchronized(this) {
                instance?.shutdown()
                instance = null
            }
        }

        fun sanitizeForSpeech(raw: String): String {
            return raw
                .replace("﴿", " ")
                .replace("﴾", " ")
                .replace("«", " ")
                .replace("»", " ")
                .replace("•", "، ")
                .replace("✓", " ")
                .replace("💡", " ")
                .replace("📖", " ")
                .replace("ﷺ", " صلى الله عليه وسلم ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        fun splitTextForTts(text: String, maxChunkChars: Int = 380): List<String> {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return emptyList()
            if (trimmed.length <= maxChunkChars) return listOf(trimmed)

            val result = mutableListOf<String>()
            val sentences = trimmed.split(Regex("(?<=[.!؟،\n])\\s+"))
            val buffer = StringBuilder()

            for (sentence in sentences) {
                val s = sentence.trim()
                if (s.isEmpty()) continue
                if (buffer.length + s.length + 1 <= maxChunkChars) {
                    if (buffer.isNotEmpty()) buffer.append(' ')
                    buffer.append(s)
                } else {
                    if (buffer.isNotEmpty()) {
                        result.add(buffer.toString())
                        buffer.clear()
                    }
                    if (s.length <= maxChunkChars) {
                        buffer.append(s)
                    } else {
                        var start = 0
                        while (start < s.length) {
                            val end = (start + maxChunkChars).coerceAtMost(s.length)
                            result.add(s.substring(start, end).trim())
                            start = end
                        }
                    }
                }
            }
            if (buffer.isNotEmpty()) {
                result.add(buffer.toString())
            }
            return result
        }
    }
}
