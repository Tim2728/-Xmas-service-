package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.WebAuthBridgeEvent
import org.json.JSONObject

private const val INTERNAL_ORIGIN = "https://auth.xmas-service.internal/"

private class XmasJsBridge(
  private val onLoginSubmitted: (email: String, password: String) -> Unit
) {
  @JavascriptInterface
  fun login(email: String?, password: String?) {
    onLoginSubmitted(email.orEmpty(), password.orEmpty())
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlLoginWebView(
  htmlContent: String,
  gasApiUrl: String,
  authEvent: WebAuthBridgeEvent?,
  onLoginSubmitted: (email: String, password: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val latestOnLogin by rememberUpdatedState(onLoginSubmitted)
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var isPageReady by remember { mutableStateOf(false) }

  LaunchedEffect(isPageReady, gasApiUrl) {
    val wv = webViewRef ?: return@LaunchedEffect
    if (!isPageReady) return@LaunchedEffect
    val isLive = gasApiUrl.isNotBlank()
    val modeLabel = if (isLive) "Google Apps Script API" else "Local Sandbox Verifier"
    val js =
      "window.setXmasApiConfig(${JSONObject.quote(modeLabel)}, $isLive, ${JSONObject.quote(gasApiUrl)});"
    wv.evaluateJavascript(js, null)
  }

  LaunchedEffect(authEvent?.id, isPageReady) {
    val wv = webViewRef ?: return@LaunchedEffect
    val ev = authEvent ?: return@LaunchedEffect
    if (!isPageReady) return@LaunchedEffect
    val json =
      JSONObject().apply {
        put("ok", ev.ok)
        if (ev.email != null) put("email", ev.email)
        if (ev.error != null) put("error", ev.error)
      }
    wv.evaluateJavascript("window.onXmasAuthResult($json);", null)
  }

  DisposableEffect(Unit) {
    onDispose {
      webViewRef?.apply {
        removeJavascriptInterface("XmasAuthBridge")
        stopLoading()
        destroy()
      }
      webViewRef = null
    }
  }

  AndroidView(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 420.dp)
        .testTag("html_login_webview"),
    factory = { context ->
      WebView(context).apply {
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
        settings.apply {
          javaScriptEnabled = true
          domStorageEnabled = false
          allowFileAccess = false
          allowContentAccess = false
          mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
          builtInZoomControls = false
          displayZoomControls = false
        }
        webViewClient =
          object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
              view: WebView?,
              request: WebResourceRequest?,
            ): Boolean {
              val url = request?.url?.toString().orEmpty()
              return !url.startsWith(INTERNAL_ORIGIN)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
              isPageReady = true
            }
          }
        addJavascriptInterface(
          XmasJsBridge { email, password ->
            post { latestOnLogin(email, password) }
          },
          "XmasAuthBridge",
        )
        loadDataWithBaseURL(INTERNAL_ORIGIN, htmlContent, "text/html", "UTF-8", null)
        webViewRef = this
      }
    },
  )
}
