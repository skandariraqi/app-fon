package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.service.AdminUsersAnalyticsSummary
import com.example.service.GithubDownloadsSnapshot
import com.example.service.KhatmahCirclesStats
import com.example.service.SadafAdminAnalyticsRepository
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.SadafTheme
import java.util.Locale

@Composable
internal fun AdminAnalyticsDashboardTab(
    usersSummary: AdminUsersAnalyticsSummary,
    githubDownloads: GithubDownloadsSnapshot,
    khatmahStats: KhatmahCirclesStats,
    onRefreshDownloads: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.red < 0.35f
    val accentGreen = if (isDark) Color(0xFF6EE7B7) else IslamicGreenPrimary
    val accentGold = if (isDark) Color(0xFFFCD34D) else IslamicGoldPrimary

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_analytics_tab_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Dual Banner: Total APK Downloads + Real Active Users
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    SadafTheme.colors.heroGradientStart,
                                    SadafTheme.colors.heroGradientEnd
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Insights,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = "إحصائيات التحميل والمستخدمين الفعليين",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = "بيانات حيّة مباشرة • إصدار التطبيق v${BuildConfig.VERSION_NAME}",
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            IconButton(
                                onClick = onRefreshDownloads,
                                enabled = !githubDownloads.isLoading,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("admin_refresh_downloads_btn")
                            ) {
                                if (githubDownloads.isLoading) {
                                    CircularProgressIndicator(
                                        color = Color(0xFFFDE68A),
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Icon(
                                        Icons.Filled.Refresh,
                                        contentDescription = "تحديث إحصائيات التحميل",
                                        tint = Color.White
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Downloads Hero Box
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Download,
                                            contentDescription = null,
                                            tint = Color(0xFFFDE68A),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "إجمالي التحميلات",
                                            color = Color.White.copy(alpha = 0.88f),
                                            fontSize = 11.5.sp
                                        )
                                    }
                                    Text(
                                        text = if (githubDownloads.isLoading && githubDownloads.releases.isEmpty()) {
                                            "..."
                                        } else {
                                            formatCountNumber(githubDownloads.totalApkDownloads)
                                        },
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 24.sp
                                    )
                                    Text(
                                        text = if (githubDownloads.latestReleaseTag.isNotBlank()) {
                                            "أحدث إصدار: ${formatCountNumber(githubDownloads.latestReleaseDownloads)} تحميل"
                                        } else {
                                            "تحميلات ملف APK الرسمية"
                                        },
                                        color = Color(0xFFFDE68A),
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Active Users Hero Box
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Groups,
                                            contentDescription = null,
                                            tint = Color(0xFF86EFAC),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "المستخدمون الفعليون",
                                            color = Color.White.copy(alpha = 0.88f),
                                            fontSize = 11.5.sp
                                        )
                                    }
                                    Text(
                                        text = formatCountNumber(usersSummary.totalRegisteredUsers),
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 24.sp
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (usersSummary.onlineNowCount > 0) Color(0xFF4ADE80)
                                                    else Color.White.copy(alpha = 0.5f)
                                                )
                                        )
                                        Text(
                                            text = "متصل الآن: ${formatCountNumber(usersSummary.onlineNowCount)}",
                                            color = Color(0xFFBBF7D0),
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Analytics Scope Info Note (Signed-in Users vs All APK Downloads)
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, accentGreen.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        tint = accentGreen,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "«المستخدمون الفعليون» يعرض الحسابات النشطة المسجّلة بحساب Google لحظياً عبر السحابة، بينما «إجمالي التحميلات» يجمع كل تنزيلات APK الرسمية (بما يشمل المستخدمين دون تسجيل دخول) عبر جميع الإصدارات.",
                        fontSize = 11.5.sp,
                        lineHeight = 17.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Error notice if GitHub downloads failed
        if (!githubDownloads.errorMessage.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = githubDownloads.errorMessage,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRefreshDownloads) {
                            Text("إعادة المحاولة", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. DAU / WAU / MAU / New Users Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalyticsMetricCard(
                    icon = Icons.Filled.Today,
                    value = formatCountNumber(usersSummary.dailyActiveUsers),
                    label = "نشط اليوم (DAU)",
                    tint = accentGreen,
                    modifier = Modifier.weight(1f)
                )
                AnalyticsMetricCard(
                    icon = Icons.Filled.DateRange,
                    value = formatCountNumber(usersSummary.weeklyActiveUsers),
                    label = "الأسبوع (WAU)",
                    tint = accentGreen,
                    modifier = Modifier.weight(1f)
                )
                AnalyticsMetricCard(
                    icon = Icons.Filled.CalendarMonth,
                    value = formatCountNumber(usersSummary.monthlyActiveUsers),
                    label = "الشهر (MAU)",
                    tint = accentGold,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalyticsMetricCard(
                    icon = Icons.Filled.PersonAddAlt1,
                    value = "+${formatCountNumber(usersSummary.newUsersLast7Days)}",
                    label = "مستخدمون جدد (٧ أيام)",
                    tint = accentGreen,
                    modifier = Modifier.weight(1f)
                )
                AnalyticsMetricCard(
                    icon = Icons.Filled.TouchApp,
                    value = formatCountNumber(usersSummary.totalSessionsCount.toInt()),
                    label = "إجمالي الجلسات (${String.format(Locale.US, "%.1f", usersSummary.avgSessionsPerUser)}/مستخدم)",
                    tint = accentGold,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Community Khatmah Circles Live Stats
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = IslamicGreenPrimary.copy(alpha = 0.12f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.Diversity3,
                                    contentDescription = null,
                                    tint = accentGreen,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "حلقات الختمة الجماعية النشطة",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${khatmahStats.totalCircles} حلقة • ${khatmahStats.totalMembers} مشارك • ${khatmahStats.totalCompletedJuz} جزء مُنجز",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 4. 7-Day Activity Bar Chart
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "نشاط المستخدمين خلال آخر ٧ أيام",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = accentGreen
                        )
                        Text(
                            text = "حسب آخر ظهور يومي",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val bars = usersSummary.last7DaysActivity
                    val maxBar = (bars.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
                    if (bars.isEmpty()) {
                        Text(
                            text = "سيبدأ الرسم البياني بالامتلاء تلقائياً مع فتح المستخدمين للتطبيق.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(116.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            bars.forEachIndexed { idx, (label, count) ->
                                val ratio = (count.toFloat() / maxBar.toFloat()).coerceIn(0f, 1f)
                                val isToday = idx == bars.lastIndex
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    Text(
                                        text = count.toString(),
                                        fontSize = 10.5.sp,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isToday) accentGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.68f)
                                            .height((ratio * 66f).dp.coerceAtLeast(if (count > 0) 10.dp else 4.dp))
                                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                            .background(
                                                when {
                                                    count == 0 -> MaterialTheme.colorScheme.surfaceVariant
                                                    isToday -> IslamicGreenPrimary
                                                    else -> IslamicGreenPrimary.copy(alpha = 0.55f)
                                                }
                                            )
                                    )
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Text(
                                        text = label,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        color = if (isToday) accentGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. GitHub Releases Per-Release Downloads Breakdown
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تفاصيل تحميلات الإصدارات (GitHub APK)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = accentGreen
                        )
                        if (githubDownloads.fetchedAtLabel.isNotBlank()) {
                            Text(
                                text = "تحديث ${githubDownloads.fetchedAtLabel}",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (githubDownloads.releases.isEmpty()) {
                        Text(
                            text = if (githubDownloads.isLoading) {
                                "جارٍ جلب إحصائيات تحميل الإصدارات من GitHub..."
                            } else {
                                "لا توجد بيانات إصدارات متاحة حالياً. اضغط زر التحديث بالأعلى لإعادة الجلب."
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val maxDl = githubDownloads.releases.maxOfOrNull { it.downloadCount }?.coerceAtLeast(1) ?: 1
                        githubDownloads.releases.take(8).forEach { rel ->
                            val frac = (rel.downloadCount.toFloat() / maxDl.toFloat()).coerceIn(0f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${rel.tagName} • ${rel.apkFileName}",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.5.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${rel.publishedDateLabel} • ${String.format(Locale.US, "%.1f", rel.apkSizeMb)} MB",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isDark) Color(0xFF1F2937) else IslamicGreenLight
                                    ) {
                                        Text(
                                            text = "${formatCountNumber(rel.downloadCount)} تحميل",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            color = accentGreen,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = IslamicGreenPrimary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. App Version & Android OS Breakdown
        if (usersSummary.versionBreakdown.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "توزيع إصدارات التطبيق بين المستخدمين",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = accentGreen
                        )
                        val total = usersSummary.totalRegisteredUsers.coerceAtLeast(1)
                        usersSummary.versionBreakdown.take(6).forEach { (ver, count) ->
                            val pct = (count * 100) / total
                            val isCurrent = ver == BuildConfig.VERSION_NAME
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (isCurrent) "v$ver (الأحدث)" else "v$ver",
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$count مستخدم ($pct%)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isCurrent) accentGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (count.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = if (isCurrent) IslamicGreenPrimary else IslamicGoldPrimary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }

                        if (usersSummary.androidVersionBreakdown.isNotEmpty()) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            Text(
                                text = "إصدارات نظام أندرويد:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = usersSummary.androidVersionBreakdown
                                    .take(6)
                                    .joinToString("  •  ") { "${it.first}: ${it.second}" },
                                fontSize = 12.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 7. Recent Active Devices / Sessions (privacy-safe operational view)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "أحدث الأجهزة والنشاطات الفعلية (${usersSummary.recentSessions.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = accentGreen
                    )
                    if (usersSummary.recentSessions.isEmpty()) {
                        Text(
                            text = "لم تُسجَّل جلسات بعد؛ يتم تسجيل كل مستخدم تلقائياً عند فتح التطبيق وهو مسجّل الدخول.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val now = System.currentTimeMillis()
                        usersSummary.recentSessions.take(15).forEachIndexed { idx, rec ->
                            val lastMs = rec.lastSeenAt?.toDate()?.time ?: 0L
                            val isOnline = lastMs > 0L && (now - lastMs) <= 15L * 60L * 1000L
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(if (isOnline) Color(0xFF10B981) else MaterialTheme.colorScheme.outline)
                                    )
                                    Column {
                                        Text(
                                            text = rec.deviceModel.ifBlank { "جهاز أندرويد" },
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.5.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "v${rec.appVersion.ifBlank { "?" }} • ${SadafAdminAnalyticsRepository.formatAndroidApiLabel(rec.androidSdk.toInt())} • ${rec.sessionsCount} جلسة",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = SadafAdminAnalyticsRepository.formatRelativeArabicTime(lastMs, now),
                                    fontSize = 11.sp,
                                    fontWeight = if (isOnline) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isOnline) accentGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (idx < usersSummary.recentSessions.take(15).lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }

        // 8. Privacy & Measurement Clarity Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) Color(0xFF2B2212) else IslamicGoldLight
                ),
                border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "كيف تُحتسَب الأرقام بدقة وخصوصية؟",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (isDark) Color(0xFFFCD34D) else IslamicGoldDark
                    )
                    Text(
                        text = "• إجمالي التحميلات: يُجلب مباشرة من عدّاد إصدارات APK الرسمية على GitHub (يشمل جميع التحميلات حتى دون تسجيل دخول).\n• المستخدمون الفعليون (DAU/WAU/MAU): يُحتسبون لحظياً من نبضة النشاط السحابية لكل مستخدم مسجّل، دون جمع أي بيانات شخصية حساسة.",
                        fontSize = 11.5.sp,
                        lineHeight = 18.sp,
                        color = if (isDark) Color(0xFFFEF3C7) else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun AnalyticsMetricCard(
    icon: ImageVector,
    value: String,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                text = value,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                lineHeight = 14.sp
            )
        }
    }
}

private fun formatCountNumber(n: Int): String {
    return String.format(Locale.US, "%,d", n.coerceAtLeast(0))
}
