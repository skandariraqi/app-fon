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
    assertNotNull(makkah.audioUrl)
  }

  @Test
  fun testMainDestinationsIncludeSettings() {
    val destinations = com.example.ui.components.MainDestination.values()
    assertTrue(destinations.any { it.name == "SETTINGS" })
  }

  @Test
  fun testMushafPalettesAndPageUrl() {
    val parchment = com.example.ui.screens.MushafPalettes.get("parchment")
    assertEquals("parchment", parchment.id)
    val page4Url = com.example.data.QuranData.getMushafPageImageUrl(4)
    assertTrue("Page 4 url must point to page004", page4Url.contains("page004.png"))
  }

  @Test
  fun testLocationHelperMosquesAndDistance() {
    val mosques = com.example.service.LocationHelper.getNearbyMosques(21.4225, 39.8262)
    assertTrue("Should return nearby mosques sorted by distance", mosques.size >= 5)
    for (i in 0 until mosques.size - 1) {
      assertTrue(mosques[i].distanceMeters <= mosques[i + 1].distanceMeters)
    }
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
