package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.xmasDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "xmas_service_prefs"
)

data class XmasPreferencesState(
  val loggedInEmail: String? = null,
  val gasApiUrl: String = "",
)

class AuthPreferencesRepository(private val context: Context) {

  private object Keys {
    val LOGGED_IN_EMAIL = stringPreferencesKey("logged_in_email")
    val GAS_API_URL = stringPreferencesKey("gas_api_url")
  }

  val preferencesFlow: Flow<XmasPreferencesState> =
    context.xmasDataStore.data.map { prefs ->
      XmasPreferencesState(
        loggedInEmail = prefs[Keys.LOGGED_IN_EMAIL],
        gasApiUrl = prefs[Keys.GAS_API_URL].orEmpty(),
      )
    }

  suspend fun saveLoggedInEmail(email: String) {
    context.xmasDataStore.edit { prefs ->
      prefs[Keys.LOGGED_IN_EMAIL] = email
    }
  }

  suspend fun clearSession() {
    context.xmasDataStore.edit { prefs ->
      prefs.remove(Keys.LOGGED_IN_EMAIL)
    }
  }

  suspend fun saveGasApiUrl(url: String) {
    context.xmasDataStore.edit { prefs ->
      val trimmed = url.trim()
      if (trimmed.isEmpty()) {
        prefs.remove(Keys.GAS_API_URL)
      } else {
        prefs[Keys.GAS_API_URL] = trimmed
      }
    }
  }
}
