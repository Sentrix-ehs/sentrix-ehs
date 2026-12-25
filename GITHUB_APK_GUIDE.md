# Sentinel Safe — Zero-Setup Signed Release APK Guide (100% Free)

Repository: **`https://github.com/rhsingh114/sentrix-ehs`** (Private)

GitHub Actions automatically builds a **clean, non-debuggable Signed Release APK** (`SentinelSafe.apk`), verifies it with **`apksigner`**, **`zipalign -P 16`**, and **`aapt2`**, and publishes it to your repository's GitHub Releases.

> **Important (Private Repo):** While `rhsingh114/sentrix-ehs` is **private**, the release download URL requires being signed into a GitHub account with access to this repository.

---

## Required GitHub Secrets

Open **`https://github.com/rhsingh114/sentrix-ehs/settings/secrets/actions`**:

1. **`GOOGLE_SERVICES_JSON_BASE64`** *(required to build & run Firebase Auth / Firestore / AI)*  
   Base64-encoded contents of `app/google-services.json` from Firebase Console (for package `com.aistudio.sentinelsafe.qvrmzk`).
2. **Release Upload Keystore (Tier 1 — Permanent Play-Store-grade signing identity)**  
   - `RELEASE_KEYSTORE_BASE64`
   - `STORE_PASSWORD`
   - `KEY_PASSWORD`  
   *(If you instead want to reuse an AI Studio `debug.keystore.base64`, remove the three Tier 1 secrets above and add `DEBUG_KEYSTORE_BASE64`.)*

---

## Triggering & Downloading the Release APK

1. Open **`https://github.com/rhsingh114/sentrix-ehs/actions/workflows/publish-apk.yml`** and click **Run workflow** (or push to `main`).
2. Wait for the green checkmark (typically 2–4 minutes).
3. Download (signed into GitHub):

```text
https://github.com/rhsingh114/sentrix-ehs/releases/latest/download/SentinelSafe.apk
```

---

## Installing on Android Phones (Important Play Protect Note)

- **First-Time Sideload Prompt:** On Android 13–16, **any** APK downloaded outside Google Play Store shows Google Play Protect's one-time **"App scan recommended"** dialog. Tap **Scan app** (wait ~5–10 seconds, then tap **Install** — do **not** tap *"Don't install app"*).
- **If an older test build was installed before:** Go to **Settings → Apps → SENTRIX → ⋮ (top right) → Uninstall for all users** (also check Work Profile / Dual Apps), then tap `SentinelSafe.apk` again.
- **Google Play Store:** Only publishing an `.aab` on Google Play Console (Google's one-time $25 fee) removes sideload prompts completely on brand-new phones. Because Tier 1 uses a permanent 2048-bit RSA upload keystore (`upload` alias), your signing identity is ready for future Play App Signing enrollment.
