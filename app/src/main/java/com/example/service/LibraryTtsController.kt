package com.example.service

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class ArabicTtsVoice(
    val id: String,
    val displayName: String,
    val localeTag: String,
    val isOffline: Boolean,
    val qualityScore: Int
)

data class LibraryAudioState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val isPaused: Boolean = false,
    val activeItemId: String? = null,
    val activeTitle: String = "",
    val currentChunkIndex: Int = 0,
    val totalChunks: Int = 0,
    val currentChunkText: String = "",
    val speechRate: Float = 0.92f,
    val selectedVoiceId: String = "",
    val selectedVoiceName: String = "صوت عربي تلقائي",
    val availableVoices: List<ArabicTtsVoice> = emptyList(),
    val errorMessage: String? = null
) {
    val progressFraction: Float
        get() = if (totalChunks <= 0) 0f else ((currentChunkIndex + 1).toFloat() / totalChunks).coerceIn(0f, 1f)
}

/**
 * Enhanced Arabic Text-to-Speech narrator for the Islamic Library in سَدْف.
 *
 * Fixes classical Arabic & Uthmani Quranic script pronunciation, normalizes scholarly
 * citations/abbreviations, selects the highest-quality local Arabic voice automatically,
 * inserts calm semantic pauses between sections, and supports sentence-by-sentence navigation.
 */
object LibraryTtsController {

    private var tts: TextToSpeech? = null
    private var isInitializing = false
    private var pendingChunks: List<String> = emptyList()
    private var pendingPauseBeforeChunk: Set<Int> = emptySet()
    private var pendingItemId: String? = null
    private var pendingTitle: String = ""
    private var currentChunkIdx: Int = 0
    private var activeSpeechRate: Float = 0.92f
    private var currentPitch: Float = 0.98f
    private var startRequestedWhenReady = false
    private var playbackGeneration: Long = 0L

    private val _state = MutableStateFlow(LibraryAudioState())
    val state: StateFlow<LibraryAudioState> = _state.asStateFlow()

    fun ensureInitialized(context: Context) {
        if (tts != null || isInitializing) return
        isInitializing = true
        val appContext = context.applicationContext
        tts = TextToSpeech(appContext) { status ->
            isInitializing = false
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val selected = configureBestArabicVoice(engine)
                engine.setSpeechRate(activeSpeechRate)
                engine.setPitch(currentPitch)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        val gen = parseGeneration(utteranceId)
                        if (gen != playbackGeneration) return
                        val idx = parseChunkIndex(utteranceId)
                        if (idx != null) {
                            currentChunkIdx = idx
                            _state.value = _state.value.copy(
                                isSpeaking = true,
                                isPaused = false,
                                currentChunkIndex = idx,
                                currentChunkText = pendingChunks.getOrNull(idx).orEmpty(),
                                errorMessage = null
                            )
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        val gen = parseGeneration(utteranceId)
                        if (gen != playbackGeneration) return
                        if (utteranceId?.contains("_chunk_") != true) return
                        val idx = parseChunkIndex(utteranceId) ?: return
                        if (idx >= pendingChunks.lastIndex) {
                            _state.value = _state.value.copy(
                                isSpeaking = false,
                                isPaused = false,
                                currentChunkIndex = pendingChunks.size,
                                currentChunkText = ""
                            )
                        }
                    }

                    @Deprecated("Deprecated in Android API 21")
                    override fun onError(utteranceId: String?) {
                        val gen = parseGeneration(utteranceId)
                        if (gen != playbackGeneration) return
                        _state.value = _state.value.copy(
                            isSpeaking = false,
                            isPaused = false,
                            errorMessage = "تعذر تشغيل القارئ الصوتي. تأكد من تفعيل حزمة الصوت العربية في إعدادات الجهاز."
                        )
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        val gen = parseGeneration(utteranceId)
                        if (gen != playbackGeneration) return
                        _state.value = _state.value.copy(
                            isSpeaking = false,
                            isPaused = false,
                            errorMessage = "تعذر نطق هذا المقطع (رمز $errorCode). جرّب اختيار صوت عربي آخر من إعدادات القارئ."
                        )
                    }
                })
                _state.value = _state.value.copy(
                    isReady = true,
                    selectedVoiceId = selected?.id.orEmpty(),
                    selectedVoiceName = selected?.displayName ?: "صوت عربي افتراضي",
                    availableVoices = collectArabicVoices(engine),
                    errorMessage = null
                )
                if (startRequestedWhenReady && pendingChunks.isNotEmpty()) {
                    startRequestedWhenReady = false
                    enqueueFrom(currentChunkIdx)
                }
            } else {
                _state.value = _state.value.copy(
                    isReady = false,
                    isSpeaking = false,
                    errorMessage = "محرك القراءة الصوتية غير متوفر على هذا الجهاز."
                )
            }
        }
    }

    private fun collectArabicVoices(engine: TextToSpeech): List<ArabicTtsVoice> {
        val rawVoices = runCatching { engine.voices }.getOrNull().orEmpty()
        return rawVoices
            .filter { voice ->
                val lang = voice.locale?.language?.lowercase(Locale.US).orEmpty()
                lang == "ar" || lang.startsWith("ar-")
            }
            .map { voice ->
                val tag = voice.locale?.toLanguageTag().orEmpty()
                val country = voice.locale?.displayCountry?.takeIf { it.isNotBlank() }
                val isOffline = !voice.isNetworkConnectionRequired
                val regionBonus = when {
                    tag.contains("SA", ignoreCase = true) -> 30
                    tag.contains("EG", ignoreCase = true) -> 24
                    tag.contains("XA", ignoreCase = true) -> 22
                    tag.contains("AE", ignoreCase = true) || tag.contains("JO", ignoreCase = true) -> 18
                    else -> 10
                }
                val offlineBonus = if (isOffline) 50 else 0
                val qualityBonus = when {
                    voice.quality >= Voice.QUALITY_VERY_HIGH -> 40
                    voice.quality >= Voice.QUALITY_HIGH -> 30
                    voice.quality >= Voice.QUALITY_NORMAL -> 15
                    else -> 5
                }
                val latencyBonus = when {
                    voice.latency <= Voice.LATENCY_VERY_LOW -> 20
                    voice.latency <= Voice.LATENCY_LOW -> 15
                    voice.latency <= Voice.LATENCY_NORMAL -> 10
                    else -> 0
                }
                val label = buildString {
                    append(if (isOffline) "عربي محلي" else "عربي شبكي")
                    if (!country.isNullOrBlank()) append(" ($country)")
                    else if (tag.isNotBlank()) append(" ($tag)")
                    if (voice.quality >= Voice.QUALITY_HIGH) append(" • عالية الدقة")
                }
                ArabicTtsVoice(
                    id = voice.name,
                    displayName = label,
                    localeTag = tag,
                    isOffline = isOffline,
                    qualityScore = offlineBonus + qualityBonus + regionBonus + latencyBonus
                )
            }
            .sortedByDescending { it.qualityScore }
            .distinctBy { it.id }
    }

    private fun configureBestArabicVoice(engine: TextToSpeech): ArabicTtsVoice? {
        val voices = collectArabicVoices(engine)
        val best = voices.firstOrNull()
        if (best != null) {
            val raw = runCatching { engine.voices?.firstOrNull { it.name == best.id } }.getOrNull()
            if (raw != null) {
                runCatching { engine.voice = raw }
                return best
            }
        }
        val preferredLocales = listOf(
            Locale("ar", "SA"),
            Locale("ar", "EG"),
            Locale("ar", "AE"),
            Locale("ar")
        )
        for (loc in preferredLocales) {
            val res = runCatching { engine.setLanguage(loc) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                return ArabicTtsVoice(
                    id = loc.toLanguageTag(),
                    displayName = "العربية الفصحى (${loc.country.ifBlank { "عام" }})",
                    localeTag = loc.toLanguageTag(),
                    isOffline = true,
                    qualityScore = 50
                )
            }
        }
        return null
    }

    fun selectVoice(voiceId: String) {
        val engine = tts ?: return
        val raw = runCatching { engine.voices?.firstOrNull { it.name == voiceId } }.getOrNull() ?: return
        runCatching { engine.voice = raw }
        val meta = _state.value.availableVoices.firstOrNull { it.id == voiceId }
        _state.value = _state.value.copy(
            selectedVoiceId = voiceId,
            selectedVoiceName = meta?.displayName ?: voiceId,
            errorMessage = null
        )
        if (_state.value.isSpeaking && pendingChunks.isNotEmpty()) {
            enqueueFrom(currentChunkIdx)
        }
    }

    fun speakArticle(
        context: Context,
        itemId: String,
        title: String,
        summary: String,
        body: String,
        dalil: String
    ) {
        val sections = buildList {
            if (title.isNotBlank()) add(normalizeArabicForSpeech(title))
            if (summary.isNotBlank()) add("الخلاصة، ${normalizeArabicForSpeech(summary)}")
            if (body.isNotBlank()) add(normalizeArabicForSpeech(body))
            if (dalil.isNotBlank()) add("الدليل الشرعي، ${normalizeArabicForSpeech(dalil)}")
        }.filter { it.isNotBlank() }

        speakSections(context, itemId, title, sections)
    }

    fun speakRawText(
        context: Context,
        itemId: String,
        title: String,
        text: String
    ) {
        val cleaned = normalizeArabicForSpeech(text)
        val sections = buildList {
            if (title.isNotBlank() && !cleaned.startsWith(normalizeArabicForSpeech(title))) {
                add(normalizeArabicForSpeech(title))
            }
            if (cleaned.isNotBlank()) add(cleaned)
        }
        speakSections(context, itemId, title, sections)
    }

    private fun speakSections(
        context: Context,
        itemId: String,
        title: String,
        sections: List<String>
    ) {
        val allChunks = mutableListOf<String>()
        val pauseIndices = mutableSetOf<Int>()
        sections.forEachIndexed { sectionIndex, sec ->
            val secChunks = splitIntoChunks(sec, maxLen = 170)
            if (secChunks.isNotEmpty()) {
                if (sectionIndex > 0 && allChunks.isNotEmpty()) {
                    pauseIndices.add(allChunks.size)
                }
                allChunks.addAll(secChunks)
            }
        }

        if (allChunks.isEmpty()) return

        pendingItemId = itemId
        pendingTitle = title
        pendingChunks = allChunks
        pendingPauseBeforeChunk = pauseIndices
        currentChunkIdx = 0

        _state.value = _state.value.copy(
            activeItemId = itemId,
            activeTitle = title,
            currentChunkIndex = 0,
            totalChunks = allChunks.size,
            currentChunkText = allChunks.firstOrNull().orEmpty(),
            isSpeaking = true,
            isPaused = false,
            errorMessage = null
        )

        if (tts == null) {
            startRequestedWhenReady = true
            ensureInitialized(context)
            return
        }
        if (!_state.value.isReady) {
            startRequestedWhenReady = true
            return
        }
        enqueueFrom(0)
    }

    fun togglePlayPause() {
        val current = _state.value
        if (current.isSpeaking) {
            playbackGeneration++
            tts?.stop()
            _state.value = current.copy(isSpeaking = false, isPaused = true)
        } else if (current.isPaused && pendingChunks.isNotEmpty()) {
            val resumeIdx = currentChunkIdx.coerceIn(0, pendingChunks.lastIndex)
            enqueueFrom(resumeIdx)
        } else if (pendingChunks.isNotEmpty()) {
            enqueueFrom(0)
        }
    }

    fun nextChunk() {
        if (pendingChunks.isEmpty()) return
        val next = (currentChunkIdx + 1).coerceAtMost(pendingChunks.lastIndex)
        currentChunkIdx = next
        if (_state.value.isSpeaking || _state.value.isPaused) {
            enqueueFrom(next)
        } else {
            _state.value = _state.value.copy(
                currentChunkIndex = next,
                currentChunkText = pendingChunks[next]
            )
        }
    }

    fun previousChunk() {
        if (pendingChunks.isEmpty()) return
        val prev = (currentChunkIdx - 1).coerceAtLeast(0)
        currentChunkIdx = prev
        if (_state.value.isSpeaking || _state.value.isPaused) {
            enqueueFrom(prev)
        } else {
            _state.value = _state.value.copy(
                currentChunkIndex = prev,
                currentChunkText = pendingChunks[prev]
            )
        }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.65f, 1.5f)
        activeSpeechRate = clamped
        tts?.setSpeechRate(clamped)
        _state.value = _state.value.copy(speechRate = clamped)
        if (_state.value.isSpeaking && pendingChunks.isNotEmpty()) {
            enqueueFrom(currentChunkIdx)
        }
    }

    fun stop() {
        playbackGeneration++
        startRequestedWhenReady = false
        tts?.stop()
        pendingChunks = emptyList()
        pendingPauseBeforeChunk = emptySet()
        pendingItemId = null
        pendingTitle = ""
        currentChunkIdx = 0
        _state.value = _state.value.copy(
            isSpeaking = false,
            isPaused = false,
            activeItemId = null,
            activeTitle = "",
            currentChunkIndex = 0,
            totalChunks = 0,
            currentChunkText = "",
            errorMessage = null
        )
    }

    fun shutdown() {
        stop()
        tts?.shutdown()
        tts = null
        isInitializing = false
        _state.value = LibraryAudioState()
    }

    fun shutdownIfInitialized() {
        if (tts != null || isInitializing) {
            shutdown()
        }
    }

    private fun enqueueFrom(startIndex: Int) {
        val engine = tts ?: return
        if (pendingChunks.isEmpty()) return
        val safeStart = startIndex.coerceIn(0, pendingChunks.lastIndex)
        currentChunkIdx = safeStart
        val gen = ++playbackGeneration
        engine.stop()
        engine.setSpeechRate(activeSpeechRate)
        engine.setPitch(currentPitch)

        _state.value = _state.value.copy(
            isSpeaking = true,
            isPaused = false,
            currentChunkIndex = safeStart,
            currentChunkText = pendingChunks[safeStart],
            errorMessage = null
        )

        val params = Bundle()
        for (i in safeStart until pendingChunks.size) {
            val isFirstEnqueued = (i == safeStart)
            if (!isFirstEnqueued && i in pendingPauseBeforeChunk) {
                engine.playSilentUtterance(
                    320L,
                    TextToSpeech.QUEUE_ADD,
                    "sadaf_${gen}_pause_$i"
                )
            }
            val queueMode = if (isFirstEnqueued) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(pendingChunks[i], queueMode, params, "sadaf_${gen}_chunk_$i")
        }
    }

    private fun parseGeneration(utteranceId: String?): Long? {
        if (utteranceId == null || !utteranceId.startsWith("sadaf_")) return null
        val parts = utteranceId.split("_")
        return parts.getOrNull(1)?.toLongOrNull()
    }

    private fun parseChunkIndex(utteranceId: String?): Int? {
        if (utteranceId == null || !utteranceId.contains("_chunk_")) return null
        return utteranceId.substringAfterLast("_chunk_").toIntOrNull()
    }

    /**
     * Backward-compatible alias that delegates to [normalizeArabicForSpeech].
     */
    fun sanitizeForSpeech(raw: String): String = normalizeArabicForSpeech(raw)

    /**
     * Thorough Arabic & Uthmani script normalizer specifically designed for Android TTS engines.
     *
     * Solves common Arabic TTS mispronunciations:
     * 1. Expands honorifics & scholarly date abbreviations (`ﷺ`, `ت 150 هـ`).
     * 2. Converts Uthmani Quranic orthography (`ٱ`, dagger alif `ٰ`, `صلوٰة`, `رحمٰن`, pause marks)
     *    into standard modern Arabic spelling that TTS engines articulate accurately.
     * 3. Strips noisy citation brackets `[البقرة: 255]`, `(البخاري 3673)`, emojis, and symbols
     *    that otherwise cause TTS engines to read punctuation or stumble.
     * 4. Preserves natural pauses via Arabic commas (`،`) and periods (`.`).
     */
    fun normalizeArabicForSpeech(raw: String): String {
        if (raw.isBlank()) return ""
        var text = raw

        // 1. Expand Islamic ligatures and common scholarly abbreviations
        text = text
            .replace("ﷺ", " صلى الله عليه وسلم ")
            .replace("ﷻ", " جل جلاله ")
            .replace("ؓ", " رضي الله عنه ")
            .replace("ؑ", " عليه السلام ")

        // Scholarly death/hijri dates like (ت 150 هـ) or ت 150هـ
        text = text.replace(Regex("""[（(]?\s*ت\s*[:.]?\s*(\d{1,4})\s*هـ\s*[）)]?""")) { m ->
            "، المتوفى سنة ${m.groupValues[1]} هجرية، "
        }
        text = text.replace(Regex("""(\d{1,4})\s*هـ""")) { m ->
            "${m.groupValues[1]} هجرية"
        }

        // 2. Clean Quranic Uthmani words with dagger alif or archaic spelling so TTS reads them fluently
        text = text
            .replace('\u0671', 'ا') // Alif Wasla ٱ -> ا
            .replace("الرَّحْمَٰنِ", "الرحمانِ")
            .replace("الرَّحْمَٰنُ", "الرحمانُ")
            .replace("الرَّحْمَٰنَ", "الرحمانَ")
            .replace("الرَّحْمَٰن", "الرحمان")
            .replace("رَحْمَٰن", "رحمان")
            .replace("الصَّلَوٰة", "الصلاة")
            .replace("صَلَوٰة", "صلاة")
            .replace("الزَّكَوٰة", "الزكاة")
            .replace("زَكَوٰة", "زكاة")
            .replace("الْحَيَوٰة", "الحياة")
            .replace("حَيَوٰة", "حياة")
            .replace("إِلَٰهَ", "إلاهَ")
            .replace("إِلَٰهٌ", "إلاهٌ")
            .replace("إِلَٰه", "إلاه")
            .replace("هَٰذَا", "هذا")
            .replace("هَٰذِهِ", "هذه")
            .replace("هَٰؤُلَاءِ", "هؤلاء")
            .replace("ذَٰلِكَ", "ذلك")
            .replace("لَٰكِنَّ", "لكنَّ")
            .replace("لَٰكِنْ", "لكنْ")
            .replace("ءَا", "آ")
            .replace("قُرْءَان", "قرآن")

        // Convert remaining superscript dagger alif \u0670 into standard alif when attached to a letter
        text = text.replace(Regex("""([\u0621-\u064A][\u064B-\u0652]?)\u0670"""), "$1ا")
        text = text.replace("\u0670", "")

        // Remove Uthmani pause marks, small signs, rub-el-hizb, sajdah, tatweel
        text = text.replace(Regex("""[\u06D6-\u06ED\u0640\u0656\u0657\u065C-\u065F\u0670]"""), "")

        // 3. Remove numeric-heavy reference brackets like [البقرة: 255] or (البخاري 3673) or [1/240]
        text = text.replace(Regex("""\[[^\]]*\d+[^\]]*]"""), " ")
        text = text.replace(Regex("""\([^)]*\d+[^)]*\)"""), " ")

        // 4. Replace formatting & punctuation with clean natural TTS pauses
        text = text
            .replace("﴿", "، ")
            .replace("﴾", "، ")
            .replace("«", "، ")
            .replace("»", "، ")
            .replace("—", "، ")
            .replace("–", "، ")
            .replace("->", " ثم ")
            .replace("→", " ثم ")
            .replace("←", " ثم ")
            .replace(":", "، ")
            .replace("؛", "، ")
            .replace("•", ". ")
            .replace("▪", ". ")
            .replace("✓", "")
            .replace("✔", "")
            .replace("★", "")
            .replace("❖", "")
            .replace("*", "")
            .replace("#", "")
            .replace("|", "، ")
            .replace("/", " أو ")
            .replace("\"", " ")
            .replace("'", " ")
            .replace(Regex("""[\uD83C-\uDBFF\uDC00-\uDFFF]+"""), " ") // Strip surrogate emojis
            .replace(Regex("""[\u2600-\u27BF]+"""), " ") // Strip dingbats/symbols

        // Normalize Arabic punctuation clusters & whitespace
        text = text
            .replace(Regex("""\r\n|\r|\n+"""), ". ")
            .replace(Regex("""[،,]{2,}"""), "، ")
            .replace(Regex("""[.。]{2,}"""), ". ")
            .replace(Regex("""،\s*\."""), ".")
            .replace(Regex("""\.\s*،"""), ".")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trimStart('،', '.', ',', ' ')

        return text
    }

    /**
     * Splits normalized Arabic text into natural sentence-sized chunks for smooth recitation
     * and accurate live caption synchronization.
     */
    fun splitTextForTts(text: String, maxChunkChars: Int = 170): List<String> =
        splitIntoChunks(normalizeArabicForSpeech(text), maxChunkChars)

    fun splitIntoChunks(text: String, maxLen: Int = 170): List<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return emptyList()
        if (clean.length <= maxLen) return listOf(clean)

        val chunks = mutableListOf<String>()
        val sentences = clean.split(Regex("(?<=[.!؟])\\s+"))
        val buffer = StringBuilder()

        fun flushBuffer() {
            val built = buffer.toString().trim()
            if (built.isNotEmpty()) chunks.add(built)
            buffer.clear()
        }

        for (rawSentence in sentences) {
            val sentence = rawSentence.trim()
            if (sentence.isEmpty()) continue

            if (sentence.length > maxLen) {
                flushBuffer()
                // Split long sentence gracefully on Arabic commas first, then spaces
                val clauses = sentence.split(Regex("(?<=[،,])\\s+"))
                val clauseBuf = StringBuilder()
                for (clause in clauses) {
                    val trimmedClause = clause.trim()
                    if (trimmedClause.isEmpty()) continue
                    if (trimmedClause.length > maxLen) {
                        if (clauseBuf.isNotEmpty()) {
                            chunks.add(clauseBuf.toString().trim())
                            clauseBuf.clear()
                        }
                        var start = 0
                        while (start < trimmedClause.length) {
                            val end = (start + maxLen).coerceAtMost(trimmedClause.length)
                            val cut = if (end < trimmedClause.length) {
                                trimmedClause.lastIndexOf(' ', end).takeIf { it > start + 40 } ?: end
                            } else end
                            chunks.add(trimmedClause.substring(start, cut).trim())
                            start = cut
                        }
                    } else if (clauseBuf.length + trimmedClause.length + 1 > maxLen) {
                        if (clauseBuf.isNotEmpty()) chunks.add(clauseBuf.toString().trim())
                        clauseBuf.clear()
                        clauseBuf.append(trimmedClause)
                    } else {
                        if (clauseBuf.isNotEmpty()) clauseBuf.append(' ')
                        clauseBuf.append(trimmedClause)
                    }
                }
                if (clauseBuf.isNotEmpty()) chunks.add(clauseBuf.toString().trim())
            } else if (buffer.length + sentence.length + 1 > maxLen) {
                flushBuffer()
                buffer.append(sentence)
            } else {
                if (buffer.isNotEmpty()) buffer.append(' ')
                buffer.append(sentence)
            }
        }
        flushBuffer()
        return chunks
    }
}
