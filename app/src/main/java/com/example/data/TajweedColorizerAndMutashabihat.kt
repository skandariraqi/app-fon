package com.example.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/**
 * Deterministic, Zero-AI Tajweed Colorizer inspired by classic Tajweed Mushafs (Wahy / Dar Al-Maarifah).
 * Highlights key Tajweed rules directly inside Uthmani/Arabic Quran text using high-contrast,
 * eye-friendly light & night palettes.
 */
object TajweedColorizer {

    data class TajweedLegendItem(
        val title: String,
        val description: String,
        val lightColor: Color,
        val nightColor: Color
    )

    val legendItems: List<TajweedLegendItem> = listOf(
        TajweedLegendItem(
            title = "المد اللازم والواجب والجائز",
            description = "مدّ 4 إلى 6 حركات (علامة المدّ ٓ)",
            lightColor = Color(0xFFC62828),
            nightColor = Color(0xFFFF7A7A)
        ),
        TajweedLegendItem(
            title = "المد العارض للسكون",
            description = "مدّ 2 أو 4 أو 6 حركات عند الوقف",
            lightColor = Color(0xFFD97706),
            nightColor = Color(0xFFFBBF24)
        ),
        TajweedLegendItem(
            title = "الغُنّة والإدغام والإخفاء",
            description = "النون والميم المشددتان وأحكام النون الساكنة",
            lightColor = Color(0xFF15803D),
            nightColor = Color(0xFF4ADE80)
        ),
        TajweedLegendItem(
            title = "حروف القلقلة (قطب جد)",
            description = "عند السكون أو الوقف على أحد أحرف القلقلة",
            lightColor = Color(0xFF0284C7),
            nightColor = Color(0xFF38BDF8)
        ),
        TajweedLegendItem(
            title = "التفخيم (خص ضغط قظ والراء المفخمة)",
            description = "تسمين صوت الحرف عند النطق به",
            lightColor = Color(0xFF1E40AF),
            nightColor = Color(0xFF93C5FD)
        ),
        TajweedLegendItem(
            title = "حرف لا يُنطق / همزة الوصل",
            description = "ألف الجماعة الصامتة أو همزة الوصل في درج الكلام",
            lightColor = Color(0xFF9CA3AF),
            nightColor = Color(0xFF6B7280)
        )
    )

    private const val SHADDAH = '\u0651'
    private const val SUKUN = '\u0652'
    private const val SMALL_HIGH_ROUNDED_ZERO = '\u06DF'
    private const val SMALL_HIGH_DOTLESS_HEAD_OF_KHAH = '\u06E1' // Uthmani sukun
    private const val MADDAH_ABOVE = '\u0653'
    private const val SMALL_HIGH_MADDA = '\u06E4'
    private const val DAGGER_ALIF = '\u0670'
    private const val FATHA = '\u064E'
    private const val DAMMA = '\u064F'
    private const val KASRA = '\u0650'
    private const val FATHATAN = '\u064B'
    private const val DAMMATAN = '\u064C'
    private const val KASRATAN = '\u064D'
    private const val SMALL_HIGH_MEEM = '\u06E2'
    private const val ALIF_WASLA = '\u0671'

    private val qalqalahLetters = setOf('ق', 'ط', 'ب', 'ج', 'د')
    private val heavyLetters = setOf('خ', 'ص', 'ض', 'غ', 'ط', 'ق', 'ظ')
    private val idghamNoGhunnahLetters = setOf('ل', 'ر')
    private val izharMutlaqLetters = setOf('ي', 'و')
    private val hamzaLetters = setOf('ء', 'أ', 'إ', 'آ')
    private val ghunnahFollowing = setOf(
        'ت', 'ث', 'ج', 'د', 'ذ', 'ز', 'س', 'ش', 'ص', 'ض', 'ط', 'ظ', 'ف', 'ق', 'ك',
        'ي', 'ن', 'م', 'و', 'ب'
    )
    private val maddLetters = setOf('ا', 'و', 'ي', 'ى')

    private fun isDiacritic(ch: Char): Boolean {
        val code = ch.code
        return (code in 0x064B..0x065F) ||
            code == 0x0670 ||
            (code in 0x06D6..0x06ED)
    }

    private data class CharCluster(
        val base: Char,
        val raw: String,
        val startIdx: Int,
        val endIdx: Int
    ) {
        val hasShaddah: Boolean get() = raw.indexOf(SHADDAH) >= 0
        val hasSukun: Boolean get() = raw.indexOf(SUKUN) >= 0 || raw.indexOf(SMALL_HIGH_DOTLESS_HEAD_OF_KHAH) >= 0
        val hasMaddah: Boolean get() = raw.indexOf(MADDAH_ABOVE) >= 0 || raw.indexOf(SMALL_HIGH_MADDA) >= 0
        val hasTanween: Boolean get() = raw.any { it == FATHATAN || it == DAMMATAN || it == KASRATAN }
        val hasFatha: Boolean get() = raw.indexOf(FATHA) >= 0 || raw.indexOf(FATHATAN) >= 0
        val hasDamma: Boolean get() = raw.indexOf(DAMMA) >= 0 || raw.indexOf(DAMMATAN) >= 0
        val hasKasra: Boolean get() = raw.indexOf(KASRA) >= 0 || raw.indexOf(KASRATAN) >= 0
        val hasFathaOrDamma: Boolean get() = hasFatha || hasDamma
        val hasAnyVowel: Boolean get() = raw.any {
            it == FATHA || it == DAMMA || it == KASRA || it == FATHATAN || it == DAMMATAN || it == KASRATAN || it == SHADDAH
        }
        val hasSmallMeem: Boolean get() = raw.indexOf(SMALL_HIGH_MEEM) >= 0
        val hasRoundedZero: Boolean get() = raw.indexOf(SMALL_HIGH_ROUNDED_ZERO) >= 0
        val hasDaggerAlif: Boolean get() = raw.indexOf(DAGGER_ALIF) >= 0
    }

    private fun clusterize(text: String): List<CharCluster> {
        val clusters = mutableListOf<CharCluster>()
        var i = 0
        while (i < text.length) {
            val start = i
            val base = text[i]
            i++
            while (i < text.length && isDiacritic(text[i])) {
                i++
            }
            clusters.add(CharCluster(base = base, raw = text.substring(start, i), startIdx = start, endIdx = i))
        }
        return clusters
    }

    private fun nextNonSpaceIndex(clusters: List<CharCluster>, fromIndex: Int): Int {
        for (j in (fromIndex + 1) until clusters.size) {
            if (!clusters[j].base.isWhitespace()) return j
        }
        return -1
    }

    private fun prevNonSpaceCluster(clusters: List<CharCluster>, fromIndex: Int): CharCluster? {
        for (j in (fromIndex - 1) downTo 0) {
            if (!clusters[j].base.isWhitespace()) return clusters[j]
        }
        return null
    }

    private fun isEndOfWord(clusters: List<CharCluster>, idx: Int): Boolean {
        return idx == clusters.lastIndex || clusters[idx + 1].base.isWhitespace()
    }

    private fun isSameWord(clusters: List<CharCluster>, idxA: Int, idxB: Int): Boolean {
        if (idxA < 0 || idxB < 0 || idxB <= idxA) return false
        for (k in (idxA + 1) until idxB) {
            if (clusters[k].base.isWhitespace()) return false
        }
        return true
    }

    /**
     * Checks if cluster [i] is the shaddah-bearing second Lam of Lafz Al-Jalalah (اللَّه / لِلَّهِ)
     * and whether it should be pronounced heavy (Tafkheem) based on the preceding vowel.
     */
    private fun isHeavyLafzAlJalalahLam(clusters: List<CharCluster>, i: Int): Boolean {
        val c = clusters[i]
        if (c.base != 'ل' || !c.hasShaddah) return false
        val prev = clusters.getOrNull(i - 1) ?: return false
        val next = clusters.getOrNull(i + 1) ?: return false
        if (prev.base != 'ل' || next.base != 'ه') return false
        // Determine vowel right before Lafz Al-Jalalah
        val beforeWordStartIdx = if (i - 2 >= 0 && (clusters[i - 2].base == 'ا' || clusters[i - 2].base == ALIF_WASLA)) {
            i - 2
        } else {
            i - 1
        }
        // If "لِلَّهِ" (first Lam has kasra), always light (Tarqeeq)
        if (prev.hasKasra) return false
        val preceding = prevNonSpaceCluster(clusters, beforeWordStartIdx)
        // At start of verse ("اللَّهُ") -> heavy; after kasra ("بِسْمِ اللَّهِ") -> light; after fatha/damma -> heavy
        return preceding == null || !preceding.hasKasra
    }

    /**
     * Colorizes a single Arabic Ayah string with Wahy-style Tajweed highlights (Hafs 'an 'Asim).
     */
    fun colorize(
        text: String,
        baseTextColor: Color,
        isNight: Boolean
    ): AnnotatedString {
        val colorMadd = if (isNight) Color(0xFFFF7A7A) else Color(0xFFC62828)
        val colorArid = if (isNight) Color(0xFFFBBF24) else Color(0xFFD97706)
        val colorGhunnah = if (isNight) Color(0xFF4ADE80) else Color(0xFF15803D)
        val colorQalqalah = if (isNight) Color(0xFF38BDF8) else Color(0xFF0284C7)
        val colorHeavy = if (isNight) Color(0xFF93C5FD) else Color(0xFF1E40AF)
        val colorSilent = if (isNight) Color(0xFF6B7280) else Color(0xFF9CA3AF)

        val clusters = clusterize(text)
        val lastLetterIdx = clusters.indexOfLast { it.base in '\u0621'..'\u064A' || it.base == ALIF_WASLA }

        return buildAnnotatedString {
            for (i in clusters.indices) {
                val c = clusters[i]
                val nextIdx = nextNonSpaceIndex(clusters, i)
                val next = if (nextIdx >= 0) clusters[nextIdx] else null
                val prev = if (i > 0) clusters[i - 1] else null

                // For Tanween Fath followed by trailing silent Alif/Alif-Maqsura (e.g. "خَيْرًا يَرَهُ"),
                // skip the silent seat to inspect the first letter of the next word.
                val effectiveAfterTanween: CharCluster? = if (c.hasTanween && next != null && nextIdx >= 0) {
                    if ((next.base == 'ا' || next.base == 'ى') && !next.hasAnyVowel && isEndOfWord(clusters, nextIdx)) {
                        val afterSeatIdx = nextNonSpaceIndex(clusters, nextIdx)
                        if (afterSeatIdx >= 0) clusters[afterSeatIdx] else null
                    } else {
                        next
                    }
                } else {
                    next
                }

                // True Madd letter (bare ا/و/ي with matching preceding vowel)
                val isBareMaddLetter = !c.hasAnyVowel && !c.hasSukun && (
                    (c.base == 'ا' && (prev == null || prev.hasFatha || !prev.hasAnyVowel)) ||
                        (c.base == 'و' && prev != null && prev.hasDamma) ||
                        (c.base == 'ي' && prev != null && prev.hasKasra)
                    )
                val isStructuralMadd = isBareMaddLetter && next != null && nextIdx >= 0 && (
                    // Madd Wajib Muttasil or Ja'iz Munfasil (Madd letter followed by Hamza)
                    next.base in hamzaLetters ||
                        // Madd Lazim Kalimi Muthaqqal (Madd letter followed by Shaddah in the SAME word, e.g. الضَّالِّينَ / الْحَاقَّةُ)
                        (next.hasShaddah && isSameWord(clusters, i, nextIdx))
                    )

                // Noon Sakinah helper (exclude Izhar Mutlaq like الدُّنْيَا / بُنْيَانٌ / صِنْوَانٌ / قِنْوَانٌ where ي/و is in same word)
                val isNoonSakinah = c.base == 'ن' && (c.hasSukun || c.hasSmallMeem || !c.hasAnyVowel)
                val isNoonGhunnah = isNoonSakinah && next != null && nextIdx >= 0 &&
                    next.base in ghunnahFollowing &&
                    !(next.base in izharMutlaqLetters && isSameWord(clusters, i, nextIdx))
                val isNoonIdghamWithoutGhunnah = isNoonSakinah && next != null && next.base in idghamNoGhunnahLetters

                val chosenColor: Color? = when {
                    c.base.isWhitespace() -> null

                    // 1. Madd Lazim / Wajib / Ja'iz (explicit Maddah mark OR structural Madd before Hamza/Shaddah)
                    c.hasMaddah || isStructuralMadd -> colorMadd

                    // 2. Ghunnah on Noon/Meem Mushaddadah
                    (c.base == 'ن' || c.base == 'م') && c.hasShaddah -> colorGhunnah

                    // 3. Noon Sakinah with Idgham without Ghunnah (ل / ر) -> assimilated silent Noon
                    isNoonIdghamWithoutGhunnah -> colorSilent

                    // 4. Noon Sakinah Iqlab / Ikhfa / Idgham with Ghunnah (respects Izhar Mutlaq)
                    isNoonGhunnah -> colorGhunnah

                    // 5. Tanween followed by Ikhfa / Idgham with Ghunnah / Iqlab (handles Tanween Fath + silent Alif)
                    c.hasTanween && effectiveAfterTanween != null && effectiveAfterTanween.base in ghunnahFollowing -> colorGhunnah

                    // 6. Meem Sakinah followed by Meem or Ba (Idgham Shafawi / Ikhfa Shafawi)
                    c.base == 'م' && (c.hasSukun || !c.hasAnyVowel) &&
                        next != null && (next.base == 'م' || next.base == 'ب') -> colorGhunnah

                    // 7. Silent letters: Hamzat al-Wasl mid-phrase, rounded zero, silent Alif after Waw al-Jama'ah
                    c.base == ALIF_WASLA && i > 0 -> colorSilent
                    c.hasRoundedZero -> colorSilent
                    c.base == 'ا' && !c.hasAnyVowel && prev?.base == 'و' && isEndOfWord(clusters, i) -> colorSilent

                    // 8. Madd Arid lil-Sukun (long vowel immediately before last letter of the Ayah)
                    lastLetterIdx > 1 && i == lastLetterIdx - 1 &&
                        (c.base in maddLetters || c.hasDaggerAlif) && !c.hasFathaOrDamma -> colorArid

                    // 9. Qalqalah on sukun or on the final stopping letter of the Ayah
                    c.base in qalqalahLetters && (c.hasSukun || i == lastLetterIdx) -> colorQalqalah

                    // 10. Tafkheem (heavy letters, heavy Raa, Raa Sakinah after Fatha/Damma, heavy Lafz Al-Jalalah Lam)
                    c.base in heavyLetters -> colorHeavy
                    c.base == 'ر' && (c.hasFathaOrDamma || (c.hasSukun && prev != null && prev.hasFathaOrDamma)) -> colorHeavy
                    isHeavyLafzAlJalalahLam(clusters, i) -> colorHeavy

                    else -> null
                }

                if (chosenColor != null) {
                    withStyle(SpanStyle(color = chosenColor)) {
                        append(c.raw)
                    }
                } else {
                    withStyle(SpanStyle(color = baseTextColor)) {
                        append(c.raw)
                    }
                }
            }
        }
    }
}

data class MutashabihMatch(
    val surah: Surah,
    val ayah: Ayah,
    val similarityLabel: String,
    val differenceHint: String,
    val sharedWords: Set<String>
)

/**
 * Deterministic Mutashabihat (Similar Verses) Finder for Quran memorizers (Maher-inspired).
 * Combines curated classic Mutashabihat endings/openings with fast normalized token matching
 * across QuranData so memorizers immediately see parallel verses and their exact differences.
 */
object MutashabihatEngine {

    private val diacriticsRegex = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val nonArabicSpaceRegex = Regex("[^\\u0621-\\u064A\\s]")

    private val stopWords = setOf(
        "في", "من", "على", "الى", "عن", "ان", "ما", "لا", "هو", "هم",
        "التي", "الذي", "الذين", "الله", "بما", "كان", "ولم", "وهو", "ثم", "او", "قد", "لكم", "لهم"
    )

    fun normalizeArabic(raw: String): String {
        return raw
            .replace(diacriticsRegex, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ٱ', 'ا')
            .replace('ى', 'ي')
            .replace('ة', 'ه')
            .replace(nonArabicSpaceRegex, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractKeyTokens(normalized: String): List<String> {
        return normalized.split(' ')
            .filter { it.length >= 3 && it !in stopWords }
    }

    /**
     * Finds up to [maxResults] similar Ayahs across the Quran for [targetSurah]:[targetAyah],
     * highlighting shared phrases and exact differing tail/head words.
     */
    fun findSimilarVerses(
        targetSurah: Surah,
        targetAyah: Ayah,
        maxResults: Int = 6
    ): List<MutashabihMatch> {
        val targetNorm = normalizeArabic(targetAyah.text)
        val targetWords = targetNorm.split(' ').filter { it.isNotBlank() }
        if (targetWords.size < 2) return emptyList()

        val targetKeySet = extractKeyTokens(targetNorm).toSet()
        val targetHead = targetWords.take(2).joinToString(" ")
        val targetTail = targetWords.takeLast(2).joinToString(" ")

        data class ScoredCandidate(
            val surah: Surah,
            val ayah: Ayah,
            val score: Int,
            val badge: String,
            val diffHint: String,
            val shared: Set<String>
        )

        val candidates = mutableListOf<ScoredCandidate>()

        for (surah in QuranData.surahs) {
            val ayat = QuranData.getAyatForSurah(surah.id)
            for (ayah in ayat) {
                if (surah.id == targetSurah.id && ayah.number == targetAyah.number) continue
                val norm = normalizeArabic(ayah.text)
                val words = norm.split(' ').filter { it.isNotBlank() }
                if (words.size < 2) continue

                val head = words.take(2).joinToString(" ")
                val tail = words.takeLast(2).joinToString(" ")
                val keySet = extractKeyTokens(norm).toSet()
                val overlap = targetKeySet.intersect(keySet)

                var score = 0
                var badge = "تشابه لفظي"

                if (norm == targetNorm) {
                    score += 100
                    badge = "تطابق تام"
                } else {
                    if (tail == targetTail && targetTail.length >= 6) {
                        score += 40
                        badge = "تشابه في الخاتمة"
                    }
                    if (head == targetHead && targetHead.length >= 6) {
                        score += 35
                        badge = if (score > 40) "تشابه في المطلع والخاتمة" else "تشابه في المطلع"
                    }
                    if (overlap.size >= 2) {
                        score += overlap.size * 10
                    }
                }

                if (score >= 30) {
                    val onlyInTarget = targetKeySet.subtract(keySet).take(3)
                    val onlyInOther = keySet.subtract(targetKeySet).take(3)
                    val diffHint = when {
                        norm == targetNorm -> "الآيتان متطابقتان لفظاً بالكامل؛ انتبه لموضع السورة والسياق."
                        onlyInTarget.isNotEmpty() && onlyInOther.isNotEmpty() ->
                            "الفارق: هنا «${onlyInTarget.joinToString("، ")}» • وفي ${surah.nameArabic}: «${onlyInOther.joinToString("، ")}»"
                        else -> "تشابه قريب في التركيب اللفظي؛ راجع سياق الآيتين معاً."
                    }

                    candidates.add(
                        ScoredCandidate(
                            surah = surah,
                            ayah = ayah,
                            score = score,
                            badge = badge,
                            diffHint = diffHint,
                            shared = overlap
                        )
                    )
                }
            }
        }

        return candidates
            .sortedByDescending { it.score }
            .take(maxResults)
            .map { c ->
                MutashabihMatch(
                    surah = c.surah,
                    ayah = c.ayah,
                    similarityLabel = c.badge,
                    differenceHint = c.diffHint,
                    sharedWords = c.shared
                )
            }
    }

    /**
     * Highlights words that DIFFER from the reference Ayah in bold amber/red so memorizers
     * immediately spot the exact divergence point.
     */
    fun highlightDifferences(
        ayahText: String,
        sharedNormalizedWords: Set<String>,
        baseColor: Color,
        diffColor: Color
    ): AnnotatedString {
        val rawWords = ayahText.trim().split(Regex("\\s+"))
        return buildAnnotatedString {
            rawWords.forEachIndexed { idx, rawWord ->
                val norm = normalizeArabic(rawWord)
                val isDiff = norm.length >= 3 && norm !in stopWords && norm !in sharedNormalizedWords
                if (isDiff) {
                    withStyle(SpanStyle(color = diffColor, fontWeight = FontWeight.Bold)) {
                        append(rawWord)
                    }
                } else {
                    withStyle(SpanStyle(color = baseColor)) {
                        append(rawWord)
                    }
                }
                if (idx < rawWords.lastIndex) append(" ")
            }
        }
    }
}
