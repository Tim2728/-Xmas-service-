package com.example.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppsScriptAuthRepository
import com.example.data.AuthApiResult
import com.example.data.AuthPreferencesRepository
import com.example.data.AuthSource
import com.example.data.GasHealthResult
import com.example.sdk.XmasAuthSdk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class XmasTab {
  PORTAL,
  SDK,
  API,
}

sealed interface GasHealthUiState {
  data object Idle : GasHealthUiState

  data object Checking : GasHealthUiState

  data class Online(val serviceName: String, val allowedEmail: String?) : GasHealthUiState

  data class Error(val message: String) : GasHealthUiState
}

data class CallbackPreviewOutcome(
  val appName: String,
  val approved: Boolean,
  val returnedEmail: String?,
  val resultUri: String?,
  val dispatchedExternally: Boolean,
  val note: String,
)

data class WebAuthBridgeEvent(
  val id: Long,
  val ok: Boolean,
  val email: String? = null,
  val error: String? = null,
)

data class XmasUiState(
  val selectedTab: XmasTab = XmasTab.PORTAL,
  val loggedInEmail: String? = null,
  val gasApiUrl: String = "",
  val gasUrlDraft: String = "",
  val activeAuthSource: AuthSource? = null,
  val isAuthenticating: Boolean = false,
  val pendingDeepLink: XmasAuthSdk.IncomingAuthRequest? = null,
  val callbackOutcome: CallbackPreviewOutcome? = null,
  val gasHealthState: GasHealthUiState = GasHealthUiState.Idle,
  val webAuthEvent: WebAuthBridgeEvent? = null,
  val loginHtml: String = "",
  val appsScriptCode: String = "",
  val statusBannerMessage: String? = null,
)

class XmasViewModel(application: Application) : AndroidViewModel(application) {

  private val prefsRepo = AuthPreferencesRepository(application.applicationContext)
  private val authRepo = AppsScriptAuthRepository()

  private val _uiState = MutableStateFlow(XmasUiState())
  val uiState: StateFlow<XmasUiState> = _uiState.asStateFlow()

  private var gasDraftInitialized = false

  init {
    val assets = application.assets
    val html = runCatching { assets.open("login.html").bufferedReader().use { it.readText() } }.getOrDefault("")
    val gs =
      runCatching { assets.open("apps_script_code.gs").bufferedReader().use { it.readText() } }
        .getOrDefault("")
    _uiState.update { it.copy(loginHtml = html, appsScriptCode = gs) }

    viewModelScope.launch {
      prefsRepo.preferencesFlow.collect { prefs ->
        _uiState.update { current ->
          val draft = if (!gasDraftInitialized) {
            gasDraftInitialized = true
            prefs.gasApiUrl
          } else {
            current.gasUrlDraft
          }
          current.copy(
            loggedInEmail = prefs.loggedInEmail,
            gasApiUrl = prefs.gasApiUrl,
            gasUrlDraft = draft,
          )
        }
      }
    }
  }

  fun selectTab(tab: XmasTab) {
    _uiState.update { it.copy(selectedTab = tab) }
  }

  fun handleIncomingIntent(intent: Intent?) {
    val request = XmasAuthSdk.parseIncomingIntent(intent) ?: return
    _uiState.update {
      it.copy(
        pendingDeepLink = request,
        callbackOutcome = null,
        selectedTab = XmasTab.PORTAL,
      )
    }
  }

  fun simulateDeepLink(callbackUri: String, appName: String) {
    val trimmedCallback = callbackUri.trim()
    if (!XmasAuthSdk.isSafeCallbackUri(trimmedCallback)) {
      _uiState.update {
        it.copy(
          statusBannerMessage = "Callback URI ไม่ถูกต้อง (ต้องเป็น custom scheme หรือ https://)"
        )
      }
      return
    }
    val fakeUri = XmasAuthSdk.buildDeepLinkUri(trimmedCallback, appName.ifBlank { "Partner Demo App" })
    val simulatedIntent = Intent(Intent.ACTION_VIEW, fakeUri)
    handleIncomingIntent(simulatedIntent)
  }

  fun onHtmlLoginSubmitted(email: String, password: String) {
    if (_uiState.value.isAuthenticating) return
    val gasUrl = _uiState.value.gasApiUrl
    _uiState.update { it.copy(isAuthenticating = true, statusBannerMessage = null) }

    viewModelScope.launch {
      when (val result = authRepo.authenticate(email, password, gasUrl)) {
        is AuthApiResult.Success -> {
          prefsRepo.saveLoggedInEmail(result.email)
          _uiState.update {
            it.copy(
              isAuthenticating = false,
              loggedInEmail = result.email,
              activeAuthSource = result.source,
              webAuthEvent =
                WebAuthBridgeEvent(
                  id = System.nanoTime(),
                  ok = true,
                  email = result.email,
                ),
            )
          }
        }
        is AuthApiResult.Error -> {
          _uiState.update {
            it.copy(
              isAuthenticating = false,
              webAuthEvent =
                WebAuthBridgeEvent(
                  id = System.nanoTime(),
                  ok = false,
                  error = result.message,
                ),
            )
          }
        }
      }
    }
  }

  fun signOut() {
    viewModelScope.launch {
      prefsRepo.clearSession()
      _uiState.update {
        it.copy(
          loggedInEmail = null,
          activeAuthSource = null,
          webAuthEvent = null,
        )
      }
    }
  }

  fun updateGasUrlDraft(value: String) {
    _uiState.update { it.copy(gasUrlDraft = value, gasHealthState = GasHealthUiState.Idle) }
  }

  fun saveGasUrl() {
    val draft = _uiState.value.gasUrlDraft.trim()
    if (draft.isNotEmpty() && !AppsScriptAuthRepository.isValidAppsScriptUrl(draft)) {
      _uiState.update {
        it.copy(
          gasHealthState =
            GasHealthUiState.Error(
              "URL ต้องขึ้นต้นด้วย https://script.google.com/ หรือ https://script.googleusercontent.com/"
            )
        )
      }
      return
    }
    viewModelScope.launch {
      prefsRepo.saveGasApiUrl(draft)
      _uiState.update {
        it.copy(
          gasApiUrl = draft,
          statusBannerMessage =
            if (draft.isEmpty()) "สลับกลับเป็น Local Sandbox Verifier แล้ว"
            else "บันทึก Google Apps Script URL เรียบร้อย",
        )
      }
    }
  }

  fun clearGasUrl() {
    viewModelScope.launch {
      prefsRepo.saveGasApiUrl("")
      _uiState.update {
        it.copy(
          gasApiUrl = "",
          gasUrlDraft = "",
          gasHealthState = GasHealthUiState.Idle,
          statusBannerMessage = "ล้าง URL แล้ว (ใช้ Local Sandbox Verifier)",
        )
      }
    }
  }

  fun testGasConnection() {
    val urlToTest = _uiState.value.gasUrlDraft.trim()
    _uiState.update { it.copy(gasHealthState = GasHealthUiState.Checking) }
    viewModelScope.launch {
      when (val res = authRepo.testGasHealth(urlToTest)) {
        is GasHealthResult.Online -> {
          _uiState.update {
            it.copy(
              gasHealthState = GasHealthUiState.Online(res.serviceName, res.allowedEmail)
            )
          }
        }
        is GasHealthResult.Failure -> {
          _uiState.update { it.copy(gasHealthState = GasHealthUiState.Error(res.message)) }
        }
      }
    }
  }

  fun recordDeepLinkOutcome(outcome: CallbackPreviewOutcome) {
    _uiState.update {
      it.copy(
        pendingDeepLink = null,
        callbackOutcome = outcome,
      )
    }
  }

  fun dismissCallbackOutcome() {
    _uiState.update { it.copy(callbackOutcome = null) }
  }

  fun dismissStatusBanner() {
    _uiState.update { it.copy(statusBannerMessage = null) }
  }
}
