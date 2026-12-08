package com.example.service

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class FeedbackTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val category: String = "اقتراح", // "اقتراح" | "تصحيح نص" | "مشكلة تقنية" | "استفسار"
    val message: String = "",
    val status: String = "NEW", // "NEW" | "IN_REVIEW" | "RESOLVED"
    val adminReply: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminBroadcast(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val seasonTag: String = "تنبيه عام",
    val published: Boolean = true,
    val createdBy: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReleaseNotesConfig(
    val versionName: String = "",
    val title: String = "ما الجديد في تطبيق سَدْف",
    val highlights: List<String> = emptyList(),
    val published: Boolean = false,
    val updatedBy: String = "",
    val updatedAt: Timestamp? = null
)

/**
 * Firestore Community & Admin Operations Repository (Zero-AI):
 * 1. User Feedback & Content Correction Tickets (`/feedback_tickets/{ticketId}`)
 * 2. Seasonal / Urgent Cloud Admin Broadcasts (`/admin_broadcasts/{broadcastId}`)
 * 3. In-App What's New Release Notes (`/app_config/release_notes`)
 */
class SadafCommunityRepository(context: Context) {
    private val appContext = context.applicationContext
    private fun getFirestoreOrNull(): FirebaseFirestore? {
        if (safeFirebaseAuthOrNull(appContext) == null) return null
        return runCatching {
            FirebaseFirestore.getInstance(SadafCloudRepository.resolveFirestoreDatabaseId(appContext))
        }.getOrNull()
    }

    private fun ticketsColOrNull() = getFirestoreOrNull()?.collection("feedback_tickets")
    private fun broadcastsColOrNull() = getFirestoreOrNull()?.collection("admin_broadcasts")
    private fun releaseNotesDocOrNull() = getFirestoreOrNull()?.collection("app_config")?.document("release_notes")

    // -------------------- 1. FEEDBACK TICKETS --------------------

    suspend fun submitFeedbackTicket(
        userId: String,
        userName: String,
        userEmail: String,
        category: String,
        message: String
    ): Result<Unit> {
        val cleanMsg = message.trim()
        if (userId.isBlank() || cleanMsg.length !in 5..1500) {
            return Result.failure(IllegalArgumentException("يرجى كتابة رسالة واضحة (5 إلى 1500 حرف)"))
        }
        val col = ticketsColOrNull()
            ?: return Result.failure(IllegalStateException("المزامنة السحابية غير متاحة حالياً"))
        return try {
            val payload = hashMapOf<String, Any>(
                "userId" to userId,
                "userName" to userName.ifBlank { "مستخدم سَدْف" }.take(80),
                "userEmail" to userEmail.take(120),
                "category" to category.ifBlank { "اقتراح" }.take(40),
                "message" to cleanMsg,
                "status" to "NEW",
                "adminReply" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            col.add(payload).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e("SadafCommunityRepo", "submitFeedbackTicket failed", e)
            Result.failure(e)
        }
    }

    fun observeMyTickets(userId: String): Flow<List<FeedbackTicket>> = callbackFlow {
        val col = ticketsColOrNull()
        if (userId.isBlank() || col == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = col
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w("SadafCommunityRepo", "observeMyTickets error: ${err.message}")
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FeedbackTicket::class.java)?.copy(id = doc.id)
                }?.sortedByDescending { it.createdAt?.seconds ?: 0L }.orEmpty()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun observeAllTicketsForAdmin(): Flow<List<FeedbackTicket>> = callbackFlow {
        val col = ticketsColOrNull()
        if (col == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = col.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w("SadafCommunityRepo", "observeAllTicketsForAdmin error: ${err.message}")
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { doc ->
                doc.toObject(FeedbackTicket::class.java)?.copy(id = doc.id)
            }?.sortedByDescending { it.createdAt?.seconds ?: 0L }.orEmpty()
            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    suspend fun replyToTicket(ticketId: String, status: String, adminReply: String): Result<Unit> {
        if (ticketId.isBlank()) return Result.failure(IllegalArgumentException("Missing ticketId"))
        val col = ticketsColOrNull()
            ?: return Result.failure(IllegalStateException("المزامنة السحابية غير متاحة حالياً"))
        val safeStatus = if (status in listOf("NEW", "IN_REVIEW", "RESOLVED")) status else "IN_REVIEW"
        return try {
            col.document(ticketId).update(
                mapOf(
                    "status" to safeStatus,
                    "adminReply" to adminReply.trim().take(1500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e("SadafCommunityRepo", "replyToTicket failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteTicket(ticketId: String): Result<Unit> {
        if (ticketId.isBlank()) return Result.failure(IllegalArgumentException("Missing ticketId"))
        val col = ticketsColOrNull()
            ?: return Result.failure(IllegalStateException("المزامنة السحابية غير متاحة حالياً"))
        return try {
            col.document(ticketId).delete().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e("SadafCommunityRepo", "deleteTicket failed", e)
            Result.failure(e)
        }
    }

    // -------------------- 2. ADMIN BROADCASTS --------------------

    fun observePublishedBroadcasts(): Flow<List<AdminBroadcast>> = callbackFlow {
        val col = broadcastsColOrNull()
        if (col == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = col
            .whereEqualTo("published", true)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w("SadafCommunityRepo", "observePublishedBroadcasts error: ${err.message}")
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(AdminBroadcast::class.java)?.copy(id = doc.id)
                }?.sortedByDescending { it.createdAt?.seconds ?: 0L }.orEmpty()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun observeAllBroadcastsForAdmin(): Flow<List<AdminBroadcast>> = callbackFlow {
        val col = broadcastsColOrNull()
        if (col == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = col.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w("SadafCommunityRepo", "observeAllBroadcastsForAdmin error: ${err.message}")
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { doc ->
                doc.toObject(AdminBroadcast::class.java)?.copy(id = doc.id)
            }?.sortedByDescending { it.createdAt?.seconds ?: 0L }.orEmpty()
            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    suspend fun publishBroadcast(
        title: String,
        body: String,
        seasonTag: String,
        createdBy: String
    ): Result<Unit> {
        val t = title.trim()
        val b = body.trim()
        if (t.length !in 2..140 || b.length !in 5..1200) {
            return Result.failure(IllegalArgumentException("يرجى إدخال عنوان ونص مناسب للتنبيه"))
        }
        val col = broadcastsColOrNull()
            ?: return Result.failure(IllegalStateException("المزامنة السحابية غير متاحة حالياً"))
        return try {
            val payload = hashMapOf<String, Any>(
                "title" to t,
                "body" to b,
                "seasonTag" to seasonTag.ifBlank { "تنبيه عام" }.take(40),
                "published" to true,
                "createdBy" to createdBy.take(120),
                "createdAt" to FieldValue.serverTimestamp()
            )
            col.add(payload).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e("SadafCommunityRepo", "publishBroadcast failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteBroadcast(broadcastId: String): Result<Unit> {
        if (broadcastId.isBlank()) return Result.failure(IllegalArgumentException("Missing broadcastId"))
        val col = broadcastsColOrNull()
            ?: return Result.failure(IllegalStateException("المزامنة السحابية غير متاحة حالياً"))
        return try {
            col.document(broadcastId).delete().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e("SadafCommunityRepo", "deleteBroadcast failed", e)
            Result.failure(e)
        }
    }

    // -------------------- 3. WHAT'S NEW RELEASE NOTES --------------------

    fun observeReleaseNotes(): Flow<ReleaseNotesConfig> = callbackFlow {
        val doc = releaseNotesDocOrNull()
        if (doc == null) {
            trySend(ReleaseNotesConfig())
            close()
            return@callbackFlow
        }
        val listener = doc.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w("SadafCommunityRepo", "observeReleaseNotes error: ${err.message}")
                return@addSnapshotListener
            }
            val cfg = snap?.toObject(ReleaseNotesConfig::class.java) ?: ReleaseNotesConfig()
            trySend(cfg)
        }
        awaitClose { listener.remove() }
    }

    suspend fun saveReleaseNotes(
        versionName: String,
        title: String,
        highlights: List<String>,
        published: Boolean,
        updatedBy: String
    ): Result<Unit> {
        val cleanVer = versionName.trim()
        val cleanHighlights = highlights.map { it.trim() }.filter { it.isNotBlank() }.take(12)
        if (cleanVer.length !in 1..30) {
            return Result.failure(IllegalArgumentException("يرجى إدخال رقم الإصدار (مثال: 2.5)"))
        }
        val doc = releaseNotesDocOrNull()
            ?: return Result.failure(IllegalStateException("المزامنة السحابية غير متاحة حالياً"))
        return try {
            val payload = hashMapOf<String, Any>(
                "versionName" to cleanVer,
                "title" to title.trim().ifBlank { "ما الجديد في تطبيق سَدْف" }.take(120),
                "highlights" to cleanHighlights,
                "published" to published,
                "updatedBy" to updatedBy.take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            doc.set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e("SadafCommunityRepo", "saveReleaseNotes failed", e)
            Result.failure(e)
        }
    }
}
