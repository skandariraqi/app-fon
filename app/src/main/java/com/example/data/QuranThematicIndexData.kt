package com.example.data

data class ThematicAyahRef(
    val surahId: Int,
    val ayahNumber: Int,
    val benefitNote: String
)

data class QuranThemeTopic(
    val id: String,
    val title: String,
    val subtitle: String,
    val iconKey: String,
    val verses: List<ThematicAyahRef>
)

/**
 * Curated Authentic Thematic Quran Index (الفهرس الموضوعي لآيات القرآن الكريم).
 * Every verse text is resolved dynamically from authentic bundled Uthmani QuranData.
 */
object QuranThematicIndexData {

    val topics: List<QuranThemeTopic> = listOf(
        QuranThemeTopic(
            id = "duas",
            title = "الأدعية القرآنية الجامعة",
            subtitle = "أدعية الأنبياء وعباد الرحمن من كتاب الله",
            iconKey = "dua",
            verses = listOf(
                ThematicAyahRef(2, 201, "أكثر دعاء كان يدعو به النبي ﷺ لجمع خيري الدنيا والآخرة"),
                ThematicAyahRef(2, 250, "دعاء الثبات والنصر والصبر عند الشدائد"),
                ThematicAyahRef(2, 286, "دعاء رفع المشقة والمغفرة والرحمة من خواتيم البقرة"),
                ThematicAyahRef(3, 8, "دعاء الثبات على الهداية والنجاة من زيغ القلوب"),
                ThematicAyahRef(3, 193, "دعاء أولي الألباب بطلب المغفرة وحسن الخاتمة"),
                ThematicAyahRef(7, 23, "دعاء آدم وحواء عليهما السلام عند التوبة والإنابة"),
                ThematicAyahRef(14, 40, "دعاء إبراهيم عليه السلام لإقامة الصلاة في الذرية"),
                ThematicAyahRef(17, 24, "دعاء الرحمة للوالدين كما ربيانا صغاراً"),
                ThematicAyahRef(20, 25, "دعاء موسى عليه السلام لشرح الصدر وتيسير الأمر"),
                ThematicAyahRef(21, 87, "دعاء ذي النون عند الكرب — ما دعا به مسلم إلا استُجيب له"),
                ThematicAyahRef(25, 74, "دعاء قرة العين في الأزواج والذرية والإمامة في التقوى")
            )
        ),
        QuranThemeTopic(
            id = "sakeenah",
            title = "آيات السكينة والطمأنينة",
            subtitle = "تثبيت القلوب وشفاء الصدور ورفع الهمّ والقلق",
            iconKey = "peace",
            verses = listOf(
                ThematicAyahRef(13, 28, "طمأنينة القلب الحقيقية بذكر الله تعالى"),
                ThematicAyahRef(9, 40, "معية الله لنبيه في الغار: لا تحزن إن الله معنا"),
                ThematicAyahRef(48, 4, "إنزال السكينة في قلوب المؤمنين ليزدادوا إيماناً"),
                ThematicAyahRef(94, 5, "البشارة المتكررة بأن مع العسر يسراً قريباً"),
                ThematicAyahRef(93, 3, "تسلية القلب المؤمن بأن الله لا يترك عبده الصادق"),
                ThematicAyahRef(2, 152, "شرف ذكر الله لمن يذكره ويشكره"),
                ThematicAyahRef(10, 57, "القرآن موعظة وشفاء لما في الصدور وهدى ورحمة"),
                ThematicAyahRef(39, 53, "أرجى آية في كتاب الله لفتح باب الرجاء وعدم القنوط")
            )
        ),
        QuranThemeTopic(
            id = "sabr",
            title = "الصبر والفرج عند الابتلاء",
            subtitle = "معية الله للصابرين وعظيم أجرهم بغير حساب",
            iconKey = "patience",
            verses = listOf(
                ThematicAyahRef(2, 153, "الاستعانة بالصبر والصلاة ومعية الله للصابرين"),
                ThematicAyahRef(2, 155, "البشرى العظمى للصابرين عند الابتلاء"),
                ThematicAyahRef(2, 156, "كلمة الاسترجاع التي تجلب صلوات الله ورحمته"),
                ThematicAyahRef(3, 200, "وصية الصبر والمصابرة والمرابطة والتقوى"),
                ThematicAyahRef(16, 127, "الصبر بالله وحده وعدم الحزن على مكر الخلق"),
                ThematicAyahRef(39, 10, "أجر الصابرين يوفّى بغير حساب يوم القيامة"),
                ThematicAyahRef(42, 43, "الصبر والغفران من عزم الأمور وعلو الهمة"),
                ThematicAyahRef(103, 3, "التواصي بالحق والتواصي بالصبر سبيل النجاة")
            )
        ),
        QuranThemeTopic(
            id = "rizq",
            title = "الرزق والبركة وتفريج الكروب",
            subtitle = "مفاتيح الرزق الحلال بالتقوى والاستغفار والتوكل",
            iconKey = "rizq",
            verses = listOf(
                ThematicAyahRef(65, 2, "التقوى مفتاح المخرج من كل ضيق"),
                ThematicAyahRef(65, 3, "الرزق من حيث لا يحتسب وكفاية الله للمتوكل"),
                ThematicAyahRef(71, 10, "الاستغفار سبب لنزول الغيث والبركة في المال والولد"),
                ThematicAyahRef(14, 7, "وعد الله بزيادة النعم لمن شكرها"),
                ThematicAyahRef(11, 6, "تكفّل الله برزق كل دابة في الأرض"),
                ThematicAyahRef(51, 58, "الله هو الرزاق ذو القوة المتين"),
                ThematicAyahRef(29, 60, "طمأنة القلب بأن الرزق بيد الله لا بيد الخلق"),
                ThematicAyahRef(34, 39, "الإنفاق في الخير يخلفه الله بخير منه")
            )
        ),
        QuranThemeTopic(
            id = "tawbah",
            title = "التوبة والاستغفار وسعة الرحمة",
            subtitle = "الإنابة إلى الله ومحو السيئات وتبديلها حسنات",
            iconKey = "tawbah",
            verses = listOf(
                ThematicAyahRef(39, 53, "دعوة الله للمسرفين ألا يقنطوا من رحمته الواسعة"),
                ThematicAyahRef(25, 70, "تبديل سيئات التائب الصادق حسنات بفضل الله"),
                ThematicAyahRef(66, 8, "الأمر بالتوبة النصوح التي تكفر السيئات"),
                ThematicAyahRef(4, 110, "من يستغفر الله بعد سوء يجد الله غفوراً رحيماً"),
                ThematicAyahRef(3, 135, "صفة المتقين المسارعة إلى الاستغفار وعدم الإصرار"),
                ThematicAyahRef(11, 114, "إن الحسنات يذهبن السيئات"),
                ThematicAyahRef(2, 222, "محبة الله للتوابين والمتطهرين"),
                ThematicAyahRef(20, 82, "المغفرة لمن تاب وآمن وعمل صالحاً ثم اهتدى")
            )
        ),
        QuranThemeTopic(
            id = "parents_family",
            title = "بر الوالدين وبناء الأسرة",
            subtitle = "الإحسان للأبوين والمودة والرحمة وصلة الأرحام",
            iconKey = "family",
            verses = listOf(
                ThematicAyahRef(17, 23, "قرن الإحسان للوالدين بعبادة الله وحده"),
                ThematicAyahRef(17, 24, "خفض جناح الذل من الرحمة والدعاء للوالدين"),
                ThematicAyahRef(31, 14, "الوصية بالوالدين وحق الأم العظيم في الشكر"),
                ThematicAyahRef(30, 21, "المودة والرحمة والسكن أساس الحياة الزوجية"),
                ThematicAyahRef(46, 15, "دعاء شكر النعمة وإصلاح الذرية عند بلوغ الأشد"),
                ThematicAyahRef(4, 36, "الإحسان للوالدين والأقارب واليتامى والجار"),
                ThematicAyahRef(66, 6, "مسؤولية رعاية الأهل وتوجيههم إلى الخير")
            )
        ),
        QuranThemeTopic(
            id = "akhlaq",
            title = "مكارم الأخلاق وحسن التعامل",
            subtitle = "الصدق والعدل والعفو وكظم الغيظ وترك الغيبة",
            iconKey = "ethics",
            verses = listOf(
                ThematicAyahRef(3, 134, "الإنفاق وكظم الغيظ والعفو عن الناس من صفات المحسنين"),
                ThematicAyahRef(41, 34, "دفع السيئة بالتي هي أحسن يحوّل العداوة إلى مودة"),
                ThematicAyahRef(49, 11, "النهي عن السخرية واللمز والتنابز بالألقاب"),
                ThematicAyahRef(49, 12, "النهي عن سوء الظن والتجسس والغيبة"),
                ThematicAyahRef(16, 90, "آية جامعة لأصول العدل والإحسان ومكارم الأخلاق"),
                ThematicAyahRef(25, 63, "تواضع عباد الرحمن وحلمهم في الخطاب"),
                ThematicAyahRef(31, 18, "وصية لقمان بالتواضع وخفض الصوت وترك الكبر"),
                ThematicAyahRef(68, 4, "شهادة الله لنبيه ﷺ بأنه على خلق عظيم")
            )
        ),
        QuranThemeTopic(
            id = "tawakkul",
            title = "التوكل واليقين بحفظ الله",
            subtitle = "تفويض الأمر لله وحده مع الأخذ بالأسباب",
            iconKey = "trust",
            verses = listOf(
                ThematicAyahRef(3, 173, "حَسْبُنا الله ونِعم الوكيل عند الخوف والأزمات"),
                ThematicAyahRef(9, 51, "اليقين بأن لا يصيبنا إلا ما كتب الله لنا"),
                ThematicAyahRef(3, 159, "العزم والتوكل على الله ومحبته للمتوكلين"),
                ThematicAyahRef(26, 62, "يقين موسى عليه السلام: كلا إن معي ربي سيهدين"),
                ThematicAyahRef(40, 44, "تفويض الأمر إلى الله البصير بالعباد"),
                ThematicAyahRef(64, 11, "هداية قلب المؤمن عند المصائب بإذن الله"),
                ThematicAyahRef(12, 67, "الجمع بين الأخذ بالأسباب والتوكل التام على الله")
            )
        ),
        QuranThemeTopic(
            id = "jannah",
            title = "الجنة ونعيمها ورضا الله",
            subtitle = "تشويق القلوب لدار الكرامة والخلود",
            iconKey = "jannah",
            verses = listOf(
                ThematicAyahRef(3, 133, "المسارعة إلى مغفرة وجنة عرضها السماوات والأرض"),
                ThematicAyahRef(32, 17, "نعيم الجنة الذي لم يخطر على قلب بشر"),
                ThematicAyahRef(9, 72, "رضوان الله الأكبر فوق كل نعيم في جنات عدن"),
                ThematicAyahRef(10, 26, "الحسنى (الجنة) والزيادة (النظر إلى وجه الله الكريم)"),
                ThematicAyahRef(41, 30, "بشرى الملائكة لأهل الاستقامة ألا تخافوا ولا تحزنوا"),
                ThematicAyahRef(76, 20, "سعة الملك والنعيم المقيم لأهل الجنة"),
                ThematicAyahRef(89, 27, "نداء النفس المطمئنة للرجوع إلى ربها راضية مرضية")
            )
        ),
        QuranThemeTopic(
            id = "prophets",
            title = "من قصص الأنبياء والعبر",
            subtitle = "مواقف خالدة في الثبات والدعوة والحكمة",
            iconKey = "prophets",
            verses = listOf(
                ThematicAyahRef(12, 86, "يعقوب عليه السلام يشكو بثه وحزنه إلى الله وحده"),
                ThematicAyahRef(12, 90, "عاقبة التقوى والصبر في قصة يوسف عليه السلام"),
                ThematicAyahRef(21, 69, "نجاة إبراهيم عليه السلام وجعل النار برداً وسلاماً"),
                ThematicAyahRef(21, 83, "أدب أيوب عليه السلام في الدعاء عند طول البلاء"),
                ThematicAyahRef(27, 19, "شكر سليمان عليه السلام لله عند سماع قول النملة"),
                ThematicAyahRef(18, 10, "دعاء فتية الكهف بطلب الرحمة والرشد"),
                ThematicAyahRef(71, 5, "صبر نوح عليه السلام في دعوة قومه ليلاً ونهاراً")
            )
        )
    )

    fun resolveAyahText(ref: ThematicAyahRef): String {
        return QuranData.getAyatForSurah(ref.surahId)
            .find { it.number == ref.ayahNumber }
            ?.text
            ?: ""
    }

    fun resolveSurah(ref: ThematicAyahRef): Surah {
        return QuranData.surahs.find { it.id == ref.surahId } ?: QuranData.surahs.first()
    }
}
