package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.QuranData
import com.example.service.PrayerTimeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("سَدْف", appName)
  }

  @Test
  fun `verify quran surahs list has 114 surahs`() {
    assertEquals(114, QuranData.surahs.size)
    assertEquals("الفاتحة", QuranData.surahs.first().nameArabic)
    assertEquals("الناس", QuranData.surahs.last().nameArabic)
  }

  @Test
  fun `verify quran reciters and 604 mushaf pages`() {
    assertEquals(80, QuranData.reciters.size)
    assertEquals("عبد الباسط عبد الصمد", QuranData.reciters.first().name)
    assertEquals("أحمد الحواشي", QuranData.reciters.last().name)
    val page1 = QuranData.getPageData(1)
    assertEquals(1, page1.pageNumber)
    assertEquals(1, page1.juz)
    
    val page604 = QuranData.getPageData(604)
    assertEquals(604, page604.pageNumber)
    assertEquals(30, page604.juz)

    val page4Url = QuranData.getMushafPageImageUrl(4)
    assertEquals("https://android.quran.com/data/width_1024/page004.png", page4Url)
    val baqarahAyat = QuranData.getAyatForSurah(2)
    assertEquals("الم", baqarahAyat.first().text)
  }

  @Test
  fun `verify 99 names of Allah and Athan voices`() {
    assertEquals(99, com.example.data.NamesOfAllahData.names.size)
    assertEquals("الرَّحْمَنُ", com.example.data.NamesOfAllahData.names.first().name)
    assertEquals("الصَّبُورُ", com.example.data.NamesOfAllahData.names.last().name)
    
    assertEquals(6, com.example.service.AthanData.muadhins.size)
    val city = PrayerTimeCalculator.predefinedCities.first()
    val schedule = PrayerTimeCalculator.calculateTimes(city)
    assertNotNull(schedule.fajr)
    assertNotNull(schedule.dhuhr)
    assertNotNull(schedule.asr)
    assertNotNull(schedule.maghrib)
    assertNotNull(schedule.isha)
  }

  @Test
  fun `verify overpass json mosque parsing sorts by distance`() {
    val sampleJson = """
      {
        "elements": [
          {"type": "node", "id": 1, "lat": 33.3180, "lon": 44.3700, "tags": {"name:ar": "جامع الإمام الأعظم", "addr:suburb": "الأعظمية"}},
          {"type": "way", "id": 2, "center": {"lat": 33.3155, "lon": 44.3665}, "tags": {"name": "مسجد النور", "addr:street": "شارع فلسطين"}}
        ]
      }
    """.trimIndent()
    val mosques = com.example.service.LocationHelper.parseOverpassMosquesJson(sampleJson, 33.3152, 44.3661)
    assertEquals(2, mosques.size)
    assertTrue("Mosques should be sorted ascending by distance", mosques[0].distanceMeters <= mosques[1].distanceMeters)
    assertEquals("مسجد النور", mosques[0].name)
  }

  @Test
  fun `verify nominatim place search json parsing`() {
    val sampleNominatim = """
      [
        {"lat":"33.3152","lon":"44.3661","display_name":"الكرادة، بغداد، العراق","name":"الكرادة"},
        {"lat":"24.7136","lon":"46.6753","display_name":"العليا، الرياض، السعودية"}
      ]
    """.trimIndent()
    val places = com.example.service.LocationHelper.parseNominatimPlacesJson(sampleNominatim)
    assertEquals(2, places.size)
    assertEquals("الكرادة", places[0].shortName)
    assertEquals(33.3152, places[0].latitude, 0.0001)
    assertEquals("العليا", places[1].shortName)
  }
}
