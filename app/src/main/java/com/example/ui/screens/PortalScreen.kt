package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.CallbackPreviewOutcome
import com.example.ui.XmasUiState
import com.example.ui.components.HtmlLoginWebView

@Composable
fun PortalScreen(
  uiState: XmasUiState,
  onHtmlLoginSubmitted: (String, String) -> Unit,
  onOtpDraftChange: (String) -> Unit,
  onVerifyOtp: () -> Unit,
  onResendOtp: () -> Unit,
  onCancelOtp: () -> Unit,
  onSignOut: () -> Unit,
  onChangeAppPasscode: () -> Unit,
  onDismissCallbackOutcome: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    SkyMinimalHeroBanner(loggedInEmail = uiState.loggedInEmail)

    AnimatedVisibility(visible = uiState.pendingDeepLink != null && uiState.loggedInEmail == null) {
      uiState.pendingDeepLink?.let { req ->
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(22.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
              tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "คำขอยืนยันตัวตนจาก ${req.appName}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                text = "กรุณาเข้าสู่ระบบและยืนยันรหัส 6 หลักเพื่อดำเนินการต่อ",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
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

    when {
      uiState.loggedInEmail != null -> {
        VerifiedCloudVaultCard(
          email = uiState.loggedInEmail,
          onChangeAppPasscode = onChangeAppPasscode,
          onSignOut = onSignOut,
        )
      }
      uiState.pendingOtpEmail != null -> {
        OtpVerificationCard(
          otpCode = uiState.otpCodeDraft,
          infoMessage = uiState.otpInfoMessage,
          errorMessage = uiState.otpError,
          isLoading = uiState.isVerifyingOtp,
          onOtpDraftChange = onOtpDraftChange,
          onVerifyOtp = onVerifyOtp,
          onResendOtp = onResendOtp,
          onBack = onCancelOtp,
        )
      }
      else -> {
        Card(
          shape = RoundedCornerShape(28.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(6.dp)) {
            HtmlLoginWebView(
              htmlContent = uiState.loginHtml,
              authEvent = uiState.webAuthEvent,
              onLoginSubmitted = onHtmlLoginSubmitted,
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
  }
}

@Composable
private fun SkyMinimalHeroBanner(loggedInEmail: String?) {
  Box(
    modifier = Modifier.fillMaxWidth().height(148.dp).clip(RoundedCornerShape(28.dp))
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
            Brush.verticalGradient(colors = listOf(Color(0x20FFFFFF), Color(0xCCFFFFFF)))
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
          color = Color(0xEBFFFFFF),
          shape = RoundedCornerShape(999.dp),
          border = BorderStroke(1.dp, Color(0xFFD2E8FF)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Star,
              contentDescription = null,
              tint = Color(0xFF3A9EFF),
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "Xmas Service",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFF172B42),
            )
          }
        }

        if (loggedInEmail != null) {
          Surface(color = Color(0xFF3A9EFF), shape = RoundedCornerShape(999.dp)) {
            Text(
              text = "ยืนยันแล้ว",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
          }
        }
      }

      Column {
        Text(
          text = "Xmas Identity",
          style = MaterialTheme.typography.headlineMedium,
          color = Color(0xFF132D4A),
        )
        Text(
          text = "เข้าสู่ระบบปลอดภัย พร้อมยืนยันตัวตนด้วยรหัส 6 หลักทางอีเมล",
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFF3B5A7A),
        )
      }
    }
  }
}

@Composable
private fun OtpVerificationCard(
  otpCode: String,
  infoMessage: String?,
  errorMessage: String?,
  isLoading: Boolean,
  onOtpDraftChange: (String) -> Unit,
  onVerifyOtp: () -> Unit,
  onResendOtp: () -> Unit,
  onBack: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(28.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier.fillMaxWidth().testTag("otp_verification_card"),
  ) {
    Column(
      modifier = Modifier.padding(22.dp),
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
              imageVector = Icons.Default.MarkEmailRead,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "ยืนยันรหัส 6 หลัก",
            style = MaterialTheme.typography.titleLarge,
          )
          Text(
            text = infoMessage ?: "กรอกรหัส OTP 6 หลักที่ส่งไปยังอีเมลของคุณ",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      OutlinedTextField(
        value = otpCode,
        onValueChange = onOtpDraftChange,
        label = { Text("รหัสยืนยัน 6 หลัก") },
        placeholder = { Text("••••••") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(20.dp),
        textStyle = MaterialTheme.typography.headlineMedium.copy(textAlign = TextAlign.Center),
        modifier = Modifier.fillMaxWidth().testTag("otp_input_field"),
      )

      if (!errorMessage.isNullOrBlank()) {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      Button(
        onClick = onVerifyOtp,
        enabled = otpCode.length == 6 && !isLoading,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("verify_otp_button"),
      ) {
        if (isLoading) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(modifier = Modifier.width(8.dp))
        }
        Text(if (isLoading) "กำลังตรวจสอบ..." else "ยืนยันรหัส 6 หลัก")
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        TextButton(
          onClick = onBack,
          enabled = !isLoading,
          modifier = Modifier.height(48.dp).testTag("cancel_otp_button"),
        ) {
          Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
          Spacer(modifier = Modifier.width(4.dp))
          Text("กลับ")
        }

        TextButton(
          onClick = onResendOtp,
          enabled = !isLoading,
          modifier = Modifier.height(48.dp).testTag("resend_otp_button"),
        ) {
          Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
          Spacer(modifier = Modifier.width(4.dp))
          Text("ส่งรหัสใหม่")
        }
      }
    }
  }
}

@Composable
private fun VerifiedCloudVaultCard(
  email: String,
  onChangeAppPasscode: () -> Unit,
  onSignOut: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(28.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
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
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "พร้อมใช้งานแล้ว",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "ยืนยันตัวตนเรียบร้อย",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(20.dp),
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
              text = "บัญชีที่เข้าสู่ระบบ",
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
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Default.Schedule,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "จดจำการเข้าสู่ระบบ 7 วัน (หากไม่ใช้งานเกิน 7 วัน ระบบจะให้ออกจากระบบอัตโนมัติ)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Default.Key,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text =
              "ป้องกันด้วยรหัสผ่านแอปที่ตั้งเอง (เข้ารหัส Hash PBKDF2-SHA256) สำหรับเข้าแอป ออกจากระบบ และกดอนุญาต",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      OutlinedButton(
        onClick = onChangeAppPasscode,
        shape = RoundedCornerShape(999.dp),
        colors =
          ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("change_app_passcode_button"),
      ) {
        Icon(imageVector = Icons.Default.Key, contentDescription = null)
        Spacer(modifier = Modifier.width(6.dp))
        Text("เปลี่ยนรหัสผ่านล็อกแอป")
      }

      OutlinedButton(
        onClick = onSignOut,
        shape = RoundedCornerShape(999.dp),
        colors =
          ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
      ) {
        Icon(imageVector = Icons.AutoMirrored.Filled.Logout, contentDescription = null)
        Spacer(modifier = Modifier.width(6.dp))
        Text("ออกจากระบบ")
      }
    }
  }
}

@Composable
private fun CallbackOutcomeCard(outcome: CallbackPreviewOutcome, onDismiss: () -> Unit) {
  val containerColor =
    if (outcome.approved) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.errorContainer
  val contentColor =
    if (outcome.approved) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onErrorContainer

  Surface(
    color = containerColor,
    shape = RoundedCornerShape(22.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
            if (outcome.approved) "อนุญาต ${outcome.appName} แล้ว"
            else "ไม่อนุญาตคำขอจาก ${outcome.appName}",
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
      Text(
        text = outcome.note,
        style = MaterialTheme.typography.bodySmall,
        color = contentColor,
      )
    }
  }
}
