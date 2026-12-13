package com.example.sdk

import android.app.Activity
import android.content.Intent
import android.net.Uri

/**
 * XmasAuthSdk — Deep Link SDK protocol handler for Xmas Service.
 *
 * Security Guarantees:
 * - Only allows callback redirects to https://xmas-service.onrender.com
 * - Returns ONLY a single-use, 60-second authorization code (?code=...), never email or secrets.
 */
object XmasAuthSdk {
  const val SCHEME = "xmassso"
  const val HOST_AUTH = "auth"
  const val ACTION_AUTH = "com.xmas.service.ACTION_AUTH"
  const val QUERY_CALLBACK = "callback"
  const val QUERY_APP_NAME = "app_name"
  const val EXTRA_CODE = "code"

  const val ALLOWED_CALLBACK_SCHEME = "https"
  const val ALLOWED_CALLBACK_HOST = "xmas-service.onrender.com"
  const val ALLOWED_CALLBACK_ORIGIN = "https://xmas-service.onrender.com"

  sealed interface XmasAuthResult {
    data class Success(val code: String) : XmasAuthResult

    data class Cancelled(val reason: String = "User declined authorization") : XmasAuthResult

    data class Error(val message: String) : XmasAuthResult
  }

  data class IncomingAuthRequest(
    val appName: String,
    val callbackUri: String?,
    val isActivityForResult: Boolean,
    val rawUri: String?,
    val rejectedCallbackReason: String? = null,
  )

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
      val isAllowed = callbackRaw != null && isSafeCallbackUri(callbackRaw)
      val appName =
        data.getQueryParameter(QUERY_APP_NAME)?.takeIf { it.isNotBlank() }
          ?: ALLOWED_CALLBACK_HOST

      val rejectedReason =
        if (callbackRaw.isNullOrBlank()) {
          "ไม่พบ callback URL ในคำขอ"
        } else if (!isAllowed) {
          "ไม่อนุญาตปลายทางนี้ (อนุญาตเฉพาะ $ALLOWED_CALLBACK_ORIGIN เท่านั้น)"
        } else {
          null
        }

      return IncomingAuthRequest(
        appName = appName,
        callbackUri = if (isAllowed) callbackRaw else null,
        isActivityForResult = false,
        rawUri = data.toString(),
        rejectedCallbackReason = rejectedReason,
      )
    }

    return null
  }

  /**
   * Strictly validates callback URIs to allow ONLY https://xmas-service.onrender.com
   * Blocks all other hosts, custom schemes, cleartext http, non-standard ports, and @ spoofing.
   */
  fun isSafeCallbackUri(callbackUri: String): Boolean {
    val parsed = runCatching { java.net.URI(callbackUri.trim()) }.getOrNull() ?: return false
    val scheme = parsed.scheme?.lowercase() ?: return false
    val host = parsed.host?.lowercase() ?: return false
    if (!parsed.userInfo.isNullOrEmpty()) return false
    if (parsed.port != -1 && parsed.port != 443) return false
    return scheme == ALLOWED_CALLBACK_SCHEME && host == ALLOWED_CALLBACK_HOST
  }

  /**
   * Builds the response URI containing ONLY the short-lived single-use authorization code.
   * Email, passwords, and secrets are NEVER placed in the redirect URL.
   */
  fun buildCodeCallbackUri(callbackUri: String, code: String): Uri {
    require(isSafeCallbackUri(callbackUri)) { "Blocked untrusted callback URI" }
    return Uri.parse(callbackUri)
      .buildUpon()
      .appendQueryParameter(EXTRA_CODE, code)
      .build()
  }

  fun buildErrorCallbackUri(callbackUri: String, errorCode: String = "access_denied"): Uri {
    require(isSafeCallbackUri(callbackUri)) { "Blocked untrusted callback URI" }
    return Uri.parse(callbackUri)
      .buildUpon()
      .appendQueryParameter("error", errorCode)
      .build()
  }
}
