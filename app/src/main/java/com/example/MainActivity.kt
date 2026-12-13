package com.example

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sdk.XmasAuthSdk
import com.example.ui.AppLockStage
import com.example.ui.CallbackPreviewOutcome
import com.example.ui.PendingPasscodeAction
import com.example.ui.XmasViewModel
import com.example.ui.screens.AppPasscodeConfirmDialog
import com.example.ui.screens.AppPasscodeScreen
import com.example.ui.screens.ChangeAppPasscodeDialog
import com.example.ui.screens.DeepLinkConsentDialog
import com.example.ui.screens.PortalScreen
import com.example.ui.theme.XmasServiceTheme

class MainActivity : ComponentActivity() {

  private val viewModel: XmasViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    viewModel.handleIncomingIntent(intent)

    setContent {
      XmasServiceTheme {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(uiState.statusBannerMessage) {
          val msg = uiState.statusBannerMessage ?: return@LaunchedEffect
          snackbarHostState.showSnackbar(msg)
          viewModel.dismissStatusBanner()
        }

        Scaffold(
          contentWindowInsets = WindowInsets.safeDrawing,
          containerColor = MaterialTheme.colorScheme.background,
          snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { innerPadding ->
          Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
          ) {
            when (uiState.appLockStage) {
              AppLockStage.LOADING -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                  CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
              }
              AppLockStage.SETUP_REQUIRED,
              AppLockStage.LOCKED -> {
                AppPasscodeScreen(
                  isSetupMode = uiState.appLockStage == AppLockStage.SETUP_REQUIRED,
                  isLoading = uiState.isProcessingAppLock,
                  errorMessage = uiState.appLockError,
                  pendingDeepLink = uiState.pendingDeepLink,
                  onSetupSubmit = viewModel::setupAppPasscode,
                  onUnlockSubmit = viewModel::unlockWithAppPasscode,
                  modifier = Modifier.widthIn(max = 600.dp),
                )
              }
              AppLockStage.UNLOCKED -> {
                PortalScreen(
                  uiState = uiState,
                  onHtmlLoginSubmitted = viewModel::onHtmlLoginSubmitted,
                  onOtpDraftChange = viewModel::updateOtpDraft,
                  onVerifyOtp = viewModel::submitOtp,
                  onResendOtp = viewModel::resendOtp,
                  onCancelOtp = viewModel::cancelOtpStep,
                  onSignOut = viewModel::requestSignOutWithPasscode,
                  onChangeAppPasscode = viewModel::openChangePasscodeDialog,
                  onDismissCallbackOutcome = viewModel::dismissCallbackOutcome,
                  modifier = Modifier.widthIn(max = 600.dp),
                )
              }
            }
          }
        }

        val pendingRequest = uiState.pendingDeepLink
        val verifiedEmail = uiState.loggedInEmail
        if (
          uiState.appLockStage == AppLockStage.UNLOCKED &&
            pendingRequest != null &&
            verifiedEmail != null
        ) {
          DeepLinkConsentDialog(
            request = pendingRequest,
            verifiedEmail = verifiedEmail,
            isIssuingCode = uiState.isIssuingAuthCode,
            errorMessage = uiState.consentError,
            onApprove = viewModel::requestApproveConsentWithPasscode,
            onDecline = {
              val outcome = dispatchDecline(this@MainActivity, pendingRequest)
              viewModel.recordDeepLinkOutcome(outcome)
            },
          )
        }

        val pendingAction = uiState.pendingPasscodeAction
        if (uiState.appLockStage == AppLockStage.UNLOCKED && pendingAction != null) {
          val (title, subtitle, buttonText) =
            when (pendingAction) {
              PendingPasscodeAction.SIGN_OUT ->
                Triple(
                  "ยืนยันการออกจากระบบ",
                  "กรอกรหัสผ่านล็อกแอปที่คุณตั้งไว้เพื่อออกจากระบบ",
                  "ออกจากระบบ",
                )
              PendingPasscodeAction.APPROVE_CONSENT ->
                Triple(
                  "ยืนยันรหัสผ่านเพื่ออนุญาต",
                  "กรอกรหัสผ่านล็อกแอปเพื่ออนุญาตให้ ${pendingRequest?.appName ?: "เว็บไซต์"}",
                  "ยืนยันอนุญาต",
                )
            }
          AppPasscodeConfirmDialog(
            title = title,
            subtitle = subtitle,
            confirmButtonText = buttonText,
            isLoading = uiState.isVerifyingPasscodeAction,
            errorMessage = uiState.passcodeActionError,
            onConfirm = { password ->
              viewModel.submitSensitiveActionPasscode(password) {
                viewModel.approvePendingDeepLink { req, oneTimeCode ->
                  val outcome = dispatchCodeApproval(this@MainActivity, req, oneTimeCode)
                  viewModel.recordDeepLinkOutcome(outcome)
                }
              }
            },
            onDismiss = viewModel::dismissPasscodeActionDialog,
          )
        }

        if (uiState.appLockStage == AppLockStage.UNLOCKED && uiState.showChangePasscodeDialog) {
          ChangeAppPasscodeDialog(
            isLoading = uiState.isChangingPasscode,
            errorMessage = uiState.changePasscodeError,
            onSubmit = viewModel::submitChangePasscode,
            onDismiss = viewModel::dismissChangePasscodeDialog,
          )
        }
      }
    }
  }

  override fun onStart() {
    super.onStart()
    viewModel.onAppForegrounded()
  }

  override fun onStop() {
    super.onStop()
    if (!isChangingConfigurations) {
      viewModel.lockApp()
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    viewModel.handleIncomingIntent(intent)
  }

  private fun dispatchCodeApproval(
    activity: Activity,
    request: XmasAuthSdk.IncomingAuthRequest,
    oneTimeCode: String,
  ): CallbackPreviewOutcome {
    if (request.isActivityForResult) {
      val resultIntent = Intent().putExtra(XmasAuthSdk.EXTRA_CODE, oneTimeCode)
      activity.setResult(Activity.RESULT_OK, resultIntent)
      activity.finish()
      return CallbackPreviewOutcome(
        appName = request.appName,
        approved = true,
        note = "อนุญาตและส่งคืนรหัส code ชั่วคราวเรียบร้อยแล้ว",
      )
    }

    val callback = request.callbackUri
    if (callback.isNullOrBlank() || !XmasAuthSdk.isSafeCallbackUri(callback)) {
      return CallbackPreviewOutcome(
        appName = request.appName,
        approved = false,
        note = "ไม่อนุญาตปลายทาง Callback นี้ (อนุญาตเฉพาะ ${XmasAuthSdk.ALLOWED_CALLBACK_ORIGIN})",
      )
    }

    val resultUri = XmasAuthSdk.buildCodeCallbackUri(callback, oneTimeCode)
    val outIntent =
      Intent(Intent.ACTION_VIEW, resultUri).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
      }

    return try {
      activity.startActivity(outIntent)
      CallbackPreviewOutcome(
        appName = request.appName,
        approved = true,
        note = "อนุญาตและส่ง code ชั่วคราวกลับไปยัง ${XmasAuthSdk.ALLOWED_CALLBACK_HOST} แล้ว",
      )
    } catch (_: ActivityNotFoundException) {
      CallbackPreviewOutcome(
        appName = request.appName,
        approved = false,
        note = "ไม่พบเบราว์เซอร์สำหรับเปิด Callback URI",
      )
    }
  }

  private fun dispatchDecline(
    activity: Activity,
    request: XmasAuthSdk.IncomingAuthRequest,
  ): CallbackPreviewOutcome {
    if (request.isActivityForResult) {
      activity.setResult(Activity.RESULT_CANCELED)
      activity.finish()
      return CallbackPreviewOutcome(
        appName = request.appName,
        approved = false,
        note = "ไม่อนุญาตคำขอยืนยันข้อมูล",
      )
    }

    val callback = request.callbackUri
    if (!callback.isNullOrBlank() && XmasAuthSdk.isSafeCallbackUri(callback)) {
      val denyUri = XmasAuthSdk.buildErrorCallbackUri(callback, "access_denied")
      runCatching {
        activity.startActivity(
          Intent(Intent.ACTION_VIEW, denyUri).apply { addCategory(Intent.CATEGORY_BROWSABLE) }
        )
      }
    }

    return CallbackPreviewOutcome(
      appName = request.appName,
      approved = false,
      note = "ไม่อนุญาตคำขอจาก ${request.appName}",
    )
  }
}
