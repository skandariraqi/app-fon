package com.example.service

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

private const val MAHER_AI_TAG = "MaherAiRecitationVM"
private const val MAHER_PRIMARY_TIMEOUT_MS = 25_000L
private const val MAHER_FALLBACK_TIMEOUT_MS = 35_000L
private const val MAHER_MAX_AUDIO_BYTES = 18 * 1024 * 1024
private const val MAHER_AUDIO_MIME = "audio/aac"

private val MAHER_NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val MAHER_TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|500|502|503|504)\\b")

data class MaherAiTranscriptResult(
    val heardSpeech: Boolean,
    val literalTranscript: String,
    val summaryNote: String
)

sealed interface MaherAiRecitationUiState {
    data object Idle : MaherAiRecitationUiState
    data object Analyzing : MaherAiRecitationUiState
    data class Error(val message: String) : MaherAiRecitationUiState
}

/**
 * Multimodal Gemini AI Voice Recitation Transcriber for Maher Hifz Screen.
 *
 * Uses Firebase AI Logic (`gemini-4-hydrogen` with `ThinkingLevel.LOW` + automatic failover to
 * `gemini-3.5-flash-lite` with `ThinkingLevel.MINIMAL`) to transcribe the user's real Quranic
 * Arabic audio (`audio/aac`) literally — preserving any misread or skipped words so
 * [QuranRecitationMatcher] can auto-reveal correct words in green and highlight mistakes in red.
 */
class MaherAiRecitationViewModel : ViewModel() {

    private var activeJob: Job? = null

    private val transcriptionSchema = Schema.obj(
        properties = mapOf(
            "heardSpeech" to Schema.boolean(
                description = "true if clear Arabic Quran recitation speech was heard; false if silent or only background noise"
            ),
            "literalTranscript" to Schema.string(
                description = "Exact literal Arabic transcription of ONLY the words actually spoken by the user in order. CRITICAL: Do NOT auto-correct misread words and do NOT insert words the user skipped. Write the exact word the user pronounced so mistakes can be detected."
            ),
            "summaryNote" to Schema.string(
                description = "Very short encouraging Arabic note (max 12 words) about the recitation segment."
            )
        )
    )

    private val systemInstruction = content {
        text(
            """
            أنت مُفرِّغ صوتي فائق الدقة لتسميع القرآن الكريم برواية حفص عن عاصم.
            مهمتك الاستماع للتسجيل الصوتي المرفق وكتابة الكلمات العربية التي نطقها القارئ حرفياً كما سُمعت بالضبط داخل الحقل literalTranscript.
            قواعد صارمة لا يجوز مخالفتها:
            1. لا تُصحِّح أخطاء القارئ من تلقاء نفسك أبداً! إذا أبدل القارئ كلمة بكلمة أخرى أو نطقها خطأً فاكتب الكلمة التي نطقها فعلياً.
            2. إذا أسقط القارئ كلمة أو آية فلا تُضفها في literalTranscript — اكتب فقط ما سُمِع من صوته.
            3. إذا كان التسجيل صامتاً أو ضوضاء فقط بلا تلاوة واضحة فاجعل heardSpeech = false و literalTranscript = "".
            4. اكتب الكلمات العربية مفصولة بمسافات بدون أرقام آيات أو رموز زائدة.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = transcriptionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val _uiState = MutableStateFlow<MaherAiRecitationUiState>(MaherAiRecitationUiState.Idle)
    val uiState: StateFlow<MaherAiRecitationUiState> = _uiState.asStateFlow()

    fun clearError() {
        if (_uiState.value is MaherAiRecitationUiState.Error) {
            _uiState.value = MaherAiRecitationUiState.Idle
        }
    }

    fun cancelActiveAnalysis() {
        activeJob?.cancel()
        activeJob = null
        _uiState.value = MaherAiRecitationUiState.Idle
    }

    fun transcribeRecitationSegment(
        audioBytes: ByteArray,
        expectedUpcomingText: String,
        surahName: String,
        onTranscribed: (MaherAiTranscriptResult) -> Unit
    ) {
        if (audioBytes.size > MAHER_MAX_AUDIO_BYTES) {
            _uiState.value = MaherAiRecitationUiState.Error(
                "مدة المقطع طويلة جداً. سجّل آية إلى أربع آيات ثم اضغط إيقاف للتحقق الفوري."
            )
            return
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.value = MaherAiRecitationUiState.Analyzing
            try {
                val prompt = content {
                    inlineData(bytes = audioBytes, mimeType = MAHER_AUDIO_MIME)
                    text(
                        """
                        استمع بدقة إلى تلاوة المستخدم في سورة $surahName.
                        النص القرآني المتوقع أن يقرأ منه المستخدم الآن (للاسترشاد بالسياق فقط — لا تنسخ منه ما لم ينطقه المستخدم!):
                        $expectedUpcomingText

                        اكتب في literalTranscript الكلمات التي نطقها المستخدم فعلياً فقط وبالكلمات التي سُمعت منه دون تصحيح أخطائه ودون إكمال ما لم يقرأه.
                        """.trimIndent()
                    )
                }

                val rawJson = executeWithFailover(prompt)
                if (rawJson.isBlank()) {
                    _uiState.value = MaherAiRecitationUiState.Error(
                        "لم تصل نتيجة التحليل الصوتي. حاول القراءة بصوت أوضح ثم أعد المحاولة."
                    )
                    return@launch
                }

                val parsed = parseTranscriptJson(rawJson)
                _uiState.value = MaherAiRecitationUiState.Idle
                onTranscribed(parsed)
            } catch (e: TimeoutCancellationException) {
                Log.e(MAHER_AI_TAG, "Maher AI recitation timed out after fallback", e)
                _uiState.value = MaherAiRecitationUiState.Error(
                    "استغرق تحليل الصوت وقتاً أطول من المعتاد. تحقق من الإنترنت وأعد المحاولة."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(MAHER_AI_TAG, "Maher AI recitation failed: ${fullChain(e)}", e)
                _uiState.value = MaherAiRecitationUiState.Error(friendlyArabicError(e))
            }
        }
    }

    private suspend fun executeWithFailover(prompt: Content): String {
        try {
            return withTimeout(MAHER_PRIMARY_TIMEOUT_MS) {
                val buffer = StringBuilder()
                primaryModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) buffer.append(delta)
                }
                val streamed = buffer.toString().trim()
                if (streamed.isNotEmpty()) streamed
                else primaryModel.generateContent(prompt).text.orEmpty().trim()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(MAHER_AI_TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!canFailover(e)) throw e
            Log.w(MAHER_AI_TAG, "Primary model hit transient failure; failing over to flash-lite", e)
        }

        return withTimeout(MAHER_FALLBACK_TIMEOUT_MS) {
            fallbackModel.generateContent(prompt).text.orEmpty().trim()
        }
    }

    private fun fullChain(t: Throwable): String {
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

    private fun isOffline(t: Throwable): Boolean {
        var cur: Throwable? = t
        var depth = 0
        while (cur != null && depth < 6) {
            if (cur is UnknownHostException || cur is SocketTimeoutException) return true
            val msg = cur.message.orEmpty().lowercase()
            if ("unable to resolve host" in msg || "network is unreachable" in msg || "failed to connect" in msg) {
                return true
            }
            cur = cur.cause
            depth++
        }
        return false
    }

    private fun canFailover(e: Exception): Boolean {
        val chain = fullChain(e)
        if ("app check" in chain || "appcheck" in chain || "recaptcha" in chain || MAHER_NON_TRANSIENT_HTTP_REGEX.containsMatchIn(chain)) {
            return false
        }
        if (isOffline(e)) return false
        return e is RequestTimeoutException ||
            e is QuotaExceededException ||
            e is ServerException ||
            "something unexpected" in chain ||
            "unknownexception" in chain ||
            MAHER_TRANSIENT_HTTP_REGEX.containsMatchIn(chain)
    }

    private fun friendlyArabicError(e: Exception): String {
        val chain = fullChain(e)
        val rawDetail = TajweedCoachViewModel.extractCompactDiagnostic(e)
        val diagSuffix = buildString {
            if (rawDetail.isNotBlank()) {
                append("\nالتفاصيل التقنية: ")
                append(rawDetail)
            }
            if ("app check" in chain || "appcheck" in chain || "recaptcha" in chain || "403" in chain || "401" in chain) {
                append("\nحالة التحقق: ")
                append(AppCheckDiagnostics.summaryForDiagnostics())
            }
        }
        return when {
            isOffline(e) || e is IOException ->
                "لا يوجد اتصال مستقر بالإنترنت. تحقق من الشبكة أو استخدم التسميع المباشر المحلي."
            "app check" in chain || "appcheck" in chain || "recaptcha" in chain || "403" in chain || "401" in chain ->
                "رفض الخادم التحقق الأمني لهذه النسخة (AppCheck/403). يمكنك التبديل إلى «التسميع المباشر المحلي» لمتابعة التسميع فوراً.$diagSuffix"
            e is QuotaExceededException || "429" in chain || "quota" in chain ->
                "تشهد خدمة التسميع الذكي ضغطاً مؤقتاً. انتظر بضع ثوانٍ أو استخدم التسميع المباشر المحلي."
            else ->
                "تعذر تحليل التلاوة الصوتية حالياً. قرّب الميكروفون واقرأ بوضوح ثم أعد المحاولة.$diagSuffix"
        }
    }

    companion object {
        fun parseTranscriptJson(raw: String): MaherAiTranscriptResult {
            val cleaned = raw.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            val jsonBody = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
            val obj = JSONObject(jsonBody)
            val transcript = obj.optString("literalTranscript", "").trim()
            val heard = obj.optBoolean("heardSpeech", transcript.isNotBlank()) && transcript.isNotBlank()
            val note = obj.optString("summaryNote", "").trim()
            return MaherAiTranscriptResult(
                heardSpeech = heard,
                literalTranscript = transcript,
                summaryNote = note
            )
        }
    }
}
