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
 * Safely returns FirebaseAuth only if FirebaseApp has been initialized (e.g. google-services.json is bundled).
 * Prevents crashes on CI/GitHub Actions builds where google-services.json may be omitted.
 */
fun safeFirebaseAuthOrNull(context: Context): FirebaseAuth? {
    return try {
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            runCatching { FirebaseApp.initializeApp(appCtx) }
        }
        if (FirebaseApp.getApps(appCtx).isEmpty()) null else Firebase.auth
    } catch (_: Exception) {
        null
    }
}

/**
 * Resolves the Google Services generated `default_web_client_id` string resource dynamically at runtime.
 * Avoids compile-time `Unresolved reference 'default_web_client_id'` when building in CI without `google-services.json`.
 */
fun resolveDefaultWebClientId(context: Context): String? {
    val pkgCandidates = listOf(context.packageName, "com.example").distinct()
    for (pkg in pkgCandidates) {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", pkg)
        if (resId != 0) {
            val value = runCatching { context.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
            if (value != null) return value
        }
    }
    return null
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
    if (clientId.isNullOrBlank()) {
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
        Log.e("SadafAuth", "FirebaseApp is not initialized; google-services.json was not bundled in this build.")
        onAuthError("المزامنة السحابية غير مفعّلة في هذه النسخة التجريبية؛ يرجى تثبيت النسخة الرسمية المكتملة لتفعيل تسجيل الدخول بحساب Google.")
        return
    }
    val clientId = resolveDefaultWebClientId(context)
    if (clientId.isNullOrBlank()) {
        Log.e("SadafAuth", "default_web_client_id string resource is missing in this build.")
        onAuthError("تعذر تهيئة تسجيل الدخول بحساب Google في هذا الإصدار؛ يرجى التحديث لأحدث نسخة.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val activity = context.findActivity()
            if (activity == null) {
                onAuthError("تعذر فتح نافذة تسجيل الدخول")
                return@launch
            }
            val cred = try {
                credentialManager.getCredential(activity, primaryRequest).credential
            } catch (cancelEx: GetCredentialCancellationException) {
                throw cancelEx
            } catch (primaryErr: Exception) {
                Log.w("Auth", "Primary GetSignInWithGoogleOption failed (${primaryErr.javaClass.simpleName}), trying GetGoogleIdOption fallback", primaryErr)
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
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
                onAuthError("نوع بيانات اعتماد غير متوقع")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError("تعذر تسجيل الدخول بحساب Google: ${e.localizedMessage ?: e.javaClass.simpleName}")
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
