package com.example.service

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.QuranData
import com.example.data.TajweedCoachLesson
import com.example.data.TajweedDrill
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

private const val COACH_TAG = "TajweedCoachVM"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_INLINE_AUDIO_BYTES = 18 * 1024 * 1024
private const val AUDIO_MIME_TYPE = "audio/aac"

private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|500|502|503|504)\\b")

data class TajweedEvaluationFeedback(
    val passed: Boolean,
    val score: Int,
    val heardSummary: String,
    val ruleVerdict: String,
    val mistakeFocusWord: String,
    val mistakeDetail: String,
    val correctionStep: String,
    val replaySheikhRecommended: Boolean,
    val isLocalEvaluation: Boolean = false
)

sealed interface TajweedEvalUiState {
    data object Idle : TajweedEvalUiState
    data object Evaluating : TajweedEvalUiState
    data class Result(val feedback: TajweedEvaluationFeedback) : TajweedEvalUiState
    data class Error(val message: String) : TajweedEvalUiState
}

/**
 * Evaluates a user's actual recorded Quran recitation against a specific Tajweed rule
 * (Hafs 'an 'Asim) using Firebase AI Logic multimodal audio analysis (`audio/aac`).
 *
 * Uses cancellable [activeEvalJob], streaming primary (`gemini-4-hydrogen`) with resilient
 * unary failover to (`gemini-3.5-flash-lite`), and clean Arabic diagnostics for all error modes.
 */
class TajweedCoachViewModel : ViewModel() {

    private var activeEvalJob: Job? = null

    private val evaluationSchema = Schema.obj(
        properties = mapOf(
            "passed" to Schema.boolean(
                description = "true if the reciter read the verse accurately AND applied the target Tajweed rule acceptably; false if there is a recitation error or Tajweed rule mistake"
            ),
            "score" to Schema.integer(
                description = "Overall Tajweed & recitation mastery score from 0 to 100"
            ),
            "heardSummary" to Schema.string(
                description = "Short Arabic summary of what was actually heard in the user's audio clip"
            ),
            "ruleVerdict" to Schema.string(
                description = "Direct, encouraging Arabic verdict on how the reciter applied the specific target Tajweed rule"
            ),
            "mistakeFocusWord" to Schema.string(
                description = "The exact Arabic Quranic word/phrase where the mistake occurred, or empty string if passed with no mistake"
            ),
            "mistakeDetail" to Schema.string(
                description = "Clear, gentle Arabic explanation of the exact Tajweed or pronunciation mistake observed, or empty string if mastered"
            ),
            "correctionStep" to Schema.string(
                description = "One concrete, practical Arabic instruction on how to fix the mouth/tongue/timing in the next attempt"
            ),
            "replaySheikhRecommended" to Schema.boolean(
                description = "true if the user should listen again to the Sheikh's model recitation to imitate the rule properly"
            )
        )
    )

    private val teacherSystemInstruction = content {
        text(
            """
            أنت مُعلِّم قرآن كريم ومُقرئ متقن ومُجاز برواية حفص عن عاصم من طريق الشاطبية، تُدرِّب القارئ بأسلوب تربوي لطيف ودقيق ومشجّع.
            مهمتك الاستماع بعناية إلى التسجيل الصوتي لتلاوة المتعلم وتقييم تطبيقه لحكم التجويد المستهدف في الآية المطلوبة فقط.
            قواعد التقييم الصارمة:
            1. إذا كان الصوت صامتاً أو ضوضاء فقط أو لم يقرأ الآية المطلوبة، اجعل passed = false والدرجة أقل من 30 واشرح بوضوح أنك لم تسمع تلاوة الآية المطلوبة.
            2. ركّز تقييمك أولاً على صحة نطق كلمات وحركات الآية، ثم على تطبيق حكم التجويد المستهدف بدقة (مقدار الغنة حركتان، مقدار المد 4-5 أو 6 حركات، نبرة القلقلة، الإظهار أو الإدغام أو الإقلاب أو الإخفاء، تفخيم أو ترقيق اللام والراء).
            3. خاطب القارئ باللغة العربية الفصحى السهلة والمشجعة.
            4. إذا أخطأ القارئ في الحكم أو قصّر فيه، حدّد الكلمة الدقيقة في mistakeFocusWord، واشرح الخطأ بوضوح في mistakeDetail، وأعطه خطوة عملية فورية في correctionStep، واجعل replaySheikhRecommended = true ليستمع للقراءة الصحيحة من الشيخ ويعيد المحاولة.
            5. إذا أحسن القراءة وطبّق الحكم بشكل صحيح، اجعل passed = true وامنحه درجة مناسبة (80 إلى 100) واثنِ عليه بلطف.
            """.trimIndent()
        )
    }

    private fun createEvaluatorModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = teacherSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = evaluationSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createEvaluatorModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createEvaluatorModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val _evalState = MutableStateFlow<TajweedEvalUiState>(TajweedEvalUiState.Idle)
    val evalState: StateFlow<TajweedEvalUiState> = _evalState.asStateFlow()

    private fun fullErrorChainMessage(t: Throwable): String {
        val sb = StringBuilder()
        var cur: Throwable? = t
        var depth = 0
        while (cur != null && depth < 6) {
            sb.append(cur::class.java.simpleName).append(": ").append(cur.message.orEmpty()).append(" | ")
            cur = cur.cause
            depth++
        }
        return sb.toString().lowercase()
    }

    private fun isAuthOrClientConfigError(e: Exception): Boolean {
        val chain = fullErrorChainMessage(e)
        return "app check" in chain ||
            "appcheck" in chain ||
            "recaptcha" in chain ||
            "api key" in chain ||
            "permission_denied" in chain ||
            NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(chain)
    }

    private fun isNetworkOfflineError(t: Throwable): Boolean {
        var cur: Throwable? = t
        var depth = 0
        while (cur != null && depth < 6) {
            if (cur is UnknownHostException || cur is SocketTimeoutException) return true
            val msg = cur.message.orEmpty().lowercase()
            if ("unable to resolve host" in msg || "no address associated" in msg || "network is unreachable" in msg || "failed to connect" in msg) {
                return true
            }
            cur = cur.cause
            depth++
        }
        return false
    }

    private fun canFailoverToFallback(e: Exception): Boolean {
        if (isAuthOrClientConfigError(e)) return false
        if (isNetworkOfflineError(e)) return false
        if (e is RequestTimeoutException || e is QuotaExceededException || e is ServerException) return true
        // Also fail over on SDK UnknownException / streaming parser glitches (e.g., "Something unexpected happened.")
        val chain = fullErrorChainMessage(e)
        return "something unexpected" in chain ||
            "unknownexception" in chain ||
            "serialization" in chain ||
            "invalid" !in chain ||
            TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(chain)
    }

    private suspend fun executeAudioEvaluation(prompt: Content): String {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                val buffer = StringBuilder()
                primaryModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                val streamed = buffer.toString().trim()
                if (streamed.isNotEmpty()) {
                    streamed
                } else {
                    primaryModel.generateContent(prompt).text.orEmpty().trim()
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(COACH_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!canFailoverToFallback(e)) {
                throw e
            }
            Log.w(COACH_TAG, "Primary model failed (${fullErrorChainMessage(e)}); failing over to unary fallbackModel", e)
        }

        // Unary fallback avoids SSE streaming issues completely while staying fast on flash-lite
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            fallbackModel.generateContent(prompt).text.orEmpty().trim()
        }
    }

    private fun mapFriendlyArabicError(e: Exception): String {
        val chain = fullErrorChainMessage(e)
        val rawDetail = extractCompactDiagnostic(e)
        return buildFriendlyArabicError(
            lowercaseChain = chain,
            rawDetail = rawDetail,
            isOffline = isNetworkOfflineError(e) || e is IOException,
            isQuota = e is QuotaExceededException,
            appCheckSummary = AppCheckDiagnostics.summaryForDiagnostics()
        )
    }

    fun resetEvaluation() {
        activeEvalJob?.cancel()
        activeEvalJob = null
        _evalState.value = TajweedEvalUiState.Idle
    }

    /**
     * Real on-device evaluation of spoken Arabic hypotheses captured by Android [android.speech.SpeechRecognizer]
     * using [QuranRecitationMatcher]. Clearly marks [TajweedEvaluationFeedback.isLocalEvaluation] = true.
     */
    fun evaluateSpokenTranscriptLocally(
        hypotheses: List<String>,
        lesson: TajweedCoachLesson,
        drill: TajweedDrill,
        onMastered: () -> Unit = {}
    ) {
        activeEvalJob?.cancel()
        activeEvalJob = null
        val feedback = evaluateLocalDrillTranscript(
            hypotheses = hypotheses,
            lesson = lesson,
            drill = drill
        )
        _evalState.value = TajweedEvalUiState.Result(feedback)
        if (feedback.passed) {
            onMastered()
        }
    }

    /**
     * Real on-device evaluation of spoken Arabic hypotheses for Free-Ayah Practice mode.
     */
    fun evaluateFreeAyahSpokenTranscriptLocally(
        hypotheses: List<String>,
        surahName: String,
        ayahLabel: String,
        expectedText: String,
        onMastered: () -> Unit = {}
    ) {
        activeEvalJob?.cancel()
        activeEvalJob = null
        val feedback = evaluateLocalFreeAyahTranscript(
            hypotheses = hypotheses,
            surahName = surahName,
            ayahLabel = ayahLabel,
            expectedText = expectedText
        )
        _evalState.value = TajweedEvalUiState.Result(feedback)
        if (feedback.passed) {
            onMastered()
        }
    }

    fun evaluateRecitation(
        audioBytes: ByteArray,
        lesson: TajweedCoachLesson,
        drill: TajweedDrill,
        onMastered: () -> Unit = {}
    ) {
        if (audioBytes.size > MAX_INLINE_AUDIO_BYTES) {
            _evalState.value = TajweedEvalUiState.Error(
                "مدة التسجيل طويلة جداً. يُرجى قراءة الآية المطلوبة فقط ثم إيقاف التسجيل."
            )
            return
        }

        activeEvalJob?.cancel()
        activeEvalJob = viewModelScope.launch {
            _evalState.value = TajweedEvalUiState.Evaluating
            try {
                val prompt = content {
                    inlineData(bytes = audioBytes, mimeType = AUDIO_MIME_TYPE)
                    text(
                        """
                        استمع إلى تلاوة المتعلم المرفقة وقيّم أداءه بدقة وفق المعطيات التالية:
                        - الحكم التجويدي المستهدف: ${lesson.title} (${lesson.category})
                        - حروف/ضابط الحكم: ${lesson.letters}
                        - كيفية النطق الصحيح: ${lesson.howToPronounce}
                        - الخطأ الشائع المطلوب الانتباه له: ${lesson.commonMistake}
                        - السورة والآية: سورة ${drill.surahName} — آية ${drill.ayahNumber}
                        - نص الآية المطلوب قراءتها: ${drill.ayahText}
                        - موضع التطبيق الأهم في الآية: ${drill.targetPhrase}
                        - ملاحظة التركيز: ${drill.ruleFocusNote} (${drill.expectedTimingHint})

                        أرجع التقييم بصيغة JSON المطابقة للمخطط المحدد فقط.
                        """.trimIndent()
                    )
                }

                val jsonString = executeAudioEvaluation(prompt)
                if (jsonString.isBlank()) {
                    _evalState.value = TajweedEvalUiState.Error(
                        "لم يتم استلام نتيجة التقييم الصوتي. يرجى المحاولة مرة أخرى."
                    )
                    return@launch
                }

                val feedback = parseTajweedEvaluationJson(jsonString)
                _evalState.value = TajweedEvalUiState.Result(feedback)
                if (feedback.passed) {
                    onMastered()
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(COACH_TAG, "Tajweed evaluation timed out after fallback attempt", e)
                _evalState.value = TajweedEvalUiState.Error(
                    "استغرق تحليل التلاوة وقتاً أطول من المعتاد. تأكد من اتصالك بالإنترنت وأعد المحاولة."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(COACH_TAG, "Tajweed audio evaluation failed: ${fullErrorChainMessage(e)}", e)
                _evalState.value = TajweedEvalUiState.Error(mapFriendlyArabicError(e))
            }
        }
    }

    /**
     * Evaluates the user's voice recitation of ANY Ayah or passage in the Quran across all
     * Hafs 'an 'Asim Tajweed rules (Madd, Ghunnah, Qalqalah, Noon/Meem Sakinah, Raa/Lam, Makharij).
     */
    fun evaluateFreeAyahRecitation(
        audioBytes: ByteArray,
        surahName: String,
        ayahLabel: String,
        expectedText: String,
        onMastered: () -> Unit = {}
    ) {
        if (audioBytes.size > MAX_INLINE_AUDIO_BYTES) {
            _evalState.value = TajweedEvalUiState.Error(
                "مدة التسجيل طويلة جداً. يُرجى تسجيل آية أو مقطع أقصر ثم إيقاف التسجيل."
            )
            return
        }

        activeEvalJob?.cancel()
        activeEvalJob = viewModelScope.launch {
            _evalState.value = TajweedEvalUiState.Evaluating
            try {
                val prompt = content {
                    inlineData(bytes = audioBytes, mimeType = AUDIO_MIME_TYPE)
                    text(
                        """
                        استمع إلى تلاوة المتعلم المرفقة وقيّم أداءه التجويدي الشامل برواية حفص عن عاصم في هذا المقطع القرآني:
                        - السورة والموضع: سورة $surahName — $ayahLabel
                        - النص القرآني المطلوب قراءته: $expectedText

                        المطلوب:
                        1. تحقق من سلامة الكلمات والحركات (اللحن الجلي).
                        2. افحص أهم أحكام التجويد الظاهرة في هذه الآية (أحكام النون الساكنة والتنوين، الميم الساكنة، الغنة، القلقلة، المدود المتصلة والمنفصلة واللازمة، تفخيم وترقيق الراء ولام لفظ الجلالة، ومخارج الحروف).
                        3. إن وُجد خطأ تجويدي أو لحن فاذكر الكلمة الدقيقة في mistakeFocusWord واشرحه بوضوح في mistakeDetail وأعطِ خطوة تصحيح عملية في correctionStep، وإن أتقن فامنحه درجة مناسبة واثنِ عليه.

                        أرجع التقييم بصيغة JSON المطابقة للمخطط المحدد فقط.
                        """.trimIndent()
                    )
                }

                val jsonString = executeAudioEvaluation(prompt)
                if (jsonString.isBlank()) {
                    _evalState.value = TajweedEvalUiState.Error(
                        "لم يتم استلام نتيجة التقييم الصوتي. يرجى المحاولة مرة أخرى."
                    )
                    return@launch
                }

                val feedback = parseTajweedEvaluationJson(jsonString)
                _evalState.value = TajweedEvalUiState.Result(feedback)
                if (feedback.passed) {
                    onMastered()
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(COACH_TAG, "Free-Ayah Tajweed evaluation timed out after fallback attempt", e)
                _evalState.value = TajweedEvalUiState.Error(
                    "استغرق تحليل التلاوة وقتاً أطول من المعتاد. تأكد من اتصالك بالإنترنت وأعد المحاولة."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(COACH_TAG, "Free-Ayah Tajweed audio evaluation failed: ${fullErrorChainMessage(e)}", e)
                _evalState.value = TajweedEvalUiState.Error(mapFriendlyArabicError(e))
            }
        }
    }

    companion object {
        internal fun extractCompactDiagnostic(t: Throwable): String {
            val parts = mutableListOf<String>()
            var cur: Throwable? = t
            var depth = 0
            while (cur != null && depth < 5) {
                val msg = cur.message?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
                if (msg.isNotBlank() && parts.none { it.contains(msg, ignoreCase = true) }) {
                    parts.add(msg)
                }
                cur = cur.cause
                depth++
            }
            val joined = parts.joinToString(" ← ")
            return joined.take(180)
        }

        internal fun buildFriendlyArabicError(
            lowercaseChain: String,
            rawDetail: String,
            isOffline: Boolean,
            isQuota: Boolean,
            appCheckSummary: String
        ): String {
            val cleanDetail = rawDetail.trim().take(180)
            val diagnosticLine = buildString {
                if (cleanDetail.isNotBlank()) {
                    append("\nالتفاصيل التقنية: ")
                    append(cleanDetail)
                }
                if (appCheckSummary.isNotBlank() &&
                    ("app check" in lowercaseChain || "appcheck" in lowercaseChain || "recaptcha" in lowercaseChain || "403" in lowercaseChain || "401" in lowercaseChain)
                ) {
                    append("\nحالة التحقق: ")
                    append(appCheckSummary)
                }
            }
            return when {
                isOffline ->
                    "لا يوجد اتصال مستقر بالإنترنت حالياً. يمكنك استخدام التقييم الصوتي المحلي المباشر أو إعادة المحاولة بعد عودة الشبكة."
                "recaptcha" in lowercaseChain ->
                    "تعذر إتمام التحقق الأمني للجلسة عبر خدمات جوجل على هذه النسخة. يمكنك التحويل فوراً للتقييم الصوتي المحلي بالأسفل.$diagnosticLine"
                "app check" in lowercaseChain || "appcheck" in lowercaseChain || "403" in lowercaseChain || "401" in lowercaseChain ->
                    "رفض الخادم التحقق الأمني لهذه النسخة (AppCheck/403) — غالباً لأنها نسخة مثبّتة خارج المتجر دون شهادة Play Integrity/App Check. يمكنك المتابعة فوراً عبر «التقييم الصوتي المحلي الفوري» بالأسفل.$diagnosticLine"
                isQuota || "429" in lowercaseChain || "quota" in lowercaseChain || "resource_exhausted" in lowercaseChain ->
                    "تشهد خدمة التحليل السحابي ضغطاً مرتفعاً الآن. يمكنك التحويل للتقييم الصوتي المحلي أو المحاولة بعد قليل. (429)"
                "400" in lowercaseChain || "mime" in lowercaseChain || "audio" in lowercaseChain ->
                    "تعذر قراءة التسجيل الصوتي بوضوح. قرّب الميكروفون واقرأ الآية بهدوء لمدة ٣ ثوانٍ على الأقل. (Audio/400)$diagnosticLine"
                else ->
                    "تعذر إكمال التحليل السحابي مؤقتاً. يمكنك التحويل للتقييم الصوتي المحلي الفوري أو إعادة المحاولة.$diagnosticLine"
            }
        }

        fun evaluateLocalDrillTranscript(
            hypotheses: List<String>,
            lesson: TajweedCoachLesson,
            drill: TajweedDrill
        ): TajweedEvaluationFeedback {
            val validHypotheses = hypotheses.map { it.trim() }.filter { it.isNotBlank() }
            val rawExpectedWords = QuranData.splitAyahWords(drill.ayahText)
                .filter { QuranRecitationMatcher.normalizeWord(it).isNotBlank() }

            if (validHypotheses.isEmpty() || validHypotheses.all { QuranRecitationMatcher.tokenizeSpokenTranscript(it).isEmpty() }) {
                return TajweedEvaluationFeedback(
                    passed = false,
                    score = 15,
                    heardSummary = "لم يُلتقط نطق عربي واضح عبر الميكروفون.",
                    ruleVerdict = "لم يتم التقاط تلاوة واضحة للآية المطلوبة.",
                    mistakeFocusWord = drill.targetPhrase,
                    mistakeDetail = "تأكد من القراءة بصوت مسموع وواضح قريب من الميكروفون ثم أعد المحاولة.",
                    correctionStep = "استمع للشيخ أولاً ثم اقرأ الآية كاملة بهدوء ووضوح.",
                    replaySheikhRecommended = true,
                    isLocalEvaluation = true
                )
            }

            val slots = rawExpectedWords.mapIndexed { idx, word ->
                RecitationWordSlot(
                    globalIndex = idx,
                    surahId = drill.surahId,
                    surahName = drill.surahName,
                    ayahNumber = drill.ayahNumber,
                    wordIndexInAyah = idx,
                    displayText = word,
                    normalizedText = QuranRecitationMatcher.normalizeWord(word),
                    isFirstInAyah = idx == 0,
                    isEndOfAyah = idx == rawExpectedWords.lastIndex,
                    status = WordRecitationStatus.HIDDEN
                )
            }

            val bestPair = validHypotheses.map { candidate ->
                candidate to QuranRecitationMatcher.alignSpokenTranscript(
                    slots = slots,
                    cursorIndex = 0,
                    spokenTranscript = candidate,
                    isFinalResult = true,
                    lookaheadWindow = 4
                )
            }.maxByOrNull { (_, outcome) ->
                val matched = outcome.updatedSlots.count { it.status == WordRecitationStatus.REVEALED_CORRECT }
                (matched * 100) - (outcome.newMistakes.size * 30)
            }!!

            val bestTranscript = bestPair.first
            val outcome = bestPair.second
            val totalWords = slots.size.coerceAtLeast(1)
            val matchedWords = outcome.updatedSlots.count { it.status == WordRecitationStatus.REVEALED_CORRECT }
            val wordRatio = matchedWords.toDouble() / totalWords.toDouble()

            val targetTokens = QuranRecitationMatcher.tokenizeSpokenTranscript(drill.targetPhrase)
            val matchedNormalizedSet = outcome.updatedSlots
                .filter { it.status == WordRecitationStatus.REVEALED_CORRECT }
                .map { it.normalizedText }
            val spokenTokens = QuranRecitationMatcher.tokenizeSpokenTranscript(bestTranscript)
            val targetPhraseMatched = if (targetTokens.isEmpty()) {
                matchedWords > 0
            } else {
                targetTokens.all { tToken ->
                    matchedNormalizedSet.any { QuranRecitationMatcher.wordsMatch(tToken, it) } ||
                        spokenTokens.indices.any { sIdx -> QuranRecitationMatcher.matchTokenCount(tToken, spokenTokens, sIdx) > 0 }
                }
            }

            val rawScore = (wordRatio * 100.0).toInt().coerceIn(0, 100)
            val finalScore = if (targetPhraseMatched) rawScore else minOf(rawScore, 74)
            val passed = wordRatio >= 0.80 && targetPhraseMatched && matchedWords >= 1

            val firstMistake = outcome.newMistakes.firstOrNull()
            val firstMissedSlot = outcome.updatedSlots.firstOrNull {
                it.status == WordRecitationStatus.REVEALED_MISTAKE || it.status == WordRecitationStatus.HIDDEN
            }

            val focusWord = when {
                passed -> ""
                !targetPhraseMatched -> drill.targetPhrase
                firstMistake != null -> firstMistake.expectedWord
                firstMissedSlot != null -> firstMissedSlot.displayText
                else -> drill.targetPhrase
            }

            val mistakeDetail = when {
                passed -> ""
                !targetPhraseMatched ->
                    "لم يتطابق نطق موضع الحكم «${drill.targetPhrase}» بشكل واضح. تنبيه الحكم: ${lesson.commonMistake}"
                firstMistake != null ->
                    "رُصد اختلاف عند كلمة «${firstMistake.expectedWord}» (${firstMistake.mistakeType.labelArabic}). ${lesson.commonMistake}"
                firstMissedSlot != null ->
                    "لم تُستكمل قراءة كلمة «${firstMissedSlot.displayText}» ضمن الآية. اقرأ الآية كاملة بتأنٍّ."
                else ->
                    "أعد قراءة الآية كاملة بوضوح مع الانتباه لحكم «${lesson.title}»."
            }

            val ruleVerdict = when {
                passed ->
                    "أحسنتَ! نطقك لكلمات الآية وموضع «${drill.targetPhrase}» صحيح. (فحص نطق محلي فوري — قارن مقدار الغنّة والمد بصوت الشيخ لتثبيت الإتقان)"
                !targetPhraseMatched ->
                    "تحتاج لإعادة نطق موضع الحكم «${drill.targetPhrase}» بوضوح أكبر."
                else ->
                    "تلاوة جيدة وتقترب من الإتقان؛ راجع الكلمات التي سقطت أو تغيّرت ثم أعد المحاولة."
            }

            val correctionStep = if (passed) {
                "ضابط «${lesson.title}»: ${drill.ruleFocusNote} (${drill.expectedTimingHint}). استمع للشيخ لتثبيت الأداء الصوتي."
            } else {
                "${lesson.howToPronounce} — ركّز على موضع «${drill.targetPhrase}» ثم أعد القراءة."
            }

            return TajweedEvaluationFeedback(
                passed = passed,
                score = finalScore,
                heardSummary = "«$bestTranscript» (تطابق $matchedWords من $totalWords كلمة)",
                ruleVerdict = ruleVerdict,
                mistakeFocusWord = focusWord,
                mistakeDetail = mistakeDetail,
                correctionStep = correctionStep,
                replaySheikhRecommended = !passed,
                isLocalEvaluation = true
            )
        }

        fun evaluateLocalFreeAyahTranscript(
            hypotheses: List<String>,
            surahName: String,
            ayahLabel: String,
            expectedText: String
        ): TajweedEvaluationFeedback {
            val validHypotheses = hypotheses.map { it.trim() }.filter { it.isNotBlank() }
            val rawExpectedWords = QuranData.splitAyahWords(expectedText)
                .filter { QuranRecitationMatcher.normalizeWord(it).isNotBlank() }

            if (validHypotheses.isEmpty() || validHypotheses.all { QuranRecitationMatcher.tokenizeSpokenTranscript(it).isEmpty() }) {
                return TajweedEvaluationFeedback(
                    passed = false,
                    score = 15,
                    heardSummary = "لم يُلتقط نطق عربي واضح عبر الميكروفون.",
                    ruleVerdict = "لم يتم التقاط تلاوة واضحة لـ $surahName ($ayahLabel).",
                    mistakeFocusWord = rawExpectedWords.firstOrNull().orEmpty(),
                    mistakeDetail = "اقترب من الميكروفون واقرأ الآية بصوت مسموع وواضح ثم أعد المحاولة.",
                    correctionStep = "استمع للشيخ أولاً ثم أعد قراءة الآية بتأنٍّ.",
                    replaySheikhRecommended = true,
                    isLocalEvaluation = true
                )
            }

            val slots = rawExpectedWords.mapIndexed { idx, word ->
                RecitationWordSlot(
                    globalIndex = idx,
                    surahId = 0,
                    surahName = surahName,
                    ayahNumber = 0,
                    wordIndexInAyah = idx,
                    displayText = word,
                    normalizedText = QuranRecitationMatcher.normalizeWord(word),
                    isFirstInAyah = idx == 0,
                    isEndOfAyah = idx == rawExpectedWords.lastIndex,
                    status = WordRecitationStatus.HIDDEN
                )
            }

            val bestPair = validHypotheses.map { candidate ->
                candidate to QuranRecitationMatcher.alignSpokenTranscript(
                    slots = slots,
                    cursorIndex = 0,
                    spokenTranscript = candidate,
                    isFinalResult = true,
                    lookaheadWindow = 4
                )
            }.maxByOrNull { (_, outcome) ->
                val matched = outcome.updatedSlots.count { it.status == WordRecitationStatus.REVEALED_CORRECT }
                (matched * 100) - (outcome.newMistakes.size * 30)
            }!!

            val bestTranscript = bestPair.first
            val outcome = bestPair.second
            val totalWords = slots.size.coerceAtLeast(1)
            val matchedWords = outcome.updatedSlots.count { it.status == WordRecitationStatus.REVEALED_CORRECT }
            val wordRatio = matchedWords.toDouble() / totalWords.toDouble()
            val score = (wordRatio * 100.0).toInt().coerceIn(0, 100)
            val passed = wordRatio >= 0.80 && matchedWords >= 1

            val firstMistake = outcome.newMistakes.firstOrNull()
            val firstMissedSlot = outcome.updatedSlots.firstOrNull {
                it.status == WordRecitationStatus.REVEALED_MISTAKE || it.status == WordRecitationStatus.HIDDEN
            }
            val focusWord = if (passed) "" else firstMistake?.expectedWord ?: firstMissedSlot?.displayText.orEmpty()

            return TajweedEvaluationFeedback(
                passed = passed,
                score = score,
                heardSummary = "«$bestTranscript» (تطابق $matchedWords من $totalWords كلمة)",
                ruleVerdict = if (passed) {
                    "أحسنتَ! قراءتك لكلمات $surahName ($ayahLabel) صحيحة. (فحص نطق محلي فوري — استمع للشيخ لمراجعة أحكام الغنّة والمد)"
                } else {
                    "رُصدت كلمات ناقصة أو مختلفة في $surahName ($ayahLabel) — راجع الكلمة المحددة وأعد القراءة."
                },
                mistakeFocusWord = focusWord,
                mistakeDetail = when {
                    passed -> ""
                    firstMistake != null -> "اختلاف عند كلمة «${firstMistake.expectedWord}» (${firstMistake.mistakeType.labelArabic})."
                    firstMissedSlot != null -> "لم تُسمع كلمة «${firstMissedSlot.displayText}» بوضوح ضمن التلاوة."
                    else -> "أعد قراءة الآية كاملة بوضوح."
                },
                correctionStep = if (passed) {
                    "استمع للشيخ بسرعة ٠.٨٥× لمطابقة المدود والغنن في هذه الآية."
                } else {
                    "استمع لتلاوة الشيخ أولاً، ثم ركّز على كلمة «$focusWord» وأعد التلاوة ببطء."
                },
                replaySheikhRecommended = !passed,
                isLocalEvaluation = true
            )
        }

        fun parseTajweedEvaluationJson(jsonString: String): TajweedEvaluationFeedback {
            // Strip optional markdown code fences if a fallback response ever wraps JSON
            val cleaned = jsonString
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val startBrace = cleaned.indexOf('{')
            val endBrace = cleaned.lastIndexOf('}')
            val normalizedJson = if (startBrace >= 0 && endBrace > startBrace) {
                cleaned.substring(startBrace, endBrace + 1)
            } else {
                cleaned
            }
            val json = JSONObject(normalizedJson)
            val passed = json.optBoolean("passed", false)
            val score = json.optInt("score", if (passed) 85 else 45).coerceIn(0, 100)
            return TajweedEvaluationFeedback(
                passed = passed,
                score = score,
                heardSummary = json.optString("heardSummary", "").trim(),
                ruleVerdict = json.optString("ruleVerdict", "").trim(),
                mistakeFocusWord = json.optString("mistakeFocusWord", "").trim(),
                mistakeDetail = json.optString("mistakeDetail", "").trim(),
                correctionStep = json.optString("correctionStep", "").trim(),
                replaySheikhRecommended = json.optBoolean("replaySheikhRecommended", !passed),
                isLocalEvaluation = false
            )
        }
    }
}
