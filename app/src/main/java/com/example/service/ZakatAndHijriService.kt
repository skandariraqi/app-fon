package com.example.service

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class NisabBasis(val labelArabic: String, val grams: Double) {
    GOLD_85G("نصاب الذهب (85 غرام عيار 24)", 85.0),
    SILVER_595G("نصاب الفضة (595 غرام — الأحوط للفقراء)", 595.0)
}

data class ZakatCalculationInput(
    val cashAndBankSavings: Double = 0.0,
    val gold24Grams: Double = 0.0,
    val gold21Grams: Double = 0.0,
    val gold18Grams: Double = 0.0,
    val silverGrams: Double = 0.0,
    val tradeInventoryValue: Double = 0.0,
    val deductibleDebts: Double = 0.0,
    val gold24PricePerGram: Double = 85.0,
    val silverPricePerGram: Double = 1.0,
    val nisabBasis: NisabBasis = NisabBasis.GOLD_85G
)

data class ZakatCalculationResult(
    val goldValue: Double,
    val silverValue: Double,
    val totalGrossAssets: Double,
    val netZakatableWealth: Double,
    val nisabThreshold: Double,
    val isZakatDue: Boolean,
    val zakatAmount: Double
)

object ZakatCalculatorEngine {
    /**
     * Computes annual Zakat (2.5% / ربع العشر) following authentic Fiqh rules:
     * - Converts 21K (21/24) and 18K (18/24) gold to pure 24K equivalent grams.
     * - Deducts immediate debts before comparing against the Nisab threshold.
     */
    fun calculate(input: ZakatCalculationInput): ZakatCalculationResult {
        val pureGoldGrams = input.gold24Grams.coerceAtLeast(0.0) +
            (input.gold21Grams.coerceAtLeast(0.0) * (21.0 / 24.0)) +
            (input.gold18Grams.coerceAtLeast(0.0) * (18.0 / 24.0))
        val goldVal = pureGoldGrams * input.gold24PricePerGram.coerceAtLeast(0.0)
        val silverVal = input.silverGrams.coerceAtLeast(0.0) * input.silverPricePerGram.coerceAtLeast(0.0)
        val gross = input.cashAndBankSavings.coerceAtLeast(0.0) +
            goldVal +
            silverVal +
            input.tradeInventoryValue.coerceAtLeast(0.0)
        val net = (gross - input.deductibleDebts.coerceAtLeast(0.0)).coerceAtLeast(0.0)
        val nisab = when (input.nisabBasis) {
            NisabBasis.GOLD_85G -> 85.0 * input.gold24PricePerGram.coerceAtLeast(0.0)
            NisabBasis.SILVER_595G -> 595.0 * input.silverPricePerGram.coerceAtLeast(0.0)
        }
        val isDue = nisab > 0.0 && net >= nisab
        val zakat = if (isDue) net * 0.025 else 0.0

        return ZakatCalculationResult(
            goldValue = goldVal,
            silverValue = silverVal,
            totalGrossAssets = gross,
            netZakatableWealth = net,
            nisabThreshold = nisab,
            isZakatDue = isDue,
            zakatAmount = zakat
        )
    }
}

data class SacredSeasonItem(
    val title: String,
    val hijriLabel: String,
    val gregorianLabel: String,
    val daysRemaining: Long,
    val virtueNote: String,
    val isToday: Boolean
)

data class HijriDateSummary(
    val hijriYear: Int,
    val hijriMonth: Int,
    val hijriDay: Int,
    val hijriMonthNameArabic: String,
    val fullHijriFormatted: String,
    val todaySunnahFastingLabel: String?,
    val upcomingWhiteDays: List<SacredSeasonItem>,
    val upcomingMajorSeasons: List<SacredSeasonItem>
)

object HijriSeasonsCalendar {
    val hijriMonthNames = listOf(
        "محرّم",
        "صفر",
        "ربيع الأول",
        "ربيع الآخر",
        "جمادى الأولى",
        "جمادى الآخرة",
        "رجب",
        "شعبان",
        "رمضان",
        "شوّال",
        "ذو القعدة",
        "ذو الحجة"
    )

    fun monthNameArabic(month1To12: Int): String {
        return hijriMonthNames.getOrElse(month1To12 - 1) { "محرّم" }
    }

    fun resolveSummary(today: LocalDate = LocalDate.now()): HijriDateSummary {
        val hijri = HijrahDate.from(today)
        val hYear = hijri.get(ChronoField.YEAR)
        val hMonth = hijri.get(ChronoField.MONTH_OF_YEAR)
        val hDay = hijri.get(ChronoField.DAY_OF_MONTH)
        val monthName = monthNameArabic(hMonth)
        val fullHijri = "$hDay $monthName $hYear هـ"

        val fastingNotes = mutableListOf<String>()
        if (today.dayOfWeek == DayOfWeek.MONDAY) fastingNotes.add("صيام يوم الاثنين (تُعرض فيه الأعمال)")
        if (today.dayOfWeek == DayOfWeek.THURSDAY) fastingNotes.add("صيام يوم الخميس (تُعرض فيه الأعمال)")
        if (hDay in 13..15) fastingNotes.add("الأيام البيض (اليوم $hDay من $monthName)")
        if (hMonth == 1 && hDay == 10) fastingNotes.add("يوم عاشوراء (يكفّر السنة الماضية)")
        if (hMonth == 12 && hDay == 9) fastingNotes.add("يوم عرفة (يكفّر سنتين)")

        val gregFmt = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ar"))

        // Upcoming White Days (13, 14, 15 of current or next Hijri month)
        val whiteTargetMonth = if (hDay <= 15) hMonth else if (hMonth == 12) 1 else hMonth + 1
        val whiteTargetYear = if (hDay <= 15 || hMonth < 12) hYear else hYear + 1
        val whiteDays = listOf(13, 14, 15).mapNotNull { day ->
            try {
                val targetHijri = HijrahDate.of(whiteTargetYear, whiteTargetMonth, day)
                val targetGreg = LocalDate.from(targetHijri)
                val diff = ChronoUnit.DAYS.between(today, targetGreg)
                if (diff < 0) return@mapNotNull null
                SacredSeasonItem(
                    title = "اليوم $day من ${monthNameArabic(whiteTargetMonth)} (الأيام البيض)",
                    hijriLabel = "$day ${monthNameArabic(whiteTargetMonth)} $whiteTargetYear هـ",
                    gregorianLabel = targetGreg.format(gregFmt),
                    daysRemaining = diff,
                    virtueNote = "صيام ثلاثة أيام من كل شهر كصيام الدهر كله.",
                    isToday = diff == 0L
                )
            } catch (_: Exception) {
                null
            }
        }

        // Major Islamic Seasons with live countdown
        data class SeasonDef(val title: String, val month: Int, val day: Int, val virtue: String)
        val defs = listOf(
            SeasonDef("بداية شهر رمضان المبارك", 9, 1, "شهر القرآن والرحمة والمغفرة والعتق من النار."),
            SeasonDef("العشر الأواخر وليلة القدر", 9, 21, "ليلة القدر خيرٌ من ألف شهر؛ تحروها في الوتر من العشر الأواخر."),
            SeasonDef("عيد الفطر وصيام ست من شوال", 10, 1, "من صام رمضان ثم أتبعه ستاً من شوال كان كصيام الدهر."),
            SeasonDef("عشر ذي الحجة المباركة", 12, 1, "ما من أيام العمل الصالح فيها أحب إلى الله من هذه الأيام العشر."),
            SeasonDef("يوم عرفة", 12, 9, "صيامه يحتسب على الله أن يكفّر السنة التي قبله والتي بعده."),
            SeasonDef("يوم عاشوراء", 1, 10, "صيامه يكفّر السنة الماضية، ويُستحب صيام التاسع معه.")
        )

        val seasons = defs.mapNotNull { def ->
            val candidateThisYear = safeHijriToLocalDate(hYear, def.month, def.day)
            val targetPair = if (candidateThisYear != null && !candidateThisYear.isBefore(today)) {
                hYear to candidateThisYear
            } else {
                val nextYr = safeHijriToLocalDate(hYear + 1, def.month, def.day)
                if (nextYr != null) (hYear + 1) to nextYr else null
            } ?: return@mapNotNull null

            val (yr, greg) = targetPair
            val diff = ChronoUnit.DAYS.between(today, greg)
            SacredSeasonItem(
                title = def.title,
                hijriLabel = "${def.day} ${monthNameArabic(def.month)} $yr هـ",
                gregorianLabel = greg.format(gregFmt),
                daysRemaining = diff,
                virtueNote = def.virtue,
                isToday = diff == 0L
            )
        }.sortedBy { it.daysRemaining }

        return HijriDateSummary(
            hijriYear = hYear,
            hijriMonth = hMonth,
            hijriDay = hDay,
            hijriMonthNameArabic = monthName,
            fullHijriFormatted = fullHijri,
            todaySunnahFastingLabel = fastingNotes.takeIf { it.isNotEmpty() }?.joinToString(" • "),
            upcomingWhiteDays = whiteDays,
            upcomingMajorSeasons = seasons
        )
    }

    private fun safeHijriToLocalDate(year: Int, month: Int, day: Int): LocalDate? {
        return try {
            LocalDate.from(HijrahDate.of(year, month, day))
        } catch (_: Exception) {
            null
        }
    }
}
