package com.example.data

import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

enum class AuthSource {
  GOOGLE_APPS_SCRIPT,
  LOCAL_SANDBOX,
}

sealed interface AuthApiResult {
  data class Success(val email: String, val source: AuthSource) : AuthApiResult

  data class Error(val message: String) : AuthApiResult
}

sealed interface GasHealthResult {
  data class Online(val serviceName: String, val allowedEmail: String?) : GasHealthResult

  data class Failure(val message: String) : GasHealthResult
}

class AppsScriptAuthRepository {

  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .followRedirects(true)
      .followSslRedirects(true)
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .build()

  suspend fun authenticate(
    email: String,
    password: String,
    gasApiUrl: String,
  ): AuthApiResult =
    withContext(Dispatchers.IO) {
      val normalizedEmail = email.trim().lowercase()
      if (normalizedEmail.isEmpty() || password.isEmpty()) {
        return@withContext AuthApiResult.Error("กรุณากรอกอีเมลและรหัสผ่าน")
      }

      if (normalizedEmail != ALLOWED_EMAIL) {
        return@withContext AuthApiResult.Error(
          "บัญชีนี้ไม่ได้รับอนุญาต (รองรับเฉพาะ $ALLOWED_EMAIL)"
        )
      }

      val cleanUrl = gasApiUrl.trim()
      if (cleanUrl.isNotEmpty()) {
        if (!isValidAppsScriptUrl(cleanUrl)) {
          return@withContext AuthApiResult.Error(
            "URL ต้องขึ้นต้นด้วย https://script.google.com/ หรือ https://script.googleusercontent.com/"
          )
        }
        return@withContext authenticateWithAppsScript(cleanUrl, normalizedEmail, password)
      }

      // Built-in single-account SHA-256 verifier when GAS Web App URL is not yet configured
      val digest = sha256Hex(password)
      if (constantTimeEquals(digest, EXPECTED_PASSWORD_SHA256)) {
        AuthApiResult.Success(email = ALLOWED_EMAIL, source = AuthSource.LOCAL_SANDBOX)
      } else {
        AuthApiResult.Error("รหัสผ่านไม่ถูกต้อง")
      }
    }

  private fun authenticateWithAppsScript(
    url: String,
    email: String,
    password: String,
  ): AuthApiResult {
    return try {
      val jsonPayload =
        JSONObject().apply {
          put("action", "login")
          put("email", email)
          put("password", password)
        }
      val body =
        jsonPayload.toString().toRequestBody("text/plain; charset=utf-8".toMediaType())

      val request = Request.Builder().url(url).post(body).build()
      client.newCall(request).execute().use { response ->
        val raw = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
          return AuthApiResult.Error("Apps Script HTTP ${response.code}")
        }
        val json = JSONObject(raw)
        val ok = json.optBoolean("ok", false)
        if (!ok) {
          val err = json.optString("error", "การยืนยันตัวตนผ่าน Apps Script ไม่สำเร็จ")
          return AuthApiResult.Error(err)
        }
        val returnedEmail = json.optString("email", "").trim().lowercase()
        if (returnedEmail != ALLOWED_EMAIL) {
          return AuthApiResult.Error("API ส่งกลับอีเมลที่ไม่ตรงกับบัญชีที่อนุญาต")
        }
        AuthApiResult.Success(email = ALLOWED_EMAIL, source = AuthSource.GOOGLE_APPS_SCRIPT)
      }
    } catch (e: Exception) {
      AuthApiResult.Error("เชื่อมต่อ Google Apps Script ไม่สำเร็จ: ${e.localizedMessage ?: "Unknown error"}")
    }
  }

  suspend fun testGasHealth(gasApiUrl: String): GasHealthResult =
    withContext(Dispatchers.IO) {
      val cleanUrl = gasApiUrl.trim()
      if (!isValidAppsScriptUrl(cleanUrl)) {
        return@withContext GasHealthResult.Failure(
          "URL ต้องเป็น https://script.google.com/macros/s/.../exec"
        )
      }
      return@withContext try {
        val request = Request.Builder().url(cleanUrl).get().build()
        client.newCall(request).execute().use { response ->
          val raw = response.body?.string().orEmpty()
          if (!response.isSuccessful) {
            return@withContext GasHealthResult.Failure("HTTP ${response.code}")
          }
          val json = JSONObject(raw)
          if (json.optBoolean("ok", false)) {
            GasHealthResult.Online(
              serviceName = json.optString("service", "Xmas Service Auth API"),
              allowedEmail = json.optString("allowedEmail", ALLOWED_EMAIL),
            )
          } else {
            GasHealthResult.Failure(json.optString("error", "API returned ok=false"))
          }
        }
      } catch (e: Exception) {
        GasHealthResult.Failure(e.localizedMessage ?: "Connection failed")
      }
    }

  companion object {
    const val ALLOWED_EMAIL = "timmas121053@gmail.com"
    private const val EXPECTED_PASSWORD_SHA256 =
      "3b5aca91ce8fb025d5402922d7affda1cafbd32714a8846357ee6fdb84b7c228"

    fun isValidAppsScriptUrl(url: String): Boolean {
      val lower = url.trim().lowercase()
      return lower.startsWith("https://script.google.com/") ||
        lower.startsWith("https://script.googleusercontent.com/")
    }

    private fun sha256Hex(input: String): String {
      val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
      return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
      if (a.length != b.length) return false
      var diff = 0
      for (i in a.indices) {
        diff = diff or (a[i].code xor b[i].code)
      }
      return diff == 0
    }
  }
}
