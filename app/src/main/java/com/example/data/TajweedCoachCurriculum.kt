package com.example.data

/**
 * A single Quranic practice drill for an interactive Tajweed lesson.
 * Mapped to an exact (surahId, ayahNumber) so EveryAyah plays the exact verse
 * in the chosen Qari's voice.
 */
data class TajweedDrill(
    val id: String,
    val surahId: Int,
    val surahName: String,
    val ayahNumber: Int,
    val ayahText: String,
    val targetPhrase: String,
    val ruleFocusNote: String,
    val expectedTimingHint: String
)

/**
 * A progressive Tajweed lesson in the Interactive Tajweed Coach («المُعلِّم التفاعلي للتجويد»).
 */
data class TajweedCoachLesson(
    val id: String,
    val order: Int,
    val title: String,
    val category: String,
    val linkedTajweedRuleId: String,
    val letters: String,
    val explanation: String,
    val howToPronounce: String,
    val commonMistake: String,
    val drills: List<TajweedDrill>
)

object TajweedCoachCurriculum {

    /**
     * Featured Qaris with verified per-Ayah EveryAyah streams ideal for Tajweed learning.
     * Sheikh Al-Husary is listed first as the gold standard for Tajweed precision.
     */
    val coachReciters: List<Reciter> by lazy {
        val preferredIds = listOf("husr", "minsh", "basit", "afs", "hthfi", "maher")
        preferredIds.mapNotNull { id ->
            QuranData.reciters.find { it.id == id && it.supportsAyahSync }
        }
    }

    val lessons: List<TajweedCoachLesson> = listOf(
        TajweedCoachLesson(
            id = "coach_noon_ithhar",
            order = 1,
            title = "الإظهار الحلقي",
            category = "النون الساكنة والتنوين",
            linkedTajweedRuleId = "noon_ithhar",
            letters = "ء ، هـ ، ع ، ح ، غ ، خ",
            explanation = "إخراج النون الساكنة أو التنوين من مخرجها بوضوح تام دون غنة زائدة ولا سكت إذا جاء بعدها أحد حروف الحلق الستة.",
            howToPronounce = "أَلصق طرف لسانك بلثة الثنايا العليا لنطق نون واضحة سريعة، ثم انتقل فوراً إلى الحرف الحلقي دون تطويل صوت الغنة.",
            commonMistake = "تطويل الغنة في النون أو السكت عليها أو قلقلتها قبل الحرف الحلقي.",
            drills = listOf(
                TajweedDrill(
                    id = "ithhar_1",
                    surahId = 106,
                    surahName = "قريش",
                    ayahNumber = 4,
                    ayahText = "الَّذِي أَطْعَمَهُم مِّن جُوعٍ وَآمَنَهُم مِّنْ خَوْفٍ",
                    targetPhrase = "مِّنْ خَوْفٍ",
                    ruleFocusNote = "نون ساكنة بعدها خاء في (مِنْ خَوْفٍ): أظهر النون بوضوح تام دون غنة زائدة.",
                    expectedTimingHint = "نطق طبيعي واضح للنون دون تطويل"
                ),
                TajweedDrill(
                    id = "ithhar_2",
                    surahId = 1,
                    surahName = "الفاتحة",
                    ayahNumber = 7,
                    ayahText = "صِرَاطَ الَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ الْمَغْضُوبِ عَلَيْهِمْ وَلَا الضَّالِّينَ",
                    targetPhrase = "أَنْعَمْتَ",
                    ruleFocusNote = "نون ساكنة بعدها عين في كلمة واحدة (أَنْعَمْتَ): أظهر النون بلا قلقلة ولا سكت.",
                    expectedTimingHint = "إظهار النون مع الانتقال السلس للعين"
                ),
                TajweedDrill(
                    id = "ithhar_3",
                    surahId = 112,
                    surahName = "الإخلاص",
                    ayahNumber = 4,
                    ayahText = "وَلَمْ يَكُن لَّهُ كُفُوًا أَحَدٌ",
                    targetPhrase = "كُفُوًا أَحَدٌ",
                    ruleFocusNote = "تنوين فتح في (كُفُوًا) بعده همزة في (أَحَدٌ): أظهر التنوين بوضوح.",
                    expectedTimingHint = "إظهار صريح للتنوين قبل الهمزة"
                )
            )
        ),
        TajweedCoachLesson(
            id = "coach_noon_idgham_ghunnah",
            order = 2,
            title = "الإدغام بغنة",
            category = "النون الساكنة والتنوين",
            linkedTajweedRuleId = "noon_idgham",
            letters = "ي ، ن ، م ، و (ينمو)",
            explanation = "إدخال النون الساكنة أو التنوين في الحرف التالي من حروف (ينمو) مع إخراج غنة ظاهرة من الخيشوم مقدارها حركتان.",
            howToPronounce = "أَذب النون الساكنة تماماً في الياء أو الواو أو الميم أو النون، وأبقِ رنين الغنة من الأنف بمقدار حركتين كاملتين.",
            commonMistake = "إدغام النون في الياء أو الواو بسرعة من غير غنة ظاهرة من الخيشوم.",
            drills = listOf(
                TajweedDrill(
                    id = "idgham_g_1",
                    surahId = 99,
                    surahName = "الزلزلة",
                    ayahNumber = 7,
                    ayahText = "فَمَن يَعْمَلْ مِثْقَالَ ذَرَّةٍ خَيْرًا يَرَهُ",
                    targetPhrase = "فَمَن يَعْمَلْ",
                    ruleFocusNote = "إدغام ناقص بغنة في (فَمَن يَعْمَلْ) وفي (خَيْرًا يَرَهُ): أدغم النون والتنوين في الياء بغنة حركتين.",
                    expectedTimingHint = "غنة واضحة حركتان مع الياء"
                ),
                TajweedDrill(
                    id = "idgham_g_2",
                    surahId = 111,
                    surahName = "المسد",
                    ayahNumber = 1,
                    ayahText = "تَبَّتْ يَدَا أَبِي لَهَبٍ وَتَبَّ",
                    targetPhrase = "لَهَبٍ وَتَبَّ",
                    ruleFocusNote = "تنوين كسر في (لَهَبٍ) بعده واو (وَتَبَّ): إدغام ناقص بغنة حركتين من الخيشوم.",
                    expectedTimingHint = "غنة حركتان مع ضم الشفتين للواو"
                ),
                TajweedDrill(
                    id = "idgham_g_3",
                    surahId = 86,
                    surahName = "الطارق",
                    ayahNumber = 10,
                    ayahText = "فَمَا لَهُ مِن قُوَّةٍ وَلَا نَاصِرٍ",
                    targetPhrase = "قُوَّةٍ وَلَا",
                    ruleFocusNote = "تنوين في (قُوَّةٍ) بعده واو (وَلَا): أدغم التنوين في الواو مع غنة حركتين.",
                    expectedTimingHint = "غنة حركتان عند التقاء التنوين بالواو"
                )
            )
        ),
        TajweedCoachLesson(
            id = "coach_noon_idgham_no_ghunnah",
            order = 3,
            title = "الإدغام بغير غنة",
            category = "النون الساكنة والتنوين",
            linkedTajweedRuleId = "noon_idgham",
            letters = "ل ، ر",
            explanation = "إدغام النون الساكنة أو التنوين إدغاماً كاملاً في اللام أو الراء بحيث يصيران حرفاً مشدداً دون أي غنة.",
            howToPronounce = "انتقل مباشرة من الحرف الذي قبل النون إلى لامٍ مشددة أو راءٍ مشددة بلا أي صوت أنفي (غنة).",
            commonMistake = "إبقاء غنة عند اللام أو الراء، أو إظهار النون قبل اللام.",
            drills = listOf(
                TajweedDrill(
                    id = "idgham_ng_1",
                    surahId = 104,
                    surahName = "الهمزة",
                    ayahNumber = 1,
                    ayahText = "وَيْلٌ لِّكُلِّ هُمَزَةٍ لُّمَزَةٍ",
                    targetPhrase = "وَيْلٌ لِّكُلِّ",
                    ruleFocusNote = "تنوين بعده لام في (وَيْلٌ لِّكُلِّ) و(هُمَزَةٍ لُّمَزَةٍ): إدغام كامل بغير غنة بتشديد اللام.",
                    expectedTimingHint = "لام مشددة صافية بدون أي غنة"
                ),
                TajweedDrill(
                    id = "idgham_ng_2",
                    surahId = 112,
                    surahName = "الإخلاص",
                    ayahNumber = 4,
                    ayahText = "وَلَمْ يَكُن لَّهُ كُفُوًا أَحَدٌ",
                    targetPhrase = "يَكُن لَّهُ",
                    ruleFocusNote = "نون ساكنة بعدها لام في (يَكُن لَّهُ): تُقرأ «يَكُلَّهُ» بلام مشددة بلا غنة.",
                    expectedTimingHint = "إدغام تام في اللام دون غنة"
                )
            )
        ),
        TajweedCoachLesson(
            id = "coach_noon_iqlab",
            order = 4,
            title = "الإقلاب (القلب)",
            category = "النون الساكنة والتنوين",
            linkedTajweedRuleId = "noon_iqlab",
            letters = "ب",
            explanation = "قلب النون الساكنة أو التنوين ميماً مخفاة بغنة حركتين عند ملاقاة حرف الباء، وعلامته ميم صغيرة (مـ) في المصحف.",
            howToPronounce = "تلامس الشفتين بلطف عند قلب النون ميماً دون ضغط شديد، مع إخراج غنة حركتين من الخيشوم ثم النطق بالباء.",
            commonMistake = "إظهار النون قبل الباء، أو كزّ الشفتين بشدة أثناء الإقلاب.",
            drills = listOf(
                TajweedDrill(
                    id = "iqlab_1",
                    surahId = 104,
                    surahName = "الهمزة",
                    ayahNumber = 4,
                    ayahText = "كَلَّا ۖ لَيُنبَذَنَّ فِي الْحُطَمَةِ",
                    targetPhrase = "لَيُنبَذَنَّ",
                    ruleFocusNote = "نون ساكنة بعدها باء في كلمة واحدة (لَيُنبَذَنَّ): اقلبها ميماً مخفاة بغنة حركتين.",
                    expectedTimingHint = "غنة حركتان بميم لطيفة قبل الباء"
                ),
                TajweedDrill(
                    id = "iqlab_2",
                    surahId = 98,
                    surahName = "البينة",
                    ayahNumber = 4,
                    ayahText = "وَمَا تَفَرَّقَ الَّذِينَ أُوتُوا الْكِتَابَ إِلَّا مِن بَعْدِ مَا جَاءَتْهُمُ الْبَيِّنَةُ",
                    targetPhrase = "مِن بَعْدِ",
                    ruleFocusNote = "نون ساكنة بعدها باء في (مِن بَعْدِ): تُقلب ميماً مخفاة بغنة حركتين.",
                    expectedTimingHint = "قلب النون ميماً بغنة حركتين"
                )
            )
        ),
        TajweedCoachLesson(
            id = "coach_noon_ikhfa",
            order = 5,
            title = "الإخفاء الحقيقي",
            category = "النون الساكنة والتنوين",
            linkedTajweedRuleId = "noon_ikhfa",
            letters = "ص ذ ث ك ج ش ق س د ط ز ف ت ض ظ",
            explanation = "النطق بالنون الساكنة أو التنوين بحالة متوسطة بين الإظهار والإدغام مع غنة حركتين، وتفخّم الغنة قبل حروف الاستعلاء (ص، ض، ط، ظ، ق) وترقّق قبل الباقي.",
            howToPronounce = "هيّئ لسانك عند مخرج الحرف الذي بعد النون دون إلصاق طرف اللسان باللثة، وأخرج غنة حركتين من الخيشوم.",
            commonMistake = "إلصاق اللسان باللثة فتخرج نوناً مظهَرة، أو ترقيق الغنة قبل القاف والصاد والطاء.",
            drills = listOf(
                TajweedDrill(
                    id = "ikhfa_1",
                    surahId = 97,
                    surahName = "القدر",
                    ayahNumber = 1,
                    ayahText = "إِنَّا أَنزَلْنَاهُ فِي لَيْلَةِ الْقَدْرِ",
                    targetPhrase = "أَنزَلْنَاهُ",
                    ruleFocusNote = "نون ساكنة بعدها زاي في (أَنزَلْنَاهُ): إخفاء حقيقي بغنة مرققة حركتين.",
                    expectedTimingHint = "غنة مرققة حركتان مع تهيئة مخرج الزاي"
                ),
                TajweedDrill(
                    id = "ikhfa_2",
                    surahId = 101,
                    surahName = "القارعة",
                    ayahNumber = 6,
                    ayahText = "فَأَمَّا مَن ثَقُلَتْ مَوَازِينُهُ",
                    targetPhrase = "مَن ثَقُلَتْ",
                    ruleFocusNote = "نون ساكنة بعدها ثاء في (مَن ثَقُلَتْ): إخفاء حقيقي بغنة مرققة حركتين.",
                    expectedTimingHint = "إخفاء النون بغنة مرققة قبل الثاء"
                ),
                TajweedDrill(
                    id = "ikhfa_3",
                    surahId = 103,
                    surahName = "العصر",
                    ayahNumber = 2,
                    ayahText = "إِنَّ الْإِنسَانَ لَفِي خُسْرٍ",
                    targetPhrase = "الْإِنسَانَ",
                    ruleFocusNote = "نون ساكنة بعدها سين في (الْإِنسَانَ): إخفاء حقيقي بغنة مرققة حركتين.",
                    expectedTimingHint = "غنة مرققة حركتان دون إظهار النون"
                )
            )
        ),
        TajweedCoachLesson(
            id = "coach_ghunnah_mushaddad",
            order = 6,
            title = "النون والميم المشددتان (أكمل الغنة)",
            category = "الميم واللامات السواكن",
            linkedTajweedRuleId = "ghunnah_mushaddad",
            letters = "نّ ، مّ",
            explanation = "كل نون مشددة أو ميم مشددة في القرآن يجب إظهار غنتها من الخيشوم بمقدار حركتين كاملتين وصلاً ووقفاً.",
            howToPronounce = "توقّف على النون أو الميم المشددة زمناً لطيفاً بمقدار حركتين مع رنين صافٍ من الأنف قبل فتح الحرف.",
            commonMistake = "المرور السريع على (إِنَّ) و(النَّاسِ) و(عَمَّ) دون إعطائها زمن الغنة.",
            drills = listOf(
                TajweedDrill(
                    id = "ghunnah_1",
                    surahId = 114,
                    surahName = "الناس",
                    ayahNumber = 1,
                    ayahText = "قُلْ أَعُوذُ بِرَبِّ النَّاسِ",
                    targetPhrase = "النَّاسِ",
                    ruleFocusNote = "نون مشددة في (النَّاسِ): غنة أكمل ما تكون بمقدار حركتين كاملتين.",
                    expectedTimingHint = "غنة واضحة حركتان على النون المشددة"
                ),
                TajweedDrill(
                    id = "ghunnah_2",
                    surahId = 78,
                    surahName = "النبأ",
                    ayahNumber = 1,
                    ayahText = "عَمَّ يَتَسَاءَلُونَ",
                    targetPhrase = "عَمَّ",
                    ruleFocusNote = "ميم مشددة في (عَمَّ): أظهر الغنة حركتين كاملتين من الخيشوم.",
                    expectedTimingHint = "غنة حركتان على الميم المشددة"
                )
            )
        ),
        TajweedCoachLesson(
            id = "coach_meem_sakina",
            order = 7,
            title = "أحكام الميم الساكنة (الإخفاء والإدغام الشفوي)",
            category = "الميم واللامات السواكن",
            linkedTajweedRuleId = "meem_sakina",
            letters = "ب (إخفاء شفوي) • م (إدغام مثلين) • الباقي (إظهار شفوي)",
            explanation = "تُخفى الميم الساكنة بغنة حركتين قبل الباء، وتُدغم بغنة حركتين في الميم، وتُظهر بشدة عند الواو والفاء وبقية الحروف.",
            howToPronounce = "قبل الباء أَخفِ الميم بتلامس لطيف للشفتين وغنة حركتين؛ وقبل الميم أدغمها ميماً واحدة مشددة بغنة حركتين.",
            commonMistake = "إخفاء الميم عند الواو أو الفاء (عَلَيْهِمْ وَلَا)، أو ترك الغنة في الإخفاء الشفوي.",
            drills = listOf(
                TajweedDrill(
                    id = "meem_1",
                    surahId = 105,
                    surahName = "الفيل",
                    ayahNumber = 4,
                    ayahText = "تَرْمِيهِم بِحِجَارَةٍ مِّن سِجِّيلٍ",
                    targetPhrase = "تَرْمِيهِم بِحِجَارَةٍ",
                    ruleFocusNote = "ميم ساكنة بعدها باء في (تَرْمِيهِم بِحِجَارَةٍ): إخفاء شفوي بغنة حركتين.",
                    expectedTimingHint = "غنة شفوية حركتان قبل الباء"
                ),
                TajweedDrill(
                    id = "meem_2",
                    surahId = 106,
                    surahName = "قريش",
                    ayahNumber = 4,
                    ayahText = "الَّذِي أَطْعَمَهُم مِّن جُوعٍ وَآمَنَهُم مِّنْ خَوْفٍ",
                    targetPhrase = "أَطْعَمَهُم مِّن",
                    ruleFocusNote = "ميم ساكنة بعدها ميم في (أَطْعَمَهُم مِّن) و(آمَنَهُم مِّنْ): إدغام متماثلين بغنة حركتين.",
                    expectedTimingHint = "ميم مشددة بغنة حركتين"
                )
            )
        ),
        TajweedCoachLesson(
            id = "coach_qalqalah",
            order = 8,
            title = "القلقلة (صغرى وكبرى)",
            category = "المخارج والصفات",
            linkedTajweedRuleId = "sifat_and_qalqalah",
            letters = "ق ، ط ، ب ، ج ، د (قطب جد)",
            explanation = "اضطراب الحرف الساكن من حروف (قطب جد) في مخرجه حتى يُسمع له نبرة قوية واضحة، وتكون صغرى وسط الكلام وكبرى عند الوقف.",
            howToPronounce = "اقطع الصوت في مخرج الحرف الساكن ثم أطلقه بنبرة واضحة متزنة دون إمالتها إلى فتحة أو كسرة أو ضمة.",
            commonMistake = "ترك القلقلة فينكتم الحرف، أو إمالة القلقلة إلى الفتح مثل (قُلْ أَعُوذُ بِرَبِّ الْفَلَقَ).",
            drills = listOf(
                TajweedDrill(
                    id = "qalqalah_1",
                    surahId = 113,
                    surahName = "الفلق",
                    ayahNumber = 1,
                    ayahText = "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ",
                    targetPhrase = "الْفَلَقِ",
                    ruleFocusNote = "الوقف على القاف في (الْفَلَقْ): قلقلة كبرى قوية وواضحة دون إمالة لحركة.",
                    expectedTimingHint = "نبرة قلقلة كبرى واضحة على القاف الموقوف عليها"
                ),
                TajweedDrill(
                    id = "qalqalah_2",
                    surahId = 112,
                    surahName = "الإخلاص",
                    ayahNumber = 3,
                    ayahText = "لَمْ يَلِدْ وَلَمْ يُولَدْ",
                    targetPhrase = "يَلِدْ وَلَمْ يُولَدْ",
                    ruleFocusNote = "(يَلِدْ) قلقلة صغرى وسط الآية، و(يُولَدْ) قلقلة كبرى عند الوقف على الدال.",
                    expectedTimingHint = "قلقلة صغرى للدال الأولى وكبرى للدال الثانية"
                ),
                TajweedDrill(
                    id = "qalqalah_3",
                    surahId = 111,
                    surahName = "المسد",
                    ayahNumber = 1,
                    ayahText = "تَبَّتْ يَدَا أَبِي لَهَبٍ وَتَبَّ",
                    targetPhrase = "وَتَبَّ",
                    ruleFocusNote = "الوقف على الباء المشددة في (وَتَبَّ): قلقلة كبرى مشددة (أعلى مراتب القلقلة).",
                    expectedTimingHint = "نبرة قلقلة قوية بعد تشديد الباء"
                )
            )
        ),
        TajweedCoachLesson(
            id = "coach_madd_hamz",
            order = 9,
            title = "المد الواجب المتصل والمنفصل (٤–٥ حركات)",
            category = "أحكام المدود",
            linkedTajweedRuleId = "madd_muttasil_munfasil",
            letters = "ا ، و ، ي المدية + الهمزة (ء)",
            explanation = "إطالة صوت حرف المد ٤ أو ٥ حركات عند ملاقاة الهمزة؛ فإن اجتمعا في كلمة فهو متصل واجب، وإن انفصلا في كلمتين فهو منفصل جائز.",
            howToPronounce = "اشبع صوت الألف أو الواو أو الياء بانتظام بمقدار ٤ حركات قبل النطق بالهمزة بوضوح دون تقطيع الصوت.",
            commonMistake = "قصر المد المتصل إلى حركتين فقط مثل المد الطبيعي.",
            drills = listOf(
                TajweedDrill(
                    id = "madd_h_1",
                    surahId = 110,
                    surahName = "النصر",
                    ayahNumber = 1,
                    ayahText = "إِذَا جَاءَ نَصْرُ اللَّهِ وَالْفَتْحُ",
                    targetPhrase = "جَاءَ",
                    ruleFocusNote = "مد واجب متصل في (جَاءَ): أطل الألف ٤ أو ٥ حركات متواصلة قبل الهمزة.",
                    expectedTimingHint = "زمن المد ٤ إلى ٥ حركات كاملة"
                ),
                TajweedDrill(
                    id = "madd_h_2",
                    surahId = 108,
                    surahName = "الكوثر",
                    ayahNumber = 1,
                    ayahText = "إِنَّا أَعْطَيْنَاكَ الْكَوْثَرَ",
                    targetPhrase = "إِنَّا أَعْطَيْنَاكَ",
                    ruleFocusNote = "غنة نون مشددة ثم مد جائز منفصل ٤ أو ٥ حركات بين (إِنَّا) و(أَعْطَيْنَاكَ).",
                    expectedTimingHint = "مد منفصل ٤ إلى ٥ حركات"
                )
            )
        ),
        TajweedCoachLesson(
            id = "coach_madd_lazim",
            order = 10,
            title = "المد اللازم الكلمي المثقل (٦ حركات)",
            category = "أحكام المدود",
            linkedTajweedRuleId = "madd_lazim",
            letters = "حرف مد + حرف مشدد في كلمة واحدة",
            explanation = "أقوى المدود على الإطلاق؛ يمد ٦ حركات كاملة لزوماً إذا جاء بعد حرف المد سكون أصلي مشدد.",
            howToPronounce = "أطل الألف ٦ حركات كاملة متوازنة مع تفخيم الألف بعد الضاد، ثم شدّد اللام بوضوح دون اختلاس.",
            commonMistake = "تقصير المد عن ٦ حركات في (وَلَا الضَّالِّينَ) أو تخفيف اللام المشددة.",
            drills = listOf(
                TajweedDrill(
                    id = "madd_l_1",
                    surahId = 1,
                    surahName = "الفاتحة",
                    ayahNumber = 7,
                    ayahText = "صِرَاطَ الَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ الْمَغْضُوبِ عَلَيْهِمْ وَلَا الضَّالِّينَ",
                    targetPhrase = "الضَّالِّينَ",
                    ruleFocusNote = "مد لازم كلمي مثقل في (الضَّالِّينَ): أطل المد ٦ حركات كاملة ثم شدد اللام.",
                    expectedTimingHint = "مد طويل ٦ حركات كاملة ثم تشديد اللام"
                ),
                TajweedDrill(
                    id = "madd_l_2",
                    surahId = 69,
                    surahName = "الحاقة",
                    ayahNumber = 1,
                    ayahText = "الْحَاقَّةُ",
                    targetPhrase = "الْحَاقَّةُ",
                    ruleFocusNote = "مد لازم كلمي مثقل في (الْحَاقَّةُ): أطل الألف ٦ حركات ثم شدد القاف.",
                    expectedTimingHint = "٦ حركات مد ثم قاف مشددة"
                )
            )
        ),
        TajweedCoachLesson(
            id = "coach_tafkhim_lam_raa",
            order = 11,
            title = "تفخيم وترقيق لام لفظ الجلالة والراء",
            category = "الراء والتفخيم والترقيق",
            linkedTajweedRuleId = "tafkhim_raa_lam",
            letters = "لام (اللَّه) • الراء (ر)",
            explanation = "تفخم لام لفظ الجلالة إذا سُبقت بفتح أو ضم (هُوَ اللَّهُ) وترقّق إذا سُبقت بكسر (بِسْمِ اللَّهِ)، والراء تفخم مفتوحة ومضمومة وترقق مكسورة.",
            howToPronounce = "امْلأ فمك بتفخيم اللام في (هُوَ اللَّهُ)، ونحّفها وابتسم قليلاً عند ترقيقها في (بِسْمِ اللَّهِ).",
            commonMistake = "تفخيم اللام في (بِسْمِ اللَّهِ) أو ترقيقها في (قُلْ هُوَ اللَّهُ).",
            drills = listOf(
                TajweedDrill(
                    id = "tafkhim_1",
                    surahId = 1,
                    surahName = "الفاتحة",
                    ayahNumber = 1,
                    ayahText = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                    targetPhrase = "بِسْمِ اللَّهِ الرَّحْمَٰنِ",
                    ruleFocusNote = "رقّق لام (بِسْمِ اللَّهِ) لأن قبلها كسر، وفخّم الراء المفتوحة في (الرَّحْمَٰنِ الرَّحِيمِ).",
                    expectedTimingHint = "ترقيق لام الجلالة + تفخيم الراء المفتوحة"
                ),
                TajweedDrill(
                    id = "tafkhim_2",
                    surahId = 112,
                    surahName = "الإخلاص",
                    ayahNumber = 1,
                    ayahText = "قُلْ هُوَ اللَّهُ أَحَدٌ",
                    targetPhrase = "هُوَ اللَّهُ",
                    ruleFocusNote = "فخّم لام لفظ الجلالة في (هُوَ اللَّهُ) لأنها سُبقت بفتحة، مع إظهار لام الفعل في (قُلْ هُوَ).",
                    expectedTimingHint = "تفخيم واضح للام لفظ الجلالة"
                )
            )
        ),
        TajweedCoachLesson(
            id = "coach_lam_shams_qamar",
            order = 12,
            title = "اللام الشمسية والقمرية",
            category = "الميم واللامات السواكن",
            linkedTajweedRuleId = "lamat_sakinah",
            letters = "القمرية: ابغ حجك وخف عقيمه • الشمسية: باقي الحروف",
            explanation = "اللام القمرية تُظهر بوضوح وسكون ظاهر (الْقَمَرِ)، أما اللام الشمسية فتُدغم تماماً في الحرف المشدد بعدها (وَالشَّمْسِ).",
            howToPronounce = "في (وَالشَّمْسِ) انتقل من الواو إلى الشين المشددة مباشرة؛ وفي (وَالْقَمَرِ) أظهر اللام الساكنة بلا قلقلة.",
            commonMistake = "قلقلة اللام القمرية الساكنة أو التوقف عليها.",
            drills = listOf(
                TajweedDrill(
                    id = "lam_1",
                    surahId = 91,
                    surahName = "الشمس",
                    ayahNumber = 1,
                    ayahText = "وَالشَّمْسِ وَضُحَاهَا",
                    targetPhrase = "وَالشَّمْسِ",
                    ruleFocusNote = "لام شمسية مدغمة في الشين (وَالشَّمْسِ): لا تُنطق اللام وتُشدد الشين بصفة التفشي.",
                    expectedTimingHint = "إدغام تام في الشين المشددة"
                ),
                TajweedDrill(
                    id = "lam_2",
                    surahId = 91,
                    surahName = "الشمس",
                    ayahNumber = 2,
                    ayahText = "وَالْقَمَرِ إِذَا تَلَاهَا",
                    targetPhrase = "وَالْقَمَرِ",
                    ruleFocusNote = "لام قمرية مظهرة في (وَالْقَمَرِ): أظهر اللام الساكنة بوضوح دون قلقلة.",
                    expectedTimingHint = "إظهار صافٍ للام القمرية"
                )
            )
        )
    )

    fun findLessonIndexForRuleId(tajweedRuleId: String?): Int {
        if (tajweedRuleId.isNullOrBlank()) return 0
        val idx = lessons.indexOfFirst { it.linkedTajweedRuleId == tajweedRuleId || it.id == tajweedRuleId }
        return if (idx >= 0) idx else 0
    }
}
