package com.example.service

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class UserSyncProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val khatmahDays: Long = 30L,
    val khatmahPagesRead: Long = 0L,
    val mushafReadPages: List<Long> = emptyList(),
    val mushafBookmarks: List<String> = emptyList(),
    val savedLibraryIds: List<String> = emptyList(),
    val quizXp: Long = 0L,
    val quizHighScore: Long = 0L,
    val quizBestStreak: Long = 0L,
    val quizGamesPlayed: Long = 0L,
    val tasbihLifetimeCount: Long = 0L,
    val personalDuas: List<String> = emptyList(),
    val qadaFastingTotal: Long = 0L,
    val qadaFastingCompleted: Long = 0L,
    val qadaFajr: Long = 0L,
    val qadaDhuhr: Long = 0L,
    val qadaAsr: Long = 0L,
    val qadaMaghrib: Long = 0L,
    val qadaIsha: Long = 0L,
    val hijriDayOffset: Long = 0L,
    val maherSessionsCompleted: Long = 0L,
    val maherBestAccuracy: Long = 0L,
    val calculationMethodId: String = "auto",
    val respectSilentModeForAthan: Boolean = true,
    val prayerAdjustFajr: Long = 0L,
    val prayerAdjustSunrise: Long = 0L,
    val prayerAdjustDhuhr: Long = 0L,
    val prayerAdjustAsr: Long = 0L,
    val prayerAdjustMaghrib: Long = 0L,
    val prayerAdjustIsha: Long = 0L,
    val qiyamSurahNumber: Long = 1L,
    val qiyamScrollSpeedX10: Long = 10L,
    val mushafPaperTheme: String = "parchment",
    val pinnedHomeShortcutIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TadabburNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sourceType: String = "AYAH", // "AYAH", "LIBRARY", "GENERAL"
    val referenceTitle: String = "",
    val surahId: Long = 0L,
    val ayahNumber: Long = 0L,
    val pageNumber: Long = 0L,
    val noteText: String = "",
    val tag: String = "تدبر",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LibraryUpdateEntry(
    @DocumentId val id: String = "",
    val status: String = "published",
    val category: String = "",
    val title: String = "",
    val summary: String = "",
    val body: String = "",
    val dalil: String = "",
    val sourceRef: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

/**
 * Firestore repository initialized strictly with R.string.firestore_database_id.
 * Never self-authenticates; enforces requireUserId() on every write and userId scoping on all reads.
 */
class SadafCloudRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            resolveFirestoreDatabaseId(context.applicationContext)
        ),
        safeFirebaseAuthOrNull(context.applicationContext) ?: Firebase.auth
    )

    companion object {
        private const val TAG_REPO = "SadafCloudRepo"

        fun resolveFirestoreDatabaseId(context: Context): String {
            return runCatching {
                context.getString(com.example.R.string.firestore_database_id)
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: run {
                val resId = context.resources.getIdentifier("firestore_database_id", "string", context.packageName)
                if (resId != 0) runCatching { context.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() } else null
            } ?: "ai-studio-android-8ba3b702-b9fb-4170-99ea-1be1d611b361"
        }
    }

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    fun observeUserProfile(userId: String): Flow<UserSyncProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserSyncProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun uploadLocalProgress(
        userId: String,
        displayName: String,
        settings: UserSettings
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val safeName = displayName.trim().take(100)
            val safeDays = settings.khatmahDays.coerceIn(1, 365).toLong()
            val safeReadPages = settings.mushafReadPages
                .filter { it in 1..604 }
                .distinct()
                .sorted()
                .take(604)
                .map { it.toLong() }
            val safePagesRead = maxOf(settings.khatmahPagesRead, safeReadPages.size)
                .coerceIn(0, 604)
                .toLong()
            val safeBookmarks = settings.mushafBookmarks
                .take(30)
                .map { UserPreferencesRepository.serializeMushafBookmark(it).take(300) }
            val safeSavedLibrary = settings.savedLibraryIds
                .take(300)
                .map { it.take(300) }
            val safePersonalDuas = settings.personalDuas
                .take(100)
                .map { UserPreferencesRepository.serializePersonalDua(it).take(300) }
            val safeShortcuts = settings.pinnedHomeShortcutIds
                .map { it.trim().take(40) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(8)
            val safeCalcMethod = PrayerCalculationMethod.fromId(settings.calculationMethodId).id
            val safePaperTheme = settings.mushafPaperTheme.trim().take(32).ifBlank { "parchment" }
            val safeQiyamSpeedX10 = (settings.qiyamScrollSpeed * 10f).toInt().coerceIn(4, 25).toLong()

            val docRef = db.collection("users").document(uid)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updatePayload = mapOf(
                    "displayName" to safeName,
                    "khatmahDays" to safeDays,
                    "khatmahPagesRead" to safePagesRead,
                    "mushafReadPages" to safeReadPages,
                    "mushafBookmarks" to safeBookmarks,
                    "savedLibraryIds" to safeSavedLibrary,
                    "quizXp" to settings.quizTotalXp.coerceAtLeast(0).toLong(),
                    "quizHighScore" to settings.quizHighScore.coerceAtLeast(0).toLong(),
                    "quizBestStreak" to settings.quizBestStreak.coerceAtLeast(0).toLong(),
                    "quizGamesPlayed" to settings.quizGamesPlayed.coerceAtLeast(0).toLong(),
                    "tasbihLifetimeCount" to settings.tasbihLifetimeCount.coerceAtLeast(0).toLong(),
                    "personalDuas" to safePersonalDuas,
                    "qadaFastingTotal" to settings.qadaFastingTotal.coerceIn(0, 365).toLong(),
                    "qadaFastingCompleted" to settings.qadaFastingCompleted.coerceIn(0, 365).toLong(),
                    "qadaFajr" to settings.qadaFajr.coerceIn(0, 10000).toLong(),
                    "qadaDhuhr" to settings.qadaDhuhr.coerceIn(0, 10000).toLong(),
                    "qadaAsr" to settings.qadaAsr.coerceIn(0, 10000).toLong(),
                    "qadaMaghrib" to settings.qadaMaghrib.coerceIn(0, 10000).toLong(),
                    "qadaIsha" to settings.qadaIsha.coerceIn(0, 10000).toLong(),
                    "hijriDayOffset" to settings.hijriDayOffset.coerceIn(-2, 2).toLong(),
                    "maherSessionsCompleted" to settings.maherSessionsCompleted.coerceIn(0, 100000).toLong(),
                    "maherBestAccuracy" to settings.maherBestAccuracy.coerceIn(0, 100).toLong(),
                    "calculationMethodId" to safeCalcMethod,
                    "respectSilentModeForAthan" to settings.respectSilentModeForAthan,
                    "prayerAdjustFajr" to settings.prayerAdjustFajr.coerceIn(-15, 15).toLong(),
                    "prayerAdjustSunrise" to settings.prayerAdjustSunrise.coerceIn(-15, 15).toLong(),
                    "prayerAdjustDhuhr" to settings.prayerAdjustDhuhr.coerceIn(-15, 15).toLong(),
                    "prayerAdjustAsr" to settings.prayerAdjustAsr.coerceIn(-15, 15).toLong(),
                    "prayerAdjustMaghrib" to settings.prayerAdjustMaghrib.coerceIn(-15, 15).toLong(),
                    "prayerAdjustIsha" to settings.prayerAdjustIsha.coerceIn(-15, 15).toLong(),
                    "qiyamSurahNumber" to settings.qiyamSurahNumber.coerceIn(1, 114).toLong(),
                    "qiyamScrollSpeedX10" to safeQiyamSpeedX10,
                    "mushafPaperTheme" to safePaperTheme,
                    "pinnedHomeShortcutIds" to safeShortcuts,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "khatmahDays" to safeDays,
                    "khatmahPagesRead" to safePagesRead,
                    "mushafReadPages" to safeReadPages,
                    "mushafBookmarks" to safeBookmarks,
                    "savedLibraryIds" to safeSavedLibrary,
                    "quizXp" to settings.quizTotalXp.coerceAtLeast(0).toLong(),
                    "quizHighScore" to settings.quizHighScore.coerceAtLeast(0).toLong(),
                    "quizBestStreak" to settings.quizBestStreak.coerceAtLeast(0).toLong(),
                    "quizGamesPlayed" to settings.quizGamesPlayed.coerceAtLeast(0).toLong(),
                    "tasbihLifetimeCount" to settings.tasbihLifetimeCount.coerceAtLeast(0).toLong(),
                    "personalDuas" to safePersonalDuas,
                    "qadaFastingTotal" to settings.qadaFastingTotal.coerceIn(0, 365).toLong(),
                    "qadaFastingCompleted" to settings.qadaFastingCompleted.coerceIn(0, 365).toLong(),
                    "qadaFajr" to settings.qadaFajr.coerceIn(0, 10000).toLong(),
                    "qadaDhuhr" to settings.qadaDhuhr.coerceIn(0, 10000).toLong(),
                    "qadaAsr" to settings.qadaAsr.coerceIn(0, 10000).toLong(),
                    "qadaMaghrib" to settings.qadaMaghrib.coerceIn(0, 10000).toLong(),
                    "qadaIsha" to settings.qadaIsha.coerceIn(0, 10000).toLong(),
                    "hijriDayOffset" to settings.hijriDayOffset.coerceIn(-2, 2).toLong(),
                    "maherSessionsCompleted" to settings.maherSessionsCompleted.coerceIn(0, 100000).toLong(),
                    "maherBestAccuracy" to settings.maherBestAccuracy.coerceIn(0, 100).toLong(),
                    "calculationMethodId" to safeCalcMethod,
                    "respectSilentModeForAthan" to settings.respectSilentModeForAthan,
                    "prayerAdjustFajr" to settings.prayerAdjustFajr.coerceIn(-15, 15).toLong(),
                    "prayerAdjustSunrise" to settings.prayerAdjustSunrise.coerceIn(-15, 15).toLong(),
                    "prayerAdjustDhuhr" to settings.prayerAdjustDhuhr.coerceIn(-15, 15).toLong(),
                    "prayerAdjustAsr" to settings.prayerAdjustAsr.coerceIn(-15, 15).toLong(),
                    "prayerAdjustMaghrib" to settings.prayerAdjustMaghrib.coerceIn(-15, 15).toLong(),
                    "prayerAdjustIsha" to settings.prayerAdjustIsha.coerceIn(-15, 15).toLong(),
                    "qiyamSurahNumber" to settings.qiyamSurahNumber.coerceIn(1, 114).toLong(),
                    "qiyamScrollSpeedX10" to safeQiyamSpeedX10,
                    "mushafPaperTheme" to safePaperTheme,
                    "pinnedHomeShortcutIds" to safeShortcuts,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeReflections(userId: String): Flow<List<TadabburNote>> = flow {
        val path = "users/$userId/reflections"
        emitAll(
            db.collection("users").document(userId).collection("reflections")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TadabburNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addReflection(
        userId: String,
        sourceType: String,
        referenceTitle: String,
        surahId: Int,
        ayahNumber: Int,
        pageNumber: Int,
        noteText: String,
        tag: String
    ): Result<Unit> {
        val path = "users/$userId/reflections"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val cleanTitle = referenceTitle.trim().take(140)
            val cleanText = noteText.trim().take(2000)
            require(cleanTitle.isNotBlank() && cleanText.isNotBlank()) { "العنوان ونص الخاطرة مطلوبان" }
            val safeSource = if (sourceType in listOf("AYAH", "LIBRARY", "GENERAL")) sourceType else "GENERAL"
            val docRef = db.collection("users").document(uid).collection("reflections").document()
            val payload = mapOf(
                "userId" to uid,
                "sourceType" to safeSource,
                "referenceTitle" to cleanTitle,
                "surahId" to surahId.coerceIn(0, 114).toLong(),
                "ayahNumber" to ayahNumber.coerceIn(0, 286).toLong(),
                "pageNumber" to pageNumber.coerceIn(0, 604).toLong(),
                "noteText" to cleanText,
                "tag" to tag.trim().take(40),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReflection(
        userId: String,
        reflectionId: String,
        noteText: String,
        tag: String
    ): Result<Unit> {
        val path = "users/$userId/reflections/$reflectionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(reflectionId.isNotBlank()) { "معرف الخاطرة مطلوب" }
            val cleanText = noteText.trim().take(2000)
            require(cleanText.isNotBlank()) { "نص الخاطرة مطلوب" }
            db.collection("users").document(uid)
                .collection("reflections").document(reflectionId)
                .update(
                    mapOf(
                        "noteText" to cleanText,
                        "tag" to tag.trim().take(40),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReflection(userId: String, reflectionId: String): Result<Unit> {
        val path = "users/$userId/reflections/$reflectionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(reflectionId.isNotBlank()) { "معرف الخاطرة مطلوب" }
            db.collection("users").document(uid)
                .collection("reflections").document(reflectionId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Fetches curated, published Islamic library updates aligned strictly with `allow list: if isSignedIn() && existing().status == 'published'`.
     */
    fun observePublishedLibraryUpdates(): Flow<List<LibraryUpdateEntry>> = flow {
        val path = "library_updates"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", "published")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LibraryUpdateEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Google Play User Data Policy compliant permanent deletion of all user-owned
     * cloud documents (/users/{uid}/reflections, /users/{uid}/worship_logs, /users/{uid})
     * followed by Firebase Authentication account deletion.
     */
    suspend fun deleteUserCloudDataAndAccount(userId: String): Result<String> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }

            val userDoc = db.collection("users").document(uid)

            // 1. Delete all subcollection documents in reflections & worship_logs
            for (subCol in listOf("reflections", "worship_logs")) {
                val snap = runCatching { userDoc.collection(subCol).get().await() }.getOrNull()
                if (snap != null && !snap.isEmpty) {
                    val chunks = snap.documents.chunked(400)
                    for (chunk in chunks) {
                        val batch = db.batch()
                        chunk.forEach { doc -> batch.delete(doc.reference) }
                        batch.commit().await()
                    }
                }
            }

            // 2. Delete root user sync profile document & active-session telemetry record
            runCatching { userDoc.delete().await() }
            runCatching { db.collection("app_telemetry").document(uid).delete().await() }

            // 3. Delete Firebase Auth account
            val currentUser = auth.currentUser
            if (currentUser != null && currentUser.uid == uid) {
                try {
                    currentUser.delete().await()
                    Result.success("تم حذف حسابك وجميع بياناتك السحابية من تطبيق سَدْف نهائياً.")
                } catch (reAuth: FirebaseAuthRecentLoginRequiredException) {
                    Log.w(TAG_REPO, "Recent login required to delete FirebaseAuth user", reAuth)
                    Result.failure(
                        IllegalStateException(
                            "تم حذف جميع بياناتك السحابية بنجاح، ولإتمام حذف سجل المصادقة يرجى تسجيل الخروج ثم إعادة الدخول والضغط على حذف الحساب مرة أخرى."
                        )
                    )
                }
            } else {
                Result.success("تم حذف بياناتك السحابية بنجاح.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

/**
 * Plain ViewModel scoped per authenticated userId via `viewModel(key = currentUserId, factory = ...)`.
 */
class SadafCloudViewModel(
    private val repository: SadafCloudRepository,
    private val currentUserId: String,
    private val userDisplayName: String
) : ViewModel() {

    val profileState: StateFlow<CloudUiState<UserSyncProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserSyncProfile?, CloudUiState<UserSyncProfile?>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing cloud profile", root)
                emit(CloudUiState.Error(root.message ?: "تعذر مزامنة الملف السحابي"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Loading)

    val reflectionsState: StateFlow<CloudUiState<List<TadabburNote>>> =
        repository.observeReflections(currentUserId)
            .map<List<TadabburNote>, CloudUiState<List<TadabburNote>>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing reflections", root)
                emit(CloudUiState.Error(root.message ?: "تعذر تحميل دفتر الخواطر السحابي"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Loading)

    val libraryUpdatesState: StateFlow<CloudUiState<List<LibraryUpdateEntry>>> =
        repository.observePublishedLibraryUpdates()
            .map<List<LibraryUpdateEntry>, CloudUiState<List<LibraryUpdateEntry>>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing library updates", root)
                emit(CloudUiState.Error(root.message ?: "تعذر جلب التحديثات العلمية"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Loading)

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    fun syncToCloud(userPrefs: UserPreferencesRepository) {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = null
            val res = repository.uploadLocalProgress(
                userId = currentUserId,
                displayName = userDisplayName,
                settings = userPrefs.settings.value
            )
            _isSyncing.value = false
            _syncMessage.value = if (res.isSuccess) {
                "تم رفع ومزامنة ختمتك وفواصلك وإنجازاتك إلى السحابة بنجاح"
            } else {
                val ex = res.exceptionOrNull()
                val fsEx = generateSequence(ex) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                when (fsEx?.code) {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                        "تم رفض صلاحية الكتابة السحابية؛ جرّب تسجيل الخروج ثم إعادة الدخول بحساب Google."
                    FirebaseFirestoreException.Code.UNAVAILABLE,
                    FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                        "تعذر الاتصال بخادم المزامنة السحابية حالياً؛ تأكد من اتصال الإنترنت."
                    else ->
                        "تعذر رفع النسخة السحابية حالياً: ${fsEx?.message ?: ex?.localizedMessage ?: "تأكد من الاتصال بالإنترنت"}"
                }
            }
        }
    }

    fun restoreFromCloud(profile: UserSyncProfile, userPrefs: UserPreferencesRepository) {
        userPrefs.restoreFromCloudSnapshot(
            khatmahDays = profile.khatmahDays.toInt(),
            khatmahPagesRead = profile.khatmahPagesRead.toInt(),
            readPages = profile.mushafReadPages.map { it.toInt() }.toSet(),
            serializedBookmarks = profile.mushafBookmarks.toSet(),
            savedLibraryIds = profile.savedLibraryIds.toSet(),
            quizXp = profile.quizXp.toInt(),
            quizHighScore = profile.quizHighScore.toInt(),
            quizBestStreak = profile.quizBestStreak.toInt(),
            quizGamesPlayed = profile.quizGamesPlayed.toInt(),
            tasbihLifetimeCount = profile.tasbihLifetimeCount.toInt(),
            serializedPersonalDuas = profile.personalDuas.toSet(),
            qadaFastingTotal = profile.qadaFastingTotal.toInt(),
            qadaFastingCompleted = profile.qadaFastingCompleted.toInt(),
            qadaFajr = profile.qadaFajr.toInt(),
            qadaDhuhr = profile.qadaDhuhr.toInt(),
            qadaAsr = profile.qadaAsr.toInt(),
            qadaMaghrib = profile.qadaMaghrib.toInt(),
            qadaIsha = profile.qadaIsha.toInt(),
            hijriDayOffset = profile.hijriDayOffset.toInt(),
            maherSessionsCompleted = profile.maherSessionsCompleted.toInt(),
            maherBestAccuracy = profile.maherBestAccuracy.toInt(),
            calculationMethodId = profile.calculationMethodId,
            respectSilentModeForAthan = profile.respectSilentModeForAthan,
            prayerAdjustments = PrayerTimeAdjustments(
                fajr = profile.prayerAdjustFajr.toInt(),
                sunrise = profile.prayerAdjustSunrise.toInt(),
                dhuhr = profile.prayerAdjustDhuhr.toInt(),
                asr = profile.prayerAdjustAsr.toInt(),
                maghrib = profile.prayerAdjustMaghrib.toInt(),
                isha = profile.prayerAdjustIsha.toInt()
            ),
            qiyamSurahNumber = profile.qiyamSurahNumber.toInt(),
            qiyamScrollSpeed = profile.qiyamScrollSpeedX10.toFloat() / 10f,
            mushafPaperTheme = profile.mushafPaperTheme,
            pinnedHomeShortcutIds = profile.pinnedHomeShortcutIds
        )
        _syncMessage.value = "تم استعادة ختمتك وفواصلك وإعدادات المواقيت والقيام من السحابة بنجاح"
    }

    fun saveReflection(
        sourceType: String,
        referenceTitle: String,
        surahId: Int,
        ayahNumber: Int,
        pageNumber: Int,
        noteText: String,
        tag: String
    ) {
        viewModelScope.launch {
            val res = repository.addReflection(
                userId = currentUserId,
                sourceType = sourceType,
                referenceTitle = referenceTitle,
                surahId = surahId,
                ayahNumber = ayahNumber,
                pageNumber = pageNumber,
                noteText = noteText,
                tag = tag
            )
            _syncMessage.value = if (res.isSuccess) {
                "تم حفظ الخاطرة في دفتر التدبر السحابي"
            } else {
                "تعذر حفظ الخاطرة السحابية"
            }
        }
    }

    fun deleteReflection(reflectionId: String) {
        viewModelScope.launch {
            repository.deleteReflection(currentUserId, reflectionId)
        }
    }

    fun deleteAccountAndCloudData(onFinished: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _isSyncing.value = true
            val res = repository.deleteUserCloudDataAndAccount(currentUserId)
            _isSyncing.value = false
            val msg = res.getOrElse { it.message ?: "تعذر إتمام حذف الحساب حالياً، يرجى المحاولة لاحقاً" }
            _syncMessage.value = msg
            onFinished(res.isSuccess, msg)
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    companion object {
        private const val TAG = "SadafCloudVM"
    }
}
