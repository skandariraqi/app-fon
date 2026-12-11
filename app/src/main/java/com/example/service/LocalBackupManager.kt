package com.example.service

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LocalBackupRestoreResult(
    val success: Boolean,
    val message: String,
    val restoredPages: Int = 0,
    val restoredSurahs: Int = 0,
    val restoredMistakes: Int = 0,
    val restoredNotes: Int = 0
)

/**
 * 100% offline, zero-permission JSON Backup & Restore engine for «سَدْف».
 * Works via Android Storage Access Framework (CreateDocument / OpenDocument).
 */
object LocalBackupManager {

    private const val BACKUP_FORMAT_ID = "sadaf_local_backup"
    private const val BACKUP_SCHEMA_VERSION = 2

    fun suggestedFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "sadaf_backup_$stamp.json"
    }

    fun buildBackupJson(userPrefs: UserPreferencesRepository): String {
        val s = userPrefs.settings.value
        val memo = userPrefs.memorizeMap.value

        val root = JSONObject()
        root.put("format", BACKUP_FORMAT_ID)
        root.put("schemaVersion", BACKUP_SCHEMA_VERSION)
        root.put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date()))

        // Khatmah & Mushaf
        root.put("khatmahDays", s.khatmahDays)
        root.put("khatmahPagesRead", s.khatmahPagesRead)
        root.put("mushafReadPages", JSONArray(s.mushafReadPages.sorted()))
        root.put(
            "mushafBookmarks",
            JSONArray(s.mushafBookmarks.map { UserPreferencesRepository.serializeMushafBookmark(it) })
        )

        // Memorization & Maher Hifz
        val memoObj = JSONObject()
        memo.forEach { (surahId, status) ->
            if (status != MemorizeStatus.NOT_STARTED) {
                memoObj.put(surahId.toString(), status.name)
            }
        }
        root.put("memorizeMap", memoObj)
        root.put(
            "hifzReviewRecords",
            JSONArray(s.hifzReviewRecords.values.map { UserPreferencesRepository.serializeHifzReview(it) })
        )
        val mistakesObj = JSONObject()
        s.hifzMistakeMarks.forEach { (k, v) -> mistakesObj.put(k, v) }
        root.put("hifzMistakeMarks", mistakesObj)
        root.put("hifzDailyNewPagesTarget", s.hifzDailyNewPagesTarget)
        root.put("hifzNearReviewPages", s.hifzNearReviewPages)
        root.put("hifzFarReviewPages", s.hifzFarReviewPages)

        // Tadabbur Notes, Library, Learning Paths, Tasbih & Quiz
        root.put(
            "localTadabburNotes",
            JSONArray(s.localTadabburNotes.map { UserPreferencesRepository.serializeLocalTadabbur(it) })
        )
        root.put("savedLibraryIds", JSONArray(s.savedLibraryIds.sorted()))
        root.put("completedLearningLessons", JSONArray(s.completedLearningLessons.sorted()))
        root.put("tasbihLifetimeCount", s.tasbihLifetimeCount)
        root.put("quizTotalXp", s.quizTotalXp)
        root.put("quizHighScore", s.quizHighScore)
        root.put("quizBestStreak", s.quizBestStreak)
        root.put("quizGamesPlayed", s.quizGamesPlayed)

        // Personal Duas, Qada Tracker, Hijri Calendar & Maher Recitation Stats (v2)
        root.put(
            "personalDuas",
            JSONArray(s.personalDuas.map { UserPreferencesRepository.serializePersonalDua(it) })
        )
        root.put("qadaFastingTotal", s.qadaFastingTotal)
        root.put("qadaFastingCompleted", s.qadaFastingCompleted)
        root.put("qadaFajr", s.qadaFajr)
        root.put("qadaDhuhr", s.qadaDhuhr)
        root.put("qadaAsr", s.qadaAsr)
        root.put("qadaMaghrib", s.qadaMaghrib)
        root.put("qadaIsha", s.qadaIsha)
        root.put("hijriDayOffset", s.hijriDayOffset)
        root.put("fastingSunnahReminder", s.fastingSunnahReminder)
        root.put("maherSessionsCompleted", s.maherSessionsCompleted)
        root.put("maherBestAccuracy", s.maherBestAccuracy)
        root.put("tajweedReviewLessonIds", JSONArray(s.tajweedReviewLessonIds.sorted()))

        return root.toString(2)
    }

    fun restoreFromBackupJson(
        jsonText: String,
        userPrefs: UserPreferencesRepository
    ): LocalBackupRestoreResult {
        return try {
            val root = JSONObject(jsonText)
            if (root.optString("format") != BACKUP_FORMAT_ID) {
                return LocalBackupRestoreResult(
                    success = false,
                    message = "الملف المختار ليس نسخة احتياطية صالحة لتطبيق سَدْف"
                )
            }

            val readPages = mutableSetOf<Int>()
            root.optJSONArray("mushafReadPages")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val p = arr.optInt(i, -1)
                    if (p in 1..604) readPages.add(p)
                }
            }

            val bookmarks = jsonArrayToStringSet(root.optJSONArray("mushafBookmarks"))
            val hifzReviews = jsonArrayToStringSet(root.optJSONArray("hifzReviewRecords"))
            val notes = jsonArrayToStringSet(root.optJSONArray("localTadabburNotes"))
            val savedLib = jsonArrayToStringSet(root.optJSONArray("savedLibraryIds"))
            val lessons = jsonArrayToStringSet(root.optJSONArray("completedLearningLessons"))

            val memoStatuses = mutableMapOf<Int, MemorizeStatus>()
            root.optJSONObject("memorizeMap")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val surahId = key.toIntOrNull() ?: continue
                    val statusName = obj.optString(key, "")
                    val parsed = MemorizeStatus.entries.find { it.name == statusName } ?: continue
                    memoStatuses[surahId] = parsed
                }
            }

            val mistakeMarks = mutableMapOf<String, String>()
            root.optJSONObject("hifzMistakeMarks")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val v = obj.optString(key, "")
                    if (v == "amber" || v == "red") {
                        mistakeMarks[key] = v
                    }
                }
            }

            val personalDuas = jsonArrayToStringSet(root.optJSONArray("personalDuas"))
            val tajweedReviewIds = jsonArrayToStringSet(root.optJSONArray("tajweedReviewLessonIds"))
            val restoredHijriOffset = if (root.has("hijriDayOffset")) root.optInt("hijriDayOffset", 0) else null
            val restoredFastingReminder = if (root.has("fastingSunnahReminder")) root.optBoolean("fastingSunnahReminder", true) else null

            userPrefs.restoreFullLocalBackup(
                khatmahDays = root.optInt("khatmahDays", 30),
                khatmahPagesRead = root.optInt("khatmahPagesRead", readPages.size),
                readPages = readPages,
                serializedBookmarks = bookmarks,
                memorizationStatuses = memoStatuses,
                serializedHifzReviews = hifzReviews,
                mistakeMarks = mistakeMarks,
                hifzNewPages = root.optInt("hifzDailyNewPagesTarget", 1),
                hifzNearPages = root.optInt("hifzNearReviewPages", 5),
                hifzFarPages = root.optInt("hifzFarReviewPages", 10),
                serializedTadabburNotes = notes,
                savedLibraryIds = savedLib,
                completedLearningLessons = lessons,
                tasbihLifetimeCount = root.optInt("tasbihLifetimeCount", 0),
                quizXp = root.optInt("quizTotalXp", 0),
                quizHighScore = root.optInt("quizHighScore", 0),
                quizBestStreak = root.optInt("quizBestStreak", 0),
                quizGamesPlayed = root.optInt("quizGamesPlayed", 0),
                serializedPersonalDuas = personalDuas,
                qadaFastingTotal = root.optInt("qadaFastingTotal", 0),
                qadaFastingCompleted = root.optInt("qadaFastingCompleted", 0),
                qadaFajr = root.optInt("qadaFajr", 0),
                qadaDhuhr = root.optInt("qadaDhuhr", 0),
                qadaAsr = root.optInt("qadaAsr", 0),
                qadaMaghrib = root.optInt("qadaMaghrib", 0),
                qadaIsha = root.optInt("qadaIsha", 0),
                hijriDayOffset = restoredHijriOffset,
                fastingSunnahReminder = restoredFastingReminder,
                maherSessionsCompleted = root.optInt("maherSessionsCompleted", 0),
                maherBestAccuracy = root.optInt("maherBestAccuracy", 0),
                tajweedReviewLessonIds = tajweedReviewIds
            )

            val duaPart = if (personalDuas.isNotEmpty()) "، ${personalDuas.size} دعاء خاص" else ""
            LocalBackupRestoreResult(
                success = true,
                message = "تمت الاستعادة بنجاح: ${readPages.size} صفحة، ${memoStatuses.size} سورة، ${mistakeMarks.size} علامة حفظ، ${notes.size} خاطرة$duaPart.",
                restoredPages = readPages.size,
                restoredSurahs = memoStatuses.size,
                restoredMistakes = mistakeMarks.size,
                restoredNotes = notes.size
            )
        } catch (_: Exception) {
            LocalBackupRestoreResult(
                success = false,
                message = "تعذر قراءة ملف النسخة الاحتياطية؛ تأكد من أنه ملف JSON سليم"
            )
        }
    }

    fun writeToUri(context: Context, uri: Uri, content: String): Boolean {
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } != null
        }.getOrDefault(false)
    }

    fun readFromUri(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            }
        }.getOrNull()
    }

    private fun jsonArrayToStringSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val set = mutableSetOf<String>()
        for (i in 0 until arr.length()) {
            val v = arr.optString(i, "")
            if (v.isNotBlank()) set.add(v)
        }
        return set
    }
}
