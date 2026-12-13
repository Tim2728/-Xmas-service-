/**
 * Xmas Service — Google Apps Script Auth API (Code.gs)
 * Deploy: Deploy > New deployment > Web app
 * Execute as: Me | Who has access: Anyone
 */

const ALLOWED_EMAIL = "timmas121053@gmail.com";
const PASSWORD_SHA256 = "3b5aca91ce8fb025d5402922d7affda1cafbd32714a8846357ee6fdb84b7c228";

function doGet(e) {
  return jsonResponse({
    ok: true,
    service: "Xmas Service Auth API",
    policy: "single-account-email-only",
    allowedEmail: ALLOWED_EMAIL
  });
}

function doPost(e) {
  try {
    const raw = (e && e.postData && e.postData.contents) ? e.postData.contents : "{}";
    const payload = JSON.parse(raw);

    const email = String(payload.email || "").trim().toLowerCase();
    const password = String(payload.password || "");

    if (!email || !password) {
      return jsonResponse({ ok: false, error: "Email and password are required." });
    }

    if (email !== ALLOWED_EMAIL) {
      return jsonResponse({ ok: false, error: "This account is not authorized for Xmas Service." });
    }

    const digest = sha256Hex(password);
    if (!constantTimeEquals(digest, PASSWORD_SHA256)) {
      return jsonResponse({ ok: false, error: "Invalid password." });
    }

    // Return ONLY the verified email (no password, no extra PII)
    return jsonResponse({
      ok: true,
      email: ALLOWED_EMAIL
    });
  } catch (err) {
    return jsonResponse({ ok: false, error: "Malformed request payload." });
  }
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
