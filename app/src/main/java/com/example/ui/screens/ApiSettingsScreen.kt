package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.ui.GasHealthUiState
import com.example.ui.XmasUiState

@Composable
fun ApiSettingsScreen(
  uiState: XmasUiState,
  onGasUrlDraftChange: (String) -> Unit,
  onSaveGasUrl: () -> Unit,
  onClearGasUrl: () -> Unit,
  onTestGasConnection: () -> Unit,
  onCopied: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboard = LocalClipboardManager.current

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = "Google Apps Script API",
        style = MaterialTheme.typography.headlineMedium,
      )
      Text(
        text = "เชื่อมหน้า HTML Login เข้ากับ Google Apps Script Web App (/exec) ของคุณ",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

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
            imageVector = Icons.Default.CloudDone,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "Web App Endpoint Configuration",
            style = MaterialTheme.typography.titleLarge,
          )
        }

        OutlinedTextField(
          value = uiState.gasUrlDraft,
          onValueChange = onGasUrlDraftChange,
          label = { Text("Google Apps Script Web App URL") },
          placeholder = { Text("https://script.google.com/macros/s/.../exec") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("gas_url_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onSaveGasUrl,
            modifier = Modifier.weight(1f).height(48.dp).testTag("save_gas_url_button"),
          ) {
            Icon(imageVector = Icons.Default.Save, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("บันทึก URL")
          }

          OutlinedButton(
            onClick = onTestGasConnection,
            enabled = uiState.gasUrlDraft.isNotBlank() && uiState.gasHealthState !is GasHealthUiState.Checking,
            modifier = Modifier.height(48.dp).testTag("test_gas_button"),
          ) {
            if (uiState.gasHealthState is GasHealthUiState.Checking) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
              Icon(imageVector = Icons.Default.Sync, contentDescription = null)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text("ทดสอบ")
          }

          if (uiState.gasApiUrl.isNotBlank() || uiState.gasUrlDraft.isNotBlank()) {
            OutlinedButton(
              onClick = onClearGasUrl,
              modifier = Modifier.height(48.dp).testTag("clear_gas_url_button"),
            ) {
              Icon(imageVector = Icons.Default.DeleteOutline, contentDescription = "Reset URL")
            }
          }
        }

        when (val health = uiState.gasHealthState) {
          GasHealthUiState.Idle -> Unit
          GasHealthUiState.Checking -> {
            Text(
              text = "กำลังตรวจสอบการเชื่อมต่อ Google Apps Script...",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          is GasHealthUiState.Online -> {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.CheckCircle,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                  text = "เชื่อมต่อสำเร็จ: ${health.serviceName} (${health.allowedEmail ?: ""})",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }
          is GasHealthUiState.Error -> {
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.ErrorOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                  text = health.message,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
            }
          }
        }
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.tertiaryContainer,
      shape = RoundedCornerShape(18.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = "วิธี Deploy Google Apps Script (3 ขั้นตอน)",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
        Text(
          text =
            "1. เปิด script.google.com แล้วสร้างโปรเจกต์ใหม่\n" +
              "2. วางโค้ด Code.gs ด้านล่างแทนโค้ดเดิม\n" +
              "3. กด Deploy > New deployment > Web app (Execute as: Me, Who has access: Anyone) แล้วนำลิงก์ /exec มาวางด้านบน",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
      }
    }

    CodeSnippetCard(
      title = "Code.gs (Google Apps Script Backend)",
      code = uiState.appsScriptCode,
      onCopy = {
        clipboard.setText(AnnotatedString(uiState.appsScriptCode))
        onCopied("คัดลอกโค้ด Code.gs แล้ว")
      },
      testTag = "copy_gas_code_button",
    )

    Spacer(modifier = Modifier.height(12.dp))
  }
}
