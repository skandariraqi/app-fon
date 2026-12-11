package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.service.CloudUiState
import com.example.service.LibraryUpdateEntry
import com.example.service.LocalTadabburEntry
import com.example.service.SadafCloudRepository
import com.example.service.SadafCloudViewModel
import com.example.service.TadabburNote
import com.example.service.UserPreferencesRepository
import com.example.service.onGoogleSignInClicked
import com.example.service.safeAuthStateFlow
import com.example.service.safeFirebaseAuthOrNull
import com.example.service.signOutFromSadafCloud
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

private val tadabburTagOptions = listOf("تدبر", "فائدة علمية", "عمل بالآية", "دعاء")

/**
 * Reusable Google Sign-In Card using Jetpack Credential Manager (GetSignInWithGoogleOption).
 */
@Composable
fun SadafGoogleSignInCard(
    title: String = "المزامنة السحابية لحساب سَدْف",
    subtitle: String = "سجّل الدخول بحساب Google لحفظ ختمتك وفواصلك وخواطرك ومفضلتك العلمية واستعادتها على أي جهاز بأمان.",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var isBrowserLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    // Complete any pending Firebase browser OAuth redirect if Activity recreated mid-flow
    LaunchedEffect(Unit) {
        val pending = safeFirebaseAuthOrNull(context)?.pendingAuthResult
        if (pending != null) {
            isBrowserLoading = true
            com.example.service.onGoogleBrowserSignInClicked(
                context = context,
                onAuthSuccess = {
                    isBrowserLoading = false
                    Toast.makeText(context, "مرحباً بك في سحابة سَدْف ☁️", Toast.LENGTH_SHORT).show()
                },
                onAuthError = { err ->
                    isBrowserLoading = false
                    authError = err
                },
                scope = scope
            )
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = IslamicGreenLight,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.CloudSync,
                            contentDescription = null,
                            tint = IslamicGreenPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = IslamicGreenPrimary
                    )
                    Text(
                        text = "اختياري • خصوصية كاملة لكل مستخدم",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (authError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFECACA)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = authError!!,
                            color = Color(0xFFB91C1C),
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                        val diagSha1 = remember(context) {
                            com.example.service.getInstalledApkSha1Fingerprint(context)
                        }
                        if (authError!!.contains("SHA-1") && !diagSha1.isNullOrBlank()) {
                            TextButton(
                                onClick = {
                                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                    cm?.setPrimaryClip(android.content.ClipData.newPlainText("Sadaf SHA-1", diagSha1))
                                    Toast.makeText(context, "تم نسخ بصمة SHA-1", Toast.LENGTH_SHORT).show()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("copy_apk_sha1_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFFB91C1C))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("نسخ بصمة SHA-1 للنسخة الحالية", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB91C1C))
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    isLoading = true
                    authError = null
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            Toast.makeText(context, "مرحباً بك في سحابة سَدْف ☁️", Toast.LENGTH_SHORT).show()
                        },
                        onAuthError = { err ->
                            isLoading = false
                            authError = err
                            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                        },
                        onAuthCancelled = { cancelHint ->
                            isLoading = false
                            if (!cancelHint.isNullOrBlank()) {
                                authError = cancelHint
                            }
                        },
                        scope = scope
                    )
                },
                enabled = !isLoading && !isBrowserLoading,
                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("google_sign_in_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("جاري تسجيل الدخول...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Filled.AccountCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("المتابعة بحساب Google للمزامنة السحابية", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            OutlinedButton(
                onClick = {
                    isBrowserLoading = true
                    authError = null
                    com.example.service.onGoogleBrowserSignInClicked(
                        context = context,
                        onAuthSuccess = {
                            isBrowserLoading = false
                            Toast.makeText(context, "تم الربط بحساب Google بنجاح ☁️", Toast.LENGTH_SHORT).show()
                        },
                        onAuthError = { err ->
                            isBrowserLoading = false
                            authError = err
                            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                        },
                        scope = scope
                    )
                },
                enabled = !isLoading && !isBrowserLoading,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    width = if (authError != null) 1.5.dp else 1.dp,
                    color = if (authError != null) IslamicGreenPrimary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("google_browser_sign_in_button")
            ) {
                if (isBrowserLoading) {
                    CircularProgressIndicator(
                        color = IslamicGreenPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("جاري فتح تسجيل الدخول الآمن...", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp), tint = IslamicGreenPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "الدخول بحساب Google عبر المتصفح الآمن",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        color = IslamicGreenPrimary
                    )
                }
            }
        }
    }
}

/**
 * Auth-gated Cloud Sync Account Card for SettingsScreen.
 * Instantiates SadafCloudViewModel ONLY when currentUser != null inside key(uid).
 */
@Composable
fun CloudSyncAccountSection(
    userPrefs: UserPreferencesRepository,
    modifier: Modifier = Modifier
) {
    val rootContext = LocalContext.current
    val currentUser by remember(rootContext) { safeAuthStateFlow(rootContext) }
        .collectAsStateWithLifecycle(initialValue = safeFirebaseAuthOrNull(rootContext)?.currentUser)

    if (currentUser == null) {
        SadafGoogleSignInCard(modifier = modifier)
    } else {
        val uid = currentUser!!.uid
        val displayName = currentUser!!.displayName?.takeIf { it.isNotBlank() }
            ?: currentUser!!.email
            ?: "مستخدم سَدْف"
        val email = currentUser!!.email ?: ""

        key(uid) {
            val context = LocalContext.current
            val appContext = context.applicationContext
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }

            val cloudVm: SadafCloudViewModel = viewModel(
                key = "sadaf_cloud_$uid",
                factory = viewModelFactory {
                    initializer {
                        SadafCloudViewModel(
                            repository = SadafCloudRepository(appContext),
                            currentUserId = uid,
                            userDisplayName = displayName
                        )
                    }
                }
            )

            val profileState by cloudVm.profileState.collectAsStateWithLifecycle()
            val isSyncing by cloudVm.isSyncing.collectAsStateWithLifecycle()
            val syncMessage by cloudVm.syncMessage.collectAsStateWithLifecycle()

            LaunchedEffect(syncMessage) {
                if (syncMessage != null) {
                    Toast.makeText(context, syncMessage, Toast.LENGTH_SHORT).show()
                    cloudVm.clearSyncMessage()
                }
            }

            Card(
                modifier = modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.2.dp, IslamicGreenPrimary.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = IslamicGreenPrimary,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = displayName.firstOrNull()?.toString() ?: "س",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (email.isNotBlank()) {
                                Text(
                                    text = email,
                                    fontSize = 11.sp,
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
                                text = "متصل ☁️",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGreenPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    when (val state = profileState) {
                        is CloudUiState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جاري قراءة النسخة السحابية...", fontSize = 12.sp)
                            }
                        }
                        is CloudUiState.Error -> {
                            Text(
                                text = state.message,
                                fontSize = 12.sp,
                                color = Color(0xFFDC2626)
                            )
                        }
                        is CloudUiState.Success -> {
                            val profile = state.data
                            if (profile != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        CloudMiniMetric("صفحات الختمة", "${profile.khatmahPagesRead}/604")
                                        CloudMiniMetric("الفواصل", "${profile.mushafBookmarks.size}")
                                        CloudMiniMetric("نقاط المسابقة", "${profile.quizXp}")
                                        CloudMiniMetric("التسبيح", "${profile.tasbihLifetimeCount}")
                                    }
                                }
                            } else {
                                Text(
                                    text = "لا توجد نسخة محفوظة بعد؛ اضغط «رفع ومزامنة الآن» لحفظ بياناتك في السحابة.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { cloudVm.syncToCloud(userPrefs) },
                            enabled = !isSyncing,
                            colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cloud_sync_upload_btn")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            } else {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("رفع ومزامنة الآن", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        val cloudProfile = (profileState as? CloudUiState.Success)?.data
                        OutlinedButton(
                            onClick = {
                                if (cloudProfile != null) {
                                    cloudVm.restoreFromCloud(cloudProfile, userPrefs)
                                }
                            },
                            enabled = cloudProfile != null && !isSyncing,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cloud_sync_restore_btn")
                        ) {
                            Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("استعادة السحابة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    var showDeleteAccountDialog by remember { mutableStateOf(false) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { showDeleteAccountDialog = true },
                            enabled = !isSyncing,
                            modifier = Modifier.testTag("cloud_delete_account_btn")
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFFB91C1C))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("حذف الحساب والبيانات", color = Color(0xFFB91C1C), fontSize = 11.5.sp)
                        }

                        TextButton(
                            onClick = {
                                signOutFromSadafCloud(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = {
                                        Toast.makeText(context, "تم تسجيل الخروج من السحابة", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            },
                            enabled = !isSyncing,
                            modifier = Modifier.testTag("cloud_sign_out_btn")
                        ) {
                            Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFFDC2626))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تسجيل الخروج", color = Color(0xFFDC2626), fontSize = 12.sp)
                        }
                    }

                    if (showDeleteAccountDialog) {
                        AlertDialog(
                            onDismissRequest = { showDeleteAccountDialog = false },
                            title = {
                                Text(
                                    text = "حذف الحساب والبيانات السحابية نهائياً؟",
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFB91C1C),
                                    fontSize = 16.sp
                                )
                            },
                            text = {
                                Text(
                                    text = "سيتم حذف ملف المزامنة السحابية، وجميع خواطر دفتر التدبر السحابي، وسجل العبادات السحابي، وحساب المصادقة الخاص بك في تطبيق «سَدْف» بشكل نهائي لا يمكن التراجع عنه.\n\nملاحظة: بياناتك المحفوظة محلياً على هذا الجهاز لن تُمس ويمكنك تصديرها كملف JSON قبل الحذف.\n\n(يمكنك أيضاً طلب الحذف عبر صفحة الويب:\nhttps://skandariraqi.github.io/app-fon/delete-account.html)",
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        showDeleteAccountDialog = false
                                        cloudVm.deleteAccountAndCloudData { success, _ ->
                                            if (success) {
                                                signOutFromSadafCloud(
                                                    credentialManager = credentialManager,
                                                    scope = scope,
                                                    onSignOutComplete = {}
                                                )
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C)),
                                    modifier = Modifier.testTag("confirm_delete_account_btn")
                                ) {
                                    Text("تأكيد الحذف النهائي", fontWeight = FontWeight.Bold)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showDeleteAccountDialog = false }) {
                                    Text("إلغاء")
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudMiniMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = IslamicGreenPrimary)
        Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Full «دفتر الخواطر والتدبرات» screen:
 * Works 100% offline with local notes AND syncs seamlessly to Firestore when signed in with Google.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TadabburJournalScreen(
    userPrefs: UserPreferencesRepository,
    onOpenPage: (Int) -> Unit,
    onShareAsCard: (noteText: String, referenceTitle: String) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    val rootContext = LocalContext.current
    val currentUser by remember(rootContext) { safeAuthStateFlow(rootContext) }
        .collectAsStateWithLifecycle(initialValue = safeFirebaseAuthOrNull(rootContext)?.currentUser)

    if (currentUser == null) {
        TadabburJournalContent(
            userPrefs = userPrefs,
            cloudNotes = emptyList(),
            isSignedIn = false,
            onSaveCloudNote = null,
            onDeleteCloudNote = null,
            onOpenPage = onOpenPage,
            onShareAsCard = onShareAsCard,
            onBack = onBack
        )
    } else {
        val uid = currentUser!!.uid
        val displayName = currentUser!!.displayName ?: "مستخدم سَدْف"
        key(uid) {
            val appContext = LocalContext.current.applicationContext
            val cloudVm: SadafCloudViewModel = viewModel(
                key = "sadaf_cloud_$uid",
                factory = viewModelFactory {
                    initializer {
                        SadafCloudViewModel(
                            repository = SadafCloudRepository(appContext),
                            currentUserId = uid,
                            userDisplayName = displayName
                        )
                    }
                }
            )
            val reflectionsState by cloudVm.reflectionsState.collectAsStateWithLifecycle()
            val cloudNotes = (reflectionsState as? CloudUiState.Success)?.data.orEmpty()

            TadabburJournalContent(
                userPrefs = userPrefs,
                cloudNotes = cloudNotes,
                isSignedIn = true,
                onSaveCloudNote = { sourceType, title, surahId, ayahNum, pageNum, text, tag ->
                    cloudVm.saveReflection(sourceType, title, surahId, ayahNum, pageNum, text, tag)
                },
                onDeleteCloudNote = { id -> cloudVm.deleteReflection(id) },
                onOpenPage = onOpenPage,
                onShareAsCard = onShareAsCard,
                onBack = onBack
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TadabburJournalContent(
    userPrefs: UserPreferencesRepository,
    cloudNotes: List<TadabburNote>,
    isSignedIn: Boolean,
    onSaveCloudNote: ((String, String, Int, Int, Int, String, String) -> Unit)?,
    onDeleteCloudNote: ((String) -> Unit)?,
    onOpenPage: (Int) -> Unit,
    onShareAsCard: (String, String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val settings by userPrefs.settings.collectAsState()
    var selectedTag by remember { mutableStateOf("الكل") }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    val tagsFilter = listOf("الكل") + tadabburTagOptions

    val filteredCloud = remember(cloudNotes, selectedTag, searchQuery) {
        cloudNotes.filter { note ->
            (selectedTag == "الكل" || note.tag == selectedTag) &&
                (searchQuery.isBlank() || note.referenceTitle.contains(searchQuery.trim(), true) || note.noteText.contains(searchQuery.trim(), true))
        }
    }

    val filteredLocal = remember(settings.localTadabburNotes, selectedTag, searchQuery) {
        settings.localTadabburNotes.filter { note ->
            (selectedTag == "الكل" || note.tag == selectedTag) &&
                (searchQuery.isBlank() || note.referenceTitle.contains(searchQuery.trim(), true) || note.noteText.contains(searchQuery.trim(), true))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("دفتر الخواطر والتدبرات", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            text = if (isSignedIn) "مزامنة سحابية مفعلة ☁️" else "حفظ محلي على جهازك",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tadabbur_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    val allExportNotes = remember(cloudNotes, settings.localTadabburNotes) {
                        val mappedCloud = cloudNotes.map { cn ->
                            com.example.service.LocalTadabburEntry(
                                id = cn.id,
                                sourceType = cn.sourceType,
                                referenceTitle = cn.referenceTitle,
                                surahId = cn.surahId.toInt(),
                                ayahNumber = cn.ayahNumber.toInt(),
                                pageNumber = cn.pageNumber.toInt(),
                                noteText = cn.noteText,
                                tag = cn.tag,
                                dateFormatted = "سحابي"
                            )
                        }
                        (mappedCloud + settings.localTadabburNotes).distinctBy { "${it.referenceTitle}_${it.noteText}" }
                    }
                    IconButton(
                        onClick = {
                            com.example.service.TadabburExportHelper.exportAndSharePdf(context, allExportNotes)
                                .onFailure { Toast.makeText(context, "تعذر إنشاء ملف PDF", Toast.LENGTH_SHORT).show() }
                        },
                        modifier = Modifier.testTag("tadabbur_export_pdf_btn")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = "تصدير إلى PDF", tint = IslamicGoldPrimary)
                    }
                    IconButton(
                        onClick = {
                            com.example.service.TadabburExportHelper.shareFormattedTextBackup(context, allExportNotes)
                                .onFailure { Toast.makeText(context, "تعذر مشاركة النسخة النصية", Toast.LENGTH_SHORT).show() }
                        },
                        modifier = Modifier.testTag("tadabbur_export_text_btn")
                    ) {
                        Icon(Icons.Filled.IosShare, contentDescription = "نسخ احتياطي نصي", tint = IslamicGreenPrimary)
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = IslamicGreenPrimary,
                contentColor = Color.White,
                modifier = Modifier.testTag("tadabbur_add_fab")
            ) {
                Icon(Icons.Filled.EditNote, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("خاطرة جديدة", fontWeight = FontWeight.Bold)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isSignedIn) {
                item {
                    SadafGoogleSignInCard(
                        title = "احفظ خواطرك سحابياً",
                        subtitle = "خواطرك محفوظة الآن على هذا الجهاز. سجّل الدخول بحساب Google لمزامنتها والوصول إليها من أي هاتف."
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tadabbur_search_field"),
                    placeholder = { Text("ابحث في خواطرك وتدبراتك...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tagsFilter) { tag ->
                        FilterChip(
                            selected = selectedTag == tag,
                            onClick = { selectedTag = tag },
                            label = { Text(tag, fontSize = 12.sp) }
                        )
                    }
                }
            }

            if (filteredCloud.isEmpty() && filteredLocal.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = IslamicGoldLight.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.AutoStories, contentDescription = null, tint = IslamicGoldDark, modifier = Modifier.size(38.dp))
                            Text(
                                text = "﴿كِتَابٌ أَنزَلْنَاهُ إِلَيْكَ مُبَارَكٌ لِّيَدَّبَّرُوا آيَاتِهِ﴾",
                                fontFamily = AmiriFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslamicGreenPrimary
                            )
                            Text(
                                text = "دوّن أول خاطرة إيمانية أو فائدة علمية من المصحف أو المكتبة، وسنحفظها لك مرتبة ومصنفة.",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (filteredCloud.isNotEmpty()) {
                item {
                    Text(
                        text = "الخواطر السحابية (${filteredCloud.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = IslamicGreenPrimary
                    )
                }
                items(filteredCloud, key = { "cloud_${it.id}" }) { note ->
                    TadabburNoteCard(
                        title = note.referenceTitle,
                        body = note.noteText,
                        tag = note.tag,
                        badgeLabel = "سحابي ☁️",
                        pageNumber = note.pageNumber.toInt(),
                        onOpenPage = onOpenPage,
                        onShareAsCard = { onShareAsCard(note.noteText, note.referenceTitle) },
                        onDelete = { onDeleteCloudNote?.invoke(note.id) }
                    )
                }
            }

            if (filteredLocal.isNotEmpty()) {
                item {
                    Text(
                        text = "خواطر الجهاز (${filteredLocal.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = IslamicGoldDark
                    )
                }
                items(filteredLocal, key = { "local_${it.id}" }) { note ->
                    TadabburNoteCard(
                        title = note.referenceTitle,
                        body = note.noteText,
                        tag = note.tag,
                        badgeLabel = note.dateFormatted,
                        pageNumber = note.pageNumber,
                        onOpenPage = onOpenPage,
                        onShareAsCard = { onShareAsCard(note.noteText, note.referenceTitle) },
                        onDelete = { userPrefs.deleteLocalTadabburNote(note.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showAddDialog) {
        AddTadabburDialog(
            defaultTitle = "",
            onDismiss = { showAddDialog = false },
            onSave = { title, text, tag ->
                userPrefs.addLocalTadabburNote(
                    sourceType = "GENERAL",
                    referenceTitle = title,
                    noteText = text,
                    tag = tag
                )
                onSaveCloudNote?.invoke("GENERAL", title, 0, 0, 0, text, tag)
                Toast.makeText(context, "تم حفظ الخاطرة بنجاح ✨", Toast.LENGTH_SHORT).show()
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun TadabburNoteCard(
    title: String,
    body: String,
    tag: String,
    badgeLabel: String,
    pageNumber: Int,
    onOpenPage: (Int) -> Unit,
    onShareAsCard: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = IslamicGreenLight
                ) {
                    Text(
                        text = tag,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslamicGreenPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = badgeLabel,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = body,
                fontSize = 13.5.sp,
                lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (pageNumber in 1..604) {
                        TextButton(onClick = { onOpenPage(pageNumber) }) {
                            Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ص $pageNumber", fontSize = 12.sp)
                        }
                    }
                    TextButton(onClick = onShareAsCard) {
                        Icon(Icons.Filled.Image, contentDescription = null, tint = IslamicGoldDark, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("بطاقة مصوّرة", fontSize = 12.sp, color = IslamicGoldDark, fontWeight = FontWeight.Bold)
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف الخاطرة", tint = Color(0xFFDC2626))
                }
            }
        }
    }
}

@Composable
fun AddTadabburDialog(
    defaultTitle: String,
    onDismiss: () -> Unit,
    onSave: (title: String, noteText: String, tag: String) -> Unit
) {
    var title by remember(defaultTitle) { mutableStateOf(defaultTitle) }
    var noteText by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf(tadabburTagOptions.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("تدوين خاطرة وتدبر", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان الخاطرة أو الآية") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(tadabburTagOptions) { tag ->
                        FilterChip(
                            selected = selectedTag == tag,
                            onClick = { selectedTag = tag },
                            label = { Text(tag, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("اكتب تدبرك أو الفائدة العلمية...") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim().ifBlank { "خاطرة إيمانية" }
                    val cleanNote = noteText.trim()
                    if (cleanNote.isNotBlank()) {
                        onSave(cleanTitle, cleanNote, selectedTag)
                    }
                },
                enabled = noteText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

/**
 * Curated Scientific Updates dialog for LibraryScreen (Proposal 5).
 * Reads `/library_updates` when signed in (auth-gated inside key(uid)) and falls back to verified local curated highlights.
 */
@Composable
fun LibraryUpdatesDialog(onDismiss: () -> Unit) {
    val rootContext = LocalContext.current
    val currentUser by remember(rootContext) { safeAuthStateFlow(rootContext) }
        .collectAsStateWithLifecycle(initialValue = safeFirebaseAuthOrNull(rootContext)?.currentUser)

    val builtInHighlights = remember {
        listOf(
            LibraryUpdateEntry(
                id = "builtin_1",
                status = "published",
                category = "العقيدة والتوحيد",
                title = "منهجية دراسة الأصول الثلاثة ونواقض الإسلام",
                summary = "توثيق كامل للمتون التوحيدية بالأدلة من الكتاب والسنة وأقوال المحققين.",
                body = "تضمن الإصدار الجديد في سَدْف تفصيل الأصول الثلاثة، وشروط لا إله إلا الله السبعة، ونواقض الإسلام العشرة بضوابطها العلمية المعتبرة دون إفراط ولا تفريط.",
                dalil = "﴿فَاعْلَمْ أَنَّهُ لَا إِلَٰهَ إِلَّا اللَّهُ وَاسْتَغْفِرْ لِذَنبِكَ﴾ [محمد: 19]",
                sourceRef = "مراجعة اللجنة العلمية لتطبيق سَدْف"
            ),
            LibraryUpdateEntry(
                id = "builtin_2",
                status = "published",
                category = "التدبر والتلاوة",
                title = "تفعيل ميزة التتبع الصوتي للآيات ودفتر الخواطر",
                summary = "اربط بين تلاوة المصحف وتدوين الفوائد والتدبرات ومزامنتها سحابياً.",
                body = "يمكنك الآن الاستماع إلى السور في وضع «آيات وتفسير» مع إبراز الآية المتلوة تلقائياً والضغط على أي آية للانتقال الفوري إلى موضع تلاوتها أو تدوين خاطرة مرتبطة بصفحتها.",
                dalil = "﴿أَفَلَا يَتَدَبَّرُونَ الْقُرْآنَ أَمْ عَلَىٰ قُلُوبٍ أَقْفَالُهَا﴾ [محمد: 24]",
                sourceRef = "تحديثات سَدْف المعرفية"
            )
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Verified, contentDescription = null, tint = IslamicGoldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("تحديثات علمية موثّقة", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        },
        text = {
            if (currentUser == null) {
                LibraryUpdatesList(entries = builtInHighlights, isCloudLive = false)
            } else {
                val uid = currentUser!!.uid
                val displayName = currentUser!!.displayName ?: "مستخدم سَدْف"
                key(uid) {
                    val appContext = LocalContext.current.applicationContext
                    val cloudVm: SadafCloudViewModel = viewModel(
                        key = "sadaf_cloud_$uid",
                        factory = viewModelFactory {
                            initializer {
                                SadafCloudViewModel(
                                    repository = SadafCloudRepository(appContext),
                                    currentUserId = uid,
                                    userDisplayName = displayName
                                )
                            }
                        }
                    )
                    val updatesState by cloudVm.libraryUpdatesState.collectAsStateWithLifecycle()
                    val remote = (updatesState as? CloudUiState.Success)?.data.orEmpty()
                    val merged = remember(remote) { remote + builtInHighlights }
                    LibraryUpdatesList(entries = merged, isCloudLive = true)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}

@Composable
private fun LibraryUpdatesList(entries: List<LibraryUpdateEntry>, isCloudLive: Boolean) {
    LazyColumn(
        modifier = Modifier.heightIn(max = 380.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isCloudLive) IslamicGreenLight else IslamicGoldLight,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isCloudLive) "متصل بقناة التحديثات العلمية السحابية الموثّقة ✓"
                    else "تعرض أحدث التنبيهات العلمية المدمجة — سجّل دخولك بحساب Google لاستلام التحديثات السحابية الجديدة تلقائياً.",
                    fontSize = 11.5.sp,
                    color = if (isCloudLive) IslamicGreenPrimary else IslamicGoldDark,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
        items(entries, key = { it.id }) { item ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.category,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslamicGoldDark
                    )
                    Text(
                        text = item.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = IslamicGreenPrimary
                    )
                    Text(
                        text = item.body.ifBlank { item.summary },
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp
                    )
                    if (item.dalil.isNotBlank()) {
                        Text(
                            text = item.dalil,
                            fontFamily = AmiriFontFamily,
                            fontSize = 14.sp,
                            color = IslamicGreenPrimary
                        )
                    }
                    if (item.sourceRef.isNotBlank()) {
                        Text(
                            text = "المصدر: ${item.sourceRef}",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
