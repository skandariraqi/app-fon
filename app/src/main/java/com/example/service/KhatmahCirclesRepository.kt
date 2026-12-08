package com.example.service

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

data class JuzSlotAssignment(
    val uid: String = "",
    val memberName: String = "",
    val status: String = "CLAIMED" // "CLAIMED" or "COMPLETED"
) {
    val isCompleted: Boolean get() = status == "COMPLETED"

    fun encode(): String = "${uid.trim()}|${memberName.replace("|", " ").trim()}|$status"

    companion object {
        fun decode(raw: String?): JuzSlotAssignment? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.split("|")
            if (parts.size < 3) return null
            return JuzSlotAssignment(
                uid = parts[0],
                memberName = parts[1],
                status = parts[2]
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class KhatmahCircle(
    @DocumentId val id: String = "",
    val title: String = "",
    val inviteCode: String = "",
    val creatorUid: String = "",
    val creatorName: String = "",
    val memberUids: List<String> = emptyList(),
    val juzAssignments: Map<String, String> = emptyMap(), // "1".."30" -> "uid|name|CLAIMED|COMPLETED"
    val completedCount: Int = 0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun assignmentForJuz(juz: Int): JuzSlotAssignment? =
        JuzSlotAssignment.decode(juzAssignments[juz.toString()])
}

/**
 * Multi-user Firestore Repository for Group & Family Khatmah Circles (`/khatmah_circles/{circleId}`).
 * Allows creating a circle with a 6-character shareable invite code, joining by code,
 * and claiming/completing any of the 30 Ajzaa in real time.
 */
class KhatmahCirclesRepository(context: Context) {
    private val appContext = context.applicationContext
    private fun getCirclesColOrNull(): com.google.firebase.firestore.CollectionReference? {
        if (safeFirebaseAuthOrNull(appContext) == null) return null
        return runCatching {
            FirebaseFirestore.getInstance(SadafCloudRepository.resolveFirestoreDatabaseId(appContext))
                .collection("khatmah_circles")
        }.getOrNull()
    }

    fun observeMyCircles(userId: String): Flow<List<KhatmahCircle>> = callbackFlow {
        val col = getCirclesColOrNull()
        if (userId.isBlank() || col == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = col
            .whereArrayContains("memberUids", userId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w("KhatmahCirclesRepo", "observeMyCircles error: ${err.message}")
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(KhatmahCircle::class.java)?.copy(id = doc.id)
                }?.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }.orEmpty()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun createCircle(
        creatorUid: String,
        creatorName: String,
        title: String
    ): Result<KhatmahCircle> {
        val cleanTitle = title.trim()
        if (creatorUid.isBlank() || cleanTitle.length !in 2..120) {
            return Result.failure(IllegalArgumentException("يرجى كتابة اسم صالح للختمة (2 إلى 120 حرفاً)"))
        }
        val col = getCirclesColOrNull()
            ?: return Result.failure(IllegalStateException("المزامنة السحابية غير متاحة حالياً"))
        return try {
            val inviteCode = generateInviteCode()
            val docRef = col.document()
            val payload = hashMapOf<String, Any>(
                "title" to cleanTitle,
                "inviteCode" to inviteCode,
                "creatorUid" to creatorUid,
                "creatorName" to creatorName.ifBlank { "مسلم" }.take(60),
                "memberUids" to listOf(creatorUid),
                "juzAssignments" to emptyMap<String, String>(),
                "completedCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                KhatmahCircle(
                    id = docRef.id,
                    title = cleanTitle,
                    inviteCode = inviteCode,
                    creatorUid = creatorUid,
                    creatorName = creatorName.ifBlank { "مسلم" },
                    memberUids = listOf(creatorUid)
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e("KhatmahCirclesRepo", "createCircle failed", e)
            Result.failure(e)
        }
    }

    suspend fun joinByInviteCode(userId: String, rawCode: String): Result<KhatmahCircle> {
        val code = rawCode.trim().uppercase()
        if (userId.isBlank() || code.length != 6) {
            return Result.failure(IllegalArgumentException("كود الدعوة يجب أن يتكون من 6 أحرف/أرقام"))
        }
        val col = getCirclesColOrNull()
            ?: return Result.failure(IllegalStateException("المزامنة السحابية غير متاحة حالياً"))
        return try {
            val querySnap = col
                .whereEqualTo("inviteCode", code)
                .limit(1)
                .get()
                .await()
            val doc = querySnap.documents.firstOrNull()
                ?: return Result.failure(NoSuchElementException("لم يتم العثور على ختمة بهذا الكود ($code)"))

            val circle = doc.toObject(KhatmahCircle::class.java)?.copy(id = doc.id)
                ?: return Result.failure(IllegalStateException("تعذر قراءة بيانات الختمة"))

            if (userId !in circle.memberUids) {
                val updatedMembers = (circle.memberUids + userId).distinct()
                doc.reference.update(
                    mapOf(
                        "memberUids" to updatedMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(circle.copy(memberUids = updatedMembers))
            } else {
                Result.success(circle)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e("KhatmahCirclesRepo", "joinByInviteCode failed", e)
            Result.failure(e)
        }
    }

    suspend fun updateJuzSlot(
        circle: KhatmahCircle,
        juzNumber: Int,
        userId: String,
        memberName: String,
        action: String // "CLAIM", "COMPLETE", "RELEASE"
    ): Result<Unit> {
        if (circle.id.isBlank() || userId.isBlank() || juzNumber !in 1..30) {
            return Result.failure(IllegalArgumentException("بيانات الجزء غير صالحة"))
        }
        return try {
            val nextMap = circle.juzAssignments.toMutableMap()
            val key = juzNumber.toString()
            when (action) {
                "CLAIM" -> nextMap[key] = JuzSlotAssignment(userId, memberName.ifBlank { "عضو" }.take(40), "CLAIMED").encode()
                "COMPLETE" -> nextMap[key] = JuzSlotAssignment(userId, memberName.ifBlank { "عضو" }.take(40), "COMPLETED").encode()
                "RELEASE" -> nextMap.remove(key)
            }
            val completedCount = nextMap.values.count { JuzSlotAssignment.decode(it)?.isCompleted == true }
            val nextMembers = if (userId in circle.memberUids) circle.memberUids else (circle.memberUids + userId)

            val col = getCirclesColOrNull()
                ?: return Result.failure(IllegalStateException("المزامنة السحابية غير متاحة حالياً"))
            col.document(circle.id).update(
                mapOf(
                    "memberUids" to nextMembers,
                    "juzAssignments" to nextMap,
                    "completedCount" to completedCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e("KhatmahCirclesRepo", "updateJuzSlot failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteCircle(circleId: String): Result<Unit> {
        if (circleId.isBlank()) return Result.failure(IllegalArgumentException("Missing circleId"))
        val col = getCirclesColOrNull()
            ?: return Result.failure(IllegalStateException("المزامنة السحابية غير متاحة حالياً"))
        return try {
            col.document(circleId).delete().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e("KhatmahCirclesRepo", "deleteCircle failed", e)
            Result.failure(e)
        }
    }

    companion object {
        private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        fun generateInviteCode(): String {
            return (1..6).map { CODE_CHARS[Random.nextInt(CODE_CHARS.length)] }.joinToString("")
        }
    }
}
