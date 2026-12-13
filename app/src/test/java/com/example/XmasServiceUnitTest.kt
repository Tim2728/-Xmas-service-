package com.example

import com.example.data.AppsScriptAuthRepository
import com.example.data.AuthPreferencesRepository
import com.example.data.LoginStepResult
import com.example.data.OtpVerifyResult
import com.example.sdk.XmasAuthSdk
import com.example.security.AppPasscodeHasher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class XmasServiceUnitTest {

  private val repo = AppsScriptAuthRepository()

  @Test
  fun callbackAllowlistAllowsOnlyXmasServiceOnRender() {
    assertTrue(XmasAuthSdk.isSafeCallbackUri("https://xmas-service.onrender.com/auth/callback"))
    assertTrue(XmasAuthSdk.isSafeCallbackUri("https://xmas-service.onrender.com/?state=123"))

    assertFalse(XmasAuthSdk.isSafeCallbackUri("http://xmas-service.onrender.com/callback"))
    assertFalse(XmasAuthSdk.isSafeCallbackUri("https://evil.com/callback"))
    assertFalse(XmasAuthSdk.isSafeCallbackUri("https://xmas-service.onrender.com@evil.com/cb"))
    assertFalse(XmasAuthSdk.isSafeCallbackUri("myapp://callback"))
    assertFalse(XmasAuthSdk.isSafeCallbackUri("javascript:alert(1)"))
  }

  @Test
  fun sevenDayInactivitySessionExpiresProperly() {
    val sevenDaysMs = AuthPreferencesRepository.SESSION_TIMEOUT_MS
    val start = 1_700_000_000_000L

    assertFalse(AuthPreferencesRepository.isSessionExpired(start, start + sevenDaysMs - 1_000L))
    assertTrue(AuthPreferencesRepository.isSessionExpired(start, start + sevenDaysMs))
    assertTrue(AuthPreferencesRepository.isSessionExpired(start, start + sevenDaysMs + 60_000L))
    assertTrue(AuthPreferencesRepository.isSessionExpired(0L, start))
  }

  @Test
  fun nonAllowedEmailIsRejectedBeforeOtp() = runTest {
    val result = repo.requestLoginOtp("other@gmail.com", "Tim110011")
    assertTrue(result is LoginStepResult.Error)
  }

  @Test
  fun invalidSixDigitOtpFormatIsRejected() = runTest {
    val result = repo.verifyOtp("timmas121053@gmail.com", "12ab")
    assertTrue(result is OtpVerifyResult.Error)
  }

  @Test
  fun appPasscodeUsesUniqueRandomSaltAndVerifiesCorrectly() {
    val secret = "MyXmasPass#2026"
    val first = AppPasscodeHasher.createSaltedHash(secret)
    val second = AppPasscodeHasher.createSaltedHash(secret)

    assertEquals(32, first.saltHex.length)
    assertEquals(64, first.hashHex.length)
    assertNotEquals(first.saltHex, second.saltHex)
    assertNotEquals(first.hashHex, second.hashHex)
    assertFalse(first.hashHex.contains(secret))

    assertTrue(AppPasscodeHasher.verifyPassword(secret, first.saltHex, first.hashHex))
    assertTrue(AppPasscodeHasher.verifyPassword(secret, second.saltHex, second.hashHex))
    assertFalse(AppPasscodeHasher.verifyPassword("WrongPass123", first.saltHex, first.hashHex))
    assertFalse(AppPasscodeHasher.verifyPassword("", first.saltHex, first.hashHex))
    assertFalse(AppPasscodeHasher.verifyPassword(secret, second.saltHex, first.hashHex))
  }
}
