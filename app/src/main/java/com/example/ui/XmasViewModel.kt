package com.example.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppPasscodeVerifyResult
import com.example.data.AppsScriptAuthRepository
import com.example.data.AuthCodeResult
import com.example.data.AuthPreferencesRepository
import com.example.data.LoginStepResult
import com.example.data.OtpVerifyResult
import com.example.data.SessionStatus
import com.example.sdk.XmasAuthSdk
import com.example.security.AppPasscodeHasher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppLockStage {
  LOADING,
  SETUP_REQUIRED,
  LOCKED,
  UNLOCKED,
}

enum class PendingPasscodeAction {
  SIGN_OUT,
  APPROVE_CONSENT,
}

data class CallbackPreviewOutcome(
  val appName: String,
  val approved: Boolean,
  val note: String,
)

data class WebAuthBridgeEvent(
  val id: Long,
  val ok: Boolean,
  val email: String? = null,
  val error: String? = null,
)

data class XmasUiState(
  val appLockStage: AppLockStage = AppLockStage.LOADING,
  val appLockError: String? = null,
  val isProcessingAppLock: Boolean = false,
  val pendingPasscodeAction: PendingPasscodeAction? = null,
  val passcodeActionError: String? = null,
  val isVerifyingPasscodeAction: Boolean = false,
  val showChangePasscodeDialog: Boolean = false,
  val changePasscodeError: String? = null,
  val isChangingPasscode: Boolean = false,
  val loggedInEmail: String? = null,
  val isAuthenticating: Boolean = false,
  val pendingOtpEmail: String? = null,
  val otpCodeDraft: String = "",
  val isVerifyingOtp: Boolean = false,
  val otpError: String? = null,
  val otpInfoMessage: String? = null,
  val pendingDeepLink: XmasAuthSdk.IncomingAuthRequest? = null,
  val isIssuingAuthCode: Boolean = false,
  val consentError: String? = null,
  val callbackOutcome: CallbackPreviewOutcome? = null,
  val webAuthEvent: WebAuthBridgeEvent? = null,
  val loginHtml: String = "",
  val statusBannerMessage: String? = null,
)

class XmasViewModel(application: Application) : AndroidViewModel(application) {

  private val prefsRepo = AuthPreferencesRepository(application.applicationContext)
  private val authRepo = AppsScriptAuthRepository()

  private val _uiState = MutableStateFlow(XmasUiState())
  val uiState: StateFlow<XmasUiState> = _uiState.asStateFlow()

  init {
    val html =
      runCatching {
          application.assets.open("login.html").bufferedReader().use { it.readText() }
        }
        .getOrDefault("")
    _uiState.update { it.copy(loginHtml = html) }

    onAppForegrounded()
  }

  /** Checks app password existence, 7-day inactivity timeout, and refreshes active session timestamp. */
  fun onAppForegrounded() {
    viewModelScope.launch {
      val hasPasscode = prefsRepo.hasAppPasscode()
      val sessionStatus = prefsRepo.checkAndRefreshSession()
      _uiState.update { state ->
        val nextLockStage =
          when {
            !hasPasscode -> AppLockStage.SETUP_REQUIRED
            state.appLockStage == AppLockStage.LOADING -> AppLockStage.LOCKED
            else -> state.appLockStage
          }

        when (sessionStatus) {
          is SessionStatus.Active ->
            state.copy(
              appLockStage = nextLockStage,
              loggedInEmail = sessionStatus.email,
            )
          SessionStatus.Expired ->
            state.copy(
              appLockStage = nextLockStage,
              loggedInEmail = null,
              pendingOtpEmail = null,
              otpCodeDraft = "",
              webAuthEvent = null,
              statusBannerMessage = "เซสชันหมดอายุ (ไม่มีการใช้งานครบ 7 วัน) กรุณาเข้าสู่ระบบใหม่",
            )
          SessionStatus.None ->
            state.copy(
              appLockStage = nextLockStage,
              loggedInEmail = null,
            )
        }
      }
    }
  }

  fun lockApp() {
    _uiState.update { state ->
      val nextStage =
        if (state.appLockStage == AppLockStage.UNLOCKED) AppLockStage.LOCKED else state.appLockStage
      state.copy(
        appLockStage = nextStage,
        appLockError = null,
        pendingPasscodeAction = null,
        passcodeActionError = null,
        showChangePasscodeDialog = false,
        changePasscodeError = null,
      )
    }
  }

  fun setupAppPasscode(password: String, confirmPassword: String) {
    if (_uiState.value.isProcessingAppLock) return
    if (password.length < AppPasscodeHasher.MIN_PASSWORD_LENGTH) {
      _uiState.update {
        it.copy(
          appLockError =
            "กรุณาตั้งรหัสผ่านอย่างน้อย ${AppPasscodeHasher.MIN_PASSWORD_LENGTH} ตัวอักษร"
        )
      }
      return
    }
    if (password != confirmPassword) {
      _uiState.update { it.copy(appLockError = "รหัสผ่านทั้งสองช่องไม่ตรงกัน") }
      return
    }

    _uiState.update { it.copy(isProcessingAppLock = true, appLockError = null) }
    viewModelScope.launch {
      prefsRepo.saveAppPasscode(password)
      _uiState.update {
        it.copy(
          isProcessingAppLock = false,
          appLockStage = AppLockStage.UNLOCKED,
          appLockError = null,
          statusBannerMessage = "บันทึกรหัสผ่านล็อกแอปเรียบร้อยแล้ว",
        )
      }
    }
  }

  fun unlockWithAppPasscode(password: String) {
    if (_uiState.value.isProcessingAppLock) return
    _uiState.update { it.copy(isProcessingAppLock = true, appLockError = null) }
    viewModelScope.launch {
      when (val res = prefsRepo.verifyAppPasscode(password)) {
        AppPasscodeVerifyResult.Success -> {
          prefsRepo.touchActivity()
          _uiState.update {
            it.copy(
              isProcessingAppLock = false,
              appLockStage = AppLockStage.UNLOCKED,
              appLockError = null,
            )
          }
        }
        AppPasscodeVerifyResult.NotSet -> {
          _uiState.update {
            it.copy(
              isProcessingAppLock = false,
              appLockStage = AppLockStage.SETUP_REQUIRED,
              appLockError = null,
            )
          }
        }
        is AppPasscodeVerifyResult.WrongPassword -> {
          _uiState.update {
            it.copy(
              isProcessingAppLock = false,
              appLockError = "รหัสผ่านแอปไม่ถูกต้อง (เหลือโอกาสอีก ${res.remainingAttempts} ครั้ง)",
            )
          }
        }
        is AppPasscodeVerifyResult.LockedOut -> {
          _uiState.update {
            it.copy(
              isProcessingAppLock = false,
              appLockError = "กรอกรหัสผิดหลายครั้ง กรุณารอ ${res.remainingSeconds} วินาทีแล้วลองใหม่",
            )
          }
        }
      }
    }
  }

  fun requestSignOutWithPasscode() {
    _uiState.update {
      it.copy(
        pendingPasscodeAction = PendingPasscodeAction.SIGN_OUT,
        passcodeActionError = null,
      )
    }
  }

  fun requestApproveConsentWithPasscode() {
    _uiState.update {
      it.copy(
        pendingPasscodeAction = PendingPasscodeAction.APPROVE_CONSENT,
        passcodeActionError = null,
        consentError = null,
      )
    }
  }

  fun dismissPasscodeActionDialog() {
    if (_uiState.value.isVerifyingPasscodeAction) return
    _uiState.update {
      it.copy(
        pendingPasscodeAction = null,
        passcodeActionError = null,
      )
    }
  }

  fun submitSensitiveActionPasscode(
    password: String,
    onApproveVerified: () -> Unit,
  ) {
    val action = _uiState.value.pendingPasscodeAction ?: return
    if (_uiState.value.isVerifyingPasscodeAction) return

    _uiState.update { it.copy(isVerifyingPasscodeAction = true, passcodeActionError = null) }
    viewModelScope.launch {
      when (val res = prefsRepo.verifyAppPasscode(password)) {
        AppPasscodeVerifyResult.Success -> {
          _uiState.update {
            it.copy(
              isVerifyingPasscodeAction = false,
              pendingPasscodeAction = null,
              passcodeActionError = null,
            )
          }
          when (action) {
            PendingPasscodeAction.SIGN_OUT -> signOut()
            PendingPasscodeAction.APPROVE_CONSENT -> onApproveVerified()
          }
        }
        AppPasscodeVerifyResult.NotSet -> {
          _uiState.update {
            it.copy(
              isVerifyingPasscodeAction = false,
              pendingPasscodeAction = null,
              appLockStage = AppLockStage.SETUP_REQUIRED,
            )
          }
        }
        is AppPasscodeVerifyResult.WrongPassword -> {
          _uiState.update {
            it.copy(
              isVerifyingPasscodeAction = false,
              passcodeActionError =
                "รหัสผ่านแอปไม่ถูกต้อง (เหลือโอกาสอีก ${res.remainingAttempts} ครั้ง)",
            )
          }
        }
        is AppPasscodeVerifyResult.LockedOut -> {
          _uiState.update {
            it.copy(
              isVerifyingPasscodeAction = false,
              passcodeActionError =
                "กรอกรหัสผิดหลายครั้ง กรุณารอ ${res.remainingSeconds} วินาทีแล้วลองใหม่",
            )
          }
        }
      }
    }
  }

  fun openChangePasscodeDialog() {
    _uiState.update {
      it.copy(
        showChangePasscodeDialog = true,
        changePasscodeError = null,
      )
    }
  }

  fun dismissChangePasscodeDialog() {
    if (_uiState.value.isChangingPasscode) return
    _uiState.update {
      it.copy(
        showChangePasscodeDialog = false,
        changePasscodeError = null,
      )
    }
  }

  fun submitChangePasscode(currentPassword: String, newPassword: String, confirmPassword: String) {
    if (_uiState.value.isChangingPasscode) return
    if (newPassword.length < AppPasscodeHasher.MIN_PASSWORD_LENGTH) {
      _uiState.update {
        it.copy(
          changePasscodeError =
            "รหัสผ่านใหม่ต้องมีอย่างน้อย ${AppPasscodeHasher.MIN_PASSWORD_LENGTH} ตัวอักษร"
        )
      }
      return
    }
    if (newPassword != confirmPassword) {
      _uiState.update { it.copy(changePasscodeError = "รหัสผ่านใหม่ทั้งสองช่องไม่ตรงกัน") }
      return
    }

    _uiState.update { it.copy(isChangingPasscode = true, changePasscodeError = null) }
    viewModelScope.launch {
      when (val res = prefsRepo.verifyAppPasscode(currentPassword)) {
        AppPasscodeVerifyResult.Success -> {
          prefsRepo.saveAppPasscode(newPassword)
          _uiState.update {
            it.copy(
              isChangingPasscode = false,
              showChangePasscodeDialog = false,
              changePasscodeError = null,
              statusBannerMessage = "เปลี่ยนรหัสผ่านล็อกแอปเรียบร้อยแล้ว",
            )
          }
        }
        AppPasscodeVerifyResult.NotSet -> {
          prefsRepo.saveAppPasscode(newPassword)
          _uiState.update {
            it.copy(
              isChangingPasscode = false,
              showChangePasscodeDialog = false,
              changePasscodeError = null,
              statusBannerMessage = "ตั้งรหัสผ่านล็อกแอปเรียบร้อยแล้ว",
            )
          }
        }
        is AppPasscodeVerifyResult.WrongPassword -> {
          _uiState.update {
            it.copy(
              isChangingPasscode = false,
              changePasscodeError =
                "รหัสผ่านเดิมไม่ถูกต้อง (เหลือโอกาสอีก ${res.remainingAttempts} ครั้ง)",
            )
          }
        }
        is AppPasscodeVerifyResult.LockedOut -> {
          _uiState.update {
            it.copy(
              isChangingPasscode = false,
              changePasscodeError =
                "กรอกรหัสผิดหลายครั้ง กรุณารอ ${res.remainingSeconds} วินาทีแล้วลองใหม่",
            )
          }
        }
      }
    }
  }

  fun handleIncomingIntent(intent: Intent?) {
    val request = XmasAuthSdk.parseIncomingIntent(intent) ?: return
    if (request.rejectedCallbackReason != null) {
      _uiState.update {
        it.copy(
          pendingDeepLink = null,
          statusBannerMessage = request.rejectedCallbackReason,
        )
      }
      return
    }

    viewModelScope.launch { prefsRepo.touchActivity() }
    _uiState.update {
      it.copy(
        pendingDeepLink = request,
        consentError = null,
        callbackOutcome = null,
      )
    }
  }

  fun onHtmlLoginSubmitted(email: String, password: String) {
    if (_uiState.value.isAuthenticating) return
    _uiState.update { it.copy(isAuthenticating = true, statusBannerMessage = null) }

    viewModelScope.launch {
      when (val result = authRepo.requestLoginOtp(email, password)) {
        is LoginStepResult.OtpRequired -> {
          _uiState.update {
            it.copy(
              isAuthenticating = false,
              pendingOtpEmail = result.email,
              otpCodeDraft = "",
              otpError = null,
              otpInfoMessage = result.message,
              webAuthEvent =
                WebAuthBridgeEvent(
                  id = System.nanoTime(),
                  ok = true,
                  email = result.email,
                ),
            )
          }
        }
        is LoginStepResult.Error -> {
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

  fun updateOtpDraft(value: String) {
    val digitsOnly = value.filter { it.isDigit() }.take(6)
    _uiState.update { it.copy(otpCodeDraft = digitsOnly, otpError = null) }
  }

  fun submitOtp() {
    val state = _uiState.value
    val email = state.pendingOtpEmail ?: return
    if (state.isVerifyingOtp) return

    _uiState.update { it.copy(isVerifyingOtp = true, otpError = null) }
    viewModelScope.launch {
      when (val result = authRepo.verifyOtp(email, state.otpCodeDraft)) {
        is OtpVerifyResult.Success -> {
          prefsRepo.saveSession(result.email, result.appSessionToken)
          _uiState.update {
            it.copy(
              isVerifyingOtp = false,
              loggedInEmail = result.email,
              pendingOtpEmail = null,
              otpCodeDraft = "",
              otpError = null,
              otpInfoMessage = null,
            )
          }
        }
        is OtpVerifyResult.Error -> {
          _uiState.update {
            it.copy(
              isVerifyingOtp = false,
              otpError = result.message,
            )
          }
        }
      }
    }
  }

  fun resendOtp() {
    val email = _uiState.value.pendingOtpEmail ?: return
    if (_uiState.value.isVerifyingOtp) return

    _uiState.update { it.copy(isVerifyingOtp = true, otpError = null) }
    viewModelScope.launch {
      authRepo
        .resendOtp(email)
        .onSuccess {
          _uiState.update {
            it.copy(
              isVerifyingOtp = false,
              otpInfoMessage = "ส่งรหัส 6 หลักใหม่ไปที่อีเมลเรียบร้อยแล้ว",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isVerifyingOtp = false,
              otpError = err.message ?: "ส่งรหัสใหม่ไม่สำเร็จ",
            )
          }
        }
    }
  }

  fun cancelOtpStep() {
    _uiState.update {
      it.copy(
        pendingOtpEmail = null,
        otpCodeDraft = "",
        otpError = null,
        otpInfoMessage = null,
        webAuthEvent = null,
      )
    }
  }

  /**
   * Requests a random 60s single-use code from Google Apps Script before returning it
   * to https://xmas-service.onrender.com (never returning raw email in the redirect URL).
   */
  fun approvePendingDeepLink(onCodeReady: (XmasAuthSdk.IncomingAuthRequest, String) -> Unit) {
    val request = _uiState.value.pendingDeepLink ?: return
    if (_uiState.value.isIssuingAuthCode) return

    _uiState.update { it.copy(isIssuingAuthCode = true, consentError = null) }
    viewModelScope.launch {
      val token = prefsRepo.getAppSessionToken().orEmpty()
      when (val res = authRepo.issueAuthCode(token, XmasAuthSdk.ALLOWED_CALLBACK_ORIGIN)) {
        is AuthCodeResult.Success -> {
          prefsRepo.touchActivity()
          _uiState.update {
            it.copy(
              isIssuingAuthCode = false,
              consentError = null,
              pendingDeepLink = null,
            )
          }
          onCodeReady(request, res.code)
        }
        is AuthCodeResult.SessionExpired -> {
          prefsRepo.clearSession()
          _uiState.update {
            it.copy(
              isIssuingAuthCode = false,
              loggedInEmail = null,
              pendingOtpEmail = null,
              webAuthEvent = null,
              consentError = null,
              statusBannerMessage = res.message,
            )
          }
        }
        is AuthCodeResult.Error -> {
          _uiState.update {
            it.copy(
              isIssuingAuthCode = false,
              consentError = res.message,
            )
          }
        }
      }
    }
  }

  fun signOut() {
    viewModelScope.launch {
      val token = prefsRepo.getAppSessionToken()
      prefsRepo.clearSession()
      authRepo.logoutApp(token)
      _uiState.update {
        it.copy(
          loggedInEmail = null,
          pendingOtpEmail = null,
          otpCodeDraft = "",
          webAuthEvent = null,
          statusBannerMessage = "ออกจากระบบเรียบร้อยแล้ว",
        )
      }
    }
  }

  fun recordDeepLinkOutcome(outcome: CallbackPreviewOutcome) {
    viewModelScope.launch { prefsRepo.touchActivity() }
    _uiState.update {
      it.copy(
        pendingDeepLink = null,
        consentError = null,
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
