package com.example.service

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val APP_CHECK_TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val META_PREFS_NAME = "sadaf_appcheck_meta"
private const val INJECTED_DEBUG_TOKEN_KEY = "intent_injected_debug_token"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

/**
 * Observable runtime diagnostics for Firebase App Check initialization and token pre-warming.
 * Surfaced inside AI error cards so HTTP 403 / attestation root causes are never hidden.
 */
object AppCheckDiagnostics {
    @Volatile
    var activeProviderLabel: String = "Uninitialized"

    @Volatile
    var lastTokenError: String? = null

    @Volatile
    var tokenPrewarmed: Boolean = false

    fun summaryForDiagnostics(): String {
        val err = lastTokenError?.trim()?.takeIf { it.isNotBlank() }
        return if (err != null) {
            "AppCheck[$activeProviderLabel]: ${err.take(150)}"
        } else {
            "AppCheck[$activeProviderLabel]"
        }
    }
}

/**
 * Configures Firebase App Check before Compose UI, ViewModels, or Firebase AI calls execute.
 * - Debug builds with a genuine intent-injected debug token (e.g., AI Studio streaming emulator):
 *   synchronously persists the token via `.commit()` and installs [DebugAppCheckProviderFactory].
 * - Release builds AND direct-install debug APKs on real devices where no debug token was ever
 *   injected via Intent: clears any stale SDK-generated unregistered debug UUID, resolves
 *   `recaptcha_site_key`, installs [RecaptchaAppCheckProviderFactory], and pre-warms the token.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val debugStorePrefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            val metaPrefs = context.getSharedPreferences(META_PREFS_NAME, Context.MODE_PRIVATE)

            if (!debugToken.isNullOrEmpty()) {
                // Synchronous commit() avoids a race condition before DebugAppCheckProviderFactory reads it.
                debugStorePrefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                metaPrefs.edit()
                    .putString(INJECTED_DEBUG_TOKEN_KEY, debugToken)
                    .commit()
                Log.d(APP_CHECK_TAG, "App Check debug secret configured from launch intent.")
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                AppCheckDiagnostics.activeProviderLabel = "DebugToken(Intent)"
                AppCheckDiagnostics.lastTokenError = null
                Log.d(APP_CHECK_TAG, "DebugAppCheckProviderFactory installed.")
                return
            }

            // Only reuse a persisted debug secret if it matches a token previously injected via launch intent.
            // Otherwise, DebugAppCheckProviderFactory's own auto-generated UUID is unregistered on Firebase
            // and would cause permanent HTTP 403 App Check rejections on real user devices.
            val savedInjectedToken = metaPrefs.getString(INJECTED_DEBUG_TOKEN_KEY, null)?.trim()
            val savedDebugSecret = debugStorePrefs.getString(DEBUG_SECRET_KEY, null)?.trim()
            if (!savedInjectedToken.isNullOrEmpty() && savedInjectedToken == savedDebugSecret) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                AppCheckDiagnostics.activeProviderLabel = "DebugToken(Cached)"
                AppCheckDiagnostics.lastTokenError = null
                Log.d(APP_CHECK_TAG, "DebugAppCheckProviderFactory installed from verified intent-injected token.")
                return
            }

            // Clear any poisoned SDK-generated unregistered UUID before installing reCAPTCHA Enterprise.
            if (!savedDebugSecret.isNullOrEmpty()) {
                debugStorePrefs.edit().remove(DEBUG_SECRET_KEY).commit()
                Log.d(APP_CHECK_TAG, "Cleared stale unregistered App Check debug UUID.")
            }

            if (installRecaptchaProviderIfConfigured(context)) {
                Log.d(APP_CHECK_TAG, "RecaptchaAppCheckProviderFactory installed for real-device debug build.")
                return
            }

            Log.w(APP_CHECK_TAG, "No debug token or reCAPTCHA key found; falling back to DebugAppCheckProviderFactory.")
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            AppCheckDiagnostics.activeProviderLabel = "DebugFallback(Unregistered)"
        } else {
            installRecaptchaProviderIfConfigured(context)
        }
    } catch (e: Exception) {
        AppCheckDiagnostics.activeProviderLabel = "InitError"
        AppCheckDiagnostics.lastTokenError = e.message ?: e::class.java.simpleName
        Log.e(APP_CHECK_TAG, "Failed to initialize Firebase App Check", e)
    }
}

private fun installRecaptchaProviderIfConfigured(context: Context): Boolean {
    val siteKey = runCatching {
        context.getString(com.example.R.string.recaptcha_site_key).trim()
    }.getOrNull().orEmpty()
    if (siteKey.isBlank()) {
        AppCheckDiagnostics.activeProviderLabel = "MissingRecaptchaKey"
        AppCheckDiagnostics.lastTokenError = "recaptcha_site_key is missing"
        Log.e(APP_CHECK_TAG, "recaptcha_site_key resource string is blank or missing.")
        return false
    }
    val appCheck = FirebaseAppCheck.getInstance()
    appCheck.installAppCheckProviderFactory(
        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
    )
    AppCheckDiagnostics.activeProviderLabel = "reCAPTCHA-Enterprise"
    AppCheckDiagnostics.lastTokenError = null
    // Pre-warm reCAPTCHA Enterprise attestation asynchronously during app startup so first AI call is instant.
    runCatching {
        appCheck.getAppCheckToken(false)
            .addOnSuccessListener {
                AppCheckDiagnostics.tokenPrewarmed = true
                AppCheckDiagnostics.lastTokenError = null
                Log.d(APP_CHECK_TAG, "App Check reCAPTCHA token pre-warmed.")
            }
            .addOnFailureListener { err ->
                AppCheckDiagnostics.tokenPrewarmed = false
                AppCheckDiagnostics.lastTokenError = err.message ?: err::class.java.simpleName
                Log.w(APP_CHECK_TAG, "App Check token pre-warm deferred: ${err.message}")
            }
    }
    Log.d(APP_CHECK_TAG, "RecaptchaAppCheckProviderFactory installed.")
    return true
}
