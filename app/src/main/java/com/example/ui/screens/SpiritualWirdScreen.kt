package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.UserPreferencesRepository
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

private data class DailyWirdHabit(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

private val dailyWirdHabits = listOf(
    DailyWirdHabit("prayers_5", "الصلوات الخمس في وقتها", "عمود الدين وأحب الأعمال إلى الله", Icons.Filled.Mosque),
    DailyWirdHabit("quran_wird", "ورد القرآن اليومي", "ولو صفحة واحدة بتدبر وخشوع", Icons.Filled.MenuBook),
    DailyWirdHabit("morning_adhkar", "أذكار الصباح", "حرزٌ وسكينة وطمأنينة ليومك", Icons.Filled.WbSunny),
    DailyWirdHabit("evening_adhkar", "أذكار المساء", "حفظٌ وعافية وبركة في ليلك", Icons.Filled.NightlightRound),
    DailyWirdHabit("tasbih_wird", "ورد التسبيح والاستغفار", "سبحان الله وبحمده وأستغفر الله", Icons.Filled.SelfImprovement),
    DailyWirdHabit("witr_qiyam", "صلاة الوتر أو قيام الليل", "شرف المؤمن ومناجاة سدف الليل", Icons.Filled.AutoAwesome)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpiritualWirdScreen(
    userPrefs: UserPreferencesRepository,
    onBack: () -> Unit
) {
    val settings by userPrefs.settings.collectAsState()
    val checkedIds = settings.dailyWirdChecked
    val completedCount = checkedIds.size
    val totalHabits = dailyWirdHabits.size
    val progressFraction = (completedCount.toFloat() / totalHabits.toFloat()).coerceIn(0f, 1f)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("الورد اليومي والإحصائيات الإيمانية", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(
                            "«أحبُّ الأعمالِ إلى اللهِ أدومُها وإن قلَّ»",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("wird_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Serene Hero Progress Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(IslamicGreenPrimary, Color(0xFF0A3823))))
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "إنجاز وردك اليوم",
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = "$completedCount من $totalHabits أوراد مكتملة",
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 20.sp
                                    )
                                    Text(
                                        text = when {
                                            completedCount == totalHabits -> "ما شاء الله! أتممت جميع أورادك اليوم 🌟"
                                            completedCount >= 3 -> "بداية مباركة، واصل الثبات والدوام ✨"
                                            else -> "ابدأ بأيسر ورد وبارك الله في خطواتك"
                                        },
                                        color = Color(0xFFFDE68A),
                                        fontSize = 12.sp
                                    )
                                }

                                Box(
                                    modifier = Modifier.size(64.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        progress = { progressFraction },
                                        modifier = Modifier.fillMaxSize(),
                                        color = Color(0xFFFDE68A),
                                        trackColor = Color.White.copy(alpha = 0.2f),
                                        strokeWidth = 6.dp
                                    )
                                    Text(
                                        text = "${(progressFraction * 100).toInt()}%",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WirdHeroMetric("سلسلة الثبات", "${settings.dailyWirdStreakDays} يوم", Modifier.weight(1f))
                                WirdHeroMetric("صفحات الختمة", "${maxOf(settings.khatmahPagesRead, settings.mushafReadPages.size)}", Modifier.weight(1f))
                                WirdHeroMetric("إجمالي التسبيح", "${settings.tasbihLifetimeCount}", Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Daily Checklist Header
            item {
                Text(
                    text = "قائمة الورد اليومي",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = IslamicGreenPrimary
                )
            }

            items(dailyWirdHabits, key = { it.id }) { habit ->
                val isDone = habit.id in checkedIds
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { userPrefs.toggleDailyWirdItem(habit.id) }
                        .testTag("wird_habit_${habit.id}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDone) IslamicGreenLight.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isDone) IslamicGreenPrimary.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isDone) IslamicGreenPrimary else IslamicGoldLight,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isDone) Icons.Filled.Check else habit.icon,
                                    contentDescription = null,
                                    tint = if (isDone) Color.White else IslamicGoldDark,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = habit.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                color = if (isDone) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = habit.subtitle,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Checkbox(
                            checked = isDone,
                            onCheckedChange = { userPrefs.toggleDailyWirdItem(habit.id) },
                            colors = CheckboxDefaults.colors(checkedColor = IslamicGreenPrimary)
                        )
                    }
                }
            }

            // 7-Day Weekly Consistency Visualization
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ثباتك خلال آخر 7 أيام", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = IslamicGreenPrimary)
                            Text("من $totalHabits أوراد/يوم", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            settings.dailyWirdWeeklyHistory.forEach { (dayLabel, count) ->
                                val barFraction = (count.toFloat() / totalHabits.toFloat()).coerceIn(0.08f, 1f)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "$count",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (count >= 3) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(22.dp)
                                            .height((68f * barFraction).dp)
                                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                            .background(
                                                if (count >= 5) IslamicGoldPrimary
                                                else if (count >= 3) IslamicGreenPrimary
                                                else MaterialTheme.colorScheme.surfaceVariant
                                            )
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = dayLabel,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quiet Spiritual Summary Footer
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = IslamicGoldLight.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "﴿وَاعْبُدْ رَبَّكَ حَتَّىٰ يَأْتِيَكَ الْيَقِينُ﴾",
                            fontFamily = AmiriFontFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = IslamicGreenPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "خواطرك التدبرية: ${settings.localTadabburNotes.size}  •  نقاط المسابقة العلمية: ${settings.quizTotalXp} XP",
                            fontSize = 12.sp,
                            color = IslamicGoldDark,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WirdHeroMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.13f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, color = Color(0xFFFDE68A), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp)
        }
    }
}
