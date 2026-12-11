package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.service.AdminUsersAnalyticsSummary
import com.example.service.CoAdminRecord
import com.example.service.GithubDownloadsSnapshot
import com.example.service.KhatmahCirclesStats
import com.example.service.LibraryUpdateEntry
import com.example.service.RemoteDawahCard
import com.example.service.RemoteQuizQuestion
import com.example.service.SadafAdminAnalyticsRepository
import com.example.service.SadafAdminRepository
import com.example.service.SadafAppConfig
import com.example.service.SadafSocialChannelsConfig
import com.example.service.SadafSupportConfig
import com.example.service.SupportMethodEntry
import com.example.service.safeAuthStateFlow
import com.example.service.safeFirebaseAuthOrNull
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.SadafErrorContainer
import com.example.ui.theme.SadafOnErrorContainer
import com.example.ui.theme.SadafTheme
import kotlinx.coroutines.launch

private val adminLibraryCategories = listOf(
    "التوحيد والعقيدة",
    "الفقه الإسلامي",
    "فتاوى معاصرة",
    "الحديث الشريف",
    "السيرة والتاريخ",
    "التدبر والرقائق"
)

private val adminQuizCategories = listOf(
    "التوحيد والعقيدة",
    "الفقه الميسر",
    "الحديث ومصطلحه",
    "أحكام التلاوة والتجويد",
    "علوم القرآن والأصول",
    "السيرة والتزكية",
    "الأنبياء والأقوام",
    "الصحابة والتابعون",
    "فتاوى معاصرة"
)

object SadafAdminTab {
    const val OVERVIEW = 0
    const val ANALYTICS = 1
    const val CONFIG_FLAGS = 2
    const val LIBRARY = 3
    const val QUIZ = 4
    const val DAWAH_CARDS = 5
    const val SUPPORT = 6
    const val CO_ADMINS = 7
    const val TICKETS = 8
    const val BROADCASTS = 9
    const val SOCIAL = 10
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SadafAdminScreen(
    initialTab: Int = SadafAdminTab.OVERVIEW,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentUser by remember(context) { safeAuthStateFlow(context) }
        .collectAsStateWithLifecycle(initialValue = safeFirebaseAuthOrNull(context)?.currentUser)

    var isVerifiedAdmin by remember { mutableStateOf<Boolean?>(null) }
    val adminRepo = remember(context, currentUser?.uid) {
        if (currentUser != null && safeFirebaseAuthOrNull(context) != null) {
            runCatching { SadafAdminRepository(context.applicationContext) }.getOrNull()
        } else null
    }

    LaunchedEffect(currentUser?.uid, adminRepo) {
        if (currentUser == null || adminRepo == null) {
            isVerifiedAdmin = false
        } else {
            isVerifiedAdmin = adminRepo.verifyIsAdmin(currentUser)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("لوحة إدارة تطبيق سَدْف", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            "التحميلات والمستخدمون • التحكم السحابي • v${BuildConfig.VERSION_NAME}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        when {
            isVerifiedAdmin == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = IslamicGreenPrimary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("جاري التحقق من صلاحية الإدارة...", fontSize = 13.sp)
                    }
                }
            }
            isVerifiedAdmin == false || adminRepo == null || currentUser == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                tint = IslamicGoldPrimary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text("الوصول مخصص لإدارة التطبيق فقط", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(
                                "هذه اللوحة محمية بقواعد أمان الخادم ولا يمكن فتحها إلا بحساب المدير المعتمد.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onBack,
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                            ) {
                                Text("العودة للتطبيق")
                            }
                        }
                    }
                }
            }
            else -> {
                SadafAdminDashboardContent(
                    adminRepo = adminRepo,
                    adminEmail = currentUser!!.email ?: "",
                    adminUid = currentUser!!.uid,
                    initialTab = initialTab,
                    modifier = Modifier.padding(padding)
                )
            }
        }
    }
}

@Composable
private fun SadafAdminDashboardContent(
    adminRepo: SadafAdminRepository,
    adminEmail: String,
    adminUid: String,
    initialTab: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isOwnerAdmin = remember(adminEmail) { SadafAdminRepository.isOwnerAdminEmail(adminEmail) }

    val liveConfig by remember(adminRepo) { adminRepo.observeAppConfig() }
        .collectAsStateWithLifecycle(initialValue = SadafAppConfig())
    val libraryUpdates by remember(adminRepo) { adminRepo.observeAllLibraryUpdatesForAdmin() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val remoteQuestions by remember(adminRepo) { adminRepo.observeAllRemoteQuizQuestionsForAdmin() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val dawahCards by remember(adminRepo) { adminRepo.observeAllDawahCardsForAdmin() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val liveSupportConfig by remember(adminRepo) { adminRepo.observeSupportConfig() }
        .collectAsStateWithLifecycle(initialValue = SadafSupportConfig())
    val liveSocialChannels by remember(adminRepo) { adminRepo.observeSocialChannels() }
        .collectAsStateWithLifecycle(initialValue = com.example.service.SadafRemoteConfigStore.socialChannels.value)
    val supportMethods by remember(adminRepo) { adminRepo.observeAllSupportMethodsForAdmin() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val coAdmins by remember(adminRepo, isOwnerAdmin) {
        if (isOwnerAdmin) adminRepo.observeAdminsForOwner() else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val communityRepo = remember(context) { com.example.service.SadafCommunityRepository(context.applicationContext) }
    val allTickets by remember(communityRepo) { communityRepo.observeAllTicketsForAdmin() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val allBroadcasts by remember(communityRepo) { communityRepo.observeAllBroadcastsForAdmin() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val releaseNotes by remember(communityRepo) { communityRepo.observeReleaseNotes() }
        .collectAsStateWithLifecycle(initialValue = com.example.service.ReleaseNotesConfig())

    val analyticsRepo = remember(context) { SadafAdminAnalyticsRepository(context.applicationContext) }
    val telemetryRecords by remember(analyticsRepo) { analyticsRepo.observeAllTelemetryForAdmin() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val khatmahStats by remember(analyticsRepo) { analyticsRepo.observeKhatmahCirclesStatsForAdmin() }
        .collectAsStateWithLifecycle(initialValue = KhatmahCirclesStats())
    val usersSummary = remember(telemetryRecords) {
        SadafAdminAnalyticsRepository.computeUsersAnalyticsSummary(telemetryRecords)
    }
    var githubDownloads by remember { mutableStateOf(GithubDownloadsSnapshot(isLoading = true)) }

    fun refreshGithubDownloads() {
        scope.launch {
            githubDownloads = githubDownloads.copy(isLoading = true, errorMessage = null)
            githubDownloads = analyticsRepo.fetchGithubApkDownloads()
        }
    }

    LaunchedEffect(analyticsRepo) {
        githubDownloads = githubDownloads.copy(isLoading = true, errorMessage = null)
        githubDownloads = analyticsRepo.fetchGithubApkDownloads()
    }

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, SadafAdminTab.SOCIAL)) }
    val openTicketCount = allTickets.count { it.status != "RESOLVED" }
    val tabs = listOf(
        "نظرة عامة",
        "التحميلات والمستخدمون",
        "الإعلان والأقسام",
        "المكتبة",
        "المسابقات",
        "البطاقات الدعوية",
        "الدعم والتبرع",
        "المشرفون",
        if (openTicketCount > 0) "الرسائل ($openTicketCount)" else "الرسائل والبلاغات",
        "التنبيهات والتحديثات",
        "القنوات والنشر"
    )

    var editingLibraryItem by remember { mutableStateOf<LibraryUpdateEntry?>(null) }
    var showCreateLibraryDialog by remember { mutableStateOf(false) }

    var editingQuizItem by remember { mutableStateOf<RemoteQuizQuestion?>(null) }
    var showCreateQuizDialog by remember { mutableStateOf(false) }

    var editingDawahCard by remember { mutableStateOf<RemoteDawahCard?>(null) }
    var showCreateDawahCardDialog by remember { mutableStateOf(false) }

    var editingSupportMethod by remember { mutableStateOf<SupportMethodEntry?>(null) }
    var showCreateSupportMethodDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = IslamicGreenPrimary,
            edgePadding = 12.dp
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = {
                        Text(
                            label,
                            fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp
                        )
                    },
                    modifier = Modifier.testTag("admin_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            SadafAdminTab.OVERVIEW -> AdminOverviewTab(
                adminEmail = adminEmail,
                adminUid = adminUid,
                config = liveConfig,
                usersSummary = usersSummary,
                githubDownloads = githubDownloads,
                khatmahStats = khatmahStats,
                libraryUpdates = libraryUpdates,
                remoteQuestions = remoteQuestions,
                dawahCards = dawahCards,
                coAdminsCount = coAdmins.size,
                openTicketsCount = openTicketCount,
                broadcastsCount = allBroadcasts.size,
                onJumpTab = { selectedTab = it },
                onCopyUid = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Admin UID", adminUid))
                    Toast.makeText(context, "تم نسخ معرّف المدير (UID)", Toast.LENGTH_SHORT).show()
                }
            )
            SadafAdminTab.ANALYTICS -> AdminAnalyticsDashboardTab(
                usersSummary = usersSummary,
                githubDownloads = githubDownloads,
                khatmahStats = khatmahStats,
                onRefreshDownloads = { refreshGithubDownloads() }
            )
            SadafAdminTab.CONFIG_FLAGS -> AdminConfigAndFlagsTab(
                liveConfig = liveConfig,
                onSave = { updated ->
                    scope.launch {
                        val res = adminRepo.saveAppConfig(updated)
                        if (res.isSuccess) {
                            Toast.makeText(context, "تم حفظ وتعميم إعدادات التطبيق فوراً ✓", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "تعذر الحفظ: ${res.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            )
            SadafAdminTab.LIBRARY -> AdminLibraryCmsTab(
                updates = libraryUpdates,
                onAddNew = { showCreateLibraryDialog = true },
                onEdit = { editingLibraryItem = it },
                onToggleStatus = { item ->
                    scope.launch {
                        val nextStatus = if (item.status == "published") "draft" else "published"
                        val res = adminRepo.saveLibraryUpdate(
                            existingId = item.id,
                            status = nextStatus,
                            category = item.category,
                            title = item.title,
                            summary = item.summary,
                            body = item.body,
                            dalil = item.dalil,
                            sourceRef = item.sourceRef
                        )
                        if (res.isSuccess) {
                            Toast.makeText(
                                context,
                                if (nextStatus == "published") "تم النشر للمستخدمين ✓" else "تم التحويل إلى مسودة",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                },
                onDelete = { item ->
                    scope.launch {
                        val res = adminRepo.deleteLibraryUpdate(item.id)
                        if (res.isSuccess) {
                            Toast.makeText(context, "تم حذف التحديث العلمي", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
            SadafAdminTab.QUIZ -> AdminQuizBankCmsTab(
                questions = remoteQuestions,
                onAddNew = { showCreateQuizDialog = true },
                onEdit = { editingQuizItem = it },
                onToggleStatus = { item ->
                    scope.launch {
                        val nextStatus = if (item.status == "published") "draft" else "published"
                        val res = adminRepo.saveRemoteQuizQuestion(
                            existingId = item.id,
                            status = nextStatus,
                            category = item.category,
                            difficulty = item.difficulty,
                            question = item.question,
                            options = item.options,
                            correctIndex = item.correctIndex.toInt(),
                            dalilExplanation = item.dalilExplanation
                        )
                        if (res.isSuccess) {
                            Toast.makeText(
                                context,
                                if (nextStatus == "published") "تم نشر السؤال للمستخدمين ✓" else "تم تحويل السؤال لمسودة",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                },
                onDelete = { item ->
                    scope.launch {
                        val res = adminRepo.deleteRemoteQuizQuestion(item.id)
                        if (res.isSuccess) {
                            Toast.makeText(context, "تم حذف السؤال من البنك السحابي", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
            SadafAdminTab.DAWAH_CARDS -> AdminDawahCardsCmsTab(
                cards = dawahCards,
                onAddNew = { showCreateDawahCardDialog = true },
                onEdit = { editingDawahCard = it },
                onToggleStatus = { card ->
                    scope.launch {
                        val nextStatus = if (card.status == "published") "draft" else "published"
                        val res = adminRepo.saveDawahCard(
                            existingId = card.id,
                            status = nextStatus,
                            category = card.category,
                            title = card.title,
                            arabicText = card.arabicText,
                            sourceRef = card.sourceRef,
                            themeId = card.themeId
                        )
                        if (res.isSuccess) {
                            Toast.makeText(
                                context,
                                if (nextStatus == "published") "تم نشر البطاقة الدعوية ✓" else "تم إخفاء البطاقة كمسودة",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                },
                onDelete = { card ->
                    scope.launch {
                        val res = adminRepo.deleteDawahCard(card.id)
                        if (res.isSuccess) {
                            Toast.makeText(context, "تم حذف البطاقة الدعوية", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
            SadafAdminTab.SUPPORT -> AdminSupportManagementTab(
                liveSupportConfig = liveSupportConfig,
                methods = supportMethods,
                onSaveConfig = { updated ->
                    scope.launch {
                        val res = adminRepo.saveSupportConfig(updated)
                        if (res.isSuccess) {
                            Toast.makeText(context, "تم حفظ إعدادات صفحة الدعم فوراً ✓", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, res.exceptionOrNull()?.localizedMessage ?: "تعذر الحفظ", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onAddMethod = { showCreateSupportMethodDialog = true },
                onEditMethod = { editingSupportMethod = it },
                onToggleMethodStatus = { item ->
                    scope.launch {
                        val nextStatus = if (item.status == "published") "draft" else "published"
                        val res = adminRepo.saveSupportMethod(
                            existingId = item.id,
                            status = nextStatus,
                            title = item.title,
                            methodType = item.methodType,
                            accountHolder = item.accountHolder,
                            accountNumber = item.accountNumber,
                            paymentUrl = item.paymentUrl,
                            instructions = item.instructions,
                            sortOrder = item.sortOrder.toInt()
                        )
                        if (res.isSuccess) {
                            Toast.makeText(
                                context,
                                if (nextStatus == "published") "تم نشر وسيلة الدعم ✓" else "تم إخفاء وسيلة الدعم",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                },
                onDeleteMethod = { item ->
                    scope.launch {
                        val res = adminRepo.deleteSupportMethod(item.id)
                        if (res.isSuccess) {
                            Toast.makeText(context, "تم حذف وسيلة الدعم", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
            SadafAdminTab.CO_ADMINS -> AdminCoAdminsManagementTab(
                isOwnerAdmin = isOwnerAdmin,
                ownerEmail = SadafAdminRepository.OWNER_ADMIN_EMAIL,
                coAdmins = coAdmins,
                onAddCoAdmin = { uid, email, name ->
                    scope.launch {
                        val res = adminRepo.addCoAdmin(uid, email, name)
                        if (res.isSuccess) {
                            Toast.makeText(context, "تم منح صلاحية المشرف بنجاح ✓", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, res.exceptionOrNull()?.localizedMessage ?: "تعذر إضافة المشرف", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onRemoveCoAdmin = { rec ->
                    scope.launch {
                        val res = adminRepo.removeCoAdmin(rec.uid)
                        if (res.isSuccess) {
                            Toast.makeText(context, "تم سحب صلاحية المشرف", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, res.exceptionOrNull()?.localizedMessage ?: "تعذر سحب الصلاحية", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            )
            SadafAdminTab.TICKETS -> AdminFeedbackInboxTab(
                tickets = allTickets,
                communityRepo = communityRepo
            )
            SadafAdminTab.BROADCASTS -> AdminBroadcastsAndChangelogTab(
                adminEmail = adminEmail,
                broadcasts = allBroadcasts,
                releaseNotes = releaseNotes,
                communityRepo = communityRepo
            )
            SadafAdminTab.SOCIAL -> AdminSocialPublisherTab(
                liveSocialChannels = liveSocialChannels,
                onSaveSocialChannels = { updated ->
                    scope.launch {
                        val res = adminRepo.saveSocialChannels(context.applicationContext, updated)
                        if (res.isSuccess) {
                            Toast.makeText(context, "تم حفظ وتعميم روابط القنوات فوراً ✓", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(
                                context,
                                res.exceptionOrNull()?.localizedMessage ?: "تعذر حفظ روابط القنوات",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            )
        }
    }

    if (showCreateDawahCardDialog || editingDawahCard != null) {
        DawahCardEditorDialog(
            initial = editingDawahCard,
            onDismiss = {
                showCreateDawahCardDialog = false
                editingDawahCard = null
            },
            onSave = { status, category, title, arabicText, sourceRef, themeId ->
                val targetId = editingDawahCard?.id
                scope.launch {
                    val res = adminRepo.saveDawahCard(
                        existingId = targetId,
                        status = status,
                        category = category,
                        title = title,
                        arabicText = arabicText,
                        sourceRef = sourceRef,
                        themeId = themeId
                    )
                    if (res.isSuccess) {
                        Toast.makeText(context, "تم حفظ البطاقة الدعوية سحابياً ✓", Toast.LENGTH_SHORT).show()
                        showCreateDawahCardDialog = false
                        editingDawahCard = null
                    } else {
                        Toast.makeText(context, res.exceptionOrNull()?.localizedMessage ?: "خطأ في الحفظ", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    if (showCreateSupportMethodDialog || editingSupportMethod != null) {
        AdminSupportMethodEditorDialog(
            initial = editingSupportMethod,
            onDismiss = {
                showCreateSupportMethodDialog = false
                editingSupportMethod = null
            },
            onSave = { status, title, methodType, holder, number, url, instructions, sortOrder ->
                val targetId = editingSupportMethod?.id
                scope.launch {
                    val res = adminRepo.saveSupportMethod(
                        existingId = targetId,
                        status = status,
                        title = title,
                        methodType = methodType,
                        accountHolder = holder,
                        accountNumber = number,
                        paymentUrl = url,
                        instructions = instructions,
                        sortOrder = sortOrder
                    )
                    if (res.isSuccess) {
                        Toast.makeText(context, "تم حفظ وسيلة الدعم سحابياً ✓", Toast.LENGTH_SHORT).show()
                        showCreateSupportMethodDialog = false
                        editingSupportMethod = null
                    } else {
                        Toast.makeText(context, res.exceptionOrNull()?.localizedMessage ?: "خطأ في الحفظ", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    if (showCreateLibraryDialog || editingLibraryItem != null) {
        LibraryUpdateEditorDialog(
            initial = editingLibraryItem,
            onDismiss = {
                showCreateLibraryDialog = false
                editingLibraryItem = null
            },
            onSave = { status, category, title, summary, body, dalil, sourceRef ->
                val targetId = editingLibraryItem?.id
                scope.launch {
                    val res = adminRepo.saveLibraryUpdate(
                        existingId = targetId,
                        status = status,
                        category = category,
                        title = title,
                        summary = summary,
                        body = body,
                        dalil = dalil,
                        sourceRef = sourceRef
                    )
                    if (res.isSuccess) {
                        Toast.makeText(context, "تم حفظ المحتوى العلمي سحابياً ✓", Toast.LENGTH_SHORT).show()
                        showCreateLibraryDialog = false
                        editingLibraryItem = null
                    } else {
                        Toast.makeText(context, res.exceptionOrNull()?.localizedMessage ?: "خطأ في الحفظ", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    if (showCreateQuizDialog || editingQuizItem != null) {
        RemoteQuizEditorDialog(
            initial = editingQuizItem,
            onDismiss = {
                showCreateQuizDialog = false
                editingQuizItem = null
            },
            onSave = { status, category, difficulty, question, options, correctIndex, dalil ->
                val targetId = editingQuizItem?.id
                scope.launch {
                    val res = adminRepo.saveRemoteQuizQuestion(
                        existingId = targetId,
                        status = status,
                        category = category,
                        difficulty = difficulty,
                        question = question,
                        options = options,
                        correctIndex = correctIndex,
                        dalilExplanation = dalil
                    )
                    if (res.isSuccess) {
                        Toast.makeText(context, "تم حفظ السؤال في بنك المسابقات السحابي ✓", Toast.LENGTH_SHORT).show()
                        showCreateQuizDialog = false
                        editingQuizItem = null
                    } else {
                        Toast.makeText(context, res.exceptionOrNull()?.localizedMessage ?: "خطأ في الحفظ", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }
}

@Composable
private fun AdminOverviewTab(
    adminEmail: String,
    adminUid: String,
    config: SadafAppConfig,
    usersSummary: AdminUsersAnalyticsSummary,
    githubDownloads: GithubDownloadsSnapshot,
    khatmahStats: KhatmahCirclesStats,
    libraryUpdates: List<LibraryUpdateEntry>,
    remoteQuestions: List<RemoteQuizQuestion>,
    dawahCards: List<RemoteDawahCard>,
    coAdminsCount: Int,
    openTicketsCount: Int = 0,
    broadcastsCount: Int = 0,
    onJumpTab: (Int) -> Unit,
    onCopyUid: () -> Unit
) {
    val publishedUpdates = libraryUpdates.count { it.status == "published" }
    val draftUpdates = libraryUpdates.count { it.status != "published" }
    val publishedQuestions = remoteQuestions.count { it.status == "published" }
    val publishedCards = dawahCards.count { it.status == "published" }
    val activeFeaturesCount = listOf(
        config.enableQuizGame,
        config.enableHifzStudio,
        config.enableZakatSeasons,
        config.enableCardStudio,
        config.enableMosqueFinder,
        config.enableSupportPage,
        config.enableTajweedCoach,
        config.enableMaherVoice,
        config.enableHijriCalendar,
        config.enableKhatmahCircles,
        config.enableLearningPaths,
        config.enableWorshipTracker
    ).count { it }
    val isDark = MaterialTheme.colorScheme.surface.red < 0.35f

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
                                listOf(SadafTheme.colors.heroGradientStart, SadafTheme.colors.heroGradientEnd)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = Color(0xFFFDE68A))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("حساب المدير المعتمد", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    color = Color(0xFFFDE68A),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(adminEmail.ifBlank { "مدير سَدْف" }, color = Color(0xFFFDE68A), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "UID: ${adminUid.take(14)}...",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.5.sp
                            )
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable(onClick = onCopyUid)
                            ) {
                                Text(
                                    "نسخ UID",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Real-Time Downloads & Active Users Headline KPIs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminStatTile(
                    icon = Icons.Filled.Download,
                    value = if (githubDownloads.isLoading && githubDownloads.releases.isEmpty()) "..." else "${githubDownloads.totalApkDownloads} تحميل",
                    label = "إجمالي تحميلات التطبيق (GitHub APK)",
                    onClick = { onJumpTab(SadafAdminTab.ANALYTICS) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_overview_downloads_tile")
                )
                AdminStatTile(
                    icon = Icons.Filled.Groups,
                    value = "${usersSummary.totalRegisteredUsers} مستخدم",
                    label = "متصل الآن: ${usersSummary.onlineNowCount} • اليوم: ${usersSummary.dailyActiveUsers}",
                    onClick = { onJumpTab(SadafAdminTab.ANALYTICS) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_overview_active_users_tile")
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminStatTile(
                    icon = Icons.Filled.Insights,
                    value = "${usersSummary.monthlyActiveUsers} شهرياً",
                    label = "نشطون أسبوعياً: ${usersSummary.weeklyActiveUsers} • حلقات الختمة: ${khatmahStats.totalCircles}",
                    onClick = { onJumpTab(SadafAdminTab.ANALYTICS) },
                    modifier = Modifier.weight(1f)
                )
                AdminStatTile(
                    icon = Icons.Filled.ToggleOn,
                    value = "$activeFeaturesCount / 12",
                    label = "الأقسام والميزات المفعّلة عن بُعد",
                    onClick = { onJumpTab(SadafAdminTab.CONFIG_FLAGS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminStatTile(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    value = "$publishedUpdates منشور",
                    label = "تحديثات المكتبة ($draftUpdates مسودة)",
                    onClick = { onJumpTab(SadafAdminTab.LIBRARY) },
                    modifier = Modifier.weight(1f)
                )
                AdminStatTile(
                    icon = Icons.Filled.Quiz,
                    value = "+$publishedQuestions سؤال",
                    label = "أسئلة المسابقات السحابية",
                    onClick = { onJumpTab(SadafAdminTab.QUIZ) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminStatTile(
                    icon = Icons.Filled.MarkEmailUnread,
                    value = "$openTicketsCount مفتوح",
                    label = "رسائل وبلاغات المستخدمين",
                    onClick = { onJumpTab(SadafAdminTab.TICKETS) },
                    modifier = Modifier.weight(1f)
                )
                AdminStatTile(
                    icon = Icons.Filled.Campaign,
                    value = "$broadcastsCount تنبيه",
                    label = "التنبيهات الموسمية والتحديثات",
                    onClick = { onJumpTab(SadafAdminTab.BROADCASTS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminStatTile(
                    icon = Icons.Filled.Style,
                    value = "$publishedCards بطاقة",
                    label = "البطاقات الدعوية السحابية",
                    onClick = { onJumpTab(SadafAdminTab.DAWAH_CARDS) },
                    modifier = Modifier.weight(1f)
                )
                AdminStatTile(
                    icon = Icons.Filled.ManageAccounts,
                    value = "$coAdminsCount مشرف",
                    label = "فريق المشرفين المفوّضين",
                    onClick = { onJumpTab(SadafAdminTab.CO_ADMINS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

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
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = IslamicGoldPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "أمان واستدامة إدارة سَدْف",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = if (isDark) Color(0xFFFCD34D) else IslamicGoldDark
                        )
                    }
                    Text(
                        "• كل تعديل هنا محمي بقواعد أمان الخادم ويصل للمستخدمين لحظياً دون الحاجة لإصدار نسخة جديدة.\n• يمكنك متابعة عدد التحميلات والمستخدمين الفعليين (اليوم/الأسبوع/الشهر) والتحكم بجميع أقسام التطبيق الـ ١٢ من هذه اللوحة.",
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        color = if (isDark) Color(0xFFFEF3C7) else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminStatTile(
    icon: ImageVector,
    value: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(shape = CircleShape, color = IslamicGreenLight, modifier = Modifier.size(36.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = IslamicGreenPrimary, modifier = Modifier.size(20.dp))
                }
            }
            Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = IslamicGreenPrimary)
            Text(label, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

@Composable
private fun AdminConfigAndFlagsTab(
    liveConfig: SadafAppConfig,
    onSave: (SadafAppConfig) -> Unit
) {
    var announcementActive by remember(liveConfig) { mutableStateOf(liveConfig.announcementActive) }
    var announcementBadge by remember(liveConfig) { mutableStateOf(liveConfig.announcementBadge.ifBlank { "موسم طاعة" }) }
    var announcementTitle by remember(liveConfig) { mutableStateOf(liveConfig.announcementTitle) }
    var announcementBody by remember(liveConfig) { mutableStateOf(liveConfig.announcementBody) }
    var announcementLinkUrl by remember(liveConfig) { mutableStateOf(liveConfig.announcementLinkUrl) }
    var maintenanceNotice by remember(liveConfig) { mutableStateOf(liveConfig.maintenanceNotice) }
    var dailyWisdom by remember(liveConfig) { mutableStateOf(liveConfig.dailyWisdomMessage) }
    var minVersion by remember(liveConfig) { mutableStateOf(liveConfig.minRecommendedVersion.ifBlank { BuildConfig.VERSION_NAME }) }
    var enableQuiz by remember(liveConfig) { mutableStateOf(liveConfig.enableQuizGame) }
    var enableHifz by remember(liveConfig) { mutableStateOf(liveConfig.enableHifzStudio) }
    var enableZakat by remember(liveConfig) { mutableStateOf(liveConfig.enableZakatSeasons) }
    var enableCards by remember(liveConfig) { mutableStateOf(liveConfig.enableCardStudio) }
    var enableMosque by remember(liveConfig) { mutableStateOf(liveConfig.enableMosqueFinder) }
    var enableSupport by remember(liveConfig) { mutableStateOf(liveConfig.enableSupportPage) }
    var enableTajweedCoach by remember(liveConfig) { mutableStateOf(liveConfig.enableTajweedCoach) }
    var enableMaherVoice by remember(liveConfig) { mutableStateOf(liveConfig.enableMaherVoice) }
    var enableHijriCalendar by remember(liveConfig) { mutableStateOf(liveConfig.enableHijriCalendar) }
    var enableKhatmahCircles by remember(liveConfig) { mutableStateOf(liveConfig.enableKhatmahCircles) }
    var enableLearningPaths by remember(liveConfig) { mutableStateOf(liveConfig.enableLearningPaths) }
    var enableWorshipTracker by remember(liveConfig) { mutableStateOf(liveConfig.enableWorshipTracker) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                        Text("الشريط الإعلاني والموسمي بالرئيسية", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = IslamicGreenPrimary)
                        Text("يظهر في أعلى الشاشة الرئيسية للمستخدمين", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = announcementActive, onCheckedChange = { announcementActive = it })
                }

                OutlinedTextField(
                    value = announcementBadge,
                    onValueChange = { announcementBadge = it },
                    label = { Text("الشارة (مثل: رمضان • تحديث • تنبيه)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = announcementTitle,
                    onValueChange = { announcementTitle = it },
                    label = { Text("عنوان الإعلان أو الرسالة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = announcementBody,
                    onValueChange = { announcementBody = it },
                    label = { Text("تفاصيل الرسالة للمستخدمين") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dailyWisdom,
                    onValueChange = { dailyWisdom = it },
                    label = { Text("رسالة / حكمة اليوم المميزة بالرئيسية (اختياري)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = announcementLinkUrl,
                    onValueChange = { announcementLinkUrl = it },
                    label = { Text("رابط اختياري (مثل رابط إصدار APK جديد)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = maintenanceNotice,
                    onValueChange = { maintenanceNotice = it },
                    label = { Text("ملاحظة صيانة/حالة الخدمة (اتركها فارغة للوضع العادي)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = minVersion,
                    onValueChange = { minVersion = it },
                    label = { Text("الإصدار الموصى به (مثل 1.0 أو 1.2)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("التحكم بجميع أقسام وميزات التطبيق (١٢ قسماً)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = IslamicGreenPrimary)
                AdminToggleRow("تفعيل المُعلِّم التفاعلي للتجويد بالصوت", enableTajweedCoach) { enableTajweedCoach = it }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AdminToggleRow("تفعيل التسميع الصوتي المباشر (ماهر)", enableMaherVoice) { enableMaherVoice = it }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AdminToggleRow("تفعيل التقويم الهجري وإمساكية رمضان", enableHijriCalendar) { enableHijriCalendar = it }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AdminToggleRow("تفعيل حلقات الختمة الجماعية والعائلية", enableKhatmahCircles) { enableKhatmahCircles = it }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AdminToggleRow("تفعيل متابع العبادات والقضاء الشهري", enableWorshipTracker) { enableWorshipTracker = it }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AdminToggleRow("تفعيل المسارات التعليمية والشهادات", enableLearningPaths) { enableLearningPaths = it }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AdminToggleRow("تفعيل بنك المسابقات التفاعلي", enableQuiz) { enableQuiz = it }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AdminToggleRow("تفعيل استوديو التحفيظ والمراجعة الذكية", enableHifz) { enableHifz = it }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AdminToggleRow("تفعيل حاسبة الزكاة ومواسم الطاعات", enableZakat) { enableZakat = it }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AdminToggleRow("تفعيل استوديو البطاقات المصوّرة", enableCards) { enableCards = it }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AdminToggleRow("تفعيل خريطة ورادار أقرب مسجد", enableMosque) { enableMosque = it }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AdminToggleRow("تفعيل بطاقة الدعم والتبرع بالرئيسية", enableSupport) { enableSupport = it }
            }
        }

        Button(
            onClick = {
                onSave(
                    liveConfig.copy(
                        announcementActive = announcementActive,
                        announcementBadge = announcementBadge,
                        announcementTitle = announcementTitle,
                        announcementBody = announcementBody,
                        announcementLinkUrl = announcementLinkUrl,
                        maintenanceNotice = maintenanceNotice,
                        dailyWisdomMessage = dailyWisdom,
                        minRecommendedVersion = minVersion,
                        enableQuizGame = enableQuiz,
                        enableHifzStudio = enableHifz,
                        enableZakatSeasons = enableZakat,
                        enableCardStudio = enableCards,
                        enableMosqueFinder = enableMosque,
                        enableSupportPage = enableSupport,
                        enableTajweedCoach = enableTajweedCoach,
                        enableMaherVoice = enableMaherVoice,
                        enableHijriCalendar = enableHijriCalendar,
                        enableKhatmahCircles = enableKhatmahCircles,
                        enableLearningPaths = enableLearningPaths,
                        enableWorshipTracker = enableWorshipTracker
                    )
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("admin_save_config_btn")
        ) {
            Icon(Icons.Filled.CloudUpload, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("حفظ وتعميم الإعدادات سحابياً", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun AdminToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AdminLibraryCmsTab(
    updates: List<LibraryUpdateEntry>,
    onAddNew: () -> Unit,
    onEdit: (LibraryUpdateEntry) -> Unit,
    onToggleStatus: (LibraryUpdateEntry) -> Unit,
    onDelete: (LibraryUpdateEntry) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("الكل") }
    val filteredUpdates = remember(updates, searchQuery, statusFilter) {
        val q = searchQuery.trim()
        updates.filter { item ->
            val matchesStatus = when (statusFilter) {
                "منشور" -> item.status == "published"
                "مسودة" -> item.status != "published"
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.summary.contains(q, ignoreCase = true) ||
                item.category.contains(q, ignoreCase = true)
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
                    .testTag("admin_add_library_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("إضافة درس أو فتوى أو فائدة جديدة للمكتبة", fontWeight = FontWeight.Bold)
            }
        }

        item {
            AdminCmsSearchAndFilterBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "ابحث في التحديثات والدروس السحابية...",
                selectedFilter = statusFilter,
                onSelectFilter = { statusFilter = it },
                totalCount = updates.size,
                publishedCount = updates.count { it.status == "published" }
            )
        }

        if (filteredUpdates.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        if (updates.isEmpty()) {
                            "لا توجد تحديثات سحابية مضافة بعد. اضغط الزر أعلاه لنشر أول فائدة أو درس علمي موثّق."
                        } else {
                            "لا توجد تحديثات مطابقة للبحث أو التصفية الحالية."
                        },
                        modifier = Modifier.padding(16.dp),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(filteredUpdates, key = { it.id }) { item ->
            val isPublished = item.status == "published"
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = if (isPublished) IslamicGreenLight else IslamicGoldLight,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    if (isPublished) "منشور" else "مسودة",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPublished) IslamicGreenPrimary else IslamicGoldDark,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    item.category,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Row {
                            IconButton(onClick = { onToggleStatus(item) }) {
                                Icon(
                                    if (isPublished) Icons.Filled.VisibilityOff else Icons.Filled.Publish,
                                    contentDescription = "تبديل النشر",
                                    tint = IslamicGoldPrimary
                                )
                            }
                            IconButton(onClick = { onEdit(item) }) {
                                Icon(Icons.Filled.Edit, contentDescription = "تعديل", tint = IslamicGreenPrimary)
                            }
                            IconButton(onClick = { onDelete(item) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف", tint = SadafOnErrorContainer)
                            }
                        }
                    }
                    Text(item.title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        item.summary,
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminQuizBankCmsTab(
    questions: List<RemoteQuizQuestion>,
    onAddNew: () -> Unit,
    onEdit: (RemoteQuizQuestion) -> Unit,
    onToggleStatus: (RemoteQuizQuestion) -> Unit,
    onDelete: (RemoteQuizQuestion) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("الكل") }
    val filteredQuestions = remember(questions, searchQuery, statusFilter) {
        val q = searchQuery.trim()
        questions.filter { item ->
            val matchesStatus = when (statusFilter) {
                "منشور" -> item.status == "published"
                "مسودة" -> item.status != "published"
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                item.question.contains(q, ignoreCase = true) ||
                item.category.contains(q, ignoreCase = true)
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
                    .testTag("admin_add_quiz_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("إضافة سؤال شرعي جديد لبنك المسابقات", fontWeight = FontWeight.Bold)
            }
        }

        item {
            AdminCmsSearchAndFilterBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "ابحث في أسئلة المسابقات السحابية...",
                selectedFilter = statusFilter,
                onSelectFilter = { statusFilter = it },
                totalCount = questions.size,
                publishedCount = questions.count { it.status == "published" }
            )
        }

        if (filteredQuestions.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        if (questions.isEmpty()) {
                            "البنك المدمج يحتوي حالياً على 104 أسئلة موثّقة. أضف أسئلة سحابية جديدة هنا وستندمج تلقائياً في لعبة المسابقات لجميع المستخدمين."
                        } else {
                            "لا توجد أسئلة مطابقة للبحث أو التصفية الحالية."
                        },
                        modifier = Modifier.padding(16.dp),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(filteredQuestions, key = { it.id }) { item ->
            val isPublished = item.status == "published"
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = if (isPublished) IslamicGreenLight else IslamicGoldLight,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    if (isPublished) "منشور" else "مسودة",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPublished) IslamicGreenPrimary else IslamicGoldDark,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    item.category,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Surface(color = IslamicGoldLight, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    item.difficulty,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IslamicGoldDark,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Row {
                            IconButton(onClick = { onToggleStatus(item) }) {
                                Icon(
                                    if (isPublished) Icons.Filled.VisibilityOff else Icons.Filled.Publish,
                                    contentDescription = "تبديل النشر",
                                    tint = IslamicGoldPrimary
                                )
                            }
                            IconButton(onClick = { onEdit(item) }) {
                                Icon(Icons.Filled.Edit, contentDescription = "تعديل", tint = IslamicGreenPrimary)
                            }
                            IconButton(onClick = { onDelete(item) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف", tint = SadafOnErrorContainer)
                            }
                        }
                    }
                    Text(item.question, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                    val correctText = item.options.getOrNull(item.correctIndex.toInt()) ?: ""
                    if (correctText.isNotBlank()) {
                        Text("✓ الإجابة الصحيحة: $correctText", fontSize = 12.5.sp, color = IslamicGreenPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryUpdateEditorDialog(
    initial: LibraryUpdateEntry?,
    onDismiss: () -> Unit,
    onSave: (status: String, category: String, title: String, summary: String, body: String, dalil: String, sourceRef: String) -> Unit
) {
    var status by remember { mutableStateOf(initial?.status ?: "published") }
    var category by remember { mutableStateOf(initial?.category ?: adminLibraryCategories.first()) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var summary by remember { mutableStateOf(initial?.summary ?: "") }
    var body by remember { mutableStateOf(initial?.body ?: "") }
    var dalil by remember { mutableStateOf(initial?.dalil ?: "") }
    var sourceRef by remember { mutableStateOf(initial?.sourceRef ?: "اللجنة العلمية لتطبيق سَدْف") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) "إضافة تحديث علمي جديد" else "تعديل التحديث العلمي",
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
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("القسم العلمي") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("العنوان") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("ملخص مختصر") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("النص الكامل") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dalil, onValueChange = { dalil = it }, label = { Text("الدليل من القرآن أو السنة") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = sourceRef, onValueChange = { sourceRef = it }, label = { Text("المرجع / المصدر") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(status, category, title, summary, body, dalil, sourceRef) },
                enabled = title.isNotBlank() && summary.isNotBlank() && body.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
            ) {
                Text("حفظ ونشر")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun RemoteQuizEditorDialog(
    initial: RemoteQuizQuestion?,
    onDismiss: () -> Unit,
    onSave: (status: String, category: String, difficulty: String, question: String, options: List<String>, correctIndex: Int, dalil: String) -> Unit
) {
    var status by remember { mutableStateOf(initial?.status ?: "published") }
    var category by remember { mutableStateOf(initial?.category ?: adminQuizCategories.first()) }
    var difficulty by remember { mutableStateOf(initial?.difficulty ?: "متوسط") }
    var question by remember { mutableStateOf(initial?.question ?: "") }
    var opt0 by remember { mutableStateOf(initial?.options?.getOrNull(0) ?: "") }
    var opt1 by remember { mutableStateOf(initial?.options?.getOrNull(1) ?: "") }
    var opt2 by remember { mutableStateOf(initial?.options?.getOrNull(2) ?: "") }
    var opt3 by remember { mutableStateOf(initial?.options?.getOrNull(3) ?: "") }
    var correctIndex by remember { mutableIntStateOf(initial?.correctIndex?.toInt()?.coerceIn(0, 3) ?: 0) }
    var dalil by remember { mutableStateOf(initial?.dalilExplanation ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) "إضافة سؤال لمسابقات سَدْف" else "تعديل سؤال المسابقة",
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
                        label = { Text("منشور فوراً", fontSize = 12.sp) }
                    )
                    FilterChip(
                        selected = status == "draft",
                        onClick = { status = "draft" },
                        label = { Text("مسودة", fontSize = 12.sp) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("سهل", "متوسط", "متقدم").forEach { diff ->
                        FilterChip(
                            selected = difficulty == diff,
                            onClick = { difficulty = diff },
                            label = { Text(diff, fontSize = 12.sp) }
                        )
                    }
                }
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("التصنيف") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = question, onValueChange = { question = it }, label = { Text("نص السؤال") }, minLines = 2, modifier = Modifier.fillMaxWidth())

                Text("اختر الدائرة بجانب الإجابة الصحيحة:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = IslamicGreenPrimary)
                listOf(
                    0 to Pair(opt0) { v: String -> opt0 = v },
                    1 to Pair(opt1) { v: String -> opt1 = v },
                    2 to Pair(opt2) { v: String -> opt2 = v },
                    3 to Pair(opt3) { v: String -> opt3 = v }
                ).forEach { (idx, statePair) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = correctIndex == idx, onClick = { correctIndex = idx })
                        OutlinedTextField(
                            value = statePair.first,
                            onValueChange = statePair.second,
                            label = { Text("الخيار ${idx + 1}") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(value = dalil, onValueChange = { dalil = it }, label = { Text("الدليل والشرح العلمي") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(status, category, difficulty, question, listOf(opt0, opt1, opt2, opt3), correctIndex, dalil)
                },
                enabled = question.trim().length >= 5 && opt0.isNotBlank() && opt1.isNotBlank() && opt2.isNotBlank() && opt3.isNotBlank() && dalil.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
            ) {
                Text("حفظ السؤال")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
