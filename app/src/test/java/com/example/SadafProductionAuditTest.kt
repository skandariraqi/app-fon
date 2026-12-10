package com.example

import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.HifzQuizEngine
import com.example.data.HifzQuizMode
import com.example.data.HifzQuizScope
import com.example.data.MutashabihatEngine
import com.example.data.QuranData
import com.example.data.QuranLexiconData
import com.example.data.QuranThematicIndexData
import com.example.data.TajweedColorizer
import com.example.service.LocalBackupManager
import com.example.service.SadafAppConfig
import com.example.service.SadafBillingManager
import com.example.service.SadafSupportConfig
import com.example.service.UserPreferencesRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SadafProductionAuditTest {

    @Before
    fun loadFullOfflineQuran() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val loaded = QuranData.ensureFullQuranLoaded(context)
        assertTrue("Full offline Uthmani Quran asset must load cleanly", loaded)
        assertTrue(QuranData.isFullOfflineQuranLoaded())
        assertTrue("Full offline 6,236-Ayah Tafsir al-Muyassar must load cleanly", QuranData.isFullOfflineTafsirLoaded())
    }

    @Test
    fun fullOfflineQuran_hasAll114Surahs_6236Ayat_and604MedinaPages() {
        assertEquals(114, QuranData.surahs.size)
        var totalAyat = 0
        for (surah in QuranData.surahs) {
            val ayat = QuranData.getAyatForSurah(surah.id)
            assertEquals(
                "Surah ${surah.id} (${surah.nameArabic}) ayah count mismatch",
                surah.ayahCount,
                ayat.size
            )
            ayat.forEach { ayah ->
                assertTrue("Ayah ${surah.id}:${ayah.number} must have authentic Tafsir al-Muyassar", ayah.tafseer.length >= 8)
                assertFalse(
                    "Ayah ${surah.id}:${ayah.number} must not use placeholder tafsir",
                    ayah.tafseer.startsWith("سورة ${surah.nameArabic} • الآية")
                )
            }
            totalAyat += ayat.size
        }
        assertEquals(6236, totalAyat)

        // Verify all 604 Medina Mushaf pages have non-empty Ayat
        for (page in 1..604) {
            val pageData = QuranData.getPageData(page)
            assertTrue("Page $page must have at least one Surah", pageData.surahs.isNotEmpty())
            val pageAyatCount = pageData.surahs.sumOf { it.ayat.size }
            assertTrue("Page $page must contain Ayat", pageAyatCount > 0)
        }

        // Spot-check exact Medina Mushaf page mappings
        assertEquals(1, QuranData.getApproxPageForAyah(1, 1))
        assertEquals(42, QuranData.getApproxPageForAyah(2, 255)) // Ayat al-Kursi
        assertEquals(604, QuranData.getApproxPageForAyah(112, 1))
        assertEquals(604, QuranData.getApproxPageForAyah(114, 6))

        val page604 = QuranData.getPageData(604)
        assertEquals(listOf(112, 113, 114), page604.surahs.map { it.surah.id })
    }

    @Test
    fun tajweedColorizer_producesStyledSpansOnUthmaniVerses() {
        val kursi = QuranData.getAyatForSurah(2).first { it.number == 255 }.text
        val styled = TajweedColorizer.colorize(
            text = kursi,
            baseTextColor = Color.Black,
            isNight = false
        )
        assertEquals(kursi, styled.text)
        assertTrue("Tajweed engine should apply color spans on Ayat al-Kursi", styled.spanStyles.isNotEmpty())
    }

    @Test
    fun mutashabihatEngine_findsSimilarVersesAcrossFullQuran() {
        val baqarah = QuranData.surahs.first { it.id == 2 }
        val kursiAyah = QuranData.getAyatForSurah(2).first { it.number == 255 }
        val matches = MutashabihatEngine.findSimilarVerses(baqarah, kursiAyah, maxResults = 5)
        assertTrue("Expected real similar verses for 2:255 across full Quran", matches.isNotEmpty())

        val firstMatch = matches.first()
        val diffText = MutashabihatEngine.highlightDifferences(
            ayahText = firstMatch.ayah.text,
            sharedNormalizedWords = firstMatch.sharedWords,
            baseColor = Color.Black,
            diffColor = Color.Red
        )
        assertTrue(diffText.text.isNotBlank())
    }

    @Test
    fun hifzQuizEngine_generatesQuestionsAcrossAllThreeModes() {
        for (mode in HifzQuizMode.entries) {
            val questions = HifzQuizEngine.generateSession(
                mode = mode,
                scope = HifzQuizScope.ALL_QURAN,
                currentSurahId = 2,
                memoMap = emptyMap(),
                questionCount = 5
            )
            assertTrue("Mode $mode should generate questions", questions.isNotEmpty())
            questions.forEach { q ->
                assertEquals(4, q.options.size)
                assertTrue(q.correctOptionIndex in 0..3)
                assertTrue(q.promptText.isNotBlank())
            }
        }
    }

    @Test
    fun thematicIndexAndLexicon_resolveAuthenticContentOffline() {
        assertEquals(10, QuranThematicIndexData.topics.size)
        val totalRefs = QuranThematicIndexData.topics.sumOf { it.verses.size }
        assertTrue("Thematic index should have 70+ curated verses", totalRefs >= 70)

        for (topic in QuranThematicIndexData.topics) {
            for (ref in topic.verses) {
                val resolvedText = QuranThematicIndexData.resolveAyahText(ref)
                assertTrue(
                    "Thematic ref ${ref.surahId}:${ref.ayahNumber} must resolve authentic text",
                    resolvedText.isNotBlank()
                )
            }
        }

        // Expanded Gharib lexicon & Asbab al-Nuzul lookups
        val ikhlasText = QuranData.getAyatForSurah(112).joinToString(" ") { it.text }
        val gharibSample = QuranLexiconData.findLexiconMatchesForAyah(112, ikhlasText)
        assertTrue("Gharib lexicon should match Al-Ikhlas terms", gharibSample.isNotEmpty())
        val asbab = QuranLexiconData.findAsbabNuzul(112, 1)
        assertTrue("Asbab al-Nuzul should cover Al-Ikhlas", asbab.isNotEmpty())
    }

    @Test
    fun localBackupManager_roundTripAndInvalidJsonSafety() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = UserPreferencesRepository(context)
        prefs.setKhatmahDays(15)
        prefs.toggleMushafPageRead(7)
        prefs.addLocalTadabburNote(
            sourceType = "AYAH",
            referenceTitle = "سورة الفاتحة",
            surahId = 1,
            ayahNumber = 1,
            pageNumber = 1,
            noteText = "خاطرة اختبارية",
            tag = "تدبر"
        )

        val json = LocalBackupManager.buildBackupJson(prefs)
        assertTrue(json.contains("sadaf_local_backup"))

        val restoreOk = LocalBackupManager.restoreFromBackupJson(json, prefs)
        assertTrue(restoreOk.success)

        val restoreBad = LocalBackupManager.restoreFromBackupJson("{invalid json", prefs)
        assertFalse(restoreBad.success)
    }

    @Test
    fun playStoreBillingAndCompliance_supportTiersConfigured() {
        assertTrue("Play Billing support screen should be enabled by default", SadafAppConfig().enableSupportPage)
        assertTrue("Play Billing SupportConfig should be enabled by default", SadafSupportConfig().enabled)
        assertEquals(4, SadafBillingManager.SUPPORT_TIERS.size)
        val ids = SadafBillingManager.SUPPORT_TIERS.map { it.productId }
        assertEquals(ids.distinct().size, ids.size)
        ids.forEach { id ->
            assertTrue("Product ID $id must match Google Play SKU pattern", id.matches(Regex("^[a-z0-9_]+$")))
        }
    }

    @Test
    fun quickSocialPublisher_generatesValidDraftsAndFormattedPosts() {
        for (type in com.example.service.QuickPostTemplateType.entries) {
            val draft = com.example.service.SadafSocialPublisher.generateDraft(type)
            assertTrue("Draft cardText must be non-blank for $type", draft.cardText.isNotBlank())
            assertTrue("Draft sourceLabel must be non-blank for $type", draft.sourceLabel.isNotBlank())
            val formatted = com.example.service.SadafSocialPublisher.formatPostText(
                cardText = draft.cardText,
                sourceLabel = draft.sourceLabel,
                extraCaption = draft.extraCaption,
                hashtags = draft.hashtags
            )
            assertTrue(formatted.contains("﷽"))
            assertTrue(formatted.contains("سَدْف"))
        }
        assertTrue(
            "Instagram must be included in SocialPublishPlatform",
            com.example.service.SocialPublishPlatform.entries.contains(com.example.service.SocialPublishPlatform.INSTAGRAM)
        )
    }

    @Test
    fun socialChannelsConfig_sanitizesUrlsAndBuildsFooter() {
        val cfg = com.example.service.SadafSocialChannelsConfig(
            telegramUrl = "https://t.me/sadaf_app",
            whatsappUrl = "https://whatsapp.com/channel/0029VaExample",
            facebookUrl = "ftp://unsupported.example.com", // rejected: unsupported scheme
            instagramUrl = "http://instagram.com/sadaf_app", // upgraded to https://
            youtubeUrl = "javascript:alert(1)", // rejected: unsafe scheme
            tiktokUrl = "https://tiktok.com/@sadaf_app",
            xUrl = "",
            customLabel = "موقع سدف",
            customUrl = "https://sadaf.example.org"
        )
        val active = cfg.activeChannels()
        assertEquals(5, active.size)
        assertTrue(active.any { it.type == com.example.service.OfficialSocialChannelType.TELEGRAM })
        assertTrue(active.any { it.type == com.example.service.OfficialSocialChannelType.WHATSAPP })
        assertTrue(active.any { it.type == com.example.service.OfficialSocialChannelType.INSTAGRAM && it.url == "https://instagram.com/sadaf_app" })
        assertTrue(active.any { it.type == com.example.service.OfficialSocialChannelType.TIKTOK })
        assertTrue(active.any { it.type == com.example.service.OfficialSocialChannelType.CUSTOM && it.labelArabic == "موقع سدف" })
        assertFalse(active.any { it.type == com.example.service.OfficialSocialChannelType.FACEBOOK })
        assertFalse(active.any { it.type == com.example.service.OfficialSocialChannelType.YOUTUBE })

        val footer = cfg.buildPostLinksFooter()
        assertTrue(footer.contains("https://t.me/sadaf_app"))
        assertTrue(footer.contains("https://instagram.com/sadaf_app"))
    }
}
