package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.HijriSeasonsCalendar
import com.example.service.NisabBasis
import com.example.service.SacredSeasonItem
import com.example.service.ZakatCalculationInput
import com.example.service.ZakatCalculatorEngine
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZakatAndSeasonsScreen(
    initialTab: Int = 0,
    onBack: () -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    // Zakat Calculator Inputs
    var cashStr by remember { mutableStateOf("") }
    var gold24Str by remember { mutableStateOf("") }
    var gold21Str by remember { mutableStateOf("") }
    var gold18Str by remember { mutableStateOf("") }
    var silverStr by remember { mutableStateOf("") }
    var tradeStr by remember { mutableStateOf("") }
    var debtStr by remember { mutableStateOf("") }
    var goldPriceStr by remember { mutableStateOf("85") }
    var silverPriceStr by remember { mutableStateOf("1.0") }
    var nisabBasis by remember { mutableStateOf(NisabBasis.GOLD_85G) }

    val zakatResult = remember(
        cashStr, gold24Str, gold21Str, gold18Str, silverStr,
        tradeStr, debtStr, goldPriceStr, silverPriceStr, nisabBasis
    ) {
        ZakatCalculatorEngine.calculate(
            ZakatCalculationInput(
                cashAndBankSavings = cashStr.toDoubleOrNull() ?: 0.0,
                gold24Grams = gold24Str.toDoubleOrNull() ?: 0.0,
                gold21Grams = gold21Str.toDoubleOrNull() ?: 0.0,
                gold18Grams = gold18Str.toDoubleOrNull() ?: 0.0,
                silverGrams = silverStr.toDoubleOrNull() ?: 0.0,
                tradeInventoryValue = tradeStr.toDoubleOrNull() ?: 0.0,
                deductibleDebts = debtStr.toDoubleOrNull() ?: 0.0,
                gold24PricePerGram = goldPriceStr.toDoubleOrNull() ?: 85.0,
                silverPricePerGram = silverPriceStr.toDoubleOrNull() ?: 1.0,
                nisabBasis = nisabBasis
            )
        )
    }

    val hijriSummary = remember { HijriSeasonsCalendar.resolveSummary() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("الزكاة ومواسم الطاعات", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            hijriSummary.fullHijriFormatted,
                            fontSize = 11.5.sp,
                            color = IslamicGoldDark,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("zakat_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = IslamicGreenPrimary
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("حاسبة الزكاة الشرعية", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                    modifier = Modifier.testTag("zakat_tab_calc")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("مواسم الطاعات والهجري", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                    modifier = Modifier.testTag("zakat_tab_seasons")
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Live Zakat Result Banner
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.horizontalGradient(
                                            if (zakatResult.isZakatDue) listOf(IslamicGreenPrimary, Color(0xFF0A3823))
                                            else listOf(Color(0xFF334155), Color(0xFF1E293B))
                                        )
                                    )
                                    .padding(16.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = if (zakatResult.isZakatDue) "تجب عليك الزكاة (إذا حال عليها الحول الهجري)"
                                        else "المبلغ الصافي دون النصاب الشرعي حالياً",
                                        color = Color(0xFFFDE68A),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "الزكاة الواجبة (2.5%): ${formatMoney(zakatResult.zakatAmount)}",
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 21.sp,
                                        modifier = Modifier.testTag("zakat_result_amount")
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "صافي المال الزكوي: ${formatMoney(zakatResult.netZakatableWealth)}",
                                            color = Color.White.copy(alpha = 0.85f),
                                            fontSize = 11.5.sp
                                        )
                                        Text(
                                            text = "النصاب: ${formatMoney(zakatResult.nisabThreshold)}",
                                            color = Color(0xFFFDE68A),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Nisab Basis Selector + Gold/Silver Price per gram
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("معيار النصاب وسعر الغرام (بعملتك المحلية):", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    NisabBasis.entries.forEach { basis ->
                                        FilterChip(
                                            selected = nisabBasis == basis,
                                            onClick = { nisabBasis = basis },
                                            label = { Text(if (basis == NisabBasis.GOLD_85G) "الذهب (85غ)" else "الفضة (595غ)", fontSize = 12.sp) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ZakatNumberField("سعر غرام ذهب 24", goldPriceStr, { goldPriceStr = it }, Modifier.weight(1f))
                                    ZakatNumberField("سعر غرام الفضة", silverPriceStr, { silverPriceStr = it }, Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // Assets & Debts Input Card
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("الأموال والأصول التي حال عليها الحول:", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = IslamicGreenPrimary)
                                ZakatNumberField("النقد والمدخرات البنكية", cashStr, { cashStr = it }, Modifier.fillMaxWidth().testTag("zakat_cash_input"))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ZakatNumberField("ذهب 24 (غرام)", gold24Str, { gold24Str = it }, Modifier.weight(1f))
                                    ZakatNumberField("ذهب 21 (غرام)", gold21Str, { gold21Str = it }, Modifier.weight(1f))
                                    ZakatNumberField("ذهب 18 (غرام)", gold18Str, { gold18Str = it }, Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ZakatNumberField("الفضة (غرام)", silverStr, { silverStr = it }, Modifier.weight(1f))
                                    ZakatNumberField("عروض التجارة والبضائع", tradeStr, { tradeStr = it }, Modifier.weight(1f))
                                }
                                ZakatNumberField("الديون المستحقة عليك (تُخصم)", debtStr, { debtStr = it }, Modifier.fillMaxWidth())
                            }
                        }
                    }

                    // Fiqh Rules Card
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = IslamicGoldLight.copy(alpha = 0.45f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("ضوابط فقهية ميسّرة للزكاة:", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = IslamicGoldDark)
                                Text(
                                    text = "• تُخرج الزكاة بنسبة ربع العشر (2.5%) بعد بلوغ النصاب ومرور سنة هجرية كاملة.\n• لا زكاة في المسكن الشخصي والسيارة الخاصة وأدوات الحرفة.\n• تُصرف الزكاة في مصارفها الثمانية المذكورة في سورة التوبة (الآية 60).",
                                    fontSize = 12.sp,
                                    lineHeight = 19.sp
                                )
                            }
                        }
                    }
                }
            } else {
                // Hijri Calendar & Sacred Seasons Tab
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Brush.horizontalGradient(listOf(IslamicGreenPrimary, Color(0xFF0A3823))))
                                    .padding(16.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("التاريخ الهجري اليوم", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                                    Text(
                                        text = hijriSummary.fullHijriFormatted,
                                        fontFamily = AmiriFontFamily,
                                        color = Color(0xFFFDE68A),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 24.sp
                                    )
                                    if (hijriSummary.todaySunnahFastingLabel != null) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color.White.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = "✨ مستحب اليوم: ${hijriSummary.todaySunnahFastingLabel}",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "تذكير: صيام الاثنين والخميس والأيام البيض (13-14-15) من أعظم سنن النوافل.",
                                            color = Color.White.copy(alpha = 0.82f),
                                            fontSize = 11.5.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (hijriSummary.upcomingWhiteDays.isNotEmpty()) {
                        item {
                            Text(
                                text = "الأيام البيض القادمة (13 • 14 • 15)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = IslamicGreenPrimary
                            )
                        }
                        items(hijriSummary.upcomingWhiteDays, key = { it.hijriLabel }) { item ->
                            SeasonCountdownCard(item = item, accent = IslamicGoldPrimary)
                        }
                    }

                    item {
                        Text(
                            text = "مواسم الطاعات الكبرى القادمة",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = IslamicGreenPrimary
                        )
                    }
                    items(hijriSummary.upcomingMajorSeasons, key = { it.title }) { item ->
                        SeasonCountdownCard(item = item, accent = IslamicGreenPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ZakatNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { txt ->
            if (txt.isEmpty() || txt.matches(Regex("^\\d*\\.?\\d*$"))) {
                onValueChange(txt)
            }
        },
        label = { Text(label, fontSize = 11.5.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    )
}

@Composable
private fun SeasonCountdownCard(item: SacredSeasonItem, accent: Color) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isToday) IslamicGoldLight else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, if (item.isToday) IslamicGoldPrimary else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.title, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = MaterialTheme.colorScheme.onSurface)
                Text("${item.hijriLabel}  •  ${item.gregorianLabel}", fontSize = 11.5.sp, color = accent, fontWeight = FontWeight.SemiBold)
                Text(item.virtueNote, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (item.isToday) IslamicGreenPrimary else IslamicGreenLight
            ) {
                Text(
                    text = if (item.isToday) "اليوم!" else "بعد ${item.daysRemaining} يوم",
                    color = if (item.isToday) Color.White else IslamicGreenPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

private fun formatMoney(amount: Double): String {
    return String.format(Locale.US, "%,.2f", amount)
}
