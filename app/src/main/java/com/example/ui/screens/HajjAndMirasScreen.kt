package com.example.ui.screens

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.MirasCalculatorEngine
import com.example.service.MirasInput
import com.example.service.UserPreferencesRepository
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import java.util.Locale

private data class ManasikStep(
    val title: String,
    val type: String,
    val detail: String,
    val dua: String
)

private val umrahAndHajjSteps = listOf(
    ManasikStep(
        "1. الإحرام من الميقات",
        "ركن للعمرة والحج",
        "الاغتسال والتطيب في البدن ولبس ملابس الإحرام للرجل (إزار ورداء أبيضين)، والنية بالقلب: «لبيك اللهم عمرة» أو «لبيك اللهم حجاً»، ثم الإكثار من التلبية.",
        "لَبَّيْكَ اللَّهُمَّ لَبَّيْكَ، لَبَّيْكَ لَا شَرِيكَ لَكَ لَبَّيْكَ، إِنَّ الْحَمْدَ وَالنِّعْمَةَ لَكَ وَالْمُلْكَ، لَا شَرِيكَ لَكَ"
    ),
    ManasikStep(
        "2. الطواف حول الكعبة (7 أشواط)",
        "ركن للعمرة والحج",
        "تبدأ من الحجر الأسود فتجعله عن يسارك وتطوف 7 أشواط كاملة، مع الاضطباع والرمل للرجال في الأشواط الثلاثة الأولى في طواف القدوم، وصلاة ركعتين خلف مقام إبراهيم بعد الانتهاء.",
        "بين الركن اليماني والحجر الأسود: ﴿رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ﴾"
    ),
    ManasikStep(
        "3. السعي بين الصفا والمروة (7 أشواط)",
        "ركن للعمرة والحج",
        "تبدأ بالصفا متجهاً للقبلة وتقرأ آية الصفا، ثم تسعى إلى المروة (شوط) ومن المروة إلى الصفا (شوط ثانٍ) حتى تتم 7 أشواط تنتهي عند المروة، مع الهرولة للرجال بين العلمين الأخضرين.",
        "لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ، أَنْجَزَ وَعْدَهُ، وَنَصَرَ عَبْدَهُ، وَهَزَمَ الْأَحْزَابَ وَحْدَهُ"
    ),
    ManasikStep(
        "4. الحلق أو التقصير",
        "واجب — به تتحلل العمرة",
        "يحلق الرجل رأسه (وهو أفضل) أو يقصّر من جميع شعره، وتقصّر المرأة قدر أنملة من أطراف شعرها، وبذلك تتم العمرة بحمد الله.",
        "اللهم اغفر للمحلقين والمقصرين وتقبّل منا إنك أنت السميع العليم"
    ),
    ManasikStep(
        "5. يوم التروية (8 ذي الحجة) والمبيت بمنى",
        "سنة للحاج",
        "يحرم الحاج المتمتع صباح الثامن من ذي الحجة ويتوجه إلى منى ويصلي بها الظهر والعصر والمغرب والعشاء والفجر قصراً بلا جمع.",
        "لبيك اللهم حجاً، اللهم اجعله حجاً مبروراً وسعياً مشكوراً وذنباً مغفوراً"
    ),
    ManasikStep(
        "6. الوقوف بعرفة (9 ذي الحجة)",
        "أعظم أركان الحج",
        "يتوجه الحجاج بعد شروق الشمس إلى عرفة ويصلون الظهر والعصر جمعاً وقصراً بأذان وإقامتين، ويتفرغون للدعاء والذكر حتى غروب الشمس.",
        "خير الدعاء دعاء يوم عرفة: لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ"
    ),
    ManasikStep(
        "7. المبيت بمزدلفة ورمي الجمرات والنحر وطواف الإفاضة",
        "واجبات وأركان أيام النحر والتشريق",
        "بعد غروب شمس عرفة ينفر الحجاج إلى مزدلفة بسكينة ويصلون المغرب والعشاء جمعاً، ثم يوم العيد يرمون جمرة العقبة بـ 7 حصيات وينحرون الهدي ويحلقون ويطوفون طواف الإفاضة، ثم يبيتون بمنى أيام التشريق لرمي الجمرات الثلاث ثم طواف الوداع.",
        "عند كل حصاة: «الله أكبر»، اللهم اجعله حجاً مبروراً وذنباً مغفوراً"
    )
)

private val roundDuas = listOf(
    "الشوط 1: اللهم إني أسألك العفو والعافية والمعافاة الدائمة في الدين والدنيا والآخرة.",
    "الشوط 2: ربنا آتنا في الدنيا حسنة وفي الآخرة حسنة وقنا عذاب النار.",
    "الشوط 3: اللهم اغفر لي ولوالدي وللمؤمنين والمؤمنات والمسلمين والمسلمات.",
    "الشوط 4: يا مقلب القلوب ثبّت قلبي على دينك، ويا مصرّف القلوب صرّف قلبي على طاعتك.",
    "الشوط 5: اللهم إنك عفو تحب العفو فاعف عني، وتقبّل طاعتي واكتب لي القبول.",
    "الشوط 6: اللهم ارزقني رزقاً حلالاً طيباً مباركاً فيه، واكفني بحلالك عن حرامك.",
    "الشوط 7: اللهم اختم لي بخير، واجعل خير أعمالي خواتيمها وخير أيامي يوم ألقاك."
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HajjAndMirasScreen(
    initialTab: Int = 0,
    userPrefs: UserPreferencesRepository? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (selectedTab == 0) "دليل مناسك الحج والعمرة" else "حاسبة الميراث الشرعي الميسّرة",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("hajj_miras_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = IslamicGreenPrimary
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("الحج والعمرة والطواف", fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp) },
                    modifier = Modifier.testTag("tab_hajj_umrah")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("حاسبة الميراث", fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp) },
                    modifier = Modifier.testTag("tab_miras_calc")
                )
            }

            if (selectedTab == 0) {
                HajjUmrahGuideTab(userPrefs = userPrefs)
            } else {
                MirasCalculatorTab()
            }
        }
    }
}

@Composable
private fun HajjUmrahGuideTab(userPrefs: UserPreferencesRepository? = null) {
    val context = LocalContext.current
    val settingsState = userPrefs?.settings?.collectAsState()
    var localModeIsTawaf by rememberSaveable { mutableStateOf(true) }
    var localTawafRound by rememberSaveable { mutableIntStateOf(0) }
    var localSaiRound by rememberSaveable { mutableIntStateOf(0) }

    val modeIsTawaf = settingsState?.value?.hajjModeIsTawaf ?: localModeIsTawaf
    val currentRound = if (modeIsTawaf) {
        settingsState?.value?.hajjTawafRound ?: localTawafRound
    } else {
        settingsState?.value?.hajjSaiRound ?: localSaiRound
    }

    fun selectMode(isTawaf: Boolean) {
        if (userPrefs != null) {
            userPrefs.setHajjModeIsTawaf(isTawaf)
        } else {
            localModeIsTawaf = isTawaf
        }
    }

    fun updateCurrentRound(nextRound: Int) {
        val clamped = nextRound.coerceIn(0, 7)
        if (userPrefs != null) {
            userPrefs.setHajjRound(modeIsTawaf, clamped)
        } else if (modeIsTawaf) {
            localTawafRound = clamped
        } else {
            localSaiRound = clamped
        }
    }

    fun vibratePulse(strong: Boolean = false) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(if (strong) 120L else 45L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(if (strong) 120L else 45L)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
    ) {
        // Interactive 7-Round Tawaf & Sa'i Counter
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Color(0xFF0A3D2C), IslamicGreenPrimary, Color(0xFF14532D))))
                        .padding(16.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val chipColors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.White.copy(alpha = 0.14f),
                                labelColor = Color.White,
                                selectedContainerColor = IslamicGoldPrimary,
                                selectedLabelColor = Color(0xFF0A2419)
                            )
                            val chipBorder = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = false,
                                borderColor = Color.White.copy(alpha = 0.45f),
                                selectedBorderColor = Color(0xFFFDE68A)
                            )
                            FilterChip(
                                selected = modeIsTawaf,
                                onClick = { selectMode(true) },
                                label = { Text("عدّاد الطواف (7)", fontWeight = FontWeight.Bold) },
                                colors = chipColors,
                                border = chipBorder
                            )
                            FilterChip(
                                selected = !modeIsTawaf,
                                onClick = { selectMode(false) },
                                label = { Text("عدّاد السعي (7)", fontWeight = FontWeight.Bold) },
                                colors = chipColors,
                                border = chipBorder
                            )
                        }

                        // Circular tap button
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .clip(CircleShape)
                                .background(IslamicGoldPrimary.copy(alpha = 0.25f))
                                .clickable {
                                    if (currentRound < 7) {
                                        val next = currentRound + 1
                                        updateCurrentRound(next)
                                        vibratePulse(strong = next == 7)
                                    }
                                }
                                .testTag("tawaf_round_increment_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$currentRound / 7",
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFFDE68A)
                                )
                                Text(
                                    text = if (currentRound >= 7) "اكتمل ✓" else "اضغط بعد كل شوط",
                                    fontSize = 11.sp,
                                    color = Color.White
                                )
                            }
                        }

                        // 7 dots
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (1..7).forEach { idx ->
                                Box(
                                    modifier = Modifier
                                        .size(if (idx == currentRound) 16.dp else 11.dp)
                                        .clip(CircleShape)
                                        .background(if (idx <= currentRound) Color(0xFFFDE68A) else Color.White.copy(alpha = 0.25f))
                                )
                            }
                        }

                        val activeDua = roundDuas[(currentRound.coerceIn(1, 7) - 1)]
                        Surface(
                            color = Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = activeDua,
                                color = Color.White,
                                fontFamily = AmiriFontFamily,
                                fontSize = 14.5.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 22.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }

                        if (currentRound > 0) {
                            TextButton(onClick = { updateCurrentRound(0) }) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("تصفير العدّاد", color = Color(0xFFFDE68A), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("خطوات المناسك والأدعية المأثورة", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = IslamicGreenPrimary)
        }

        itemsIndexed(umrahAndHajjSteps) { _, step ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(step.title, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = IslamicGreenPrimary, modifier = Modifier.weight(1f))
                        Surface(color = IslamicGoldLight, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = step.type,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGoldDark,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(step.detail, fontSize = 12.5.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Surface(
                        color = IslamicGreenLight.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = step.dua,
                            fontFamily = AmiriFontFamily,
                            fontSize = 14.sp,
                            color = IslamicGreenPrimary,
                            lineHeight = 22.sp,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MirasCalculatorTab() {
    var estateText by remember { mutableStateOf("120000") }
    var deceasedIsMale by remember { mutableStateOf(true) }
    var hasSpouse by remember { mutableStateOf(true) }
    var hasFather by remember { mutableStateOf(false) }
    var hasMother by remember { mutableStateOf(true) }
    var sonsCount by remember { mutableIntStateOf(1) }
    var daughtersCount by remember { mutableIntStateOf(2) }

    val estateAmount = estateText.toDoubleOrNull() ?: 0.0
    val result = remember(estateAmount, deceasedIsMale, hasSpouse, hasFather, hasMother, sonsCount, daughtersCount) {
        MirasCalculatorEngine.calculate(
            MirasInput(
                netEstateAmount = estateAmount,
                deceasedIsMale = deceasedIsMale,
                hasSpouse = hasSpouse,
                hasFather = hasFather,
                hasMother = hasMother,
                sonsCount = sonsCount,
                daughtersCount = daughtersCount
            )
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("بيانات التركة والورثة الأساسيين", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = IslamicGreenPrimary)

                    OutlinedTextField(
                        value = estateText,
                        onValueChange = { estateText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("صافي قيمة التركة (بعد الديون وتكاليف التجهيز والوصية)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("miras_estate_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = deceasedIsMale,
                            onClick = { deceasedIsMale = true },
                            label = { Text("المتوفى: ذكر", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = !deceasedIsMale,
                            onClick = { deceasedIsMale = false },
                            label = { Text("المتوفاة: أنثى", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = hasSpouse,
                            onClick = { hasSpouse = !hasSpouse },
                            label = { Text(if (deceasedIsMale) "الزوجة" else "الزوج") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = hasFather,
                            onClick = { hasFather = !hasFather },
                            label = { Text("الأب") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = hasMother,
                            onClick = { hasMother = !hasMother },
                            label = { Text("الأم") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeirStepper("الأبناء (ذكور)", sonsCount, { sonsCount = (sonsCount - 1).coerceAtLeast(0) }, { sonsCount = (sonsCount + 1).coerceAtMost(20) }, Modifier.weight(1f))
                        HeirStepper("البنات (إناث)", daughtersCount, { daughtersCount = (daughtersCount - 1).coerceAtLeast(0) }, { daughtersCount = (daughtersCount + 1).coerceAtMost(20) }, Modifier.weight(1f))
                    }
                }
            }
        }

        // Breakdown results
        if (result.shares.isNotEmpty()) {
            item {
                Text("توزيع الأنصبة الشرعية", fontWeight = FontWeight.Bold, fontSize = 15.5.sp, color = IslamicGreenPrimary)
            }
            itemsIndexed(result.shares) { _, share ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(share.heirLabel, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(share.fractionLabel, fontSize = 12.sp, color = IslamicGoldDark, fontWeight = FontWeight.SemiBold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = String.format(Locale.US, "%,.2f", share.totalAmount),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = IslamicGreenPrimary
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1f%% من التركة", share.totalPercent),
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (share.count > 1) {
                            Text(
                                text = "نصيب الفرد الواحد: ${String.format(Locale.US, "%,.2f", share.perPersonAmount)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGreenPrimary
                            )
                        }
                        Text(share.basisNote, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Adjustment & Scholarly Disclaimer Note
        item {
            Surface(
                color = IslamicGoldLight.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(result.adjustmentNote, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = IslamicGoldDark)
                    Text(
                        text = "تنبيه شرعي: هذه الحاسبة استرشادية للحالات الأساسية (الزوجين والأبوين والأولاد). عند وجود ورثة آخرين كالإخوة أو الأجداد أو الوصية الواجبة، يُرجى مراجعة جهة الإفتاء أو القاضي الشرعي.",
                        fontSize = 11.5.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun HeirStepper(
    label: String,
    value: Int,
    onDec: () -> Unit,
    onInc: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(onClick = onDec, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.RemoveCircleOutline, contentDescription = "نقص")
                }
                Text("$value", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = IslamicGreenPrimary)
                IconButton(onClick = onInc, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.AddCircleOutline, contentDescription = "زيادة", tint = IslamicGreenPrimary)
                }
            }
        }
    }
}
