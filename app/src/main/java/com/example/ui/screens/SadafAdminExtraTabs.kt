package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.CoAdminRecord
import com.example.service.RemoteDawahCard
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.SadafOnErrorContainer

private val dawahCardThemes = listOf(
    "emerald" to "زمردي",
    "gold" to "ذهبي",
    "midnight" to "ليلي",
    "amber" to "كهرماني"
)

private val dawahCardCategories = listOf(
    "قرآن كريم",
    "حديث شريف",
    "دعاء مستجاب",
    "تفاؤل وحسن ظن",
    "أخلاق المسلم",
    "استغفار ورجاء",
    "حكمة نبوية"
)

@Composable
internal fun AdminDawahCardsCmsTab(
    cards: List<RemoteDawahCard>,
    onAddNew: () -> Unit,
    onEdit: (RemoteDawahCard) -> Unit,
    onToggleStatus: (RemoteDawahCard) -> Unit,
    onDelete: (RemoteDawahCard) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("الكل") }

    val filtered = remember(cards, searchQuery, statusFilter) {
        val q = searchQuery.trim()
        cards.filter { card ->
            val matchesStatus = when (statusFilter) {
                "منشور" -> card.status == "published"
                "مسودة" -> card.status != "published"
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                card.title.contains(q, ignoreCase = true) ||
                card.arabicText.contains(q, ignoreCase = true) ||
                card.category.contains(q, ignoreCase = true)
            matchesStatus && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(
                onClick = onAddNew,
                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("admin_add_dawah_card_btn")
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("إنشاء بطاقة دعوية سحابية جديدة", fontWeight = FontWeight.Bold)
            }
        }

        item {
            AdminCmsSearchAndFilterBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "ابحث في البطاقات الدعوية...",
                selectedFilter = statusFilter,
                onSelectFilter = { statusFilter = it },
                totalCount = cards.size,
                publishedCount = cards.count { it.status == "published" }
            )
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        if (cards.isEmpty()) {
                            "لا توجد بطاقات دعوية سحابية بعد. أي بطاقة تنشرها هنا تظهر فوراً في الصفحة الرئيسية وقسم البطاقات بالمكتبة."
                        } else {
                            "لا توجد نتائج مطابقة للبحث أو التصفية الحالية."
                        },
                        modifier = Modifier.padding(16.dp),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { card ->
            val isPublished = card.status == "published"
            val previewBrush = when (card.themeId) {
                "gold" -> Brush.horizontalGradient(listOf(Color(0xFFB45309), Color(0xFFD97706)))
                "midnight" -> Brush.horizontalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B)))
                "amber" -> Brush.horizontalGradient(listOf(Color(0xFF78350F), Color(0xFF9A3412)))
                else -> Brush.horizontalGradient(listOf(Color(0xFF0F5132), Color(0xFF198754)))
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Mini visual gradient strip preview
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(previewBrush)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = card.category,
                                    color = Color(0xFFFDE68A),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = Color.Black.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (isPublished) "منشور" else "مسودة",
                                        color = Color.White,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = card.title,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "«${card.arabicText}»",
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = card.sourceRef,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row {
                            IconButton(onClick = { onToggleStatus(card) }) {
                                Icon(
                                    if (isPublished) Icons.Filled.VisibilityOff else Icons.Filled.Publish,
                                    contentDescription = "تبديل النشر",
                                    tint = IslamicGoldPrimary
                                )
                            }
                            IconButton(onClick = { onEdit(card) }) {
                                Icon(Icons.Filled.Edit, contentDescription = "تعديل", tint = IslamicGreenPrimary)
                            }
                            IconButton(onClick = { onDelete(card) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف", tint = SadafOnErrorContainer)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DawahCardEditorDialog(
    initial: RemoteDawahCard?,
    onDismiss: () -> Unit,
    onSave: (status: String, category: String, title: String, arabicText: String, sourceRef: String, themeId: String) -> Unit
) {
    var status by remember { mutableStateOf(initial?.status ?: "published") }
    var category by remember { mutableStateOf(initial?.category ?: dawahCardCategories.first()) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var arabicText by remember { mutableStateOf(initial?.arabicText ?: "") }
    var sourceRef by remember { mutableStateOf(initial?.sourceRef ?: "") }
    var themeId by remember { mutableStateOf(initial?.themeId ?: "emerald") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) "إضافة بطاقة دعوية جديدة" else "تعديل البطاقة الدعوية",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = status == "published",
                        onClick = { status = "published" },
                        label = { Text("منشور فوراً") }
                    )
                    FilterChip(
                        selected = status == "draft",
                        onClick = { status = "draft" },
                        label = { Text("مسودة") }
                    )
                }

                Text("لون خلفية البطاقة:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = IslamicGreenPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(dawahCardThemes) { (id, label) ->
                        FilterChip(
                            selected = themeId == id,
                            onClick = { themeId = id },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("التصنيف (مثل: قرآن كريم، حديث شريف)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان البطاقة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = arabicText,
                    onValueChange = { arabicText = it },
                    label = { Text("نص الآية أو الحديث أو الحكمة") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sourceRef,
                    onValueChange = { sourceRef = it },
                    label = { Text("المصدر (مثل: سورة الرعد: 28)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(status, category, title, arabicText, sourceRef, themeId) },
                enabled = title.isNotBlank() && arabicText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
            ) {
                Text("حفظ البطاقة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
internal fun AdminCoAdminsManagementTab(
    isOwnerAdmin: Boolean,
    ownerEmail: String,
    coAdmins: List<CoAdminRecord>,
    onAddCoAdmin: (uid: String, email: String, displayName: String) -> Unit,
    onRemoveCoAdmin: (CoAdminRecord) -> Unit
) {
    var uidInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = IslamicGoldLight),
                border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.ManageAccounts, contentDescription = null, tint = IslamicGoldPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "إدارة فريق مشرفي سَدْف",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = IslamicGoldDark
                        )
                    }
                    Text(
                        if (isOwnerAdmin) {
                            "بصفتك المالك الرئيسي ($ownerEmail)، يمكنك تفويض مشرفين مساعدين عبر معرّف الحساب (UID) لإدارة المحتوى، مع بقاء صلاحية إضافة أو سحب المشرفين حصرية لك على مستوى خادم Firestore."
                        } else {
                            "أنت مسجّل كمشرف مساعد. يمكنك إدارة المكتبة والمسابقات والبطاقات والإعلانات، بينما تبقى إدارة قائمة المشرفين حصرية لمالك التطبيق الرئيسي."
                        },
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }

        if (isOwnerAdmin) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "إضافة مشرف مساعد جديد",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = IslamicGreenPrimary
                        )
                        OutlinedTextField(
                            value = uidInput,
                            onValueChange = { uidInput = it },
                            label = { Text("معرّف المستخدم Firebase UID") },
                            placeholder = { Text("ينسخه المشرف من حسابه بعد تسجيل الدخول") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_coadmin_uid_input")
                        )
                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { emailInput = it },
                            label = { Text("البريد الإلكتروني للمشرف") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_coadmin_email_input")
                        )
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("الاسم الظاهر (مثل: الشيخ / المحرر العلمي)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onAddCoAdmin(uidInput.trim(), emailInput.trim(), nameInput.trim())
                                uidInput = ""
                                emailInput = ""
                                nameInput = ""
                            },
                            enabled = uidInput.trim().length >= 6 && emailInput.contains("@"),
                            colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("admin_add_coadmin_btn")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("منح صلاحية مشرف سحابي", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "المشرفون المفوّضون حالياً (${coAdmins.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = IslamicGreenPrimary
                )
            }

            if (coAdmins.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Text(
                            "لا يوجد مشرفون مساعدون مضافون حالياً. المالك الرئيسي فقط يملك صلاحية الإدارة.",
                            modifier = Modifier.padding(16.dp),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(coAdmins, key = { it.uid }) { admin ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = IslamicGreenLight,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = IslamicGreenPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    admin.displayName.ifBlank { "مشرف سَدْف" },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                if (admin.email.isNotBlank()) {
                                    Text(
                                        admin.email,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "UID: ${admin.uid}",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = { onRemoveCoAdmin(admin) }) {
                            Icon(
                                Icons.Filled.PersonRemove,
                                contentDescription = "إزالة الصلاحية",
                                tint = SadafOnErrorContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminCmsSearchAndFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    selectedFilter: String,
    onSelectFilter: (String) -> Unit,
    totalCount: Int,
    publishedCount: Int
) {
    val draftCount = (totalCount - publishedCount).coerceAtLeast(0)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(placeholder, fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(19.dp)) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "مسح", modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "الكل" to "الكل ($totalCount)",
                "منشور" to "منشور ($publishedCount)",
                "مسودة" to "مسودة ($draftCount)"
            ).forEach { (key, label) ->
                FilterChip(
                    selected = selectedFilter == key,
                    onClick = { onSelectFilter(key) },
                    label = { Text(label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IslamicGreenPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
    }
}
