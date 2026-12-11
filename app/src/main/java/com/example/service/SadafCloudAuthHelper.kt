package com.example.service

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

private const val REGISTERED_DEBUG_SHA1 = "EE:DE:E3:F2:0F:C0:CF:25:F4:25:62:06:1A:65:EA:20:E8:BE:27:08"

/**
 * Runtime diagnostics snapshot to surface clear, actionable reasons if Google Cloud Sync fails to link.
 */
data class SyncAuthDiagnostics(
    val firebaseInitialized: Boolean,
    val hasWebClientId: Boolean,
    val apkSha1: String?,
    val packageName: String
)

/**
 * Safely returns FirebaseAuth only if FirebaseApp has been initialized from google-services.json.
 */
fun safeFirebaseAuthOrNull(context: Context): FirebaseAuth? {
    return try {
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            runCatching { FirebaseApp.initializeApp(appCtx) }
        }
        if (FirebaseApp.getApps(appCtx).isEmpty()) null else Firebase.auth
    } catch (e: Exception) {
        Log.e("Auth", "FirebaseAuth unavailable: ${e.message}", e)
        null
    }
}

/**
 * Resolves the Google Services generated `R.string.default_web_client_id`.
 */
private fun resolveWebClientIdOrNull(context: Context): String? {
    return try {
        context.getString(R.string.default_web_client_id).trim().takeIf { it.isNotBlank() }
    } catch (e: Exception) {
        Log.e("Auth", "R.string.default_web_client_id not found: ${e.message}", e)
        null
    }
}

/**
 * Computes the installed APK's active signing certificate SHA-1 fingerprint (colon-separated uppercase hex).
 */
@Suppress("DEPRECATION")
fun getInstalledApkSha1Fingerprint(context: Context): String? {
    return try {
        val pm = context.packageManager
        val pkgName = context.packageName
        val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val pkgInfo = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = pkgInfo.signingInfo
            val signatures = if (signingInfo != null) {
                if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
                else signingInfo.signingCertificateHistory
            } else {
                null
            }
            signatures?.firstOrNull()?.toByteArray()
        } else {
            val pkgInfo = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
            pkgInfo.signatures?.firstOrNull()?.toByteArray()
        }
        if (certBytes == null) return null
        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        digest.joinToString(":") { byte -> "%02X".format(byte) }
    } catch (e: Exception) {
        Log.w("Auth", "Could not read APK signing SHA-1: ${e.message}")
        null
    }
}

fun inspectSyncDiagnostics(context: Context): SyncAuthDiagnostics {
    val authReady = safeFirebaseAuthOrNull(context) != null
    val hasWebClient = resolveWebClientIdOrNull(context) != null
    val sha1 = getInstalledApkSha1Fingerprint(context)
    return SyncAuthDiagnostics(
        firebaseInitialized = authReady,
        hasWebClientId = hasWebClient,
        apkSha1 = sha1,
        packageName = context.packageName
    )
}

/**
 * Reactive FirebaseAuth state Flow for UI-level auth gating.
 */
fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun safeAuthStateFlow(context: Context): Flow<FirebaseUser?> {
    val auth = safeFirebaseAuthOrNull(context) ?: return flowOf(null)
    return auth.authStateFlow()
}

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Silent auto-sign-in on app startup using GetGoogleIdOption (one credential option per request).
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val auth = safeFirebaseAuthOrNull(context)
    if (auth == null) {
        onUnauthenticated()
        return
    }
    if (auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onUnauthenticated()
        return
    }
    val clientId = resolveWebClientIdOrNull(context)
    if (clientId == null) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In using GetSignInWithGoogleOption (strictly one credential option per request).
 * If Play Services immediately rejects GetSignInWithGoogleOption (e.g. GMS cooldown or OEM Credential Manager bug),
 * attempts a separate 1-option GetGoogleIdOption request before surfacing the exact GMS error + browser fallback option.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String?) -> Unit = {}
) {
    val auth = safeFirebaseAuthOrNull(context)
    if (auth == null) {
        Log.e("Auth", "FirebaseApp could not be initialized (missing google-services.json in APK).")
        onAuthError("ملف إعدادات Firebase غير مدمج في هذه النسخة من التطبيق؛ يرجى تثبيت نسخة رسمية مكتملة الإعداد.")
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("تعذر فتح نافذة تسجيل الدخول (سياق الشاشة غير متوفر).")
        return
    }
    val clientId = resolveWebClientIdOrNull(context)
    if (clientId == null) {
        Log.e("Auth", "R.string.default_web_client_id is missing.")
        onAuthError("معرّف ربط Google (default_web_client_id) غير متوفر في هذه النسخة.")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        val startedAt = SystemClock.elapsedRealtime()
        try {
            val cred = try {
                credentialManager.getCredential(activity, primaryRequest).credential
            } catch (cancelEx: GetCredentialCancellationException) {
                val elapsedPrimary = SystemClock.elapsedRealtime() - startedAt
                val primaryRaw = cancelEx.errorMessage?.toString() ?: cancelEx.message.orEmpty()
                Log.w("Auth", "Primary GetSignInWithGoogleOption cancelled after ${elapsedPrimary}ms: $primaryRaw", cancelEx)
                // If Play Services aborted almost instantaneously (< 1200ms), try separate 1-option GetGoogleIdOption
                if (elapsedPrimary < 1200L) {
                    val fallbackOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(clientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(fallbackOption)
                        .build()
                    credentialManager.getCredential(activity, fallbackRequest).credential
                } else {
                    throw cancelEx
                }
            } catch (e: CancellationException) {
                throw e
            } catch (primaryErr: GetCredentialException) {
                Log.w("Auth", "Primary GetSignInWithGoogleOption failed (${primaryErr.type}): ${primaryErr.errorMessage}", primaryErr)
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                credentialManager.getCredential(activity, fallbackRequest).credential
            }

            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("نوع بيانات اعتماد غير متوقع عند تسجيل الدخول.")
            }
        } catch (e: GetCredentialCancellationException) {
            val elapsedMs = SystemClock.elapsedRealtime() - startedAt
            val rawMsg = e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: e.message.orEmpty()
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed after ${elapsedMs}ms: $rawMsg", e)
            val rapidOrSystemReject = elapsedMs < 1500L ||
                rawMsg.contains("blocked", ignoreCase = true) ||
                rawMsg.contains("reauth", ignoreCase = true) ||
                rawMsg.contains("developer", ignoreCase = true) ||
                rawMsg.contains("10")
            val cancelHint = if (rapidOrSystemReject) {
                val sha1 = getInstalledApkSha1Fingerprint(context)
                val isRegisteredSha = sha1 != null && sha1.equals(REGISTERED_DEBUG_SHA1, ignoreCase = true)
                val detailSuffix = if (rawMsg.isNotBlank()) "\nالسبب التقني: $rawMsg" else ""
                if (isRegisteredSha) {
                    "أوقفت خدمات Google Play نافذة الدخول السريع على هذا الجهاز (غالباً بسبب تقييد مؤقت بعد محاولات سابقة أو إعدادات مدير كلمات المرور في الهاتف). اضغط زر «الدخول عبر المتصفح الآمن» بالأسفل لإتمام الربط فوراً.$detailSuffix"
                } else if (!sha1.isNullOrBlank()) {
                    "بصمة التوقيع (SHA-1) لهذه النسخة مختلفة عن المسجلة في Firebase:\n$sha1\nيمكنك استخدام «الدخول عبر المتصفح الآمن» بالأسفل لإتمام الربط مباشرة.$detailSuffix"
                } else {
                    "تعذر فتح نافذة الدخول السريع؛ جرّب زر «الدخول عبر المتصفح الآمن» بالأسفل.$detailSuffix"
                }
            } else {
                "تم إلغاء نافذة اختيار حساب Google. اضغط الزر مرة أخرى أو استخدم «الدخول عبر المتصفح الآمن» بالأسفل."
            }
            onAuthCancelled(cancelHint)
        } catch (e: CancellationException) {
            // Rethrow so LeftCompositionCancellationException on unmount never logs as failure
            throw e
        } catch (e: NoCredentialException) {
            val rawMsg = e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: e.message.orEmpty()
            Log.w("Auth", "No Google credentials available: $rawMsg", e)
            val detailSuffix = if (rawMsg.isNotBlank()) "\nالسبب التقني: $rawMsg" else ""
            onAuthError("لم تظهر حسابات Google في النافذة السريعة لهذا الجهاز. اضغط «الدخول عبر المتصفح الآمن» بالأسفل لإتمام الربط مباشرة.$detailSuffix")
        } catch (e: GetCredentialException) {
            Log.e("Auth", "Google CredentialManager error (${e.type}): ${e.errorMessage}", e)
            val rawMsg = e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: e.localizedMessage ?: e.type
            onAuthError(mapFriendlyGoogleAuthError(context, rawMsg))
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            val rawMsg = e.localizedMessage ?: e.message ?: e.javaClass.simpleName
            onAuthError(mapFriendlyGoogleAuthError(context, rawMsg))
        }
    }
}

/**
 * Official Firebase Google Sign-In via Chrome Custom Tab (OAuthProvider "google.com").
 * Uses the exact same Google Sign-In provider in Firebase Auth, bypassing GMS Credential Manager cooldowns
 * or OEM (e.g. Honor/Huawei) bottom-sheet restrictions.
 */
fun onGoogleBrowserSignInClicked(
    context: Context,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    val auth = safeFirebaseAuthOrNull(context)
    if (auth == null) {
        onAuthError("ملف إعدادات Firebase غير مدمج في هذه النسخة.")
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("تعذر فتح المتصفح الآمن لتسجيل الدخول.")
        return
    }
    scope.launch {
        try {
            val pending = auth.pendingAuthResult
            val result = if (pending != null) {
                pending.await()
            } else {
                val provider = OAuthProvider.newBuilder("google.com")
                    .setScopes(listOf("email", "profile"))
                    .addCustomParameter("prompt", "select_account")
                    .build()
                auth.startActivityForSignInWithProvider(activity, provider).await()
            }
            if (result.user != null) {
                onAuthSuccess()
            } else {
                onAuthError("لم يكتمل تسجيل الدخول عبر المتصفح الآمن؛ أعد المحاولة.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google browser OAuth sign-in failed", e)
            val raw = e.localizedMessage ?: e.message ?: e.javaClass.simpleName
            onAuthError("تعذر إتمام الربط عبر المتصفح الآمن: $raw")
        }
    }
}

private fun mapFriendlyGoogleAuthError(context: Context, rawMsg: String): String {
    val sha1 = getInstalledApkSha1Fingerprint(context)
    val isRegisteredSha = sha1 != null && sha1.equals(REGISTERED_DEBUG_SHA1, ignoreCase = true)
    return when {
        rawMsg.contains("10") || rawMsg.contains("DEVELOPER_ERROR", ignoreCase = true) || rawMsg.contains("28444") -> {
            val shaSuffix = if (!isRegisteredSha && !sha1.isNullOrBlank()) "\nبصمة هذه النسخة (SHA-1):\n$sha1" else ""
            "تعذر التحقق من جلسة الدخول السريع ($rawMsg).$shaSuffix\nجرّب زر «الدخول عبر المتصفح الآمن» بالأسفل."
        }
        rawMsg.contains("16") || rawMsg.contains("CANCELED", ignoreCase = true) ->
            "أوقفت خدمات Google Play نافذة الدخول السريع ($rawMsg). اضغط زر «الدخول عبر المتصفح الآمن» بالأسفل لإتمام الربط."
        rawMsg.contains("network", ignoreCase = true) || rawMsg.contains("7:") ->
            "تعذر الاتصال بخوادم Google؛ يرجى التحقق من اتصال الإنترنت والمحاولة مجدداً."
        rawMsg.contains("No credential", ignoreCase = true) || rawMsg.contains("28433") ->
            "لم تتوفر بيانات حساب Google في النافذة السريعة ($rawMsg). اضغط زر «الدخول عبر المتصفح الآمن» بالأسفل."
        rawMsg.contains("configuration", ignoreCase = true) || rawMsg.contains("disabled", ignoreCase = true) ->
            "مزود تسجيل الدخول بحساب Google غير مفعّل في Firebase Console (Authentication ← Sign-in method ← Google)."
        else ->
            "تعذر تسجيل الدخول السريع: $rawMsg\nيمكنك استخدام «الدخول عبر المتصفح الآمن» بالأسفل."
    }
}

/**
 * Sign-out wrapped in NonCancellable so CredentialManager cleanup finishes before Firebase signOut.
 */
fun signOutFromSadafCloud(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}
