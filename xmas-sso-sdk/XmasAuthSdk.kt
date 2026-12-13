package com.xmas.sdk

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.result.contract.ActivityResultContract
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * XmasAuthSdk — Standalone SDK สำหรับแอป Android ภายนอกเพื่อยืนยันตัวตนผ่านแอป Xmas Service
 *
 * ขั้นตอนการทำงาน (Authorization Code Flow):
 * 1. เรียกใช้แอป Xmas Service ผ่าน [AuthContract] หรือ [createAuthIntent]
 * 2. เมื่อผู้ใช้ยืนยันตัวตนและกด "อนุญาต" แอป Xmas Service จะส่งกลับเฉพาะ [code] (อายุ 60 วินาที ใช้ได้ครั้งเดียว)
 * 3. แอปภายนอกเรียก [exchangeCode] เพื่อนำ [code] ไปยืนยันกับ Google Apps Script และรับ `email` + `webSessionToken`
 * 4. ใช้ `webSessionToken` เรียก [getSecret] เพื่อดึงข้อมูลที่ป้องกันไว้บนเซิร์ฟเวอร์ (ไม่ฝังข้อมูลลับไว้ในแอป/HTML)
 *
 * หมายเหตุ Android 11+ (API 30+):
 * กรุณาเพิ่ม `<queries>` ลงใน AndroidManifest.xml ของแอปผู้เรียกใช้:
 * ```xml
 * <queries>
 *   <package android:name="com.aistudio.xmasservice.kxmvsr" />
 *   <intent>
 *     <action android:name="com.xmas.service.ACTION_AUTH" />
 *   </intent>
 * </queries>
 * ```
 */
object XmasAuthSdk {

  const val XMAS_SERVICE_PACKAGE = "com.aistudio.xmasservice.kxmvsr"
  const val SCHEME = "xmassso"
  const val HOST_AUTH = "auth"
  const val ACTION_AUTH = "com.xmas.service.ACTION_AUTH"
  const val QUERY_CALLBACK = "callback"
  const val QUERY_APP_NAME = "app_name"
  const val EXTRA_CODE = "code"
  const val ALLOWED_ORIGIN = "https://xmas-service.onrender.com"

  const val DEFAULT_GAS_API_URL =
    "https://script.google.com/macros/s/AKfycbxhOiZm0K0gKCPSjWn9TNsi_omLAqFs6s93U_k58oHpNZkJcIBM214m2s58U7MRuFotTw/exec"

  sealed interface AuthResult {
    data class Success(val code: String) : AuthResult

    data class Cancelled(val reason: String = "ผู้ใช้ไม่อนุญาตหรือยกเลิกคำขอ") : AuthResult

    data class Error(val message: String) : AuthResult
  }

  sealed interface ExchangeResult {
    data class Success(
      val email: String,
      val sessionToken: String,
      val expiresInSeconds: Long,
    ) : ExchangeResult

    data class Error(val message: String) : ExchangeResult
  }

  sealed interface SecretResult {
    data class Success(
      val email: String,
      val secretData: String,
    ) : SecretResult

    data class Error(val message: String) : SecretResult
  }

  /**
   * ตรวจสอบว่าเครื่องของผู้ใช้ติดตั้งแอป Xmas Service แล้วหรือยัง
   */
  fun isXmasServiceInstalled(context: Context): Boolean {
    val intent = createAuthIntent("Check")
    val pm = context.packageManager
    val resolved =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
      } else {
        @Suppress("DEPRECATION")
        pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
      }
    return resolved != null
  }

  /**
   * สร้าง Intent แบบระบุ package ของ Xmas Service โดยตรง (ป้องกันแอปอื่นแอบดัก Intent)
   */
  fun createAuthIntent(appName: String): Intent {
    val safeAppName = appName.trim().ifBlank { "External App" }
    return Intent(ACTION_AUTH).apply {
      setPackage(XMAS_SERVICE_PACKAGE)
      putExtra(QUERY_APP_NAME, safeAppName)
    }
  }

  /**
   * ActivityResultContract สำหรับใช้งานใน Jetpack Compose (`rememberLauncherForActivityResult`)
   * หรือ `registerForActivityResult` ใน Activity:
   *
   * ```kotlin
   * val launcher = rememberLauncherForActivityResult(XmasAuthSdk.AuthContract()) { result -> ... }
   * launcher.launch("My App Name")
   * ```
   */
  class AuthContract : ActivityResultContract<String, AuthResult>() {
    override fun createIntent(context: Context, input: String): Intent {
      return createAuthIntent(input)
    }

    override fun parseResult(resultCode: Int, intent: Intent?): AuthResult {
      return parseActivityResult(resultCode, intent)
    }
  }

  fun parseActivityResult(resultCode: Int, data: Intent?): AuthResult {
    if (resultCode != Activity.RESULT_OK) {
      return AuthResult.Cancelled()
    }
    val code = data?.getStringExtra(EXTRA_CODE)?.trim()
    return if (!code.isNullOrEmpty()) {
      AuthResult.Success(code)
    } else {
      AuthResult.Error("ไม่ได้รับ code ยืนยันจาก Xmas Service")
    }
  }

  /**
   * นำ `code` แบบใช้ครั้งเดียว (อายุ 60 วินาที) ไปแลกกับ Google Apps Script
   * เพื่อตรวจสอบตัวตนและรับ `email` + `sessionToken`
   */
  suspend fun exchangeCode(
    code: String,
    apiUrl: String = DEFAULT_GAS_API_URL,
  ): ExchangeResult =
    withContext(Dispatchers.IO) {
      val cleanCode = code.trim()
      if (cleanCode.isEmpty()) {
        return@withContext ExchangeResult.Error("ไม่พบ code สำหรับตรวจสอบ")
      }

      val payload =
        JSONObject().apply {
          put("action", "exchange_code")
          put("code", cleanCode)
        }

      val raw = postJsonFollowingRedirects(apiUrl, payload)
        ?: return@withContext ExchangeResult.Error("ไม่สามารถเชื่อมต่อเซิร์ฟเวอร์ Google Apps Script ได้")

      return@withContext try {
        val json = JSONObject(raw)
        if (!json.optBoolean("ok", false)) {
          ExchangeResult.Error(json.optString("error", "Code หมดอายุหรือไม่ถูกต้อง"))
        } else {
          val email = json.optString("email", "").trim()
          val token = json.optString("webSessionToken", "").trim()
          val expiresIn = json.optLong("expiresInSeconds", 3600L)
          if (email.isEmpty() || token.isEmpty()) {
            ExchangeResult.Error("ข้อมูล Session จากเซิร์ฟเวอร์ไม่ครบถ้วน")
          } else {
            ExchangeResult.Success(
              email = email,
              sessionToken = token,
              expiresInSeconds = expiresIn,
            )
          }
        }
      } catch (_: Exception) {
        ExchangeResult.Error("รูปแบบข้อมูลตอบกลับจาก Apps Script ไม่ถูกต้อง")
      }
    }

  /**
   * ใช้ `sessionToken` จาก [exchangeCode] เพื่อขอข้อมูลลับที่เก็บบน Google Apps Script
   */
  suspend fun getSecret(
    sessionToken: String,
    apiUrl: String = DEFAULT_GAS_API_URL,
  ): SecretResult =
    withContext(Dispatchers.IO) {
      val cleanToken = sessionToken.trim()
      if (cleanToken.isEmpty()) {
        return@withContext SecretResult.Error("ไม่มี sessionToken กรุณาเข้าสู่ระบบใหม่")
      }

      val payload =
        JSONObject().apply {
          put("action", "get_secret")
          put("webSessionToken", cleanToken)
        }

      val raw = postJsonFollowingRedirects(apiUrl, payload)
        ?: return@withContext SecretResult.Error("ไม่สามารถเชื่อมต่อเซิร์ฟเวอร์ Google Apps Script ได้")

      return@withContext try {
        val json = JSONObject(raw)
        if (!json.optBoolean("ok", false)) {
          SecretResult.Error(json.optString("error", "Session หมดอายุหรือไม่ถูกต้อง"))
        } else {
          SecretResult.Success(
            email = json.optString("email", "").trim(),
            secretData = json.optString("secretData", ""),
          )
        }
      } catch (_: Exception) {
        SecretResult.Error("รูปแบบข้อมูลตอบกลับจาก Apps Script ไม่ถูกต้อง")
      }
    }

  /**
   * ยกเลิก session บนเซิร์ฟเวอร์ Google Apps Script เมื่อผู้ใช้กดออกจากระบบในแอปภายนอก
   */
  suspend fun logoutSession(
    sessionToken: String,
    apiUrl: String = DEFAULT_GAS_API_URL,
  ): Boolean =
    withContext(Dispatchers.IO) {
      val cleanToken = sessionToken.trim()
      if (cleanToken.isEmpty()) return@withContext true
      val payload =
        JSONObject().apply {
          put("action", "logout_web")
          put("webSessionToken", cleanToken)
        }
      val raw = postJsonFollowingRedirects(apiUrl, payload) ?: return@withContext false
      runCatching { JSONObject(raw).optBoolean("ok", false) }.getOrDefault(false)
    }

  // --- Deep Link Helpers (สำหรับเว็บที่ https://xmas-service.onrender.com) ---

  fun buildAuthUri(callbackUri: String, appName: String? = null): Uri {
    return Uri.Builder()
      .scheme(SCHEME)
      .authority(HOST_AUTH)
      .appendQueryParameter(QUERY_CALLBACK, callbackUri.trim())
      .apply {
        if (!appName.isNullOrBlank()) {
          appendQueryParameter(QUERY_APP_NAME, appName.trim())
        }
      }
      .build()
  }

  fun loginWithDeepLink(context: Context, callbackUri: String, appName: String? = null) {
    val intent =
      Intent(Intent.ACTION_VIEW, buildAuthUri(callbackUri, appName)).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        if (context !is Activity) {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      }
    context.startActivity(intent)
  }

  fun parseDeepLinkCallback(intent: Intent?): AuthResult {
    val uri = intent?.data ?: return AuthResult.Error("Missing callback URI")
    val error = uri.getQueryParameter("error")
    if (!error.isNullOrBlank()) {
      return AuthResult.Cancelled(error)
    }
    val code = uri.getQueryParameter(EXTRA_CODE)?.trim()
    return if (!code.isNullOrEmpty()) {
      AuthResult.Success(code)
    } else {
      AuthResult.Error("No authorization code returned in callback")
    }
  }

  private fun postJsonFollowingRedirects(urlString: String, payload: JSONObject): String? {
    return try {
      var currentUrl = urlString
      var isPost = true
      var hops = 0
      while (hops < 5) {
        val conn =
          (URL(currentUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 15_000
            readTimeout = 25_000
            if (isPost) {
              requestMethod = "POST"
              doOutput = true
              setRequestProperty("Content-Type", "text/plain; charset=utf-8")
              OutputStreamWriter(outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
              }
            } else {
              requestMethod = "GET"
            }
          }

        val status = conn.responseCode
        if (status in 300..399) {
          val location = conn.getHeaderField("Location")
          conn.disconnect()
          if (location.isNullOrBlank() || !location.startsWith("https://")) return null
          currentUrl = location
          if (status == HttpURLConnection.HTTP_MOVED_TEMP ||
            status == HttpURLConnection.HTTP_MOVED_PERM ||
            status == HttpURLConnection.HTTP_SEE_OTHER
          ) {
            isPost = false
          }
          hops++
          continue
        }

        val stream = if (status in 200..299) conn.inputStream else conn.errorStream
        val body =
          stream?.use { s -> BufferedReader(InputStreamReader(s, Charsets.UTF_8)).readText() }
        conn.disconnect()
        return if (status in 200..299) body?.trim() else null
      }
      null
    } catch (_: Exception) {
      null
    }
  }
}
