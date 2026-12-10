package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.KhatmahCircle
import com.example.service.KhatmahCirclesRepository
import com.example.service.safeAuthStateFlow
import com.example.service.safeFirebaseAuthOrNull
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KhatmahCirclesScreen(
    onOpenJuzPage: (Int) -> Unit = {},
    onOpenCloudAccount: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { KhatmahCirclesRepository(context) }
    val user by remember(context) { safeAuthStateFlow(context) }
        .collectAsState(initial = safeFirebaseAuthOrNull(context)?.currentUser)
    val uid = user?.uid.orEmpty()
    val displayName = user?.displayName?.ifBlank { null }
        ?: user?.email?.substringBefore("@")
        ?: "قارئ سَدْف"

    var circles by remember { mutableStateOf<List<KhatmahCircle>>(emptyList()) }
    var selectedCircleId by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }

    LaunchedEffect(uid) {
        if (uid.isNotBlank()) {
            repo.observeMyCircles(uid).collect { list ->
                circles = list
                if (selectedCircleId != null && list.none { it.id == selectedCircleId }) {
                    selectedCircleId = null
                }
            }
        }
    }

    val activeCircle = circles.find { it.id == selectedCircleId }

    BackHandler {
        if (activeCircle != null) {
            selectedCircleId = null
        } else {
            onBack()
        }
    }

    fun shareInvite(circle: KhatmahCircle) {
        val text = """
            📖 دعوة للمشاركة في «${circle.title}» عبر تطبيق سَدْف
            
            أُنجز حتى الآن: ${circle.completedCount} من 30 جزءاً
            🔑 كود الانضمام للحلقة: ${circle.inviteCode}
            
            افتح قسم «الختمة الجماعية» في تطبيق سَدْف وأدخل الكود أعلاه لاختيار جزئك والمشاركة معنا في الأجر.
        """.trimIndent()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة دعوة الختمة الجماعية"))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = activeCircle?.title ?: "الختمات الجماعية والعائلية",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (activeCircle != null) "كود الحلقة: ${activeCircle.inviteCode} • ${activeCircle.completedCount}/30 جزء" else "تعاونوا على البر والتقوى في ختم القرآن",
                            fontSize = 11.sp,
                            color = IslamicGreenPrimary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (activeCircle != null) selectedCircleId = null else onBack()
                        },
                        modifier = Modifier.testTag("khatmah_circles_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    if (activeCircle != null) {
                        IconButton(
                            onClick = { shareInvite(activeCircle) },
                            modifier = Modifier.testTag("khatmah_circle_share_btn")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "مشاركة كود الحلقة", tint = IslamicGoldPrimary)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (uid.isBlank()) {
            // Require Google Sign-In for real-time multi-user Firestore Khatmah Circles
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(IslamicGreenLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Groups, contentDescription = null, tint = IslamicGreenPrimary, modifier = Modifier.size(34.dp))
                        }
                        Text(
                            text = "سجّل دخولك لإنشاء أو الانضمام لختمة جماعية",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "تُحفظ الأجزاء المحجوزة والمكتملة لحظياً في السحابة ليتابع جميع أفراد العائلة والأصدقاء التقدم معاً.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp
                        )
                        Button(
                            onClick = onOpenCloudAccount,
                            colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("khatmah_circles_signin_btn")
                        ) {
                            Icon(Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("تسجيل الدخول بحساب جوجل", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            return@Scaffold
        }

        if (activeCircle == null) {
            // Circles List View
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF0A3D2C), IslamicGreenPrimary, Color(0xFF14532D))
                                    )
                                )
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "حلقات الختمة الجماعية والعائلية",
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    color = Color(0xFFFDE68A)
                                )
                                Text(
                                    text = "أنشئ ختمة جديدة للعائلة أو الأصدقاء وشارك كود الانضمام، ثم يختار كل مشارك أجزاءه من 1 إلى 30 ليظهر الإنجاز فورياً للجميع.",
                                    color = Color(0xFFD1FAE5),
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { showCreateDialog = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("create_khatmah_circle_btn"),
                                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGoldPrimary),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Filled.AddCircle, contentDescription = null, tint = Color(0xFF1E1B18), modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("إنشاء ختمة", color = Color(0xFF1E1B18), fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { showJoinDialog = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("join_khatmah_circle_btn"),
                                        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Filled.VpnKey, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("انضمام بكود", color = Color(0xFFFDE68A), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                if (circles.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.AutoStories, contentDescription = null, tint = IslamicGoldPrimary, modifier = Modifier.size(40.dp))
                                Text("لم تنضم لأي ختمة جماعية بعد", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    "ابدأ بإنشاء ختمة جديدة لعائلتك أو أدخل كود الدعوة الذي أرسله لك صديقك.",
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(circles, key = { it.id }) { circle ->
                        val progress = (circle.completedCount / 30f).coerceIn(0f, 1f)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedCircleId = circle.id }
                                .testTag("khatmah_circle_card_${circle.id}"),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(circle.title, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                                        Text(
                                            "أنشأها: ${circle.creatorName} • ${circle.memberUids.size} مشارك",
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(color = IslamicGoldLight, shape = RoundedCornerShape(10.dp)) {
                                        Text(
                                            text = circle.inviteCode,
                                            color = IslamicGoldDark,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = IslamicGreenPrimary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("المكتمل: ${circle.completedCount} من 30 جزءاً", fontSize = 12.sp, color = IslamicGreenPrimary, fontWeight = FontWeight.Bold)
                                    Text("${(progress * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = IslamicGoldDark)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Active Circle 30-Juz Grid View
            var selectedJuzForAction by remember { mutableStateOf<Int?>(null) }
            val progress = (activeCircle.completedCount / 30f).coerceIn(0f, 1f)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = IslamicGreenLight)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = if (activeCircle.completedCount >= 30) "🎉 اكتملت الختمة بحمد الله!" else "تقدم الختمة الجماعية",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = IslamicGreenPrimary
                                    )
                                    Text(
                                        text = "${activeCircle.completedCount} من 30 جزءاً مكتمل • ${activeCircle.memberUids.size} مشارك",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { shareInvite(activeCircle) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("دعوة (${activeCircle.inviteCode})", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(9.dp)
                                    .clip(RoundedCornerShape(5.dp)),
                                color = IslamicGreenPrimary,
                                trackColor = Color.White
                            )
                        }
                    }
                }

                // Legend
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        LegendDot(MaterialTheme.colorScheme.surfaceVariant, "متاح للحجز")
                        LegendDot(IslamicGoldPrimary, "محجوز للقراءة")
                        LegendDot(IslamicGreenPrimary, "مكتمل ✓")
                    }
                }

                // 30-Juz Grid (3 columns x 10 rows)
                val rows = (1..30).chunked(3)
                items(rows) { rowAjzaa ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowAjzaa.forEach { juzNum ->
                            val slot = activeCircle.assignmentForJuz(juzNum)
                            val bg = when {
                                slot == null -> MaterialTheme.colorScheme.surface
                                slot.isCompleted -> IslamicGreenPrimary
                                else -> IslamicGoldLight
                            }
                            val fg = when {
                                slot == null -> MaterialTheme.colorScheme.onSurface
                                slot.isCompleted -> Color.White
                                else -> IslamicGoldDark
                            }
                            val borderColor = when {
                                slot == null -> MaterialTheme.colorScheme.outlineVariant
                                slot.isCompleted -> IslamicGreenPrimary
                                else -> IslamicGoldPrimary
                            }

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedJuzForAction = juzNum }
                                    .testTag("khatmah_juz_slot_$juzNum"),
                                shape = RoundedCornerShape(14.dp),
                                color = bg,
                                border = BorderStroke(1.dp, borderColor)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "الجزء $juzNum",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = fg
                                    )
                                    Text(
                                        text = when {
                                            slot == null -> "متاح"
                                            slot.isCompleted -> "✓ ${slot.memberName}"
                                            else -> slot.memberName
                                        },
                                        fontSize = 10.5.sp,
                                        color = fg.copy(alpha = 0.9f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (activeCircle.creatorUid == uid) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val res = repo.deleteCircle(activeCircle.id)
                                    if (res.isSuccess) {
                                        selectedCircleId = null
                                        Toast.makeText(context, "تم حذف الحلقة", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                            border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("حذف هذه الحلقة")
                        }
                    }
                }
            }

            // Action Dialog for a tapped Juz slot
            selectedJuzForAction?.let { juzNum ->
                val slot = activeCircle.assignmentForJuz(juzNum)
                val juzStartPage = MushafProHelpers.juzList.find { it.number == juzNum }?.startPage ?: 1
                val isMine = slot?.uid == uid
                AlertDialog(
                    onDismissRequest = { selectedJuzForAction = null },
                    title = { Text("الجزء $juzNum من القرآن الكريم", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = when {
                                    slot == null -> "هذا الجزء متاح للحجز الآن. يمكنك حجزه باسمك ثم الانتقال مباشرة لقراءته في المصحف."
                                    slot.isCompleted -> "أتمّ «${slot.memberName}» قراءة هذا الجزء بحمد الله ✨"
                                    else -> "هذا الجزء محجوز حالياً باسم «${slot.memberName}»."
                                },
                                fontSize = 13.sp
                            )
                            FilledTonalButton(
                                onClick = {
                                    selectedJuzForAction = null
                                    onOpenJuzPage(juzStartPage)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("فتح الجزء $juzNum في المصحف (ص $juzStartPage)")
                            }
                        }
                    },
                    confirmButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (slot == null) {
                                Button(
                                    onClick = {
                                        selectedJuzForAction = null
                                        scope.launch {
                                            repo.updateJuzSlot(activeCircle, juzNum, uid, displayName, "CLAIM")
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGoldPrimary)
                                ) {
                                    Text("حجز الجزء", color = Color(0xFF1E1B18), fontWeight = FontWeight.Bold)
                                }
                            } else if (isMine || activeCircle.creatorUid == uid) {
                                if (!slot.isCompleted) {
                                    Button(
                                        onClick = {
                                            selectedJuzForAction = null
                                            scope.launch {
                                                repo.updateJuzSlot(activeCircle, juzNum, slot.uid, slot.memberName, "COMPLETE")
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                                    ) {
                                        Text("تمت القراءة ✓", fontWeight = FontWeight.Bold)
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        selectedJuzForAction = null
                                        scope.launch {
                                            repo.updateJuzSlot(activeCircle, juzNum, uid, displayName, "RELEASE")
                                        }
                                    }
                                ) {
                                    Text("إلغاء الحجز", color = Color(0xFFDC2626))
                                }
                            }
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { selectedJuzForAction = null }) {
                            Text("إغلاق")
                        }
                    }
                )
            }
        }
    }

    if (showCreateDialog) {
        var titleInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("إنشاء ختمة جماعية جديدة", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("اسم الختمة (مثال: ختمة العائلة في رمضان)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = !isWorking && titleInput.trim().length >= 2,
                    onClick = {
                        scope.launch {
                            isWorking = true
                            val res = repo.createCircle(uid, displayName, titleInput)
                            isWorking = false
                            res.onSuccess { created ->
                                selectedCircleId = created.id
                                showCreateDialog = false
                                Toast.makeText(context, "تم إنشاء الحلقة بنجاح! كود الدعوة: ${created.inviteCode}", Toast.LENGTH_LONG).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "تعذر إنشاء الحلقة", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Text("إنشاء الحلقة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showJoinDialog) {
        var codeInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = { Text("الانضمام إلى ختمة بكود الدعوة", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase().take(6) },
                    label = { Text("أدخل الكود المكوّن من 6 أحرف/أرقام") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = !isWorking && codeInput.trim().length == 6,
                    onClick = {
                        scope.launch {
                            isWorking = true
                            val res = repo.joinByInviteCode(uid, codeInput)
                            isWorking = false
                            res.onSuccess { joined ->
                                selectedCircleId = joined.id
                                showJoinDialog = false
                                Toast.makeText(context, "مرحباً بك في «${joined.title}» ✨", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "تعذر الانضمام للحلقة", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                ) {
                    Text("انضمام")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(11.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(text = label, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
