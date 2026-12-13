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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.sdk.XmasAuthSdk
import com.example.security.AppPasscodeHasher

@Composable
fun AppPasscodeScreen(
  isSetupMode: Boolean,
  isLoading: Boolean,
  errorMessage: String?,
  pendingDeepLink: XmasAuthSdk.IncomingAuthRequest?,
  onSetupSubmit: (password: String, confirmPassword: String) -> Unit,
  onUnlockSubmit: (password: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var password by remember(isSetupMode) { mutableStateOf("") }
  var confirmPassword by remember(isSetupMode) { mutableStateOf("") }
  var showPassword by remember(isSetupMode) { mutableStateOf(false) }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(18.dp)
        .testTag(if (isSetupMode) "app_passcode_setup_screen" else "app_passcode_lock_screen"),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    Box(modifier = Modifier.fillMaxWidth().height(152.dp).clip(RoundedCornerShape(28.dp))) {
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
              Brush.verticalGradient(colors = listOf(Color(0x20FFFFFF), Color(0xD8FFFFFF)))
            )
      )
      Column(
        modifier = Modifier.fillMaxSize().padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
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
              imageVector = Icons.Default.Lock,
              contentDescription = null,
              tint = Color(0xFF3A9EFF),
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "Xmas Service Guard",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFF172B42),
            )
          }
        }

        Column {
          Text(
            text = if (isSetupMode) "ตั้งรหัสผ่านเข้าแอป" else "ล็อกความปลอดภัยแอป",
            style = MaterialTheme.typography.headlineMedium,
            color = Color(0xFF132D4A),
          )
          Text(
            text =
              if (isSetupMode)
                "ตั้งรหัสผ่านส่วนตัวสำหรับเปิดแอป (ไม่ใช่รหัสผ่านเครื่อง)"
              else "กรอกรหัสผ่านแอปที่คุณตั้งไว้เพื่อปลดล็อก",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF3B5A7A),
          )
        }
      }
    }

    AnimatedVisibility(visible = pendingDeepLink != null) {
      pendingDeepLink?.let { req ->
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Link,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "มีคำขอยืนยันจาก ${req.appName} รออยู่หลังปลดล็อกแอป",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }
    }

    Card(
      shape = RoundedCornerShape(28.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = CircleShape,
          modifier = Modifier.size(78.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Default.Key,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(38.dp),
            )
          }
        }

        Text(
          text = if (isSetupMode) "ตั้งรหัสผ่านล็อกแอปครั้งแรก" else "ปลดล็อก Xmas Service",
          style = MaterialTheme.typography.titleLarge,
          textAlign = TextAlign.Center,
          color = MaterialTheme.colorScheme.onSurface,
        )

        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Shield,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Text(
              text =
                if (isSetupMode)
                  "รหัสผ่านนี้ใช้เฉพาะในแอปเท่านั้น (ไม่ใช่รหัสเครื่อง) และถูกเข้ารหัสแบบ Hash (PBKDF2-SHA256 + Salt)"
                else "ตรวจสอบรหัสผ่านกับค่า Hash ที่เข้ารหัสไว้ในเครื่อง (ไม่ใช่รหัสผ่านเครื่อง)",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }

        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          enabled = !isLoading,
          singleLine = true,
          label = {
            Text(
              if (isSetupMode) "รหัสผ่านแอป (อย่างน้อย ${AppPasscodeHasher.MIN_PASSWORD_LENGTH} ตัวอักษร)"
              else "รหัสผ่านแอป"
            )
          },
          placeholder = { Text("กรอกรหัสผ่านที่คุณตั้งเอง") },
          visualTransformation =
            if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { showPassword = !showPassword }) {
              Icon(
                imageVector =
                  if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = if (showPassword) "ซ่อนรหัสผ่าน" else "แสดงรหัสผ่าน",
              )
            }
          },
          keyboardOptions =
            KeyboardOptions(
              keyboardType = KeyboardType.Password,
              imeAction = if (isSetupMode) ImeAction.Next else ImeAction.Done,
            ),
          keyboardActions =
            KeyboardActions(
              onDone = {
                if (!isSetupMode && password.isNotEmpty() && !isLoading) {
                  onUnlockSubmit(password)
                }
              }
            ),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth().testTag("app_passcode_input"),
        )

        if (isSetupMode) {
          OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it },
            enabled = !isLoading,
            singleLine = true,
            label = { Text("ยืนยันรหัสผ่านแอปอีกครั้ง") },
            placeholder = { Text("กรอกรหัสผ่านเดิมซ้ำอีกครั้ง") },
            visualTransformation =
              if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions =
              KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
              ),
            keyboardActions =
              KeyboardActions(
                onDone = {
                  if (!isLoading) onSetupSubmit(password, confirmPassword)
                }
              ),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().testTag("app_passcode_confirm_input"),
          )
        }

        if (!errorMessage.isNullOrBlank()) {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("app_passcode_error"),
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
          onClick = {
            if (isSetupMode) {
              onSetupSubmit(password, confirmPassword)
            } else {
              onUnlockSubmit(password)
            }
          },
          enabled =
            !isLoading &&
              password.isNotEmpty() &&
              (!isSetupMode || confirmPassword.isNotEmpty()),
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("app_passcode_submit_button"),
        ) {
          if (isLoading) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.width(8.dp))
          }
          Text(
            when {
              isLoading -> "กำลังตรวจสอบ..."
              isSetupMode -> "บันทึกรหัสผ่านและเข้าแอป"
              else -> "ปลดล็อกเข้าแอป"
            }
          )
        }
      }
    }
  }
}
