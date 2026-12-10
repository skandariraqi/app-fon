package com.example.data

import com.example.service.MemorizeStatus
import kotlin.random.Random

enum class HifzQuizMode(val titleArabic: String, val subtitle: String) {
    COMPLETE_NEXT_AYAH("أكمل الآية التالية", "يُعرض نص آية وتختار الآية التي تليها مباشرة"),
    IDENTIFY_SURAH("أي سورة هذه؟", "يُعرض نص آية وتُحدد اسم السورة التي وردت فيها"),
    MISSING_WORD("الكلمة الناقصة", "تختار الكلمة القرآنية الصحيحة لإكمال الآية")
}

enum class HifzQuizScope(val label: String) {
    CURRENT_SURAH("السورة الحالية"),
    JUZ_AMMA("جزء عمّ (78–114)"),
    MEMORIZED_SURAHS("السور المحفوظة"),
    ALL_QURAN("القرآن كاملاً")
}

data class HifzQuizQuestion(
    val id: String,
    val mode: HifzQuizMode,
    val surah: Surah,
    val ayahNumber: Int,
    val promptLabel: String,
    val promptText: String,
    val options: List<String>,
    val correctOptionIndex: Int,
    val revealFullAnswer: String
)

/**
 * Deterministic, 100% offline, zero-AI Quran Hifz Auto-Quiz Generator.
 * Builds active-recall questions directly from authentic bundled Uthmani Quran text.
 */
object HifzQuizEngine {

    fun hasTrackedSurahs(memoMap: Map<Int, MemorizeStatus>): Boolean {
        return memoMap.values.any { st ->
            st == MemorizeStatus.MEMORIZED || st == MemorizeStatus.MEMORIZING || st == MemorizeStatus.NEEDS_REVIEW
        }
    }

    fun generateSession(
        mode: HifzQuizMode,
        scope: HifzQuizScope,
        currentSurahId: Int,
        memoMap: Map<Int, MemorizeStatus>,
        questionCount: Int = 8,
        random: Random = Random.Default
    ): List<HifzQuizQuestion> {
        val candidateSurahs = resolveCandidateSurahs(scope, currentSurahId, memoMap)
        if (candidateSurahs.isEmpty()) return emptyList()

        // Collect valid (Surah, AyatList) pools
        val pools = candidateSurahs.mapNotNull { surah ->
            val ayat = QuranData.getAyatForSurah(surah.id).filter { it.text.isNotBlank() }
            if (ayat.size >= 2) surah to ayat else null
        }
        if (pools.isEmpty()) return emptyList()

        // Build normalized Ayah -> set of Surah IDs across Quran so IDENTIFY_SURAH never asks ambiguous duplicate verses
        val multiSurahNormalizedTexts: Set<String> = if (mode == HifzQuizMode.IDENTIFY_SURAH) {
            val surahsByAyahNorm = HashMap<String, MutableSet<Int>>()
            for (s in QuranData.surahs) {
                for (a in QuranData.getAyatForSurah(s.id)) {
                    val norm = MutashabihatEngine.normalizeArabic(a.text)
                    if (norm.isNotBlank()) {
                        surahsByAyahNorm.getOrPut(norm) { mutableSetOf() }.add(s.id)
                    }
                }
            }
            surahsByAyahNorm.filterValues { it.size > 1 }.keys
        } else {
            emptySet()
        }

        // Also build a broader fallback distractor pool across nearby/Juz Amma Surahs
        val fallbackPoolSurahs = if (pools.size >= 4) {
            pools
        } else {
            val ids = pools.map { it.first.id }.toSet()
            val extra = QuranData.surahs
                .filter { it.id !in ids }
                .shuffled(random)
                .take(8)
                .mapNotNull { s ->
                    val a = QuranData.getAyatForSurah(s.id).filter { it.text.isNotBlank() }
                    if (a.size >= 2) s to a else null
                }
            pools + extra
        }

        val questions = mutableListOf<HifzQuizQuestion>()
        val usedKeys = mutableSetOf<String>()
        var attempts = 0
        val maxAttempts = questionCount * 16

        while (questions.size < questionCount && attempts < maxAttempts) {
            attempts++
            val (surah, ayat) = pools[random.nextInt(pools.size)]
            val question = when (mode) {
                HifzQuizMode.COMPLETE_NEXT_AYAH -> buildNextAyahQuestion(surah, ayat, fallbackPoolSurahs, random)
                HifzQuizMode.IDENTIFY_SURAH -> buildIdentifySurahQuestion(surah, ayat, multiSurahNormalizedTexts, random)
                HifzQuizMode.MISSING_WORD -> buildMissingWordQuestion(surah, ayat, fallbackPoolSurahs, random)
            } ?: continue

            val dedupeKey = "${question.surah.id}:${question.ayahNumber}:${question.mode.name}"
            if (dedupeKey in usedKeys) continue
            usedKeys.add(dedupeKey)
            questions.add(question)
        }

        return questions
    }

    private fun resolveCandidateSurahs(
        scope: HifzQuizScope,
        currentSurahId: Int,
        memoMap: Map<Int, MemorizeStatus>
    ): List<Surah> {
        return when (scope) {
            HifzQuizScope.CURRENT_SURAH -> {
                listOfNotNull(QuranData.surahs.find { it.id == currentSurahId })
            }
            HifzQuizScope.JUZ_AMMA -> {
                QuranData.surahs.filter { it.id in 78..114 }
            }
            HifzQuizScope.MEMORIZED_SURAHS -> {
                val matched = QuranData.surahs.filter { s ->
                    val st = memoMap[s.id]
                    st == MemorizeStatus.MEMORIZED || st == MemorizeStatus.MEMORIZING || st == MemorizeStatus.NEEDS_REVIEW
                }
                if (matched.isNotEmpty()) matched else QuranData.surahs.filter { it.id in 78..114 }
            }
            HifzQuizScope.ALL_QURAN -> QuranData.surahs
        }
    }

    private fun buildNextAyahQuestion(
        surah: Surah,
        ayat: List<Ayah>,
        fallbackPools: List<Pair<Surah, List<Ayah>>>,
        random: Random
    ): HifzQuizQuestion? {
        if (ayat.size < 2) return null
        val idx = random.nextInt(ayat.size - 1)
        val promptAyah = ayat[idx]
        val nextAyah = ayat[idx + 1]

        // Collect 3 distinct distractor ayat (prefer same Surah first, then fallback pool)
        val sameSurahDistractors = ayat
            .filter { it.number != promptAyah.number && it.number != nextAyah.number && it.text != nextAyah.text }
            .shuffled(random)
            .map { it.text }
            .distinct()

        val distractors = mutableListOf<String>()
        distractors.addAll(sameSurahDistractors.take(3))

        if (distractors.size < 3) {
            val extra = fallbackPools
                .flatMap { it.second }
                .map { it.text }
                .filter { it != promptAyah.text && it != nextAyah.text && it !in distractors }
                .shuffled(random)
                .distinct()
            distractors.addAll(extra.take(3 - distractors.size))
        }
        if (distractors.size < 3) return null

        val allOptions = (distractors.take(3) + nextAyah.text).shuffled(random)
        val correctIndex = allOptions.indexOf(nextAyah.text)
        if (correctIndex < 0) return null

        return HifzQuizQuestion(
            id = "next_${surah.id}_${promptAyah.number}",
            mode = HifzQuizMode.COMPLETE_NEXT_AYAH,
            surah = surah,
            ayahNumber = promptAyah.number,
            promptLabel = "سورة ${surah.nameArabic} • ما الآية التي تلي الآية ${promptAyah.number}؟",
            promptText = "﴿${promptAyah.text}﴾",
            options = allOptions.map { trimOptionText(it) },
            correctOptionIndex = correctIndex,
            revealFullAnswer = "سورة ${surah.nameArabic} (${nextAyah.number}): ﴿${nextAyah.text}﴾"
        )
    }

    private fun buildIdentifySurahQuestion(
        surah: Surah,
        ayat: List<Ayah>,
        multiSurahNormalizedTexts: Set<String>,
        random: Random
    ): HifzQuizQuestion? {
        val uniqueEligible = ayat.filter { ayah ->
            val norm = MutashabihatEngine.normalizeArabic(ayah.text)
            norm.length >= 12 &&
                norm !in multiSurahNormalizedTexts &&
                QuranData.splitAyahWords(ayah.text).size >= 3
        }
        val eligible = uniqueEligible.ifEmpty {
            ayat.filter { MutashabihatEngine.normalizeArabic(it.text) !in multiSurahNormalizedTexts }
        }
        if (eligible.isEmpty()) return null

        val chosen = eligible[random.nextInt(eligible.size)]
        val sameSectionSurahs = QuranData.surahs
            .filter { it.id != surah.id }
            .sortedBy { kotlin.math.abs(it.id - surah.id) }
            .take(18)
            .shuffled(random)
            .take(3)

        if (sameSectionSurahs.size < 3) return null
        val optionSurahs = (sameSectionSurahs + surah).shuffled(random)
        val correctIndex = optionSurahs.indexOfFirst { it.id == surah.id }
        if (correctIndex < 0) return null

        return HifzQuizQuestion(
            id = "surah_${surah.id}_${chosen.number}",
            mode = HifzQuizMode.IDENTIFY_SURAH,
            surah = surah,
            ayahNumber = chosen.number,
            promptLabel = "في أي سورة وردت هذه الآية الكريمة؟",
            promptText = "﴿${chosen.text}﴾",
            options = optionSurahs.map { "سورة ${it.nameArabic}" },
            correctOptionIndex = correctIndex,
            revealFullAnswer = "سورة ${surah.nameArabic} • الآية ${chosen.number}"
        )
    }

    private fun buildMissingWordQuestion(
        surah: Surah,
        ayat: List<Ayah>,
        fallbackPools: List<Pair<Surah, List<Ayah>>>,
        random: Random
    ): HifzQuizQuestion? {
        val eligible = ayat.filter { ayah ->
            QuranData.splitAyahWords(ayah.text).count { w ->
                MutashabihatEngine.normalizeArabic(w).length >= 3
            } >= 3
        }
        if (eligible.isEmpty()) return null
        val chosen = eligible[random.nextInt(eligible.size)]
        val words = QuranData.splitAyahWords(chosen.text)
        val candidateIndices = words.indices.filter { MutashabihatEngine.normalizeArabic(words[it]).length >= 3 }
        if (candidateIndices.isEmpty()) return null

        val blankIdx = candidateIndices[random.nextInt(candidateIndices.size)]
        val correctWord = words[blankIdx]
        val correctNorm = MutashabihatEngine.normalizeArabic(correctWord)
        val maskedAyah = words.mapIndexed { i, w -> if (i == blankIdx) "________" else w }.joinToString(" ")

        // Gather realistic distractor Quranic words deduplicated by normalized form (no duplicate Tashkeel variants)
        val seenNorms = mutableSetOf(correctNorm)
        val rawCandidates = (
            ayat.flatMap { QuranData.splitAyahWords(it.text) } +
                fallbackPools.take(5).flatMap { pair -> pair.second.take(12).flatMap { QuranData.splitAyahWords(it.text) } }
            ).shuffled(random)

        val distractorWords = mutableListOf<String>()
        for (candidate in rawCandidates) {
            val norm = MutashabihatEngine.normalizeArabic(candidate)
            if (norm.length >= 3 && seenNorms.add(norm)) {
                distractorWords.add(candidate)
                if (distractorWords.size == 3) break
            }
        }

        if (distractorWords.size < 3) return null
        val allOptions = (distractorWords + correctWord).shuffled(random)
        val correctIndex = allOptions.indexOf(correctWord)
        if (correctIndex < 0) return null

        return HifzQuizQuestion(
            id = "word_${surah.id}_${chosen.number}_$blankIdx",
            mode = HifzQuizMode.MISSING_WORD,
            surah = surah,
            ayahNumber = chosen.number,
            promptLabel = "سورة ${surah.nameArabic} (آية ${chosen.number}) • اختر الكلمة الصحيحة:",
            promptText = "﴿$maskedAyah﴾",
            options = allOptions,
            correctOptionIndex = correctIndex,
            revealFullAnswer = "﴿${chosen.text}﴾"
        )
    }

    private fun trimOptionText(raw: String): String {
        return if (raw.length <= 130) raw else raw.take(127).trimEnd() + "…"
    }
}
