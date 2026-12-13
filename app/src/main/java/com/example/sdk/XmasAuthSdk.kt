package com.example.sdk

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * XmasAuthSdk — Drop-in SDK for external Android apps to authenticate via Xmas Service.
 *
 * Security & Privacy Guarantee:
 * Xmas Service ONLY returns the verified email address (never passwords, tokens, or extra PII).
 */
object XmasAuthSdk {
  const val SCHEME = "xmassso"
  const val HOST_AUTH = "auth"
  const val ACTION_AUTH = "com.xmas.service.ACTION_AUTH"
  const val QUERY_CALLBACK = "callback"
  const val QUERY_APP_NAME = "app_name"
  const val EXTRA_EMAIL = "email"

  private val BLOCKED_CALLBACK_SCHEMES = setOf("javascript", "data", "file", "content", "vbscript")

  sealed interface XmasAuthResult {
    data class Success(val email: String) : XmasAuthResult

    data class Cancelled(val reason: String = "User declined or cancelled") : XmasAuthResult

    data class Error(val message: String) : XmasAuthResult
  }

  data class IncomingAuthRequest(
    val appName: String,
    val callbackUri: String?,
    val isActivityForResult: Boolean,
    val rawUri: String?,
  )

  /** External App Helper: Build deep link URI `xmassso://auth?callback=...&app_name=...` */
  fun buildDeepLinkUri(callbackUri: String, appName: String? = null): Uri {
    return Uri.Builder()
      .scheme(SCHEME)
      .authority(HOST_AUTH)
      .appendQueryParameter(QUERY_CALLBACK, callbackUri)
      .apply {
        if (!appName.isNullOrBlank()) {
          appendQueryParameter(QUERY_APP_NAME, appName.trim())
        }
      }
      .build()
  }

  /** External App Helper: Create Intent to launch Xmas Service via Deep Link. */
  fun createDeepLinkIntent(callbackUri: String, appName: String? = null): Intent {
    return Intent(Intent.ACTION_VIEW, buildDeepLinkUri(callbackUri, appName)).apply {
      addCategory(Intent.CATEGORY_BROWSABLE)
    }
  }

  /** External App Helper: Launch Xmas Service via Deep Link directly from Context. */
  fun launchDeepLinkAuth(context: Context, callbackUri: String, appName: String? = null) {
    val intent = createDeepLinkIntent(callbackUri, appName)
    if (context !is Activity) {
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
  }

  /** External App Helper: Create Intent for ActivityResultContracts.StartActivityForResult. */
  fun createActivityResultIntent(appName: String? = null): Intent {
    return Intent(ACTION_AUTH).apply {
      if (!appName.isNullOrBlank()) {
        putExtra(QUERY_APP_NAME, appName.trim())
      }
    }
  }

  /** External App Helper: Parse the email-only result from a deep link callback Intent. */
  fun parseDeepLinkCallback(uri: Uri?): XmasAuthResult {
    if (uri == null) return XmasAuthResult.Error("Missing callback URI")
    val error = uri.getQueryParameter("error")
    if (!error.isNullOrBlank()) {
      return XmasAuthResult.Cancelled(error)
    }
    val email = uri.getQueryParameter(EXTRA_EMAIL)?.trim()
    return if (!email.isNullOrEmpty()) {
      XmasAuthResult.Success(email)
    } else {
      XmasAuthResult.Error("No email returned in callback")
    }
  }

  /** External App Helper: Parse the email-only result from ActivityResult. */
  fun parseActivityResult(resultCode: Int, data: Intent?): XmasAuthResult {
    if (resultCode != Activity.RESULT_OK) {
      return XmasAuthResult.Cancelled()
    }
    val email = data?.getStringExtra(EXTRA_EMAIL)?.trim()
    return if (!email.isNullOrEmpty()) {
      XmasAuthResult.Success(email)
    } else {
      XmasAuthResult.Error("No email returned in activity result")
    }
  }

  /** Internal Server-App Parser: Validates incoming external app deep links or SDK intents. */
  fun parseIncomingIntent(intent: Intent?): IncomingAuthRequest? {
    if (intent == null) return null

    if (intent.action == ACTION_AUTH) {
      val appName =
        intent.getStringExtra(QUERY_APP_NAME)?.takeIf { it.isNotBlank() } ?: "External App"
      return IncomingAuthRequest(
        appName = appName,
        callbackUri = null,
        isActivityForResult = true,
        rawUri = ACTION_AUTH,
      )
    }

    val data = intent.data ?: return null
    val scheme = data.scheme?.lowercase()
    if ((scheme == SCHEME || scheme == "xmas-service") && data.host?.lowercase() == HOST_AUTH) {
      val callbackRaw = data.getQueryParameter(QUERY_CALLBACK)?.trim()
      val validatedCallback = callbackRaw?.takeIf { isSafeCallbackUri(it) }
      val appName =
        data.getQueryParameter(QUERY_APP_NAME)?.takeIf { it.isNotBlank() }
          ?: validatedCallback?.let { Uri.parse(it).scheme?.uppercase() + " App" }
          ?: "External App"

      return IncomingAuthRequest(
        appName = appName,
        callbackUri = validatedCallback,
        isActivityForResult = false,
        rawUri = data.toString(),
      )
    }

    return null
  }

  /** Strictly validates callback URIs to block unsafe schemes like javascript:, file:, data:. */
  fun isSafeCallbackUri(callbackUri: String): Boolean {
    val parsed = runCatching { Uri.parse(callbackUri.trim()) }.getOrNull() ?: return false
    val scheme = parsed.scheme?.lowercase() ?: return false
    if (scheme.isBlank() || scheme in BLOCKED_CALLBACK_SCHEMES) return false
    return true
  }

  /**
   * Builds the response URI containing ONLY the verified email parameter.
   * No password, tokens, or additional profile fields are ever appended.
   */
  fun buildEmailOnlyCallbackUri(callbackUri: String, email: String): Uri {
    return Uri.parse(callbackUri)
      .buildUpon()
      .appendQueryParameter(EXTRA_EMAIL, email)
      .build()
  }

  const val EXTERNAL_APP_SDK_SNIPPET = """object XmasAuthSdk {
    fun requestLogin(context: Context, callbackUri: String, appName: String) {
        val deepLink = Uri.Builder()
            .scheme("xmassso")
            .authority("auth")
            .appendQueryParameter("callback", callbackUri)
            .appendQueryParameter("app_name", appName)
            .build()
        context.startActivity(Intent(Intent.ACTION_VIEW, deepLink))
    }

    fun readVerifiedEmail(callbackIntent: Intent?): String? {
        return callbackIntent?.data?.getQueryParameter("email")
    }
}"""

  const val EXTERNAL_APP_MANIFEST_SNIPPET = """<intent-filter>
    <action android:name="android.intent.action.VIEW" />
    <category android:name="android.intent.category.DEFAULT" />
    <category android:name="android.intent.category.BROWSABLE" />
    <data android:scheme="myapp" android:host="xmas-callback" />
</intent-filter>"""
}
