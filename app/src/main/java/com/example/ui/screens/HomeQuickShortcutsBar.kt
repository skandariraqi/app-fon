package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.SadafAppConfig
import com.example.service.UserSettings
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

data class HomeQuickShortcutItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val isGoldAccent: Boolean = false,
    val isEnabled: Boolean = true,
    val onClick: () -> Unit
)

/**
 * Customizable "اختصاراتي السريعة" strip right near the top of HomeScreen so users can jump
 * directly to their most-used daily tools without scrolling through the full dashboard.
 */
@Composable
fun HomeQuickShortcutsBar(
    pinnedIds: List<String>,
    remoteConfig: SadafAppConfig,
    onUpdatePinnedIds: (List<String>) -> Unit,
    onOpenMushaf: () -> Unit,
    onOpenQiyamMushaf: () -> Unit = {},
    onOpenTajweedCoach: () -> Unit,
    onOpenMaherVoice: () -> Unit,
    onOpenHijriCalendar: () -> Unit,
    onOpenPrayerTimes: () -> Unit,
    onOpenAdhkar: () -> Unit,
    onOpenPersonalDuas: () -> Unit,
    onOpenWorshipTracker: () -> Unit,
    onOpenKhatmahCircles: () -> Unit,
    onOpenHifzStudio: () -> Unit,
    onOpenMosques: () -> Unit,
    onOpenIslamicQuiz: () -> Unit
) {
    var showCustomizeDialog by remember { mutableStateOf(false) }

    val catalog = remember(remoteConfig) {
        listOf(
            HomeQuickShortcutItem("mushaf", "المصحف", Icons.Filled.AutoStories, false, true, onOpenMushaf),
            HomeQuickShortcutItem("qiyam", "مصحف القيام", Icons.Filled.NightsStay, true, true, onOpenQiyamMushaf),
            HomeQuickShortcutItem("tajweed", "معلم التجويد", Icons.Filled.RecordVoiceOver, true, remoteConfig.enableTajweedCoach, onOpenTajweedCoach),
            HomeQuickShortcutItem("maher", "التسميع الصوتي", Icons.Filled.GraphicEq, false, remoteConfig.enableMaherVoice, onOpenMaherVoice),
            HomeQuickShortcutItem("hijri", "التقويم الهجري", Icons.Filled.CalendarMonth, true, remoteConfig.enableHijriCalendar, onOpenHijriCalendar),
            HomeQuickShortcutItem("prayer", "مواقيت الصلاة", Icons.Filled.AccessTime, false, true, onOpenPrayerTimes),
            HomeQuickShortcutItem("adhkar", "الأذكار", Icons.Filled.MenuBook, false, true, onOpenAdhkar),
            HomeQuickShortcutItem("duas", "أدعيتي الخاصة", Icons.Filled.VolunteerActivism, true, true, onOpenPersonalDuas),
            HomeQuickShortcutItem("worship", "متتبع العبادات", Icons.Filled.FactCheck, false, remoteConfig.enableWorshipTracker, onOpenWorshipTracker),
            HomeQuickShortcutItem("khatmah", "حلقات الختمة", Icons.Filled.Groups, true, remoteConfig.enableKhatmahCircles, onOpenKhatmahCircles),
            HomeQuickShortcutItem("hifz", "استوديو الحفظ", Icons.Filled.Psychology, false, remoteConfig.enableHifzStudio, onOpenHifzStudio),
            HomeQuickShortcutItem("mosques", "أقرب مسجد", Icons.Filled.LocationOn, false, remoteConfig.enableMosqueFinder, onOpenMosques),
            HomeQuickShortcutItem("quiz", "المسابقة", Icons.Filled.EmojiEvents, true, remoteConfig.enableQuizGame, onOpenIslamicQuiz)
        ).filter { it.isEnabled }
    }

    val byId = remember(catalog) { catalog.associateBy { it.id } }
    val activeShortcuts = remember(pinnedIds, byId) {
        val resolved = pinnedIds.mapNotNull { byId[it] }
        if (resolved.isEmpty()) catalog.take(6) else resolved
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_quick_shortcuts_bar"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = IslamicGoldPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "اختصاراتي السريعة",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            TextButton(
                onClick = { showCustomizeDialog = true },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.testTag("home_customize_shortcuts_btn")
            ) {
                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("تخصيص", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(activeShortcuts, key = { it.id }) { item ->
                Surface(
                    modifier = Modifier
                        .width(84.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = item.onClick)
                        .testTag("quick_shortcut_${item.id}"),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (item.isGoldAccent) IslamicGoldPrimary.copy(alpha = 0.35f)
                        else IslamicGreenPrimary.copy(alpha = 0.25f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (item.isGoldAccent) IslamicGoldLight else IslamicGreenLight,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = if (item.isGoldAccent) IslamicGoldDark else IslamicGreenPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = item.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showCustomizeDialog) {
        var draftSelected by remember(pinnedIds) { mutableStateOf(pinnedIds.toSet()) }
        AlertDialog(
            onDismissRequest = { showCustomizeDialog = false },
            title = {
                Text("تخصيص اختصاراتي السريعة", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "اختر حتى 8 أدوات لتظهر دائماً في أعلى الشاشة الرئيسية:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    catalog.forEach { item ->
                        val checked = item.id in draftSelected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    draftSelected = if (checked) {
                                        if (draftSelected.size > 1) draftSelected - item.id else draftSelected
                                    } else {
                                        if (draftSelected.size < 8) draftSelected + item.id else draftSelected
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null
                            )
                            Icon(
                                item.icon,
                                contentDescription = null,
                                tint = if (item.isGoldAccent) IslamicGoldPrimary else IslamicGreenPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = item.label,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onUpdatePinnedIds(UserSettings.DEFAULT_HOME_SHORTCUT_IDS)
                        showCustomizeDialog = false
                    }
                ) {
                    Text("افتراضي")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ordered = catalog.map { it.id }.filter { it in draftSelected }
                        onUpdatePinnedIds(ordered)
                        showCustomizeDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Text("حفظ", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
