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

data class HijriDateParts(
    val year: Int,
    val month: Int,
    val day: Int,
    val monthNameArabic: String,
    val formatted: String
)

data class HijriCalendarDayCell(
    val hijriYear: Int,
    val hijriMonth: Int,
    val hijriDay: Int,
    val gregorianDate: LocalDate,
    val isToday: Boolean,
    val isWhiteDay: Boolean,
    val isMondayOrThursday: Boolean,
    val isFriday: Boolean,
    val occasionLabel: String?,
    val sunnahNote: String?
)

data class HijriMonthCalendarData(
    val hijriYear: Int,
    val hijriMonth: Int,
    val hijriMonthNameArabic: String,
    val gregorianSpanLabel: String,
    val firstDayOfWeekColumn: Int, // 0 = Sunday .. 6 = Saturday
    val days: List<HijriCalendarDayCell>
)

data class ActiveSeasonBanner(
    val id: String,
    val badge: String,
    val title: String,
    val subtitle: String,
    val hijriDateLabel: String,
    val isRamadan: Boolean = false,
    val isDhulHijjahTen: Boolean = false,
    val takbeerText: String? = null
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

    val arabicWeekdaysShort = listOf("أحد", "إثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت")

    fun monthNameArabic(month1To12: Int): String {
        return hijriMonthNames.getOrElse(month1To12 - 1) { "محرّم" }
    }

    /**
     * Converts a Gregorian [LocalDate] into Hijri date parts applying user moon-sighting [offsetDays] (-2..+2).
     */
    fun convertGregorianToHijri(gregorian: LocalDate, offsetDays: Int = 0): HijriDateParts {
        val adjusted = gregorian.plusDays(offsetDays.coerceIn(-2, 2).toLong())
        val hijri = HijrahDate.from(adjusted)
        val y = hijri.get(ChronoField.YEAR)
        val m = hijri.get(ChronoField.MONTH_OF_YEAR)
        val d = hijri.get(ChronoField.DAY_OF_MONTH)
        val mName = monthNameArabic(m)
        return HijriDateParts(
            year = y,
            month = m,
            day = d,
            monthNameArabic = mName,
            formatted = "$d $mName $y هـ"
        )
    }

    /**
     * Converts a Hijri date (year, month 1..12, day 1..30) back to Gregorian [LocalDate],
     * accounting for user moon-sighting [offsetDays] (-2..+2).
     */
    fun convertHijriToGregorian(
        hijriYear: Int,
        hijriMonth: Int,
        hijriDay: Int,
        offsetDays: Int = 0
    ): LocalDate? {
        val base = safeHijriToLocalDate(hijriYear, hijriMonth, hijriDay) ?: return null
        return base.minusDays(offsetDays.coerceIn(-2, 2).toLong())
    }

    fun dayOccasionLabel(hijriMonth: Int, hijriDay: Int): String? = when {
        hijriMonth == 1 && hijriDay == 1 -> "رأس السنة الهجرية"
        hijriMonth == 1 && hijriDay == 9 -> "يوم تاسوعاء"
        hijriMonth == 1 && hijriDay == 10 -> "يوم عاشوراء"
        hijriMonth == 9 && hijriDay == 1 -> "بداية شهر رمضان المبارك"
        hijriMonth == 9 && hijriDay in 21..29 && hijriDay % 2 == 1 -> "ليلة وترية — تحرّي ليلة القدر"
        hijriMonth == 10 && hijriDay == 1 -> "عيد الفطر المبارك"
        hijriMonth == 12 && hijriDay in 1..8 -> "عشر ذي الحجة المباركة"
        hijriMonth == 12 && hijriDay == 9 -> "يوم عرفة المبارك"
        hijriMonth == 12 && hijriDay == 10 -> "عيد الأضحى المبارك"
        hijriMonth == 12 && hijriDay in 11..13 -> "أيام التشريق"
        else -> null
    }

    fun daySunnahNote(gregorian: LocalDate, hijriMonth: Int, hijriDay: Int): String? {
        val notes = mutableListOf<String>()
        if (gregorian.dayOfWeek == DayOfWeek.FRIDAY) notes.add("يوم الجمعة: قراءة سورة الكهف والإكثار من الصلاة على النبي ﷺ")
        if (gregorian.dayOfWeek == DayOfWeek.MONDAY) notes.add("يُستحب صيام الاثنين (تُعرض فيه الأعمال)")
        if (gregorian.dayOfWeek == DayOfWeek.THURSDAY) notes.add("يُستحب صيام الخميس (تُعرض فيه الأعمال)")
        if (hijriDay in 13..15 && !(hijriMonth == 12 && hijriDay == 13)) {
            notes.add("من الأيام البيض (صيام 3 أيام من كل شهر كصيام الدهر)")
        }
        when {
            hijriMonth == 1 && hijriDay == 9 -> notes.add("تاسوعاء: يُستحب صيامه مع عاشوراء مخالفةً واتباعاً للسنة")
            hijriMonth == 1 && hijriDay == 10 -> notes.add("عاشوراء: صيامه يكفّر السنة الماضية")
            hijriMonth == 9 -> notes.add("شهر رمضان: صيام الفريضة وقيام الليل وتدبّر القرآن")
            hijriMonth == 10 && hijriDay == 1 -> notes.add("يوم عيد الفطر: يحرم صيامه ويُستحب إظهار الفرح وصلة الرحم")
            hijriMonth == 10 && hijriDay in 2..30 -> notes.add("يُستحب صيام ست من شوال لتكون كصيام الدهر")
            hijriMonth == 12 && hijriDay in 1..8 -> notes.add("أفضل أيام الدنيا: أكثر من التكبير والتهليل والتحميد والعمل الصالح")
            hijriMonth == 12 && hijriDay == 9 -> notes.add("يوم عرفة: صيامه لغير الحاج يكفّر سنتين، وأكثر من الدعاء والتهليل")
            hijriMonth == 12 && hijriDay == 10 -> notes.add("عيد الأضحى ويوم النحر: يحرم صيامه ويُستحب الأضحية والتكبير")
            hijriMonth == 12 && hijriDay in 11..13 -> notes.add("أيام التشريق: أيام أكل وشرب وذكر لله ويحرم صيامها لغير المتمتع العاجز")
        }
        return notes.takeIf { it.isNotEmpty() }?.joinToString("\n• ", prefix = "• ")
    }

    /**
     * Builds the complete interactive Hijri month grid (29 or 30 days) with Gregorian mapping,
     * weekday alignment (Sunday = 0 .. Saturday = 6), and Islamic occasions/Sunnah highlights.
     */
    fun buildHijriMonthGrid(
        hijriYear: Int,
        hijriMonth: Int,
        offsetDays: Int = 0,
        today: LocalDate = LocalDate.now()
    ): HijriMonthCalendarData {
        val safeMonth = hijriMonth.coerceIn(1, 12)
        val firstHijri = runCatching { HijrahDate.of(hijriYear, safeMonth, 1) }
            .getOrElse { HijrahDate.from(today) }
        val lengthOfMonth = firstHijri.lengthOfMonth()
        val cells = (1..lengthOfMonth).map { day ->
            val gDate = convertHijriToGregorian(hijriYear, safeMonth, day, offsetDays)
                ?: LocalDate.from(HijrahDate.of(hijriYear, safeMonth, day))
            val dow = gDate.dayOfWeek
            val isEidOrTashreeq = (safeMonth == 10 && day == 1) || (safeMonth == 12 && day in 10..13)
            HijriCalendarDayCell(
                hijriYear = hijriYear,
                hijriMonth = safeMonth,
                hijriDay = day,
                gregorianDate = gDate,
                isToday = gDate == today,
                isWhiteDay = day in 13..15 && !(safeMonth == 12 && day == 13),
                isMondayOrThursday = !isEidOrTashreeq && (dow == DayOfWeek.MONDAY || dow == DayOfWeek.THURSDAY),
                isFriday = dow == DayOfWeek.FRIDAY,
                occasionLabel = dayOccasionLabel(safeMonth, day),
                sunnahNote = daySunnahNote(gDate, safeMonth, day)
            )
        }
        val firstGreg = cells.first().gregorianDate
        val lastGreg = cells.last().gregorianDate
        val firstCol = firstGreg.dayOfWeek.value % 7 // Sunday(7)%7 = 0, Monday(1)=1 ... Saturday(6)=6
        val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("ar"))
        val spanLabel = if (firstGreg.month == lastGreg.month && firstGreg.year == lastGreg.year) {
            firstGreg.format(monthFmt)
        } else {
            val shortFmt = DateTimeFormatter.ofPattern("MMMM", Locale.forLanguageTag("ar"))
            "${firstGreg.format(shortFmt)} / ${lastGreg.format(monthFmt)}"
        }
        return HijriMonthCalendarData(
            hijriYear = hijriYear,
            hijriMonth = safeMonth,
            hijriMonthNameArabic = monthNameArabic(safeMonth),
            gregorianSpanLabel = spanLabel,
            firstDayOfWeekColumn = firstCol,
            days = cells
        )
    }

    /**
     * Detects whether today falls inside a major Islamic season (Ramadan, First 10 of Dhul-Hijjah,
     * Shawwal, Ashura, White Days, or imminent Ramadan countdown <= 15 days) for the Home seasonal banner.
     */
    fun resolveActiveSeasonBanner(
        today: LocalDate = LocalDate.now(),
        offsetDays: Int = 0
    ): ActiveSeasonBanner? {
        val h = convertGregorianToHijri(today, offsetDays)
        return when {
            h.month == 9 -> ActiveSeasonBanner(
                id = "ramadan_${h.year}_${h.day}",
                badge = "رمضان المبارك • اليوم ${h.day}",
                title = if (h.day >= 21) "العشر الأواخر من رمضان — تحرّوا ليلة القدر" else "موسم القرآن والعتق من النار",
                subtitle = "اضغط لفتح إمساكية رمضان ومواقيت الإمساك والإفطار الكاملة",
                hijriDateLabel = h.formatted,
                isRamadan = true
            )
            h.month == 12 && h.day in 1..10 -> ActiveSeasonBanner(
                id = "dhulhijjah_${h.year}_${h.day}",
                badge = when (h.day) {
                    9 -> "يوم عرفة المبارك • 9 ذو الحجة"
                    10 -> "عيد الأضحى المبارك • 10 ذو الحجة"
                    else -> "عشر ذي الحجة • اليوم ${h.day}"
                },
                title = when (h.day) {
                    9 -> "خير الدعاء دعاء يوم عرفة — وصيامه يكفّر سنتين"
                    10 -> "تقبّل الله طاعاتكم وأضحيتكم • عيد أضحى مبارك"
                    else -> "أحب الأيام للعمل الصالح عند الله"
                },
                subtitle = "أكثر من التكبير والتهليل والتحميد والصدقة والقرآن",
                hijriDateLabel = h.formatted,
                isDhulHijjahTen = true,
                takbeerText = "الله أكبر، الله أكبر، لا إله إلا الله، الله أكبر، الله أكبر، ولله الحمد"
            )
            h.month == 10 && h.day in 1..12 -> ActiveSeasonBanner(
                id = "shawwal_${h.year}",
                badge = if (h.day == 1) "عيد الفطر المبارك" else "شوال • صيام الست",
                title = if (h.day == 1) "تقبّل الله منا ومنكم صالح الأعمال" else "أتمّ أجر صيام الدهر بصيام ست من شوال",
                subtitle = "تابع صيامك ومواسم الطاعات من التقويم الهجري",
                hijriDateLabel = h.formatted
            )
            h.month == 1 && h.day in 8..11 -> ActiveSeasonBanner(
                id = "ashura_${h.year}",
                badge = "محرّم • تاسوعاء وعاشوراء",
                title = "صيام عاشوراء يكفّر السنة الماضية",
                subtitle = "يُستحب صيام التاسع والعاشر من محرّم اتباعاً للسنة النبوية",
                hijriDateLabel = h.formatted
            )
            h.day in 12..15 -> ActiveSeasonBanner(
                id = "white_days_${h.year}_${h.month}",
                badge = "الأيام البيض • ${h.monthNameArabic}",
                title = if (h.day == 12) "غداً تبدأ الأيام البيض (13 - 14 - 15)" else "نحن في الأيام البيض المباركة (اليوم ${h.day})",
                subtitle = "صيام ثلاثة أيام من كل شهر كصيام الدهر كله",
                hijriDateLabel = h.formatted
            )
            else -> {
                // Show gentle countdown if Ramadan is <= 15 days away
                val ramadanGreg = convertHijriToGregorian(h.year, 9, 1, offsetDays)
                    ?.takeIf { !it.isBefore(today) }
                    ?: convertHijriToGregorian(h.year + 1, 9, 1, offsetDays)
                val daysToRamadan = ramadanGreg?.let { ChronoUnit.DAYS.between(today, it) } ?: 999L
                if (daysToRamadan in 1L..15L) {
                    ActiveSeasonBanner(
                        id = "pre_ramadan_${h.year}",
                        badge = "الاستعداد لرمضان",
                        title = "بقي $daysToRamadan يوم على شهر رمضان المبارك",
                        subtitle = "جهّز خطة ختمتك واستعرض إمساكية رمضان في التقويم الهجري",
                        hijriDateLabel = h.formatted
                    )
                } else null
            }
        }
    }

    fun resolveSummary(today: LocalDate = LocalDate.now(), offsetDays: Int = 0): HijriDateSummary {
        val hParts = convertGregorianToHijri(today, offsetDays)
        val hYear = hParts.year
        val hMonth = hParts.month
        val hDay = hParts.day
        val monthName = hParts.monthNameArabic
        val fullHijri = hParts.formatted

        val fastingNotes = mutableListOf<String>()
        if (today.dayOfWeek == DayOfWeek.MONDAY) fastingNotes.add("صيام يوم الاثنين (تُعرض فيه الأعمال)")
        if (today.dayOfWeek == DayOfWeek.THURSDAY) fastingNotes.add("صيام يوم الخميس (تُعرض فيه الأعمال)")
        if (hDay in 13..15 && !(hMonth == 12 && hDay == 13)) fastingNotes.add("الأيام البيض (اليوم $hDay من $monthName)")
        if (hMonth == 1 && hDay == 10) fastingNotes.add("يوم عاشوراء (يكفّر السنة الماضية)")
        if (hMonth == 12 && hDay == 9) fastingNotes.add("يوم عرفة (يكفّر سنتين)")

        val gregFmt = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("ar"))

        // Upcoming White Days (13, 14, 15 of current or next Hijri month)
        val whiteTargetMonth = if (hDay <= 15) hMonth else if (hMonth == 12) 1 else hMonth + 1
        val whiteTargetYear = if (hDay <= 15 || hMonth < 12) hYear else hYear + 1
        val whiteDays = listOf(13, 14, 15).mapNotNull { day ->
            try {
                val targetGreg = convertHijriToGregorian(whiteTargetYear, whiteTargetMonth, day, offsetDays)
                    ?: return@mapNotNull null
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
            val candidateThisYear = convertHijriToGregorian(hYear, def.month, def.day, offsetDays)
            val targetPair = if (candidateThisYear != null && !candidateThisYear.isBefore(today)) {
                hYear to candidateThisYear
            } else {
                val nextYr = convertHijriToGregorian(hYear + 1, def.month, def.day, offsetDays)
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
