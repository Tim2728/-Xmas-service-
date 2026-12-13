# Xmas Service Client SDK (`xmas-sso-sdk`)

โฟลเดอร์นี้มีไฟล์สำหรับนำระบบยืนยันตัวตนของแอป **Xmas Service** ไปเรียกใช้จากแอป Android อื่น (หรือเว็บไซต์):

- `XmasAuthSdk.kt` — SDK ไฟล์เดียวจบสำหรับแอป Android (ไม่ต้องลงไลบรารีเสริม รองรับทั้ง Jetpack Compose และ Activity ปกติ)
- `web-client.html` — หน้าเว็บตัวอย่างสำหรับ `https://xmas-service.onrender.com`

---

## วิธีเรียกใช้จากแอป Android อื่น (3 ขั้นตอน)

### 1. คัดลอก `XmasAuthSdk.kt` ไปวางในโปรเจกต์แอปของคุณ
นำไปวางในแพ็กเกจ `com.xmas.sdk` (หรือเปลี่ยน `package` บรรทัดแรกตามโปรเจกต์ของคุณ) และตรวจสอบว่ามีสิทธิ์อินเทอร์เน็ตใน `AndroidManifest.xml`:

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

### 2. เพิ่ม `<queries>` ใน `AndroidManifest.xml` (จำเป็นสำหรับ Android 11 ขึ้นไป)
```xml
<queries>
    <package android:name="com.aistudio.xmasservice.kxmvsr" />
    <intent>
        <action android:name="com.xmas.service.ACTION_AUTH" />
    </intent>
</queries>
```

### 3. เรียกเข้าสู่ระบบด้วย Jetpack Compose
```kotlin
@Composable
fun LoginWithXmasButton() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var statusText by remember { mutableStateOf("ยังไม่ได้เข้าสู่ระบบ") }
  var sessionToken by remember { mutableStateOf<String?>(null) }

  val authLauncher =
    rememberLauncherForActivityResult(XmasAuthSdk.AuthContract()) { result ->
      when (result) {
        is XmasAuthSdk.AuthResult.Success -> {
          scope.launch {
            statusText = "กำลังตรวจสอบ code..."
            when (val exchange = XmasAuthSdk.exchangeCode(result.code)) {
              is XmasAuthSdk.ExchangeResult.Success -> {
                sessionToken = exchange.sessionToken
                // ดึงข้อมูลลับเพิ่มเติมจาก Apps Script (ถ้าต้องการ)
                val secretRes = XmasAuthSdk.getSecret(exchange.sessionToken)
                statusText =
                  if (secretRes is XmasAuthSdk.SecretResult.Success) {
                    "ล็อกอินแล้ว: ${exchange.email}\nข้อมูล: ${secretRes.secretData}"
                  } else {
                    "ล็อกอินแล้ว: ${exchange.email}"
                  }
              }
              is XmasAuthSdk.ExchangeResult.Error -> {
                statusText = "ตรวจสอบไม่สำเร็จ: ${exchange.message}"
              }
            }
          }
        }
        is XmasAuthSdk.AuthResult.Cancelled -> {
          statusText = result.reason
        }
        is XmasAuthSdk.AuthResult.Error -> {
          statusText = result.message
        }
      }
    }

  Column {
    Button(
      onClick = {
        if (XmasAuthSdk.isXmasServiceInstalled(context)) {
          authLauncher.launch("My Android App")
        } else {
          statusText = "กรุณาติดตั้งแอป Xmas Service ก่อน"
        }
      }
    ) {
      Text("เข้าสู่ระบบด้วย Xmas Service")
    }
    Text(statusText)
  }
}
```

### การออกจากระบบ (ฝั่งแอปภายนอก)
```kotlin
scope.launch {
  sessionToken?.let { XmasAuthSdk.logoutSession(it) }
  sessionToken = null
}
```
