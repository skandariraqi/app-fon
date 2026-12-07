package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.SadafAdminRepository
import com.example.service.SadafRemoteConfigStore
import com.example.service.SupportMethodEntry
import com.example.service.safeAuthStateFlow
import com.example.service.safeFirebaseAuthOrNull
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.SadafTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportSadafScreen(
    onOpenSettingsForSignIn: () -> Unit = {},
    onOpenAdminSupportManager: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val supportConfig by SadafRemoteConfigStore.supportConfig.collectAsState()
    val supportMethods by SadafRemoteConfigStore.supportMethods.collectAsState()
    val currentUser by remember(context) { safeAuthStateFlow(context) }
        .collectAsStateWithLifecycle(initialValue = safeFirebaseAuthOrNull(context)?.currentUser)
    val isOwnerAdmin = SadafAdminRepository.isOwnerAdminEmail(currentUser?.email)

    var showDuaDialog by remember { mutableStateOf(false) }

    val heroStart = SadafTheme.colors.heroGradientStart
    val heroEnd = SadafTheme.colors.heroGradientEnd

    fun copyToClipboard(label: String, value: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, "تم نسخ $label بنجاح ✓", Toast.LENGTH_SHORT).show()
    }

    fun openSafeLink(url: String) {
        val safeUrl = SadafAdminRepository.sanitizeHttpsUrl(url)
        if (safeUrl == null) {
            Toast.makeText(context, "الرابط غير صالح أو غير آمن", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "تعذر فتح المتصفح على هذا الجهاز", Toast.LENGTH_SHORT).show()
        }
    }

    fun sendSupportEmail(email: String) {
        val target = email.trim().ifBlank { SadafAdminRepository.OWNER_ADMIN_EMAIL }
        runCatching {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:$target")
                putExtra(Intent.EXTRA_SUBJECT, "دعم ومساهمة في تطبيق سَدْف")
            }
            context.startActivity(Intent.createChooser(intent, "التواصل مع مطور سَدْف"))
        }.onFailure {
            copyToClipboard("البريد الإلكتروني", target)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "دعم ومساهمة في سَدْف",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "صدقة جارية • تطبيق مجاني خالٍ من الإعلانات",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("support_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "رجوع")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
        ) {
            // 1. Serene Islamic Hero Banner
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("support_hero_card"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(heroStart, heroEnd)))
                            .padding(20.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.VolunteerActivism,
                                        contentDescription = null,
                                        tint = Color(0xFFFDE68A),
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Text(
                                text = "﴿وَمَا تُنفِقُوا مِنْ خَيْرٍ فَلِأَنفُسِكُمْ﴾",
                                fontFamily = AmiriFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFDE68A),
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = supportConfig.headline.ifBlank { "ساهم في استمرارية سَدْف" },
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = supportConfig.message,
                                fontSize = 13.5.sp,
                                lineHeight = 22.sp,
                                color = Color.White.copy(alpha = 0.92f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // 2. Transparency Assurance Strip
            if (supportConfig.transparencyNote.isNotBlank()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = IslamicGreenLight,
                        border = BorderStroke(1.dp, IslamicGreenPrimary.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = IslamicGreenPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = supportConfig.transparencyNote,
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 3. Where Your Support Goes (Impact Pillars)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = IslamicGoldPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "أثر مساهمتك في مشروع سَدْف",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = IslamicGreenPrimary
                            )
                        }
                        SupportImpactRow(
                            icon = Icons.Filled.CloudQueue,
                            title = "تشغيل الخوادم والمزامنة السحابية",
                            subtitle = "تغطية تكاليف حفظ الختمات، ودفتر التدبر، والمصحف المصور دون إعلانات"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SupportImpactRow(
                            icon = Icons.Filled.GraphicEq,
                            title = "تطوير التلاوات والمحتوى العلمي",
                            subtitle = "تحسين سرعة تلاوات 80 قارئاً وتوسيع المكتبة الشرعية وبنك الأسئلة"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SupportImpactRow(
                            icon = Icons.Filled.Code,
                            title = "دعم المطور واستدامة التحديثات",
                            subtitle = "تخصيص الوقت اللازم لإضافة ميزات جديدة وإبقاء التطبيق مجانياً لكل مسلم"
                        )
                    }
                }
            }

            // 4. Direct Support Channels Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.AccountBalanceWallet,
                            contentDescription = null,
                            tint = IslamicGreenPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "وسائل الدعم المباشرة المعتمدة",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    if (isOwnerAdmin && onOpenAdminSupportManager != null) {
                        TextButton(
                            onClick = onOpenAdminSupportManager,
                            modifier = Modifier.testTag("support_admin_manage_btn")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("إدارة الوسائل", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 5. Direct Support Methods List OR Helpful Empty/Sign-in State
            if (supportMethods.isNotEmpty()) {
                items(supportMethods, key = { it.id }) { method ->
                    SupportMethodCard(
                        method = method,
                        onCopyAccount = { copyToClipboard(method.title, method.accountNumber) },
                        onOpenLink = { method.safeHttpsUrlOrNull()?.let { openSafeLink(it) } }
                    )
                }
            } else {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("support_methods_empty_card"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = IslamicGoldLight,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.Handshake,
                                        contentDescription = null,
                                        tint = IslamicGoldDark,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            if (currentUser == null) {
                                Text(
                                    text = "لعرض وسائل التحويل المباشرة الموثقة",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "سجّل الدخول بحساب Google لجلب بيانات الدعم الرسمية المحدّثة من إدارة التطبيق بأمان، أو تواصل مباشرةً مع صاحب التطبيق عبر البريد.",
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onOpenSettingsForSignIn,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                                    ) {
                                        Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("تسجيل الدخول", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { sendSupportEmail(supportConfig.contactEmail) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("راسل المطور", fontSize = 12.5.sp)
                                    }
                                }
                            } else {
                                Text(
                                    text = if (isOwnerAdmin) "لم تُضف وسائل دعم بعد" else "التواصل المباشر مع صاحب التطبيق",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (isOwnerAdmin) {
                                        "بصفتك مدير التطبيق يمكنك إضافة حساباتك (مثل زين كاش، كي كارد، FIB، PayPal، أو التحويل البنكي) من تبويب «الدعم والتبرع» في لوحة الإدارة لتظهر لجميع المستخدمين فوراً."
                                    } else {
                                        "يمكنك التواصل مباشرة مع مطور تطبيق سَدْف للمساهمة في استضافة وتطوير التطبيق، أو دعمنا عبر نشر التطبيق والدعاء الصالح."
                                    },
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                if (isOwnerAdmin && onOpenAdminSupportManager != null) {
                                    Button(
                                        onClick = onOpenAdminSupportManager,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                                    ) {
                                        Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("إضافة وسائل الدعم الآن", fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Button(
                                        onClick = { sendSupportEmail(supportConfig.contactEmail) },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                                    ) {
                                        Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("التواصل مع صاحب التطبيق", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Free Ways to Support (Sadaqah Jariyah)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Favorite,
                                contentDescription = null,
                                tint = IslamicGoldPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "طرق دعم مجانية وعظيمة الأجر",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = IslamicGreenPrimary
                            )
                        }
                        Text(
                            text = "«الدالّ على الخير كفاعله» — يمكنك مشاركة التطبيق مع أهلك وأصدقائك أو الدعاء للقائمين عليه بظهر الغيب.",
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "أشارككم تطبيق «سَدْف» الإسلامي الشامل 🕊️ — مصحف المدينة، تلاوات 80 قارئاً، مواقيت الصلاة والأذان، والمكتبة العلمية المسندة، مجاني بالكامل وخالٍ من الإعلانات. الدال على الخير كفاعله!"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "مشاركة تطبيق سَدْف"))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("support_share_app_btn"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("انشر التطبيق", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showDuaDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("support_dua_btn"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = IslamicGoldPrimary)
                            ) {
                                Icon(Icons.Filled.VolunteerActivism, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("دعاء بظهر الغيب", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }

                        // Direct Developer Email Row
                        val displayEmail = supportConfig.contactEmail.ifBlank { SadafAdminRepository.OWNER_ADMIN_EMAIL }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { sendSupportEmail(displayEmail) }
                                .testTag("support_contact_email_row"),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.MailOutline,
                                    contentDescription = null,
                                    tint = IslamicGreenPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("للاستفسار أو الرعاية والتواصل المباشر", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(displayEmail, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                }
                                IconButton(
                                    onClick = { copyToClipboard("البريد الإلكتروني", displayEmail) }
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ البريد", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDuaDialog) {
        AlertDialog(
            onDismissRequest = { showDuaDialog = false },
            icon = {
                Icon(Icons.Filled.Favorite, contentDescription = null, tint = IslamicGoldPrimary)
            },
            title = {
                Text(
                    "جزاك الله خيراً",
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = "اللهم بارك في كل من ساهم أو دعا أو نشر هذا العمل، واجعله صدقةً جاريةً وعلماً يُنتفع به في موازين حسناتنا وحسنات والدينا وجميع المسلمين، وتقبّله منا بقبولٍ حسن.\n\n«دعوةُ المرءِ المسلمِ لأخيهِ بظهرِ الغيبِ مستجابةٌ» — رواه مسلم.",
                    fontFamily = AmiriFontFamily,
                    fontSize = 17.sp,
                    lineHeight = 28.sp,
                    textAlign = TextAlign.Center
                )
            },
            confirmButton = {
                Button(
                    onClick = { showDuaDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Text("آمين يا رب العالمين")
                }
            }
        )
    }
}

@Composable
private fun SupportImpactRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = CircleShape,
            color = IslamicGreenLight,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = IslamicGreenPrimary, modifier = Modifier.size(19.dp))
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                subtitle,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SupportMethodCard(
    method: SupportMethodEntry,
    onCopyAccount: () -> Unit,
    onOpenLink: () -> Unit
) {
    val icon = when (method.methodType) {
        "bank" -> Icons.Filled.AccountBalance
        "link" -> Icons.Filled.Language
        "contact" -> Icons.Filled.ContactPhone
        else -> Icons.Filled.AccountBalanceWallet
    }
    val typeBadge = when (method.methodType) {
        "bank" -> "تحويل بنكي"
        "link" -> "رابط آمن"
        "contact" -> "تواصل مباشر"
        else -> "محفظة إلكترونية"
    }
    val safeUrl = method.safeHttpsUrlOrNull()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("support_method_card_${method.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = IslamicGoldLight,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = IslamicGoldDark, modifier = Modifier.size(22.dp))
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = method.title,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (method.accountHolder.isNotBlank()) {
                        Text(
                            text = "باسم: ${method.accountHolder}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = IslamicGreenLight
                ) {
                    Text(
                        text = typeBadge,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslamicGreenPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (method.accountNumber.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = method.accountNumber,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = onCopyAccount,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("support_copy_btn_${method.id}")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("نسخ", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (method.instructions.isNotBlank()) {
                Text(
                    text = method.instructions,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (safeUrl != null) {
                Button(
                    onClick = onOpenLink,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("support_open_url_btn_${method.id}"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("فتح رابط المساهمة الآمن", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                }
            }
        }
    }
}
