package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

data class Surah(
    val id: Int,
    val nameArabic: String,
    val nameEnglish: String,
    val revelationType: String, // "مكية" or "مدنية"
    val ayahCount: Int,
    val juz: Int,
    val page: Int
)

data class Ayah(
    val number: Int,
    val text: String,
    val tafseer: String
)

data class Reciter(
    val id: String,
    val name: String,
    val description: String,
    val baseUrl: String,
    val everyAyahFolder: String? = null
) {
    val supportsAyahSync: Boolean
        get() = !everyAyahFolder.isNullOrBlank()

    fun getSurahAudioUrl(surahId: Int): String {
        val formattedId = String.format(java.util.Locale.US, "%03d", surahId)
        return "$baseUrl$formattedId.mp3"
    }

    fun getAyahAudioUrl(surahId: Int, ayahNumber: Int): String? {
        val folder = everyAyahFolder?.takeIf { it.isNotBlank() } ?: return null
        val s3 = String.format(java.util.Locale.US, "%03d", surahId.coerceIn(1, 114))
        val a3 = String.format(java.util.Locale.US, "%03d", ayahNumber.coerceAtLeast(1))
        return "https://everyayah.com/data/$folder/$s3$a3.mp3"
    }
}

object QuranData {
    val reciters = listOf(
        Reciter("basit", "عبد الباسط عبد الصمد", "المصحف المرتل والمجود - أسطورة التلاوة", "https://server7.mp3quran.net/basit/", "Abdul_Basit_Murattal_192kbps"),
        Reciter("afs", "مشاري راشد العفاسي", "رواية حفص عن عاصم - صوت عذب ونقي", "https://server8.mp3quran.net/afs/", "Alafasy_128kbps"),
        Reciter("husr", "محمود خليل الحصري", "شيخ عموم المقارئ المصرية - إتقان تام للأحكام", "https://server13.mp3quran.net/husr/", "Husary_128kbps"),
        Reciter("minsh", "محمد صديق المنشاوي", "المصحف المرتل - صوت الخشوع والسكينة", "https://server10.mp3quran.net/minsh/", "Minshawy_Murattal_128kbps"),
        Reciter("maher", "ماهر المعيقلي", "إمام المسجد الحرام - تلاوة خاشعة ونقية", "https://server12.mp3quran.net/maher/", "MaherAlMuaiqly128kbps"),
        Reciter("sds", "عبد الرحمن السديس", "إمام وخطيب المسجد الحرام بمكة المكرمة", "https://server11.mp3quran.net/sds/", "Abdurrahmaan_As-Sudais_192kbps"),
        Reciter("shur", "سعود الشريم", "إمام الحرم المكي الشريف وقراءة حدر عذبة", "https://server7.mp3quran.net/shur/", "Saood_ash-Shuraym_128kbps"),
        Reciter("yasser", "ياسر الدوسري", "إمام الحرم المكي الشريف - صوت شجي ونداوة", "https://server11.mp3quran.net/yasser/", "Yasser_Ad-Dussary_128kbps"),
        Reciter("qtm", "ناصر القطامي", "تلاوة هادئة وخشوع يأسر القلوب", "https://server6.mp3quran.net/qtm/", "Nasser_Alqatami_128kbps"),
        Reciter("s_gmd", "سعد الغامدي", "تلاوة هادئة وجميلة ومؤثرة جداً", "https://server7.mp3quran.net/s_gmd/", "Ghamadi_40kbps"),
        Reciter("ajm", "أحمد بن علي العجمي", "تلاوة شجية مؤثرة ومحبوبة في العالم الإسلامي", "https://server10.mp3quran.net/ajm/", "Ahmed_ibn_Ali_al-Ajamy_128kbps_ketaballah.net"),
        Reciter("jbr", "علي جابر", "إمام الحرم المكي الراحل - تلاوة تهز القلوب", "https://server11.mp3quran.net/jbr/", "Ali_Jaber_64kbps"),
        Reciter("ayyub", "محمد أيوب", "إمام المسجد النبوي الشريف بالمدينة المنورة", "https://server8.mp3quran.net/ayyub/", "Muhammad_Ayyoub_128kbps"),
        Reciter("hthfi", "علي الحذيفي", "إمام وخطيب المسجد النبوي الشريف", "https://server9.mp3quran.net/hthfi/", "Hudhaify_128kbps"),
        Reciter("jhn", "عبد الله عواد الجهني", "إمام المسجد الحرام - قراءة سلسة ومتقنة", "https://server13.mp3quran.net/jhn/", "Abdullaah_3awwaad_Al-Juhaynee_128kbps"),
        Reciter("bsfr", "عبد الله بصفر", "أداء متقن ورزين لأحكام التلاوة", "https://server6.mp3quran.net/bsfr/", "Abdullah_Basfar_192kbps"),
        Reciter("jbrl", "محمد جبريل", "تلاوة تراويح مصرية مشهورة", "https://server8.mp3quran.net/jbrl/", "Muhammad_Jibreel_128kbps"),
        Reciter("shatri", "شيخ أبو بكر الشاطري", "تلاوة متقنة شجية ومحبوبة", "https://server11.mp3quran.net/shatri/", "Abu_Bakr_Ash-Shaatree_128kbps"),
        Reciter("banna", "محمود علي البنا", "تلاوة ندية محكمة من الرعيل الذهبي", "https://server8.mp3quran.net/banna/", "mahmoud_ali_al_banna_32kbps"),
        Reciter("hani", "هاني الرفاعي", "قراءة باكية مؤثرة تلامس الوجدان", "https://server8.mp3quran.net/hani/", "Hani_Rifai_192kbps"),
        Reciter("qasm", "عبد المحسن القاسم", "إمام وخطيب المسجد النبوي الشريف", "https://server8.mp3quran.net/qasm/", "Muhsin_Al_Qasim_192kbps"),
        Reciter("akhdr", "إبراهيم الأخضر", "شيخ قراء المسجد النبوي الشريف", "https://server6.mp3quran.net/akhdr/", "Ibrahim_Akhdar_32kbps"),
        Reciter("matrood", "عبد الله المطرود", "صوت كلاسيكي محبوب في الخليج والعالم", "https://server8.mp3quran.net/matrood/", "Abdullah_Matroud_128kbps"),
        Reciter("naena", "أحمد نعينع", "قارئ المقرئ الطبيب - تلاوة رفيعة المستوى", "https://server11.mp3quran.net/naena/", "Ahmed_Neana_128kbps"),
        Reciter("mhsne", "محمد المحيسني", "تلاوة مكة المكرمة الباكية المؤثرة", "https://server11.mp3quran.net/mhsne/"),
        Reciter("mustafa", "مصطفى إسماعيل", "عملاق التلاوة والمقامات القرآنية", "https://server8.mp3quran.net/mustafa/"),
        Reciter("refat", "محمد رفعت", "قيثارة السماء والصوت الملائكي الخالد", "https://server14.mp3quran.net/refat/"),
        Reciter("tblawi", "محمد محمود الطبلاوي", "صوت متميز ونبرة شجية أصيلة", "https://server12.mp3quran.net/tblawi/", "Mohammad_al_Tablaway_128kbps"),
        Reciter("galwash", "راغب مصطفى غلوش", "صوت عريض وقراءة خاشعة محبوبة", "https://server16.mp3quran.net/galwash/"),
        Reciter("shahat", "الشحات محمد أنور", "نغم قرآني فريد وأداء باهر", "https://server11.mp3quran.net/shahat/"),
        Reciter("m_shahat", "محمود الشحات أنور", "تلاوات قرآنية متميزة بصوت ندي", "https://server11.mp3quran.net/m_shahat/"),
        Reciter("shashaa", "عبد الفتاح الشعشاعي", "أحد أئمة التلاوة الكبار وأعلام التجويد", "https://server14.mp3quran.net/shashaa/"),
        Reciter("shaaesha", "أبو العينين شعيشع", "صوت معبر ونفحات تلاوة خاشعة", "https://server14.mp3quran.net/shaaesha/"),
        Reciter("bahtimi", "كامل يوسف البهتيمي", "صوت رخيم وأداء متقن مؤثر", "https://server14.mp3quran.net/bahtimi/"),
        Reciter("fashni", "طه الفشني", "سلطان التلاوة والابتهالات الدينية", "https://server14.mp3quran.net/fashni/"),
        Reciter("hamdoon", "صديق أحمد حمدون", "تلاوة سودانية هادئة برواية الدوري", "https://server14.mp3quran.net/hamdoon/"),
        Reciter("balilah", "بندر بليلة", "إمام وخطيب المسجد الحرام بمكة المكرمة", "https://server6.mp3quran.net/balilah/"),
        Reciter("frs_a", "فارس عباد", "تلاوة يمنية خاشعة محبوبة", "https://server8.mp3quran.net/frs_a/", "Fares_Abbad_64kbps"),
        Reciter("jleel", "خالد الجليل", "تلاوة بكاء وخشوع وتأثر بآيات القرآن", "https://server10.mp3quran.net/jleel/"),
        Reciter("abkr", "إدريس أبكر", "قراءة ندية خاشعة ومؤثرة", "https://server6.mp3quran.net/abkr/"),
        Reciter("lhdan", "محمد اللحيدان", "قراءة خاشعة بنبرات مؤثرة", "https://server8.mp3quran.net/lhdan/"),
        Reciter("khatr", "صلاح بو خاطر", "صوت هادئ رخيم يشبه قراءة الحرم", "https://server8.mp3quran.net/khatr/", "Salaah_AbdulRahman_Bukhatir_128kbps"),
        Reciter("nabil", "نبيل الرفاعي", "تلاوة حجازية عذبة وجميلة", "https://server6.mp3quran.net/nabil/"),
        Reciter("saigh", "توفيق الصايغ", "تلاوة مميزة ونبرة صوتية فريدة", "https://server12.mp3quran.net/saigh/"),
        Reciter("klb", "عادل الكلباني", "إمام الحرم المكي السابق - صوت جهوري", "https://server12.mp3quran.net/klb/"),
        Reciter("bdeir", "صلاح البدير", "إمام وخطيب المسجد النبوي الشريف", "https://server6.mp3quran.net/bdeir/", "Salah_Al_Budair_128kbps"),
        Reciter("khayat", "عبد الله خياط", "إمام الحرم المكي الراحل وأحد أعلام التلاوة", "https://server12.mp3quran.net/khayat/"),
        Reciter("zaki", "زكي داغستاني", "صوت مكي حجازي أصيل لا ينسى", "https://server14.mp3quran.net/zaki/"),
        Reciter("arkani", "عبد الولي الأركاني", "تلاوة سريعة خاشعة ومميزة", "https://server6.mp3quran.net/arkani/"),
        Reciter("tnjy", "خليفة الطنيجي", "تلاوة إماراتية هادئة ومتقنة", "https://server12.mp3quran.net/tnjy/", "khalefa_al_tunaiji_64kbps"),
        Reciter("maroof", "عبد الفتاح معروف", "تلاوة عراقية خاشعة بالمقامات الأصيلة", "https://server14.mp3quran.net/maroof/"),
        Reciter("khalil", "الحافظ خليل إسماعيل", "شيخ قراء العراق وأسطورة المقام العراقي", "https://server14.mp3quran.net/khalil/"),
        Reciter("khateeb", "عبد القادر الخطيب", "إمام جامع الإمام أبي حنيفة النعمان ببغداد", "https://server14.mp3quran.net/khateeb/"),
        Reciter("dlaimi", "وليد الدليمي", "تلاوة عراقية هادئة وشجية", "https://server14.mp3quran.net/dlaimi/"),
        Reciter("amer", "عامر الكاظمي", "تلاوة عراقية شجية ونبرة مؤثرة", "https://server14.mp3quran.net/amer/"),
        Reciter("qaisi", "علاء الدين القيسي", "أحد أعلام التلاوة العراقية التاريخية", "https://server14.mp3quran.net/qaisi/"),
        Reciter("kurdi", "رعد محمد الكردي", "صوت كردي عراقي عذب ومؤثر جداً", "https://server14.mp3quran.net/kurdi/"),
        Reciter("tammar", "ميثم التمار", "تلاوة عراقية مميزة بالأداء الحزين الخاشع", "https://server14.mp3quran.net/tammar/"),
        Reciter("soufi", "عبد الرشيد صوفي", "تلاوات بالقراءات العشر المتواترة", "https://server10.mp3quran.net/soufi/"),
        Reciter("qaz", "عمر القزابري", "إمام مسجد الحسن الثاني بالدار البيضاء - ورش", "https://server10.mp3quran.net/qaz/"),
        Reciter("kouchi", "العيون الكوشي", "رواية ورش عن نافع - نبرة مغربية أصيلة", "https://server11.mp3quran.net/kouchi/"),
        Reciter("hazza", "هزاع البلوشي", "تلاوة عمانية هادئة وعذبة تريح الأعصاب", "https://server14.mp3quran.net/hazza/"),
        Reciter("islam", "إسلام صبحي", "صوت هادئ خاشع يحظى بانتشار واسع", "https://server14.mp3quran.net/islam/"),
        Reciter("yemeni", "وديع اليمني", "صوت يماني رخيم وخشوع قلبي مميز", "https://server14.mp3quran.net/yemeni/"),
        Reciter("salmi", "منصور السالمي", "تلاوة دعوية شجية تحرك القلوب", "https://server14.mp3quran.net/salmi/"),
        Reciter("faisal", "نايف الفيصل", "تلاوة سعودية ناعمة وهادئة", "https://server14.mp3quran.net/faisal/"),
        Reciter("turki", "بدر التركي", "إمام جامع الصالح بالرياض - قراءة مميزة", "https://server14.mp3quran.net/turki/"),
        Reciter("nefees", "أحمد النفيس", "صوت كويتي ندي وتلاوة عذبة", "https://server14.mp3quran.net/nefees/"),
        Reciter("zahrani", "عبد العزيز الزهراني", "تلاوة شبابية خاشعة ومحبوبة", "https://server14.mp3quran.net/zahrani/"),
        Reciter("qahtani", "خالد القحطاني", "قراءة هادئة تبعث في النفس السكينة", "https://server10.mp3quran.net/qahtani/"),
        Reciter("hawa", "يحيى حوى", "تلاوة شامية ندية ورقيقة", "https://server14.mp3quran.net/hawa/"),
        Reciter("tariq", "طارق محمد", "تلاوة هادئة وجميلة", "https://server14.mp3quran.net/tariq/"),
        Reciter("azzawi", "مصطفى رعد العزاوي", "تلاوة عراقية بالمقام العراقي الأصيل", "https://server14.mp3quran.net/azzawi/"),
        Reciter("hassan", "نعمة الحسان", "صوت عراقي شجي بنبرة حزينة خاشعة", "https://server14.mp3quran.net/hassan/"),
        Reciter("yassin", "سهل ياسين", "تلاوة متقنة برواية حفص عن عاصم", "https://server14.mp3quran.net/yassin/", "Sahl_Yassin_128kbps"),
        Reciter("m_refai", "محمود الرفاعي", "تلاوة كويتية متقنة للأحكام", "https://server14.mp3quran.net/m_refai/"),
        Reciter("kamel", "عبد الله كامل", "تلاوة مصرية كفيفة خاشعة وباكية", "https://server16.mp3quran.net/kamel/"),
        Reciter("barrak", "محمد البراك", "صوت شجي وقراءة تراويح مميزة", "https://server13.mp3quran.net/barrak/"),
        Reciter("kanakri", "عبد الهادي كناكري", "تلاوة متقنة ذات طابع شامي هادئ", "https://server10.mp3quran.net/kanakri/"),
        Reciter("hawashi", "أحمد الحواشي", "إمام جامع خميس مشيط - تلاوة قيام طويلة", "https://server11.mp3quran.net/hawashi/")
    )

    // All 114 Surahs
    val surahs: List<Surah> = listOf(
        Surah(1, "الفاتحة", "Al-Fatihah", "مكية", 7, 1, 1),
        Surah(2, "البقرة", "Al-Baqarah", "مدنية", 286, 1, 2),
        Surah(3, "آل عمران", "Ali 'Imran", "مدنية", 200, 3, 50),
        Surah(4, "النساء", "An-Nisa'", "مدنية", 176, 4, 77),
        Surah(5, "المائدة", "Al-Ma'idah", "مدنية", 120, 6, 106),
        Surah(6, "الأنعام", "Al-An'am", "مكية", 165, 7, 128),
        Surah(7, "الأعراف", "Al-A'raf", "مكية", 206, 8, 151),
        Surah(8, "الأنفال", "Al-Anfal", "مدنية", 75, 9, 177),
        Surah(9, "التوبة", "At-Tawbah", "مدنية", 129, 10, 187),
        Surah(10, "يونس", "Yunus", "مكية", 109, 11, 208),
        Surah(11, "هود", "Hud", "مكية", 123, 11, 221),
        Surah(12, "يوسف", "Yusuf", "مكية", 111, 12, 235),
        Surah(13, "الرعد", "Ar-Ra'd", "مدنية", 43, 13, 249),
        Surah(14, "إبراهيم", "Ibrahim", "مكية", 52, 13, 255),
        Surah(15, "الحجر", "Al-Hijr", "مكية", 99, 14, 262),
        Surah(16, "النحل", "An-Nahl", "مكية", 128, 14, 267),
        Surah(17, "الإسراء", "Al-Isra'", "مكية", 111, 15, 282),
        Surah(18, "الكهف", "Al-Kahf", "مكية", 110, 15, 293),
        Surah(19, "مريم", "Maryam", "مكية", 98, 16, 305),
        Surah(20, "طه", "Ta-Ha", "مكية", 135, 16, 312),
        Surah(21, "الأنبياء", "Al-Anbiya'", "مكية", 112, 17, 322),
        Surah(22, "الحج", "Al-Hajj", "مدنية", 78, 17, 332),
        Surah(23, "المؤمنون", "Al-Mu'minun", "مكية", 118, 18, 342),
        Surah(24, "النور", "An-Nur", "مدنية", 64, 18, 350),
        Surah(25, "الفرقان", "Al-Furqan", "مكية", 77, 18, 359),
        Surah(26, "الشعراء", "Ash-Shu'ara'", "مكية", 227, 19, 367),
        Surah(27, "النمل", "An-Naml", "مكية", 93, 19, 377),
        Surah(28, "القصص", "Al-Qasas", "مكية", 88, 20, 385),
        Surah(29, "العنكبوت", "Al-'Ankabut", "مكية", 69, 20, 396),
        Surah(30, "الروم", "Ar-Rum", "مكية", 60, 21, 404),
        Surah(31, "لقمان", "Luqman", "مكية", 34, 21, 411),
        Surah(32, "السجدة", "As-Sajdah", "مكية", 30, 21, 415),
        Surah(33, "الأحزاب", "Al-Ahzab", "مدنية", 73, 21, 418),
        Surah(34, "سبأ", "Saba'", "مكية", 54, 22, 428),
        Surah(35, "فاطر", "Fatir", "مكية", 45, 22, 434),
        Surah(36, "يس", "Ya-Sin", "مكية", 83, 22, 440),
        Surah(37, "الصافات", "As-Saffat", "مكية", 182, 23, 446),
        Surah(38, "ص", "Sad", "مكية", 88, 23, 453),
        Surah(39, "الزمر", "Az-Zumar", "مكية", 75, 23, 458),
        Surah(40, "غافر", "Ghafir", "مكية", 85, 24, 467),
        Surah(41, "فصلت", "Fussilat", "مكية", 54, 24, 477),
        Surah(42, "الشورى", "Ash-Shura", "مكية", 53, 25, 483),
        Surah(43, "الزخرف", "Az-Zukhruf", "مكية", 89, 25, 489),
        Surah(44, "الدخان", "Ad-Dukhan", "مكية", 59, 25, 496),
        Surah(45, "الجاثية", "Al-Jathiyah", "مكية", 37, 25, 499),
        Surah(46, "الأحقاف", "Al-Ahqaf", "مكية", 35, 26, 502),
        Surah(47, "محمد", "Muhammad", "مدنية", 38, 26, 507),
        Surah(48, "الفتح", "Al-Fath", "مدنية", 29, 26, 511),
        Surah(49, "الحجرات", "Al-Hujurat", "مدنية", 18, 26, 515),
        Surah(50, "ق", "Qaf", "مكية", 45, 26, 518),
        Surah(51, "الذاريات", "Adh-Dhariyat", "مكية", 60, 26, 520),
        Surah(52, "الطور", "At-Tur", "مكية", 49, 27, 523),
        Surah(53, "النجم", "An-Najm", "مكية", 62, 27, 526),
        Surah(54, "القمر", "Al-Qamar", "مكية", 55, 27, 528),
        Surah(55, "الرحمن", "Ar-Rahman", "مدنية", 78, 27, 531),
        Surah(56, "الواقعة", "Al-Waqi'ah", "مكية", 96, 27, 534),
        Surah(57, "الحديد", "Al-Hadid", "مدنية", 29, 27, 537),
        Surah(58, "المجادلة", "Al-Mujadilah", "مدنية", 22, 28, 542),
        Surah(59, "الحشر", "Al-Hashr", "مدنية", 24, 28, 545),
        Surah(60, "الممتحنة", "Al-Mumtahanah", "مدنية", 13, 28, 549),
        Surah(61, "الصف", "As-Saff", "مدنية", 14, 28, 551),
        Surah(62, "الجمعة", "Al-Jumu'ah", "مدنية", 11, 28, 553),
        Surah(63, "المنافقون", "Al-Munafiqun", "مدنية", 11, 28, 554),
        Surah(64, "التغابن", "At-Taghabun", "مدنية", 18, 28, 556),
        Surah(65, "الطلاق", "At-Talaq", "مدنية", 12, 28, 558),
        Surah(66, "التحريم", "At-Tahrim", "مدنية", 12, 28, 560),
        Surah(67, "الملك", "Al-Mulk", "مكية", 30, 29, 562),
        Surah(68, "القلم", "Al-Qalam", "مكية", 52, 29, 564),
        Surah(69, "الحاقة", "Al-Haqqah", "مكية", 52, 29, 566),
        Surah(70, "المعارج", "Al-Ma'arij", "مكية", 44, 29, 568),
        Surah(71, "نوح", "Nuh", "مكية", 28, 29, 570),
        Surah(72, "الجن", "Al-Jinn", "مكية", 28, 29, 572),
        Surah(73, "المزمل", "Al-Muzzammil", "مكية", 20, 29, 574),
        Surah(74, "المدثر", "Al-Muddaththir", "مكية", 56, 29, 575),
        Surah(75, "القيامة", "Al-Qiyamah", "مكية", 40, 29, 577),
        Surah(76, "الإنسان", "Al-Insan", "مدنية", 31, 29, 578),
        Surah(77, "المرسلات", "Al-Mursalat", "مكية", 50, 29, 580),
        Surah(78, "النبأ", "An-Naba'", "مكية", 40, 30, 582),
        Surah(79, "النازعات", "An-Nazi'at", "مكية", 46, 30, 583),
        Surah(80, "عبس", "'Abasa", "مكية", 42, 30, 585),
        Surah(81, "التكوير", "At-Takwir", "مكية", 29, 30, 586),
        Surah(82, "الانفطار", "Al-Infitar", "مكية", 19, 30, 587),
        Surah(83, "المطففين", "Al-Mutaffifin", "مكية", 36, 30, 587),
        Surah(84, "الانشقاق", "Al-Inshiqaq", "مكية", 25, 30, 589),
        Surah(85, "البروج", "Al-Buruj", "مكية", 22, 30, 590),
        Surah(86, "الطارق", "At-Tariq", "مكية", 17, 30, 591),
        Surah(87, "الأعلى", "Al-A'la", "مكية", 19, 30, 591),
        Surah(88, "الغاشية", "Al-Ghashiyah", "مكية", 26, 30, 592),
        Surah(89, "الفجر", "Al-Fajr", "مكية", 30, 30, 593),
        Surah(90, "البلد", "Al-Balad", "مكية", 20, 30, 594),
        Surah(91, "الشمس", "Ash-Shams", "مكية", 15, 30, 595),
        Surah(92, "الليل", "Al-Layl", "مكية", 21, 30, 595),
        Surah(93, "الضحى", "Ad-Duha", "مكية", 11, 30, 596),
        Surah(94, "الشرح", "Ash-Sharh", "مكية", 8, 30, 596),
        Surah(95, "التين", "At-Tin", "مكية", 8, 30, 597),
        Surah(96, "العلق", "Al-'Alaq", "مكية", 19, 30, 597),
        Surah(97, "القدر", "Al-Qadr", "مكية", 5, 30, 598),
        Surah(98, "البينة", "Al-Bayyinah", "مدنية", 8, 30, 598),
        Surah(99, "الزلزلة", "Az-Zalzalah", "مدنية", 8, 30, 599),
        Surah(100, "العاديات", "Al-'Adiyat", "مكية", 11, 30, 599),
        Surah(101, "القارعة", "Al-Qari'ah", "مكية", 11, 30, 600),
        Surah(102, "التكاثر", "At-Takathur", "مكية", 8, 30, 600),
        Surah(103, "العصر", "Al-'Asr", "مكية", 3, 30, 601),
        Surah(104, "الهمزة", "Al-Humazah", "مكية", 9, 30, 601),
        Surah(105, "الفيل", "Al-Fil", "مكية", 5, 30, 601),
        Surah(106, "قريش", "Quraysh", "مكية", 4, 30, 602),
        Surah(107, "الماعون", "Al-Ma'un", "مكية", 7, 30, 602),
        Surah(108, "الكوثر", "Al-Kawthar", "مكية", 3, 30, 602),
        Surah(109, "الكافرون", "Al-Kafirun", "مكية", 6, 30, 603),
        Surah(110, "النصر", "An-Nasr", "مدنية", 3, 30, 603),
        Surah(111, "المسد", "Al-Masad", "مكية", 5, 30, 603),
        Surah(112, "الإخلاص", "Al-Ikhlas", "مكية", 4, 30, 604),
        Surah(113, "الفلق", "Al-Falaq", "مكية", 5, 30, 604),
        Surah(114, "الناس", "An-Nas", "مكية", 6, 30, 604)
    )

    // ==================== Offline Full 6,236-Ayah Uthmani Quran & Tafsir al-Muyassar Engine ====================
    @Volatile private var isFullQuranLoaded: Boolean = false
    @Volatile private var isFullTafsirLoaded: Boolean = false
    @Volatile private var fullAyatBySurah: Map<Int, List<Ayah>> = emptyMap()
    @Volatile private var exactPageByAyah: Map<Long, Int> = emptyMap()
    @Volatile private var exactAyatByPage: Map<Int, List<Pair<Int, List<Ayah>>>> = emptyMap()
    @Volatile private var exactJuzByPage: Map<Int, Int> = emptyMap()
    private val loadLock = Any()

    private fun ayahKey(surahId: Int, ayahNumber: Int): Long =
        (surahId.toLong() shl 16) or (ayahNumber.toLong() and 0xFFFFL)

    private val _fullQuranLoaded = MutableStateFlow(false)
    val fullQuranLoaded: StateFlow<Boolean> = _fullQuranLoaded.asStateFlow()

    private val standaloneWaqfSigns = setOf("ۖ", "ۗ", "ۘ", "ۙ", "ۚ", "ۛ", "ۜ", "۞", "۩", "۝")

    /**
     * Canonical Ayah word tokenizer shared across Maher Voice Recitation, Hifz Studio,
     * Mushaf Reader, and Hifz Quiz so word indices match 100% consistently everywhere.
     */
    fun splitAyahWords(ayahText: String): List<String> {
        if (ayahText.isBlank()) return emptyList()
        return ayahText
            .trim()
            .split(Regex("\\s+"))
            .filter { token ->
                token.isNotBlank() &&
                    token !in standaloneWaqfSigns &&
                    token.any { ch -> ch in '\u0621'..'\u064A' || ch == '\u0671' }
            }
    }

    fun isFullOfflineQuranLoaded(): Boolean = isFullQuranLoaded
    fun isFullOfflineTafsirLoaded(): Boolean = isFullTafsirLoaded

    fun ensureFullQuranLoaded(context: Context): Boolean {
        if (isFullQuranLoaded && isFullTafsirLoaded) return true
        synchronized(loadLock) {
            if (isFullQuranLoaded && isFullTafsirLoaded) return true
            return runCatching {
                val json = context.assets.open("quran_uthmani_full.json")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                val tafsirJson = runCatching {
                    context.assets.open("tafsir_muyassar_full.json")
                        .bufferedReader(Charsets.UTF_8)
                        .use { it.readText() }
                }.getOrNull()
                loadFromJsonString(json, tafsirJson)
            }.getOrDefault(false)
        }
    }

    /**
     * Parses the compact offline Uthmani Quran JSON ({ "1": [[ayahNum, pageNum, juzNum, text], ...], ... })
     * and optional full 6,236-Ayah Tafsir al-Muyassar JSON ({ "1": ["tafsir1", ...], ... }),
     * populating full Surah lists, exact 604 Medina Mushaf page mappings, and Ayah-to-page lookup.
     */
    fun loadFromJsonString(json: String, tafsirJson: String? = null): Boolean {
        if (json.isBlank()) return false
        synchronized(loadLock) {
            return runCatching {
                val root = JSONObject(json)
                val tafsirRoot = tafsirJson?.takeIf { it.isNotBlank() }?.let {
                    runCatching { JSONObject(it) }.getOrNull()
                }
                val surahMap = HashMap<Int, List<Ayah>>(114)
                val pageLookup = HashMap<Long, Int>(6236)
                // Page -> ordered list of (surahId, mutable list of ayat)
                val pageBuilder = HashMap<Int, MutableList<Pair<Int, MutableList<Ayah>>>>(604)
                val juzByPage = HashMap<Int, Int>(604)
                var tafsirCount = 0

                for (surah in surahs) {
                    val arr = root.optJSONArray(surah.id.toString()) ?: continue
                    val tafsirArr = tafsirRoot?.optJSONArray(surah.id.toString())
                    val curatedTafseer = getFallbackAyatForSurah(surah.id)
                        .associate { it.number to it.tafseer }
                    val ayatList = ArrayList<Ayah>(arr.length())
                    for (i in 0 until arr.length()) {
                        val row = arr.optJSONArray(i) ?: continue
                        if (row.length() < 4) continue
                        val ayahNum = row.optInt(0, i + 1)
                        val pageNum = row.optInt(1, surah.page).coerceIn(1, 604)
                        val juzNum = row.optInt(2, surah.juz).coerceIn(1, 30)
                        val text = row.optString(3, "").trim()
                        if (text.isEmpty()) continue

                        val muyassarText = tafsirArr?.optString(i, "")?.trim()?.takeIf { it.isNotEmpty() }
                        if (muyassarText != null) tafsirCount++
                        val tafseer = muyassarText
                            ?: curatedTafseer[ayahNum]
                            ?: "سورة ${surah.nameArabic} • الآية $ayahNum • صفحة $pageNum (الجزء $juzNum)"
                        val ayahObj = Ayah(number = ayahNum, text = text, tafseer = tafseer)
                        ayatList.add(ayahObj)
                        pageLookup[ayahKey(surah.id, ayahNum)] = pageNum
                        juzByPage.putIfAbsent(pageNum, juzNum)

                        val entriesOnPage = pageBuilder.getOrPut(pageNum) { mutableListOf() }
                        val lastEntry = entriesOnPage.lastOrNull()
                        if (lastEntry != null && lastEntry.first == surah.id) {
                            lastEntry.second.add(ayahObj)
                        } else {
                            entriesOnPage.add(surah.id to mutableListOf(ayahObj))
                        }
                    }
                    if (ayatList.isNotEmpty()) {
                        surahMap[surah.id] = ayatList
                    }
                }

                if (surahMap.size >= 114) {
                    fullAyatBySurah = surahMap
                    exactPageByAyah = pageLookup
                    exactAyatByPage = pageBuilder.mapValues { (_, list) ->
                        list.map { (sid, mutableAyat) -> sid to mutableAyat.toList() }
                    }
                    exactJuzByPage = juzByPage
                    isFullQuranLoaded = true
                    isFullTafsirLoaded = tafsirCount >= 6200
                    _fullQuranLoaded.value = true
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
        }
    }

    // Verses mapping for Surahs with full 6,236-Ayah offline Uthmani script + curated Tafseer
    fun getAyatForSurah(surahId: Int): List<Ayah> {
        val loaded = fullAyatBySurah[surahId]
        if (!loaded.isNullOrEmpty()) return loaded
        return getFallbackAyatForSurah(surahId)
    }

    private fun getFallbackAyatForSurah(surahId: Int): List<Ayah> {
        return when (surahId) {
            1 -> listOf(
                Ayah(1, "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", "أبتدئ قراءتي مستعيناً بالله، الرحمن ذي الرحمة العامة، الرحيم بعباده المؤمنين."),
                Ayah(2, "الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ", "الثناء والشكر كله لله وحده المربي لجميع خلقه بنعمه."),
                Ayah(3, "الرَّحْمَٰنِ الرَّحِيمِ", "رحمن الدنيا والآخرة ورحيمهما، وسعت رحمته كل شيء."),
                Ayah(4, "مَالِكِ يَوْمِ الدِّينِ", "المالك المتصرف وحده بيوم الجزاء والحساب وهو يوم القيامة."),
                Ayah(5, "إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ", "نخصك وحدك بالعبادة، ونستعين بك وحدك في جميع أمورنا."),
                Ayah(6, "اهْدِنَا الصِّرَاطَ الْمُسْتَقِيمَ", "وفقنا وأرشدنا وثبتنا على الطريق المستقيم الواضح المؤدي إلى جنتك."),
                Ayah(7, "صِرَاطَ الَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ الْمَغْضُوبِ عَلَيْهِمْ وَلَا الضَّالِّينَ", "طريق الذين تفضلت عليهم بالهداية من النبيين والصديقين، لا طريق اليهود المغضوب عليهم ولا النصارى الضالين.")
            )
            2 -> listOf( // Al-Baqarah
                Ayah(1, "الم", "حروف مقطعة للتحدي والإعجاز، استأثر الله بعلمها."),
                Ayah(2, "ذَٰلِكَ الْكِتَابُ لَا رَيْبَ ۛ فِيهِ ۛ هُدًى لِّلْمُتَّقِينَ", "هذا القرآن العظيم لا شك في صدقه وأنه من عند الله، يهدي المتقين إلى طريق النجاة."),
                Ayah(3, "الَّذِينَ يُؤْمِنُونَ بِالْغَيْبِ وَيُقِيمُونَ الصَّلَاةَ وَمِمَّا رَزَقْنَاهُمْ يُنفِقُونَ", "الذين يصدقون بالغيوب ويؤدون الصلاة بأركانها وشروطها، وينفقون في سبيل الله."),
                Ayah(4, "وَالَّذِينَ يُؤْمِنُونَ بِمَا أُنزِلَ إِلَيْكَ وَمَا أُنزِلَ مِن قَبْلِكَ وَبِالْآخِرَةِ هُمْ يُوقِنُونَ", "يؤمنون بالقرآن المنزّل عليك وبالكتب المنزلة على الرسل من قبلك، ويوقنون بالبعث والجزاء."),
                Ayah(5, "أُولَٰئِكَ عَلَىٰ هُدًى مِّن رَّبِّهِمْ ۖ وَأُولَٰئِكَ هُمُ الْمُفْلِحُونَ", "أولئك المتصفون بهذه الصفات على نور ورشاد من ربهم، وهم الفائزون في الدنيا والآخرة."),
                Ayah(255, "اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ ۚ لَا تَأْخُذُهُ سِنَةٌ وَلَا نَوْمٌ ۚ لَّهُ مَا فِي السَّمَاوَاتِ وَمَا فِي الْأَرْضِ ۗ مَن ذَا الَّذِي يَشْفَعُ عِندَهُ إِلَّا بِإِذْنِهِ ۚ يَعْلَمُ مَا بَيْنَ أَيْدِيهِمْ وَمَا خَلْفَهُمْ ۖ وَلَا يُحِيطُونَ بِشَيْءٍ مِّنْ عِلْمِهِ إِلَّا بِمَا شَاءَ ۚ وَسِعَ كُرْسِيُّهُ السَّمَاوَاتِ وَالْأَرْضَ ۖ وَلَا يَئُودُهُ حِفْظُهُمَا ۚ وَهُوَ الْعَلِيُّ الْعَظِيمُ", "آية الكرسي أعظم آية في كتاب الله؛ بيان توحيد الألوهية والربوبية والقدرة المطلقة للحي القيوم."),
                Ayah(285, "آمَنَ الرَّسُولُ بِمَا أُنزِلَ إِلَيْهِ مِن رَّبِّهِ وَالْمُؤْمِنُونَ ۚ كُلٌّ آمَنَ بِاللَّهِ وَمَلَائِكَتِهِ وَكُتُبِهِ وَرُسُلِهِ لَا نُفَرِّقُ بَيْنَ أَحَدٍ مِّن رُّسُلِهِ ۚ وَقَالُوا سَمِعْنَا وَأَطَعْنَا ۖ غُفْرَانَكَ رَبَّنَا وَإِلَيْكَ الْمَصِيرُ", "خواتيم سورة البقرة؛ إيمان الرسول والمؤمنين بالله وملائكته وكتبه ورسله وتسليمهم لأمر الله."),
                Ayah(286, "لَا يُكَلِّفُ اللَّهُ نَفْسًا إِلَّا وُسْعَهَا ۚ لَهَا مَا كَسَبَتْ وَعَلَيْهَا مَا اكْتَسَبَتْ ۗ رَبَّنَا لَا تُؤَاخِذْنَا إِن نَّسِينَا أَوْ أَخْطَأْنَا ۚ رَبَّنَا وَلَا تَحْمِلْ عَلَيْنَا إِصْرًا كَمَا حَمَلْتَهُ عَلَى الَّذِينَ مِن قَبْلِنَا ۚ رَبَّنَا وَلَا تُحَمِّلْنَا مَا لَا طَاقَةَ لَنَا بِهِ ۖ وَاعْفُ عَنَّا وَاغْفِرْ لَنَا وَارْحَمْنَا ۚ أَنتَ مَوْلَانَا فَانصُرْنَا عَلَى الْقَوْمِ الْكَافِرِينَ", "الدعاء الجامع المأثور من خواتيم البقرة لنيل عفو الله ورحمته ونصره على الأعداء.")
            )
            3 -> listOf( // Ali 'Imran
                Ayah(1, "الم", "حروف مقطعة للتحدي والإعجاز."),
                Ayah(2, "اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ", "الله لا معبود بحق سواه، المتصف بالحياة الكاملة والقيام على تدبير خلقه."),
                Ayah(3, "نَزَّلَ عَلَيْكَ الْكِتَابَ بِالْحَقِّ مُصَدِّقًا لِّمَا بَيْنَ يَدَيْهِ وَأَنزَلَ التَّوْرَاةَ وَالْإِنجِيلَ", "أنزل عليك القرآن بالصدق والعدل، مصدقاً للكتب السماوية السابقة."),
                Ayah(4, "مِن قَبْلُ هُدًى لِّلنَّاسِ وَأَنزَلَ الْفُرْقَانَ ۗ إِنَّ الَّذِينَ كَفَرُوا بِآيَاتِ اللَّهِ لَهُمْ عَذَابٌ شَدِيدٌ ۗ وَاللَّهُ عَزِيزٌ ذُو انتِقَامٍ", "أنزل التوراة والإنجيل هداية للناس، وأنزل الفرقان الفارق بين الحق والباطل."),
                Ayah(5, "إِنَّ اللَّهَ لَا يَخْفَىٰ عَلَيْهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ", "أحاط علم الله بكل شيء في الكون، فلا يغيب عنه مثقال ذرة.")
            )
            18 -> listOf( // Al-Kahf
                Ayah(1, "الْحَمْدُ لِلَّهِ الَّذِي أَنزَلَ عَلَىٰ عَبْدِهِ الْكِتَابَ وَلَمْ يَجْعَل لَّهُ عِوَجًا", "الثناء الكامل لله الذي أنزل القرآن على نبيه مستقيماً لا خلل فيه ولا تناقض."),
                Ayah(2, "قَيِّمًا لِّيُنذِرَ بَأْسًا شَدِيدًا مِّن لَّدُنْهُ وَيُبَشِّرَ الْمُؤْمِنِينَ الَّذِينَ يَعْمَلُونَ الصَّالِحَاتِ أَنَّ لَهُمْ أَجْرًا حَسَنًا", "مستقيماً محكماً ليخوّف الكافرين عذاباً شديداً ويبشر المؤمنين بالجنة ونعيمها المقيم."),
                Ayah(3, "مَّاكِثِينَ فِيهِ أَبَدًا", "خالدين في ذلك النعيم والرضوان لا يفارقونه ولا ينقطع عنهم."),
                Ayah(4, "وَيُنذِرَ الَّذِينَ قَالُوا اتَّخَذَ اللَّهُ وَلَدًا", "وينذر المشركين واليهود والنصارى الذين نسبوا الولد إلى الله جل وعلا."),
                Ayah(10, "إِذْ أَوَى الْفِتْيَةُ إِلَى الْكَهْفِ فَقَالُوا رَبَّنَا آتِنَا مِن لَّدُنكَ رَحْمَةً وَهَيِّئْ لَنَا مِنْ أَمْرِنَا رَشَدًا", "دعاء أصحاب الكهف حين لجأوا إلى الغار فراراً بدينهم.")
            )
            55 -> listOf( // Ar-Rahman
                Ayah(1, "الرَّحْمَٰنُ", "الذي وسعت رحمته كل شيء في الدنيا والآخرة."),
                Ayah(2, "عَلَّمَ الْقُرْآنَ", "علم نبيه وعباده القرآن العظيم ويسر حفظه وفهمه."),
                Ayah(3, "خَلَقَ الْإِنسَانَ", "أوجد الإنسان في أحسن تقويم بقدرته وحكمته."),
                Ayah(4, "عَلَّمَهُ الْبَيَانَ", "علمه الإفصاح عما في ضميره بالنطق والكتابة."),
                Ayah(13, "فَبِأَيِّ آلَاءِ رَبِّكُمَا تُكَذِّبَانِ", "فبأي نعم ربكم الجليلة يا معشر الجن والإنس تكذبون؟")
            )
            56 -> listOf( // Al-Waqi'ah
                Ayah(1, "إِذَا وَقَعَتِ الْوَاقِعَةُ", "إذا قامت القيامة ونزل أمر الله الحتمي."),
                Ayah(2, "لَيْسَ لِوَقْعَتِهَا كَاذِبَةٌ", "ليس لقيامها نفس تكذب أو تدفع وقوعها."),
                Ayah(3, "خَافِضَةٌ رَّافِعَةٌ", "تخفض الأشقياء المتكبرين إلى أسفل دركات النار، وترفع أولياء الله المؤمنين إلى أعلى الدرجات."),
                Ayah(4, "إِذَا رُجَّتِ الْأَرْضُ رَجًّا", "إذا زلزلت الأرض واضطربت اضطراباً شديداً.")
            )
            78 -> listOf( // An-Naba
                Ayah(1, "عَمَّ يَتَسَاءَلُونَ", "عن أي شأن عظيم يتساءل كفار قريش ومشركوها؟"),
                Ayah(2, "عَنِ النَّبَإِ الْعَظِيمِ", "عن الخبر الهائل وهو البعث والقرآن ورسالة محمد صلى الله عليه وسلم."),
                Ayah(3, "الَّذِي هُمْ فِيهِ مُخْتَلِفُونَ", "الذي اختلفوا فيه بين مكذب ومتردد."),
                Ayah(4, "كَلَّا سَيَعْلَمُونَ", "سيعلمون عاقبة تكذيبهم إذا عاينوا عذاب الله.")
            )
            87 -> listOf( // Al-A'la
                Ayah(1, "سَبِّحِ اسْمَ رَبِّكَ الْأَعْلَى", "نزّه وقدّس اسم ربك الأعلى عن النقائص والشركاء."),
                Ayah(2, "الَّذِي خَلَقَ فَسَوَّىٰ", "الذي أوجد الكائنات فأتقن خلقها وسوّاها على أحسن وجه."),
                Ayah(3, "وَالَّذِي قَدَّرَ فَهَدَىٰ", "الذي قدّر لكل مخلوق رزقه وأجله وما يصلحه وهداه إليه.")
            )
            93 -> listOf( // Ad-Duha
                Ayah(1, "وَالضُّحَىٰ", "أقسم الله تعالى بأول النهار وضوء الشمس وانتشاره."),
                Ayah(2, "وَاللَّيْلِ إِذَا سَجَىٰ", "وبالليل إذا أظلم وسكن وهدأ كل شيء فيه."),
                Ayah(3, "مَا وَدَّعَكَ رَبُّكَ وَمَا قَلَىٰ", "ما تركك ربك يا محمد وما أبغضك منذ اختارك برسالته.")
            )
            94 -> listOf( // Ash-Sharh
                Ayah(1, "أَلَمْ نَشْرَحْ لَكَ صَدْرَكَ", "ألم نفسح لك صدرك بنور النبوة والقرآن والإيمان؟"),
                Ayah(2, "وَوَضَعْنَا عَنكَ وِزْرَكَ", "وحططنا وغفرنا لك ما تقدم من ذنبك وما تأخر."),
                Ayah(3, "الَّذِي أَنقَضَ ظَهْرَكَ", "الذي أثقل حملك فخففناه عنك."),
                Ayah(5, "فَإِنَّ مَعَ الْعُسْرِ يُسْرًا", "فإن مع كل ضيق فرجاً ومع كل شدة رخاءً."),
                Ayah(6, "إِنَّ مَعَ الْعُسْرِ يُسْرًا", "تأكيد ووعد إلهي بأن اليسر يغلب العسر.")
            )
            99 -> listOf( // Az-Zalzalah
                Ayah(1, "إِذَا زُلْزِلَتِ الْأَرْضُ زِلْزَالَهَا", "إذا حُرِّكت الأرض واضطربت اضطرابها الشديد يوم القيامة."),
                Ayah(2, "وَأَخْرَجَتِ الْأَرْضُ أَثْقَالَهَا", "وأخرجت ما في باطنها من الموتى والكنوز."),
                Ayah(7, "فَمَن يَعْمَلْ مِثْقَالَ ذَرَّةٍ خَيْرًا يَرَهُ", "فمن عمل وزن نملة صغيرة من خير فسيجد ثوابه عند الله."),
                Ayah(8, "وَمَن يَعْمَلْ مِثْقَالَ ذَرَّةٍ شَرًّا يَرَهُ", "ومن عمل وزن نملة صغيرة من شر فسيجد جزاءه.")
            )
            36 -> listOf( // Yasin
                Ayah(1, "يس", "حروف مقطعة للتحدي والإعجاز، الله أعلم بمراده بها."),
                Ayah(2, "وَالْقُرْآنِ الْحَكِيمِ", "قسم بالقرآن المحكم في نظمه ومعانيه وأحكامه."),
                Ayah(3, "إِنَّكَ لَمِنَ الْمُرْسَلِينَ", "إنك يا محمد لمن الرسل الذين أرسلهم الله بالهدى ودين الحق."),
                Ayah(4, "عَلَىٰ صِرَاطٍ مُّسْتَقِيمٍ", "على منهج مستقيم وطريق معتدل لا عوج فيه."),
                Ayah(5, "تَنزِيلَ الْعَزِيزِ الرَّحِيمِ", "هذا القرآن منزل من الله العزيز في انتقامه، الرحيم بعباده."),
                Ayah(6, "لِتُنذِرَ قَوْمًا مَّا أُنذِرَ آبَاؤُهُمْ فَهُمْ غَافِلُونَ", "لتخوف قريشاً عذاب الله إذ طالت فترة الغفلة عليهم."),
                Ayah(7, "لَقَدْ حَقَّ الْقَوْلُ عَلَىٰ أَكْثَرِهِمْ فَهُمْ لَا يُؤْمِنُونَ", "ثبت ونفذ حكم العذاب على أكثرهم لمعاندتهم الحق.")
            )
            67 -> listOf( // Al-Mulk
                Ayah(1, "تَبَارَكَ الَّذِي بِيَدِهِ الْمُلْكُ وَهُوَ عَلَىٰ كُلِّ شَيْءٍ قَدِيرٌ", "تعاظم وتكاثر خير الله الذي بيده وحده ملك السماوات والأرض وهو قادر على كل شيء."),
                Ayah(2, "الَّذِي خَلَقَ الْمَوْتَ وَالْحَيَاةَ لِيَبْلُوَكُمْ أَيُّكُمْ أَحْسَنُ عَمَلًا ۚ وَهُوَ الْعَزِيزُ الْغَفُورُ", "أوجد الموت والحياة ليختبركم: أيكم أخلص لله وأصوب عملاً."),
                Ayah(3, "الَّذِي خَلَقَ سَبْعَ سَمَاوَاتٍ طِبَاقًا ۖ مَّا تَرَىٰ فِي خَلْقِ الرَّحْمَٰنِ مِن تَفَاوُتٍ", "خلق سبع سماوات بعضها فوق بعض بإتقان تام لا خلل فيه ولا اضطراب."),
                Ayah(4, "ثُمَّ ارْجِعِ الْبَصَرَ كَرَّتَيْنِ يَنقَلِبْ إِلَيْكَ الْبَصَرُ خَاسِئًا وَهُوَ حَسِيرٌ", "كرر النظر في خلق الرحمن يرجع إليك طرفك خائباً كليلاً من عدم إدراك عيب."),
                Ayah(5, "وَلَقَدْ زَيَّنَّا السَّمَاءَ الدُّنْيَا بِمَصَابِيحَ وَجَعَلْنَاهَا رُجُومًا لِّلشَّيَاطِينِ", "جملنا السماء الأقرب إليكم بالكواكب المنيرة ورجوماً لمن استرق السمع من المردة.")
            )
            112 -> listOf( // Al-Ikhlas
                Ayah(1, "قُلْ هُوَ اللَّهُ أَحَدٌ", "قل يا محمد: الله هو الإله الواحد الذي لا شريك له."),
                Ayah(2, "اللَّهُ الصَّمَدُ", "السيد الكامل الذي تصمد وتقصد إليه الخلائق في جميع حوائجها."),
                Ayah(3, "لَمْ يَلِدْ وَلَمْ يُولَدْ", "ليس له ولد ولا والد، منزه عن صفات النقص والمخلوقين."),
                Ayah(4, "وَلَمْ يَكُن لَّهُ كُفُوًا أَحَدٌ", "ولم يكن له مماثل أو مكافئ ولا شبيه سبحانه.")
            )
            113 -> listOf( // Al-Falaq
                Ayah(1, "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ", "قل: أعتصم وألتجئ برب الصبح وفالقه."),
                Ayah(2, "مِن شَرِّ مَا خَلَقَ", "من شر كل مخلوق فيه شر من الإنس والجن والدواب."),
                Ayah(3, "وَمِن شَرِّ غَاسِقٍ إِذَا وَقَبَ", "ومن شر الليل المظلم إذا دخل واشتد ظلامه وانتشرت فيه الشرور."),
                Ayah(4, "وَمِن شَرِّ النَّفَّاثَاتِ فِي الْعُقَدِ", "ومن شر السواحر اللاتي يعقدن الخيوط وينفثن فيها بالسحر."),
                Ayah(5, "وَمِن شَرِّ حَاسِدٍ إِذَا حَسَدَ", "ومن شر صاحب العين والحسد إذا أظهر حسده وسعى في زوال النعمة.")
            )
            114 -> listOf( // An-Nas
                Ayah(1, "قُلْ أَعُوذُ بِرَبِّ النَّاسِ", "قل: أعتصم وأحتمي برب البشر وخالقهم ومدبر أمورهم."),
                Ayah(2, "مَلِكِ النَّاسِ", "مالكهم والمتصرف في شؤونهم وسيدهم المطاع."),
                Ayah(3, "إِلَٰهِ النَّاسِ", "معبودهم الحق الذي لا معبود سواه بحق."),
                Ayah(4, "مِن شَرِّ الْوَسْوَاسِ الْخَنَّاسِ", "من شر الشيطان الذي يلقي الشبه والوساوس ثم يخنس ويتأخر إذا ذكر العبد ربه."),
                Ayah(5, "الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ", "الذي يبث الوسواس والشكوك في قلوب الناس."),
                Ayah(6, "مِنَ الْجِنَّةِ وَالنَّاسِ", "سواء كان هذا الموسوس من شياطين الجن أو شياطين الإنس.")
            )
            108 -> listOf( // Al-Kawthar
                Ayah(1, "إِنَّا أَعْطَيْنَاكَ الْكَوْثَرَ", "إنا أعطيناك يا محمد الخير الكثير الدائم في الدنيا والآخرة، ومنه نهر الكوثر في الجنة."),
                Ayah(2, "فَصَلِّ لِرَبِّكَ وَانْحَرْ", "فأخلص صلاتك كلها لربك وانحر ذبيحتك له وحده شكراً على نعمه."),
                Ayah(3, "إِنَّ شَانِئَكَ هُوَ الْأَبْتَرُ", "إن مبغضك وكاره ما جئت به هو المنقطع أثره المقطوع من كل خير.")
            )
            103 -> listOf( // Al-Asr
                Ayah(1, "وَالْعَصْرِ", "أقسم الله تعالى بالدهر والزمان لما فيه من العبر ودلائل القدرة."),
                Ayah(2, "إِنَّ الْإِنسَانَ لَفِي خُسْرٍ", "إن كل إنسان في خسارة وهلاك ونقصان."),
                Ayah(3, "إِلَّا الَّذِينَ آمَنُوا وَعَمِلُوا الصَّالِحَاتِ وَتَوَاصَوْا بِالْحَقِّ وَتَوَاصَوْا بِالصَّبْرِ", "إلا من جمع بين الإيمان بالله والعمل الصالح، وتواصى مع غيره باتباع الحق والصبر عليه.")
            )
            110 -> listOf( // An-Nasr
                Ayah(1, "إِذَا جَاءَ نَصْرُ اللَّهِ وَالْفَتْحُ", "إذا تحقق نصر الله لدينك يا محمد وفتح مكة ودخولها سلماً."),
                Ayah(2, "وَرَأَيْتَ النَّاسَ يَدْخُلُونَ فِي دِينِ اللَّهِ أَفْوَاجًا", "وشاهدت القبائل والوفود يدخلون في الإسلام جماعات بعد جماعات."),
                Ayah(3, "فَسَبِّحْ بِحَمْدِ رَبِّكَ وَاسْتَغْفِرْهُ ۚ إِنَّهُ كَانَ تَوَّابًا", "فاستعد للقاء ربك بالإكثار من تسبيحه وشكره وطلب مغفرته إنه تواب على المستغفرين.")
            )
            109 -> listOf( // Al-Kafirun
                Ayah(1, "قُلْ يَا أَيُّهَا الْكَافِرُونَ", "قل يا أيها الرسول للذين كفروا بالله وأشركوا به:"),
                Ayah(2, "لَا أَعْبُدُ مَا تَعْبُدُونَ", "لا أعبد الأصنام والأوثان التي تعبدونها."),
                Ayah(3, "وَلَا أَنتُمْ عَابِدُونَ مَا أَعْبُدُ", "ولستم عابدين الله الواحد الحق الذي أعبده."),
                Ayah(4, "وَلَا أَنَا عَابِدٌ مَّا عَبَدتُّمْ", "ولا أنا في المستقبل بعابد ما عبدتم من الباطل."),
                Ayah(5, "وَلَا أَنتُمْ عَابِدُونَ مَا أَعْبُدُ", "ولا أنتم عابدون ما أعبد على وجه التوحيد الخالص."),
                Ayah(6, "لَكُمْ دِينُكُمْ وَلِيَ دِينِ", "لكم شرككم وباطلكم، ولي توحيدي وإخلاصي لله ربي.")
            )
            97 -> listOf( // Al-Qadr
                Ayah(1, "إِنَّا أَنزَلْنَاهُ فِي لَيْلَةِ الْقَدْرِ", "إنا ابتدأنا إنزال القرآن في ليلة الشرف والفضل العظيم في شهر رمضان."),
                Ayah(2, "وَمَا أَدْرَاكَ مَا لَيْلَةُ الْقَدْرِ", "وما أعلمك يا محمد ما عظم وفضل ليلة القدر وشأنها الرفيع."),
                Ayah(3, "لَيْلَةُ الْقَدْرِ خَيْرٌ مِّنْ أَلْفِ شَهْرٍ", "العمل الصالح في هذه الليلة خير وأفضل من ثواب عبادة ألف شهر ليس فيها ليلة قدر."),
                Ayah(4, "تَنَزَّلُ الْمَلَائِكَةُ وَالرُّوحُ فِيهَا بِإِذْنِ رَبِّهِم مِّن كُلِّ أَمْرٍ", "تهبط الملائكة وجبريل عليه السلام فيها بأمر ربهم بكل ما قدره وقضاه."),
                Ayah(5, "سَلَامٌ هِيَ حَتَّىٰ مَطْلَعِ الْفَجْرِ", "أمان وسلام وطاعة وخير كلها حتى طلوع الفجر الثاني.")
            )
            105 -> listOf( // Al-Fil
                Ayah(1, "أَلَمْ تَرَ كَيْفَ فَعَلَ رَبُّكَ بِأَصْحَابِ الْفِيلِ", "ألم تعلم وتتعظ يا محمد كيف صنع ربك بأبرهة وجيشه الذين قصدوا هدم الكعبة."),
                Ayah(2, "أَلَمْ يَجْعَلْ كَيْدَهُمْ فِي تَضْلِيلٍ", "ألم يبطل مكرهم ويجعل سعيهم في هلاك وضياع."),
                Ayah(3, "وَأَرْسَلَ عَلَيْهِمْ طَيْرًا أَبَابِيلَ", "وبعث عليهم جماعات متتابعة من الطير تحمل حجارة العذاب."),
                Ayah(4, "تَرْمِيهِم بِحِجَارَةٍ مِّن سِجِّيلٍ", "تقذفهم بحجارة من طين متحجر ومحمي شديد الصلابة."),
                Ayah(5, "فَجَعَلَهُمْ كَعَصْفٍ مَّأْكُولٍ", "فصاروا كأوراق الزرع اليابسة التي أكلتها الدواب وداستها.")
            )
            106 -> listOf( // Quraysh
                Ayah(1, "لِإِيلَافِ قُرَيْشٍ", "اعجبوا لإلف قريش واعتيادهم رحلتين آمنتين في تجارتهم."),
                Ayah(2, "إِيلَافِهِمْ رِحْلَةَ الشِّتَاءِ وَالصَّيْفِ", "رحلة الشتاء إلى اليمن الدافئ، ورحلة الصيف إلى الشام."),
                Ayah(3, "فَلْيَعْبُدُوا رَبَّ هَٰذَا الْبَيْتِ", "فليشكروا نعمة الله بإفراده بالعبادة وتوحيد رب الكعبة المشرفة."),
                Ayah(4, "الَّذِي أَطْعَمَهُم مِّن جُوعٍ وَآمَنَهُم مِّنْ خَوْفٍ", "الذي أطعمهم بعد الجوع وأمّن بلدهم من الغارات والحروب.")
            )
            107 -> listOf( // Al-Ma'un
                Ayah(1, "أَرَأَيْتَ الَّذِي يُكَذِّبُ بِالدِّينِ", "هل عرفت الذي يكذب بيوم القيامة والجزاء والحساب؟"),
                Ayah(2, "فَذَٰلِكَ الَّذِي يَدُعُّ الْيَتِيمَ", "فهو الذي يدفع اليتيم بعنف وقسوة ويهضم حقه."),
                Ayah(3, "وَلَا يَحُضُّ عَلَىٰ طَعَامِ الْمِسْكِينِ", "ولا يحث نفسه ولا غيره على إطعام الفقراء والمحتاجين."),
                Ayah(4, "فَوَيْلٌ لِّلْمُصَلِّينَ", "فهلاك وعذاب شديد للمصلين المتصفين بالغفلة والرياء:"),
                Ayah(5, "الَّذِينَ هُمْ عَن صَلَاتِهِمْ سَاهُونَ", "الذين يؤخرونها عن أوقاتها ويتهاونون في أدائها."),
                Ayah(6, "الَّذِينَ هُمْ يُرَاءُونَ", "الذين يتظاهرون بأعمال الصالحين طلباً للثناء والسمعة."),
                Ayah(7, "وَيَمْنَعُونَ الْمَاعُونَ", "ويمنعون إعارة ما لا ضرر في بذله كالماء والملح والإناء.")
            )
            111 -> listOf( // Al-Masad
                Ayah(1, "تَبَّتْ يَدَا أَبِي لَهَبٍ وَتَبَّ", "خسرت وهلكت يدا أبي لهب بن عبد المطلب عم النبي، وقد خاب وخسر."),
                Ayah(2, "مَا أَغْنَىٰ عَنْهُ مَالُهُ وَمَا كَسَبَ", "لم ينفعه ماله الذي جمعه ولا أولاده ولا سلطانه من عذاب الله."),
                Ayah(3, "سَيَصْلَىٰ نَارًا ذَاتَ لَهَبٍ", "سيدخل جهنم يوم القيامة يصلى لهيبها وحرها الشديد."),
                Ayah(4, "وَامْرَأَتُهُ حَمَّالَةَ الْحَطَبِ", "وستشاركه امرأته أم جميل عذاب النار وكانت تحمل الشوك وتلقيه في طريق النبي."),
                Ayah(5, "فِي جِيدِهَا حَبْلٌ مِّن مَّسَدٍ", "في عنقها حبل محكم من ليف النار تسحب به.")
            )
            else -> emptyList()
        }
    }

    /**
     * Official high-resolution Medina Mushaf page URL (1 to 604)
     * Uses Locale.US so Arabic-locale devices always produce ASCII digits (page001.png, not page٠٠١.png).
     */
    fun getMushafPageImageUrl(pageNumber: Int): String {
        val clamped = pageNumber.coerceIn(1, 604)
        return String.format(java.util.Locale.US, "https://android.quran.com/data/width_1024/page%03d.png", clamped)
    }

    fun getMushafPageImageUrls(pageNumber: Int): List<String> {
        val clamped = pageNumber.coerceIn(1, 604)
        val p3 = String.format(java.util.Locale.US, "%03d", clamped)
        return listOf(
            "https://android.quran.com/data/width_1024/page$p3.png",
            "https://android.quran.com/data/width_1260/page$p3.png",
            "https://files.quran.app/data/width_1024/page$p3.png",
            "https://raw.githubusercontent.com/GovarJabbar/Quran-PNG/master/$p3.png"
        )
    }

    fun getMushafTextForSurah(surahId: Int): String {
        val ayat = getAyatForSurah(surahId)
        val sb = StringBuilder()
        ayat.forEach { ayah ->
            sb.append(ayah.text)
            sb.append(" ﴿${ayah.number}﴾ ")
        }
        return sb.toString().trim()
    }

    fun getPageData(pageNumber: Int): MushafPageData {
        val clampedPage = pageNumber.coerceIn(1, 604)
        val exactEntries = exactAyatByPage[clampedPage]
        val juz = exactJuzByPage[clampedPage]
            ?: if (clampedPage <= 1) 1 else ((clampedPage - 2) / 20 + 1).coerceIn(1, 30)
        val hizb = (((juz - 1) * 2) + (if ((clampedPage - 2).coerceAtLeast(0) % 20 >= 10) 2 else 1)).coerceIn(1, 60)

        if (!exactEntries.isNullOrEmpty()) {
            val surahMap = surahs.associateBy { it.id }
            val surahList = exactEntries.mapNotNull { (surahId, ayatOnPage) ->
                val s = surahMap[surahId] ?: return@mapNotNull null
                SurahOnPage(
                    surah = s,
                    isStartingOnThisPage = ayatOnPage.firstOrNull()?.number == 1,
                    ayat = ayatOnPage
                )
            }
            if (surahList.isNotEmpty()) {
                return MushafPageData(
                    pageNumber = clampedPage,
                    surahs = surahList,
                    juz = juz,
                    hizb = hizb
                )
            }
        }

        // Fallback when offline asset has not been loaded yet
        val surahsStartingHere = surahs.filter { it.page == clampedPage }
        val surahList = if (surahsStartingHere.isNotEmpty()) {
            surahsStartingHere.map { s ->
                SurahOnPage(
                    surah = s,
                    isStartingOnThisPage = true,
                    ayat = getAyatForSurah(s.id)
                )
            }
        } else {
            val ongoing = surahs.lastOrNull { it.page < clampedPage } ?: surahs.first()
            listOf(
                SurahOnPage(
                    surah = ongoing,
                    isStartingOnThisPage = false,
                    ayat = getAyatForSurah(ongoing.id)
                )
            )
        }

        return MushafPageData(
            pageNumber = clampedPage,
            surahs = surahList,
            juz = juz,
            hizb = hizb
        )
    }

    fun getSurahForPage(pageNumber: Int): Surah {
        return getPageData(pageNumber).surahs.firstOrNull()?.surah ?: surahs.first()
    }

    /**
     * Returns the exact Medina Mushaf page (1..604) containing [ayahNumber] within [surahId]
     * from the offline dataset, with graceful linear interpolation fallback.
     */
    fun getApproxPageForAyah(surahId: Int, ayahNumber: Int): Int {
        exactPageByAyah[ayahKey(surahId, ayahNumber)]?.let { return it }
        val idx = surahs.indexOfFirst { it.id == surahId }
        if (idx < 0) return 1
        val surah = surahs[idx]
        val startPage = surah.page
        val nextStartPage = if (idx < surahs.lastIndex) surahs[idx + 1].page else 604
        val spanPages = (nextStartPage - startPage).coerceAtLeast(0)
        if (spanPages == 0 || surah.ayahCount <= 1) return startPage
        val clampedAyah = ayahNumber.coerceIn(1, surah.ayahCount)
        val ratio = (clampedAyah - 1).toDouble() / (surah.ayahCount - 1).toDouble()
        return (startPage + (ratio * spanPages).toInt()).coerceIn(startPage, nextStartPage)
    }

    private val arabicDiacriticsRegex = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")

    fun normalizeArabicForSearch(text: String): String {
        return arabicDiacriticsRegex.replace(text, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ٱ', 'ا')
            .replace('ى', 'ي')
            .replace('ة', 'ه')
            .replace('ؤ', 'و')
            .replace('ئ', 'ي')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Full-text diacritic-insensitive search across all 6,236 Quranic Ayat.
     */
    fun searchAyat(query: String, limit: Int = 35): List<QuranAyahSearchResult> {
        val normQuery = normalizeArabicForSearch(query)
        if (normQuery.length < 2) return emptyList()
        val results = ArrayList<QuranAyahSearchResult>(limit.coerceAtMost(40))
        for (surah in surahs) {
            val ayat = getAyatForSurah(surah.id)
            for (ayah in ayat) {
                if (normalizeArabicForSearch(ayah.text).contains(normQuery)) {
                    results.add(
                        QuranAyahSearchResult(
                            surah = surah,
                            ayah = ayah,
                            pageNumber = getApproxPageForAyah(surah.id, ayah.number)
                        )
                    )
                    if (results.size >= limit) return results
                }
            }
        }
        return results
    }
}

data class QuranAyahSearchResult(
    val surah: Surah,
    val ayah: Ayah,
    val pageNumber: Int
)

data class MushafPageData(
    val pageNumber: Int,
    val surahs: List<SurahOnPage>,
    val juz: Int,
    val hizb: Int
)

data class SurahOnPage(
    val surah: Surah,
    val isStartingOnThisPage: Boolean,
    val ayat: List<Ayah>
)
