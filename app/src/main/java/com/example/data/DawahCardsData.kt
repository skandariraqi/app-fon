package com.example.data

data class DawahCard(
    val id: Int,
    val category: String,
    val title: String,
    val text: String,
    val reference: String,
    val bgTheme: String // "emerald", "gold", "midnight", "amber"
) {
    fun toShareableText(): String {
        return """
            ✨ $title ✨
            
            « $text »
            
            📌 $reference
            
            🕊️ تطبيق سَدْف - رفيقك اليومي للذكر والقرآن 🕊️
        """.trimIndent()
    }
}

object DawahCardsData {
    val cards: List<DawahCard> = listOf(
        DawahCard(
            id = 1,
            category = "قرآن كريم",
            title = "بشارة للمؤمنين",
            text = "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ",
            reference = "سورة الرعد: 28",
            bgTheme = "emerald"
        ),
        DawahCard(
            id = 2,
            category = "استغفار ورجاء",
            title = "كنز الاستغفار",
            text = "وَمَا كَانَ اللَّهُ مُعَذِّبَهُمْ وَهُمْ يَسْتَغْفِرُونَ",
            reference = "سورة الأنفال: 33",
            bgTheme = "gold"
        ),
        DawahCard(
            id = 3,
            category = "حديث شريف",
            title = "أحب الأعمال إلى الله",
            text = "أَحَبُّ الأَعْمَالِ إِلَى اللَّهِ أَدْوَمُهَا وَإِنْ قَلَّ",
            reference = "صحيح البخاري ومسلم",
            bgTheme = "midnight"
        ),
        DawahCard(
            id = 4,
            category = "تفاؤل وحسن ظن",
            title = "معية الله ورحمته",
            text = "فَإِنَّ مَعَ الْعُسْرِ يُسْرًا * إِنَّ مَعَ الْعُسْرِ يُسْرًا",
            reference = "سورة الشرح: 5-6",
            bgTheme = "amber"
        ),
        DawahCard(
            id = 5,
            category = "أخلاق المسلم",
            title = "خلق الحبيب ﷺ",
            text = "إِنَّ مِنْ أَحَبِّكُمْ إِلَيَّ وَأَقْرَبِكُمْ مِنِّي مَجْلِسًا يَوْمَ الْقِيَامَةِ أَحَاسِنَكُمْ أَخْلَاقًا",
            reference = "رواه الترمذي",
            bgTheme = "emerald"
        ),
        DawahCard(
            id = 6,
            category = "صلاة وذكر",
            title = "قرة العين",
            text = "وَاسْتَعِينُوا بِالصَّبْرِ وَالصَّلَاةِ ۚ وَإِنَّهَا لَكَبِيرَةٌ إِلَّا عَلَى الْخَاشِعِينَ",
            reference = "سورة البقرة: 45",
            bgTheme = "midnight"
        ),
        DawahCard(
            id = 7,
            category = "دعاء مستجاب",
            title = "القريب المجيب",
            text = "وَإِذَا سَأَلَكَ عِبَادِي عَنِّي فَإِنِّي قَرِيبٌ ۖ أُجِيبُ دَعْوَةَ الدَّاعِ إِذَا دَعَانِ",
            reference = "سورة البقرة: 186",
            bgTheme = "gold"
        ),
        DawahCard(
            id = 8,
            category = "حكمة نبوية",
            title = "نعمتان مغبون فيهما كثير",
            text = "نِعْمَتَانِ مَغْبُونٌ فِيهِمَا كَثِيرٌ مِنَ النَّاسِ: الصِّحَّةُ وَالْفَرَاغُ",
            reference = "رواه البخاري",
            bgTheme = "amber"
        ),
        DawahCard(
            id = 9,
            category = "بر الوالدين",
            title = "جنة الدنيا والآخرة",
            text = "وَاخْفِضْ لَهُمَا جَنَاحَ الذُّلِّ مِنَ الرَّحْمَةِ وَقُل رَّبِّ ارْحَمْهُمَا كَمَا رَبَّيَانِي صَغِيرًا",
            reference = "سورة الإسراء: 24",
            bgTheme = "emerald"
        ),
        DawahCard(
            id = 10,
            category = "تسبيح وتحميد",
            title = "كلمتان خفيفتان",
            text = "كَلِمَتَانِ خَفِيفَتَانِ عَلَى اللِّسَانِ، ثَقِيلَتَانِ فِي الْمِيزَانِ، حَبِيبَتَانِ إِلَى الرَّحْمَنِ: سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ",
            reference = "متفق عليه",
            bgTheme = "gold"
        )
    ) + LibraryBiographiesAndBookletsExpansion.extraDawahCards
}
