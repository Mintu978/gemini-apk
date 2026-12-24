package com.example.util

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.edit
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private const val PENDING_RECAPTCHA_SITE_KEY = "recaptcha-site-key-pending-publish"

fun ensureFirebaseInitialized(context: Context): Boolean {
    val appContext = context.applicationContext ?: context
    if (FirebaseApp.getApps(appContext).isNotEmpty()) return true
    val initialized = FirebaseApp.initializeApp(appContext)
    if (initialized == null) {
        Log.e(
            TAG,
            "FirebaseApp could not initialize because google-services resources " +
                "(google_app_id / project_id / google_api_key) are missing from this APK. " +
                "Ensure app/google-services.json is present (or GOOGLE_SERVICES_JSON_BASE64 is set in GitHub Actions)."
        )
        return false
    }
    return true
}

@SuppressLint("DiscouragedApi")
private fun resolveRecaptchaSiteKey(context: Context): String? {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        return null
    }
    val siteKey = context.getString(resId).trim()
    if (siteKey.isEmpty() || siteKey == PENDING_RECAPTCHA_SITE_KEY) {
        Log.e(TAG, "recaptcha_site_key resource string is blank or still pending publish.")
        return null
    }
    return siteKey
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (!ensureFirebaseInitialized(context)) {
            return
        }

        if (BuildConfig.DEBUG) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                // Must use commit() synchronously before DebugAppCheckProviderFactory reads it.
                @SuppressLint("ApplySharedPref")
                prefs.edit(commit = true) {
                    putString(DEBUG_SECRET_KEY, debugToken)
                }
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "App Check debug secret persisted; DebugAppCheckProviderFactory installed.")
                return
            }

            val persistedDebugToken = prefs.getString(DEBUG_SECRET_KEY, null)
            if (!persistedDebugToken.isNullOrEmpty()) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "Using persisted debug secret; DebugAppCheckProviderFactory installed.")
                return
            }

            // Standalone debug APK launched on a real device (e.g., from GitHub Releases) has no
            // registered debug token; use reCAPTCHA Enterprise when a real site key is bundled.
            val siteKey = resolveRecaptchaSiteKey(context)
            if (siteKey != null) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                Log.d(TAG, "No debug token present; RecaptchaAppCheckProviderFactory installed.")
            } else {
                Log.w(TAG, "No debug token or reCAPTCHA key available; falling back to DebugAppCheckProviderFactory.")
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
            }
        } else {
            val siteKey = resolveRecaptchaSiteKey(context)
            if (siteKey != null) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
