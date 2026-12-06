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
}
