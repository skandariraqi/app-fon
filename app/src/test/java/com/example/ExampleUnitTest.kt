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
  fun testMainDestinationsIncludeSettings() {
    val destinations = com.example.ui.components.MainDestination.values()
    assertTrue(destinations.any { it.name == "SETTINGS" })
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
}
