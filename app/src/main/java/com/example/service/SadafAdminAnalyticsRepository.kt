package com.example.service

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.Keep
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

@Keep
@IgnoreExtraProperties
data class AppTelemetryRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appVersion: String = "",
    val versionCode: Long = 1L,
    val androidSdk: Long = 26L,
    val deviceModel: String = "",
    val countryCode: String = "",
    val sessionsCount: Long = 1L,
    val lastActiveDateKey: String = "",
    @ServerTimestamp val firstSeenAt: Timestamp? = null,
    @ServerTimestamp val lastSeenAt: Timestamp? = null
)

data class ReleaseDownloadStat(
    val tagName: String,
    val releaseName: String,
    val apkFileName: String,
    val apkSizeMb: Double,
    val downloadCount: Int,
    val publishedDateLabel: String
)

data class GithubDownloadsSnapshot(
    val totalApkDownloads: Int = 0,
    val latestReleaseDownloads: Int = 0,
    val latestReleaseTag: String = "",
    val releasesCount: Int = 0,
    val releases: List<ReleaseDownloadStat> = emptyList(),
    val fetchedAtLabel: String = "",
    val errorMessage: String? = null,
    val isLoading: Boolean = false
)

data class AdminUsersAnalyticsSummary(
    val totalRegisteredUsers: Int = 0,
    val onlineNowCount: Int = 0,
    val dailyActiveUsers: Int = 0,
    val weeklyActiveUsers: Int = 0,
    val monthlyActiveUsers: Int = 0,
    val newUsersLast7Days: Int = 0,
    val totalSessionsCount: Long = 0L,
    val avgSessionsPerUser: Double = 0.0,
    val versionBreakdown: List<Pair<String, Int>> = emptyList(),
    val androidVersionBreakdown: List<Pair<String, Int>> = emptyList(),
    val last7DaysActivity: List<Pair<String, Int>> = emptyList(),
    val recentSessions: List<AppTelemetryRecord> = emptyList()
)

data class KhatmahCirclesStats(
    val totalCircles: Int = 0,
    val totalMembers: Int = 0,
    val totalCompletedJuz: Int = 0
)

/**
 * Real-time Admin Analytics & Telemetry Repository for «سَدْف».
 * Combines:
 *  1) Firestore `/app_telemetry/{userId}` privacy-safe session heartbeats (DAU, WAU, MAU, Online Now, App versions)
 *  2) GitHub Releases public API (`skandariraqi/app-fon`) real APK download counters across all releases
 *  3) Live community Khatmah Circles aggregate counters
 */
class SadafAdminAnalyticsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            SadafCloudRepository.resolveFirestoreDatabaseId(context.applicationContext)
        ),
        safeFirebaseAuthOrNull(context.applicationContext) ?: Firebase.auth
    )

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /**
     * Upserts a lightweight, privacy-safe active session heartbeat for the currently signed-in user.
     * Throttled to once per 10 minutes per UID in-process to preserve Firestore quota.
     */
    suspend fun recordSessionHeartbeat(countryHint: String = ""): Result<Unit> {
        return try {
            val user = auth.currentUser
            if (user == null || user.uid.isBlank()) {
                return Result.failure(IllegalStateException("Unauthenticated"))
            }
            val uid = user.uid
            val now = System.currentTimeMillis()
            synchronized(heartbeatLock) {
                if (lastHeartbeatUid == uid && (now - lastHeartbeatMillis) < HEARTBEAT_THROTTLE_MS) {
                    return Result.success(Unit)
                }
            }

            val docRef = db.collection("app_telemetry").document(uid)
            val appVersion = BuildConfig.VERSION_NAME.trim().ifBlank { "1.3.0" }.take(30)
            val versionCode = BuildConfig.VERSION_CODE.coerceIn(1, 1_000_000)
            val androidSdk = Build.VERSION.SDK_INT.coerceIn(21, 99)
            val deviceModel = buildFriendlyDeviceModel().take(80)
            val countryCode = countryHint.trim().ifBlank {
                Locale.getDefault().country.ifBlank { "AR" }
            }.take(60)
            val dateKey = formatUtcDateKey(now)

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updates = hashMapOf<String, Any>(
                    "appVersion" to appVersion,
                    "versionCode" to versionCode,
                    "androidSdk" to androidSdk,
                    "deviceModel" to deviceModel,
                    "countryCode" to countryCode,
                    "sessionsCount" to FieldValue.increment(1L),
                    "lastActiveDateKey" to dateKey,
                    "lastSeenAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            } else {
                val payload = hashMapOf<String, Any>(
                    "userId" to uid,
                    "appVersion" to appVersion,
                    "versionCode" to versionCode,
                    "androidSdk" to androidSdk,
                    "deviceModel" to deviceModel,
                    "countryCode" to countryCode,
                    "sessionsCount" to 1,
                    "lastActiveDateKey" to dateKey,
                    "firstSeenAt" to FieldValue.serverTimestamp(),
                    "lastSeenAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }

            synchronized(heartbeatLock) {
                lastHeartbeatUid = uid
                lastHeartbeatMillis = now
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "app_telemetry")
            Result.failure(e)
        }
    }

    /**
     * Realtime stream of all user telemetry records (strictly permitted for verified admins via firestore.rules).
     */
    fun observeAllTelemetryForAdmin(): Flow<List<AppTelemetryRecord>> = flow {
        emitAll(
            db.collection("app_telemetry")
                .snapshots()
                .map { qs ->
                    qs.documents.mapNotNull { doc ->
                        doc.toObject(
                            AppTelemetryRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.sortedByDescending { it.lastSeenAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "observeAllTelemetryForAdmin error: ${error.message}")
                    emit(emptyList())
                }
        )
    }

    /**
     * Realtime community Khatmah Circles stats for Admin overview.
     */
    fun observeKhatmahCirclesStatsForAdmin(): Flow<KhatmahCirclesStats> = flow {
        emitAll(
            db.collection("khatmah_circles")
                .snapshots()
                .map { qs ->
                    var membersSum = 0
                    var completedJuzSum = 0
                    qs.documents.forEach { doc ->
                        val members = doc.get("memberUids") as? List<*>
                        membersSum += members?.size ?: 0
                        completedJuzSum += (doc.get("completedCount") as? Number)?.toInt() ?: 0
                    }
                    KhatmahCirclesStats(
                        totalCircles = qs.size(),
                        totalMembers = membersSum,
                        totalCompletedJuz = completedJuzSum
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "observeKhatmahCirclesStatsForAdmin error: ${error.message}")
                    emit(KhatmahCirclesStats())
                }
        )
    }

    /**
     * Fetches real APK download counts across all releases from GitHub Releases public API.
     */
    suspend fun fetchGithubApkDownloads(): GithubDownloadsSnapshot {
        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(GITHUB_ALL_RELEASES_API)
                    .header("Accept", "application/vnd.github+json")
                    .header("Cache-Control", "no-cache")
                    .header("User-Agent", "Sadaf-Android-Admin/${BuildConfig.VERSION_NAME}")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val msg = if (response.code == 403) {
                            "تم الوصول مؤقتاً لحد طلبات GitHub API؛ أعد المحاولة بعد قليل."
                        } else {
                            "تعذر جلب إحصائيات التحميل من GitHub (رمز ${response.code})."
                        }
                        return@withContext GithubDownloadsSnapshot(errorMessage = msg)
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) {
                        return@withContext GithubDownloadsSnapshot(errorMessage = "استجابة فارغة من خادم الإصدارات.")
                    }
                    parseGithubReleasesDownloadsJson(body)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "fetchGithubApkDownloads failed: ${e.message}")
                GithubDownloadsSnapshot(
                    errorMessage = "تعذر الاتصال بخادم التحميلات. تحقق من الإنترنت ثم اضغط تحديث."
                )
            }
        }
    }

    companion object {
        private const val TAG = "SadafAdminAnalytics"
        private const val HEARTBEAT_THROTTLE_MS = 10L * 60L * 1000L // 10 minutes
        const val GITHUB_ALL_RELEASES_API = "https://api.github.com/repos/skandariraqi/app-fon/releases?per_page=30"

        private val heartbeatLock = Any()
        private var lastHeartbeatUid: String? = null
        private var lastHeartbeatMillis: Long = 0L

        internal fun buildFriendlyDeviceModel(): String {
            val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
            val model = Build.MODEL?.trim().orEmpty()
            return when {
                manufacturer.isBlank() && model.isBlank() -> "Android Device"
                model.startsWith(manufacturer, ignoreCase = true) -> model
                else -> "${manufacturer.replaceFirstChar { it.uppercase() }} $model".trim()
            }
        }

        internal fun formatUtcDateKey(millis: Long): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            return sdf.format(Date(millis))
        }

        /**
         * Parses GitHub Releases JSON array into exact per-release and total APK download statistics.
         */
        fun parseGithubReleasesDownloadsJson(
            rawJson: String,
            nowMillis: Long = System.currentTimeMillis()
        ): GithubDownloadsSnapshot {
            val arr = JSONArray(rawJson)
            val releaseStats = mutableListOf<ReleaseDownloadStat>()
            var totalDownloads = 0

            for (i in 0 until arr.length()) {
                val rel = arr.optJSONObject(i) ?: continue
                if (rel.optBoolean("draft", false)) continue
                val tag = rel.optString("tag_name").trim().ifBlank { "release-${i + 1}" }
                val name = rel.optString("name").trim().ifBlank { tag }
                val publishedIso = rel.optString("published_at").ifBlank { rel.optString("created_at") }
                val publishedMillis = SadafUpdateChecker.parseIso8601UtcMillis(publishedIso)
                val publishedLabel = if (publishedMillis != null) {
                    SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(publishedMillis))
                } else {
                    "غير محدد"
                }

                val assets = rel.optJSONArray("assets") ?: continue
                var releaseApkDownloads = 0
                var mainApkName = ""
                var mainApkSizeMb = 0.0

                for (j in 0 until assets.length()) {
                    val asset = assets.optJSONObject(j) ?: continue
                    val assetName = asset.optString("name").trim()
                    if (assetName.endsWith(".apk", ignoreCase = true)) {
                        val dlCount = asset.optInt("download_count", 0).coerceAtLeast(0)
                        releaseApkDownloads += dlCount
                        if (mainApkName.isBlank()) {
                            mainApkName = assetName
                            val sizeBytes = asset.optLong("size", 0L).coerceAtLeast(0L)
                            mainApkSizeMb = sizeBytes / (1024.0 * 1024.0)
                        }
                    }
                }

                if (mainApkName.isNotBlank()) {
                    totalDownloads += releaseApkDownloads
                    releaseStats += ReleaseDownloadStat(
                        tagName = tag,
                        releaseName = name,
                        apkFileName = mainApkName,
                        apkSizeMb = mainApkSizeMb,
                        downloadCount = releaseApkDownloads,
                        publishedDateLabel = publishedLabel
                    )
                }
            }

            val latest = releaseStats.firstOrNull()
            val fetchedAt = SimpleDateFormat("HH:mm", Locale.US).format(Date(nowMillis))
            return GithubDownloadsSnapshot(
                totalApkDownloads = totalDownloads,
                latestReleaseDownloads = latest?.downloadCount ?: 0,
                latestReleaseTag = latest?.tagName.orEmpty(),
                releasesCount = releaseStats.size,
                releases = releaseStats,
                fetchedAtLabel = fetchedAt,
                errorMessage = null,
                isLoading = false
            )
        }

        /**
         * Pure analytics aggregator computing real Online Now, DAU, WAU, MAU, 7-day trend,
         * app version distribution, and Android API distribution from Firestore telemetry records.
         */
        fun computeUsersAnalyticsSummary(
            records: List<AppTelemetryRecord>,
            nowMillis: Long = System.currentTimeMillis()
        ): AdminUsersAnalyticsSummary {
            if (records.isEmpty()) return AdminUsersAnalyticsSummary()

            val onlineCutoff = nowMillis - 15L * 60L * 1000L
            val dayCutoff = nowMillis - 24L * 60L * 60L * 1000L
            val weekCutoff = nowMillis - 7L * 24L * 60L * 60L * 1000L
            val monthCutoff = nowMillis - 30L * 24L * 60L * 60L * 1000L

            var onlineNow = 0
            var dau = 0
            var wau = 0
            var mau = 0
            var new7d = 0
            var totalSessions = 0L

            val versionCounts = mutableMapOf<String, Int>()
            val sdkCounts = mutableMapOf<Int, Int>()
            val dateKeyCounts = mutableMapOf<String, Int>()

            records.forEach { rec ->
                val lastMs = rec.lastSeenAt?.toDate()?.time ?: 0L
                val firstMs = rec.firstSeenAt?.toDate()?.time ?: lastMs

                if (lastMs >= onlineCutoff) onlineNow++
                if (lastMs >= dayCutoff) dau++
                if (lastMs >= weekCutoff) wau++
                if (lastMs >= monthCutoff) mau++
                if (firstMs >= weekCutoff) new7d++

                totalSessions += rec.sessionsCount.coerceAtLeast(1L)

                val ver = rec.appVersion.trim().ifBlank { "غير محدد" }
                versionCounts[ver] = (versionCounts[ver] ?: 0) + 1

                val sdk = rec.androidSdk.toInt()
                if (sdk >= 21) {
                    sdkCounts[sdk] = (sdkCounts[sdk] ?: 0) + 1
                }

                val key = rec.lastActiveDateKey.trim()
                if (key.isNotBlank()) {
                    dateKeyCounts[key] = (dateKeyCounts[key] ?: 0) + 1
                }
            }

            // Build chronological 7-day activity trend (oldest -> today)
            val shortLabelFormat = SimpleDateFormat("MM/dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val last7Days = (6 downTo 0).map { daysAgo ->
                val targetMs = nowMillis - daysAgo * 24L * 60L * 60L * 1000L
                val key = formatUtcDateKey(targetMs)
                val label = when (daysAgo) {
                    0 -> "اليوم"
                    1 -> "أمس"
                    else -> shortLabelFormat.format(Date(targetMs))
                }
                label to (dateKeyCounts[key] ?: 0)
            }

            val sortedVersions = versionCounts.entries
                .sortedByDescending { it.value }
                .map { it.key to it.value }

            val sortedSdks = sdkCounts.entries
                .sortedByDescending { it.value }
                .map { formatAndroidApiLabel(it.key) to it.value }

            val avgSessions = if (records.isNotEmpty()) {
                totalSessions.toDouble() / records.size.toDouble()
            } else 0.0

            val recent = records
                .sortedByDescending { it.lastSeenAt?.toDate()?.time ?: 0L }
                .take(20)

            return AdminUsersAnalyticsSummary(
                totalRegisteredUsers = records.size,
                onlineNowCount = onlineNow,
                dailyActiveUsers = dau,
                weeklyActiveUsers = wau,
                monthlyActiveUsers = mau,
                newUsersLast7Days = new7d,
                totalSessionsCount = totalSessions,
                avgSessionsPerUser = avgSessions,
                versionBreakdown = sortedVersions,
                androidVersionBreakdown = sortedSdks,
                last7DaysActivity = last7Days,
                recentSessions = recent
            )
        }

        fun formatAndroidApiLabel(sdkInt: Int): String = when (sdkInt) {
            36 -> "Android 16"
            35 -> "Android 15"
            34 -> "Android 14"
            33 -> "Android 13"
            32, 31 -> "Android 12"
            30 -> "Android 11"
            29 -> "Android 10"
            28 -> "Android 9"
            27, 26 -> "Android 8"
            else -> "API $sdkInt"
        }

        fun formatRelativeArabicTime(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
            if (timestampMillis <= 0L) return "غير معروف"
            val diffMin = ((nowMillis - timestampMillis).coerceAtLeast(0L)) / 60_000L
            return when {
                diffMin < 2L -> "الآن"
                diffMin < 15L -> "متصل • منذ $diffMin د"
                diffMin < 60L -> "منذ $diffMin دقيقة"
                diffMin < 24L * 60L -> "منذ ${diffMin / 60L} ساعة"
                diffMin < 7L * 24L * 60L -> "منذ ${diffMin / (24L * 60L)} يوم"
                else -> SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(timestampMillis))
            }
        }
    }
}
