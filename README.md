# Xmas Service

Minimalist sky-blue & white Android authentication app with:
- HTML Login (`email` + `password`) + 6-digit OTP email verification via Google Apps Script
- 7-day inactivity session memory (auto-logout on app and server if unused for 7 days)
- Secure Authorization Code Deep Link (`xmassso://auth`) restricted strictly to `https://xmas-service.onrender.com`
- Single-use 60-second `code` returned instead of raw email; web exchanges `code` with Apps Script to fetch server-side protected data (`get_secret`) only for verified sessions

## Files Included

- **Google Apps Script Backend:** [`app/src/main/assets/apps_script_code.gs`](app/src/main/assets/apps_script_code.gs)
- **Zero-Secret Web Client HTML:** [`xmas-sso-sdk/web-client.html`](xmas-sso-sdk/web-client.html)
- **Standalone SDK:** [`xmas-sso-sdk/XmasAuthSdk.kt`](xmas-sso-sdk/XmasAuthSdk.kt)
- **Debug APK:** [`apk/XmasService-debug.apk`](apk/XmasService-debug.apk)
