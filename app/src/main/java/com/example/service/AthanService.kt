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
    val audioUrl: String
)

object AthanData {
    val muadhins = listOf(
        Muadhin(
            id = "makkah",
            name = "الشيخ علي أحمد ملا",
            mosque = "المسجد الحرام بمكة المكرمة",
            description = "شيخ مؤذني الحرم المكي الشريف - الأذان الحجازي الشهير",
            audioUrl = "https://server14.mp3quran.net/adhan/makkah.mp3"
        ),
        Muadhin(
            id = "madinah",
            name = "الشيخ عصام بخاري",
            mosque = "المسجد النبوي الشريف بالمدينة المنورة",
            description = "أذان الحرم المدني بنبرة خاشعة هادئة",
            audioUrl = "https://server14.mp3quran.net/adhan/madinah.mp3"
        ),
        Muadhin(
            id = "alaqsa",
            name = "مؤذنو المسجد الأقصى",
            mosque = "المسجد الأقصى المبارك بالقدس الشريف",
            description = "أذان أولى القبلتين وثالث الحرمين الشريفين",
            audioUrl = "https://server14.mp3quran.net/adhan/alaqsa.mp3"
        ),
        Muadhin(
            id = "egypt",
            name = "أذان مصر التاريخي",
            mosque = "مسجد الإمام الحسين والجامع الأزهر",
            description = "أذان مصري خاشع بنغم تاريخي أصيل",
            audioUrl = "https://server14.mp3quran.net/adhan/egypt.mp3"
        ),
        Muadhin(
            id = "turkey",
            name = "أذان إسطنبول",
            mosque = "جامع السلطان أحمد وآيا صوفيا",
            description = "المقام التركي الحجازي الهادئ العذب",
            audioUrl = "https://server14.mp3quran.net/adhan/turkey.mp3"
        ),
        Muadhin(
            id = "takbeerat",
            name = "تكبيرات الحرمين الشريفين",
            mosque = "الحرم المكي والمدني",
            description = "تكبيرات العيد والأيام المباركة",
            audioUrl = "https://server14.mp3quran.net/adhan/takbeerat.mp3"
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
        stopAthan()

        try {
            _statusMessage.value = "جاري تشغيل ${muadhin.name}..."
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .build()
                )
                setDataSource(muadhin.audioUrl)
                setOnPreparedListener { mp ->
                    mp.start()
                    _isPlaying.value = true
                    _statusMessage.value = "يُرفع الآن: ${muadhin.name} (${muadhin.mosque})"
                }
                setOnCompletionListener {
                    _isPlaying.value = false
                    _statusMessage.value = "انتهى الأذان المبارك"
                }
                setOnErrorListener { _, what, extra ->
                    Log.e("AthanPlayer", "Error loading athan: what=$what, extra=$extra")
                    _isPlaying.value = false
                    _statusMessage.value = "تعذر تشغيل الصوت (يرجى التحقق من الاتصال)"
                    false
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            Log.e("AthanPlayer", "Exception in playAthan", e)
            _isPlaying.value = false
            _statusMessage.value = "حدث خطأ أثناء تحميل صوت الأذان"
        }
    }

    fun stopAthan() {
        try {
            mediaPlayer?.let {
                if (it.isPlaying) {
                    it.stop()
                }
                it.release()
            }
        } catch (e: Exception) {
            Log.e("AthanPlayer", "Exception in stopAthan", e)
        } finally {
            mediaPlayer = null
            _isPlaying.value = false
            _statusMessage.value = "تم إيقاف الأذان"
        }
    }
}
