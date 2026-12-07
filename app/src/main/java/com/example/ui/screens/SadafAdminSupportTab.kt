package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.SadafAdminRepository
import com.example.service.SadafSupportConfig
import com.example.service.SupportMethodEntry
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.SadafErrorContainer
import com.example.ui.theme.SadafOnErrorContainer

private data class SupportPresetTemplate(
    val label: String,
    val title: String,
    val methodType: String,
    val instructions: String
)

private val supportPresets = listOf(
    SupportPresetTemplate("زين كاش", "زين كاش العراق (ZainCash)", "wallet", "تحويل مباشر عبر محفظة زين كاش العراق."),
    SupportPresetTemplate("كي كارد", "بطاقة كي كارد / ماستركارد", "bank", "تحويل عبر بطاقة كي كارد أو ماستركارد الرافدين."),
    SupportPresetTemplate("FIB", "مصرف العراق الأول (FIB)", "bank", "تحويل فوري عبر تطبيق مصرف العراق الأول (FIB)."),
    SupportPresetTemplate("PayPal", "PayPal للدعم الدولي", "link", "دعم مباشر وآمن عبر حساب PayPal."),
    SupportPresetTemplate("BuyMeACoffee", "Buy Me a Coffee", "link", "مساهمة سريعة عبر بطاقة الفيزا أو الماستركارد."),
    SupportPresetTemplate("تحويل IBAN", "حوالة بنكية (IBAN)", "bank", "تحويل بنكي مباشر عبر رقم الآيبان الدولي.")
)

@Composable
fun AdminSupportManagementTab(
    liveSupportConfig: SadafSupportConfig,
    methods: List<SupportMethodEntry>,
    onSaveConfig: (SadafSupportConfig) -> Unit,
    onAddMethod: () -> Unit,
    onEditMethod: (SupportMethodEntry) -> Unit,
    onToggleMethodStatus: (SupportMethodEntry) -> Unit,
    onDeleteMethod: (SupportMethodEntry) -> Unit
) {
    var enabled by remember(liveSupportConfig) { mutableStateOf(liveSupportConfig.enabled) }
    var headline by remember(liveSupportConfig) { mutableStateOf(liveSupportConfig.headline) }
    var message by remember(liveSupportConfig) { mutableStateOf(liveSupportConfig.message) }
    var transparencyNote by remember(liveSupportConfig) { mutableStateOf(liveSupportConfig.transparencyNote) }
    var contactEmail by remember(liveSupportConfig) { mutableStateOf(liveSupportConfig.contactEmail) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Support Page Settings Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("تفعيل قسم دعم التطبيق", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = IslamicGreenPrimary)
                            Text(
                                "إظهار أو إخفاء صفحة «دعم ومساهمة في سَدْف» في التطبيق",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { enabled = it },
                            modifier = Modifier.testTag("admin_support_enabled_switch")
                        )
                    }

                    OutlinedTextField(
                        value = headline,
                        onValueChange = { headline = it },
                        label = { Text("العنوان الرئيسي") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("رسالة الدعوة للمساهمة والدعم") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = transparencyNote,
                        onValueChange = { transparencyNote = it },
                        label = { Text("ملاحظة الشفافية (التطبيق مجاني والإنفاق اختياري)") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = contactEmail,
                        onValueChange = { contactEmail = it },
                        label = { Text("بريد التواصل المباشر لصاحب التطبيق") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onSaveConfig(
                                liveSupportConfig.copy(
                                    enabled = enabled,
                                    headline = headline,
                                    message = message,
                                    transparencyNote = transparencyNote,
                                    contactEmail = contactEmail
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_save_support_config_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("حفظ إعدادات صفحة الدعم", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 2. Add New Support Method CTA
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "وسائل الاستلام والدعم (${methods.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = IslamicGreenPrimary
                )
                Button(
                    onClick = onAddMethod,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGoldPrimary),
                    modifier = Modifier.testTag("admin_add_support_method_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إضافة وسيلة دعم", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
            }
        }

        if (methods.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = IslamicGoldPrimary, modifier = Modifier.size(36.dp))
                        Text("لا توجد وسائل دعم مضافة بعد", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            "أضف رقم محفظتك (مثل زين كاش، كي كارد، FIB) أو رابط PayPal / Buy Me a Coffee ليظهر للمستخدمين فوراً مع زر نسخ آمن.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(methods, key = { it.id }) { method ->
                val isPublished = method.status == "published"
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
                            Text(method.title, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, modifier = Modifier.weight(1f))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isPublished) IslamicGreenLight else IslamicGoldLight
                            ) {
                                Text(
                                    text = if (isPublished) "منشور" else "مخفي (مسودة)",
                                    color = if (isPublished) IslamicGreenPrimary else IslamicGoldDark,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (method.accountHolder.isNotBlank()) {
                            Text("المستلم: ${method.accountHolder}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (method.accountNumber.isNotBlank()) {
                            Text(
                                method.accountNumber,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = IslamicGreenPrimary
                            )
                        }
                        if (method.paymentUrl.isNotBlank()) {
                            Text(
                                method.paymentUrl,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onEditMethod(method) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 6.dp)
                            ) {
                                Text("تعديل", fontSize = 12.sp)
                            }
                            FilledTonalButton(
                                onClick = { onToggleMethodStatus(method) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 6.dp)
                            ) {
                                Text(if (isPublished) "إخفاء" else "نشر", fontSize = 12.sp)
                            }
                            IconButton(onClick = { onDeleteMethod(method) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = SadafOnErrorContainer)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminSupportMethodEditorDialog(
    initial: SupportMethodEntry?,
    onDismiss: () -> Unit,
    onSave: (
        status: String,
        title: String,
        methodType: String,
        accountHolder: String,
        accountNumber: String,
        paymentUrl: String,
        instructions: String,
        sortOrder: Int
    ) -> Unit
) {
    var status by remember { mutableStateOf(initial?.status ?: "published") }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var methodType by remember { mutableStateOf(initial?.methodType ?: "wallet") }
    var accountHolder by remember { mutableStateOf(initial?.accountHolder ?: "") }
    var accountNumber by remember { mutableStateOf(initial?.accountNumber ?: "") }
    var paymentUrl by remember { mutableStateOf(initial?.paymentUrl ?: "") }
    var instructions by remember { mutableStateOf(initial?.instructions ?: "") }
    var sortOrderText by remember { mutableStateOf((initial?.sortOrder ?: 1L).toString()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val typeOptions = listOf(
        "wallet" to "محفظة إلكترونية",
        "bank" to "بطاقة / بنك",
        "link" to "رابط دفع آمن",
        "contact" to "تواصل مباشر"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) "إضافة وسيلة دعم جديدة" else "تعديل وسيلة الدعم",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = IslamicGreenPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initial == null) {
                    Text("قوالب سريعة (اختياري):", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(supportPresets) { preset ->
                            AssistChip(
                                onClick = {
                                    title = preset.title
                                    methodType = preset.methodType
                                    instructions = preset.instructions
                                },
                                label = { Text(preset.label, fontSize = 11.5.sp) }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = status == "published",
                        onClick = { status = "published" },
                        label = { Text("منشور للمستخدمين") }
                    )
                    FilterChip(
                        selected = status == "draft",
                        onClick = { status = "draft" },
                        label = { Text("مسودة مخفية") }
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(typeOptions) { (id, label) ->
                        FilterChip(
                            selected = methodType == id,
                            onClick = { methodType = id },
                            label = { Text(label, fontSize = 11.5.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("اسم الوسيلة (مثال: زين كاش العراق)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = accountHolder,
                    onValueChange = { accountHolder = it },
                    label = { Text("اسم صاحب الحساب (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = accountNumber,
                    onValueChange = { accountNumber = it; validationError = null },
                    label = { Text("رقم المحفظة / البطاقة / IBAN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = paymentUrl,
                    onValueChange = { paymentUrl = it; validationError = null },
                    label = { Text("رابط الدفع الآمن (اختياري • يبدأ بـ https://)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("ملاحظات التحويل للمتبرع (اختياري)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sortOrderText,
                    onValueChange = { sortOrderText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("ترتيب الظهور (1 = الأول)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (validationError != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SadafErrorContainer
                    ) {
                        Text(
                            text = validationError!!,
                            color = SadafOnErrorContainer,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanNum = accountNumber.trim()
                    val cleanUrl = paymentUrl.trim()
                    when {
                        cleanTitle.isBlank() -> validationError = "يرجى إدخال اسم وسيلة الدعم."
                        cleanNum.isBlank() && cleanUrl.isBlank() -> validationError = "أدخل رقم الحساب أو رابط الدعم على الأقل."
                        cleanUrl.isNotBlank() && SadafAdminRepository.sanitizeHttpsUrl(cleanUrl) == null ->
                            validationError = "رابط الدعم يجب أن يبدأ بـ https:// وبصيغة صحيحة."
                        else -> onSave(
                            status,
                            cleanTitle,
                            methodType,
                            accountHolder.trim(),
                            cleanNum,
                            cleanUrl,
                            instructions.trim(),
                            sortOrderText.toIntOrNull()?.coerceIn(0, 100) ?: 1
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
            ) {
                Text("حفظ الوسيلة", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
