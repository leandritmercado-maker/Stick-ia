package com.example

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.tasks.await
import java.util.UUID

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private const val APPCHECK_PREFS_NAME = "estick_ia_appcheck_prefs"
private const val KEY_LOCAL_DEBUG_ENABLED = "use_local_debug_token"
private const val KEY_LOCAL_DEBUG_TOKEN = "local_debug_token"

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
    val siteKey = context.getString(resId)
    return siteKey.takeIf { it.isNotBlank() }.also {
        if (it == null) Log.e(TAG, "recaptcha_site_key resource string is blank.")
    }
}

private fun writeDebugSecretSync(context: Context, token: String) {
    val persistenceKey = FirebaseApp.getInstance().persistenceKey
    val prefs = context.getSharedPreferences(
        "$DEBUG_STORE_PREFIX$persistenceKey",
        Context.MODE_PRIVATE
    )
    // Synchronous commit() ensures the secret is written before DebugAppCheckProviderFactory reads it.
    prefs.edit()
        .putString(DEBUG_SECRET_KEY, token)
        .commit()
}

fun getOrCreateLocalDebugToken(context: Context): String {
    val prefs = context.applicationContext.getSharedPreferences(APPCHECK_PREFS_NAME, Context.MODE_PRIVATE)
    val existing = prefs.getString(KEY_LOCAL_DEBUG_TOKEN, null)?.trim()
    if (!existing.isNullOrEmpty()) return existing
    val generated = UUID.randomUUID().toString()
    prefs.edit().putString(KEY_LOCAL_DEBUG_TOKEN, generated).commit()
    return generated
}

fun isLocalDebugTokenEnabled(context: Context): Boolean {
    val prefs = context.applicationContext.getSharedPreferences(APPCHECK_PREFS_NAME, Context.MODE_PRIVATE)
    return prefs.getBoolean(KEY_LOCAL_DEBUG_ENABLED, false)
}

fun saveAndEnableLocalDebugToken(context: Context, token: String) {
    val clean = token.trim().ifEmpty { getOrCreateLocalDebugToken(context) }
    val prefs = context.applicationContext.getSharedPreferences(APPCHECK_PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit()
        .putString(KEY_LOCAL_DEBUG_TOKEN, clean)
        .putBoolean(KEY_LOCAL_DEBUG_ENABLED, true)
        .commit()
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        writeDebugSecretSync(context, clean)
    } catch (e: Exception) {
        Log.e(TAG, "Failed writing local App Check debug token", e)
    }
}

fun disableLocalDebugToken(context: Context) {
    val prefs = context.applicationContext.getSharedPreferences(APPCHECK_PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putBoolean(KEY_LOCAL_DEBUG_ENABLED, false).commit()
}

suspend fun getAppCheckDiagnosticReason(): String? {
    return try {
        FirebaseAppCheck.getInstance().getAppCheckToken(false).await()
        null
    } catch (e: Exception) {
        Log.e(TAG, "App Check token fetch diagnostic failed", e)
        e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val appCheck = FirebaseAppCheck.getInstance()

        if (BuildConfig.DEBUG) {
            val intentDebugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            val localPrefs = context.applicationContext.getSharedPreferences(
                APPCHECK_PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val localDebugEnabled = localPrefs.getBoolean(KEY_LOCAL_DEBUG_ENABLED, false)
            val localDebugToken = localPrefs.getString(KEY_LOCAL_DEBUG_TOKEN, null)?.trim()

            when {
                !intentDebugToken.isNullOrEmpty() -> {
                    writeDebugSecretSync(context, intentDebugToken)
                    appCheck.installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    Log.d(TAG, "DebugAppCheckProviderFactory installed with intent debug token.")
                }

                localDebugEnabled && !localDebugToken.isNullOrEmpty() -> {
                    writeDebugSecretSync(context, localDebugToken)
                    appCheck.installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    Log.d(TAG, "DebugAppCheckProviderFactory installed with saved local debug token.")
                }

                else -> {
                    val siteKey = resolveRecaptchaSiteKey(context)
                    if (siteKey != null) {
                        appCheck.installAppCheckProviderFactory(
                            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                        )
                        Log.d(TAG, "RecaptchaAppCheckProviderFactory installed for standalone debug launch.")
                    } else {
                        appCheck.installAppCheckProviderFactory(
                            DebugAppCheckProviderFactory.getInstance()
                        )
                        Log.w(TAG, "No debug token or recaptcha_site_key; fell back to DebugAppCheckProviderFactory.")
                    }
                }
            }
        } else {
            val siteKey = resolveRecaptchaSiteKey(context)
            if (siteKey != null) {
                appCheck.installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
