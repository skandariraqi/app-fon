package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.service.LibraryTtsController
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

private data class WorshipGuideStep(
    val title: String,
    val rulingBadge: String,
    val description: String,
    val duaOrDhikr: String = "",
    val tipToAvoid: String = ""
)

private val wuduStepsData = listOf(
    WorshipGuideStep(
        title = "النية والتسمية",
        rulingBadge = "شرط وسنّة",
        description = "تنوي بقلبك رفع الحدث واستباحة الصلاة (ومحل النية القلب دون تلفظ)، ثم تقول «بسم الله» قبل البدء.",
        duaOrDhikr = "بِسْمِ اللَّهِ"
    ),
    WorshipGuideStep(
        title = "غسل الكفين ثلاث مرات",
        rulingBadge = "سنّة مؤكدة",
        description = "تغسل كفيك إلى الرسغين ثلاث مرات مع تخليل الأصابع لإزالة ما قد يعلق بهما، ويُستحب البدء باليد اليمنى."
    ),
    WorshipGuideStep(
        title = "المضمضة والاستنشاق والاستنثار",
        rulingBadge = "واجب / سنّة مؤكدة",
        description = "تأخذ غرفة ماء بيدك اليمنى فتتمضمض ببعضها وتستنشق بالباقي ثم تستنثر باليد اليسرى، وتفعل ذلك ثلاث مرات.",
        tipToAvoid = "لا تبالغ في الاستنشاق إذا كنت صائماً خشية وصول الماء إلى الجوف."
    ),
    WorshipGuideStep(
        title = "غسل الوجه كاملاً ثلاث مرات",
        rulingBadge = "ركن فرض",
        description = "يُغسل الوجه من منابت شعر الرأس المعتاد إلى أسفل الذقن طولاً، ومن شحمة الأذن إلى الأذن عرضاً، مع تخليل اللحية الكثيفة.",
        tipToAvoid = "احرص على وصول الماء إلى جانبي الوجه ومآقي العينين وما تحت الأنف."
    ),
    WorshipGuideStep(
        title = "غسل اليدين إلى المرفقين ثلاث مرات",
        rulingBadge = "ركن فرض",
        description = "تغسل اليد اليمنى من أطراف الأصابع حتى تجاوز المرفق ثلاث مرات، ثم اليد اليسرى كذلك، مع التأكد من وصول الماء لكل جزء.",
        tipToAvoid = "المرفق داخل في الغسل وجوباً؛ ولا تترك بقعاً جافة أسفل الساعد أو تحت الخاتم والساعة."
    ),
    WorshipGuideStep(
        title = "مسح الرأس والأذنين مرة واحدة",
        rulingBadge = "ركن فرض",
        description = "تبلّ يديك بالماء وتمسح بهما جميع الرأس من مقدمه إلى قفاه ثم تردّهما إلى المقدّم، ثم تمسح داخل الأذنين بالسبابتين وظاهرهما بالإبهامين مرة واحدة."
    ),
    WorshipGuideStep(
        title = "غسل الرجلين إلى الكعبين ثلاث مرات",
        rulingBadge = "ركن فرض",
        description = "تغسل الرجل اليمنى إلى ما فوق الكعبين ثلاث مرات مع تخليل ما بين الأصابع بخنصر اليد اليسرى، ثم اليسرى كذلك.",
        tipToAvoid = "احذر ترك العَقِبين (مؤخرة القدم) جافّين؛ فقد قال ﷺ: «ويلٌ للأعقاب من النار»."
    ),
    WorshipGuideStep(
        title = "الدعاء بعد الفراغ من الوضوء",
        rulingBadge = "سنّة عظيمة الأجر",
        description = "تقول الشهادتين ودعاء الوضوء، فمن قاله فُتحت له أبواب الجنة الثمانية يدخل من أيها شاء.",
        duaOrDhikr = "أَشْهَدُ أَنْ لَا إِلَٰهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، وَأَشْهَدُ أَنَّ مُحَمَّدًا عَبْدُهُ وَرَسُولُهُ. اللَّهُمَّ اجْعَلْنِي مِنَ التَّوَّابِينَ وَاجْعَلْنِي مِنَ الْمُتَطَهِّرِينَ."
    ),
    WorshipGuideStep(
        title = "التذكير بنواقض الوضوء",
        rulingBadge = "ضابط فقهي",
        description = "ينتقض الوضوء بكل خارج من السبيلين (بول أو غائط أو ريح)، وبزوال العقل بنوم عميق أو إغماء، وبمس الفرج بشهوة دون حائل، وبأكل لحم الإبل عند جمع من أهل العلم."
    )
)

private val prayerStepsData = listOf(
    WorshipGuideStep(
        title = "استقبال القبلة والنية",
        rulingBadge = "شرط صحة",
        description = "تقف طاهراً ساتراً للعورة مستقبلاً القبلة بخشوع وسكينة، وتنوي بقلبك الصلاة التي تريد أداءها (فرضاً أو نفلاً)."
    ),
    WorshipGuideStep(
        title = "تكبيرة الإحرام والقيام",
        rulingBadge = "ركن فرض",
        description = "ترفع يديك حذو منكبيك أو أذنيك وتقول «الله أكبر»، ثم تضع يدك اليمنى على اليسرى على صدرك ناظراً إلى موضع سجودك.",
        duaOrDhikr = "اللَّهُ أَكْبَرُ"
    ),
    WorshipGuideStep(
        title = "دعاء الاستفتاح وقراءة الفاتحة وسورة",
        rulingBadge = "الفاتحة ركن",
        description = "تقرأ دعاء الاستفتاح سراً، ثم تستعيذ وتبسمل وتقرأ سورة الفاتحة بترتيل وتؤدة وتقول «آمين»، ثم تقرأ ما تيسر من القرآن في الركعتين الأوليين.",
        duaOrDhikr = "سُبْحَانَكَ اللَّهُمَّ وَبِحَمْدِكَ، وَتَبَارَكَ اسْمُكَ، وَتَعَالَىٰ جَدُّكَ، وَلَا إِلَٰهَ غَيْرُكَ."
    ),
    WorshipGuideStep(
        title = "الركوع والاطمئنان فيه",
        rulingBadge = "ركن فرض",
        description = "تكبّر رافعاً يديك وتركع بحيث يستوي ظهرك ورأسك وتقبض بيديك على ركبتيك مفرجاً بين أصابعك، وتسبّح بخشوع ثلاث مرات أو أكثر.",
        duaOrDhikr = "سُبْحَانَ رَبِّيَ الْعَظِيمِ (٣ مرات)",
        tipToAvoid = "لا تنقر الركوع سريعاً؛ فالطمأنينة في كل ركن شرط لصحة الصلاة."
    ),
    WorshipGuideStep(
        title = "الرفع من الركوع والاعتدال",
        rulingBadge = "ركن فرض",
        description = "ترفع رأسك ويديك قائلاً «سمع الله لمن حمده» (للمنفرد والإمام)، وحين تستوي قائماً باطمئنان تحمد الله.",
        duaOrDhikr = "سَمِعَ اللَّهُ لِمَنْ حَمِدَهُ • رَبَّنَا وَلَكَ الْحَمْدُ حَمْدًا كَثِيرًا طَيِّبًا مُبَارَكًا فِيهِ."
    ),
    WorshipGuideStep(
        title = "السجدة الأولى على الأعضاء السبعة",
        rulingBadge = "ركن فرض",
        description = "تكبّر وتخرّ ساجداً على الأعضاء السبعة: الجبهة مع الأنف، والكفين، والركبتين، وأطراف القدمين؛ مع مجافاة الذراعين عن الأرض والجنبين.",
        duaOrDhikr = "سُبْحَانَ رَبِّيَ الْأَعْلَىٰ (٣ مرات)",
        tipToAvoid = "لا تبسط ذراعيك على الأرض كبسط الكلب، ولا ترفع قدميك عن الأرض أثناء السجود."
    ),
    WorshipGuideStep(
        title = "الجلوس بين السجدتين",
        rulingBadge = "ركن فرض",
        description = "ترفع رأسك مكبّراً وتجلس مطمئناً مفترشاً رجلك اليسرى ناصباً اليمنى، ويداك على فخذيك، وتدعو بالمغفرة والرحمة.",
        duaOrDhikr = "رَبِّ اغْفِرْ لِي، رَبِّ اغْفِرْ لِي (أو: اللَّهُمَّ اغْفِرْ لِي وَارْحَمْنِي وَاهْدِنِي وَعَافِنِي وَارْزُقْنِي)."
    ),
    WorshipGuideStep(
        title = "السجدة الثانية ثم القيام للركعة التالية",
        rulingBadge = "ركن فرض",
        description = "تكبّر وتسجد السجدة الثانية تماماً كالأولى وتسبّح «سبحان ربي الأعلى»، ثم تقوم مكبّراً للركعة الثانية وتفعل فيها مثل الأولى."
    ),
    WorshipGuideStep(
        title = "التشهد الأوسط (في الصلاة الثلاثية والرباعية)",
        rulingBadge = "واجب",
        description = "بعد السجدة الثانية من الركعة الثانية تجلس للتشهد الأوسط واضعاً يديك على فخذيك مشيراً بسبابتك اليمنى عند الدعاء والذكر.",
        duaOrDhikr = "التَّحِيَّاتُ لِلَّهِ وَالصَّلَوَاتُ وَالطَّيِّبَاتُ، السَّلَامُ عَلَيْكَ أَيُّهَا النَّبِيُّ وَرَحْمَةُ اللَّهِ وَبَرَكَاتُهُ، السَّلَامُ عَلَيْنَا وَعَلَىٰ عِبَادِ اللَّهِ الصَّالِحِينَ، أَشْهَدُ أَنْ لَا إِلَٰهَ إِلَّا اللَّهُ وَأَشْهَدُ أَنَّ مُحَمَّدًا عَبْدُهُ وَرَسُولُهُ."
    ),
    WorshipGuideStep(
        title = "التشهد الأخير والصلاة الإبراهيمية",
        rulingBadge = "ركن فرض",
        description = "في آخر ركعة من الصلاة تقرأ التحيات كاملة ثم تصلي على النبي ﷺ الصلاة الإبراهيمية، ثم تستعيذ بالله من أربع وتدعو بما شئت قبل السلام.",
        duaOrDhikr = "اللَّهُمَّ صَلِّ عَلَىٰ مُحَمَّدٍ وَعَلَىٰ آلِ مُحَمَّدٍ كَمَا صَلَّيْتَ عَلَىٰ إِبْرَاهِيمَ وَعَلَىٰ آلِ إِبْرَاهِيمَ إِنَّكَ حَمِيدٌ مَجِيدٌ... اللَّهُمَّ إِنِّي أَعُوذُ بِكَ مِنْ عَذَابِ جَهَنَّمَ وَمِنْ عَذَابِ الْقَبْرِ وَمِنْ فِتْنَةِ الْمَحْيَا وَالْمَمَاتِ وَمِنْ شَرِّ فِتْنَةِ الْمَسِيحِ الدَّجَّالِ."
    ),
    WorshipGuideStep(
        title = "التسليم عن اليمين وعن الشمال",
        rulingBadge = "ركن فرض",
        description = "تلتفت برأسك عن يمينك وتقول «السلام عليكم ورحمة الله» ثم عن يسارك مثل ذلك، وبذلك تتم صلاتك وتُشرع لك أذكار ما بعد الصلاة.",
        duaOrDhikr = "السَّلَامُ عَلَيْكُمْ وَرَحْمَةُ اللَّهِ (يميناً وشمالاً) • أَسْتَغْفِرُ اللَّهَ (٣ مرات)، اللَّهُمَّ أَنْتَ السَّلَامُ وَمِنْكَ السَّلَامُ تَبَارَكْتَ يَا ذَا الْجَلَالِ وَالْإِكْرَامِ."
    )
)

@Composable
fun WuduPrayerStepGuideDialog(
    initialTab: Int = 0,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    val ttsState by LibraryTtsController.state.collectAsState()
    val activeSteps = if (selectedTab == 0) wuduStepsData else prayerStepsData

    DisposableEffect(Unit) {
        onDispose {
            if (ttsState.activeItemId?.startsWith("wudu_prayer_step_") == true) {
                LibraryTtsController.stop()
            }
        }
    }

    Dialog(
        onDismissRequest = {
            LibraryTtsController.stop()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.9f)
                .testTag("wudu_prayer_guide_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(
                    color = IslamicGreenPrimary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "دليل الوضوء والصلاة خطوة بخطوة",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 17.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "تعلّم صفة وضوء وصلاة النبي ﷺ بالأدعية والتنبيهات الصوتية",
                                    fontSize = 11.5.sp,
                                    color = Color(0xFFD1FAE5)
                                )
                            }
                            IconButton(
                                onClick = {
                                    LibraryTtsController.stop()
                                    onDismiss()
                                },
                                modifier = Modifier.testTag("wudu_prayer_close_btn")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = Color.White)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0 to "الوضوء الصحيح (${wuduStepsData.size})", 1 to "صفة الصلاة (${prayerStepsData.size})").forEach { (idx, label) ->
                                val selected = selectedTab == idx
                                FilledTonalButton(
                                    onClick = {
                                        LibraryTtsController.stop()
                                        selectedTab = idx
                                    },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = if (selected) Color(0xFFFDE68A) else Color.White.copy(alpha = 0.16f),
                                        contentColor = if (selected) Color(0xFF1A1205) else Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("wudu_prayer_tab_$idx")
                                ) {
                                    Text(label, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                }
                            }
                        }
                    }
                }

                // Steps List
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(activeSteps) { index, step ->
                        val stepTtsId = "wudu_prayer_step_${selectedTab}_$index"
                        val isSpeakingThis = ttsState.activeItemId == stepTtsId && ttsState.isSpeaking

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                1.dp,
                                if (isSpeakingThis) IslamicGoldPrimary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(IslamicGreenPrimary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${index + 1}",
                                                color = Color.White,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.sp
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = step.title,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.5.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = IslamicGreenLight
                                            ) {
                                                Text(
                                                    text = step.rulingBadge,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = IslamicGreenPrimary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            if (isSpeakingThis) {
                                                LibraryTtsController.stop()
                                            } else {
                                                val script = buildString {
                                                    append("الخطوة ${index + 1}: ${step.title}. ")
                                                    append(step.description)
                                                    if (step.duaOrDhikr.isNotBlank()) append(" الذكر المشروع: ${step.duaOrDhikr}.")
                                                    if (step.tipToAvoid.isNotBlank()) append(" تنبيه: ${step.tipToAvoid}")
                                                }
                                                LibraryTtsController.speakRawText(
                                                    context = context,
                                                    itemId = stepTtsId,
                                                    title = step.title,
                                                    text = script
                                                )
                                            }
                                        },
                                        modifier = Modifier.size(42.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isSpeakingThis) Icons.Filled.StopCircle else Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = if (isSpeakingThis) "إيقاف القراءة" else "استمع للخطوة",
                                            tint = if (isSpeakingThis) IslamicGoldDark else IslamicGreenPrimary
                                        )
                                    }
                                }

                                Text(
                                    text = step.description,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                if (step.duaOrDhikr.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = IslamicGoldLight,
                                        border = BorderStroke(0.8.dp, IslamicGoldPrimary.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = step.duaOrDhikr,
                                            fontFamily = AmiriFontFamily,
                                            fontSize = 17.sp,
                                            lineHeight = 28.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGoldDark,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 9.dp)
                                        )
                                    }
                                }

                                if (step.tipToAvoid.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(9.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(
                                                Icons.Filled.WarningAmber,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "تنبيه مهم: ${step.tipToAvoid}",
                                                fontSize = 12.sp,
                                                lineHeight = 18.sp,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
