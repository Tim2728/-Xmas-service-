/**
 * Xmas Service — Google Apps Script Secure OAuth Code & Protected Vault API (Code.gs)
 *
 * Security Features:
 * - LockService (Script Lock) prevents race conditions on OTP, code exchange, and rate counters
 * - Password SHA-256 hash stored ONLY in Script Properties (`PASSWORD_SHA256`) — never in source code
 * - Protected secret data stored ONLY in Script Properties (`PROTECTED_SECRET_DATA`)
 * - OTP rate limiting (30s cooldown + max 5 requests/hour) and brute-force lockout
 * - Single-use 60s authorization code + 7-day inactivity app session
 *
 * การตั้งค่าครั้งแรกใน Google Apps Script:
 * 1. ไปที่ Project Settings (รูปเฟือง) > Script Properties
 * 2. เพิ่ม Property ชื่อ `PASSWORD_SHA256` (ใส่ค่า SHA-256 hex ของรหัสผ่านใหม่ หรือรันฟังก์ชัน `setPasswordInProperties("รหัสผ่านใหม่ของคุณ")` 1 ครั้งแล้วลบข้อความรหัสผ่านออก)
 * 3. เพิ่ม Property ชื่อ `PROTECTED_SECRET_DATA` (ใส่ข้อมูลลับที่ต้องการให้แสดงหลังล็อกอินผ่านเท่านั้น)
 * 4. กด Deploy > Manage deployments > แก้ไข > Version: New version > Deploy
 */

const ALLOWED_EMAIL = "timmas121053@gmail.com";
const ALLOWED_CALLBACK_ORIGIN = "https://xmas-service.onrender.com";

const OTP_TTL_SECONDS = 300; // รหัส OTP มีอายุ 5 นาที
const OTP_COOLDOWN_SECONDS = 30; // ขอ OTP ใหม่ได้ทุก 30 วินาที
const MAX_OTP_REQUESTS_PER_HOUR = 5; // จำกัดการขอ OTP สูงสุด 5 ครั้ง/ชั่วโมง
const MAX_OTP_ATTEMPTS = 5; // กรอก OTP ผิดได้สูงสุด 5 ครั้ง
const MAX_LOGIN_FAILS = 5; // กรอกรหัสผ่านผิดได้สูงสุด 5 ครั้งต่อ 15 นาที
const LOGIN_LOCK_SECONDS = 900;
const AUTH_CODE_TTL_SECONDS = 60; // code ใช้ครั้งเดียว อายุ 1 นาที
const APP_SESSION_TTL_MS = 7 * 24 * 60 * 60 * 1000; // 7 วัน (inactivity)
const WEB_SESSION_TTL_SECONDS = 3600; // เซสชันเว็บ 1 ชั่วโมง

function getPasswordHashFromProperties() {
  return String(PropertiesService.getScriptProperties().getProperty("PASSWORD_SHA256") || "")
    .trim()
    .toLowerCase();
}

function getServerSecretData() {
  const props = PropertiesService.getScriptProperties();
  return props.getProperty("PROTECTED_SECRET_DATA") || "ข้อมูลลับจาก Xmas Service (เข้าถึงได้เฉพาะ Session ที่ยืนยันแล้วเท่านั้น)";
}

/**
 * ฟังก์ชันช่วยตั้ง/เปลี่ยนรหัสผ่านลงใน Script Properties (รันครั้งเดียวจากหน้า Script Editor)
 * หมายเหตุ: หลังรันเสร็จให้ลบโค้ดเรียกใช้ออก ไม่ควรทิ้งรหัสผ่านไว้ในไฟล์ .gs
 */
function setPasswordInProperties(newPlainPassword) {
  const pwd = String(newPlainPassword || "");
  if (pwd.length < 8) {
    throw new Error("รหัสผ่านต้องมีความยาวอย่างน้อย 8 ตัวอักษร");
  }
  PropertiesService.getScriptProperties().setProperty("PASSWORD_SHA256", sha256Hex(pwd));
  Logger.log("Updated PASSWORD_SHA256 in Script Properties successfully.");
}

function doGet(e) {
  return jsonResponse({
    ok: true,
    service: "Xmas Service OAuth Code & Vault API"
  });
}

function doPost(e) {
  const lock = LockService.getScriptLock();
  if (!lock.tryLock(10000)) {
    return jsonResponse({ ok: false, error: "ระบบกำลังประมวลผล กรุณาลองใหม่อีกครั้ง" });
  }

  try {
    const raw = (e && e.postData && e.postData.contents) ? e.postData.contents : "{}";
    const payload = JSON.parse(raw);
    const action = String(payload.action || "").trim().toLowerCase();

    if (action === "login" || action === "request_otp") {
      return handleLoginRequestOtp(payload);
    }
    if (action === "resend_otp") {
      return handleResendOtp(payload);
    }
    if (action === "verify_otp") {
      return handleVerifyOtp(payload);
    }
    if (action === "change_password") {
      return handleChangePassword(payload);
    }
    if (action === "issue_auth_code") {
      return handleIssueAuthCode(payload);
    }
    if (action === "exchange_code") {
      return handleExchangeCode(payload);
    }
    if (action === "get_secret") {
      return handleGetSecret(payload);
    }
    if (action === "logout_app") {
      return handleLogoutApp(payload);
    }
    if (action === "logout_web") {
      return handleLogoutWeb(payload);
    }

    return jsonResponse({ ok: false, error: "Unsupported action" });
  } catch (err) {
    return jsonResponse({ ok: false, error: "Malformed request payload" });
  } finally {
    lock.releaseLock();
  }
}

function handleLoginRequestOtp(payload) {
  const email = String(payload.email || "").trim().toLowerCase();
  const password = String(payload.password || "");
  const storedHash = getPasswordHashFromProperties();

  if (!/^[a-f0-9]{64}$/.test(storedHash)) {
    return jsonResponse({ ok: false, error: "เซิร์ฟเวอร์ยังไม่ได้ตั้งค่า PASSWORD_SHA256 ใน Script Properties" });
  }

  if (email !== ALLOWED_EMAIL || !password) {
    return jsonResponse({ ok: false, error: "อีเมลหรือรหัสผ่านไม่ถูกต้อง" });
  }

  const cache = CacheService.getScriptCache();
  const failCount = Number(cache.get("login_fails_" + email) || "0");
  if (failCount >= MAX_LOGIN_FAILS) {
    return jsonResponse({ ok: false, error: "กรอกรหัสผ่านผิดหลายครั้ง กรุณารอ 15 นาทีแล้วลองใหม่" });
  }

  if (!constantTimeEquals(sha256Hex(password), storedHash)) {
    cache.put("login_fails_" + email, String(failCount + 1), LOGIN_LOCK_SECONDS);
    return jsonResponse({ ok: false, error: "อีเมลหรือรหัสผ่านไม่ถูกต้อง" });
  }

  cache.remove("login_fails_" + email);
  return issueAndEmailOtp(cache, email);
}

function handleResendOtp(payload) {
  const email = String(payload.email || "").trim().toLowerCase();
  if (email !== ALLOWED_EMAIL) {
    return jsonResponse({ ok: false, error: "อีเมลหรือรหัสผ่านไม่ถูกต้อง" });
  }
  const cache = CacheService.getScriptCache();
  if (!cache.get("otp_pending_" + email)) {
    return jsonResponse({ ok: false, error: "กรุณาเข้าสู่ระบบใหม่อีกครั้ง" });
  }
  return issueAndEmailOtp(cache, email);
}

function issueAndEmailOtp(cache, email) {
  if (cache.get("otp_cd_" + email)) {
    return jsonResponse({ ok: false, error: "กรุณารอ 30 วินาทีก่อนขอรหัส OTP ใหม่" });
  }

  const hourlyCount = Number(cache.get("otp_req_hr_" + email) || "0");
  if (hourlyCount >= MAX_OTP_REQUESTS_PER_HOUR) {
    return jsonResponse({ ok: false, error: "ขอรหัส OTP เกินจำนวนที่กำหนดใน 1 ชั่วโมง กรุณาลองใหม่ภายหลัง" });
  }

  const code = String(Math.floor(100000 + Math.random() * 900000));
  cache.put("otp_pending_" + email, "1", OTP_TTL_SECONDS);
  cache.put("otp_" + email, sha256Hex(code), OTP_TTL_SECONDS);
  cache.put("otp_cd_" + email, "1", OTP_COOLDOWN_SECONDS);
  cache.put("otp_req_hr_" + email, String(hourlyCount + 1), 3600);
  cache.remove("otp_tries_" + email);

  MailApp.sendEmail({
    to: email,
    subject: "รหัสยืนยันตัวตน Xmas Service (6 หลัก)",
    body: "รหัสยืนยัน 6 หลักของคุณคือ: " + code + "\n\nรหัสนี้มีอายุ 5 นาที หากคุณไม่ได้เป็นผู้ดำเนินการ กรุณาเพิกเฉยอีเมลนี้"
  });

  return jsonResponse({
    ok: true,
    otpRequired: true,
    message: "ส่งรหัส 6 หลักไปยังอีเมลเรียบร้อยแล้ว"
  });
}

function handleVerifyOtp(payload) {
  const email = String(payload.email || "").trim().toLowerCase();
  const otp = String(payload.otp || "").trim();
  if (email !== ALLOWED_EMAIL || !/^\d{6}$/.test(otp)) {
    return jsonResponse({ ok: false, error: "กรุณากรอกรหัสยืนยัน 6 หลักให้ถูกต้อง" });
  }

  const cache = CacheService.getScriptCache();
  const expectedHash = cache.get("otp_" + email);
  if (!expectedHash) {
    return jsonResponse({ ok: false, error: "รหัส OTP หมดอายุหรือไม่พบ กรุณาขอรหัสใหม่" });
  }

  if (!constantTimeEquals(sha256Hex(otp), expectedHash)) {
    const tries = Number(cache.get("otp_tries_" + email) || "0") + 1;
    if (tries >= MAX_OTP_ATTEMPTS) {
      cache.removeAll(["otp_" + email, "otp_pending_" + email, "otp_tries_" + email]);
      return jsonResponse({ ok: false, error: "กรอกรหัสผิดเกินกำหนด กรุณาเข้าสู่ระบบใหม่" });
    }
    cache.put("otp_tries_" + email, String(tries), OTP_TTL_SECONDS);
    return jsonResponse({ ok: false, error: "รหัส OTP 6 หลักไม่ถูกต้อง" });
  }

  cache.removeAll(["otp_" + email, "otp_pending_" + email, "otp_tries_" + email, "otp_cd_" + email]);

  const appSessionToken = generateRandomToken();
  const props = PropertiesService.getScriptProperties();
  props.setProperty(
    "app_sess_" + sha256Hex(appSessionToken),
    JSON.stringify({ email: ALLOWED_EMAIL, lastActiveAt: Date.now() })
  );

  return jsonResponse({
    ok: true,
    email: ALLOWED_EMAIL,
    appSessionToken: appSessionToken
  });
}

function handleChangePassword(payload) {
  const appSessionToken = String(payload.appSessionToken || "").trim();
  const currentPassword = String(payload.currentPassword || "");
  const newPassword = String(payload.newPassword || "");

  const props = PropertiesService.getScriptProperties();
  const sessionKey = "app_sess_" + sha256Hex(appSessionToken);
  const rawSession = appSessionToken ? props.getProperty(sessionKey) : null;
  if (!rawSession) {
    return jsonResponse({ ok: false, error: "Unauthorized: กรุณาเข้าสู่ระบบก่อนเปลี่ยนรหัสผ่าน" });
  }

  const storedHash = getPasswordHashFromProperties();
  if (!/^[a-f0-9]{64}$/.test(storedHash) || !constantTimeEquals(sha256Hex(currentPassword), storedHash)) {
    return jsonResponse({ ok: false, error: "รหัสผ่านเดิมไม่ถูกต้อง" });
  }

  if (newPassword.length < 8) {
    return jsonResponse({ ok: false, error: "รหัสผ่านใหม่ต้องมีอย่างน้อย 8 ตัวอักษร" });
  }

  props.setProperty("PASSWORD_SHA256", sha256Hex(newPassword));
  return jsonResponse({ ok: true, message: "เปลี่ยนรหัสผ่านเรียบร้อยแล้ว" });
}

function handleIssueAuthCode(payload) {
  const appSessionToken = String(payload.appSessionToken || "").trim();
  const callbackOrigin = String(payload.callbackOrigin || "").trim().toLowerCase();

  if (!appSessionToken) {
    return jsonResponse({ ok: false, error: "Session ไม่ถูกต้อง กรุณาเข้าสู่ระบบใหม่", sessionExpired: true });
  }
  if (callbackOrigin !== ALLOWED_CALLBACK_ORIGIN) {
    return jsonResponse({ ok: false, error: "ปลายทางไม่ได้รับอนุญาต" });
  }

  const props = PropertiesService.getScriptProperties();
  const key = "app_sess_" + sha256Hex(appSessionToken);
  const rawSession = props.getProperty(key);
  if (!rawSession) {
    return jsonResponse({ ok: false, error: "Session หมดอายุ กรุณาเข้าสู่ระบบใหม่", sessionExpired: true });
  }

  const session = JSON.parse(rawSession);
  const now = Date.now();
  if (!session.lastActiveAt || (now - session.lastActiveAt) >= APP_SESSION_TTL_MS) {
    props.deleteProperty(key);
    return jsonResponse({ ok: false, error: "Session หมดอายุ (เกิน 7 วัน) กรุณาเข้าสู่ระบบใหม่", sessionExpired: true });
  }

  session.lastActiveAt = now;
  props.setProperty(key, JSON.stringify(session));

  const code = generateRandomToken();
  const cache = CacheService.getScriptCache();
  cache.put(
    "auth_code_" + sha256Hex(code),
    JSON.stringify({ email: session.email, origin: ALLOWED_CALLBACK_ORIGIN, issuedAt: now }),
    AUTH_CODE_TTL_SECONDS
  );

  return jsonResponse({
    ok: true,
    code: code,
    expiresInSeconds: AUTH_CODE_TTL_SECONDS
  });
}

function handleExchangeCode(payload) {
  const code = String(payload.code || "").trim();
  if (!code) {
    return jsonResponse({ ok: false, error: "ไม่พบ code สำหรับยืนยันตัวตน" });
  }

  const cache = CacheService.getScriptCache();
  const codeKey = "auth_code_" + sha256Hex(code);
  const rawCodeData = cache.get(codeKey);
  if (!rawCodeData) {
    return jsonResponse({ ok: false, error: "Code หมดอายุหรือถูกใช้งานไปแล้ว" });
  }

  cache.remove(codeKey);
  const codeData = JSON.parse(rawCodeData);

  const webSessionToken = generateRandomToken();
  cache.put(
    "web_sess_" + sha256Hex(webSessionToken),
    JSON.stringify({ email: codeData.email, createdAt: Date.now() }),
    WEB_SESSION_TTL_SECONDS
  );

  return jsonResponse({
    ok: true,
    email: codeData.email,
    webSessionToken: webSessionToken,
    expiresInSeconds: WEB_SESSION_TTL_SECONDS
  });
}

function handleGetSecret(payload) {
  const webSessionToken = String(payload.webSessionToken || "").trim();
  if (!webSessionToken) {
    return jsonResponse({ ok: false, error: "Unauthorized: ไม่มี session" });
  }

  const cache = CacheService.getScriptCache();
  const rawSession = cache.get("web_sess_" + sha256Hex(webSessionToken));
  if (!rawSession) {
    return jsonResponse({ ok: false, error: "Unauthorized: session หมดอายุหรือไม่ถูกต้อง" });
  }

  const session = JSON.parse(rawSession);
  return jsonResponse({
    ok: true,
    email: session.email,
    secretData: getServerSecretData()
  });
}

function handleLogoutApp(payload) {
  const token = String(payload.appSessionToken || "").trim();
  if (token) {
    PropertiesService.getScriptProperties().deleteProperty("app_sess_" + sha256Hex(token));
  }
  return jsonResponse({ ok: true });
}

function handleLogoutWeb(payload) {
  const token = String(payload.webSessionToken || "").trim();
  if (token) {
    CacheService.getScriptCache().remove("web_sess_" + sha256Hex(token));
  }
  return jsonResponse({ ok: true });
}

function generateRandomToken() {
  const entropy = Utilities.getUuid() + ":" + Date.now() + ":" + Math.random();
  return sha256Hex(entropy).slice(0, 48);
}

function sha256Hex(input) {
  const rawBytes = Utilities.computeDigest(
    Utilities.DigestAlgorithm.SHA_256,
    input,
    Utilities.Charset.UTF_8
  );
  return rawBytes
    .map(function (b) {
      const v = (b < 0 ? b + 256 : b).toString(16);
      return v.length === 1 ? "0" + v : v;
    })
    .join("");
}

function constantTimeEquals(a, b) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

function jsonResponse(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
