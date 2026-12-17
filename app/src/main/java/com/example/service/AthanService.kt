package com.example.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.util.Log
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

data class Muadhin(
    val id: String,
    val name: String,
    val mosque: String,
    val description: String,
    val audioUrl: String,
    val fallbackUrls: List<String> = emptyList()
) {
    fun allUrls(): List<String> = listOf(audioUrl) + fallbackUrls
}

object AthanData {
    val muadhins = listOf(
        Muadhin(
            id = "makkah",
            name = "الشيخ علي أحمد ملا",
            mosque = "المسجد الحرام بمكة المكرمة",
            description = "شيخ مؤذني الحرم المكي الشريف - الأذان الحجازي الشهير",
            audioUrl = "https://www.islamcan.com/audio/adhan/azan1.mp3",
            fallbackUrls = listOf(
                "https://cdn.aladhan.com/audio/adhans/a1.mp3",
                "https://server14.mp3quran.net/adhan/makkah.mp3"
            )
        ),
        Muadhin(
            id = "madinah",
            name = "الشيخ عصام بخاري",
            mosque = "المسجد النبوي الشريف بالمدينة المنورة",
            description = "أذان الحرم المدني بنبرة خاشعة هادئة",
            audioUrl = "https://www.islamcan.com/audio/adhan/azan2.mp3",
            fallbackUrls = listOf(
                "https://cdn.aladhan.com/audio/adhans/a2.mp3",
                "https://server14.mp3quran.net/adhan/madinah.mp3"
            )
        ),
        Muadhin(
            id = "alaqsa",
            name = "مؤذنو المسجد الأقصى",
            mosque = "المسجد الأقصى المبارك بالقدس الشريف",
            description = "أذان أولى القبلتين وثالث الحرمين الشريفين",
            audioUrl = "https://www.islamcan.com/audio/adhan/azan3.mp3",
            fallbackUrls = listOf(
                "https://cdn.aladhan.com/audio/adhans/a4.mp3",
                "https://server14.mp3quran.net/adhan/alaqsa.mp3"
            )
        ),
        Muadhin(
            id = "egypt",
            name = "أذان مصر التاريخي",
            mosque = "مسجد الإمام الحسين والجامع الأزهر",
            description = "أذان مصري خاشع بنغم تاريخي أصيل",
            audioUrl = "https://www.islamcan.com/audio/adhan/azan6.mp3",
            fallbackUrls = listOf(
                "https://cdn.aladhan.com/audio/adhans/a7.mp3",
                "https://server14.mp3quran.net/adhan/egypt.mp3"
            )
        ),
        Muadhin(
            id = "turkey",
            name = "أذان إسطنبول",
            mosque = "جامع السلطان أحمد وآيا صوفيا",
            description = "المقام التركي الحجازي الهادئ العذب",
            audioUrl = "https://www.islamcan.com/audio/adhan/azan10.mp3",
            fallbackUrls = listOf(
                "https://cdn.aladhan.com/audio/adhans/a9.mp3",
                "https://server14.mp3quran.net/adhan/turkey.mp3"
            )
        ),
        Muadhin(
            id = "takbeerat",
            name = "تكبيرات الحرمين الشريفين",
            mosque = "الحرم المكي والمدني",
            description = "تكبيرات العيد والأيام المباركة",
            audioUrl = "https://www.islamcan.com/audio/adhan/azan15.mp3",
            fallbackUrls = listOf(
                "https://www.islamcan.com/audio/adhan/azan1.mp3",
                "https://server14.mp3quran.net/adhan/takbeerat.mp3"
            )
        )
    )

    fun getMuadhin(id: String): Muadhin {
        return muadhins.find { it.id == id } ?: muadhins.first()
    }

    val postAthanDua = "اللَّهُمَّ رَبَّ هَذِهِ الدَّعْوَةِ التَّامَّةِ، وَالصَّلَاةِ الْقَائِمَةِ، آتِ مُحَمَّداً الْوَسِيلَةَ وَالْفَضِيلَةَ، وَابْعَثْهُ مَقَاماً مَحْمُوداً الَّذِي وَعَدْتَهُ، [إِنَّكَ لَا تُخْلِفُ الْمِيعَادَ]."
}

/**
 * Reliable Athan Player Controller with:
 * - Local disk caching of downloaded Muadhin MP3s for 100% offline playback on subsequent prayers.
 * - Bundled offline spiritual chime fallback (R.raw.sadaf_athan_offline) when completely offline.
 * - Proper Android AudioFocus handling so incoming calls or other media interrupt cleanly.
 */
class AthanPlayerController private constructor() {
    private var mediaPlayer: MediaPlayer? = null
    private var appContext: Context? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var onPlaybackEndedCallback: (() -> Unit)? = null
    private val cacheScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                stopAthan()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                runCatching { mediaPlayer?.setVolume(0.25f, 0.25f) }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                runCatching { mediaPlayer?.setVolume(1.0f, 1.0f) }
            }
        }
    }

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentMuadhin = MutableStateFlow(AthanData.muadhins.first())
    val currentMuadhin: StateFlow<Muadhin> = _currentMuadhin.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _activePrayerName = MutableStateFlow("")
    val activePrayerName: StateFlow<String> = _activePrayerName.asStateFlow()

    private val _activePrayerTime = MutableStateFlow("")
    val activePrayerTime: StateFlow<String> = _activePrayerTime.asStateFlow()

    private val _activeCityName = MutableStateFlow("")
    val activeCityName: StateFlow<String> = _activeCityName.asStateFlow()

    companion object {
        @Volatile
        private var INSTANCE: AthanPlayerController? = null

        fun getInstance(): AthanPlayerController {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AthanPlayerController().also { INSTANCE = it }
            }
        }

        fun shouldSilenceForRingerMode(ringerMode: Int, respectSilentMode: Boolean): Boolean {
            if (!respectSilentMode) return false
            return ringerMode == AudioManager.RINGER_MODE_SILENT ||
                ringerMode == AudioManager.RINGER_MODE_VIBRATE
        }

        fun shouldSilenceAthanForRingerMode(context: Context, respectSilentMode: Boolean): Boolean {
            if (!respectSilentMode) return false
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
            return shouldSilenceForRingerMode(am.ringerMode, respectSilentMode)
        }
    }

    fun attachContext(context: Context) {
        appContext = context.applicationContext
    }

    fun hasCachedMuadhinOffline(context: Context, muadhinId: String): Boolean {
        val file = getCachedMuadhinFile(context, muadhinId)
        return file.exists() && file.length() > 16_000L
    }

    private fun getCachedMuadhinFile(context: Context, muadhinId: String): File {
        val dir = File(context.applicationContext.filesDir, "athan_cache").apply {
            if (!exists()) mkdirs()
        }
        val safeId = muadhinId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        return File(dir, "athan_$safeId.mp3")
    }

    private fun buildAthanAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .setUsage(AudioAttributes.USAGE_ALARM)
            .build()

    private fun requestAudioFocus(): Boolean {
        val ctx = appContext ?: return true
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return true
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(buildAthanAudioAttributes())
                    .setOnAudioFocusChangeListener(audioFocusListener)
                    .setAcceptsDelayedFocusGain(false)
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    audioFocusListener,
                    AudioManager.STREAM_ALARM,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        } catch (_: Exception) {
            true
        }
    }

    private fun abandonAudioFocus() {
        val ctx = appContext ?: return
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusListener)
            }
        }
    }

    fun playAthan(
        muadhin: Muadhin = _currentMuadhin.value,
        context: Context? = null,
        prayerName: String = "",
        prayerTime: String = "",
        cityName: String = "",
        onPlaybackEnded: (() -> Unit)? = null
    ) {
        if (context != null) attachContext(context)
        _currentMuadhin.value = muadhin
        _activePrayerName.value = prayerName
        _activePrayerTime.value = prayerTime
        _activeCityName.value = cityName
        onPlaybackEndedCallback = onPlaybackEnded

        // Avoid overlapping audio with Quran or Tajweed players
        QuranAudioController.getInstance().stop()
        TajweedAudioPlayer.getInstance().stop()
        releasePlayerOnly()
        requestAudioFocus()

        // 1. Prefer locally cached Muadhin MP3 for instant offline playback
        val ctx = appContext
        if (ctx != null) {
            val cachedFile = getCachedMuadhinFile(ctx, muadhin.id)
            if (cachedFile.exists() && cachedFile.length() > 16_000L) {
                if (playLocalFile(muadhin, cachedFile)) {
                    return
                }
            }
        }

        // 2. Stream remote Muadhin MP3 (and cache it for future offline prayers)
        playUrlAtIndex(muadhin, muadhin.allUrls(), 0)
    }

    private fun playLocalFile(muadhin: Muadhin, file: File): Boolean {
        return try {
            _statusMessage.value = "جاري تشغيل ${muadhin.name} (محلياً بدون إنترنت)..."
            releasePlayerOnly()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(buildAthanAudioAttributes())
                setDataSource(file.absolutePath)
                setOnPreparedListener { mp ->
                    mp.start()
                    _isPlaying.value = true
                    _statusMessage.value = "يُرفع الآن: ${muadhin.name} (محلياً ✓)"
                }
                setOnCompletionListener {
                    finishPlayback("انتهى الأذان المبارك")
                }
                setOnErrorListener { _, _, _ ->
                    // Cached file might be corrupted — delete & stream online
                    runCatching { file.delete() }
                    playUrlAtIndex(muadhin, muadhin.allUrls(), 0)
                    true
                }
                prepareAsync()
            }
            true
        } catch (e: Exception) {
            Log.w("AthanPlayer", "Local cached athan failed, falling back to stream", e)
            runCatching { file.delete() }
            false
        }
    }

    private fun playUrlAtIndex(muadhin: Muadhin, urls: List<String>, index: Int) {
        if (index >= urls.size) {
            playBundledOfflineFallback(muadhin)
            return
        }

        val url = urls[index]
        try {
            _statusMessage.value = "جاري تشغيل ${muadhin.name}..."
            releasePlayerOnly()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(buildAthanAudioAttributes())
                setDataSource(url)
                setOnPreparedListener { mp ->
                    mp.start()
                    _isPlaying.value = true
                    _statusMessage.value = "يُرفع الآن: ${muadhin.name} (${muadhin.mosque})"
                    // Cache working MP3 locally in background so next prayer works offline
                    cacheWorkingMuadhinInBackground(muadhin.id, url)
                }
                setOnCompletionListener {
                    finishPlayback("انتهى الأذان المبارك")
                }
                setOnErrorListener { _, what, extra ->
                    Log.e("AthanPlayer", "Error loading athan ($url): what=$what, extra=$extra")
                    releasePlayerOnly()
                    if (index + 1 < urls.size) {
                        playUrlAtIndex(muadhin, urls, index + 1)
                    } else {
                        playBundledOfflineFallback(muadhin)
                    }
                    true
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            Log.e("AthanPlayer", "Exception in playAthan ($url)", e)
            releasePlayerOnly()
            if (index + 1 < urls.size) {
                playUrlAtIndex(muadhin, urls, index + 1)
            } else {
                playBundledOfflineFallback(muadhin)
            }
        }
    }

    private fun playBundledOfflineFallback(muadhin: Muadhin) {
        val ctx = appContext
        if (ctx == null) {
            finishPlayback("تعذر تشغيل صوت الأذان (يرجى التحقق من اتصال الإنترنت)")
            return
        }
        try {
            releasePlayerOnly()
            val afd = ctx.resources.openRawResourceFd(R.raw.sadaf_athan_offline)
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(buildAthanAudioAttributes())
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setOnPreparedListener { mp ->
                    mp.start()
                    _isPlaying.value = true
                    _statusMessage.value = "تنبيه الأذان المحلي (وضع عدم الاتصال — ${muadhin.name})"
                }
                setOnCompletionListener {
                    finishPlayback("انتهى تنبيه الصلاة المحلي")
                }
                setOnErrorListener { _, _, _ ->
                    finishPlayback("تعذر تشغيل صوت الأذان")
                    true
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            Log.e("AthanPlayer", "Bundled offline fallback failed", e)
            finishPlayback("تعذر تشغيل صوت الأذان (يرجى التحقق من اتصال الإنترنت)")
        }
    }

    private fun cacheWorkingMuadhinInBackground(muadhinId: String, url: String) {
        val ctx = appContext ?: return
        val destFile = getCachedMuadhinFile(ctx, muadhinId)
        if (destFile.exists() && destFile.length() > 16_000L) return
        cacheScope.launch {
            runCatching {
                val req = Request.Builder().url(url).build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val bytes = resp.body?.bytes() ?: return@use
                    if (bytes.size in 16_000..6_000_000) {
                        val tmp = File(destFile.parentFile, "${destFile.name}.tmp")
                        tmp.writeBytes(bytes)
                        tmp.renameTo(destFile)
                    }
                }
            }
        }
    }

    private fun finishPlayback(message: String) {
        releasePlayerOnly()
        abandonAudioFocus()
        _isPlaying.value = false
        _activePrayerName.value = ""
        _activePrayerTime.value = ""
        _activeCityName.value = ""
        _statusMessage.value = message
        val cb = onPlaybackEndedCallback
        onPlaybackEndedCallback = null
        cb?.invoke()
    }

    private fun releasePlayerOnly() {
        try {
            mediaPlayer?.let {
                try {
                    if (it.isPlaying) it.stop()
                } catch (_: IllegalStateException) {}
                it.release()
            }
        } catch (e: Exception) {
            Log.e("AthanPlayer", "Exception releasing MediaPlayer", e)
        } finally {
            mediaPlayer = null
        }
    }

    fun stopAthan() {
        releasePlayerOnly()
        abandonAudioFocus()
        _isPlaying.value = false
        _activePrayerName.value = ""
        _activePrayerTime.value = ""
        _activeCityName.value = ""
        _statusMessage.value = "تم إيقاف الأذان"
        val cb = onPlaybackEndedCallback
        onPlaybackEndedCallback = null
        cb?.invoke()
    }
}
