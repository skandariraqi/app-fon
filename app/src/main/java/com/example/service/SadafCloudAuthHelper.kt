package com.example.service

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Standard Web Client ID for Sadaf Google Sign-In (Client Type 3 in google-services.json).
 * Infallible fallback if R8 resource shrinking or package namespace resolution omits default_web_client_id.
 */
const val SADAFF_DEFAULT_WEB_CLIENT_ID = "212387939966-134619c7u8cnvd59f82derguvvravplu.apps.googleusercontent.com"

/**
 * Safely returns FirebaseAuth only if FirebaseApp has been initialized.
 * Falls back to explicit FirebaseOptions initialization if auto-init did not run.
 */
fun safeFirebaseAuthOrNull(context: Context): FirebaseAuth? {
    return try {
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            runCatching { FirebaseApp.initializeApp(appCtx) }
        }
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            runCatching {
                val options = FirebaseOptions.Builder()
                    .setApplicationId("1:212387939966:android:28c6a319058fd6d1b67a2f")
                    .setProjectId("gen-lang-client-0752044301")
                    .setApiKey("AIzaSyBEK-2aqN5sWrget06ngCBvBhr0VzO6hHc")
                    .setStorageBucket("gen-lang-client-0752044301.firebasestorage.app")
                    .build()
                FirebaseApp.initializeApp(appCtx, options)
            }
        }
        if (FirebaseApp.getApps(appCtx).isEmpty()) null else Firebase.auth
    } catch (_: Exception) {
        null
    }
}

/**
 * Resolves the Google Services generated `default_web_client_id` string resource dynamically at runtime.
 * Guarantees SADAFF_DEFAULT_WEB_CLIENT_ID fallback so Credential Manager always receives a valid client ID.
 */
fun resolveDefaultWebClientId(context: Context): String {
    val pkgCandidates = listOf(context.packageName, "com.example", "com.aistudio.zadulmuslim.kwrypx").distinct()
    for (pkg in pkgCandidates) {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", pkg)
        if (resId != 0) {
            val value = runCatching { context.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
            if (value != null) return value
        }
    }
    return SADAFF_DEFAULT_WEB_CLIENT_ID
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

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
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
    val clientId = resolveDefaultWebClientId(context)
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
            val activityCtx = context.findActivity() ?: context
            val cred = credentialManager.getCredential(activityCtx, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In using GetSignInWithGoogleOption (one credential option per request).
 * Falls back cleanly to GetGoogleIdOption(filterByAuthorizedAccounts = false) on devices where
 * the bottom-sheet button flow returns NoCredential/Unsupported.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val auth = safeFirebaseAuthOrNull(context)
    if (auth == null) {
        Log.e("SadafAuth", "FirebaseApp could not be initialized.")
        onAuthError("تعذر تهيئة خدمات المزامنة السحابية؛ يرجى التأكد من اتصال الإنترنت وإعادة المحاولة.")
        return
    }
    val clientId = resolveDefaultWebClientId(context)
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val activity = context.findActivity()
            if (activity == null) {
                onAuthError("تعذر فتح نافذة تسجيل الدخول (سياق الشاشة غير متوفر)")
                return@launch
            }
            val cred = try {
                credentialManager.getCredential(activity, primaryRequest).credential
            } catch (cancelEx: GetCredentialCancellationException) {
                throw cancelEx
            } catch (primaryErr: Exception) {
                Log.w("Auth", "Primary GetSignInWithGoogleOption failed (${primaryErr.javaClass.simpleName}): ${primaryErr.message}, trying GetGoogleIdOption fallback", primaryErr)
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
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            val rawMsg = e.localizedMessage ?: e.message ?: e.javaClass.simpleName
            val friendlyMsg = when {
                rawMsg.contains("10") || rawMsg.contains("DEVELOPER_ERROR", ignoreCase = true) ->
                    "تعذر التحقق من بصمة المفتاح (SHA-1) لتطبيقك مع إعدادات Firebase Console. يرجى تثبيت النسخة الرسمية الصادرة من GitHub مع المفتاح المسجل."
                rawMsg.contains("16") || rawMsg.contains("CANCELED", ignoreCase = true) ->
                    "تم إلغاء عملية تسجيل الدخول."
                rawMsg.contains("network", ignoreCase = true) || rawMsg.contains("7") ->
                    "تعذر الاتصال بخوادم Google؛ يرجى التحقق من اتصال الإنترنت والمحاولة مجدداً."
                rawMsg.contains("No credential", ignoreCase = true) || rawMsg.contains("28433") ->
                    "لم يتم العثور على حساب Google متاح في هاتفك أو تم رفض الإذن من خدمات Google Play."
                rawMsg.contains("configuration", ignoreCase = true) || rawMsg.contains("disabled", ignoreCase = true) ->
                    "مزود تسجيل الدخول بحساب Google غير مفعّل في Firebase Console (Authentication -> Sign-in method -> Google)."
                else ->
                    "تعذر تسجيل الدخول بحساب Google: $rawMsg"
            }
            onAuthError(friendlyMsg)
        }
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
