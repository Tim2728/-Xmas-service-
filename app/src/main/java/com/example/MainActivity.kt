package com.example

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sdk.XmasAuthSdk
import com.example.ui.CallbackPreviewOutcome
import com.example.ui.XmasTab
import com.example.ui.XmasViewModel
import com.example.ui.screens.ApiSettingsScreen
import com.example.ui.screens.DeepLinkConsentDialog
import com.example.ui.screens.PortalScreen
import com.example.ui.screens.SdkScreen
import com.example.ui.theme.XmasServiceTheme
import kotlinx.coroutines.launch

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
        val scope = rememberCoroutineScope()

        LaunchedEffect(uiState.statusBannerMessage) {
          val msg = uiState.statusBannerMessage ?: return@LaunchedEffect
          snackbarHostState.showSnackbar(msg)
          viewModel.dismissStatusBanner()
        }

        BackHandler(enabled = uiState.selectedTab != XmasTab.PORTAL) {
          viewModel.selectTab(XmasTab.PORTAL)
        }

        XmasServiceAppShell(
          selectedTab = uiState.selectedTab,
          onSelectTab = viewModel::selectTab,
          snackbarHostState = snackbarHostState,
        ) { innerModifier ->
          when (uiState.selectedTab) {
            XmasTab.PORTAL ->
              PortalScreen(
                uiState = uiState,
                onHtmlLoginSubmitted = viewModel::onHtmlLoginSubmitted,
                onSignOut = viewModel::signOut,
                onQuickTestDeepLink = {
                  viewModel.simulateDeepLink("xmasdemo://auth-callback", "Partner Demo App")
                },
                onOpenApiTab = { viewModel.selectTab(XmasTab.API) },
                onDismissCallbackOutcome = viewModel::dismissCallbackOutcome,
                modifier = innerModifier,
              )
            XmasTab.SDK ->
              SdkScreen(
                onSimulateDeepLink = viewModel::simulateDeepLink,
                onCopied = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                modifier = innerModifier,
              )
            XmasTab.API ->
              ApiSettingsScreen(
                uiState = uiState,
                onGasUrlDraftChange = viewModel::updateGasUrlDraft,
                onSaveGasUrl = viewModel::saveGasUrl,
                onClearGasUrl = viewModel::clearGasUrl,
                onTestGasConnection = viewModel::testGasConnection,
                onCopied = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                modifier = innerModifier,
              )
          }
        }

        val pendingRequest = uiState.pendingDeepLink
        val verifiedEmail = uiState.loggedInEmail
        if (pendingRequest != null && verifiedEmail != null) {
          DeepLinkConsentDialog(
            request = pendingRequest,
            verifiedEmail = verifiedEmail,
            onApprove = {
              val outcome = dispatchApproval(this@MainActivity, pendingRequest, verifiedEmail)
              viewModel.recordDeepLinkOutcome(outcome)
            },
            onDecline = {
              val outcome = dispatchDecline(this@MainActivity, pendingRequest)
              viewModel.recordDeepLinkOutcome(outcome)
            },
          )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    viewModel.handleIncomingIntent(intent)
  }

  private fun dispatchApproval(
    activity: Activity,
    request: XmasAuthSdk.IncomingAuthRequest,
    verifiedEmail: String,
  ): CallbackPreviewOutcome {
    if (request.isActivityForResult) {
      val resultIntent = Intent().putExtra(XmasAuthSdk.EXTRA_EMAIL, verifiedEmail)
      activity.setResult(Activity.RESULT_OK, resultIntent)
      activity.finish()
      return CallbackPreviewOutcome(
        appName = request.appName,
        approved = true,
        returnedEmail = verifiedEmail,
        resultUri = null,
        dispatchedExternally = true,
        note = "ส่งคืน EXTRA_EMAIL ผ่าน Activity Result แล้ว",
      )
    }

    val callback = request.callbackUri
    if (callback.isNullOrBlank()) {
      return CallbackPreviewOutcome(
        appName = request.appName,
        approved = true,
        returnedEmail = verifiedEmail,
        resultUri = null,
        dispatchedExternally = false,
        note = "ไม่พบ callback URI ในคำขอ จึงแสดงผล Email ที่ยืนยันแล้วบนหน้าจอแทน",
      )
    }

    val resultUri = XmasAuthSdk.buildEmailOnlyCallbackUri(callback, verifiedEmail)
    val outIntent =
      Intent(Intent.ACTION_VIEW, resultUri).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
      }

    return try {
      activity.startActivity(outIntent)
      CallbackPreviewOutcome(
        appName = request.appName,
        approved = true,
        returnedEmail = verifiedEmail,
        resultUri = resultUri.toString(),
        dispatchedExternally = true,
        note = "เปิด Callback URI ของแอปภายนอกพร้อมส่งเฉพาะ Email เรียบร้อยแล้ว",
      )
    } catch (_: ActivityNotFoundException) {
      CallbackPreviewOutcome(
        appName = request.appName,
        approved = true,
        returnedEmail = verifiedEmail,
        resultUri = resultUri.toString(),
        dispatchedExternally = false,
        note = "โหมดจำลอง/ไม่พบแอปปลายทางที่รับ scheme นี้ — Payload ที่ส่งออกมีเฉพาะ email เท่านั้น",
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
    }
    return CallbackPreviewOutcome(
      appName = request.appName,
      approved = false,
      returnedEmail = null,
      resultUri = null,
      dispatchedExternally = false,
      note = "ผู้ใช้ปฏิเสธการส่ง Email ไปยังแอปภายนอก",
    )
  }
}

@Composable
private fun XmasServiceAppShell(
  selectedTab: XmasTab,
  onSelectTab: (XmasTab) -> Unit,
  snackbarHostState: SnackbarHostState,
  content: @Composable (Modifier) -> Unit,
) {
  val items =
    listOf(
      Triple(XmasTab.PORTAL, stringResource(R.string.nav_portal), Icons.Filled.Home to Icons.Outlined.Home),
      Triple(XmasTab.SDK, stringResource(R.string.nav_sdk), Icons.Filled.Code to Icons.Outlined.Code),
      Triple(XmasTab.API, stringResource(R.string.nav_api), Icons.Filled.Cloud to Icons.Outlined.Cloud),
    )

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useRail) {
          NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            items.forEach { (tab, label, icons) ->
              val selected = selectedTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) icons.first else icons.second,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      if (useRail) {
        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
            items.forEach { (tab, label, icons) ->
              val selected = selectedTab == tab
              NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) icons.first else icons.second,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
              )
            }
          }
          Box(
            modifier = Modifier.weight(1f).fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
          ) {
            content(Modifier.widthIn(max = 680.dp))
          }
        }
      } else {
        Box(
          modifier = Modifier.fillMaxSize().padding(innerPadding),
          contentAlignment = Alignment.TopCenter,
        ) {
          content(Modifier.fillMaxSize())
        }
      }
    }
  }
}
