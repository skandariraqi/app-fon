package com.example.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class SadafUpdateInfo(
    val latestVersionLabel: String,
    val currentVersionName: String,
    val downloadUrl: String,
    val releasePageUrl: String,
    val releaseNotes: String,
    val publishedDateFormatted: String,
    val isMandatoryFromAdmin: Boolean = false
)

sealed class SadafUpdateState {
    data object Idle : SadafUpdateState()
    data object Checking : SadafUpdateState()
    data class UpToDate(val currentVersion: String, val checkedAtLabel: String) : SadafUpdateState()
    data class UpdateAvailable(val info: SadafUpdateInfo) : SadafUpdateState()
    data class Error(val message: String) : SadafUpdateState()
}

/**
 * Play-Policy-compliant In-App Update Checker for «سَدْف».
 * Checks in priority order (rate-limit-free first):
 *  1) Live Admin Remote Config (`minRecommendedVersion` in Firestore)
 *  2) Direct `version.json` manifest from GitHub Release asset & GitHub Pages (no 60 req/hr API cap)
 *  3) Official GitHub Releases API fallback
 * Opens the verified HTTPS download URL via standard Android ACTION_VIEW intent (no DCL / no restricted permissions).
 */
object SadafUpdateChecker {

    private const val TAG = "SadafUpdateChecker"
    const val RELEASE_VERSION_MANIFEST_URL = "https://github.com/skandariraqi/app-fon/releases/latest/download/version.json"
    const val LEGACY_RELEASE_MANIFEST_URL = "https://github.com/skandariraqi/app-fon/releases/download/latest-debug/version.json"
    const val PAGES_VERSION_MANIFEST_URL = "https://skandariraqi.github.io/app-fon/version.json"
    const val GITHUB_LATEST_RELEASE_API = "https://api.github.com/repos/skandariraqi/app-fon/releases/latest"
    const val GITHUB_LATEST_TAG_API = "https://api.github.com/repos/skandariraqi/app-fon/releases/tags/latest-debug"
    const val DEFAULT_APK_DOWNLOAD_URL = "https://github.com/skandariraqi/app-fon/releases/latest"
    const val OFFICIAL_WEBSITE_URL = "https://skandariraqi.github.io/app-fon/"
    private const val BUILD_TIME_GRACE_MILLIS = 15L * 60L * 1000L // 15 minutes grace buffer

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val _updateState = MutableStateFlow<SadafUpdateState>(SadafUpdateState.Idle)
    val updateState: StateFlow<SadafUpdateState> = _updateState.asStateFlow()

    private val _bannerDismissed = MutableStateFlow(false)
    val bannerDismissed: StateFlow<Boolean> = _bannerDismissed.asStateFlow()

    fun dismissBanner() {
        _bannerDismissed.value = true
    }

    fun resetBannerDismissal() {
        _bannerDismissed.value = false
    }

    /**
     * Immediately evaluates Admin Remote Config (`app_config/global`) when it updates live.
     */
    fun evaluateAdminConfigUpdate(config: SadafAppConfig) {
        val currentVersion = BuildConfig.VERSION_NAME
        val minVersion = config.minRecommendedVersion.trim()
        if (minVersion.isNotBlank() && compareSemVer(minVersion, currentVersion) > 0) {
            val safeDownload = SadafAdminRepository.sanitizeHttpsUrl(config.announcementLinkUrl)
                ?: DEFAULT_APK_DOWNLOAD_URL
            val notes = buildString {
                if (config.announcementTitle.isNotBlank()) appendLine(config.announcementTitle.trim())
                if (config.announcementBody.isNotBlank()) append(config.announcementBody.trim())
            }.ifBlank { "يتوفر إصدار جديد ومحدّث من تطبيق سَدْف يتضمن تحسينات وميزات جديدة." }

            _updateState.value = SadafUpdateState.UpdateAvailable(
                SadafUpdateInfo(
                    latestVersionLabel = "الإصدار $minVersion",
                    currentVersionName = currentVersion,
                    downloadUrl = safeDownload,
                    releasePageUrl = OFFICIAL_WEBSITE_URL,
                    releaseNotes = notes,
                    publishedDateFormatted = "تحديث رسمي متاح الآن",
                    isMandatoryFromAdmin = true
                )
            )
            _bannerDismissed.value = false
        }
    }

    /**
     * Checks lightweight `version.json` manifests first (rate-limit-free), then falls back
     * to GitHub Releases API and Admin Remote Config.
     */
    suspend fun checkForUpdates(
        context: Context,
        userInitiated: Boolean = false
    ): SadafUpdateState {
        if (userInitiated) {
            _updateState.value = SadafUpdateState.Checking
        }

        val currentVersion = BuildConfig.VERSION_NAME
        val currentCode = BuildConfig.VERSION_CODE
        val appConfig = SadafRemoteConfigStore.appConfig.value
        val adminRequiresUpdate = appConfig.minRecommendedVersion.isNotBlank() &&
            compareSemVer(appConfig.minRecommendedVersion, currentVersion) > 0

        // 1. Try fast, rate-limit-free version.json manifest first
        val manifestJson = try {
            withContext(Dispatchers.IO) {
                fetchPlainJson(RELEASE_VERSION_MANIFEST_URL)
                    ?: fetchPlainJson(PAGES_VERSION_MANIFEST_URL)
                    ?: fetchPlainJson(LEGACY_RELEASE_MANIFEST_URL)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Manifest check failed: ${e.message}")
            null
        }

        if (manifestJson != null) {
            val remoteVersion = manifestJson.optString("versionName").trim()
            val remoteCode = manifestJson.optInt("versionCode", 0)
            val remoteApkUrl = SadafAdminRepository.sanitizeHttpsUrl(manifestJson.optString("downloadUrl"))
                ?: SadafAdminRepository.sanitizeHttpsUrl(appConfig.announcementLinkUrl)
                ?: DEFAULT_APK_DOWNLOAD_URL
            val releasePageUrl = SadafAdminRepository.sanitizeHttpsUrl(manifestJson.optString("releasePageUrl"))
                ?: OFFICIAL_WEBSITE_URL
            val rawNotes = manifestJson.optString("releaseNotes").trim()
            val updatedAtIso = manifestJson.optString("updatedAtIso").trim()
            val remoteMillis = parseIso8601UtcMillis(updatedAtIso)
            val formattedDate = remoteMillis?.let { formatArabicDate(it) } ?: "إصدار حديث"

            val isNewerByCode = remoteCode > currentCode
            val isNewerBySemVer = remoteVersion.isNotBlank() && compareSemVer(remoteVersion, currentVersion) > 0
            val isNewerByTimestamp = remoteMillis != null &&
                BuildConfig.BUILD_TIME_MILLIS > 0L &&
                remoteMillis > (BuildConfig.BUILD_TIME_MILLIS + BUILD_TIME_GRACE_MILLIS)

            if (adminRequiresUpdate || isNewerByCode || isNewerBySemVer || isNewerByTimestamp) {
                val label = when {
                    adminRequiresUpdate -> "الإصدار ${appConfig.minRecommendedVersion.trim()}"
                    remoteVersion.isNotBlank() -> "الإصدار $remoteVersion"
                    else -> "نسخة أحدث ($formattedDate)"
                }
                val cleanNotes = rawNotes
                    .replace(Regex("[#*`]+"), "")
                    .trim()
                    .take(280)
                    .ifBlank { "يتوفر تحديث جديد لتطبيق سَدْف يتضمن أحدث التحسينات والإصلاحات." }

                val result = SadafUpdateState.UpdateAvailable(
                    SadafUpdateInfo(
                        latestVersionLabel = label,
                        currentVersionName = currentVersion,
                        downloadUrl = remoteApkUrl,
                        releasePageUrl = releasePageUrl,
                        releaseNotes = cleanNotes,
                        publishedDateFormatted = formattedDate,
                        isMandatoryFromAdmin = adminRequiresUpdate
                    )
                )
                _updateState.value = result
                if (userInitiated) _bannerDismissed.value = false
                return result
            } else {
                val nowLabel = SimpleDateFormat("HH:mm", Locale.US).format(Date())
                val result = SadafUpdateState.UpToDate(
                    currentVersion = currentVersion,
                    checkedAtLabel = nowLabel
                )
                _updateState.value = result
                return result
            }
        }

        // 2. Fallback to GitHub Releases API (latest official release first, legacy tag second)
        val githubRelease = try {
            withContext(Dispatchers.IO) {
                fetchGithubReleaseJson(GITHUB_LATEST_RELEASE_API)
                    ?: fetchGithubReleaseJson(GITHUB_LATEST_TAG_API)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "GitHub release check failed: ${e.message}")
            null
        }

        if (githubRelease != null) {
            val remoteApkUrl = extractApkDownloadUrl(githubRelease)
                ?: SadafAdminRepository.sanitizeHttpsUrl(appConfig.announcementLinkUrl)
                ?: DEFAULT_APK_DOWNLOAD_URL
            val releasePageUrl = SadafAdminRepository.sanitizeHttpsUrl(githubRelease.optString("html_url"))
                ?: OFFICIAL_WEBSITE_URL
            val releaseName = githubRelease.optString("name").trim()
            val tagName = githubRelease.optString("tag_name").trim()
            val rawNotes = githubRelease.optString("body").trim()
            val remoteTimestampIso = extractLatestTimestampIso(githubRelease)
            val remoteMillis = remoteTimestampIso?.let { parseIso8601UtcMillis(it) }
            val formattedDate = remoteMillis?.let { formatArabicDate(it) } ?: "إصدار حديث"

            val extractedVersion = extractSemVerFromText(tagName) ?: extractSemVerFromText(releaseName)
            val isNewerByVersion = extractedVersion != null && compareSemVer(extractedVersion, currentVersion) > 0
            val isNewerByTimestamp = remoteMillis != null &&
                BuildConfig.BUILD_TIME_MILLIS > 0L &&
                remoteMillis > (BuildConfig.BUILD_TIME_MILLIS + BUILD_TIME_GRACE_MILLIS)

            if (adminRequiresUpdate || isNewerByVersion || isNewerByTimestamp) {
                val versionLabel = when {
                    adminRequiresUpdate -> "الإصدار ${appConfig.minRecommendedVersion.trim()}"
                    isNewerByVersion -> "الإصدار $extractedVersion"
                    else -> "نسخة أحدث ($formattedDate)"
                }
                val cleanNotes = rawNotes
                    .replace(Regex("[#*`]+"), "")
                    .trim()
                    .take(260)
                    .ifBlank {
                        "يتوفر تحديث جديد لتطبيق سَدْف يتضمن أحدث التحسينات وإصلاحات المزامنة والأداء."
                    }

                val info = SadafUpdateInfo(
                    latestVersionLabel = versionLabel,
                    currentVersionName = currentVersion,
                    downloadUrl = remoteApkUrl,
                    releasePageUrl = releasePageUrl,
                    releaseNotes = cleanNotes,
                    publishedDateFormatted = formattedDate,
                    isMandatoryFromAdmin = adminRequiresUpdate
                )
                val result = SadafUpdateState.UpdateAvailable(info)
                _updateState.value = result
                if (userInitiated) {
                    _bannerDismissed.value = false
                }
                return result
            } else {
                val nowLabel = SimpleDateFormat("HH:mm", Locale.US).format(Date())
                val result = SadafUpdateState.UpToDate(
                    currentVersion = currentVersion,
                    checkedAtLabel = nowLabel
                )
                _updateState.value = result
                return result
            }
        }

        // 3. Fallback to Admin Remote Config if it flagged a newer version
        if (adminRequiresUpdate) {
            evaluateAdminConfigUpdate(appConfig)
            return _updateState.value
        }

        return if (userInitiated) {
            val err = SadafUpdateState.Error(
                "تعذر الاتصال بخادم التحديثات حالياً. تحقق من الإنترنت أو افتح صفحة التحميل الرسمية مباشرة."
            )
            _updateState.value = err
            err
        } else {
            _updateState.value
        }
    }

    fun openUpdateDownload(context: Context, rawUrl: String = DEFAULT_APK_DOWNLOAD_URL) {
        val safeUrl = SadafAdminRepository.sanitizeHttpsUrl(rawUrl) ?: DEFAULT_APK_DOWNLOAD_URL
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Toast.makeText(
                context,
                "جارٍ فتح رابط تحميل أحدث نسخة من تطبيق سَدْف...",
                Toast.LENGTH_SHORT
            ).show()
        } catch (_: Exception) {
            Toast.makeText(
                context,
                "تعذر فتح رابط التحديث؛ تأكد من وجود متصفح على الجهاز.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun fetchPlainJson(url: String): JSONObject? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", "Sadaf-Android-App/${BuildConfig.VERSION_NAME}")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string() ?: return null
            return JSONObject(body)
        }
    }

    private fun fetchGithubReleaseJson(url: String): JSONObject? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Sadaf-Android-App/${BuildConfig.VERSION_NAME}")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string() ?: return null
            return JSONObject(body)
        }
    }

    private fun extractApkDownloadUrl(json: JSONObject): String? {
        val assets = json.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name")
            if (name.endsWith(".apk", ignoreCase = true)) {
                val url = SadafAdminRepository.sanitizeHttpsUrl(asset.optString("browser_download_url"))
                if (url != null) return url
            }
        }
        return null
    }

    private fun extractLatestTimestampIso(json: JSONObject): String? {
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    val updated = asset.optString("updated_at").trim()
                    if (updated.isNotBlank()) return updated
                }
            }
        }
        val published = json.optString("published_at").trim()
        if (published.isNotBlank()) return published
        val created = json.optString("created_at").trim()
        return created.ifBlank { null }
    }

    internal fun extractSemVerFromText(text: String): String? {
        val match = Regex("""\bv?(\d+\.\d+(?:\.\d+)?)\b""").find(text)
        return match?.groupValues?.getOrNull(1)
    }

    /**
     * Compares two semantic version strings (e.g. "1.2.0" vs "1.1.0").
     * Returns > 0 if remote > current, 0 if equal, < 0 if remote < current.
     */
    internal fun compareSemVer(remote: String, current: String): Int {
        fun parseParts(raw: String): List<Int> {
            val cleaned = raw.trim().removePrefix("v").removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
            return cleaned.split('.').mapNotNull { it.trim().toIntOrNull() }
        }
        val rParts = parseParts(remote)
        val cParts = parseParts(current)
        if (rParts.isEmpty() || cParts.isEmpty()) return 0
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r != c) return r.compareTo(c)
        }
        return 0
    }

    internal fun parseIso8601UtcMillis(iso: String): Long? {
        val cleaned = iso.trim()
        if (cleaned.isBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }

    private fun formatArabicDate(millis: Long): String {
        return try {
            SimpleDateFormat("d MMMM yyyy", Locale.forLanguageTag("ar")).format(Date(millis))
        } catch (_: Exception) {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
        }
    }
}
