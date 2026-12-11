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

  @Test
  fun `verify photon and nominatim mosque fallback parsers filter by radius and type`() {
    val baghdadLat = 33.3465
    val baghdadLon = 44.3310

    val photonJson = """
      {
        "features": [
          {
            "geometry": { "coordinates": [44.3330, 33.3475] },
            "properties": {
              "osm_id": 1001,
              "osm_type": "N",
              "osm_value": "place_of_worship",
              "name": "جامع الحرية الكبير",
              "district": "الحرية الثانية",
              "city": "بغداد"
            }
          },
          {
            "geometry": { "coordinates": [44.3350, 33.3480] },
            "properties": {
              "osm_id": 1002,
              "osm_type": "W",
              "osm_value": "restaurant",
              "name": "مطعم بغداد"
            }
          },
          {
            "geometry": { "coordinates": [44.6000, 33.6000] },
            "properties": {
              "osm_id": 1003,
              "osm_type": "N",
              "osm_value": "place_of_worship",
              "name": "مسجد بعيد خارج النطاق"
            }
          }
        ]
      }
    """.trimIndent()

    val photonMosques = com.example.service.LocationHelper.parsePhotonMosquesJson(
      photonJson, baghdadLat, baghdadLon, 3000
    )
    assertEquals(1, photonMosques.size)
    assertEquals("جامع الحرية الكبير", photonMosques.first().name)
    assertTrue(photonMosques.first().neighborhood.contains("الحرية الثانية"))

    val nominatimJson = """
      [
        {
          "osm_id": 2001,
          "lat": "33.3470",
          "lon": "44.3325",
          "name": "مسجد النور",
          "display_name": "مسجد النور، الحرية، بغداد، العراق"
        }
      ]
    """.trimIndent()
    val nominatimMosques = com.example.service.LocationHelper.parseNominatimMosquesJson(
      nominatimJson, baghdadLat, baghdadLon, 3000
    )
    assertEquals(1, nominatimMosques.size)
    assertEquals("مسجد النور", nominatimMosques.first().name)
  }

  @Test
  fun `verify tajweed coach evaluation json parsing`() {
    val mistakeJson = """
      {
        "passed": false,
        "score": 58,
        "heardSummary": "قرأت الآية بشكل صحيح مع تقصير الغنة.",
        "ruleVerdict": "تحتاج إطالة الغنة حركتين.",
        "mistakeFocusWord": "لَيُنبَذَنَّ",
        "mistakeDetail": "أظهرت النون قبل الباء بدل قلبها ميماً مخفاة بغنة.",
        "correctionStep": "لامس الشفتين بلطف مع غنة حركتين من الخيشوم.",
        "replaySheikhRecommended": true
      }
    """.trimIndent()
    val parsed = com.example.service.TajweedCoachViewModel.parseTajweedEvaluationJson(mistakeJson)
    assertEquals(false, parsed.passed)
    assertEquals(58, parsed.score)
    assertEquals("لَيُنبَذَنَّ", parsed.mistakeFocusWord)
    assertTrue(parsed.replaySheikhRecommended)
  }

  @Test
  fun `verify local backup v2 round trip and v1 backward compatibility`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sourcePrefs = com.example.service.UserPreferencesRepository(context)
    sourcePrefs.addPersonalDua("دعاء التوفيق", "اللهم وفقني لما تحب وترضى", "العلم")
    sourcePrefs.setQadaFastingPlan(totalDays = 7, completedDays = 3)
    sourcePrefs.adjustQadaPrayer("fajr", 4)
    sourcePrefs.adjustQadaPrayer("isha", 2)
    sourcePrefs.setHijriDayOffset(-1)
    sourcePrefs.setFastingSunnahReminder(false)
    sourcePrefs.recordMaherPageCompleted(accuracyPercent = 96)
    sourcePrefs.markTajweedLessonNeedsReview("idgham_ghunnah")

    val backupJson = com.example.service.LocalBackupManager.buildBackupJson(sourcePrefs)
    assertTrue("Backup JSON must carry schemaVersion 2", backupJson.contains("\"schemaVersion\": 2"))
    assertTrue("Backup JSON must include personalDuas", backupJson.contains("دعاء التوفيق"))

    // Reset SharedPreferences cleanly to simulate restoring on a fresh device
    context.getSharedPreferences("zad_al_muslim_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val targetPrefs = com.example.service.UserPreferencesRepository(context)
    val restoreResult = com.example.service.LocalBackupManager.restoreFromBackupJson(backupJson, targetPrefs)
    assertTrue("Restore v2 should succeed: ${restoreResult.message}", restoreResult.success)

    val restored = targetPrefs.settings.value
    assertEquals(1, restored.personalDuas.size)
    assertEquals("دعاء التوفيق", restored.personalDuas.first().title)
    assertEquals(7, restored.qadaFastingTotal)
    assertEquals(3, restored.qadaFastingCompleted)
    assertEquals(4, restored.qadaFajr)
    assertEquals(2, restored.qadaIsha)
    assertEquals(-1, restored.hijriDayOffset)
    assertEquals(false, restored.fastingSunnahReminder)
    assertEquals(1, restored.maherSessionsCompleted)
    assertEquals(96, restored.maherBestAccuracy)
    assertTrue("idgham_ghunnah" in restored.tajweedReviewLessonIds)

    // Backward compatibility: v1 backup without v2 keys must still succeed without crashing or clobbering defaults
    val legacyV1Json = """
      {
        "format": "sadaf_local_backup",
        "schemaVersion": 1,
        "khatmahDays": 15,
        "mushafReadPages": [1, 2, 3],
        "memorizeMap": {"1": "MEMORIZED"}
      }
    """.trimIndent()
    val v1Result = com.example.service.LocalBackupManager.restoreFromBackupJson(legacyV1Json, targetPrefs)
    assertTrue("Legacy v1 backup must restore cleanly", v1Result.success)
    assertEquals(3, v1Result.restoredPages)
    assertEquals(1, v1Result.restoredSurahs)
  }
}

