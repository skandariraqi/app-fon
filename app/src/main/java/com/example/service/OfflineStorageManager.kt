package com.example.service

import android.content.Context
import com.example.data.QuranData
import com.example.data.Reciter
import com.example.data.Surah
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

data class OfflineStorageStats(
    val downloadedPageNumbers: Set<Int> = emptySet(),
    val downloadedAudioKeys: Set<String> = emptySet(), // "${reciterId}_${surahId}"
    val mushafBytes: Long = 0L,
    val audioBytes: Long = 0L
) {
    val totalBytes: Long get() = mushafBytes + audioBytes
}

data class OfflineDownloadProgress(
    val isDownloading: Boolean = false,
    val taskLabel: String = "",
    val completedItems: Int = 0,
    val totalItems: Int = 0,
    val errorMessage: String? = null
)

/**
 * Manages app-private offline storage (zero permissions required) for:
 * 1. King Fahd Medina Mushaf pages (1..604) downloadable by Juz or range.
 * 2. Quran Reciter Surah MP3 audio files downloadable per Surah & Reciter.
 */
object OfflineStorageManager {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val _stats = MutableStateFlow(OfflineStorageStats())
    val stats: StateFlow<OfflineStorageStats> = _stats.asStateFlow()

    private val _progress = MutableStateFlow(OfflineDownloadProgress())
    val progress: StateFlow<OfflineDownloadProgress> = _progress.asStateFlow()

    @Volatile
    private var cancelRequested = false

    private fun rootDir(context: Context): File {
        return File(context.applicationContext.filesDir, "sadaf_offline").apply { mkdirs() }
    }

    private fun mushafDir(context: Context): File {
        return File(rootDir(context), "mushaf_pages").apply { mkdirs() }
    }

    private fun audioRootDir(context: Context): File {
        return File(rootDir(context), "audio").apply { mkdirs() }
    }

    private fun audioFilePath(context: Context, reciterId: String, surahId: Int): File {
        val safeReciter = reciterId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val reciterDir = File(audioRootDir(context), safeReciter).apply { mkdirs() }
        val padded = String.format(Locale.US, "%03d", surahId)
        return File(reciterDir, "surah_$padded.mp3")
    }

    private fun pageFilePath(context: Context, pageNumber: Int): File {
        val padded = String.format(Locale.US, "%03d", pageNumber.coerceIn(1, 604))
        return File(mushafDir(context), "page_$padded.png")
    }

    fun audioKey(reciterId: String, surahId: Int): String = "${reciterId}_$surahId"

    fun getLocalMushafPageFile(context: Context, pageNumber: Int): File? {
        val f = pageFilePath(context, pageNumber)
        return if (f.exists() && f.length() > 1024L) f else null
    }

    fun getLocalSurahAudioFile(context: Context, reciterId: String, surahId: Int): File? {
        val f = audioFilePath(context, reciterId, surahId)
        return if (f.exists() && f.length() > 8192L) f else null
    }

    suspend fun refreshStats(context: Context): OfflineStorageStats = withContext(Dispatchers.IO) {
        val pages = mutableSetOf<Int>()
        var mushafBytes = 0L
        mushafDir(context).listFiles()?.forEach { file ->
            if (file.isFile && file.length() > 1024L && file.name.startsWith("page_") && file.name.endsWith(".png")) {
                val num = file.name.removePrefix("page_").removeSuffix(".png").toIntOrNull()
                if (num != null && num in 1..604) {
                    pages.add(num)
                    mushafBytes += file.length()
                }
            }
        }

        val audioKeys = mutableSetOf<String>()
        var audioBytes = 0L
        audioRootDir(context).listFiles()?.forEach { reciterDir ->
            if (reciterDir.isDirectory) {
                reciterDir.listFiles()?.forEach { file ->
                    if (file.isFile && file.length() > 8192L && file.name.startsWith("surah_") && file.name.endsWith(".mp3")) {
                        val surahId = file.name.removePrefix("surah_").removeSuffix(".mp3").toIntOrNull()
                        if (surahId != null && surahId in 1..114) {
                            audioKeys.add(audioKey(reciterDir.name, surahId))
                            audioBytes += file.length()
                        }
                    }
                }
            }
        }

        val computed = OfflineStorageStats(
            downloadedPageNumbers = pages,
            downloadedAudioKeys = audioKeys,
            mushafBytes = mushafBytes,
            audioBytes = audioBytes
        )
        _stats.value = computed
        computed
    }

    fun cancelOngoingDownload() {
        cancelRequested = true
    }

    fun dismissError() {
        val cur = _progress.value
        if (!cur.isDownloading && cur.errorMessage != null) {
            _progress.value = OfflineDownloadProgress()
        }
    }

    suspend fun downloadMushafPageRange(
        context: Context,
        label: String,
        startPage: Int,
        endPage: Int
    ): Boolean {
        val from = startPage.coerceIn(1, 604)
        val to = endPage.coerceIn(from, 604)
        return downloadMushafPages(context, label, (from..to).toList())
    }

    suspend fun downloadMushafPages(
        context: Context,
        label: String,
        pageNumbers: List<Int>
    ): Boolean = withContext(Dispatchers.IO) {
        val pages = pageNumbers.map { it.coerceIn(1, 604) }.distinct().sorted()
        if (pages.isEmpty()) return@withContext false
        cancelRequested = false
        _progress.value = OfflineDownloadProgress(
            isDownloading = true,
            taskLabel = label,
            completedItems = 0,
            totalItems = pages.size,
            errorMessage = null
        )

        var successCount = 0
        try {
            pages.forEachIndexed { idx, pageNum ->
                if (cancelRequested) {
                    _progress.value = OfflineDownloadProgress(
                        isDownloading = false,
                        errorMessage = "تم إيقاف التحميل (تم حفظ $successCount من ${pages.size} صفحة)"
                    )
                    refreshStats(context)
                    return@withContext false
                }
                val target = pageFilePath(context, pageNum)
                if (target.exists() && target.length() > 1024L) {
                    successCount++
                } else {
                    val mirrors = QuranData.getMushafPageImageUrls(pageNum)
                    val ok = mirrors.any { url -> downloadUrlToFile(url, target) }
                    if (ok) successCount++
                }
                _progress.value = _progress.value.copy(completedItems = idx + 1)
                if ((idx + 1) % 5 == 0) {
                    refreshStats(context)
                }
            }
            refreshStats(context)
            _progress.value = OfflineDownloadProgress(
                isDownloading = false,
                errorMessage = if (successCount == 0) "تعذر تحميل الصفحات، تحقق من الاتصال بالإنترنت" else null
            )
            successCount > 0
        } catch (e: CancellationException) {
            _progress.value = OfflineDownloadProgress(isDownloading = false)
            throw e
        } catch (_: Exception) {
            refreshStats(context)
            _progress.value = OfflineDownloadProgress(
                isDownloading = false,
                errorMessage = "حدث خطأ أثناء تحميل صفحات المصحف"
            )
            false
        }
    }

    suspend fun deleteMushafPageRange(context: Context, startPage: Int, endPage: Int) {
        val from = startPage.coerceIn(1, 604)
        val to = endPage.coerceIn(from, 604)
        deleteMushafPages(context, (from..to).toList())
    }

    suspend fun deleteMushafPages(context: Context, pageNumbers: List<Int>) = withContext(Dispatchers.IO) {
        pageNumbers.map { it.coerceIn(1, 604) }.distinct().forEach { p ->
            val f = pageFilePath(context, p)
            if (f.exists()) f.delete()
        }
        refreshStats(context)
    }

    suspend fun downloadSurahAudio(
        context: Context,
        reciter: Reciter,
        surah: Surah
    ): Boolean = downloadSurahsAudio(
        context = context,
        reciter = reciter,
        surahs = listOf(surah),
        labelPrefix = "تحميل سورة ${surah.nameArabic} • ${reciter.name}"
    )

    suspend fun downloadSurahsAudio(
        context: Context,
        reciter: Reciter,
        surahs: List<Surah>,
        labelPrefix: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val uniqueSurahs = surahs.distinctBy { it.id }.sortedBy { it.id }
        if (uniqueSurahs.isEmpty()) return@withContext false

        cancelRequested = false
        val total = uniqueSurahs.size
        _progress.value = OfflineDownloadProgress(
            isDownloading = true,
            taskLabel = labelPrefix ?: "تحميل $total سورة • ${reciter.name}",
            completedItems = 0,
            totalItems = total,
            errorMessage = null
        )

        var successCount = 0
        var failedCount = 0
        try {
            uniqueSurahs.forEachIndexed { idx, surah ->
                if (cancelRequested) {
                    refreshStats(context)
                    _progress.value = OfflineDownloadProgress(
                        isDownloading = false,
                        errorMessage = "تم إيقاف التحميل (تم حفظ $successCount من $total سورة)"
                    )
                    return@withContext false
                }
                val target = audioFilePath(context, reciter.id, surah.id)
                _progress.value = _progress.value.copy(
                    taskLabel = if (total == 1) {
                        labelPrefix ?: "تحميل سورة ${surah.nameArabic} • ${reciter.name}"
                    } else {
                        "جارٍ تحميل سورة ${surah.nameArabic} (${idx + 1}/$total) • ${reciter.name}"
                    }
                )
                val ok = if (target.exists() && target.length() > 8192L) {
                    true
                } else {
                    downloadUrlToFile(reciter.getSurahAudioUrl(surah.id), target)
                }
                if (ok) {
                    successCount++
                } else {
                    failedCount++
                    if (target.exists() && target.length() <= 8192L) target.delete()
                }
                _progress.value = _progress.value.copy(completedItems = idx + 1)
                refreshStats(context)
            }

            _progress.value = OfflineDownloadProgress(
                isDownloading = false,
                completedItems = successCount,
                totalItems = total,
                errorMessage = when {
                    successCount == 0 -> "تعذر تحميل التلاوات الصوتية، تأكد من الاتصال بالإنترنت"
                    failedCount > 0 -> "تم حفظ $successCount سورة وتعذر تحميل $failedCount سورة"
                    else -> null
                }
            )
            successCount > 0
        } catch (e: CancellationException) {
            _progress.value = OfflineDownloadProgress(isDownloading = false)
            throw e
        } catch (_: Exception) {
            refreshStats(context)
            _progress.value = OfflineDownloadProgress(
                isDownloading = false,
                errorMessage = "فشل تحميل التلاوات، تأكد من الاتصال بالإنترنت"
            )
            false
        }
    }

    suspend fun deleteSurahAudio(context: Context, reciterId: String, surahId: Int) =
        deleteSurahsAudio(context, reciterId, listOf(surahId))

    suspend fun deleteSurahsAudio(context: Context, reciterId: String, surahIds: List<Int>) = withContext(Dispatchers.IO) {
        surahIds.distinct().forEach { surahId ->
            val f = audioFilePath(context, reciterId, surahId)
            if (f.exists()) f.delete()
        }
        refreshStats(context)
    }

    suspend fun clearAllOfflineData(context: Context) = withContext(Dispatchers.IO) {
        rootDir(context).deleteRecursively()
        refreshStats(context)
    }

    private fun downloadUrlToFile(url: String, destination: File): Boolean {
        val tempFile = File(destination.parentFile, "${destination.name}.tmp")
        return try {
            val req = Request.Builder().url(url).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return false
                val body = resp.body ?: return false
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            if (cancelRequested) {
                                tempFile.delete()
                                return false
                            }
                            output.write(buffer, 0, bytesRead)
                        }
                        output.flush()
                    }
                }
            }
            if (tempFile.length() > 1024L) {
                if (destination.exists()) destination.delete()
                tempFile.renameTo(destination)
            } else {
                tempFile.delete()
                false
            }
        } catch (_: Exception) {
            if (tempFile.exists()) tempFile.delete()
            false
        }
    }

    fun formatBytesArabic(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes ب"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.0f ك.ب", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f م.ب", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f ج.ب", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }
}
