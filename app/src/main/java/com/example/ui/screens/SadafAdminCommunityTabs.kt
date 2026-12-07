package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.AdminBroadcast
import com.example.service.FeedbackTicket
import com.example.service.ReleaseNotesConfig
import com.example.service.SadafCommunityRepository
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlinx.coroutines.launch

/**
 * Admin Tab 7: User Feedback, Suggestions & Text Corrections Inbox (`/feedback_tickets`).
 */
@Composable
fun AdminFeedbackInboxTab(
    tickets: List<FeedbackTicket>,
    communityRepo: SadafCommunityRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var filterStatus by remember { mutableStateOf("ALL") } // ALL, NEW, IN_REVIEW, RESOLVED
    var replyingTicket by remember { mutableStateOf<FeedbackTicket?>(null) }

    val filtered = remember(tickets, filterStatus) {
        if (filterStatus == "ALL") tickets else tickets.filter { it.status == filterStatus }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val statuses = listOf(
                    "ALL" to "الكل (${tickets.size})",
                    "NEW" to "جديد (${tickets.count { it.status == "NEW" }})",
                    "IN_REVIEW" to "قيد المراجعة (${tickets.count { it.status == "IN_REVIEW" }})",
                    "RESOLVED" to "تم التنفيذ (${tickets.count { it.status == "RESOLVED" }})"
                )
                items(statuses) { (code, label) ->
                    FilterChip(
                        selected = filterStatus == code,
                        onClick = { filterStatus = code },
                        label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.MarkEmailRead, contentDescription = null, tint = IslamicGreenPrimary, modifier = Modifier.size(38.dp))
                        Text("لا توجد رسائل أو بلاغات في هذا التصنيف", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { ticket ->
                val statusLabel = when (ticket.status) {
                    "RESOLVED" -> "تم التنفيذ ✓"
                    "IN_REVIEW" -> "قيد المراجعة"
                    else -> "جديد"
                }
                val statusColor = when (ticket.status) {
                    "RESOLVED" -> IslamicGreenPrimary
                    "IN_REVIEW" -> IslamicGoldDark
                    else -> Color(0xFFDC2626)
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_ticket_${ticket.id}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${ticket.userName} • ${ticket.category}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                if (ticket.userEmail.isNotBlank()) {
                                    Text(ticket.userEmail, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Surface(color = statusColor.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = statusLabel,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Text(ticket.message, fontSize = 13.sp, lineHeight = 20.sp)

                        if (ticket.adminReply.isNotBlank()) {
                            Surface(
                                color = IslamicGreenLight.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "رد الإدارة: ${ticket.adminReply}",
                                    fontSize = 12.sp,
                                    color = IslamicGreenPrimary,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        communityRepo.deleteTicket(ticket.id)
                                        Toast.makeText(context, "تم حذف البلاغ", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Text("حذف", color = Color(0xFFDC2626), fontSize = 12.sp)
                            }
                            Button(
                                onClick = { replyingTicket = ticket },
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("رد وتحديث الحالة", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    replyingTicket?.let { ticket ->
        var replyText by remember(ticket.id) { mutableStateOf(ticket.adminReply) }
        var nextStatus by remember(ticket.id) { mutableStateOf(if (ticket.status == "NEW") "RESOLVED" else ticket.status) }
        AlertDialog(
            onDismissRequest = { replyingTicket = null },
            title = { Text("الرد على رسالة ${ticket.userName}", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("NEW" to "جديد", "IN_REVIEW" to "مراجعة", "RESOLVED" to "تم التنفيذ").forEach { (code, lbl) ->
                            FilterChip(
                                selected = nextStatus == code,
                                onClick = { nextStatus = code },
                                label = { Text(lbl, fontSize = 11.5.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        label = { Text("رد الإدارة (سيظهر للمستخدم في الإعدادات)") },
                        minLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val res = communityRepo.replyToTicket(ticket.id, nextStatus, replyText)
                            if (res.isSuccess) {
                                Toast.makeText(context, "تم حفظ الرد وتحديث الحالة ✓", Toast.LENGTH_SHORT).show()
                                replyingTicket = null
                            } else {
                                Toast.makeText(context, "تعذر حفظ الرد", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) { Text("حفظ وإرسال") }
            },
            dismissButton = {
                TextButton(onClick = { replyingTicket = null }) { Text("إلغاء") }
            }
        )
    }
}

/**
 * Admin Tab 8: Cloud Seasonal Broadcasts (`/admin_broadcasts`) & What's New Changelog (`/app_config/release_notes`).
 */
@Composable
fun AdminBroadcastsAndChangelogTab(
    adminEmail: String,
    broadcasts: List<AdminBroadcast>,
    releaseNotes: ReleaseNotesConfig,
    communityRepo: SadafCommunityRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Broadcast form state
    var bTitle by remember { mutableStateOf("") }
    var bBody by remember { mutableStateOf("") }
    var bSeasonTag by remember { mutableStateOf("الأيام البيض") }

    // Release notes form state
    var versionName by remember(releaseNotes.versionName) { mutableStateOf(releaseNotes.versionName.ifBlank { "2.5" }) }
    var releaseTitle by remember(releaseNotes.title) { mutableStateOf(releaseNotes.title.ifBlank { "ما الجديد في سَدْف" }) }
    var highlightsRaw by remember(releaseNotes.highlights) {
        mutableStateOf(releaseNotes.highlights.joinToString("\n"))
    }
    var releasePublished by remember(releaseNotes.published) { mutableStateOf(releaseNotes.published) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Section 1: Publish Seasonal Broadcast
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = IslamicGoldPrimary)
                        Text("إرسال تنبيه موسمي فوري للمستخدمين", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = IslamicGreenPrimary)
                    }
                    Text(
                        text = "يصل التنبيه المنشور تلقائياً كإشعار على أجهزة المستخدمين عند فتح التطبيق (مرة واحدة لكل تنبيه).",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("الأيام البيض", "يوم عرفة", "رمضان", "الجمعة", "تحديث مهم")) { tag ->
                            FilterChip(
                                selected = bSeasonTag == tag,
                                onClick = { bSeasonTag = tag },
                                label = { Text(tag, fontSize = 11.5.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = bTitle,
                        onValueChange = { bTitle = it },
                        label = { Text("عنوان التنبيه (مثال: غداً أول الأيام البيض)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bBody,
                        onValueChange = { bBody = it },
                        label = { Text("نص التنبيه والتذكير") },
                        minLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = bTitle.trim().length >= 2 && bBody.trim().length >= 5,
                        onClick = {
                            scope.launch {
                                val res = communityRepo.publishBroadcast(bTitle, bBody, bSeasonTag, adminEmail)
                                if (res.isSuccess) {
                                    bTitle = ""
                                    bBody = ""
                                    Toast.makeText(context, "تم نشر التنبيه لجميع المستخدمين ✓", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, res.exceptionOrNull()?.message ?: "تعذر النشر", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_publish_broadcast_btn")
                    ) {
                        Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("نشر التنبيه الآن", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Published broadcasts history
        if (broadcasts.isNotEmpty()) {
            item {
                Text("التنبيهات المنشورة (${broadcasts.size})", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = IslamicGreenPrimary)
            }
            items(broadcasts, key = { it.id }) { bc ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Surface(color = IslamicGoldLight, shape = RoundedCornerShape(6.dp)) {
                                Text(bc.seasonTag, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = IslamicGoldDark, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                            }
                            Text(bc.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(bc.body, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(
                            onClick = {
                                scope.launch {
                                    communityRepo.deleteBroadcast(bc.id)
                                    Toast.makeText(context, "تم حذف التنبيه", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف", tint = Color(0xFFDC2626))
                        }
                    }
                }
            }
        }

        // Section 2: What's New Release Notes Editor
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, IslamicGreenPrimary.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.NewReleases, contentDescription = null, tint = IslamicGreenPrimary)
                        Text("نافذة «ما الجديد في هذا الإصدار»", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = IslamicGreenPrimary)
                    }
                    OutlinedTextField(
                        value = versionName,
                        onValueChange = { versionName = it },
                        label = { Text("رقم الإصدار (مثال: 2.5)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = releaseTitle,
                        onValueChange = { releaseTitle = it },
                        label = { Text("عنوان النافذة") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = highlightsRaw,
                        onValueChange = { highlightsRaw = it },
                        label = { Text("أبرز المزايا الجديدة (كل ميزة في سطر مستقل)") },
                        minLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("إظهار النافذة للمستخدمين عند التحديث", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Switch(checked = releasePublished, onCheckedChange = { releasePublished = it })
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val lines = highlightsRaw.lines().map { it.trim() }.filter { it.isNotBlank() }
                                val res = communityRepo.saveReleaseNotes(
                                    versionName = versionName,
                                    title = releaseTitle,
                                    highlights = lines,
                                    published = releasePublished,
                                    updatedBy = adminEmail
                                )
                                if (res.isSuccess) {
                                    Toast.makeText(context, "تم حفظ سجل التحديثات بنجاح ✓", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, res.exceptionOrNull()?.message ?: "تعذر الحفظ", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGoldPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_save_release_notes_btn")
                    ) {
                        Text("حفظ ونشر «ما الجديد»", color = Color(0xFF1E1B18), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
