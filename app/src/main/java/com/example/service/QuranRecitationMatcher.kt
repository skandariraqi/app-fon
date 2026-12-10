package com.example.service

import com.example.data.MushafPageData
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class WordRecitationStatus {
    HIDDEN,
    REVEALED_CORRECT,
    REVEALED_MISTAKE,
    PEEKED_HINT
}

enum class RecitationMistakeType(val labelArabic: String) {
    WRONG_WORD("خطأ في النطق أو الكلمة"),
    SKIPPED_WORD("تجاوز كلمة أو سقط"),
    HESITATION_HINT("توقف وطلب كشف")
}

data class RecitationWordSlot(
    val globalIndex: Int,
    val surahId: Int,
    val surahName: String,
    val ayahNumber: Int,
    val wordIndexInAyah: Int,
    val displayText: String,
    val normalizedText: String,
    val isFirstInAyah: Boolean,
    val isEndOfAyah: Boolean,
    val status: WordRecitationStatus = WordRecitationStatus.HIDDEN
)

data class RecitationMistakeRecord(
    val id: String,
    val globalWordIndex: Int,
    val surahId: Int,
    val surahName: String,
    val ayahNumber: Int,
    val wordIndexInAyah: Int,
    val expectedWord: String,
    val heardText: String,
    val mistakeType: RecitationMistakeType,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class RecitationAlignmentOutcome(
    val updatedSlots: List<RecitationWordSlot>,
    val newCursorIndex: Int,
    val newMistakes: List<RecitationMistakeRecord>,
    val matchedAnyWord: Boolean,
    val lastMatchedIndex: Int?,
    val flaggedMistakeIndex: Int?
)

/**
 * Pure-Kotlin Quranic Uthmani-to-Spoken-Arabic Alignment & Mistake Detection Engine.
 *
 * Handles:
 *  - Stripping Tashkeel, Quranic stop marks, Tatweel, and normalizing Hamza/Alif/Ya/Ta-Marbuta.
 *  - Uthmani orthography variants (الصلوة -> الصلاة، الحيوة -> الحياة، الزكوة -> الزكاة، الرحمن -> الرحمان، etc.).
 *  - Muqatta'at (الحروف المقطعة) such as الٓمٓ <-> "الف لام ميم", يس <-> "ياسين", طه <-> "طاها".
 *  - Lookahead alignment (detects skipped words) + Levenshtein fuzzy tolerance for spoken STT.
 */
object QuranRecitationMatcher {

    // Standalone Quranic stop/pause signs that shouldn't become separate word slots
    private val standaloneStopSigns = setOf("ۖ", "ۗ", "ۘ", "ۙ", "ۚ", "ۛ", "ۜ", "۞", "۩", "۝")

    // Common Uthmani -> standard spoken Arabic normalizations
    private val uthmaniEquivalents: Map<String, String> = mapOf(
        "الصلوه" to "الصلاه",
        "صلوه" to "صلاه",
        "صلوتهم" to "صلاتهم",
        "صلوتك" to "صلاتك",
        "الزكوه" to "الزكاه",
        "زكوه" to "زكاه",
        "الحيوه" to "الحياه",
        "حيوه" to "حياه",
        "الغدوه" to "الغداه",
        "الربوا" to "الربا",
        "النجوه" to "النجاه",
        "مشكوه" to "مشكاه",
        "الرحمن" to "الرحمان",
        "السموت" to "السماوات",
        "سموت" to "سماوات",
        "ذلك" to "ذالك",
        "ذلكم" to "ذالكم",
        "هذا" to "هاذا",
        "هذه" to "هاذه",
        "هؤلاء" to "هاؤلاء",
        "هولاء" to "هاؤلاء",
        "اولئك" to "اولائك",
        "اوليك" to "اولائك",
        "لكن" to "لاكن",
        "اله" to "الاه",
        "الهكم" to "الاهكم",
        "العلمين" to "العالمين",
        "الشيطن" to "الشيطان",
        "شيطن" to "شيطان",
        "ابرهيم" to "ابراهيم",
        "اسمعيل" to "اسماعيل",
        "اسحق" to "اسحاق",
        "سليمن" to "سليمان",
        "هرون" to "هارون",
        "القرءان" to "القران",
        "قرءان" to "قران",
        "الكتاب" to "الكتاب",
        "الكتب" to "الكتاب",
        "ءامنوا" to "امنوا",
        "ءامن" to "امن",
        "امنو" to "امنوا",
        "قالو" to "قالوا",
        "كانو" to "كانوا"
    )

    // Muqatta'at (disconnected letters) spoken variants recognized by Android Arabic STT
    private val muqattaatSpokenVariants: Map<String, List<String>> = mapOf(
        "الم" to listOf("الم", "الف لام ميم", "الف ل م", "الام ميم"),
        "المص" to listOf("المص", "الف لام ميم صاد"),
        "الر" to listOf("الر", "الف لام را", "الف لام راء"),
        "المر" to listOf("المر", "الف لام ميم را", "الف لام ميم راء"),
        "كهيعص" to listOf("كهيعص", "كاف ها يا عين صاد", "كاف هاء ياء عين صاد"),
        "طه" to listOf("طه", "طاها", "طا ها", "طاء هاء"),
        "طسم" to listOf("طسم", "طا سين ميم", "طاء سين ميم"),
        "طس" to listOf("طس", "طا سين", "طاء سين"),
        "يس" to listOf("يس", "ياسين", "يا سين", "ياء سين"),
        "ص" to listOf("ص", "صاد"),
        "حم" to listOf("حم", "حا ميم", "حاء ميم", "حاميم"),
        "عسق" to listOf("عسق", "عين سين قاف"),
        "ق" to listOf("ق", "قاف"),
        "ن" to listOf("ن", "نون")
    )

    /**
     * Converts a Medina Mushaf page into an ordered list of word slots ready for Maher-style live hiding/revealing.
     */
    fun buildWordSlotsForPage(pageData: MushafPageData): List<RecitationWordSlot> {
        val result = mutableListOf<RecitationWordSlot>()
        var globalIdx = 0

        for (surahOnPage in pageData.surahs) {
            val surah = surahOnPage.surah
            for (ayah in surahOnPage.ayat) {
                val rawTokens = ayah.text
                    .trim()
                    .split(Regex("\\s+"))
                    .filter { token ->
                        token.isNotBlank() &&
                            token !in standaloneStopSigns &&
                            normalizeWord(token).isNotBlank()
                    }

                rawTokens.forEachIndexed { wordIdx, rawWord ->
                    result.add(
                        RecitationWordSlot(
                            globalIndex = globalIdx++,
                            surahId = surah.id,
                            surahName = surah.nameArabic,
                            ayahNumber = ayah.number,
                            wordIndexInAyah = wordIdx,
                            displayText = rawWord,
                            normalizedText = normalizeWord(rawWord),
                            isFirstInAyah = wordIdx == 0,
                            isEndOfAyah = wordIdx == rawTokens.lastIndex,
                            status = WordRecitationStatus.HIDDEN
                        )
                    )
                }
            }
        }
        return result
    }

    /**
     * Normalizes Arabic/Uthmani text into a clean comparison form for spoken-word matching.
     */
    fun normalizeWord(raw: String): String {
        if (raw.isBlank()) return ""
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                // Strip Tatweel, Arabic diacritics (Tashkeel), Quranic annotation signs & non-Arabic punctuation
                '\u0640',
                in '\u0610'..'\u061A',
                in '\u064B'..'\u065F',
                '\u0670', // superscript alif (handled via canonical map & phonetic tolerance)
                in '\u06D6'..'\u06ED',
                '\u200C', '\u200D', '\u200E', '\u200F' -> Unit

                // Normalize Alif / Wasla / Hamza variants
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                // Normalize Ya / Alif Maqsurah
                'ى' -> sb.append('ي')
                // Normalize Ta Marbuta -> Ha
                'ة' -> sb.append('ه')
                // Normalize Hamza seats
                'ؤ' -> sb.append('و')
                'ئ' -> sb.append('ي')
                'ء' -> Unit // spoken Arabic STT frequently drops standalone hamza

                else -> {
                    if (ch in '\u0621'..'\u064A') {
                        sb.append(ch)
                    }
                }
            }
        }
        val cleaned = sb.toString()
        return uthmaniEquivalents[cleaned] ?: cleaned
    }

    fun tokenizeSpokenTranscript(transcript: String): List<String> {
        return transcript
            .trim()
            .split(Regex("[\\s،,.؟!؛:]+"))
            .map { normalizeWord(it) }
            .filter { it.isNotBlank() }
    }

    /**
     * Checks if spoken token(s) starting at [spokenIdx] match [expectedNormalized].
     * Returns the number of spoken tokens consumed (0 = no match, 1 = single-word match, 2-4 = multi-word Muqatta'at or split-word match).
     */
    fun matchTokenCount(
        expectedNormalized: String,
        spokenTokens: List<String>,
        spokenIdx: Int
    ): Int {
        if (spokenIdx >= spokenTokens.size || expectedNormalized.isBlank()) return 0

        // 1. Check Muqatta'at multi-word spoken forms (e.g., "الم" vs ["الف", "لام", "ميم"])
        val muqVariants = muqattaatSpokenVariants[expectedNormalized]
        if (muqVariants != null) {
            for (window in 4 downTo 1) {
                if (spokenIdx + window <= spokenTokens.size) {
                    val phrase = spokenTokens.subList(spokenIdx, spokenIdx + window).joinToString(" ")
                    if (muqVariants.any { it == phrase || similarity(it, phrase) >= 0.85 }) {
                        return window
                    }
                }
            }
        }

        val spoken = spokenTokens[spokenIdx]
        if (wordsMatch(expectedNormalized, spoken)) return 1

        // 2. Check if STT split a single Quran word into two spoken tokens (e.g., "يا ايها" vs "يايها" or "و ان" vs "وان")
        if (spokenIdx + 1 < spokenTokens.size) {
            val joinedTwo = spoken + spokenTokens[spokenIdx + 1]
            if (wordsMatch(expectedNormalized, joinedTwo)) return 2
        }

        return 0
    }

    fun wordsMatch(expectedNorm: String, spokenNorm: String): Boolean {
        if (expectedNorm.isBlank() || spokenNorm.isBlank()) return false
        if (expectedNorm == spokenNorm) return true

        // Handle Uthmani equivalent canonical forms on both sides
        val e = uthmaniEquivalents[expectedNorm] ?: expectedNorm
        val s = uthmaniEquivalents[spokenNorm] ?: spokenNorm
        if (e == s) return true

        // Strip common Uthmani silent ending Alif (e.g., قالوا vs قالو)
        val eTrim = if (e.endsWith("وا") && e.length >= 4) e.dropLast(1) else e
        val sTrim = if (s.endsWith("وا") && s.length >= 4) s.dropLast(1) else s
        if (eTrim == sTrim) return true

        // Short words (1-2 chars like في، من، لا، ما، هو، قل) require strict match or tiny prefix variation
        if (e.length <= 2 || s.length <= 2) {
            return e == s || (abs(e.length - s.length) == 1 && (e.endsWith(s) || s.endsWith(e)) && min(e.length, s.length) >= 2)
        }

        // Standard fuzzy similarity via Levenshtein distance
        val sim = similarity(e, s)
        val threshold = when {
            max(e.length, s.length) <= 4 -> 0.72
            else -> 0.68
        }
        if (sim >= threshold) return true

        // Tolerate STT dropping/adding a leading conjunction (و / ف / ب / ل) on words >= 4 chars
        if (e.length >= 4 && s.length >= 4) {
            val eNoPrefix = if (e[0] in listOf('و', 'ف', 'ب', 'ل')) e.substring(1) else e
            val sNoPrefix = if (s[0] in listOf('و', 'ف', 'ب', 'ل')) s.substring(1) else s
            if (eNoPrefix == sNoPrefix || similarity(eNoPrefix, sNoPrefix) >= 0.76) return true
        }

        return false
    }

    fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 1.0
        val dist = levenshtein(a, b)
        return (1.0 - dist.toDouble() / maxLen.toDouble()).coerceIn(0.0, 1.0)
    }

    private fun levenshtein(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        val prev = IntArray(n + 1) { it }
        val curr = IntArray(n + 1)
        for (i in 1..m) {
            curr[0] = i
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            for (j in 0..n) prev[j] = curr[j]
        }
        return prev[n]
    }

    /**
     * Aligns newly spoken Arabic words from [spokenTranscript] against [slots] starting at [cursorIndex].
     *
     * @param isFinalResult When false (partial live hypothesis), advances eagerly on matches
     *                      without prematurely marking an in-progress word as a mistake.
     *                      When true (utterance settled), flags clear substitutions/wrong words as mistakes.
     */
    fun alignSpokenTranscript(
        slots: List<RecitationWordSlot>,
        cursorIndex: Int,
        spokenTranscript: String,
        isFinalResult: Boolean,
        existingMistakeWordIndices: Set<Int> = emptySet(),
        lookaheadWindow: Int = 4
    ): RecitationAlignmentOutcome {
        if (slots.isEmpty() || cursorIndex >= slots.size) {
            return RecitationAlignmentOutcome(slots, cursorIndex, emptyList(), false, null, null)
        }

        val spokenTokens = tokenizeSpokenTranscript(spokenTranscript)
        if (spokenTokens.isEmpty()) {
            return RecitationAlignmentOutcome(slots, cursorIndex, emptyList(), false, null, null)
        }

        val mutableSlots = slots.toMutableList()
        val addedMistakes = mutableListOf<RecitationMistakeRecord>()
        val seenMistakeIndices = existingMistakeWordIndices.toMutableSet()
        var cursor = cursorIndex
        var sIdx = 0
        var matchedAny = false
        var lastMatched: Int? = null
        var flaggedMistake: Int? = null

        while (sIdx < spokenTokens.size && cursor < mutableSlots.size) {
            // Skip slots already revealed (e.g. from user peek or earlier partial match)
            while (cursor < mutableSlots.size && mutableSlots[cursor].status != WordRecitationStatus.HIDDEN) {
                cursor++
            }
            if (cursor >= mutableSlots.size) break

            // 1. Direct match at current cursor
            val directConsumed = matchTokenCount(mutableSlots[cursor].normalizedText, spokenTokens, sIdx)
            if (directConsumed > 0) {
                mutableSlots[cursor] = mutableSlots[cursor].copy(status = WordRecitationStatus.REVEALED_CORRECT)
                matchedAny = true
                lastMatched = cursor
                cursor++
                sIdx += directConsumed
                continue
            }

            // 2. Lookahead match (user skipped 1..lookaheadWindow words and continued accurately)
            var foundAheadOffset = -1
            var aheadConsumed = 0
            val maxAhead = min(lookaheadWindow, mutableSlots.size - 1 - cursor)
            for (offset in 1..maxAhead) {
                val consumed = matchTokenCount(mutableSlots[cursor + offset].normalizedText, spokenTokens, sIdx)
                if (consumed > 0) {
                    // For larger skips (>=2), confirm if next spoken token also follows or it's final result
                    val confirmed = offset == 1 || isFinalResult || (
                        sIdx + consumed < spokenTokens.size &&
                            cursor + offset + 1 < mutableSlots.size &&
                            matchTokenCount(mutableSlots[cursor + offset + 1].normalizedText, spokenTokens, sIdx + consumed) > 0
                        )
                    if (confirmed) {
                        foundAheadOffset = offset
                        aheadConsumed = consumed
                        break
                    }
                }
            }

            if (foundAheadOffset > 0) {
                // Flag skipped words as mistakes so the user sees exactly what they missed
                for (skipIdx in cursor until (cursor + foundAheadOffset)) {
                    val skippedSlot = mutableSlots[skipIdx]
                    if (skippedSlot.status == WordRecitationStatus.HIDDEN) {
                        mutableSlots[skipIdx] = skippedSlot.copy(status = WordRecitationStatus.REVEALED_MISTAKE)
                        flaggedMistake = skipIdx
                        if (seenMistakeIndices.add(skipIdx)) {
                            addedMistakes.add(
                                RecitationMistakeRecord(
                                    id = "m_${skippedSlot.surahId}_${skippedSlot.ayahNumber}_${skippedSlot.wordIndexInAyah}_$skipIdx",
                                    globalWordIndex = skipIdx,
                                    surahId = skippedSlot.surahId,
                                    surahName = skippedSlot.surahName,
                                    ayahNumber = skippedSlot.ayahNumber,
                                    wordIndexInAyah = skippedSlot.wordIndexInAyah,
                                    expectedWord = skippedSlot.displayText,
                                    heardText = "تم تجاوز الكلمة",
                                    mistakeType = RecitationMistakeType.SKIPPED_WORD
                                )
                            )
                        }
                    }
                }
                val targetIdx = cursor + foundAheadOffset
                mutableSlots[targetIdx] = mutableSlots[targetIdx].copy(status = WordRecitationStatus.REVEALED_CORRECT)
                matchedAny = true
                lastMatched = targetIdx
                cursor = targetIdx + 1
                sIdx += aheadConsumed
                continue
            }

            // 3. Check if spoken token matches a recently recited word (user repeated the previous word to self-correct)
            val isRepeatOfRecent = (max(0, cursor - 2) until cursor).any { prevIdx ->
                matchTokenCount(mutableSlots[prevIdx].normalizedText, spokenTokens, sIdx) > 0
            }
            if (isRepeatOfRecent) {
                sIdx++
                continue
            }

            // 4. On final settled recognition, flag a genuine mismatch at the current word
            if (isFinalResult && spokenTokens[sIdx].length >= 2) {
                val expectedSlot = mutableSlots[cursor]
                if (expectedSlot.status == WordRecitationStatus.HIDDEN) {
                    mutableSlots[cursor] = expectedSlot.copy(status = WordRecitationStatus.REVEALED_MISTAKE)
                    flaggedMistake = cursor
                    if (seenMistakeIndices.add(cursor)) {
                        addedMistakes.add(
                            RecitationMistakeRecord(
                                id = "m_${expectedSlot.surahId}_${expectedSlot.ayahNumber}_${expectedSlot.wordIndexInAyah}_$cursor",
                                globalWordIndex = cursor,
                                surahId = expectedSlot.surahId,
                                surahName = expectedSlot.surahName,
                                ayahNumber = expectedSlot.ayahNumber,
                                wordIndexInAyah = expectedSlot.wordIndexInAyah,
                                expectedWord = expectedSlot.displayText,
                                heardText = spokenTokens[sIdx],
                                mistakeType = RecitationMistakeType.WRONG_WORD
                            )
                        )
                    }
                    cursor++
                }
            }
            sIdx++
        }

        // Advance cursor past any already-revealed words
        while (cursor < mutableSlots.size && mutableSlots[cursor].status != WordRecitationStatus.HIDDEN) {
            cursor++
        }

        return RecitationAlignmentOutcome(
            updatedSlots = mutableSlots,
            newCursorIndex = cursor,
            newMistakes = addedMistakes,
            matchedAnyWord = matchedAny,
            lastMatchedIndex = lastMatched,
            flaggedMistakeIndex = flaggedMistake
        )
    }
}
