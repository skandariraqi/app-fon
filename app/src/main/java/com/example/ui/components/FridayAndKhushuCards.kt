package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.KhushuSilentController
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ForgottenSunnahItem(
    val title: String,
    val description: String,
    val evidence: String
)

object SunnahDailyData {
    val fridayChecklist: List<Pair<String, String>> = listOf(
        "kahf" to "قراءة سورة الكهف (نور ما بين الجمعتين)",
        "salawat" to "الإكثار من الصلاة على النبي ﷺ (100 مرة فأكثر)",
        "ghusl" to "الغسل والتطيب ولبس أحسن الثياب",
        "early" to "التبكير إلى صلاة الجمعة والمشي بسكينة",
        "dua_hour" to "تحري ساعة الاستجابة آخر ساعة قبل المغرب"
    )

    val forgottenSunnahs: List<ForgottenSunnahItem> = listOf(
        ForgottenSunnahItem(
            "ركعتان بعد الوضوء",
            "قال النبي ﷺ لبلال: «بم سبقتني إلى الجنة؟» قال: ما أذنت قط إلا صليت ركعتين، وما أصابني حدث قط إلا توضأت عنده.",
            "متفق عليه"
        ),
        ForgottenSunnahItem(
            "الدعاء عند سماع صوت الديك",
            "إذا سمعتم صياح الديكة فاسألوا الله من فضله فإنها رأت ملكاً.",
            "صحيح البخاري (3303)"
        ),
        ForgottenSunnahItem(
            "نفض الفراش قبل النوم ثلاثاً",
            "إذا أوى أحدكم إلى فراشه فلينفض فراشه بداخلة إزاره ثلاثاً فإنه لا يدري ما خلفه عليه، ثم يقول: باسمك ربي وضعت جنبي.",
            "صحيح البخاري (6320)"
        ),
        ForgottenSunnahItem(
            "التسبيح والتحميد والتكبير عند النوم",
            "سبحان الله (33)، الحمد لله (33)، الله أكبر (34) عند المنام — وصية النبي ﷺ لفاطمة وعلي رضي الله عنهما.",
            "صحيح البخاري (3705)"
        ),
        ForgottenSunnahItem(
            "الشرب على ثلاث دفعات جالساً",
            "كان النبي ﷺ يتنفس في الشراب ثلاثاً (أي يشرب في ثلاث دفعات خارج الإناء) ويقول: «إنه أروى وأبرأ وأمرأ».",
            "صحيح مسلم (2028)"
        ),
        ForgottenSunnahItem(
            "البدء باليمنى عند لبس النعل واليسرى عند خلعه",
            "إذا انتعل أحدكم فليبدأ باليمين، وإذا نزع فليبدأ بالشمال، لتكن اليمنى أولهما تنعل وآخرهما تنزع.",
            "متفق عليه"
        ),
        ForgottenSunnahItem(
            "كفارة المجلس عند القيام من كل مجلس",
            "«سبحانك اللهم وبحمدك، أشهد أن لا إله إلا أنت، أستغفرك وأتوب إليك» — غُفر له ما كان في مجلسه ذلك.",
            "سنن الترمذي (3433)"
        ),
        ForgottenSunnahItem(
            "الدعاء بين الأذان والإقامة",
            "الدعاء لا يُردّ بين الأذان والإقامة؛ فاغتنم هذه الدقائق المباركة بدعاء جامع لخيرَي الدنيا والآخرة.",
            "سنن أبي داود والترمذي"
        ),
        ForgottenSunnahItem(
            "صلاة الضحى (صدقة عن 360 مفصلاً)",
            "يصبح على كل سلامى من أحدكم صدقة، ويجزئ من ذلك ركعتان يركعهما من الضحى.",
            "صحيح مسلم (720)"
        ),
        ForgottenSunnahItem(
            "التبسم في وجه أخيك وإفشاء السلام",
            "تبسّمك في وجه أخيك لك صدقة، وأفشوا السلام بينكم تحابوا.",
            "سنن الترمذي ومسلم"
        ),
        ForgottenSunnahItem(
            "ذكر الله عند الخروج من المنزل",
            "«بسم الله، توكلت على الله، لا حول ولا قوة إلا بالله» — يُقال له: هُديت وكُفيت ووُقيت وتنحى عنه الشيطان.",
            "سنن أبي داود (5095)"
        ),
        ForgottenSunnahItem(
            "ترديد الأذان خلف المؤذن ثم الصلاة على النبي ﷺ",
            "إذا سمعتم المؤذن فقولوا مثل ما يقول، ثم صلوا عليّ، ثم سلوا الله لي الوسيلة؛ حلت له الشفاعة يوم القيامة.",
            "صحيح مسلم (384)"
        ),
        ForgottenSunnahItem(
            "التيامن في الشأن كله",
            "كان النبي ﷺ يعجبه التيمن في تنعله وترجله وطهوره وفي شأنه كله.",
            "متفق عليه"
        ),
        ForgottenSunnahItem(
            "الاستغفار ثلاثاً بعد السلام من الصلاة",
            "كان رسول الله ﷺ إذا انصرف من صلاته استغفر ثلاثاً وقال: «اللهم أنت السلام ومنك السلام تباركت يا ذا الجلال والإكرام».",
            "صحيح مسلم (591)"
        )
    )

    fun sunnahOfToday(calendar: Calendar = Calendar.getInstance()): ForgottenSunnahItem {
        val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)
        return forgottenSunnahs[dayOfYear % forgottenSunnahs.size]
    }
}

/**
 * Automatic Friday Sunnah Checklist Card on Fridays,
 * and a rich "سنة مهجورة اليوم" (Daily Forgotten Sunnah) Card on Saturday–Thursday.
 */
@Composable
fun FridayAndSunnahHomeCard(
    onOpenSurahKahf: () -> Unit,
    onOpenTasbeeh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cal = remember { Calendar.getInstance() }
    val isFriday = cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
    val todayKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val prefs = remember { context.getSharedPreferences("sadaf_friday_sunnah", Context.MODE_PRIVATE) }

    if (isFriday) {
        var checkedIds by remember(todayKey) {
            mutableStateOf(
                prefs.getStringSet("checked_$todayKey", emptySet())?.toSet() ?: emptySet()
            )
        }
        val completedCount = checkedIds.size
        val total = SunnahDailyData.fridayChecklist.size

        Card(
            modifier = modifier
                .fillMaxWidth()
                .testTag("friday_sunnah_home_card"),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF0A3D2C), Color(0xFF14532D), Color(0xFF1E3A2F))
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(IslamicGoldPrimary.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(20.dp))
                            }
                            Column {
                                Text(
                                    text = "جمعة مباركة • سنن يوم الجمعة",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.5.sp,
                                    color = Color(0xFFFDE68A),
                                    fontFamily = AmiriFontFamily
                                )
                                Text(
                                    text = "أنجزت $completedCount من $total من سنن اليوم المبارك",
                                    fontSize = 11.5.sp,
                                    color = Color(0xFFD1FAE5)
                                )
                            }
                        }
                        Surface(
                            color = IslamicGoldPrimary.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "${(completedCount * 100) / total}%",
                                color = Color(0xFFFDE68A),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { completedCount.toFloat() / total.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = IslamicGoldPrimary,
                        trackColor = Color.White.copy(alpha = 0.18f)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SunnahDailyData.fridayChecklist.forEach { (id, label) ->
                            val isDone = id in checkedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = if (isDone) 0.14f else 0.06f))
                                    .clickable {
                                        val next = if (isDone) checkedIds - id else checkedIds + id
                                        checkedIds = next
                                        prefs.edit().putStringSet("checked_$todayKey", next).apply()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isDone) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isDone) Color(0xFFFDE68A) else Color.White.copy(alpha = 0.65f),
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = label,
                                    color = if (isDone) Color(0xFFD1FAE5) else Color.White,
                                    fontSize = 12.5.sp,
                                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenSurahKahf,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("friday_open_kahf_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = IslamicGoldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF1E1B18))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("قراءة سورة الكهف", color = Color(0xFF1E1B18), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                        OutlinedButton(
                            onClick = onOpenTasbeeh,
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, Color(0xFFFDE68A).copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFFFDE68A))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("الصلاة على النبي ﷺ", color = Color(0xFFFDE68A), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    } else {
        val sunnah = remember { SunnahDailyData.sunnahOfToday(cal) }
        var appliedToday by remember(todayKey) {
            mutableStateOf(prefs.getBoolean("sunnah_applied_$todayKey", false))
        }

        Card(
            modifier = modifier
                .fillMaxWidth()
                .testTag("daily_forgotten_sunnah_card"),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(IslamicGoldLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = IslamicGoldDark,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "سُنّة نبوية مهجورة اليوم",
                            fontSize = 11.sp,
                            color = IslamicGoldDark,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = sunnah.title,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = sunnah.description,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "المصدر: ${sunnah.evidence}",
                        fontSize = 11.sp,
                        color = IslamicGreenPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    Surface(
                        onClick = {
                            appliedToday = !appliedToday
                            prefs.edit().putBoolean("sunnah_applied_$todayKey", appliedToday).apply()
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (appliedToday) IslamicGreenPrimary else IslamicGoldLight.copy(alpha = 0.65f),
                        border = if (appliedToday) null else BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("sunnah_applied_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (appliedToday) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (appliedToday) Color.White else IslamicGoldDark,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (appliedToday) "طُبّقت اليوم" else "طبّقتها اليوم",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (appliedToday) Color.White else IslamicGoldDark,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Mosque Khushu (Silent Mode) Timer Card for PrayerTimesScreen.
 * One-tap 15/20/30/45 minute silent timer with automatic restore + DND permission shortcut.
 */
@Composable
fun KhushuMosqueModeCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val controller = remember { KhushuSilentController.getInstance() }
    val state by controller.state.collectAsState()
    val hasDnd = remember(state.isActive) { controller.hasDndPolicyAccess(context) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("khushu_mosque_mode_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (state.isActive) IslamicGreenLight else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (state.isActive) 1.5.dp else 1.dp,
            color = if (state.isActive) IslamicGreenPrimary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (state.isActive) IslamicGreenPrimary else IslamicGreenLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.isActive) Icons.Filled.NotificationsOff else Icons.Filled.DoNotDisturbOn,
                            contentDescription = "وضع الخشوع في المسجد",
                            tint = if (state.isActive) Color(0xFFFDE68A) else IslamicGreenPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "وضع الخشوع في المسجد (مؤقت الصامت)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (state.isActive) {
                                "متبقي ${KhushuSilentController.formatRemaining(state.remainingSec)} • سيعود الصوت تلقائياً"
                            } else {
                                "صمّت هاتفك أثناء الصلاة ويعود للصوت تلقائياً بعد انتهاء الوقت"
                            },
                            fontSize = 11.5.sp,
                            color = if (state.isActive) IslamicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (state.isActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = IslamicGreenPrimary,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "⏱ ${KhushuSilentController.formatRemaining(state.remainingSec)}",
                            color = Color(0xFFFDE68A),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    Button(
                        onClick = { controller.cancelKhushuMode() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("khushu_cancel_btn")
                    ) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إنهاء وإعادة الصوت", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(15, 20, 30, 45).forEach { mins ->
                        FilledTonalButton(
                            onClick = { controller.startKhushuMode(context, mins) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("khushu_start_${mins}m"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            Text("$mins د", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }
            }

            if (!hasDnd) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(IslamicGoldLight.copy(alpha = 0.5f))
                        .clickable { controller.openDndPermissionSettings(context) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "لتفعيل الصمت الكامل (بدلاً من الاهتزاز)، امنح إذن «عدم الإزعاج»",
                        fontSize = 11.sp,
                        color = IslamicGoldDark,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "فتح الإذن",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslamicGreenPrimary
                    )
                }
            }

            state.statusMessage?.let { msg ->
                Text(
                    text = msg,
                    fontSize = 11.5.sp,
                    color = IslamicGreenPrimary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
