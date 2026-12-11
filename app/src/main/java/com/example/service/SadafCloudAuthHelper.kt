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
 * Useful to immediately detect unregistered CI/Release keystores if Google Sign-In rejects the build.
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
 * Handles CancellationException cleanly, logs diagnostics on GetCredentialCancellationException,
 * and surfaces actionable SHA-1/config errors when Play Services immediately aborts the sign-in flow.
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
        onAuthError("معرّف ربط Google (default_web_client_id) غير متوفر في هذه النسخة؛ تأكد من وجود google-services.json عند بناء التطبيق.")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        val startedAt = SystemClock.elapsedRealtime()
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("نوع بيانات اعتماد غير متوقع عند تسجيل الدخول.")
            }
        } catch (e: GetCredentialCancellationException) {
            val elapsedMs = SystemClock.elapsedRealtime() - startedAt
            val rawMsg = e.errorMessage?.toString() ?: e.message.orEmpty()
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed after ${elapsedMs}ms: $rawMsg", e)
            val rapidOrSystemReject = elapsedMs < 1200L ||
                rawMsg.contains("blocked", ignoreCase = true) ||
                rawMsg.contains("reauth", ignoreCase = true) ||
                rawMsg.contains("developer", ignoreCase = true) ||
                rawMsg.contains("10")
            val cancelHint = if (rapidOrSystemReject) {
                val sha1 = getInstalledApkSha1Fingerprint(context)
                if (!sha1.isNullOrBlank()) {
                    "تعذر إكمال الربط مع خدمات Google (رفض فوري للجلسة). غالباً بصمة توقيع هذه النسخة (SHA-1) غير مضافة في Firebase Console:\n$sha1"
                } else {
                    "تعذر فتح نافذة اختيار حساب Google؛ تأكد من تسجيل حساب Google في الهاتف وتطابق بصمة التوقيع (SHA-1) في Firebase Console."
                }
            } else {
                "تم إلغاء نافذة اختيار حساب Google. اضغط الزر مرة أخرى لإتمام الربط."
            }
            onAuthCancelled(cancelHint)
        } catch (e: CancellationException) {
            // Rethrow so LeftCompositionCancellationException on unmount never logs as failure
            throw e
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google credentials available: ${e.message}", e)
            onAuthError("لم يتم العثور على حساب Google مسجّل على هاتفك. أضف حساب Google من إعدادات الهاتف ثم أعد المحاولة.")
        } catch (e: GetCredentialException) {
            Log.e("Auth", "Google CredentialManager error (${e.type}): ${e.errorMessage}", e)
            val rawMsg = e.errorMessage?.toString() ?: e.localizedMessage ?: e.type
            onAuthError(mapFriendlyGoogleAuthError(context, rawMsg))
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            val rawMsg = e.localizedMessage ?: e.message ?: e.javaClass.simpleName
            onAuthError(mapFriendlyGoogleAuthError(context, rawMsg))
        }
    }
}

private fun mapFriendlyGoogleAuthError(context: Context, rawMsg: String): String {
    return when {
        rawMsg.contains("10") || rawMsg.contains("DEVELOPER_ERROR", ignoreCase = true) || rawMsg.contains("28444") -> {
            val sha1 = getInstalledApkSha1Fingerprint(context)
            val shaSuffix = if (!sha1.isNullOrBlank()) "\nبصمة هذه النسخة (SHA-1):\n$sha1" else ""
            "بصمة التوقيع (SHA-1) لهذه النسخة غير مسجلة في Firebase Console.$shaSuffix"
        }
        rawMsg.contains("16") || rawMsg.contains("CANCELED", ignoreCase = true) ->
            "تم إيقاف نافذة تسجيل الدخول من خدمات Google Play. جرّب إعادة المحاولة أو تحقق من بصمة التوقيع (SHA-1)."
        rawMsg.contains("network", ignoreCase = true) || rawMsg.contains("7:") ->
            "تعذر الاتصال بخوادم Google؛ يرجى التحقق من اتصال الإنترنت والمحاولة مجدداً."
        rawMsg.contains("No credential", ignoreCase = true) || rawMsg.contains("28433") ->
            "لم يتم العثور على حساب Google متاح في هاتفك أو تم رفض الإذن من خدمات Google Play."
        rawMsg.contains("configuration", ignoreCase = true) || rawMsg.contains("disabled", ignoreCase = true) ->
            "مزود تسجيل الدخول بحساب Google غير مفعّل في Firebase Console (Authentication ← Sign-in method ← Google)."
        else ->
            "تعذر تسجيل الدخول بحساب Google: $rawMsg"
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
