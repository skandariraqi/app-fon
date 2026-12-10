package com.example.service

import com.example.data.MushafPageData
import com.example.data.QuranData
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
    val flaggedMistakeIndex: Int?,
    val consumedSpokenPrefix: Boolean = false
)

/**
 * Pure-Kotlin Quranic Uthmani-to-Spoken-Arabic Alignment & Mistake Detection Engine.
 *
 * Handles:
 *  - Stripping Tashkeel, Quranic stop marks, Tatweel, and normalizing Hamza/Alif/Ya/Ta-Marbuta.
 *  - Uthmani dagger-Alif (\u0670) orthography (الصلوٰة -> الصلاه، الكتٰب -> الكتاب، الرَّحْمَٰن -> الرحمان).
 *  - Leading Isti'adhah (الاستعاذة) and Basmalah (البسملة) tolerance at the start of non-Fatihah Surahs.
 *  - Muqatta'at (الحروف المقطعة) such as الٓمٓ <-> "الف لام ميم", يس <-> "ياسين", طه <-> "طاها".
 *  - Multi-hypothesis selection + lookahead alignment + Levenshtein fuzzy tolerance without erasing conjunctions.
 */
object QuranRecitationMatcher {

    // Normalized Isti'adhah and Basmalah preface words that reciters naturally say before Ayah 1
    private val istiadhahWords = listOf("اعوذ", "بالله", "من", "الشيطان", "الرجيم")
    private val basmalahWords = listOf("بسم", "الله", "الرحمان", "الرحيم")

    // Common Uthmani -> standard spoken Arabic normalizations (keys & values contain NO standalone 'ء')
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
        "هولا" to "هاولا",
        "هاولا" to "هاولا",
        "اوليك" to "اولايك",
        "فاوليك" to "فاولايك",
        "واوليك" to "واولايك",
        "لكن" to "لاكن",
        "ولكن" to "ولاكن",
        "اله" to "الاه",
        "الهكم" to "الاهكم",
        "اللاه" to "الله",
        "للاه" to "لله",
        "باللاه" to "بالله",
        "واللاه" to "والله",
        "فاللاه" to "فالله",
        "العلمين" to "العالمين",
        "للعلمين" to "للعالمين",
        "الشيطن" to "الشيطان",
        "شيطن" to "شيطان",
        "ابرهيم" to "ابراهيم",
        "اسمعيل" to "اسماعيل",
        "اسحق" to "اسحاق",
        "سليمن" to "سليمان",
        "هرون" to "هارون",
        "الكتب" to "الكتاب",
        "امنو" to "امنوا",
        "قالو" to "قالوا",
        "كانو" to "كانوا",
        "يايها" to "ياايها"
    )

    // Muqatta'at (disconnected letters) spoken variants recognized by Android Arabic STT
    private val muqattaatSpokenVariants: Map<String, List<String>> = mapOf(
        "الم" to listOf(
            "الم", "الف لام ميم", "الف ل م", "الام ميم", "ال ميم",
            "الف لم", "الميم", "اليم", "ا ل م", "الف لام", "الام"
        ),
        "المص" to listOf("المص", "الف لام ميم صاد", "الف لام ميم ص", "الم صاد"),
        "الر" to listOf("الر", "الف لام را", "الف لام راء", "الرا"),
        "المر" to listOf("المر", "الف لام ميم را", "الف لام ميم راء"),
        "كهيعص" to listOf("كهيعص", "كاف ها يا عين صاد", "كاف ها ياء عين صاد", "كاف هاء ياء عين صاد"),
        "طه" to listOf("طه", "طاها", "طا ها", "طاء هاء", "طا هاء"),
        "طسم" to listOf("طسم", "طا سين ميم", "طاء سين ميم", "طاسين ميم"),
        "طس" to listOf("طس", "طا سين", "طاء سين", "طاسين"),
        "يس" to listOf("يس", "ياسين", "يا سين", "ياء سين"),
        "ص" to listOf("ص", "صاد"),
        "حم" to listOf("حم", "حا ميم", "حاء ميم", "حاميم"),
        "عسق" to listOf("عسق", "عين سين قاف"),
        "ق" to listOf("ق", "قاف"),
        "ن" to listOf("ن", "نون")
    )

    /**
     * Converts a Medina Mushaf page into an ordered list of word slots ready for Maher-style live hiding/revealing.
     * Uses the canonical [QuranData.splitAyahWords] tokenizer so word indices stay consistent across screens.
     */
    fun buildWordSlotsForPage(pageData: MushafPageData): List<RecitationWordSlot> {
        val result = mutableListOf<RecitationWordSlot>()
        var globalIdx = 0

        for (surahOnPage in pageData.surahs) {
            val surah = surahOnPage.surah
            for (ayah in surahOnPage.ayat) {
                val rawTokens = QuranData.splitAyahWords(ayah.text)
                    .filter { token -> normalizeWord(token).isNotBlank() }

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
     * Properly expands Uthmani dagger-Alif (\u0670) while handling ىٰ and وٰة orthography.
     */
    fun normalizeWord(raw: String): String {
        if (raw.isBlank()) return ""
        val sb = StringBuilder(raw.length)
        var lastRawBaseChar = '\u0000'
        for (i in raw.indices) {
            val ch = raw[i]
            when (ch) {
                // Strip Tatweel, Arabic diacritics (Tashkeel), Quranic annotation signs & direction marks
                '\u0640',
                in '\u0610'..'\u061A',
                in '\u064B'..'\u065F',
                in '\u06D6'..'\u06ED',
                '\u200C', '\u200D', '\u200E', '\u200F' -> Unit

                // Superscript dagger Alif (ا خنجرية): spoken as Alif except over ى (علىٰ) or وٰة (الصلوٰة)
                '\u0670' -> {
                    when {
                        lastRawBaseChar == 'ى' -> Unit // already represented by 'ي'
                        lastRawBaseChar == 'و' && sb.isNotEmpty() && sb[sb.length - 1] == 'و' -> {
                            // Uthmani الصلوٰة / الزكوٰة / الحيوٰة: replace silent seat 'و' with 'ا'
                            sb.setCharAt(sb.length - 1, 'ا')
                        }
                        sb.isNotEmpty() && sb[sb.length - 1] != 'ا' -> {
                            sb.append('ا')
                        }
                    }
                }

                // Normalize Alif / Wasla / Hamza variants
                'أ', 'إ', 'آ', 'ٱ' -> {
                    sb.append('ا')
                    lastRawBaseChar = ch
                }
                // Normalize Ya / Alif Maqsurah
                'ى' -> {
                    sb.append('ي')
                    lastRawBaseChar = 'ى'
                }
                // Normalize Ta Marbuta -> Ha
                'ة' -> {
                    sb.append('ه')
                    lastRawBaseChar = 'ة'
                }
                // Normalize Hamza seats
                'ؤ' -> {
                    sb.append('و')
                    lastRawBaseChar = 'ؤ'
                }
                'ئ' -> {
                    sb.append('ي')
                    lastRawBaseChar = 'ئ'
                }
                'ء' -> Unit // spoken Arabic STT frequently drops standalone hamza

                else -> {
                    if (ch in '\u0621'..'\u064A') {
                        sb.append(ch)
                        lastRawBaseChar = ch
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
            for (window in 5 downTo 1) {
                if (spokenIdx + window <= spokenTokens.size) {
                    val phrase = spokenTokens.subList(spokenIdx, spokenIdx + window).joinToString(" ")
                    if (muqVariants.any { it == phrase || similarity(it, phrase) >= 0.82 }) {
                        return window
                    }
                }
            }
        }

        val spoken = spokenTokens[spokenIdx]
        if (wordsMatch(expectedNormalized, spoken)) return 1

        // 2. Check if STT split a single Quran word into two spoken tokens (e.g., "يا ايها" vs "ياايها" or "و ان" vs "وان")
        if (spokenIdx + 1 < spokenTokens.size) {
            val joinedTwo = spoken + spokenTokens[spokenIdx + 1]
            if (wordsMatch(expectedNormalized, joinedTwo)) return 2
        }

        return 0
    }

    fun wordsMatch(expectedNorm: String, spokenNorm: String): Boolean {
        if (expectedNorm.isBlank() || spokenNorm.isBlank()) return false
        if (expectedNorm == spokenNorm) return true

        val e = uthmaniEquivalents[expectedNorm] ?: expectedNorm
        val s = uthmaniEquivalents[spokenNorm] ?: spokenNorm
        if (e == s) return true

        // Strip common Uthmani silent ending Alif (e.g., قالوا vs قالو)
        val eTrim = if (e.endsWith("وا") && e.length >= 4) e.dropLast(1) else e
        val sTrim = if (s.endsWith("وا") && s.length >= 4) s.dropLast(1) else s
        if (eTrim == sTrim) return true

        // Short words (1-2 chars like في، من، لا، ما، هو، قل) require strict match
        if (e.length <= 2 || s.length <= 2) {
            return e == s
        }

        // Preserve critical Quranic Mutashabihat conjunction contrast (e.g., وَقَالَ vs فَقَالَ, وَلَمَّا vs فَلَمَّا)
        if (e.length == s.length && e.drop(1) == s.drop(1)) {
            val f1 = e[0]
            val f2 = s[0]
            if ((f1 == 'و' && f2 == 'ف') || (f1 == 'ف' && f2 == 'و')) {
                return false
            }
        }

        // Standard fuzzy similarity via Levenshtein distance (preserves conjunctions like و/ف/ب/ل)
        val sim = similarity(e, s)
        val threshold = when {
            max(e.length, s.length) <= 4 -> 0.74
            else -> 0.70
        }
        return sim >= threshold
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
     * Evaluates multiple SpeechRecognizer hypotheses and chooses the one that aligns best
     * with the expected Quranic words at [cursorIndex].
     */
    fun alignBestHypothesis(
        slots: List<RecitationWordSlot>,
        cursorIndex: Int,
        hypotheses: List<String>,
        isFinalResult: Boolean,
        existingMistakeWordIndices: Set<Int> = emptySet(),
        lookaheadWindow: Int = 4
    ): RecitationAlignmentOutcome {
        val valid = hypotheses.map { it.trim() }.filter { it.isNotBlank() }
        if (valid.isEmpty()) {
            return RecitationAlignmentOutcome(slots, cursorIndex, emptyList(), false, null, null)
        }
        if (valid.size == 1) {
            return alignSpokenTranscript(
                slots = slots,
                cursorIndex = cursorIndex,
                spokenTranscript = valid.first(),
                isFinalResult = isFinalResult,
                existingMistakeWordIndices = existingMistakeWordIndices,
                lookaheadWindow = lookaheadWindow
            )
        }

        var bestOutcome: RecitationAlignmentOutcome? = null
        var bestScore = Int.MIN_VALUE

        for (candidate in valid) {
            val outcome = alignSpokenTranscript(
                slots = slots,
                cursorIndex = cursorIndex,
                spokenTranscript = candidate,
                isFinalResult = isFinalResult,
                existingMistakeWordIndices = existingMistakeWordIndices,
                lookaheadWindow = lookaheadWindow
            )
            val newlyCorrect = outcome.updatedSlots.indices.count { idx ->
                slots[idx].status == WordRecitationStatus.HIDDEN &&
                    outcome.updatedSlots[idx].status == WordRecitationStatus.REVEALED_CORRECT
            }
            val score = (newlyCorrect * 100) +
                (if (outcome.consumedSpokenPrefix) 15 else 0) -
                (outcome.newMistakes.size * 35)

            if (bestOutcome == null || score > bestScore) {
                bestOutcome = outcome
                bestScore = score
            }
        }
        return bestOutcome!!
    }

    /**
     * Aligns newly spoken Arabic words from [spokenTranscript] against [slots] starting at [cursorIndex].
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
        var consumedPreface = false
        var lastMatched: Int? = null
        var flaggedMistake: Int? = null

        // Skip leading Isti'adhah ("أعوذ بالله من الشيطان الرجيم") and Basmalah ("بسم الله الرحمن الرحيم")
        // when the user starts reciting at the beginning of a Surah (other than Al-Fatihah Ayah 1).
        while (cursor < mutableSlots.size && mutableSlots[cursor].status != WordRecitationStatus.HIDDEN) {
            cursor++
        }
        if (cursor < mutableSlots.size) {
            val currentSlot = mutableSlots[cursor]
            val isAtSurahStart = currentSlot.ayahNumber == 1 && currentSlot.wordIndexInAyah == 0
            val allowBasmalahSkip = isAtSurahStart && currentSlot.surahId != 1 && currentSlot.surahId != 9
            val allowIstiadhahSkip = cursor == 0 || isAtSurahStart

            if (allowIstiadhahSkip) {
                while (sIdx < spokenTokens.size && isPrefaceWord(spokenTokens[sIdx], istiadhahWords)) {
                    // Stop skipping if the word actually matches the expected Surah word directly
                    if (matchTokenCount(currentSlot.normalizedText, spokenTokens, sIdx) > 0) break
                    sIdx++
                    consumedPreface = true
                }
            }
            if (allowBasmalahSkip) {
                while (sIdx < spokenTokens.size && isPrefaceWord(spokenTokens[sIdx], basmalahWords)) {
                    if (matchTokenCount(currentSlot.normalizedText, spokenTokens, sIdx) > 0) break
                    sIdx++
                    consumedPreface = true
                }
            }
        }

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

            // 3. Check if spoken token matches a recently recited word (user repeated up to 6 recent words to self-correct / resume)
            val isRepeatOfRecent = (max(0, cursor - 6) until cursor).any { prevIdx ->
                matchTokenCount(mutableSlots[prevIdx].normalizedText, spokenTokens, sIdx) > 0
            }
            if (isRepeatOfRecent) {
                consumedPreface = true
                sIdx++
                continue
            }

            // 3.5. Live substitution detection: user pronounced a wrong word at [cursor] and moved directly to [cursor + 1]
            val nextSpokenMatchesNextExpected =
                sIdx + 1 < spokenTokens.size &&
                    cursor + 1 < mutableSlots.size &&
                    spokenTokens[sIdx].length >= 2 &&
                    matchTokenCount(mutableSlots[cursor + 1].normalizedText, spokenTokens, sIdx + 1) > 0
            if (nextSpokenMatchesNextExpected) {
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
                    sIdx++
                    continue
                }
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
            flaggedMistakeIndex = flaggedMistake,
            consumedSpokenPrefix = consumedPreface
        )
    }

    private fun isPrefaceWord(token: String, dictionary: List<String>): Boolean {
        return dictionary.any { wordsMatch(it, token) }
    }
}
