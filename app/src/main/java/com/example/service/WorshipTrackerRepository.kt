package com.example.service

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class PrayerAdherenceStatus(val code: String, val arabicLabel: String, val points: Int) {
    NONE("NONE", "لم تُسجّل", 0),
    QADA("QADA", "قضاء", 1),
    ON_TIME("ON_TIME", "في وقتها", 2),
    CONGREGATION("CONGREGATION", "جماعة", 3);

    companion object {
        fun fromCode(code: String?): PrayerAdherenceStatus =
            entries.firstOrNull { it.code == code } ?: NONE
    }
}

enum class FastingHabitType(val code: String, val arabicLabel: String) {
    NONE("NONE", "لا يوجد صيام"),
    MON_THU("MON_THU", "الاثنين والخميس"),
    WHITE_DAYS("WHITE_DAYS", "الأيام البيض"),
    ARAFAT_ASHURA("ARAFAT_ASHURA", "صيام موسمي مبارك"),
    VOLUNTARY("VOLUNTARY", "صيام تطوع");

    companion object {
        fun fromCode(code: String?): FastingHabitType =
            entries.firstOrNull { it.code == code } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class DailyWorshipLog(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val fajr: String = PrayerAdherenceStatus.NONE.code,
    val dhuhr: String = PrayerAdherenceStatus.NONE.code,
    val asr: String = PrayerAdherenceStatus.NONE.code,
    val maghrib: String = PrayerAdherenceStatus.NONE.code,
    val isha: String = PrayerAdherenceStatus.NONE.code,
    val sunnahRawatibCount: Int = 0, // 0..12
    val duhaDone: Boolean = false,
    val witrDone: Boolean = false,
    val fastingType: String = FastingHabitType.NONE.code,
    val updatedAt: Timestamp? = null
) {
    fun prayerStatus(prayerKey: String): PrayerAdherenceStatus = when (prayerKey) {
        "fajr" -> PrayerAdherenceStatus.fromCode(fajr)
        "dhuhr" -> PrayerAdherenceStatus.fromCode(dhuhr)
        "asr" -> PrayerAdherenceStatus.fromCode(asr)
        "maghrib" -> PrayerAdherenceStatus.fromCode(maghrib)
        "isha" -> PrayerAdherenceStatus.fromCode(isha)
        else -> PrayerAdherenceStatus.NONE
    }

    fun fardCompletedCount(): Int = listOf(fajr, dhuhr, asr, maghrib, isha)
        .count { PrayerAdherenceStatus.fromCode(it) != PrayerAdherenceStatus.NONE }

    fun fardCongregationCount(): Int = listOf(fajr, dhuhr, asr, maghrib, isha)
        .count { PrayerAdherenceStatus.fromCode(it) == PrayerAdherenceStatus.CONGREGATION }

    fun dailyScorePercent(): Int {
        val fardPts = listOf(fajr, dhuhr, asr, maghrib, isha).sumOf { PrayerAdherenceStatus.fromCode(it).points } // max 15
        val rawatibPts = (sunnahRawatibCount.coerceIn(0, 12) / 3) // max 4
        val nawafilPts = (if (duhaDone) 2 else 0) + (if (witrDone) 2 else 0) // max 4
        val fastPts = if (FastingHabitType.fromCode(fastingType) != FastingHabitType.NONE) 2 else 0 // max 2
        val total = fardPts + rawatibPts + nawafilPts + fastPts // max 25
        return ((total * 100) / 25).coerceIn(0, 100)
    }
}

data class WorshipWeeklySummary(
    val totalFardLogged: Int,
    val totalCongregation: Int,
    val totalRawatibRakats: Int,
    val totalFastingDays: Int,
    val averageDailyScore: Int,
    val activeStreakDays: Int
)

/**
 * Local + Cloud Firestore Repository for Daily Worship & Voluntary Fasting Tracker.
 * Syncs per-user records to `/users/{userId}/worship_logs/{dateKey}` when signed in.
 */
class WorshipTrackerRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("sadaf_worship_tracker", Context.MODE_PRIVATE)
    private fun getFirestoreOrNull(): FirebaseFirestore? {
        if (safeFirebaseAuthOrNull(appContext) == null) return null
        return runCatching {
            FirebaseFirestore.getInstance(SadafCloudRepository.resolveFirestoreDatabaseId(appContext))
        }.getOrNull()
    }

    fun getLocalLog(dateKey: String): DailyWorshipLog {
        val raw = prefs.getString("log_$dateKey", null) ?: return DailyWorshipLog(dateKey = dateKey)
        return runCatching {
            val obj = JSONObject(raw)
            DailyWorshipLog(
                dateKey = obj.optString("dateKey", dateKey),
                fajr = obj.optString("fajr", PrayerAdherenceStatus.NONE.code),
                dhuhr = obj.optString("dhuhr", PrayerAdherenceStatus.NONE.code),
                asr = obj.optString("asr", PrayerAdherenceStatus.NONE.code),
                maghrib = obj.optString("maghrib", PrayerAdherenceStatus.NONE.code),
                isha = obj.optString("isha", PrayerAdherenceStatus.NONE.code),
                sunnahRawatibCount = obj.optInt("sunnahRawatibCount", 0).coerceIn(0, 12),
                duhaDone = obj.optBoolean("duhaDone", false),
                witrDone = obj.optBoolean("witrDone", false),
                fastingType = obj.optString("fastingType", FastingHabitType.NONE.code)
            )
        }.getOrDefault(DailyWorshipLog(dateKey = dateKey))
    }

    fun saveLocalLog(log: DailyWorshipLog) {
        val obj = JSONObject().apply {
            put("dateKey", log.dateKey)
            put("fajr", log.fajr)
            put("dhuhr", log.dhuhr)
            put("asr", log.asr)
            put("maghrib", log.maghrib)
            put("isha", log.isha)
            put("sunnahRawatibCount", log.sunnahRawatibCount.coerceIn(0, 12))
            put("duhaDone", log.duhaDone)
            put("witrDone", log.witrDone)
            put("fastingType", log.fastingType)
        }
        prefs.edit().putString("log_${log.dateKey}", obj.toString()).apply()
    }

    fun getLocalRecentLogs(days: Int = 7): List<DailyWorshipLog> {
        return recentDateKeys(days).map { getLocalLog(it) }
    }

    suspend fun syncLogToCloud(userId: String, log: DailyWorshipLog): Result<Unit> {
        if (userId.isBlank() || log.dateKey.isBlank()) {
            return Result.failure(IllegalArgumentException("Missing userId or dateKey"))
        }
        val db = getFirestoreOrNull() ?: return Result.failure(IllegalStateException("Cloud sync unavailable"))
        return try {
            val payload = hashMapOf<String, Any>(
                "dateKey" to log.dateKey,
                "fajr" to log.fajr,
                "dhuhr" to log.dhuhr,
                "asr" to log.asr,
                "maghrib" to log.maghrib,
                "isha" to log.isha,
                "sunnahRawatibCount" to log.sunnahRawatibCount.coerceIn(0, 12),
                "duhaDone" to log.duhaDone,
                "witrDone" to log.witrDone,
                "fastingType" to log.fastingType,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users")
                .document(userId)
                .collection("worship_logs")
                .document(log.dateKey)
                .set(payload, SetOptions.merge())
                .await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e("WorshipTrackerRepo", "Failed to sync worship log ${log.dateKey}", e)
            Result.failure(e)
        }
    }

    fun observeCloudLogs(userId: String): Flow<Map<String, DailyWorshipLog>> = callbackFlow {
        val db = getFirestoreOrNull()
        if (userId.isBlank() || db == null) {
            trySend(emptyMap())
            close()
            return@callbackFlow
        }
        val listener = db.collection("users")
            .document(userId)
            .collection("worship_logs")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w("WorshipTrackerRepo", "observeCloudLogs error: ${err.message}")
                    return@addSnapshotListener
                }
                val map = buildMap<String, DailyWorshipLog> {
                    snap?.documents?.forEach { doc ->
                        val item = doc.toObject(DailyWorshipLog::class.java)?.copy(
                            dateKey = doc.getString("dateKey") ?: doc.id
                        )
                        if (item != null && item.dateKey.isNotBlank()) {
                            put(item.dateKey, item)
                            saveLocalLog(item)
                        }
                    }
                }
                trySend(map)
            }
        awaitClose { listener.remove() }
    }

    companion object {
        fun todayDateKey(calendar: Calendar = Calendar.getInstance()): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.time)
        }

        fun recentDateKeys(days: Int = 7, reference: Calendar = Calendar.getInstance()): List<String> {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return (0 until days).map { offset ->
                val cal = reference.clone() as Calendar
                cal.add(Calendar.DAY_OF_YEAR, -offset)
                fmt.format(cal.time)
            }
        }

        fun formatArabicShortDate(dateKey: String): String {
            return runCatching {
                val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey) ?: Date()
                SimpleDateFormat("EEE d MMM", Locale("ar")).format(parsed)
            }.getOrDefault(dateKey)
        }

        fun computeWeeklySummary(orderedNewestFirst: List<DailyWorshipLog>): WorshipWeeklySummary {
            if (orderedNewestFirst.isEmpty()) {
                return WorshipWeeklySummary(0, 0, 0, 0, 0, 0)
            }
            val totalFard = orderedNewestFirst.sumOf { it.fardCompletedCount() }
            val totalCong = orderedNewestFirst.sumOf { it.fardCongregationCount() }
            val totalRawatib = orderedNewestFirst.sumOf { it.sunnahRawatibCount.coerceIn(0, 12) }
            val totalFast = orderedNewestFirst.count { FastingHabitType.fromCode(it.fastingType) != FastingHabitType.NONE }
            val avgScore = orderedNewestFirst.map { it.dailyScorePercent() }.average().toInt()
            var streak = 0
            for (log in orderedNewestFirst) {
                if (log.fardCompletedCount() >= 5) {
                    streak++
                } else {
                    break
                }
            }
            return WorshipWeeklySummary(
                totalFardLogged = totalFard,
                totalCongregation = totalCong,
                totalRawatibRakats = totalRawatib,
                totalFastingDays = totalFast,
                averageDailyScore = avgScore,
                activeStreakDays = streak
            )
        }
    }
}
