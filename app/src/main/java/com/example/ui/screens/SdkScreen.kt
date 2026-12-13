package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.sdk.XmasAuthSdk

@Composable
fun SdkScreen(
  onSimulateDeepLink: (callbackUri: String, appName: String) -> Unit,
  onCopied: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboard = LocalClipboardManager.current
  var testAppName by remember { mutableStateOf("Partner Shop App") }
  var testCallbackUri by remember { mutableStateOf("xmasdemo://auth-callback") }

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = "External App Deep Link SDK",
        style = MaterialTheme.typography.headlineMedium,
      )
      Text(
        text = "ให้แอปภายนอกเรียก Deep Link เข้ามายืนยันตัวตนกับ Xmas Service และรับกลับเฉพาะ Email",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    // Strict email-only policy card
    Surface(
      color = MaterialTheme.colorScheme.primaryContainer,
      shape = RoundedCornerShape(18.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Default.Shield,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Column {
          Text(
            text = "Email-Only Return Policy",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
          Text(
            text = "Endpoint: xmassso://auth?callback=<URI>&app_name=<NAME>\nResponse: <callback>?email=timmas121053@gmail.com",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }
    }

    // Interactive Deep Link Simulator
    Card(
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Default.Link,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "ทดสอบ Deep Link จากแอปภายนอก",
            style = MaterialTheme.typography.titleLarge,
          )
        }

        OutlinedTextField(
          value = testAppName,
          onValueChange = { testAppName = it },
          label = { Text("ชื่อแอปภายนอก (app_name)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("sim_app_name_input"),
        )

        OutlinedTextField(
          value = testCallbackUri,
          onValueChange = { testCallbackUri = it },
          label = { Text("Callback URI (callback)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("sim_callback_input"),
        )

        val previewUri =
          remember(testCallbackUri, testAppName) {
            XmasAuthSdk.buildDeepLinkUri(testCallbackUri, testAppName).toString()
          }

        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = previewUri,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(10.dp),
          )
        }

        Button(
          onClick = { onSimulateDeepLink(testCallbackUri, testAppName) },
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_deeplink_button"),
        ) {
          Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("จำลองแอปภายนอก Deep Link เข้ามา")
        }
      }
    }

    // Kotlin SDK Code Snippet Card
    CodeSnippetCard(
      title = "1. XmasAuthSdk.kt (สำหรับแอปภายนอก)",
      code = XmasAuthSdk.EXTERNAL_APP_SDK_SNIPPET,
      onCopy = {
        clipboard.setText(AnnotatedString(XmasAuthSdk.EXTERNAL_APP_SDK_SNIPPET))
        onCopied("คัดลอกโค้ด XmasAuthSdk.kt แล้ว")
      },
      testTag = "copy_sdk_button",
    )

    // Manifest Snippet Card
    CodeSnippetCard(
      title = "2. AndroidManifest.xml (รับ Callback Email)",
      code = XmasAuthSdk.EXTERNAL_APP_MANIFEST_SNIPPET,
      onCopy = {
        clipboard.setText(AnnotatedString(XmasAuthSdk.EXTERNAL_APP_MANIFEST_SNIPPET))
        onCopied("คัดลอก Manifest snippet แล้ว")
      },
      testTag = "copy_manifest_button",
    )

    Spacer(modifier = Modifier.height(12.dp))
  }
}

@Composable
fun CodeSnippetCard(
  title: String,
  code: String,
  onCopy: () -> Unit,
  testTag: String,
) {
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Default.Code,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
          )
        }
        OutlinedButton(
          onClick = onCopy,
          modifier = Modifier.height(48.dp).testTag(testTag),
        ) {
          Icon(imageVector = Icons.Default.ContentCopy, contentDescription = "Copy code")
          Spacer(modifier = Modifier.width(6.dp))
          Text("คัดลอก")
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = code,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(12.dp),
        )
      }
    }
  }
}
