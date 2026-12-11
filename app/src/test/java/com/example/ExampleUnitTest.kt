package com.example

import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun testAthanMuadhinsAndGetMuadhin() {
    val muadhins = com.example.service.AthanData.muadhins
    assertTrue("Should have muadhins defined", muadhins.isNotEmpty())
    val makkah = com.example.service.AthanData.getMuadhin("makkah")
    assertEquals("makkah", makkah.id)
    assertTrue("Should have fallback mirrors", makkah.allUrls().size >= 2)
    assertTrue(makkah.allUrls().all { it.startsWith("https://") })
  }

  @Test
  fun testPrayerTimesArabicLocaleFormatting() {
    val previousLocale = java.util.Locale.getDefault()
    try {
      java.util.Locale.setDefault(java.util.Locale("ar", "IQ"))
      val baghdad = com.example.service.PrayerTimeCalculator.predefinedCities.first { it.id == "baghdad" }
      val schedule = com.example.service.PrayerTimeCalculator.calculateTimes(baghdad)
      assertTrue("Prayer time must use ASCII HH:mm format", Regex("^\\d{2}:\\d{2}$").matches(schedule.fajr.timeFormatted))
      assertTrue("Qibla angle for Baghdad must be in valid range", schedule.qiblaAngle in 180f..220f)
    } finally {
      java.util.Locale.setDefault(previousLocale)
    }
  }

  @Test
  fun testMainDestinationsIncludeSettingsAndBottomNavExcludesIt() {
    val destinations = com.example.ui.components.MainDestination.values()
    assertTrue(destinations.any { it.name == "SETTINGS" })
    val bottomItems = com.example.ui.components.MainDestination.bottomNavItems
    assertEquals("Bottom navigation should have 5 primary tabs", 5, bottomItems.size)
    assertFalse("Settings must not appear in bottom navigation bar", bottomItems.any { it.name == "SETTINGS" })
  }

  @Test
  fun testMushafPalettesAndPageUrl() {
    val previousLocale = java.util.Locale.getDefault()
    try {
      java.util.Locale.setDefault(java.util.Locale("ar", "IQ"))
      val parchment = com.example.ui.screens.MushafPalettes.get("parchment")
      assertEquals("parchment", parchment.id)
      val page4Url = com.example.data.QuranData.getMushafPageImageUrl(4)
      assertTrue("Page 4 url must contain ASCII page004.png even in Arabic locale", page4Url.contains("page004.png"))
      val audioUrl = com.example.data.QuranData.reciters.first().getSurahAudioUrl(1)
      assertTrue("Audio url must end with ASCII 001.mp3 even in Arabic locale", audioUrl.endsWith("001.mp3"))
    } finally {
      java.util.Locale.setDefault(previousLocale)
    }
  }

  @Test
  fun testLocationHelperMosquesAndDistance() {
    val dist = com.example.service.LocationHelper.calculateDistanceMeters(33.3152, 44.3661, 33.3180, 44.3700)
    assertTrue("Distance should be positive and realistic", dist in 300.0..600.0)
    val bearing = com.example.service.LocationHelper.calculateBearing(33.3152, 44.3661, 33.3180, 44.3700)
    assertTrue("Bearing should be between 0 and 360", bearing in 0f..360f)
    assertTrue(com.example.service.LocationHelper.calculateWalkingMinutes(dist) >= 1)
    assertEquals("500 م", com.example.service.LocationHelper.formatDistance(500.0))
  }

  @Test
  fun testMultiTafseerAndHisnAlMuslimSearch() {
    val kursiTafseer = com.example.data.TafseerData.getTafseer(2, 255)
    assertTrue(kursiTafseer.saadi.isNotBlank())
    assertTrue(kursiTafseer.ibnKathir.isNotBlank())
    assertTrue(kursiTafseer.gharibWords.isNotEmpty())

    val distressResults = com.example.data.AdhkarData.searchDhikr("الكرب")
    assertTrue("Should find distress supplications via Arabic search", distressResults.isNotEmpty())
  }

  @Test
  fun testExpandedHadithCollections() {
    assertTrue(com.example.data.HadithData.riyadSalihinHadiths.isNotEmpty())
    assertTrue(com.example.data.HadithData.bukhariHadiths.isNotEmpty())
  }

  @Test
  fun testCompassMathWrapAroundAndAlignment() {
    assertEquals(10f, com.example.service.CompassMath.shortestAngleDelta(355f, 5f), 0.01f)
    assertEquals(-10f, com.example.service.CompassMath.shortestAngleDelta(5f, 355f), 0.01f)
    assertTrue(com.example.service.CompassMath.isAligned(358f, 2f, toleranceDeg = 5f))
    assertFalse(com.example.service.CompassMath.isAligned(180f, 195f, toleranceDeg = 5f))

    // Low-pass filter must move smoothly across 359 -> 0 boundary without jumping through 180
    val filtered = com.example.service.CompassMath.lowPassFilterAngle(358f, 2f, alpha = 0.5f)
    assertEquals(0f, filtered, 0.01f)
  }

  @Test
  fun testIraqiGovernoratesAndPrayerMethods() {
    val iraqiCities = com.example.service.PrayerTimeCalculator.predefinedCities.filter { it.countryCode == "IQ" }
    assertEquals("All 18 Iraqi governorates must be included", 18, iraqiCities.size)

    val baghdad = iraqiCities.first { it.id == "baghdad" }
    val makkah = com.example.service.PrayerTimeCalculator.predefinedCities.first { it.id == "makkah" }

    assertEquals(
      com.example.service.PrayerCalculationMethod.IRAQ_EGYPT,
      com.example.service.PrayerTimeCalculator.resolveMethodForCity(baghdad, com.example.service.PrayerCalculationMethod.AUTO)
    )
    assertEquals(
      com.example.service.PrayerCalculationMethod.UMM_AL_QURA,
      com.example.service.PrayerTimeCalculator.resolveMethodForCity(makkah, com.example.service.PrayerCalculationMethod.AUTO)
    )

    // Hanafi Asr must be later than Shafi Asr
    val shafiSchedule = com.example.service.PrayerTimeCalculator.calculateTimes(
      city = baghdad,
      method = com.example.service.PrayerCalculationMethod.IRAQ_EGYPT,
      asrMadhab = com.example.service.AsrMadhab.SHAFI
    )
    val hanafiSchedule = com.example.service.PrayerTimeCalculator.calculateTimes(
      city = baghdad,
      method = com.example.service.PrayerCalculationMethod.IRAQ_EGYPT,
      asrMadhab = com.example.service.AsrMadhab.HANAFI
    )
    val shafiAsrMins = shafiSchedule.asr.hour24 * 60 + shafiSchedule.asr.minute
    val hanafiAsrMins = hanafiSchedule.asr.hour24 * 60 + hanafiSchedule.asr.minute
    assertTrue("Hanafi Asr ($hanafiAsrMins) must be later than Shafi Asr ($shafiAsrMins)", hanafiAsrMins > shafiAsrMins)

    // Nearest city lookup around Basra coordinates must resolve to Basra
    val nearest = com.example.service.PrayerTimeCalculator.findNearestPredefinedCity(30.52, 47.79)
    assertEquals("basra", nearest.id)
  }

  @Test
  fun testOsmProjectionRoundTripAndResolvedLocationTitle() {
    val lat = 33.3152
    val lon = 44.3661
    val tx = com.example.ui.components.OsmMapProjection.lonToTileX(lon, 15)
    val ty = com.example.ui.components.OsmMapProjection.latToTileY(lat, 15)
    assertEquals(lon, com.example.ui.components.OsmMapProjection.tileXToLon(tx, 15), 0.0001)
    assertEquals(lat, com.example.ui.components.OsmMapProjection.tileYToLat(ty, 15), 0.0001)

    val locBaghdad = com.example.service.ResolvedLocation(33.31, 44.36, "بغداد", "محافظة بغداد", "العراق", "IQ", 3.0)
    assertEquals("بغداد", locBaghdad.displayTitle)

    val locDistrict = com.example.service.ResolvedLocation(32.46, 44.42, "الحلة", "محافظة بابل", "العراق", "IQ", 3.0)
    assertEquals("الحلة، بابل", locDistrict.displayTitle)
  }

  @Test
  fun testComprehensiveIslamicLibraryAndSearch() {
    // 1. Tawheed & Aqeedah (5 categories, 28 sections, 20 Q&As)
    assertEquals(5, com.example.data.AqeedahData.categories.size)
    assertTrue(com.example.data.AqeedahData.sections.size >= 28)
    assertEquals(
      com.example.data.AqeedahData.sections.size,
      com.example.data.AqeedahData.sections.map { it.id }.toSet().size
    )
    assertTrue(com.example.data.AqeedahData.questionsAndAnswers.size >= 20)
    assertTrue(com.example.data.AqeedahData.sections.all { it.quranProof.isNotBlank() && it.points.isNotEmpty() })
    assertTrue(com.example.data.AqeedahData.sections.any { it.id == "usul_thalathah" })
    assertTrue(com.example.data.AqeedahData.sections.any { it.id == "nawaqid_islam_ten" })
    assertTrue(com.example.data.AqeedahData.sections.any { it.id == "usul_sittah" })

    // 2. Fiqh Encyclopedia (6 books, 48 chapters)
    assertEquals(6, com.example.data.FiqhData.books.size)
    assertTrue(com.example.data.FiqhData.topics.size >= 48)
    assertEquals(
      com.example.data.FiqhData.topics.size,
      com.example.data.FiqhData.topics.map { it.id }.toSet().size
    )
    assertTrue(com.example.data.FiqhData.topics.all { it.dalil.isNotBlank() && it.keyPoints.isNotEmpty() })

    // 3. Hadith & Terminology (All 42 Nawawi + 20 Riyad + 20 Bukhari + 14 Qudsi + 12 Terminology + 20 Sunnahs)
    assertEquals(42, com.example.data.HadithData.nawawiHadiths.size)
    assertEquals(42, com.example.data.HadithData.nawawiHadiths.map { it.id }.toSet().size)
    assertTrue(com.example.data.HadithData.riyadSalihinHadiths.size >= 20)
    assertEquals(
      com.example.data.HadithData.riyadSalihinHadiths.size,
      com.example.data.HadithData.riyadSalihinHadiths.map { it.id }.toSet().size
    )
    assertTrue(com.example.data.HadithData.bukhariHadiths.size >= 20)
    assertEquals(
      com.example.data.HadithData.bukhariHadiths.size,
      com.example.data.HadithData.bukhariHadiths.map { it.id }.toSet().size
    )
    assertTrue(com.example.data.HadithData.qudsiHadiths.size >= 14)
    assertEquals(
      com.example.data.HadithData.qudsiHadiths.size,
      com.example.data.HadithData.qudsiHadiths.map { it.id }.toSet().size
    )
    assertTrue(com.example.data.HadithData.terminologyLessons.size >= 12)
    assertEquals(
      com.example.data.HadithData.terminologyLessons.size,
      com.example.data.HadithData.terminologyLessons.map { it.id }.toSet().size
    )
    assertTrue(com.example.data.HadithData.dailySunnahs.size >= 20)
    assertEquals(
      com.example.data.HadithData.dailySunnahs.size,
      com.example.data.HadithData.dailySunnahs.map { it.id }.toSet().size
    )

    // 4. Tajweed (7 categories, 26 rules + classical verses)
    assertEquals(7, com.example.data.TajweedData.categories.size)
    assertTrue(com.example.data.TajweedData.rules.size >= 26)
    assertEquals(
      com.example.data.TajweedData.rules.size,
      com.example.data.TajweedData.rules.map { it.id }.toSet().size
    )
    assertTrue(com.example.data.TajweedData.rules.all { it.poemVerse.isNotBlank() && it.examples.isNotEmpty() })

    // 5. Quran Sciences (17), Usul al-Fiqh (12) & Contemporary Fatwas (19)
    assertTrue(com.example.data.QuranSciencesData.quranSciences.size >= 17)
    assertEquals(
      com.example.data.QuranSciencesData.quranSciences.size,
      com.example.data.QuranSciencesData.quranSciences.map { it.id }.toSet().size
    )
    assertTrue(com.example.data.QuranSciencesData.usulLessons.size >= 12)
    assertEquals(
      com.example.data.QuranSciencesData.usulLessons.size,
      com.example.data.QuranSciencesData.usulLessons.map { it.id }.toSet().size
    )
    assertTrue(com.example.data.QuranSciencesData.contemporaryFatwas.size >= 19)
    assertEquals(
      com.example.data.QuranSciencesData.contemporaryFatwas.size,
      com.example.data.QuranSciencesData.contemporaryFatwas.map { it.id }.toSet().size
    )

    // 6. Seerah (20 stages), Tazkiyah (12), Booklets (13), Dawah Cards (22), Quiz (104 questions)
    assertTrue(com.example.data.SeerahAndTazkiyahData.seerahStages.size >= 20)
    assertEquals(
      com.example.data.SeerahAndTazkiyahData.seerahStages.size,
      com.example.data.SeerahAndTazkiyahData.seerahStages.map { it.id }.toSet().size
    )
    assertTrue(com.example.data.SeerahAndTazkiyahData.tazkiyahChapters.size >= 12)
    assertEquals(
      com.example.data.SeerahAndTazkiyahData.tazkiyahChapters.size,
      com.example.data.SeerahAndTazkiyahData.tazkiyahChapters.map { it.id }.toSet().size
    )
    assertTrue(com.example.data.BookletsData.booklets.size >= 13)
    assertEquals(
      com.example.data.BookletsData.booklets.size,
      com.example.data.BookletsData.booklets.map { it.id }.toSet().size
    )
    assertTrue(com.example.data.DawahCardsData.cards.size >= 22)
    assertEquals(
      com.example.data.DawahCardsData.cards.size,
      com.example.data.DawahCardsData.cards.map { it.id }.toSet().size
    )
    assertTrue(com.example.data.SeerahAndTazkiyahData.quizQuestions.size >= 104)
    assertTrue(com.example.data.SeerahAndTazkiyahData.quizQuestions.all {
      it.correctIndex in it.options.indices && it.dalilExplanation.isNotBlank()
    })

    // 7. Prophets (20), Quranic Nations (13) & Companions/Tabiin Biographies (34)
    assertTrue(com.example.data.ProphetsAndNationsData.prophetStories.size >= 20)
    assertEquals(
      com.example.data.ProphetsAndNationsData.prophetStories.size,
      com.example.data.ProphetsAndNationsData.prophetStories.map { it.id }.toSet().size
    )
    assertTrue(com.example.data.ProphetsAndNationsData.nationStories.size >= 13)
    assertEquals(
      com.example.data.ProphetsAndNationsData.nationStories.size,
      com.example.data.ProphetsAndNationsData.nationStories.map { it.id }.toSet().size
    )
    assertTrue(com.example.data.CompanionsAndSalafData.biographies.size >= 34)
    assertEquals(
      com.example.data.CompanionsAndSalafData.biographies.size,
      com.example.data.CompanionsAndSalafData.biographies.map { it.id }.toSet().size
    )
    assertEquals(3, com.example.data.CompanionsAndSalafData.groups.size)
    assertTrue(com.example.data.ProphetsAndNationsData.prophetStories.all { it.quranProof.isNotBlank() && it.lessons.isNotEmpty() })
    assertTrue(com.example.data.CompanionsAndSalafData.biographies.all { it.virtueProof.isNotBlank() && it.keyLessons.isNotEmpty() })

    // 8. Global Cross-Science Search & Saved Items Resolution across all sciences
    val nawaqidHits = com.example.ui.screens.searchEntireLibrary("نواقض")
    assertTrue("Global search should match Ten Nullifiers", nawaqidHits.isNotEmpty())
    val prophetHits = com.example.ui.screens.searchEntireLibrary("إبراهيم")
    assertTrue("Global search should match Prophet Ibrahim", prophetHits.any { it.id.startsWith("prophet_") })
    val companionHits = com.example.ui.screens.searchEntireLibrary("أبو بكر")
    assertTrue("Global search should match Abu Bakr biography", companionHits.any { it.id.startsWith("bio_") })
    val aiFatwaHits = com.example.ui.screens.searchEntireLibrary("الذكاء الاصطناعي")
    assertTrue("Global search should match new AI contemporary fatwa", aiFatwaHits.any { it.id.startsWith("fatwa_") })
    val saved = com.example.ui.screens.resolveSavedLibraryItems(
      setOf(
        "aq_${com.example.data.AqeedahData.sections.last().id}",
        "fiqh_${com.example.data.FiqhData.topics.last().id}",
        "hadith_${com.example.data.HadithData.nawawiHadiths.last().id}",
        "taj_${com.example.data.TajweedData.rules.last().id}",
        "seerah_${com.example.data.SeerahAndTazkiyahData.seerahStages.last().id}",
        "qs_${com.example.data.QuranSciencesData.quranSciences.last().id}",
        "usul_${com.example.data.QuranSciencesData.usulLessons.last().id}",
        "fatwa_${com.example.data.QuranSciencesData.contemporaryFatwas.last().id}",
        "prophet_${com.example.data.ProphetsAndNationsData.prophetStories.last().id}",
        "nation_${com.example.data.ProphetsAndNationsData.nationStories.last().id}",
        "bio_${com.example.data.CompanionsAndSalafData.biographies.last().id}"
      )
    )
    assertEquals(11, saved.size)
  }

  @Test
  fun testIslamicQuizGameBankAndEngine() {
    val bank = com.example.data.SeerahAndTazkiyahData.quizQuestions
    assertEquals("Quiz bank should have 104 sourced questions", 104, bank.size)
    assertEquals("All question IDs must be unique", 104, bank.map { it.id }.toSet().size)
    assertTrue(bank.all { it.options.size == 4 && it.correctIndex in 0..3 && it.dalilExplanation.isNotBlank() })
    assertTrue(bank.any { it.difficulty == "سهل" } && bank.any { it.difficulty == "متوسط" } && bank.any { it.difficulty == "متقدم" })

    // Scoring & combo multiplier
    val wrongPts = com.example.data.QuizGameEngine.calculatePoints(false, 15, 0, "متوسط", true)
    assertEquals(0, wrongPts)
    val fastHardCombo = com.example.data.QuizGameEngine.calculatePoints(true, 18, 4, "متقدم", true)
    val slowEasyNoCombo = com.example.data.QuizGameEngine.calculatePoints(true, 2, 1, "سهل", true)
    assertTrue("Fast hard combo ($fastHardCombo) should beat slow easy ($slowEasyNoCombo)", fastHardCombo > slowEasyNoCombo)

    // 50:50 lifeline must always eliminate 2 wrong answers and keep correctIndex intact
    for (correctIdx in 0..3) {
      val removed = com.example.data.QuizGameEngine.selectFiftyFiftyEliminations(4, correctIdx)
      assertEquals(2, removed.size)
      assertFalse("50:50 must never remove correctIndex", correctIdx in removed)
    }

    // Ranks & Stars
    assertEquals(1, com.example.data.QuizGameEngine.resolveRank(0).level)
    assertEquals(6, com.example.data.QuizGameEngine.resolveRank(15000).level)
    assertEquals(3, com.example.data.QuizGameEngine.calculateStars(9, 10))
    assertEquals(2, com.example.data.QuizGameEngine.calculateStars(6, 10))
    assertEquals(1, com.example.data.QuizGameEngine.calculateStars(4, 10))
  }

  @Test
  fun testMushafProBookmarksJuzAndLibraryAudioReader() {
    // 30 Juz index with strictly ascending pages between 1 and 604
    val juzList = com.example.ui.screens.MushafProHelpers.juzList
    assertEquals(30, juzList.size)
    assertEquals(1, juzList.first().startPage)
    assertEquals(582, juzList.last().startPage)
    assertTrue(juzList.zipWithNext().all { (a, b) -> a.startPage < b.startPage })
    assertEquals(4, com.example.ui.screens.MushafProHelpers.bookmarkPresets.size)

    // Bookmark serialization round-trip
    val sample = com.example.service.MushafBookmark(
      id = "khatmah",
      label = "الورد اليومي",
      colorId = "emerald",
      pageNumber = 12,
      surahId = 2,
      surahName = "البقرة",
      ayahNumber = 75,
      dateFormatted = "2026/12/06"
    )
    val serialized = com.example.service.UserPreferencesRepository.serializeMushafBookmark(sample)
    val parsed = com.example.service.UserPreferencesRepository.parseMushafBookmarks(setOf(serialized))
    assertEquals(1, parsed.size)
    assertEquals("khatmah", parsed.first().id)
    assertEquals("emerald", parsed.first().colorId)
    assertEquals("البقرة", parsed.first().surahName)
    assertEquals(12, parsed.first().pageNumber)

    // Library Arabic TTS text sanitizer & sentence chunker
    val clean = com.example.service.LibraryTtsController.sanitizeForSpeech("قال النبي ﷺ: ﴿إنما الأعمال بالنيات﴾ • حديث عظيم")
    assertTrue(clean.contains("صلى الله عليه وسلم"))
    assertFalse(clean.contains("﴿"))
    assertFalse(clean.contains("•"))

    val longLesson = List(12) { "هذه جملة علمية مفيدة في الفقه والتوحيد والحديث النبوي الشريف رقم ${it + 1}." }.joinToString(" ")
    val chunks = com.example.service.LibraryTtsController.splitTextForTts(longLesson, maxChunkChars = 150)
    assertTrue("Long lesson must be split into multiple TTS chunks", chunks.size >= 3)
    assertTrue("Each chunk must respect max length", chunks.all { it.length <= 150 })
  }

  @Test
  fun testSadafOfflineTadabburAyahSyncAndWidget() {
    // 1. Offline byte formatter
    assertEquals("512 ب", com.example.service.OfflineStorageManager.formatBytesArabic(512L))
    assertTrue(com.example.service.OfflineStorageManager.formatBytesArabic(2048L).contains("ك.ب"))
    assertTrue(com.example.service.OfflineStorageManager.formatBytesArabic(5L * 1024L * 1024L).contains("م.ب"))

    // 2. Local Tadabbur serialization round-trip (preserving multi-line text)
    val note = com.example.service.LocalTadabburEntry(
      id = "tad_1001",
      sourceType = "AYAH",
      referenceTitle = "سورة الكهف • الآية 10",
      surahId = 18,
      ayahNumber = 10,
      pageNumber = 294,
      noteText = "دعاء الفتية بالرحمة والرشاد\nمن أعظم أدعية الثبات",
      tag = "تدبر",
      dateFormatted = "2026/12/06 12:00"
    )
    val encoded = com.example.service.UserPreferencesRepository.serializeLocalTadabbur(note)
    val decoded = com.example.service.UserPreferencesRepository.parseLocalTadabburNotes(setOf(encoded))
    assertEquals(1, decoded.size)
    assertEquals(18, decoded.first().surahId)
    assertEquals(294, decoded.first().pageNumber)
    assertTrue(decoded.first().noteText.contains("\n"))

    // 3. Synchronized Ayah tracking & seek-to-Ayah math
    assertEquals(1, com.example.service.QuranAudioController.computeActiveAyah(0, 70_000, 7))
    assertEquals(4, com.example.service.QuranAudioController.computeActiveAyah(35_000, 70_000, 7))
    assertEquals(7, com.example.service.QuranAudioController.computeActiveAyah(69_900, 70_000, 7))
    val targetMs = com.example.service.QuranAudioController.computeTargetMsForAyah(4, 7, 70_000)
    assertEquals(30_000, targetMs)

    // 4. Widget rotating daily Ayah
    val day1 = com.example.widget.SadafPrayerWidgetProvider.dailyAyahForDayOfYear(1)
    val day2 = com.example.widget.SadafPrayerWidgetProvider.dailyAyahForDayOfYear(2)
    assertTrue(day1.isNotBlank() && day2.isNotBlank())
    assertNotEquals(day1, day2)
  }

  @Test
  fun testHifzMaskerAndSpacedRepetition() {
    val ayah = "عَمَّ يَتَسَاءَلُونَ عَنِ النَّبَإِ الْعَظِيمِ"
    val full = com.example.ui.screens.HifzTextMasker.maskAyahText(ayah, com.example.ui.screens.HifzMaskMode.SHOW_ALL)
    assertEquals(ayah, full)

    val partial = com.example.ui.screens.HifzTextMasker.maskAyahText(ayah, com.example.ui.screens.HifzMaskMode.PARTIAL_HIDE)
    assertTrue("Partial hide must keep opening word", partial.startsWith("عَمَّ"))
    assertTrue("Partial hide must mask inner words", partial.contains("••••"))

    val testMode = com.example.ui.screens.HifzTextMasker.maskAyahText(ayah, com.example.ui.screens.HifzMaskMode.FULL_TEST)
    assertTrue("Full test mode must cue only first word", testMode.startsWith("عَمَّ"))
    assertFalse("Full test mode must hide rest of ayah", testMode.contains("الْعَظِيمِ"))

    // Spaced repetition intervals
    assertEquals(1, com.example.service.UserPreferencesRepository.computeNextSpacedIntervalDays(14, masteryLevel = 1))
    assertEquals(3, com.example.service.UserPreferencesRepository.computeNextSpacedIntervalDays(1, masteryLevel = 2))
    assertEquals(7, com.example.service.UserPreferencesRepository.computeNextSpacedIntervalDays(3, masteryLevel = 2))
    assertEquals(5, com.example.service.UserPreferencesRepository.computeNextSpacedIntervalDays(0, masteryLevel = 3))
    assertEquals(12, com.example.service.UserPreferencesRepository.computeNextSpacedIntervalDays(5, masteryLevel = 3))

    // Round-trip serialization
    val record = com.example.service.HifzReviewRecord(
      surahId = 78,
      reviewCount = 4,
      intervalDays = 12,
      nextDueEpochDay = 20800L,
      lastReviewedDate = "2026/12/06"
    )
    val raw = com.example.service.UserPreferencesRepository.serializeHifzReview(record)
    val parsed = com.example.service.UserPreferencesRepository.parseHifzReviewRecords(setOf(raw))
    assertEquals(1, parsed.size)
    assertEquals(record, parsed[78])
  }

  @Test
  fun testZakatCalculatorAndHijriSacredSeasons() {
    // 1. Below Gold Nisab (85g * 100 = 8,500) -> 0 Zakat due
    val belowNisab = com.example.service.ZakatCalculatorEngine.calculate(
      com.example.service.ZakatCalculationInput(
        cashAndBankSavings = 5_000.0,
        gold24PricePerGram = 100.0,
        nisabBasis = com.example.service.NisabBasis.GOLD_85G
      )
    )
    assertFalse(belowNisab.isZakatDue)
    assertEquals(0.0, belowNisab.zakatAmount, 0.001)
    assertEquals(8_500.0, belowNisab.nisabThreshold, 0.001)

    // 2. Mixed 24K + 21K + 18K gold + cash minus deductible debts above Gold Nisab
    // Pure gold = 40g + (24g * 21/24 = 21g) + (32g * 18/24 = 24g) = 85g -> $8,500
    // Cash = $3,500 -> Gross = $12,000; Debts = $2,000 -> Net = $10,000 -> Zakat (2.5%) = $250
    val aboveNisab = com.example.service.ZakatCalculatorEngine.calculate(
      com.example.service.ZakatCalculationInput(
        cashAndBankSavings = 3_500.0,
        gold24Grams = 40.0,
        gold21Grams = 24.0,
        gold18Grams = 32.0,
        deductibleDebts = 2_000.0,
        gold24PricePerGram = 100.0,
        nisabBasis = com.example.service.NisabBasis.GOLD_85G
      )
    )
    assertTrue(aboveNisab.isZakatDue)
    assertEquals(8_500.0, aboveNisab.goldValue, 0.001)
    assertEquals(10_000.0, aboveNisab.netZakatableWealth, 0.001)
    assertEquals(250.0, aboveNisab.zakatAmount, 0.001)

    // 3. Silver Nisab (595g * 1.0 = 595)
    val silverBasis = com.example.service.ZakatCalculatorEngine.calculate(
      com.example.service.ZakatCalculationInput(
        cashAndBankSavings = 1_000.0,
        silverPricePerGram = 1.0,
        nisabBasis = com.example.service.NisabBasis.SILVER_595G
      )
    )
    assertTrue(silverBasis.isZakatDue)
    assertEquals(595.0, silverBasis.nisabThreshold, 0.001)
    assertEquals(25.0, silverBasis.zakatAmount, 0.001)

    // 4. Hijri Calendar & Sacred Seasons summary
    val summary = com.example.service.HijriSeasonsCalendar.resolveSummary(java.time.LocalDate.of(2026, 12, 6))
    assertTrue("Hijri year should be realistic", summary.hijriYear in 1445..1455)
    assertTrue("Full Hijri date must end with هـ", summary.fullHijriFormatted.endsWith("هـ"))
    assertTrue("Month name must be in Arabic list", summary.hijriMonthNameArabic in com.example.service.HijriSeasonsCalendar.hijriMonthNames)
    assertTrue("Major seasons list must not be empty", summary.upcomingMajorSeasons.size >= 6)
    assertTrue(
      "Upcoming seasons must be sorted ascending by daysRemaining",
      summary.upcomingMajorSeasons.zipWithNext().all { (a, b) -> a.daysRemaining <= b.daysRemaining }
    )
  }

  @Test
  fun testSadafAdminConfigAndRemoteQuizBank() {
    // 1. Owner admin email recognition (case-insensitive & trimmed)
    assertTrue(com.example.service.SadafAdminRepository.isOwnerAdminEmail("skandar.Iraqi@gmail.com"))
    assertTrue(com.example.service.SadafAdminRepository.isOwnerAdminEmail("  SKANDAR.IRAQI@GMAIL.COM  "))
    assertFalse(com.example.service.SadafAdminRepository.isOwnerAdminEmail("other.user@gmail.com"))
    assertFalse(com.example.service.SadafAdminRepository.isOwnerAdminEmail(null))

    // 2. RemoteQuizQuestion -> LibraryQuizQuestion conversion & validation
    val validRemote = com.example.service.RemoteQuizQuestion(
      id = "q_101",
      status = "published",
      category = "الفقه الميسر",
      difficulty = "سهل",
      question = "كم عدد أركان الإسلام؟",
      options = listOf("ثلاثة", "أربعة", "خمسة", "ستة"),
      correctIndex = 2L,
      dalilExplanation = "بني الإسلام على خمس (متفق عليه)"
    )
    val converted = validRemote.toLibraryQuizQuestion(10_000)
    assertNotNull(converted)
    assertEquals("remote_q_101", converted!!.id)
    assertEquals("الفقه الميسر", converted.science)
    assertEquals(2, converted.correctIndex)

    val invalidRemote = com.example.service.RemoteQuizQuestion(
      id = "q_bad",
      question = "سؤال ناقص الخيارات",
      options = listOf("خيار واحد فقط")
    )
    assertNull(invalidRemote.toLibraryQuizQuestion(10_001))

    // 3. SadafRemoteConfigStore reactive updates & reset
    com.example.service.SadafRemoteConfigStore.reset()
    val customConfig = com.example.service.SadafAppConfig(
      announcementActive = true,
      announcementTitle = "رمضان مبارك",
      enableHifzStudio = false
    )
    com.example.service.SadafRemoteConfigStore.updateAppConfig(customConfig)
    com.example.service.SadafRemoteConfigStore.updateRemoteQuizQuestions(listOf(validRemote, invalidRemote))
    assertTrue(com.example.service.SadafRemoteConfigStore.appConfig.value.announcementActive)
    assertEquals("رمضان مبارك", com.example.service.SadafRemoteConfigStore.appConfig.value.announcementTitle)
    assertFalse(com.example.service.SadafRemoteConfigStore.appConfig.value.enableHifzStudio)
    assertEquals(1, com.example.service.SadafRemoteConfigStore.remoteQuizQuestions.value.size)

    com.example.service.SadafRemoteConfigStore.reset()
    assertFalse(com.example.service.SadafRemoteConfigStore.appConfig.value.announcementActive)
    assertTrue(com.example.service.SadafRemoteConfigStore.appConfig.value.enableHifzStudio)
    assertTrue(com.example.service.SadafRemoteConfigStore.remoteQuizQuestions.value.isEmpty())
  }

  @Test
  fun testSadafSupportMethodsAndHttpsSanitization() {
    // 1. Strict HTTPS URL sanitization
    assertEquals(
      "https://paypal.me/sadafapp",
      com.example.service.SadafAdminRepository.sanitizeHttpsUrl("  https://paypal.me/sadafapp  ")
    )
    assertEquals(
      "https://buymeacoffee.com/sadaf",
      com.example.service.SadafAdminRepository.sanitizeHttpsUrl("HTTPS://buymeacoffee.com/sadaf")
    )
    assertEquals(
      "https://insecure.example.com",
      com.example.service.SadafAdminRepository.sanitizeHttpsUrl("http://insecure.example.com")
    )
    assertEquals(
      "https://t.me/sadaf_channel",
      com.example.service.SadafAdminRepository.sanitizeHttpsUrl("\u200Ft.me/sadaf_channel")
    )
    assertNull(com.example.service.SadafAdminRepository.sanitizeHttpsUrl("javascript:alert(1)"))
    assertNull(com.example.service.SadafAdminRepository.sanitizeHttpsUrl("intent://evil#Intent;end"))
    assertNull(com.example.service.SadafAdminRepository.sanitizeHttpsUrl("https://has space.com"))
    assertNull(com.example.service.SadafAdminRepository.sanitizeHttpsUrl(""))

    // 1b. In-App Update Checker SemVer & ISO-8601 timestamp helpers
    assertTrue(com.example.service.SadafUpdateChecker.compareSemVer("1.2.0", "1.1.0") > 0)
    assertTrue(com.example.service.SadafUpdateChecker.compareSemVer("v2.0", "1.9.9") > 0)
    assertEquals(0, com.example.service.SadafUpdateChecker.compareSemVer("1.1.0", "1.1"))
    assertTrue(com.example.service.SadafUpdateChecker.compareSemVer("1.0.0", "1.1.0") < 0)
    assertEquals("1.2.3", com.example.service.SadafUpdateChecker.extractSemVerFromText("Sadaf Release v1.2.3"))
    assertNotNull(com.example.service.SadafUpdateChecker.parseIso8601UtcMillis("2026-12-08T18:30:00Z"))

    // 2. SupportMethodEntry safe URL helper & reactive store sorting
    val second = com.example.service.SupportMethodEntry(
      id = "sup_2",
      title = "PayPal",
      methodType = "link",
      paymentUrl = "https://paypal.me/sadaf",
      sortOrder = 2L
    )
    val first = com.example.service.SupportMethodEntry(
      id = "sup_1",
      title = "زين كاش العراق",
      methodType = "wallet",
      accountNumber = "07800000000",
      paymentUrl = "javascript:void(0)",
      sortOrder = 1L
    )
    assertNotNull(second.safeHttpsUrlOrNull())
    assertNull(first.safeHttpsUrlOrNull())

    com.example.service.SadafRemoteConfigStore.reset()
    com.example.service.SadafRemoteConfigStore.updateSupportMethods(listOf(second, first))
    assertEquals(listOf("sup_1", "sup_2"), com.example.service.SadafRemoteConfigStore.supportMethods.value.map { it.id })

    com.example.service.SadafRemoteConfigStore.updateSupportConfig(
      com.example.service.SadafSupportConfig(enabled = false, headline = "دعم التطبيق")
    )
    assertFalse(com.example.service.SadafRemoteConfigStore.supportConfig.value.enabled)

    com.example.service.SadafRemoteConfigStore.reset()
    assertTrue(com.example.service.SadafRemoteConfigStore.supportConfig.value.enabled)
    assertTrue(com.example.service.SadafRemoteConfigStore.supportMethods.value.isEmpty())
  }

  @Test
  fun testUpgradedEnginesSuite() {
    // 1. Library Arabic TTS Uthmani & abbreviation normalizer
    val normalized = com.example.service.LibraryTtsController.normalizeArabicForSpeech(
      "قال الإمام (ت 150 هـ) عن النبي ﷺ في قوله ﷻ: ﴿بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ﴾ [الفاتحة: 1] 🕌"
    )
    assertTrue("Should expand ﷺ", normalized.contains("صلى الله عليه وسلم"))
    assertTrue("Should expand ﷻ", normalized.contains("جل جلاله"))
    assertTrue("Should expand death date", normalized.contains("المتوفى سنة"))
    assertTrue("Should normalize Uthmani alif wasla", normalized.contains("الله"))
    assertFalse("Should strip citation brackets", normalized.contains("[الفاتحة: 1]"))
    assertFalse("Should strip emoji", normalized.contains("🕌"))

    // 2. EveryAyah reciter URL & approximate page lookup
    val alafasy = com.example.data.QuranData.reciters.first { it.supportsAyahSync }
    val ayahUrl = alafasy.getAyahAudioUrl(2, 255)
    assertNotNull(ayahUrl)
    assertTrue("EveryAyah URL must contain 002255.mp3", ayahUrl!!.endsWith("/002255.mp3"))
    val kursiPage = com.example.data.QuranData.getApproxPageForAyah(2, 255)
    assertTrue("Ayat al-Kursi approx page must be within Baqarah range", kursiPage in 2..49)

    // 3. Tasbih Fatimah 33-33-34 chained sequence
    val stayStage0 = com.example.ui.screens.TasbihSequenceHelper.resolveNextStage(0, 32)
    assertEquals(Pair(0, false), stayStage0)
    val advanceToStage1 = com.example.ui.screens.TasbihSequenceHelper.resolveNextStage(0, 33)
    assertEquals(Pair(1, false), advanceToStage1)
    val advanceToStage2 = com.example.ui.screens.TasbihSequenceHelper.resolveNextStage(1, 33)
    assertEquals(Pair(2, false), advanceToStage2)
    val completeCycle = com.example.ui.screens.TasbihSequenceHelper.resolveNextStage(2, 34)
    assertEquals(Pair(0, true), completeCycle)

    // 4. Sunnah Night Times (Duha, Midnight, Last Third) & Live Countdown
    val baghdad = com.example.service.PrayerTimeCalculator.predefinedCities.first { it.id == "baghdad" }
    val schedule = com.example.service.PrayerTimeCalculator.calculateTimes(baghdad)
    val sunnahTimes = com.example.service.PrayerTimeCalculator.calculateSunnahNightTimes(schedule)
    assertTrue(Regex("^\\d{2}:\\d{2}$").matches(sunnahTimes.duhaStartFormatted))
    assertTrue(Regex("^\\d{2}:\\d{2}$").matches(sunnahTimes.islamicMidnightFormatted))
    assertTrue(Regex("^\\d{2}:\\d{2}$").matches(sunnahTimes.lastThirdStartFormatted))
    val countdown = com.example.service.PrayerTimeCalculator.calculateLiveCountdown(schedule)
    assertTrue(countdown.nextPrayerName.isNotBlank())
    assertTrue(Regex("^\\d{2}:\\d{2}:\\d{2}$").matches(countdown.clockFormatted))
    assertTrue(countdown.progressFraction in 0f..1f)

    // 5. Driving ETA helper (Nominatim JSON parser verified in ExampleRobolectricTest)
    assertTrue(com.example.service.LocationHelper.calculateDrivingMinutes(2500.0) >= 3)
    assertEquals(1, com.example.service.LocationHelper.calculateDrivingMinutes(200.0))

    // 6. Cloud Dawah card model & reactive store
    val remoteCard = com.example.service.RemoteDawahCard(
      id = "card_1",
      status = "published",
      category = "قرآن كريم",
      title = "سكينة",
      arabicText = "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ",
      sourceRef = "سورة الرعد: 28",
      themeId = "gold"
    )
    com.example.service.SadafRemoteConfigStore.reset()
    com.example.service.SadafRemoteConfigStore.updateRemoteDawahCards(listOf(remoteCard))
    assertEquals(1, com.example.service.SadafRemoteConfigStore.remoteDawahCards.value.size)
    assertEquals("gold", com.example.service.SadafRemoteConfigStore.remoteDawahCards.value.first().bgTheme)
    com.example.service.SadafRemoteConfigStore.reset()
    assertTrue(com.example.service.SadafRemoteConfigStore.remoteDawahCards.value.isEmpty())
  }

  @Test
  fun testNineNewZeroAiFeatureEngines() {
    // 1. Miras Calculator Engine: Standard family (Wife 1/8, Mother 1/6, 1 Son & 2 Daughters Ta'seeb)
    val standardEstate = com.example.service.MirasCalculatorEngine.calculate(
      com.example.service.MirasInput(
        netEstateAmount = 240_000.0,
        deceasedIsMale = true,
        hasSpouse = true,
        hasMother = true,
        sonsCount = 1,
        daughtersCount = 2
      )
    )
    assertFalse(standardEstate.hasAwl)
    assertFalse(standardEstate.hasRadd)
    val totalStandard = standardEstate.shares.sumOf { it.totalAmount }
    assertEquals(240_000.0, totalStandard, 0.5)
    assertEquals(30_000.0, standardEstate.shares.first { it.heirLabel.contains("الزوجة") }.totalAmount, 0.5)
    assertEquals(40_000.0, standardEstate.shares.first { it.heirLabel.contains("الأم") }.totalAmount, 0.5)

    // Miras Awl case: Husband (1/4) + Mother (1/6) + 2 Daughters (2/3) -> 3/12+2/12+8/12 = 13/12 -> Awl!
    val awlCase = com.example.service.MirasCalculatorEngine.calculate(
      com.example.service.MirasInput(
        netEstateAmount = 130_000.0,
        deceasedIsMale = false,
        hasSpouse = true,
        hasMother = true,
        daughtersCount = 2
      )
    )
    assertTrue("Husband + Mother + 2 Daughters must trigger Awl", awlCase.hasAwl)
    assertEquals(130_000.0, awlCase.shares.sumOf { it.totalAmount }, 0.5)

    // Miras Radd case: Single Daughter (1/2) + Mother (1/6) -> remainder returned via Radd
    val raddCase = com.example.service.MirasCalculatorEngine.calculate(
      com.example.service.MirasInput(
        netEstateAmount = 100_000.0,
        deceasedIsMale = true,
        hasMother = true,
        daughtersCount = 1
      )
    )
    assertTrue("Mother + 1 Daughter with no Asabah must trigger Radd", raddCase.hasRadd)
    assertEquals(100_000.0, raddCase.shares.sumOf { it.totalAmount }, 0.5)

    // 2. Gharib al-Quran Lexicon & Asbab al-Nuzul
    val samadMatches = com.example.data.QuranLexiconData.findLexiconMatchesForAyah(
      112,
      "اللَّهُ الصَّمَدُ"
    )
    assertTrue("Should detect الصمد in Gharib lexicon", samadMatches.any { it.word.contains("الصَّمَدُ") })
    val ikhlasSabab = com.example.data.QuranLexiconData.findAsbabNuzul(112, 1)
    assertTrue("Should have authenticated Asbab al-Nuzul for Surah Al-Ikhlas", ikhlasSabab.isNotEmpty())

    // 3. Structured Islamic Learning Paths
    val tracks = com.example.data.LearningPathsData.tracks
    assertEquals(4, tracks.size)
    assertTrue(tracks.all { t ->
      t.lessons.isNotEmpty() && t.lessons.all { l ->
        l.evidence.isNotBlank() && l.checkpoints.isNotEmpty() && l.checkpoints.all { q ->
          q.correctIndex in q.options.indices
        }
      }
    })

    // 4. Daily Worship Tracker score & weekly summary
    val fullDay = com.example.service.DailyWorshipLog(
      dateKey = "2026-12-07",
      fajr = "CONGREGATION",
      dhuhr = "CONGREGATION",
      asr = "CONGREGATION",
      maghrib = "CONGREGATION",
      isha = "CONGREGATION",
      sunnahRawatibCount = 12,
      duhaDone = true,
      witrDone = true,
      fastingType = "MON_THU"
    )
    assertEquals(100, fullDay.dailyScorePercent())
    val summary = com.example.service.WorshipTrackerRepository.computeWeeklySummary(listOf(fullDay))
    assertEquals(5, summary.totalFardLogged)
    assertEquals(5, summary.totalCongregation)
    assertEquals(12, summary.totalRawatibRakats)
    assertEquals(1, summary.totalFastingDays)
    assertEquals(1, summary.activeStreakDays)

    // 5. Sleep Timer formatter
    assertEquals("15:00", com.example.service.QuranAudioController.formatSleepTimer(900))
    assertEquals("00:05", com.example.service.QuranAudioController.formatSleepTimer(5))

    // 6. Tadabbur Formatted Text Backup
    val backupText = com.example.service.TadabburExportHelper.buildFormattedTextBackup(
      listOf(
        com.example.service.LocalTadabburEntry(
          id = "t_1",
          sourceType = "AYAH",
          referenceTitle = "سورة الإخلاص • الآية 2",
          surahId = 112,
          ayahNumber = 2,
          pageNumber = 604,
          noteText = "الصمد هو السيد المقصود في جميع الحوائج.",
          tag = "تدبر",
          dateFormatted = "2026/12/07"
        )
      )
    )
    assertTrue(backupText.contains("سورة الإخلاص"))
    assertTrue(backupText.contains("الصمد"))

    // 7. Khatmah Circle JuzSlotAssignment round-trip & invite code
    val slot = com.example.service.JuzSlotAssignment("uid_1", "خالد", "COMPLETED")
    val decodedSlot = com.example.service.JuzSlotAssignment.decode(slot.encode())
    assertEquals(slot, decodedSlot)
    val invite = com.example.service.KhatmahCirclesRepository.generateInviteCode()
    assertTrue("Invite code must be 6 uppercase alphanumerics", Regex("^[A-Z0-9]{6}$").matches(invite))
  }

  @Test
  fun testSpiritualRemindersSchedulingHelpers() {
    assertEquals(Pair(6, 0), com.example.service.PrayerReminderScheduler.parseHourMinute("06:00", 7, 30))
    assertEquals(Pair(17, 45), com.example.service.PrayerReminderScheduler.parseHourMinute("17:45", 17, 0))
    assertEquals(Pair(6, 0), com.example.service.PrayerReminderScheduler.parseHourMinute("invalid", 6, 0))

    val wednesdayMorning = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.DECEMBER, 9, 8, 0, 0) // Wednesday
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val nextMorning = com.example.service.PrayerReminderScheduler.nextDailyTriggerMillis(6, 0, wednesdayMorning)
    assertTrue("Past time today must schedule for tomorrow", nextMorning > wednesdayMorning.timeInMillis)

    val nextFridayMillis = com.example.service.PrayerReminderScheduler.nextFridayTriggerMillis(9, 30, wednesdayMorning)
    val fridayCal = java.util.Calendar.getInstance().apply { timeInMillis = nextFridayMillis }
    assertEquals(java.util.Calendar.FRIDAY, fridayCal.get(java.util.Calendar.DAY_OF_WEEK))
    assertEquals(9, fridayCal.get(java.util.Calendar.HOUR_OF_DAY))
    assertEquals(30, fridayCal.get(java.util.Calendar.MINUTE))
  }

  @Test
  fun testQuranRecitationMatcherAlignmentAndMistakes() {
    val baqarah = com.example.data.QuranData.surahs.first { it.id == 2 }
    val samplePage = com.example.data.MushafPageData(
      pageNumber = 2,
      juz = 1,
      hizb = 1,
      surahs = listOf(
        com.example.data.SurahOnPage(
          surah = baqarah,
          isStartingOnThisPage = true,
          ayat = listOf(
            com.example.data.Ayah(1, "الٓمٓ", ""),
            com.example.data.Ayah(2, "ذَٰلِكَ ٱلْكِتَٰبُ لَا رَيْبَ فِيهِ هُدًى لِّلْمُتَّقِينَ", "")
          )
        )
      )
    )

    val initialSlots = com.example.service.QuranRecitationMatcher.buildWordSlotsForPage(samplePage)
    assertEquals(8, initialSlots.size)

    // 1. Muqatta'at spoken as "الف لام ميم" + accurate recitation of first 3 words of Ayah 2
    val step1 = com.example.service.QuranRecitationMatcher.alignSpokenTranscript(
      slots = initialSlots,
      cursorIndex = 0,
      spokenTranscript = "ألف لام ميم ذلك الكتاب لا",
      isFinalResult = false
    )
    assertTrue(step1.matchedAnyWord)
    assertEquals(4, step1.newCursorIndex)
    assertEquals(com.example.service.WordRecitationStatus.REVEALED_CORRECT, step1.updatedSlots[0].status)
    assertEquals(com.example.service.WordRecitationStatus.REVEALED_CORRECT, step1.updatedSlots[3].status)
    assertTrue(step1.newMistakes.isEmpty())

    // 2. Skip "ريب" and say "فيه" -> must flag "ريب" as SKIPPED_WORD mistake and reveal "فيه" as correct!
    val step2 = com.example.service.QuranRecitationMatcher.alignSpokenTranscript(
      slots = step1.updatedSlots,
      cursorIndex = step1.newCursorIndex,
      spokenTranscript = "فيه",
      isFinalResult = true
    )
    assertEquals(6, step2.newCursorIndex)
    assertEquals(com.example.service.WordRecitationStatus.REVEALED_MISTAKE, step2.updatedSlots[4].status)
    assertEquals(com.example.service.WordRecitationStatus.REVEALED_CORRECT, step2.updatedSlots[5].status)
    assertEquals(1, step2.newMistakes.size)
    assertEquals(com.example.service.RecitationMistakeType.SKIPPED_WORD, step2.newMistakes.first().mistakeType)

    // 3. Speak a wrong word on settled final result -> must flag WRONG_WORD mistake!
    val step3 = com.example.service.QuranRecitationMatcher.alignSpokenTranscript(
      slots = step2.updatedSlots,
      cursorIndex = step2.newCursorIndex,
      spokenTranscript = "نورا",
      isFinalResult = true,
      existingMistakeWordIndices = step2.newMistakes.map { it.globalWordIndex }.toSet()
    )
    assertEquals(com.example.service.WordRecitationStatus.REVEALED_MISTAKE, step3.updatedSlots[6].status)
    assertEquals(1, step3.newMistakes.size)
    assertEquals(com.example.service.RecitationMistakeType.WRONG_WORD, step3.newMistakes.first().mistakeType)

    // 4. Uthmani orthography normalization check
    assertTrue(
      com.example.service.QuranRecitationMatcher.wordsMatch(
        com.example.service.QuranRecitationMatcher.normalizeWord("ٱلصَّلَوٰةَ"),
        com.example.service.QuranRecitationMatcher.normalizeWord("الصلاة")
      )
    )
  }

  @Test
  fun testTajweedCoachCurriculumAndJsonParsing() {
    val lessons = com.example.data.TajweedCoachCurriculum.lessons
    assertEquals(22, lessons.size)
    assertEquals(7, com.example.data.TajweedCoachCurriculum.categories.size)
    val reciters = com.example.data.TajweedCoachCurriculum.coachReciters
    assertTrue("At least 4 EveryAyah coach reciters should be configured", reciters.size >= 4)

    // Verify all 7 canonical branches are represented
    com.example.data.TajweedCoachCurriculum.categories.forEach { branch ->
      assertTrue("Branch $branch must contain at least one lesson", lessons.any { it.category == branch })
    }

    lessons.forEach { lesson ->
      assertTrue("Lesson ${lesson.id} must have drills", lesson.drills.isNotEmpty())
      assertTrue("Lesson ${lesson.id} must have linguisticDef", lesson.linguisticDef.isNotBlank())
      assertTrue("Lesson ${lesson.id} must have technicalDef", lesson.technicalDef.isNotBlank())
      assertTrue("Lesson ${lesson.id} must have mushafSign", lesson.mushafSign.isNotBlank())
      assertTrue("Lesson ${lesson.id} must have detailedBreakdown", lesson.detailedBreakdown.isNotBlank())
      assertTrue("Lesson ${lesson.id} must have poemVerse", lesson.poemVerse.isNotBlank())
      assertTrue(lesson.explanation.isNotBlank())
      assertTrue(lesson.howToPronounce.isNotBlank())
      assertTrue(lesson.commonMistake.isNotBlank())
      lesson.drills.forEach { drill ->
        assertTrue(drill.surahId in 1..114)
        assertTrue(drill.ayahNumber >= 1)
        val audioUrl = reciters.first().getAyahAudioUrl(drill.surahId, drill.ayahNumber)
        assertNotNull("EveryAyah URL must resolve for ${drill.id}", audioUrl)
        assertTrue(audioUrl!!.startsWith("https://everyayah.com/data/"))
      }
    }

    // Verify all Library Tajweed rules also include linguistic & technical definitions
    com.example.data.TajweedData.rules.forEach { rule ->
      assertTrue("Library rule ${rule.id} must have linguisticDef", rule.linguisticDef.isNotBlank())
      assertTrue("Library rule ${rule.id} must have technicalDef", rule.technicalDef.isNotBlank())
    }

    val qalqalahIdx = com.example.data.TajweedCoachCurriculum.findLessonIndexForRuleId("sifat_and_qalqalah")
    assertEquals("coach_qalqalah", lessons[qalqalahIdx].id)
  }

  @Test
  fun testSpeechDeltaAudioCacheAndTajweedCategoryBadges() {
    // 1. SpeechRecognizer cumulative partial -> delta extraction prevents duplicate matching
    assertEquals(
      "بسم الله",
      com.example.service.QuranVoiceRecitationController.computeTranscriptDelta("", "بسم الله")
    )
    assertEquals(
      "الرحمن الرحيم",
      com.example.service.QuranVoiceRecitationController.computeTranscriptDelta(
        "بسم الله",
        "بسم الله الرحمن الرحيم"
      )
    )
    assertEquals(
      "",
      com.example.service.QuranVoiceRecitationController.computeTranscriptDelta(
        "بسم الله الرحمن الرحيم",
        "بسم الله الرحمن الرحيم"
      )
    )
    // Repeated Quranic words (e.g., "الرحمن") must still advance cleanly when appended
    assertEquals(
      "الرحيم",
      com.example.service.QuranVoiceRecitationController.computeTranscriptDelta(
        "الرحمن الرحيم الرحمن",
        "الرحمن الرحيم الرحمن الرحيم"
      )
    )

    // 2. TajweedAudioPlayer deterministic cache file naming
    val urlA = "https://everyayah.com/data/Husary_128kbps/001001.mp3"
    val urlB = "https://everyayah.com/data/Husary_128kbps/001002.mp3"
    val cacheA1 = com.example.service.TajweedAudioPlayer.cacheFileNameForUrl(urlA)
    val cacheA2 = com.example.service.TajweedAudioPlayer.cacheFileNameForUrl(urlA)
    val cacheB = com.example.service.TajweedAudioPlayer.cacheFileNameForUrl(urlB)
    assertEquals(cacheA1, cacheA2)
    assertNotEquals(cacheA1, cacheB)
    assertTrue(cacheA1.endsWith(".mp3"))

    // 3. TajweedProgressCalculator category mastery badges (7 canonical branches)
    val allLessons = com.example.data.TajweedCoachCurriculum.lessons
    val emptyBadges = com.example.ui.screens.TajweedProgressCalculator.buildCategoryBadges(allLessons, emptySet())
    assertEquals(7, emptyBadges.size)
    assertTrue(emptyBadges.all { !it.isEarned && it.masteredDrills == 0 })

    // Master all drills in the first category -> only that badge is earned
    val firstCategoryName = emptyBadges.first().categoryName
    val firstCatDrillKeys = allLessons
      .filter { it.category == firstCategoryName }
      .flatMap { it.drills }
      .map { "tajweed_drill_${it.id}" }
      .toSet()
    val partialBadges = com.example.ui.screens.TajweedProgressCalculator.buildCategoryBadges(allLessons, firstCatDrillKeys)
    val firstBadge = partialBadges.first { it.categoryName == firstCategoryName }
    assertTrue("Completing all drills in category must earn badge", firstBadge.isEarned)
    assertEquals(firstBadge.totalDrills, firstBadge.masteredDrills)
    assertEquals(1f, firstBadge.progress, 0.001f)
  }

  @Test
  fun testHomePrayer12hFormatAdhkarPersistenceAndNawawiTrack() {
    // 1. 12-hour Arabic prayer time formatting (ص / م)
    assertEquals(Pair("12:30", "ص"), com.example.service.PrayerTimeCalculator.format12HourArabic(0, 30))
    assertEquals(Pair("5:14", "ص"), com.example.service.PrayerTimeCalculator.format12HourArabic(5, 14))
    assertEquals(Pair("12:00", "م"), com.example.service.PrayerTimeCalculator.format12HourArabic(12, 0))
    assertEquals(Pair("5:05", "م"), com.example.service.PrayerTimeCalculator.format12HourArabic(17, 5))
    assertEquals(Pair("11:59", "م"), com.example.service.PrayerTimeCalculator.format12HourArabic(23, 59))

    // 2. Daily Adhkar counts serialization round-trip
    val originalCounts = mapOf(101 to 0, 102 to 2, 205 to 33)
    val encoded = com.example.service.UserPreferencesRepository.serializeAdhkarCounts(originalCounts)
    val decoded = com.example.service.UserPreferencesRepository.parseAdhkarCounts(encoded)
    assertEquals(originalCounts, decoded)
    assertTrue(com.example.service.UserPreferencesRepository.parseAdhkarCounts(emptySet()).isEmpty())

    // 3. Rewritten 14-lesson Nawawi Learning Track: authentic non-templated bodies & varied quizzes
    val nawawiTrack = com.example.data.LearningPathsData.tracks.first { it.id == "track_nawawi_14" }
    assertEquals(14, nawawiTrack.lessons.size)
    assertEquals(14, nawawiTrack.lessons.map { it.body }.toSet().size)
    assertEquals(14, nawawiTrack.lessons.map { it.actionStep }.toSet().size)
    val allQuestions = nawawiTrack.lessons.flatMap { it.checkpoints }
    assertTrue("Nawawi track should have at least 14 questions", allQuestions.size >= 14)
    assertEquals(allQuestions.size, allQuestions.map { it.question }.toSet().size)
    assertFalse("No templated boilerplate should remain in Nawawi track", nawawiTrack.lessons.any { it.body.contains("تأمل في ألفاظ هذا الحديث الجامع") })
    val distinctCorrectIndices = allQuestions.map { it.correctIndex }.toSet()
    assertTrue("Nawawi quiz answers must vary across option indices", distinctCorrectIndices.size >= 3)
  }

  @Test
  fun testMaherRecitationIstiadhahBasmalahDaggerAlifAndHypotheses() {
    val baqarah = com.example.data.QuranData.surahs.first { it.id == 2 }
    val page2 = com.example.data.MushafPageData(
      pageNumber = 2,
      juz = 1,
      hizb = 1,
      surahs = listOf(
        com.example.data.SurahOnPage(
          surah = baqarah,
          isStartingOnThisPage = true,
          ayat = listOf(
            com.example.data.Ayah(1, "الٓمٓ", ""),
            com.example.data.Ayah(2, "ذَٰلِكَ ٱلْكِتَٰبُ لَا رَيْبَ ۛ فِيهِ ۛ هُدًى لِّلْمُتَّقِينَ", "")
          )
        )
      )
    )

    // 1. splitAyahWords strips standalone waqf marks (ۛ) so slot count is strictly 8 words
    val slots = com.example.service.QuranRecitationMatcher.buildWordSlotsForPage(page2)
    assertEquals(8, slots.size)
    assertFalse("Standalone waqf signs must not appear as word slots", slots.any { it.displayText == "ۛ" })

    // 2. Isti'adhah + Basmalah spoken before Al-Baqarah Ayah 1 must be auto-skipped without flagging mistakes
    val istiResult = com.example.service.QuranRecitationMatcher.alignSpokenTranscript(
      slots = slots,
      cursorIndex = 0,
      spokenTranscript = "أعوذ بالله من الشيطان الرجيم بسم الله الرحمن الرحيم",
      isFinalResult = true
    )
    assertTrue("Leading Isti'adhah + Basmalah should be marked consumed", istiResult.consumedSpokenPrefix)
    assertEquals("Cursor should stay at Ayah 1 ready for Alif Lam Meem", 0, istiResult.newCursorIndex)
    assertTrue("No mistake should be logged for Isti'adhah/Basmalah", istiResult.newMistakes.isEmpty())

    // 3. Isti'adhah + Basmalah + actual verse in one continuous utterance must advance cleanly
    val continuousResult = com.example.service.QuranRecitationMatcher.alignSpokenTranscript(
      slots = slots,
      cursorIndex = 0,
      spokenTranscript = "بسم الله الرحمن الرحيم ألف لام ميم ذلك الكتاب لا ريب فيه",
      isFinalResult = false
    )
    assertTrue(continuousResult.matchedAnyWord)
    assertEquals(6, continuousResult.newCursorIndex)
    assertTrue(continuousResult.newMistakes.isEmpty())

    // 4. Uthmani dagger-Alif normalization across key Quranic words
    assertTrue(
      com.example.service.QuranRecitationMatcher.wordsMatch(
        com.example.service.QuranRecitationMatcher.normalizeWord("ذَٰلِكَ"),
        com.example.service.QuranRecitationMatcher.normalizeWord("ذلك")
      )
    )
    assertTrue(
      com.example.service.QuranRecitationMatcher.wordsMatch(
        com.example.service.QuranRecitationMatcher.normalizeWord("ٱلْكِتَٰبُ"),
        com.example.service.QuranRecitationMatcher.normalizeWord("الكتاب")
      )
    )
    assertTrue(
      com.example.service.QuranRecitationMatcher.wordsMatch(
        com.example.service.QuranRecitationMatcher.normalizeWord("ٱلرَّحْمَٰنِ"),
        com.example.service.QuranRecitationMatcher.normalizeWord("الرحمن")
      )
    )

    // 5. Conjunction accuracy preserved (short conjunction drop & و/ف Mutashabihat contrast)
    assertFalse(
      com.example.service.QuranRecitationMatcher.wordsMatch(
        com.example.service.QuranRecitationMatcher.normalizeWord("وَمَن"),
        com.example.service.QuranRecitationMatcher.normalizeWord("مَن")
      )
    )
    assertFalse(
      com.example.service.QuranRecitationMatcher.wordsMatch(
        com.example.service.QuranRecitationMatcher.normalizeWord("وَقَالَ"),
        com.example.service.QuranRecitationMatcher.normalizeWord("فَقَالَ")
      )
    )

    // 6. alignBestHypothesis selects the stronger recognition candidate
    val best = com.example.service.QuranRecitationMatcher.alignBestHypothesis(
      slots = slots,
      cursorIndex = 1,
      hypotheses = listOf("زلل الكتب", "ذلك الكتاب لا ريب"),
      isFinalResult = true
    )
    assertTrue(best.matchedAnyWord)
    assertEquals(5, best.newCursorIndex)
  }

  @Test
  fun testTajweedColorizerRulesQuranDataAndHifzQuizIntegrity() {
    val baseColor = androidx.compose.ui.graphics.Color(0xFF1A1A1A)
    val ghunnahGreen = androidx.compose.ui.graphics.Color(0xFF15803D)
    val maddRed = androidx.compose.ui.graphics.Color(0xFFC62828)
    val heavyBlue = androidx.compose.ui.graphics.Color(0xFF1E40AF)

    // 1. Izhar Mutlaq ("الدُّنْيَا") must NOT color Noon Sakinah green
    val dunyaColored = com.example.data.TajweedColorizer.colorize("الدُّنْيَا", baseColor, isNight = false)
    assertFalse(
      "Izhar Mutlaq (الدنيا) must not be highlighted as Ghunnah/Idgham",
      dunyaColored.spanStyles.any { it.item.color == ghunnahGreen }
    )

    // 2. Tanween Fath + trailing silent Alif ("خَيْرًا يَرَهُ") MUST color Ghunnah green
    val khayranColored = com.example.data.TajweedColorizer.colorize("خَيْرًا يَرَهُ", baseColor, isNight = false)
    assertTrue(
      "Tanween Fath followed by silent Alif + Ya (خيراً يره) must highlight Ghunnah",
      khayranColored.spanStyles.any { it.item.color == ghunnahGreen }
    )

    // 3. Structural Madd Lazim ("الضَّالِّينَ") & Madd Wajib ("جَاءَ") must highlight Madd red even without U+0653
    val dhallinColored = com.example.data.TajweedColorizer.colorize("الضَّالِّينَ", baseColor, isNight = false)
    assertTrue(
      "Madd Lazim in الضالين must be highlighted red",
      dhallinColored.spanStyles.any { it.item.color == maddRed }
    )
    val jaaColored = com.example.data.TajweedColorizer.colorize("جَاءَ", baseColor, isNight = false)
    assertTrue(
      "Madd Wajib in جاء must be highlighted red",
      jaaColored.spanStyles.any { it.item.color == maddRed }
    )

    // 4. Lafz Al-Jalalah: heavy after fatha/damma ("قُلْ هُوَ اللَّهُ"), light after kasra ("بِسْمِ اللَّهِ")
    val qulHuwaAllah = com.example.data.TajweedColorizer.colorize("قُلْ هُوَ اللَّهُ", baseColor, isNight = false)
    val allahLamIdx = "قُلْ هُوَ اللَّهُ".lastIndexOf('ل')
    assertTrue(
      "Second Lam of الله after fatha must be highlighted heavy (Tafkheem)",
      qulHuwaAllah.spanStyles.any { it.start <= allahLamIdx && it.end > allahLamIdx && it.item.color == heavyBlue }
    )
    val bismillah = com.example.data.TajweedColorizer.colorize("بِسْمِ اللَّهِ", baseColor, isNight = false)
    val bismLamIdx = "بِسْمِ اللَّهِ".lastIndexOf('ل')
    assertFalse(
      "Second Lam of الله after kasra (بسم الله) must NOT be highlighted heavy",
      bismillah.spanStyles.any { it.start <= bismLamIdx && it.end > bismLamIdx && it.item.color == heavyBlue }
    )

    // 5. QuranData reciter accuracy: Al-Muhaisny must NOT point to Tablawy's EveryAyah folder
    val muhaisny = com.example.data.QuranData.reciters.first { it.id == "mhsne" }
    assertNull("Muhammad Al-Muhaisny should not use another reciter's EveryAyah folder", muhaisny.everyAyahFolder)

    // 6. HifzQuizEngine.hasTrackedSurahs check
    assertFalse(com.example.data.HifzQuizEngine.hasTrackedSurahs(emptyMap()))
    assertFalse(com.example.data.HifzQuizEngine.hasTrackedSurahs(mapOf(1 to com.example.service.MemorizeStatus.NOT_STARTED)))
    assertTrue(com.example.data.HifzQuizEngine.hasTrackedSurahs(mapOf(1 to com.example.service.MemorizeStatus.MEMORIZED)))
  }

  @Test
  fun testFullQuranSearchHijriOffsetAndPersonalDuaSerialization() {
    // 1. Diacritic-insensitive Quran search across built-in / full Ayat
    val kursiHits = com.example.data.QuranData.searchAyat("الله لا اله الا هو الحي القيوم", limit = 10)
    assertTrue("Should find Ayat al-Kursi without diacritics", kursiHits.any { it.surah.id == 2 && it.ayah.number == 255 })
    val shortQuery = com.example.data.QuranData.searchAyat("ا", limit = 10)
    assertTrue("Single-character query should return empty to avoid noise", shortQuery.isEmpty())

    // 2. Hijri moon-sighting offset (-2..+2) shifting & clamping
    val baseDate = java.time.LocalDate.of(2026, 3, 15)
    val zeroOffset = com.example.service.HijriSeasonsCalendar.convertGregorianToHijri(baseDate, offsetDays = 0)
    val plusOne = com.example.service.HijriSeasonsCalendar.convertGregorianToHijri(baseDate, offsetDays = 1)
    val minusOne = com.example.service.HijriSeasonsCalendar.convertGregorianToHijri(baseDate, offsetDays = -1)
    val clampedPlus = com.example.service.HijriSeasonsCalendar.convertGregorianToHijri(baseDate, offsetDays = 99)
    val plusTwo = com.example.service.HijriSeasonsCalendar.convertGregorianToHijri(baseDate, offsetDays = 2)
    assertNotEquals("Offset +1 must shift Hijri date", zeroOffset.formatted, plusOne.formatted)
    assertNotEquals("Offset -1 must shift Hijri date", zeroOffset.formatted, minusOne.formatted)
    assertEquals("Out-of-range offset must clamp to +2", plusTwo.formatted, clampedPlus.formatted)

    // 3. Personal Dua serialization round-trip
    val dua = com.example.service.PersonalDuaEntry(
      id = "dua_test_1",
      title = "دعاء للوالدين",
      text = "رب ارحمهما كما ربياني صغيرا\nوارزقهما الفردوس الأعلى",
      category = "الوالدين",
      createdDate = "2026/12/11"
    )
    val serialized = com.example.service.UserPreferencesRepository.serializePersonalDua(dua)
    val restored = com.example.service.UserPreferencesRepository.parsePersonalDuas(setOf(serialized))
    assertEquals(1, restored.size)
    assertEquals(dua.id, restored.first().id)
    assertEquals(dua.title, restored.first().title)
    assertTrue(restored.first().text.contains("\n"))
  }

  @Test
  fun testAdminAnalyticsSummaryAndExpandedFeatureFlags() {
    val nowMs = 1_765_440_000_000L // fixed UTC reference
    val todayKey = com.example.service.SadafAdminAnalyticsRepository.formatUtcDateKey(nowMs)
    val yesterdayKey = com.example.service.SadafAdminAnalyticsRepository.formatUtcDateKey(nowMs - 24L * 3600_000L)

    fun ts(ms: Long) = com.google.firebase.Timestamp(java.util.Date(ms))

    val records = listOf(
      com.example.service.AppTelemetryRecord(
        id = "u1",
        userId = "u1",
        appVersion = "1.3.0",
        versionCode = 4L,
        androidSdk = 35L,
        deviceModel = "Samsung S24",
        countryCode = "IQ",
        sessionsCount = 12L,
        lastActiveDateKey = todayKey,
        firstSeenAt = ts(nowMs - 2L * 24L * 3600_000L), // new in last 7d
        lastSeenAt = ts(nowMs - 5L * 60_000L) // online now + DAU + WAU + MAU
      ),
      com.example.service.AppTelemetryRecord(
        id = "u2",
        userId = "u2",
        appVersion = "1.3.0",
        versionCode = 4L,
        androidSdk = 34L,
        deviceModel = "Pixel 8",
        countryCode = "SA",
        sessionsCount = 8L,
        lastActiveDateKey = yesterdayKey,
        firstSeenAt = ts(nowMs - 20L * 24L * 3600_000L), // older than 7d
        lastSeenAt = ts(nowMs - 3L * 24L * 3600_000L) // WAU + MAU
      ),
      com.example.service.AppTelemetryRecord(
        id = "u3",
        userId = "u3",
        appVersion = "1.2.0",
        versionCode = 3L,
        androidSdk = 33L,
        deviceModel = "Xiaomi 13",
        countryCode = "EG",
        sessionsCount = 4L,
        lastActiveDateKey = "2025-11-01",
        firstSeenAt = ts(nowMs - 45L * 24L * 3600_000L),
        lastSeenAt = ts(nowMs - 20L * 24L * 3600_000L) // MAU only
      )
    )

    val summary = com.example.service.SadafAdminAnalyticsRepository.computeUsersAnalyticsSummary(records, nowMs)
    assertEquals(3, summary.totalRegisteredUsers)
    assertEquals(1, summary.onlineNowCount)
    assertEquals(1, summary.dailyActiveUsers)
    assertEquals(2, summary.weeklyActiveUsers)
    assertEquals(3, summary.monthlyActiveUsers)
    assertEquals(1, summary.newUsersLast7Days)
    assertEquals(24L, summary.totalSessionsCount)
    assertEquals(8.0, summary.avgSessionsPerUser, 0.01)
    assertEquals("1.3.0", summary.versionBreakdown.first().first)
    assertEquals(2, summary.versionBreakdown.first().second)
    assertEquals(7, summary.last7DaysActivity.size)
    assertEquals("اليوم", summary.last7DaysActivity.last().first)
    assertEquals(1, summary.last7DaysActivity.last().second)

    // Android SDK label & relative time helpers
    assertEquals("Android 15", com.example.service.SadafAdminAnalyticsRepository.formatAndroidApiLabel(35))
    assertEquals("Android 14", com.example.service.SadafAdminAnalyticsRepository.formatAndroidApiLabel(34))
    assertEquals("الآن", com.example.service.SadafAdminAnalyticsRepository.formatRelativeArabicTime(nowMs - 30_000L, nowMs))
    assertTrue(
      com.example.service.SadafAdminAnalyticsRepository.formatRelativeArabicTime(nowMs - 5L * 60_000L, nowMs)
        .contains("متصل")
    )

    // Expanded 12-flag SadafAppConfig defaults must all be enabled
    val defaults = com.example.service.SadafAppConfig()
    assertTrue(defaults.enableQuizGame)
    assertTrue(defaults.enableHifzStudio)
    assertTrue(defaults.enableZakatSeasons)
    assertTrue(defaults.enableCardStudio)
    assertTrue(defaults.enableMosqueFinder)
    assertTrue(defaults.enableSupportPage)
    assertTrue(defaults.enableTajweedCoach)
    assertTrue(defaults.enableMaherVoice)
    assertTrue(defaults.enableHijriCalendar)
    assertTrue(defaults.enableKhatmahCircles)
    assertTrue(defaults.enableLearningPaths)
    assertTrue(defaults.enableWorshipTracker)
  }
}




