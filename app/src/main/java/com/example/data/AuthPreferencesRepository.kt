package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.security.AppPasscodeHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.xmasDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "xmas_service_prefs"
)

sealed interface SessionStatus {
  data object None : SessionStatus

  data class Active(val email: String, val appSessionToken: String) : SessionStatus

  data object Expired : SessionStatus
}

sealed interface AppPasscodeVerifyResult {
  data object Success : AppPasscodeVerifyResult

  data object NotSet : AppPasscodeVerifyResult

  data class WrongPassword(val remainingAttempts: Int) : AppPasscodeVerifyResult

  data class LockedOut(val remainingSeconds: Long) : AppPasscodeVerifyResult
}

class AuthPreferencesRepository(private val context: Context) {

  private object Keys {
    val LOGGED_IN_EMAIL = stringPreferencesKey("logged_in_email")
    val APP_SESSION_TOKEN = stringPreferencesKey("app_session_token")
    val LAST_ACTIVE_AT = longPreferencesKey("last_active_at")
    val APP_LOCK_HASH = stringPreferencesKey("app_lock_hash")
    val APP_LOCK_SALT = stringPreferencesKey("app_lock_salt")
    val APP_LOCK_FAIL_COUNT = intPreferencesKey("app_lock_fail_count")
    val APP_LOCK_UNTIL_MS = longPreferencesKey("app_lock_until_ms")
  }

  val loggedInEmailFlow: Flow<String?> =
    context.xmasDataStore.data.map { prefs -> prefs[Keys.LOGGED_IN_EMAIL] }

  suspend fun hasAppPasscode(): Boolean {
    val prefs = context.xmasDataStore.data.first()
    return !prefs[Keys.APP_LOCK_HASH].isNullOrBlank() && !prefs[Keys.APP_LOCK_SALT].isNullOrBlank()
  }

  suspend fun saveAppPasscode(plainPassword: String) {
    val salted = withContext(Dispatchers.Default) { AppPasscodeHasher.createSaltedHash(plainPassword) }
    context.xmasDataStore.edit { prefs ->
      prefs[Keys.APP_LOCK_SALT] = salted.saltHex
      prefs[Keys.APP_LOCK_HASH] = salted.hashHex
      prefs[Keys.APP_LOCK_FAIL_COUNT] = 0
      prefs[Keys.APP_LOCK_UNTIL_MS] = 0L
    }
  }

  suspend fun verifyAppPasscode(
    plainPassword: String,
    nowMs: Long = System.currentTimeMillis(),
  ): AppPasscodeVerifyResult {
    val prefs = context.xmasDataStore.data.first()
    val salt = prefs[Keys.APP_LOCK_SALT]
    val hash = prefs[Keys.APP_LOCK_HASH]
    if (salt.isNullOrBlank() || hash.isNullOrBlank()) {
      return AppPasscodeVerifyResult.NotSet
    }

    val lockedUntil = prefs[Keys.APP_LOCK_UNTIL_MS] ?: 0L
    if (lockedUntil > nowMs) {
      val remainingSec = ((lockedUntil - nowMs) / 1000L).coerceAtLeast(1L)
      return AppPasscodeVerifyResult.LockedOut(remainingSec)
    }

    val isValid =
      withContext(Dispatchers.Default) {
        AppPasscodeHasher.verifyPassword(plainPassword, salt, hash)
      }

    if (isValid) {
      context.xmasDataStore.edit { mutablePrefs ->
        mutablePrefs[Keys.APP_LOCK_FAIL_COUNT] = 0
        mutablePrefs[Keys.APP_LOCK_UNTIL_MS] = 0L
      }
      return AppPasscodeVerifyResult.Success
    }

    val currentFails = prefs[Keys.APP_LOCK_FAIL_COUNT] ?: 0
    val nextFails = currentFails + 1
    return if (nextFails >= MAX_APP_LOCK_ATTEMPTS) {
      context.xmasDataStore.edit { mutablePrefs ->
        mutablePrefs[Keys.APP_LOCK_FAIL_COUNT] = 0
        mutablePrefs[Keys.APP_LOCK_UNTIL_MS] = nowMs + APP_LOCK_COOLDOWN_MS
      }
      AppPasscodeVerifyResult.LockedOut(APP_LOCK_COOLDOWN_MS / 1000L)
    } else {
      context.xmasDataStore.edit { mutablePrefs ->
        mutablePrefs[Keys.APP_LOCK_FAIL_COUNT] = nextFails
      }
      AppPasscodeVerifyResult.WrongPassword(MAX_APP_LOCK_ATTEMPTS - nextFails)
    }
  }

  suspend fun saveSession(
    email: String,
    appSessionToken: String,
    nowMs: Long = System.currentTimeMillis(),
  ) {
    context.xmasDataStore.edit { prefs ->
      prefs[Keys.LOGGED_IN_EMAIL] = email
      prefs[Keys.APP_SESSION_TOKEN] = appSessionToken
      prefs[Keys.LAST_ACTIVE_AT] = nowMs
    }
  }

  suspend fun getAppSessionToken(): String? {
    return context.xmasDataStore.data.first()[Keys.APP_SESSION_TOKEN]
  }

  suspend fun touchActivity(nowMs: Long = System.currentTimeMillis()) {
    context.xmasDataStore.edit { prefs ->
      if (prefs[Keys.LOGGED_IN_EMAIL] != null) {
        prefs[Keys.LAST_ACTIVE_AT] = nowMs
      }
    }
  }

  suspend fun checkAndRefreshSession(nowMs: Long = System.currentTimeMillis()): SessionStatus {
    val prefs = context.xmasDataStore.data.first()
    val email = prefs[Keys.LOGGED_IN_EMAIL] ?: return SessionStatus.None
    val token = prefs[Keys.APP_SESSION_TOKEN]
    val lastActive = prefs[Keys.LAST_ACTIVE_AT] ?: 0L

    return if (token.isNullOrBlank() || isSessionExpired(lastActive, nowMs)) {
      clearSession()
      SessionStatus.Expired
    } else {
      touchActivity(nowMs)
      SessionStatus.Active(email = email, appSessionToken = token)
    }
  }

  suspend fun clearSession() {
    context.xmasDataStore.edit { prefs ->
      prefs.remove(Keys.LOGGED_IN_EMAIL)
      prefs.remove(Keys.APP_SESSION_TOKEN)
      prefs.remove(Keys.LAST_ACTIVE_AT)
    }
  }

  companion object {
    const val SESSION_TIMEOUT_MS: Long = 7L * 24L * 60L * 60L * 1000L
    const val MAX_APP_LOCK_ATTEMPTS: Int = 5
    const val APP_LOCK_COOLDOWN_MS: Long = 30_000L

    fun isSessionExpired(lastActiveAtMs: Long, nowMs: Long): Boolean {
      if (lastActiveAtMs <= 0L) return true
      return (nowMs - lastActiveAtMs) >= SESSION_TIMEOUT_MS
    }
  }
}
