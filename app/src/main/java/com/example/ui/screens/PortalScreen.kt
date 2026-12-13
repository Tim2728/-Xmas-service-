package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AuthSource
import com.example.ui.CallbackPreviewOutcome
import com.example.ui.XmasUiState
import com.example.ui.components.HtmlLoginWebView

@Composable
fun PortalScreen(
  uiState: XmasUiState,
  onHtmlLoginSubmitted: (String, String) -> Unit,
  onSignOut: () -> Unit,
  onQuickTestDeepLink: () -> Unit,
  onOpenApiTab: () -> Unit,
  onDismissCallbackOutcome: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    HeroIdentityBanner(
      isLiveGas = uiState.gasApiUrl.isNotBlank(),
      loggedInEmail = uiState.loggedInEmail,
    )

    AnimatedVisibility(visible = uiState.pendingDeepLink != null && uiState.loggedInEmail == null) {
      uiState.pendingDeepLink?.let { req ->
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Link,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "คำขอยืนยันตัวตนจาก ${req.appName}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              Text(
                text = "กรุณาเข้าสู่ระบบด้านล่างเพื่อยืนยันและส่งกลับเฉพาะ Email",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
          }
        }
      }
    }

    AnimatedVisibility(visible = uiState.callbackOutcome != null) {
      uiState.callbackOutcome?.let { outcome ->
        CallbackOutcomeCard(outcome = outcome, onDismiss = onDismissCallbackOutcome)
      }
    }

    if (uiState.loggedInEmail == null) {
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(4.dp)) {
          HtmlLoginWebView(
            htmlContent = uiState.loginHtml,
            gasApiUrl = uiState.gasApiUrl,
            authEvent = uiState.webAuthEvent,
            onLoginSubmitted = onHtmlLoginSubmitted,
          )
        }
      }

      SingleAccountPolicyCard(
        isLiveGas = uiState.gasApiUrl.isNotBlank(),
        onOpenApiTab = onOpenApiTab,
      )
    } else {
      VerifiedVaultCard(
        email = uiState.loggedInEmail,
        authSource = uiState.activeAuthSource,
        isLiveGasConfigured = uiState.gasApiUrl.isNotBlank(),
        onQuickTestDeepLink = onQuickTestDeepLink,
        onSignOut = onSignOut,
      )
    }

    Spacer(modifier = Modifier.height(12.dp))
  }
}

@Composable
private fun HeroIdentityBanner(isLiveGas: Boolean, loggedInEmail: String?) {
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(164.dp)
        .clip(RoundedCornerShape(24.dp))
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_xmas_banner),
      contentDescription = stringResource(id = R.string.cd_banner),
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(Color(0x66061A14), Color(0xE0061A14))
            )
          )
    )
    Column(
      modifier = Modifier.fillMaxSize().padding(18.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = Color(0xCC123E31),
          shape = RoundedCornerShape(999.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              modifier =
                Modifier.size(8.dp)
                  .clip(CircleShape)
                  .background(if (isLiveGas) Color(0xFF4ADE80) else Color(0xFFF0C95A))
            )
            Text(
              text = if (isLiveGas) "Google Apps Script API" else "Local Sandbox Mode",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
            )
          }
        }

        if (loggedInEmail != null) {
          Surface(
            color = Color(0xCC166534),
            shape = RoundedCornerShape(999.dp),
          ) {
            Text(
              text = "VERIFIED",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFFDCFCE7),
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
      }

      Column {
        Text(
          text = "Xmas Service",
          style = MaterialTheme.typography.displaySmall,
          color = Color.White,
        )
        Text(
          text = "Single-Account HTML Auth & Email-Only Deep Link SSO",
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFFD6E6DF),
        )
      }
    }
  }
}

@Composable
private fun VerifiedVaultCard(
  email: String,
  authSource: AuthSource?,
  isLiveGasConfigured: Boolean,
  onQuickTestDeepLink: () -> Unit,
  onSignOut: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    modifier = Modifier.fillMaxWidth().testTag("verified_vault_card"),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = CircleShape,
          modifier = Modifier.size(48.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Default.VerifiedUser,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "ยืนยันตัวตนสำเร็จ",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text =
              when {
                authSource == AuthSource.GOOGLE_APPS_SCRIPT -> "ตรวจสอบผ่าน Google Apps Script API"
                isLiveGasConfigured -> "Session Active (Apps Script Ready)"
                else -> "ตรวจสอบผ่าน Single-Account Verifier"
              },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Default.MailOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Verified Email (ค่าเดียวที่ส่งออกได้)",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = email,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("verified_email_text"),
            )
          }
          Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Default.Security,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
          )
          Text(
            text = "Deep Link SDK พร้อมรับคำขอจากแอปภายนอก และจะส่งกลับเฉพาะ Email นี้เท่านั้น",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onQuickTestDeepLink,
          modifier = Modifier.weight(1f).height(48.dp).testTag("quick_test_deeplink_button"),
        ) {
          Icon(imageVector = Icons.Default.Link, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text("ทดสอบ Deep Link")
        }

        OutlinedButton(
          onClick = onSignOut,
          colors =
            ButtonDefaults.outlinedButtonColors(
              contentColor = MaterialTheme.colorScheme.secondary
            ),
          modifier = Modifier.height(48.dp).testTag("sign_out_button"),
        ) {
          Icon(imageVector = Icons.AutoMirrored.Filled.Logout, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text("ออกจากระบบ")
        }
      }
    }
  }
}

@Composable
private fun SingleAccountPolicyCard(isLiveGas: Boolean, onOpenApiTab: () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Default.Lock,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text =
            if (isLiveGas) "เชื่อมต่อ Google Apps Script API แล้ว"
            else "กำลังใช้โหมดทดสอบภายในเครื่อง",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text =
            if (isLiveGas) "การล็อกอิน HTML จะยิง POST ไปที่ Web App URL ที่บันทึกไว้"
            else "สามารถใส่ Google Apps Script Web App URL จริงได้ที่แท็บ Apps Script",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (!isLiveGas) {
        OutlinedButton(
          onClick = onOpenApiTab,
          modifier = Modifier.height(48.dp),
        ) {
          Text("ตั้งค่า API")
        }
      }
    }
  }
}

@Composable
private fun CallbackOutcomeCard(outcome: CallbackPreviewOutcome, onDismiss: () -> Unit) {
  val containerColor =
    if (outcome.approved) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.secondaryContainer
  val contentColor =
    if (outcome.approved) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSecondaryContainer

  Surface(
    color = containerColor,
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().testTag("callback_outcome_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text =
            if (outcome.approved) "ส่งผลลัพธ์กลับแอป ${outcome.appName} แล้ว"
            else "ปฏิเสธคำขอจาก ${outcome.appName}",
          style = MaterialTheme.typography.titleMedium,
          color = contentColor,
        )
        IconButton(onClick = onDismiss) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Dismiss",
            tint = contentColor,
          )
        }
      }
      if (outcome.returnedEmail != null) {
        Text(
          text = "Payload (Email Only): ${outcome.returnedEmail}",
          style = MaterialTheme.typography.labelMedium,
          color = contentColor,
        )
      }
      if (outcome.resultUri != null) {
        Text(
          text = "Callback URI: ${outcome.resultUri}",
          style = MaterialTheme.typography.labelSmall,
          color = contentColor,
        )
      }
      Text(
        text = outcome.note,
        style = MaterialTheme.typography.bodySmall,
        color = contentColor,
      )
    }
  }
}
