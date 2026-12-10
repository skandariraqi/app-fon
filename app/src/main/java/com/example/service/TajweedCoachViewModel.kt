package com.example.service

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TajweedCoachLesson
import com.example.data.TajweedDrill
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val COACH_TAG = "TajweedCoachVM"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_INLINE_AUDIO_BYTES = 18 * 1024 * 1024

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class TajweedEvaluationFeedback(
    val passed: Boolean,
    val score: Int,
    val heardSummary: String,
    val ruleVerdict: String,
    val mistakeFocusWord: String,
    val mistakeDetail: String,
    val correctionStep: String,
    val replaySheikhRecommended: Boolean
)

sealed interface TajweedEvalUiState {
    data object Idle : TajweedEvalUiState
    data object Evaluating : TajweedEvalUiState
    data class Result(val feedback: TajweedEvaluationFeedback) : TajweedEvalUiState
    data class Error(val message: String) : TajweedEvalUiState
}

/**
 * Evaluates a user's actual recorded Quran recitation against a specific Tajweed rule
 * (Hafs 'an 'Asim) using Firebase AI Logic multimodal audio analysis.
 */
class TajweedCoachViewModel : ViewModel() {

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

    // Lazily initialized so Firebase.ai is only evaluated on first inference
    private val primaryModel by lazy {
        createEvaluatorModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createEvaluatorModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val _evalState = MutableStateFlow<TajweedEvalUiState>(TajweedEvalUiState.Idle)
    val evalState: StateFlow<TajweedEvalUiState> = _evalState.asStateFlow()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(COACH_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(COACH_TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun resetEvaluation() {
        _evalState.value = TajweedEvalUiState.Idle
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

        viewModelScope.launch {
            _evalState.value = TajweedEvalUiState.Evaluating
            try {
                val prompt = content {
                    inlineData(bytes = audioBytes, mimeType = "audio/mp4")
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

                val jsonString = runWithFallback { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                        }
                    }
                    buffer.toString()
                }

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
                Log.e(COACH_TAG, "Tajweed audio evaluation failed", e)
                _evalState.value = TajweedEvalUiState.Error(
                    e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "تعذر تحليل التلاوة حالياً. تأكد من الاتصال بالإنترنت وحاول مجدداً."
                )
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

        viewModelScope.launch {
            _evalState.value = TajweedEvalUiState.Evaluating
            try {
                val prompt = content {
                    inlineData(bytes = audioBytes, mimeType = "audio/mp4")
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

                val jsonString = runWithFallback { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                        }
                    }
                    buffer.toString()
                }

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
                Log.e(COACH_TAG, "Free-Ayah Tajweed audio evaluation failed", e)
                _evalState.value = TajweedEvalUiState.Error(
                    e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "تعذر تحليل التلاوة حالياً. تأكد من الاتصال بالإنترنت وحاول مجدداً."
                )
            }
        }
    }

    companion object {
        fun parseTajweedEvaluationJson(jsonString: String): TajweedEvaluationFeedback {
            val json = JSONObject(jsonString)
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
                replaySheikhRecommended = json.optBoolean("replaySheikhRecommended", !passed)
            )
        }
    }
}
