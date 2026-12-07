package com.example.service

import kotlin.math.abs

data class MirasInput(
    val netEstateAmount: Double,
    val deceasedIsMale: Boolean = true,
    val hasSpouse: Boolean = false,
    val hasFather: Boolean = false,
    val hasMother: Boolean = false,
    val sonsCount: Int = 0,
    val daughtersCount: Int = 0
)

data class MirasHeirShare(
    val heirLabel: String,
    val count: Int,
    val fractionLabel: String,
    val totalPercent: Double,
    val totalAmount: Double,
    val perPersonAmount: Double,
    val basisNote: String
)

data class MirasCalculationResult(
    val shares: List<MirasHeirShare>,
    val adjustmentNote: String,
    val hasAwl: Boolean = false,
    val hasRadd: Boolean = false
)

/**
 * Deterministic Islamic Inheritance (Faraid / Miras) Calculation Engine.
 * Covers the primary Quranic heirs (Spouse, Father, Mother, Sons, Daughters) according to
 * Surah An-Nisa (11-12), including Awl (العول), Radd (الرد), and Ta'seeb (التعصيب).
 */
object MirasCalculatorEngine {

    fun calculate(input: MirasInput): MirasCalculationResult {
        val estate = input.netEstateAmount.coerceAtLeast(0.0)
        val sons = input.sonsCount.coerceAtLeast(0)
        val daughters = input.daughtersCount.coerceAtLeast(0)
        val hasChildren = sons > 0 || daughters > 0

        if (estate <= 0.0 || (!input.hasSpouse && !input.hasFather && !input.hasMother && !hasChildren)) {
            return MirasCalculationResult(
                shares = emptyList(),
                adjustmentNote = "أدخل صافي التركة بعد الديون والوصية واختر الورثة لحساب الأنصبة."
            )
        }

        // Fixed Fard shares (using fractional weights summing toward 1.0)
        data class DraftShare(
            val label: String,
            val count: Int,
            val fractionLabel: String,
            var weight: Double,
            val basis: String,
            val isSpouse: Boolean = false
        )

        val drafts = mutableListOf<DraftShare>()

        // 1. Spouse (الزوج أو الزوجة)
        if (input.hasSpouse) {
            if (input.deceasedIsMale) {
                // Surviving wife
                val w = if (hasChildren) 1.0 / 8.0 else 1.0 / 4.0
                val lbl = if (hasChildren) "الثُمن (1/8)" else "الرُبع (1/4)"
                val basis = if (hasChildren) "لوجود الفرع الوارث [النساء: 12]" else "لعدم وجود الفرع الوارث [النساء: 12]"
                drafts.add(DraftShare("الزوجة", 1, lbl, w, basis, isSpouse = true))
            } else {
                // Surviving husband
                val w = if (hasChildren) 1.0 / 4.0 else 1.0 / 2.0
                val lbl = if (hasChildren) "الرُبع (1/4)" else "النصف (1/2)"
                val basis = if (hasChildren) "لوجود الفرع الوارث [النساء: 12]" else "لعدم وجود الفرع الوارث [النساء: 12]"
                drafts.add(DraftShare("الزوج", 1, lbl, w, basis, isSpouse = true))
            }
        }

        // 2. Mother (الأم) — including Umariyyatan when only Spouse + Father + Mother exist
        val isUmariyyah = input.hasSpouse && input.hasFather && input.hasMother && !hasChildren
        if (input.hasMother) {
            when {
                hasChildren -> drafts.add(
                    DraftShare("الأم", 1, "السُدس (1/6)", 1.0 / 6.0, "فرضها السُدس لوجود الفرع الوارث [النساء: 11]")
                )
                isUmariyyah -> {
                    val spouseW = drafts.first { it.isSpouse }.weight
                    val remAfterSpouse = 1.0 - spouseW
                    drafts.add(
                        DraftShare("الأم", 1, "ثُلث الباقي (المسألة العُمرية)", remAfterSpouse / 3.0, "ثُلث الباقي بعد نصيب الزوج/الزوجة قضاءً من عمر رضي الله عنه")
                    )
                }
                else -> drafts.add(
                    DraftShare("الأم", 1, "الثُلث (1/3)", 1.0 / 3.0, "فرضها الثُلث لعدم وجود فرع وارث أو جمع من الإخوة [النساء: 11]")
                )
            }
        }

        // 3. Father (الأب) — Fixed 1/6 if sons exist; 1/6 + remainder if only daughters; pure Asabah if no children
        var fatherTakesResidue = false
        if (input.hasFather) {
            if (hasChildren) {
                drafts.add(
                    DraftShare("الأب", 1, "السُدس (1/6)" + if (sons == 0) " + الباقي تعصيباً" else "", 1.0 / 6.0, "السدس فرضاً لوجود الفرع الوارث [النساء: 11]")
                )
                if (sons == 0) fatherTakesResidue = true
            } else {
                fatherTakesResidue = true
            }
        }

        // 4. Daughters alone without sons (fixed Fard: 1/2 for 1 daughter, 2/3 for 2+)
        if (daughters > 0 && sons == 0) {
            val w = if (daughters == 1) 1.0 / 2.0 else 2.0 / 3.0
            val lbl = if (daughters == 1) "النصف (1/2)" else "الثُلثان (2/3)"
            val title = if (daughters == 1) "البنت" else "البنات ($daughters)"
            drafts.add(DraftShare(title, daughters, lbl, w, "فرض البنات عند عدم المعصّب [النساء: 11]"))
        }

        val fixedSum = drafts.sumOf { it.weight }
        var remaining = (1.0 - fixedSum).coerceAtLeast(0.0)
        var hasAwl = false
        var hasRadd = false
        var note = "قُسمت التركة وفق الفروض الشرعية المقررة في سورة النساء (11–12)."

        // 5. Distribute remaining by Ta'seeb (الأبناء أولاً، ثم الأب إن لم يوجد ابن)
        if (sons > 0) {
            if (remaining > 1e-6) {
                val totalUnits = (sons * 2) + daughters
                val sonsWeight = remaining * (sons * 2.0 / totalUnits.toDouble())
                val daughtersWeight = remaining * (daughters.toDouble() / totalUnits.toDouble())
                val sonTitle = if (sons == 1) "الابن" else "الأبناء ($sons)"
                drafts.add(
                    DraftShare(
                        sonTitle,
                        sons,
                        if (daughters > 0) "تعصيباً (للذكر مثل حظ الأنثيين)" else "الباقي تعصيباً",
                        sonsWeight,
                        "يُوصِيكُمُ اللَّهُ فِي أَوْلَادِكُمْ لِلذَّكَرِ مِثْلُ حَظِّ الْأُنثَيَيْنِ [النساء: 11]"
                    )
                )
                if (daughters > 0) {
                    val dTitle = if (daughters == 1) "البنت" else "البنات ($daughters)"
                    drafts.add(
                        DraftShare(
                            dTitle,
                            daughters,
                            "تعصيباً بالغير (مع الإخوة)",
                            daughtersWeight,
                            "ترث بالتعصيب مع الابن للذكر مثل حظ الأنثيين [النساء: 11]"
                        )
                    )
                }
                remaining = 0.0
            }
        } else if (fatherTakesResidue) {
            if (remaining > 1e-6) {
                val existingFather = drafts.find { it.label == "الأب" }
                if (existingFather != null) {
                    existingFather.weight += remaining
                } else {
                    drafts.add(DraftShare("الأب", 1, "الباقي تعصيباً", remaining, "أولى رجل ذكر لعدم وجود الابن"))
                }
                remaining = 0.0
            }
        }

        // 6. Check Awl (العول — sum > 1.0)
        val totalWeight = drafts.sumOf { it.weight }
        if (totalWeight > 1.0 + 1e-6) {
            hasAwl = true
            drafts.forEach { it.weight /= totalWeight }
            note = "دخلت المسألة في «العَول» (زيادة مجموع الفروض على أصل المسألة)، فتم تخفيض الأنصبة بنسبة متساوية عادلة."
        } else if (remaining > 1e-6) {
            // 7. Check Radd (الرد — surplus goes back to non-spouse Quranic heirs proportionally)
            val nonSpouseHeirs = drafts.filter { !it.isSpouse }
            if (nonSpouseHeirs.isNotEmpty()) {
                hasRadd = true
                val nonSpouseSum = nonSpouseHeirs.sumOf { it.weight }
                if (nonSpouseSum > 0.0) {
                    nonSpouseHeirs.forEach { heir ->
                        heir.weight += remaining * (heir.weight / nonSpouseSum)
                    }
                    note = "دخلت المسألة في «الرّد»؛ إذ رُدّ الفائض من التركة على أصحاب الفروض من غير الزوجين بنسبة فروضهم."
                }
            } else {
                note = "يتبقى ما نسبته ${String.format(java.util.Locale.US, "%.1f", remaining * 100)}% بعد نصيب أحد الزوجين، ويؤول لأقرب العصبات (كالإخوة أو الأعمام)؛ يُرجى مراجعة قاضٍ شرعي أو مفتٍ."
            }
        }

        val finalShares = drafts.map { d ->
            val pct = (d.weight * 100.0).coerceIn(0.0, 100.0)
            val amt = estate * d.weight
            val perPerson = if (d.count > 0) amt / d.count else amt
            MirasHeirShare(
                heirLabel = d.label,
                count = d.count,
                fractionLabel = d.fractionLabel,
                totalPercent = if (abs(pct) < 0.01) 0.0 else pct,
                totalAmount = amt,
                perPersonAmount = perPerson,
                basisNote = d.basis
            )
        }

        return MirasCalculationResult(
            shares = finalShares,
            adjustmentNote = note,
            hasAwl = hasAwl,
            hasRadd = hasRadd
        )
    }
}
