package com.example.data

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

sealed interface LoginStepResult {
  data class OtpRequired(val email: String, val message: String) : LoginStepResult

  data class Error(val message: String) : LoginStepResult
}

sealed interface OtpVerifyResult {
  data class Success(val email: String, val appSessionToken: String) : OtpVerifyResult

  data class Error(val message: String) : OtpVerifyResult
}

sealed interface AuthCodeResult {
  data class Success(val code: String) : AuthCodeResult

  data class SessionExpired(val message: String) : AuthCodeResult

  data class Error(val message: String) : AuthCodeResult
}

class AppsScriptAuthRepository {

  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .followRedirects(true)
      .followSslRedirects(true)
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(25, TimeUnit.SECONDS)
      .build()

  suspend fun requestLoginOtp(email: String, password: String): LoginStepResult =
    withContext(Dispatchers.IO) {
      val normalizedEmail = email.trim().lowercase()
      if (normalizedEmail.isEmpty() || password.isEmpty()) {
        return@withContext LoginStepResult.Error("กรุณากรอกอีเมลและรหัสผ่าน")
      }

      if (normalizedEmail != ALLOWED_EMAIL) {
        return@withContext LoginStepResult.Error("อีเมลหรือรหัสผ่านไม่ถูกต้อง")
      }

      val payload =
        JSONObject().apply {
          put("action", "login")
          put("email", normalizedEmail)
          put("password", password)
        }

      val response = postToAppsScript(payload)
      if (response == null) {
        return@withContext LoginStepResult.Error("ไม่สามารถเชื่อมต่อ Apps Script API ได้")
      }

      val (httpOk, raw) = response
      if (!httpOk) {
        return@withContext LoginStepResult.Error(raw)
      }

      return@withContext parseLoginJson(raw)
    }

  suspend fun verifyOtp(email: String, otp: String): OtpVerifyResult =
    withContext(Dispatchers.IO) {
      val cleanOtp = otp.trim()
      if (!cleanOtp.matches(Regex("^\\d{6}$"))) {
        return@withContext OtpVerifyResult.Error("กรุณากรอกรหัสยืนยัน 6 หลัก")
      }

      val payload =
        JSONObject().apply {
          put("action", "verify_otp")
          put("email", email.trim().lowercase())
          put("otp", cleanOtp)
        }

      val response = postToAppsScript(payload)
      if (response == null) {
        return@withContext OtpVerifyResult.Error("ไม่สามารถเชื่อมต่อ Apps Script API ได้")
      }

      val (httpOk, raw) = response
      if (!httpOk) {
        return@withContext OtpVerifyResult.Error(raw)
      }

      return@withContext parseVerifyOtpJson(raw)
    }

  suspend fun resendOtp(email: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      val payload =
        JSONObject().apply {
          put("action", "resend_otp")
          put("email", email.trim().lowercase())
        }

      val response = postToAppsScript(payload)
        ?: return@withContext Result.failure(IllegalStateException("ไม่สามารถส่งรหัสใหม่ได้"))
      val (httpOk, raw) = response
      if (!httpOk) return@withContext Result.failure(IllegalStateException(raw))

      return@withContext try {
        val json = JSONObject(raw)
        if (isJsonSuccess(json)) {
          Result.success(Unit)
        } else {
          Result.failure(
            IllegalStateException(
              json.optString("error", json.optString("message", "ส่งรหัสใหม่ไม่สำเร็จ"))
            )
          )
        }
      } catch (_: Exception) {
        Result.failure(IllegalStateException("รูปแบบข้อมูลตอบกลับไม่ถูกต้อง"))
      }
    }

  /** Requests a single-use, 60-second authorization code from Google Apps Script. */
  suspend fun issueAuthCode(appSessionToken: String, callbackOrigin: String): AuthCodeResult =
    withContext(Dispatchers.IO) {
      if (appSessionToken.isBlank()) {
        return@withContext AuthCodeResult.SessionExpired("กรุณาเข้าสู่ระบบใหม่อีกครั้ง")
      }

      val payload =
        JSONObject().apply {
          put("action", "issue_auth_code")
          put("appSessionToken", appSessionToken)
          put("callbackOrigin", callbackOrigin)
        }

      val response = postToAppsScript(payload)
        ?: return@withContext AuthCodeResult.Error("ไม่สามารถเชื่อมต่อ Apps Script API ได้")
      val (httpOk, raw) = response
      if (!httpOk) {
        return@withContext AuthCodeResult.Error(raw)
      }

      return@withContext try {
        val json = JSONObject(raw)
        if (!isJsonSuccess(json)) {
          val err = json.optString("error", "ไม่สามารถออกรหัส code ได้")
          if (json.optBoolean("sessionExpired", false)) {
            AuthCodeResult.SessionExpired(err)
          } else {
            AuthCodeResult.Error(err)
          }
        } else {
          val code = json.optString("code", "").trim()
          if (code.isEmpty()) {
            AuthCodeResult.Error("ไม่ได้รับ code จากเซิร์ฟเวอร์")
          } else {
            AuthCodeResult.Success(code)
          }
        }
      } catch (_: Exception) {
        AuthCodeResult.Error("ข้อมูลตอบกลับจาก Apps Script ไม่ถูกต้อง")
      }
    }

  suspend fun logoutApp(appSessionToken: String?) {
    if (appSessionToken.isNullOrBlank()) return
    withContext(Dispatchers.IO) {
      val payload =
        JSONObject().apply {
          put("action", "logout_app")
          put("appSessionToken", appSessionToken)
        }
      postToAppsScript(payload)
    }
  }

  private fun postToAppsScript(payload: JSONObject): Pair<Boolean, String>? {
    return try {
      val body = payload.toString().toRequestBody("text/plain; charset=utf-8".toMediaType())
      val request = Request.Builder().url(GAS_API_URL).post(body).build()
      client.newCall(request).execute().use { response ->
        val raw = response.body?.string()?.trim().orEmpty()
        if (!response.isSuccessful) {
          false to "เชื่อมต่อ API ไม่สำเร็จ (HTTP ${response.code})"
        } else {
          true to raw
        }
      }
    } catch (_: Exception) {
      null
    }
  }

  private fun parseLoginJson(raw: String): LoginStepResult {
    return try {
      if (!raw.startsWith("{")) {
        return LoginStepResult.Error("Apps Script ยังไม่รองรับ OTP (กรุณาอัปเดต Code.gs)")
      }
      val json = JSONObject(raw)
      if (!isJsonSuccess(json)) {
        val err = json.optString("error", json.optString("message", "อีเมลหรือรหัสผ่านไม่ถูกต้อง"))
        return LoginStepResult.Error(err)
      }
      val msg = json.optString("message", "ส่งรหัสยืนยัน 6 หลักไปทางอีเมลแล้ว")
      LoginStepResult.OtpRequired(email = ALLOWED_EMAIL, message = msg)
    } catch (_: Exception) {
      LoginStepResult.Error("ข้อมูลจาก Apps Script ไม่ถูกต้อง")
    }
  }

  private fun parseVerifyOtpJson(raw: String): OtpVerifyResult {
    return try {
      if (!raw.startsWith("{")) {
        return OtpVerifyResult.Error("Apps Script ยังไม่รองรับการตรวจรหัส OTP")
      }
      val json = JSONObject(raw)
      if (!isJsonSuccess(json)) {
        val err = json.optString("error", json.optString("message", "รหัส 6 หลักไม่ถูกต้อง"))
        return OtpVerifyResult.Error(err)
      }
      val returnedEmail = json.optString("email", ALLOWED_EMAIL).trim().lowercase()
      val sessionToken = json.optString("appSessionToken", "").trim()
      if (returnedEmail != ALLOWED_EMAIL || sessionToken.isEmpty()) {
        return OtpVerifyResult.Error("ไม่ได้รับ session token จาก Apps Script (กรุณาอัปเดต Code.gs)")
      }
      OtpVerifyResult.Success(email = ALLOWED_EMAIL, appSessionToken = sessionToken)
    } catch (_: Exception) {
      OtpVerifyResult.Error("ข้อมูลตอบกลับจาก Apps Script ไม่ถูกต้อง")
    }
  }

  private fun isJsonSuccess(json: JSONObject): Boolean {
    return json.optBoolean("ok", false) ||
      json.optBoolean("success", false) ||
      json.optString("status", "").equals("success", ignoreCase = true) ||
      json.optString("status", "").equals("ok", ignoreCase = true)
  }

  companion object {
    const val ALLOWED_EMAIL = "timmas121053@gmail.com"
    const val GAS_API_URL =
      "https://script.google.com/macros/s/AKfycbxhOiZm0K0gKCPSjWn9TNsi_omLAqFs6s93U_k58oHpNZkJcIBM214m2s58U7MRuFotTw/exec"
  }
}
