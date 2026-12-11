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
          {"type": "way", "id": 2, "center": {"lat": 33.3155, "lon": 44.3665}, "tags": {"name": "مسجد النور", "addr:street": "شارع فلسطين"}},
          {"type": "node", "id": 3, "lat": 33.3165, "lon": 44.3672, "tags": {"name": "مصلى الرحمة"}},
          {"type": "way", "id": 4, "center": {"lat": 33.3160, "lon": 44.3668}, "tags": {"highway": "residential", "name": "شارع الجامع"}},
          {"type": "node", "id": 5, "lat": 33.3158, "lon": 44.3666, "tags": {"amenity": "place_of_worship", "religion": "christian", "name": "كنيسة السلام"}}
        ]
      }
    """.trimIndent()
    val mosques = com.example.service.LocationHelper.parseOverpassMosquesJson(sampleJson, 33.3152, 44.3661)
    assertEquals(3, mosques.size)
    assertTrue("Mosques should be sorted ascending by distance", mosques[0].distanceMeters <= mosques[1].distanceMeters)
    assertEquals("مسجد النور", mosques[0].name)
    assertEquals("مصلى الرحمة", mosques[1].name)
    assertEquals("جامع الإمام الأعظم", mosques[2].name)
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

  @Test
  fun `verify github releases apk downloads json parser aggregates accurately`() {
    val sampleReleases = """
      [
        {
          "tag_name": "v1.3.0",
          "name": "سَدْف 1.3.0",
          "draft": false,
          "published_at": "2026-12-10T14:00:00Z",
          "assets": [
            {"name": "sadaf-v1.3.0.apk", "size": 31457280, "download_count": 142},
            {"name": "checksums.txt", "size": 1024, "download_count": 99}
          ]
        },
        {
          "tag_name": "v1.2.0",
          "name": "سَدْف 1.2.0",
          "draft": false,
          "published_at": "2026-12-01T09:00:00Z",
          "assets": [
            {"name": "sadaf-v1.2.0-arm64.apk", "size": 26214400, "download_count": 85},
            {"name": "sadaf-v1.2.0-universal.apk", "size": 30408704, "download_count": 23}
          ]
        },
        {
          "tag_name": "v1.4.0-draft",
          "name": "Draft Release",
          "draft": true,
          "published_at": "2026-12-11T00:00:00Z",
          "assets": [
            {"name": "sadaf-draft.apk", "size": 31457280, "download_count": 500}
          ]
        }
      ]
    """.trimIndent()

    val snap = com.example.service.SadafAdminAnalyticsRepository.parseGithubReleasesDownloadsJson(sampleReleases)
    assertEquals(null, snap.errorMessage)
    assertEquals(250, snap.totalApkDownloads)
    assertEquals("v1.3.0", snap.latestReleaseTag)
    assertEquals(142, snap.latestReleaseDownloads)
    assertEquals(2, snap.releasesCount)
    assertEquals(2, snap.releases.size)
    assertEquals(30.0, snap.releases[0].apkSizeMb, 0.1)
    assertEquals(108, snap.releases[1].downloadCount)
  }

  @Test
  fun `verify first-run onboarding state and returning-user auto-bypass`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("zad_al_muslim_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()

    // Brand-new install should show onboarding
    val freshRepo = com.example.service.UserPreferencesRepository(context)
    assertEquals(false, freshRepo.settings.value.onboardingCompleted)

    // Completing onboarding persists true across repository reloads
    freshRepo.markOnboardingCompleted()
    assertEquals(true, freshRepo.settings.value.onboardingCompleted)
    val reloadedRepo = com.example.service.UserPreferencesRepository(context)
    assertEquals(true, reloadedRepo.settings.value.onboardingCompleted)

    // Returning user upgrading from an older version (has saved city, no onboarding flag) skips onboarding
    prefs.edit().clear().putString("selected_city_id", "baghdad").commit()
    val returningRepo = com.example.service.UserPreferencesRepository(context)
    assertEquals(true, returningRepo.settings.value.onboardingCompleted)
  }

  @Test
  fun `verify customizable home quick shortcuts persistence and max limit`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("zad_al_muslim_prefs", Context.MODE_PRIVATE).edit().clear().commit()

    val repo = com.example.service.UserPreferencesRepository(context)
    assertEquals(
      com.example.service.UserSettings.DEFAULT_HOME_SHORTCUT_IDS,
      repo.settings.value.pinnedHomeShortcutIds
    )

    repo.setPinnedHomeShortcuts(listOf("mushaf", "hijri", "duas"))
    assertEquals(listOf("mushaf", "hijri", "duas"), repo.settings.value.pinnedHomeShortcutIds)

    val reloaded = com.example.service.UserPreferencesRepository(context)
    assertEquals(listOf("mushaf", "hijri", "duas"), reloaded.settings.value.pinnedHomeShortcutIds)

    // Clamping to max 8 distinct shortcuts
    reloaded.setPinnedHomeShortcuts(
      listOf("mushaf", "tajweed", "maher", "hijri", "prayer", "adhkar", "duas", "tasbih", "zakat", "names")
    )
    assertEquals(8, reloaded.settings.value.pinnedHomeShortcutIds.size)
  }

  @Test
  fun `verify update checker targets immutable latest release endpoints`() {
    assertTrue(
      com.example.service.SadafUpdateChecker.RELEASE_VERSION_MANIFEST_URL.contains("/releases/latest/")
    )
    assertTrue(
      com.example.service.SadafUpdateChecker.GITHUB_LATEST_RELEASE_API.endsWith("/releases/latest")
    )
    assertTrue(
      com.example.service.SadafUpdateChecker.DEFAULT_APK_DOWNLOAD_URL.endsWith("/releases/latest")
    )
  }

  @Test
  fun `verify local on-device Tajweed transcript evaluation passes accurate recitation and flags missing words`() {
    val firstLesson = com.example.data.TajweedCoachCurriculum.lessons.first()
    val firstDrill = firstLesson.drills.first() // Surah Quraysh Ayah 4

    // Accurate spoken recitation matching Quraysh Ayah 4
    val passResult = com.example.service.TajweedCoachViewModel.evaluateLocalDrillTranscript(
      hypotheses = listOf("الذي اطعمهم من جوع وامنهم من خوف"),
      lesson = firstLesson,
      drill = firstDrill
    )
    assertEquals(true, passResult.isLocalEvaluation)
    assertEquals(true, passResult.passed)
    assertTrue("Expected high score >= 80, got ${passResult.score}", passResult.score >= 80)

    // Incomplete recitation missing the target phrase ("مِّنْ خَوْفٍ")
    val failResult = com.example.service.TajweedCoachViewModel.evaluateLocalDrillTranscript(
      hypotheses = listOf("الذي اطعمهم من جوع"),
      lesson = firstLesson,
      drill = firstDrill
    )
    assertEquals(true, failResult.isLocalEvaluation)
    assertEquals(false, failResult.passed)
    assertTrue(failResult.mistakeFocusWord.isNotBlank())
    assertEquals(true, failResult.replaySheikhRecommended)
  }

  @Test
  fun `verify Tajweed diagnostic error preserves exact App Check and server reason`() {
    val msg = com.example.service.TajweedCoachViewModel.buildFriendlyArabicError(
      lowercaseChain = "firebaseaiexception: 403 app check token rejected",
      rawDetail = "HTTP 403: App attestation failed for unregistered debug build",
      isOffline = false,
      isQuota = false,
      appCheckSummary = "AppCheck[reCAPTCHA-Enterprise]: Site key attestation denied"
    )
    assertTrue(msg.contains("AppCheck/403"))
    assertTrue(msg.contains("HTTP 403: App attestation failed"))
    assertTrue(msg.contains("AppCheck[reCAPTCHA-Enterprise]"))
    assertTrue(msg.contains("التقييم الصوتي المحلي"))
  }
}


