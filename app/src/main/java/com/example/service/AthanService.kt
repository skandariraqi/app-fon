package com.example.service

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

class AthanPlayerController private constructor() {
    private var mediaPlayer: MediaPlayer? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentMuadhin = MutableStateFlow(AthanData.muadhins.first())
    val currentMuadhin: StateFlow<Muadhin> = _currentMuadhin.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    companion object {
        @Volatile
        private var INSTANCE: AthanPlayerController? = null

        fun getInstance(): AthanPlayerController {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AthanPlayerController().also { INSTANCE = it }
            }
        }
    }

    fun playAthan(muadhin: Muadhin = _currentMuadhin.value) {
        _currentMuadhin.value = muadhin
        // Avoid overlapping audio with Quran or Tajweed players
        QuranAudioController.getInstance().stop()
        TajweedAudioPlayer.getInstance().stop()
        releasePlayerOnly()

        playUrlAtIndex(muadhin, muadhin.allUrls(), 0)
    }

    private fun playUrlAtIndex(muadhin: Muadhin, urls: List<String>, index: Int) {
        if (index >= urls.size) {
            _isPlaying.value = false
            _statusMessage.value = "تعذر تشغيل صوت الأذان (يرجى التحقق من اتصال الإنترنت)"
            return
        }

        val url = urls[index]
        try {
            _statusMessage.value = "جاري تشغيل ${muadhin.name}..."
            releasePlayerOnly()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(url)
                setOnPreparedListener { mp ->
                    mp.start()
                    _isPlaying.value = true
                    _statusMessage.value = "يُرفع الآن: ${muadhin.name} (${muadhin.mosque})"
                }
                setOnCompletionListener {
                    releasePlayerOnly()
                    _isPlaying.value = false
                    _statusMessage.value = "انتهى الأذان المبارك"
                }
                setOnErrorListener { _, what, extra ->
                    Log.e("AthanPlayer", "Error loading athan ($url): what=$what, extra=$extra")
                    releasePlayerOnly()
                    if (index + 1 < urls.size) {
                        playUrlAtIndex(muadhin, urls, index + 1)
                    } else {
                        _isPlaying.value = false
                        _statusMessage.value = "تعذر تشغيل الصوت (يرجى التحقق من الاتصال)"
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
                _isPlaying.value = false
                _statusMessage.value = "حدث خطأ أثناء تحميل صوت الأذان"
            }
        }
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
        _isPlaying.value = false
        _statusMessage.value = "تم إيقاف الأذان"
    }
}
