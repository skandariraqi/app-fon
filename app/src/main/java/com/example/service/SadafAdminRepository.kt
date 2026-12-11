package com.example.service

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.data.DawahCard
import com.example.data.LibraryQuizQuestion
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class SadafAppConfig(
    val announcementActive: Boolean = false,
    val announcementTitle: String = "",
    val announcementBody: String = "",
    val announcementBadge: String = "إعلان سَدْف",
    val announcementLinkUrl: String = "",
    val maintenanceNotice: String = "",
    val dailyWisdomMessage: String = "",
    val enableQuizGame: Boolean = true,
    val enableHifzStudio: Boolean = true,
    val enableZakatSeasons: Boolean = true,
    val enableCardStudio: Boolean = true,
    val enableMosqueFinder: Boolean = true,
    val enableSupportPage: Boolean = true,
    val enableTajweedCoach: Boolean = true,
    val enableMaherVoice: Boolean = true,
    val enableHijriCalendar: Boolean = true,
    val enableKhatmahCircles: Boolean = true,
    val enableLearningPaths: Boolean = true,
    val enableWorshipTracker: Boolean = true,
    val minRecommendedVersion: String = "1.3.0",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteDawahCard(
    @DocumentId val id: String = "",
    val status: String = "published",
    val category: String = "قرآن كريم",
    val title: String = "",
    val arabicText: String = "",
    val sourceRef: String = "",
    val themeId: String = "emerald", // "emerald" | "gold" | "midnight" | "amber"
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDawahCard(syntheticId: Int): DawahCard? {
        if (title.isBlank() || arabicText.isBlank()) return null
        val safeTheme = if (themeId in listOf("emerald", "gold", "midnight", "amber")) themeId else "emerald"
        return DawahCard(
            id = syntheticId,
            category = category.ifBlank { "بطاقة دعوية" },
            title = title,
            text = arabicText,
            reference = sourceRef.ifBlank { "تطبيق سَدْف" },
            bgTheme = safeTheme
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CoAdminRecord(
    @DocumentId val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "admin",
    val addedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteQuizQuestion(
    @DocumentId val id: String = "",
    val status: String = "published",
    val category: String = "التوحيد والعقيدة",
    val difficulty: String = "متوسط",
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Long = 0L,
    val dalilExplanation: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLibraryQuizQuestion(syntheticId: Int): LibraryQuizQuestion? {
        if (question.isBlank() || options.size != 4) return null
        val safeCorrect = correctIndex.toInt().coerceIn(0, 3)
        return LibraryQuizQuestion(
            id = "remote_${id.ifBlank { syntheticId.toString() }}",
            science = category.ifBlank { "التوحيد والعقيدة" },
            question = question,
            options = options,
            correctIndex = safeCorrect,
            dalilExplanation = dalilExplanation,
            difficulty = difficulty.ifBlank { "متوسط" }
        )
    }
}

@Keep
@IgnoreExtraProperties
data class SadafSupportConfig(
    val enabled: Boolean = true,
    val headline: String = "ساهم في استمرارية سَدْف",
    val message: String = "تطبيق سَدْف صدقة جارية ومجاني بالكامل وخالٍ من الإعلانات. مساهمتك الاختيارية تعين على تغطية تكاليف الخوادم السحابية، واستضافة تلاوات 80 قارئاً، وتطوير المكتبة العلمية وتحديثها باستمرار.",
    val transparencyNote: String = "جميع ميزات سَدْف مجانية ومتاحة للجميع دون أي قيود؛ المساهمة طوعية بالكامل لدعم التشغيل والتطوير.",
    val contactEmail: String = SadafAdminRepository.OWNER_ADMIN_EMAIL,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportMethodEntry(
    @DocumentId val id: String = "",
    val status: String = "published",
    val title: String = "",
    val methodType: String = "wallet", // "wallet" | "bank" | "link" | "contact"
    val accountHolder: String = "",
    val accountNumber: String = "",
    val paymentUrl: String = "",
    val instructions: String = "",
    val sortOrder: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun safeHttpsUrlOrNull(): String? = SadafAdminRepository.sanitizeHttpsUrl(paymentUrl)
}

enum class OfficialSocialChannelType(
    val id: String,
    val titleArabic: String,
    val placeholderUrl: String
) {
    TELEGRAM("telegram", "تلجرام", "https://t.me/your_channel"),
    WHATSAPP("whatsapp", "واتساب", "https://whatsapp.com/channel/..."),
    FACEBOOK("facebook", "فيسبوك", "https://facebook.com/yourpage"),
    INSTAGRAM("instagram", "إنستغرام", "https://instagram.com/yourhandle"),
    YOUTUBE("youtube", "يوتيوب", "https://youtube.com/@yourchannel"),
    TIKTOK("tiktok", "تيك توك", "https://tiktok.com/@yourhandle"),
    X_TWITTER("x_twitter", "منصة X", "https://x.com/yourhandle"),
    CUSTOM("custom", "الموقع / رابط إضافي", "https://example.com")
}

data class SocialChannelLinkItem(
    val type: OfficialSocialChannelType,
    val labelArabic: String,
    val url: String
)

@Keep
@IgnoreExtraProperties
data class SadafSocialChannelsConfig(
    val telegramUrl: String = "",
    val whatsappUrl: String = "",
    val facebookUrl: String = "",
    val instagramUrl: String = "",
    val youtubeUrl: String = "",
    val tiktokUrl: String = "",
    val xUrl: String = "",
    val customLabel: String = "موقع سَدْف الرسمي",
    val customUrl: String = "https://skandariraqi.github.io/app-fon/",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun activeChannels(): List<SocialChannelLinkItem> {
        val list = mutableListOf<SocialChannelLinkItem>()
        SadafAdminRepository.sanitizeHttpsUrl(telegramUrl)?.let {
            list += SocialChannelLinkItem(OfficialSocialChannelType.TELEGRAM, "تلجرام", it)
        }
        SadafAdminRepository.sanitizeHttpsUrl(whatsappUrl)?.let {
            list += SocialChannelLinkItem(OfficialSocialChannelType.WHATSAPP, "واتساب", it)
        }
        SadafAdminRepository.sanitizeHttpsUrl(facebookUrl)?.let {
            list += SocialChannelLinkItem(OfficialSocialChannelType.FACEBOOK, "فيسبوك", it)
        }
        SadafAdminRepository.sanitizeHttpsUrl(instagramUrl)?.let {
            list += SocialChannelLinkItem(OfficialSocialChannelType.INSTAGRAM, "إنستغرام", it)
        }
        SadafAdminRepository.sanitizeHttpsUrl(youtubeUrl)?.let {
            list += SocialChannelLinkItem(OfficialSocialChannelType.YOUTUBE, "يوتيوب", it)
        }
        SadafAdminRepository.sanitizeHttpsUrl(tiktokUrl)?.let {
            list += SocialChannelLinkItem(OfficialSocialChannelType.TIKTOK, "تيك توك", it)
        }
        SadafAdminRepository.sanitizeHttpsUrl(xUrl)?.let {
            list += SocialChannelLinkItem(OfficialSocialChannelType.X_TWITTER, "منصة X", it)
        }
        SadafAdminRepository.sanitizeHttpsUrl(customUrl)?.let {
            val label = customLabel.trim().ifBlank { "الموقع الرسمي" }.take(30)
            list += SocialChannelLinkItem(OfficialSocialChannelType.CUSTOM, label, it)
        }
        return list
    }

    fun buildPostLinksFooter(): String {
        val active = activeChannels()
        if (active.isEmpty()) return ""
        return buildString {
            appendLine("📌 تابع قنوات سَدْف الرسمية:")
            active.forEach { ch ->
                appendLine("• ${ch.labelArabic}: ${ch.url}")
            }
        }.trim()
    }
}

/**
 * In-memory reactive store synced from Firestore when signed in,
 * so HomeScreen, LibraryScreen, SupportSadafScreen, and IslamicQuizGameDialog react immediately to Admin updates.
 */
object SadafRemoteConfigStore {
    private val _appConfig = MutableStateFlow(SadafAppConfig())
    val appConfig: StateFlow<SadafAppConfig> = _appConfig.asStateFlow()

    private val _remoteQuizQuestions = MutableStateFlow<List<LibraryQuizQuestion>>(emptyList())
    val remoteQuizQuestions: StateFlow<List<LibraryQuizQuestion>> = _remoteQuizQuestions.asStateFlow()

    private val _supportConfig = MutableStateFlow(SadafSupportConfig())
    val supportConfig: StateFlow<SadafSupportConfig> = _supportConfig.asStateFlow()

    private val _supportMethods = MutableStateFlow<List<SupportMethodEntry>>(emptyList())
    val supportMethods: StateFlow<List<SupportMethodEntry>> = _supportMethods.asStateFlow()

    private val _remoteDawahCards = MutableStateFlow<List<DawahCard>>(emptyList())
    val remoteDawahCards: StateFlow<List<DawahCard>> = _remoteDawahCards.asStateFlow()

    private val _socialChannels = MutableStateFlow(SadafSocialChannelsConfig())
    val socialChannels: StateFlow<SadafSocialChannelsConfig> = _socialChannels.asStateFlow()

    private const val SOCIAL_PREFS_NAME = "sadaf_social_channels_cache"

    fun loadCachedSocialChannels(context: Context) {
        val prefs = context.getSharedPreferences(SOCIAL_PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains("has_saved_channels")) {
            _socialChannels.value = SadafSocialChannelsConfig()
            return
        }
        val cached = SadafSocialChannelsConfig(
            telegramUrl = prefs.getString("telegramUrl", "").orEmpty(),
            whatsappUrl = prefs.getString("whatsappUrl", "").orEmpty(),
            facebookUrl = prefs.getString("facebookUrl", "").orEmpty(),
            instagramUrl = prefs.getString("instagramUrl", "").orEmpty(),
            youtubeUrl = prefs.getString("youtubeUrl", "").orEmpty(),
            tiktokUrl = prefs.getString("tiktokUrl", "").orEmpty(),
            xUrl = prefs.getString("xUrl", "").orEmpty(),
            customLabel = prefs.getString("customLabel", "").orEmpty(),
            customUrl = prefs.getString("customUrl", "").orEmpty()
        )
        _socialChannels.value = cached
    }

    fun saveCachedSocialChannels(context: Context, config: SadafSocialChannelsConfig) {
        _socialChannels.value = config
        context.getSharedPreferences(SOCIAL_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("has_saved_channels", true)
            .putString("telegramUrl", config.telegramUrl)
            .putString("whatsappUrl", config.whatsappUrl)
            .putString("facebookUrl", config.facebookUrl)
            .putString("instagramUrl", config.instagramUrl)
            .putString("youtubeUrl", config.youtubeUrl)
            .putString("tiktokUrl", config.tiktokUrl)
            .putString("xUrl", config.xUrl)
            .putString("customLabel", config.customLabel)
            .putString("customUrl", config.customUrl)
            .apply()
    }

    fun updateSocialChannels(config: SadafSocialChannelsConfig) {
        _socialChannels.value = config
    }

    private const val APP_CONFIG_PREFS_NAME = "sadaf_app_config_cache"

    fun loadCachedAppConfig(context: Context) {
        val prefs = context.getSharedPreferences(APP_CONFIG_PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains("has_saved_app_config")) return
        _appConfig.value = SadafAppConfig(
            announcementActive = prefs.getBoolean("announcementActive", false),
            announcementTitle = prefs.getString("announcementTitle", "").orEmpty(),
            announcementBody = prefs.getString("announcementBody", "").orEmpty(),
            announcementBadge = prefs.getString("announcementBadge", "إعلان سَدْف").orEmpty(),
            announcementLinkUrl = prefs.getString("announcementLinkUrl", "").orEmpty(),
            maintenanceNotice = prefs.getString("maintenanceNotice", "").orEmpty(),
            dailyWisdomMessage = prefs.getString("dailyWisdomMessage", "").orEmpty(),
            enableQuizGame = prefs.getBoolean("enableQuizGame", true),
            enableHifzStudio = prefs.getBoolean("enableHifzStudio", true),
            enableZakatSeasons = prefs.getBoolean("enableZakatSeasons", true),
            enableCardStudio = prefs.getBoolean("enableCardStudio", true),
            enableMosqueFinder = prefs.getBoolean("enableMosqueFinder", true),
            enableSupportPage = prefs.getBoolean("enableSupportPage", true),
            enableTajweedCoach = prefs.getBoolean("enableTajweedCoach", true),
            enableMaherVoice = prefs.getBoolean("enableMaherVoice", true),
            enableHijriCalendar = prefs.getBoolean("enableHijriCalendar", true),
            enableKhatmahCircles = prefs.getBoolean("enableKhatmahCircles", true),
            enableLearningPaths = prefs.getBoolean("enableLearningPaths", true),
            enableWorshipTracker = prefs.getBoolean("enableWorshipTracker", true),
            minRecommendedVersion = prefs.getString("minRecommendedVersion", "1.3.0").orEmpty()
        )
    }

    fun saveCachedAppConfig(context: Context, config: SadafAppConfig) {
        _appConfig.value = config
        context.getSharedPreferences(APP_CONFIG_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("has_saved_app_config", true)
            .putBoolean("announcementActive", config.announcementActive)
            .putString("announcementTitle", config.announcementTitle)
            .putString("announcementBody", config.announcementBody)
            .putString("announcementBadge", config.announcementBadge)
            .putString("announcementLinkUrl", config.announcementLinkUrl)
            .putString("maintenanceNotice", config.maintenanceNotice)
            .putString("dailyWisdomMessage", config.dailyWisdomMessage)
            .putBoolean("enableQuizGame", config.enableQuizGame)
            .putBoolean("enableHifzStudio", config.enableHifzStudio)
            .putBoolean("enableZakatSeasons", config.enableZakatSeasons)
            .putBoolean("enableCardStudio", config.enableCardStudio)
            .putBoolean("enableMosqueFinder", config.enableMosqueFinder)
            .putBoolean("enableSupportPage", config.enableSupportPage)
            .putBoolean("enableTajweedCoach", config.enableTajweedCoach)
            .putBoolean("enableMaherVoice", config.enableMaherVoice)
            .putBoolean("enableHijriCalendar", config.enableHijriCalendar)
            .putBoolean("enableKhatmahCircles", config.enableKhatmahCircles)
            .putBoolean("enableLearningPaths", config.enableLearningPaths)
            .putBoolean("enableWorshipTracker", config.enableWorshipTracker)
            .putString("minRecommendedVersion", config.minRecommendedVersion)
            .apply()
    }

    fun updateAppConfig(config: SadafAppConfig) {
        _appConfig.value = config
    }

    fun updateRemoteQuizQuestions(remote: List<RemoteQuizQuestion>) {
        _remoteQuizQuestions.value = remote.mapIndexedNotNull { idx, item ->
            item.toLibraryQuizQuestion(10_000 + idx)
        }
    }

    fun updateSupportConfig(config: SadafSupportConfig) {
        _supportConfig.value = config
    }

    fun updateSupportMethods(methods: List<SupportMethodEntry>) {
        _supportMethods.value = methods.sortedBy { it.sortOrder }
    }

    fun updateRemoteDawahCards(remote: List<RemoteDawahCard>) {
        _remoteDawahCards.value = remote.mapIndexedNotNull { idx, item ->
            item.toDawahCard(50_000 + idx)
        }
    }

    fun reset() {
        _appConfig.value = SadafAppConfig()
        _remoteQuizQuestions.value = emptyList()
        _supportConfig.value = SadafSupportConfig()
        _supportMethods.value = emptyList()
        _remoteDawahCards.value = emptyList()
    }
}

/**
 * Admin & Remote App Management repository strictly aligned with firestore.rules.
 */
class SadafAdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            SadafCloudRepository.resolveFirestoreDatabaseId(context.applicationContext)
        ),
        safeFirebaseAuthOrNull(context.applicationContext) ?: Firebase.auth
    )

    private fun requireAdminUser(): FirebaseUser {
        val user = auth.currentUser
        check(user != null && user.uid.isNotBlank()) { "يجب تسجيل الدخول أولاً للوصول إلى إدارة سَدْف." }
        return user
    }

    suspend fun verifyIsAdmin(user: FirebaseUser?): Boolean {
        if (user == null) return false
        if (isOwnerAdminEmail(user.email)) return true
        return try {
            val snap = db.collection("admins").document(user.uid).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    fun observeAppConfig(): Flow<SadafAppConfig> = flow {
        emitAll(
            db.collection("app_config").document("global")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            SadafAppConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: SadafAppConfig()
                    } else {
                        SadafAppConfig()
                    }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w("SadafAdmin", "observeAppConfig fallback: ${error.message}")
                    emit(SadafAppConfig())
                }
        )
    }

    suspend fun saveAppConfig(config: SadafAppConfig): Result<Unit> {
        return try {
            val user = requireAdminUser()
            val payload = hashMapOf<String, Any>(
                "announcementActive" to config.announcementActive,
                "announcementTitle" to config.announcementTitle.trim().take(120),
                "announcementBody" to config.announcementBody.trim().take(500),
                "announcementBadge" to config.announcementBadge.trim().ifBlank { "إعلان سَدْف" }.take(40),
                "announcementLinkUrl" to config.announcementLinkUrl.trim().take(300),
                "maintenanceNotice" to config.maintenanceNotice.trim().take(300),
                "dailyWisdomMessage" to config.dailyWisdomMessage.trim().take(280),
                "enableQuizGame" to config.enableQuizGame,
                "enableHifzStudio" to config.enableHifzStudio,
                "enableZakatSeasons" to config.enableZakatSeasons,
                "enableCardStudio" to config.enableCardStudio,
                "enableMosqueFinder" to config.enableMosqueFinder,
                "enableSupportPage" to config.enableSupportPage,
                "enableTajweedCoach" to config.enableTajweedCoach,
                "enableMaherVoice" to config.enableMaherVoice,
                "enableHijriCalendar" to config.enableHijriCalendar,
                "enableKhatmahCircles" to config.enableKhatmahCircles,
                "enableLearningPaths" to config.enableLearningPaths,
                "enableWorshipTracker" to config.enableWorshipTracker,
                "minRecommendedVersion" to config.minRecommendedVersion.trim().ifBlank { "1.3.0" }.take(30),
                "updatedBy" to (user.email ?: user.displayName ?: user.uid).take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("app_config").document("global").set(payload).await()
            SadafRemoteConfigStore.updateAppConfig(config.copy(updatedBy = user.email ?: ""))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "app_config/global")
            Result.failure(e)
        }
    }

    // ==================== Official Social Channels Links (/app_config/social_channels) ====================

    fun observeSocialChannels(): Flow<SadafSocialChannelsConfig> = flow {
        emitAll(
            db.collection("app_config").document("social_channels")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        val parsed = SadafSocialChannelsConfig(
                            telegramUrl = snapshot.getString("telegramUrl").orEmpty(),
                            whatsappUrl = snapshot.getString("whatsappUrl").orEmpty(),
                            facebookUrl = snapshot.getString("facebookUrl").orEmpty(),
                            instagramUrl = snapshot.getString("instagramUrl").orEmpty(),
                            youtubeUrl = snapshot.getString("youtubeUrl").orEmpty(),
                            tiktokUrl = snapshot.getString("tiktokUrl").orEmpty(),
                            xUrl = snapshot.getString("xUrl").orEmpty(),
                            customLabel = snapshot.getString("customLabel").orEmpty(),
                            customUrl = snapshot.getString("customUrl").orEmpty(),
                            updatedBy = snapshot.getString("updatedBy").orEmpty(),
                            updatedAt = snapshot.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        )
                        SadafRemoteConfigStore.updateSocialChannels(parsed)
                        parsed
                    } else {
                        SadafRemoteConfigStore.socialChannels.value
                    }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w("SadafAdmin", "observeSocialChannels fallback: ${error.message}")
                    emit(SadafRemoteConfigStore.socialChannels.value)
                }
        )
    }

    suspend fun saveSocialChannels(
        context: Context,
        config: SadafSocialChannelsConfig
    ): Result<SadafSocialChannelsConfig> {
        return try {
            val user = requireAdminUser()

            fun validateOptional(raw: String, name: String): String {
                val trimmed = raw.trim().take(300)
                if (trimmed.isBlank()) return ""
                return sanitizeHttpsUrl(trimmed)
                    ?: throw IllegalArgumentException("رابط $name غير صالح؛ يجب أن يبدأ بـ https:// بدون مسافات")
            }

            val clean = SadafSocialChannelsConfig(
                telegramUrl = validateOptional(config.telegramUrl, "تلجرام"),
                whatsappUrl = validateOptional(config.whatsappUrl, "واتساب"),
                facebookUrl = validateOptional(config.facebookUrl, "فيسبوك"),
                instagramUrl = validateOptional(config.instagramUrl, "إنستغرام"),
                youtubeUrl = validateOptional(config.youtubeUrl, "يوتيوب"),
                tiktokUrl = validateOptional(config.tiktokUrl, "تيك توك"),
                xUrl = validateOptional(config.xUrl, "منصة X"),
                customLabel = config.customLabel.trim().take(40),
                customUrl = validateOptional(config.customUrl, "الرابط الإضافي"),
                updatedBy = (user.email ?: user.displayName ?: user.uid).take(120)
            )

            val payload = hashMapOf<String, Any>(
                "telegramUrl" to clean.telegramUrl,
                "whatsappUrl" to clean.whatsappUrl,
                "facebookUrl" to clean.facebookUrl,
                "instagramUrl" to clean.instagramUrl,
                "youtubeUrl" to clean.youtubeUrl,
                "tiktokUrl" to clean.tiktokUrl,
                "xUrl" to clean.xUrl,
                "customLabel" to clean.customLabel,
                "customUrl" to clean.customUrl,
                "updatedBy" to clean.updatedBy,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("app_config").document("social_channels").set(payload).await()
            SadafRemoteConfigStore.saveCachedSocialChannels(context.applicationContext, clean)
            Result.success(clean)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "app_config/social_channels")
            Result.failure(e)
        }
    }

    fun observeAllLibraryUpdatesForAdmin(): Flow<List<LibraryUpdateEntry>> = flow {
        emitAll(
            db.collection("library_updates")
                .snapshots()
                .map { qs ->
                    qs.documents.mapNotNull { doc ->
                        doc.toObject(
                            LibraryUpdateEntry::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.e("SadafAdmin", "observeAllLibraryUpdatesForAdmin error: ${error.message}")
                    emit(emptyList())
                }
        )
    }

    suspend fun saveLibraryUpdate(
        existingId: String?,
        status: String,
        category: String,
        title: String,
        summary: String,
        body: String,
        dalil: String,
        sourceRef: String
    ): Result<Unit> {
        return try {
            requireAdminUser()
            val safeStatus = if (status == "draft") "draft" else "published"
            val cleanCategory = category.trim().ifBlank { "الفقه الإسلامي" }.take(60)
            val cleanTitle = title.trim().take(160)
            val cleanSummary = summary.trim().take(400)
            val cleanBody = body.trim().take(4000)
            val cleanDalil = dalil.trim().take(1000)
            val cleanSource = sourceRef.trim().ifBlank { "اللجنة العلمية لتطبيق سَدْف" }.take(200)

            require(cleanTitle.isNotBlank()) { "عنوان المحتوى مطلوب" }
            require(cleanSummary.isNotBlank()) { "الملخص المختصر مطلوب" }
            require(cleanBody.isNotBlank()) { "نص الدرس أو الفائدة مطلوب" }

            val docId = existingId?.takeIf { it.isNotBlank() } ?: "upd_${System.currentTimeMillis()}"
            val docRef = db.collection("library_updates").document(docId)

            if (existingId.isNullOrBlank()) {
                val payload = hashMapOf<String, Any>(
                    "status" to safeStatus,
                    "category" to cleanCategory,
                    "title" to cleanTitle,
                    "summary" to cleanSummary,
                    "body" to cleanBody,
                    "dalil" to cleanDalil,
                    "sourceRef" to cleanSource,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = hashMapOf<String, Any>(
                    "status" to safeStatus,
                    "category" to cleanCategory,
                    "title" to cleanTitle,
                    "summary" to cleanSummary,
                    "body" to cleanBody,
                    "dalil" to cleanDalil,
                    "sourceRef" to cleanSource,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "library_updates")
            Result.failure(e)
        }
    }

    suspend fun deleteLibraryUpdate(updateId: String): Result<Unit> {
        return try {
            requireAdminUser()
            db.collection("library_updates").document(updateId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "library_updates/$updateId")
            Result.failure(e)
        }
    }

    fun observePublishedRemoteQuizQuestions(): Flow<List<RemoteQuizQuestion>> = flow {
        emitAll(
            db.collection("quiz_questions")
                .whereEqualTo("status", "published")
                .snapshots()
                .map { qs ->
                    qs.documents.mapNotNull { doc ->
                        doc.toObject(
                            RemoteQuizQuestion::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w("SadafAdmin", "observePublishedRemoteQuizQuestions fallback: ${error.message}")
                    emit(emptyList())
                }
        )
    }

    fun observeAllRemoteQuizQuestionsForAdmin(): Flow<List<RemoteQuizQuestion>> = flow {
        emitAll(
            db.collection("quiz_questions")
                .snapshots()
                .map { qs ->
                    qs.documents.mapNotNull { doc ->
                        doc.toObject(
                            RemoteQuizQuestion::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.e("SadafAdmin", "observeAllRemoteQuizQuestionsForAdmin error: ${error.message}")
                    emit(emptyList())
                }
        )
    }

    suspend fun saveRemoteQuizQuestion(
        existingId: String?,
        status: String,
        category: String,
        difficulty: String,
        question: String,
        options: List<String>,
        correctIndex: Int,
        dalilExplanation: String
    ): Result<Unit> {
        return try {
            requireAdminUser()
            val safeStatus = if (status == "draft") "draft" else "published"
            val cleanCategory = category.trim().ifBlank { "التوحيد والعقيدة" }.take(60)
            val safeDifficulty = if (difficulty in listOf("سهل", "متوسط", "متقدم")) difficulty else "متوسط"
            val cleanQuestion = question.trim().take(300)
            val cleanOptions = options.map { it.trim().take(160) }
            val safeCorrect = correctIndex.coerceIn(0, 3)
            val cleanDalil = dalilExplanation.trim().take(600)

            require(cleanQuestion.length >= 5) { "نص السؤال يجب أن يكون 5 أحرف على الأقل" }
            require(cleanOptions.size == 4 && cleanOptions.all { it.isNotBlank() }) { "يجب إدخال 4 خيارات غير فارغة" }
            require(cleanDalil.isNotBlank()) { "الدليل والتوضيح العلمي مطلوب" }

            val docId = existingId?.takeIf { it.isNotBlank() } ?: "q_${System.currentTimeMillis()}"
            val docRef = db.collection("quiz_questions").document(docId)

            if (existingId.isNullOrBlank()) {
                val payload = hashMapOf<String, Any>(
                    "status" to safeStatus,
                    "category" to cleanCategory,
                    "difficulty" to safeDifficulty,
                    "question" to cleanQuestion,
                    "options" to cleanOptions,
                    "correctIndex" to safeCorrect,
                    "dalilExplanation" to cleanDalil,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = hashMapOf<String, Any>(
                    "status" to safeStatus,
                    "category" to cleanCategory,
                    "difficulty" to safeDifficulty,
                    "question" to cleanQuestion,
                    "options" to cleanOptions,
                    "correctIndex" to safeCorrect,
                    "dalilExplanation" to cleanDalil,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "quiz_questions")
            Result.failure(e)
        }
    }

    suspend fun deleteRemoteQuizQuestion(questionId: String): Result<Unit> {
        return try {
            requireAdminUser()
            db.collection("quiz_questions").document(questionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "quiz_questions/$questionId")
            Result.failure(e)
        }
    }

    // ==================== Voluntary Support & Donation Management ====================

    fun observeSupportConfig(): Flow<SadafSupportConfig> = flow {
        emitAll(
            db.collection("app_config").document("support")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            SadafSupportConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: SadafSupportConfig()
                    } else {
                        SadafSupportConfig()
                    }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w("SadafAdmin", "observeSupportConfig fallback: ${error.message}")
                    emit(SadafSupportConfig())
                }
        )
    }

    suspend fun saveSupportConfig(config: SadafSupportConfig): Result<Unit> {
        return try {
            val user = requireAdminUser()
            val cleanHeadline = config.headline.trim().ifBlank { "ساهم في استمرارية سَدْف" }.take(120)
            val cleanMessage = config.message.trim().take(800)
            require(cleanMessage.isNotBlank()) { "نص رسالة الدعم مطلوب" }

            val payload = hashMapOf<String, Any>(
                "enabled" to config.enabled,
                "headline" to cleanHeadline,
                "message" to cleanMessage,
                "transparencyNote" to config.transparencyNote.trim().take(400),
                "contactEmail" to config.contactEmail.trim().ifBlank { OWNER_ADMIN_EMAIL }.take(120),
                "updatedBy" to (user.email ?: user.displayName ?: user.uid).take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("app_config").document("support").set(payload).await()
            SadafRemoteConfigStore.updateSupportConfig(
                config.copy(
                    headline = cleanHeadline,
                    message = cleanMessage,
                    updatedBy = user.email ?: ""
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "app_config/support")
            Result.failure(e)
        }
    }

    fun observePublishedSupportMethods(): Flow<List<SupportMethodEntry>> = flow {
        emitAll(
            db.collection("support_methods")
                .whereEqualTo("status", "published")
                .snapshots()
                .map { qs ->
                    qs.documents.mapNotNull { doc ->
                        doc.toObject(
                            SupportMethodEntry::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.sortedBy { it.sortOrder }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w("SadafAdmin", "observePublishedSupportMethods fallback: ${error.message}")
                    emit(emptyList())
                }
        )
    }

    fun observeAllSupportMethodsForAdmin(): Flow<List<SupportMethodEntry>> = flow {
        emitAll(
            db.collection("support_methods")
                .snapshots()
                .map { qs ->
                    qs.documents.mapNotNull { doc ->
                        doc.toObject(
                            SupportMethodEntry::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.sortedBy { it.sortOrder }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.e("SadafAdmin", "observeAllSupportMethodsForAdmin error: ${error.message}")
                    emit(emptyList())
                }
        )
    }

    suspend fun saveSupportMethod(
        existingId: String?,
        status: String,
        title: String,
        methodType: String,
        accountHolder: String,
        accountNumber: String,
        paymentUrl: String,
        instructions: String,
        sortOrder: Int
    ): Result<Unit> {
        return try {
            requireAdminUser()
            val safeStatus = if (status == "draft") "draft" else "published"
            val cleanTitle = title.trim().take(80)
            val safeType = if (methodType in listOf("wallet", "bank", "link", "contact")) methodType else "wallet"
            val cleanHolder = accountHolder.trim().take(100)
            val cleanNumber = accountNumber.trim().take(120)
            val rawUrl = paymentUrl.trim().take(300)
            val cleanUrl = if (rawUrl.isBlank()) {
                ""
            } else {
                sanitizeHttpsUrl(rawUrl)
                    ?: throw IllegalArgumentException("رابط الدفع يجب أن يبدأ بـ https:// وبصيغة صحيحة وآمنة")
            }
            val cleanInstructions = instructions.trim().take(300)
            val safeOrder = sortOrder.coerceIn(0, 100)

            require(cleanTitle.isNotBlank()) { "اسم وسيلة الدعم مطلوب (مثل: زين كاش أو PayPal)" }
            require(cleanNumber.isNotBlank() || cleanUrl.isNotBlank()) {
                "يجب إدخال رقم الحساب/المحفظة أو رابط الدعم الآمن (https://)"
            }

            val docId = existingId?.takeIf { it.isNotBlank() } ?: "sup_${System.currentTimeMillis()}"
            val docRef = db.collection("support_methods").document(docId)

            if (existingId.isNullOrBlank()) {
                val payload = hashMapOf<String, Any>(
                    "status" to safeStatus,
                    "title" to cleanTitle,
                    "methodType" to safeType,
                    "accountHolder" to cleanHolder,
                    "accountNumber" to cleanNumber,
                    "paymentUrl" to cleanUrl,
                    "instructions" to cleanInstructions,
                    "sortOrder" to safeOrder,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = hashMapOf<String, Any>(
                    "status" to safeStatus,
                    "title" to cleanTitle,
                    "methodType" to safeType,
                    "accountHolder" to cleanHolder,
                    "accountNumber" to cleanNumber,
                    "paymentUrl" to cleanUrl,
                    "instructions" to cleanInstructions,
                    "sortOrder" to safeOrder,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "support_methods")
            Result.failure(e)
        }
    }

    suspend fun deleteSupportMethod(methodId: String): Result<Unit> {
        return try {
            requireAdminUser()
            db.collection("support_methods").document(methodId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "support_methods/$methodId")
            Result.failure(e)
        }
    }

    // ==================== Cloud Dawah Cards Management (/dawah_cards) ====================

    fun observePublishedDawahCards(): Flow<List<RemoteDawahCard>> = flow {
        emitAll(
            db.collection("dawah_cards")
                .whereEqualTo("status", "published")
                .snapshots()
                .map { qs ->
                    qs.documents.mapNotNull { doc ->
                        doc.toObject(
                            RemoteDawahCard::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w("SadafAdmin", "observePublishedDawahCards fallback: ${error.message}")
                    emit(emptyList())
                }
        )
    }

    fun observeAllDawahCardsForAdmin(): Flow<List<RemoteDawahCard>> = flow {
        emitAll(
            db.collection("dawah_cards")
                .snapshots()
                .map { qs ->
                    qs.documents.mapNotNull { doc ->
                        doc.toObject(
                            RemoteDawahCard::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.e("SadafAdmin", "observeAllDawahCardsForAdmin error: ${error.message}")
                    emit(emptyList())
                }
        )
    }

    suspend fun saveDawahCard(
        existingId: String?,
        status: String,
        category: String,
        title: String,
        arabicText: String,
        sourceRef: String,
        themeId: String
    ): Result<Unit> {
        return try {
            requireAdminUser()
            val safeStatus = if (status == "draft") "draft" else "published"
            val cleanCategory = category.trim().ifBlank { "قرآن كريم" }.take(50)
            val cleanTitle = title.trim().take(100)
            val cleanText = arabicText.trim().take(600)
            val cleanRef = sourceRef.trim().ifBlank { "تطبيق سَدْف" }.take(120)
            val safeTheme = if (themeId in listOf("emerald", "gold", "midnight", "amber")) themeId else "emerald"

            require(cleanTitle.isNotBlank()) { "عنوان البطاقة مطلوب" }
            require(cleanText.isNotBlank()) { "نص البطاقة الدعوية مطلوب" }

            val docId = existingId?.takeIf { it.isNotBlank() } ?: "card_${System.currentTimeMillis()}"
            val docRef = db.collection("dawah_cards").document(docId)

            if (existingId.isNullOrBlank()) {
                val payload = hashMapOf<String, Any>(
                    "status" to safeStatus,
                    "category" to cleanCategory,
                    "title" to cleanTitle,
                    "arabicText" to cleanText,
                    "sourceRef" to cleanRef,
                    "themeId" to safeTheme,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = hashMapOf<String, Any>(
                    "status" to safeStatus,
                    "category" to cleanCategory,
                    "title" to cleanTitle,
                    "arabicText" to cleanText,
                    "sourceRef" to cleanRef,
                    "themeId" to safeTheme,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "dawah_cards")
            Result.failure(e)
        }
    }

    suspend fun deleteDawahCard(cardId: String): Result<Unit> {
        return try {
            requireAdminUser()
            db.collection("dawah_cards").document(cardId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "dawah_cards/$cardId")
            Result.failure(e)
        }
    }

    // ==================== Co-Admins Management (Owner Admin Only: /admins) ====================

    fun observeAdminsForOwner(): Flow<List<CoAdminRecord>> = flow {
        emitAll(
            db.collection("admins")
                .snapshots()
                .map { qs ->
                    qs.documents.mapNotNull { doc ->
                        doc.toObject(
                            CoAdminRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w("SadafAdmin", "observeAdminsForOwner fallback: ${error.message}")
                    emit(emptyList())
                }
        )
    }

    suspend fun addCoAdmin(
        targetUid: String,
        email: String,
        displayName: String
    ): Result<Unit> {
        return try {
            val user = requireAdminUser()
            require(isOwnerAdminEmail(user.email)) { "فقط المالك الرئيسي للتطبيق يمكنه تعيين المشرفين." }
            val cleanUid = targetUid.trim()
            val cleanEmail = email.trim().take(120)
            val cleanName = displayName.trim().ifBlank { "مشرف سَدْف" }.take(80)

            require(cleanUid.matches(Regex("^[a-zA-Z0-9_\\-]{6,128}$"))) {
                "صيغة معرّف المستخدم (UID) غير صالحة"
            }
            require(cleanEmail.contains("@") && cleanEmail.length >= 5) {
                "يرجى إدخال بريد إلكتروني صحيح للمشرف"
            }

            val payload = hashMapOf<String, Any>(
                "email" to cleanEmail,
                "displayName" to cleanName,
                "role" to "admin",
                "addedBy" to (user.email ?: user.uid).take(120),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("admins").document(cleanUid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "admins/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun removeCoAdmin(targetUid: String): Result<Unit> {
        return try {
            val user = requireAdminUser()
            require(isOwnerAdminEmail(user.email)) { "فقط المالك الرئيسي للتطبيق يمكنه إزالة المشرفين." }
            db.collection("admins").document(targetUid.trim()).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "admins/$targetUid")
            Result.failure(e)
        }
    }

    companion object {
        const val OWNER_ADMIN_EMAIL = "skandar.iraqi@gmail.com"

        fun isOwnerAdminEmail(email: String?): Boolean {
            return email?.trim()?.lowercase() == OWNER_ADMIN_EMAIL
        }

        /**
         * Strictly validates and normalizes external links to safe HTTPS URLs.
         * Strips invisible RTL/LTR markers and whitespace, upgrades http:// or bare domains (e.g. t.me/channel)
         * to https://, and rejects dangerous URI schemes (javascript:, data:, intent:, file:, content:).
         */
        fun sanitizeHttpsUrl(raw: String?): String? {
            val cleaned = raw
                ?.replace(Regex("[\\u200B-\\u200F\\u202A-\\u202E\\uFEFF]"), "")
                ?.trim()
                .orEmpty()
            if (cleaned.isBlank() || cleaned.length > 300) return null
            if (cleaned.any { it.isWhitespace() }) return null

            val lower = cleaned.lowercase()
            val blockedSchemes = listOf("javascript:", "data:", "file:", "intent:", "content:", "vbscript:")
            if (blockedSchemes.any { lower.startsWith(it) }) return null

            val normalized = when {
                lower.startsWith("https://") -> "https://" + cleaned.substring(8)
                lower.startsWith("http://") -> "https://" + cleaned.substring(7)
                cleaned.contains("://") -> return null
                else -> "https://$cleaned"
            }

            if (normalized.length > 300) return null
            val hostPart = normalized.substringAfter("://").substringBefore("/").substringBefore("?").substringBefore("#")
            if (hostPart.isBlank() || !hostPart.contains('.') || hostPart.startsWith('.') || hostPart.endsWith('.')) {
                return null
            }
            return normalized
        }
    }
}
