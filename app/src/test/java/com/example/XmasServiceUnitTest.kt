package com.example

import com.example.data.AppsScriptAuthRepository
import com.example.data.AuthApiResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class XmasServiceUnitTest {

  private val repo = AppsScriptAuthRepository()

  @Test
  fun singleAllowedAccountSucceeds() = runTest {
    val result = repo.authenticate("timmas121053@gmail.com", "Tim110011", "")
    assertTrue(result is AuthApiResult.Success)
    assertEquals("timmas121053@gmail.com", (result as AuthApiResult.Success).email)
  }

  @Test
  fun otherEmailIsRejected() = runTest {
    val result = repo.authenticate("other@gmail.com", "Tim110011", "")
    assertTrue(result is AuthApiResult.Error)
  }

  @Test
  fun wrongPasswordIsRejected() = runTest {
    val result = repo.authenticate("timmas121053@gmail.com", "WrongPass", "")
    assertTrue(result is AuthApiResult.Error)
  }

  @Test
  fun gasUrlValidationAllowsOnlyGoogleScripts() {
    assertTrue(AppsScriptAuthRepository.isValidAppsScriptUrl("https://script.google.com/macros/s/abc/exec"))
    assertFalse(AppsScriptAuthRepository.isValidAppsScriptUrl("http://script.google.com/macros/s/abc/exec"))
    assertFalse(AppsScriptAuthRepository.isValidAppsScriptUrl("https://evil.example.com/exec"))
  }
}
