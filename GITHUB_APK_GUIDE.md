# Sentinel Safe — Zero-Setup Signed Release APK Guide (100% Free)

Repository: **`https://github.com/rhsingh114/Sentinel-Safe`**

You do **not** need PowerShell, Java, Android Studio, manual APK uploads, or a paid Google Play Console account ($25). Every time you click **Push to GitHub** in AI Studio, GitHub Actions automatically builds a **clean, non-debuggable Signed Release APK** (`SentinelSafe.apk`), verifies it with **`apksigner`** and **`aapt2`**, and publishes it to your permanent download link.

---

## Step 1: Click "Push to GitHub" in AI Studio (Works With Zero Setup)

1. In **Google AI Studio**, open the top-right menu and click **Push to GitHub** → **`rhsingh114/Sentinel-Safe`**.
2. Wait **2–4 minutes** for the green checkmark at **`https://github.com/rhsingh114/Sentinel-Safe/actions`**.
3. Share your permanent 100% free download link anywhere (WhatsApp, email, QR code):

```text
https://github.com/rhsingh114/Sentinel-Safe/releases/latest/download/SentinelSafe.apk
```

> **Need an APK right this second?** You can also download a ready-signed APK directly inside **Google AI Studio → Settings (⚙️) → Build / Download APK**.

---

## Step 2 (Recommended Once — 30 Seconds, Zero PowerShell): Keep Google Sign-In & Smooth Updates Working Forever

Because AI Studio hides `debug.keystore.base64` when exporting to GitHub, pasting it **once** into GitHub Secrets lets GitHub automatically build a **true non-debuggable Release APK** carrying the exact signature already registered in Firebase for **Google Sign-In** (no PowerShell, no Java, and no Firebase Console changes needed!):

1. In **Google AI Studio's** left file list, click **`debug.keystore.base64`**, press **Ctrl+A**, then **Ctrl+C**.
2. Open **`https://github.com/rhsingh114/Sentinel-Safe/settings/secrets/actions`** and click **New repository secret**:
   - **Name:** `DEBUG_KEYSTORE_BASE64`
   - **Secret:** press **Ctrl+V**
3. Click **Add secret**.
4. Open **`https://github.com/rhsingh114/Sentinel-Safe/actions/workflows/publish-apk.yml`** and click **Run workflow** (or push from AI Studio).

From that moment on, every push automatically publishes a **verified non-debuggable Release APK** with working **Google Sign-In** and seamless in-place upgrades!

---

## Step 3: Connect In-App Live Update Alerts (Optional)

1. Open **Sentinel Safe** on your phone signed in as **Super-Admin**.
2. Open the side menu → **Site Profile & Security** → scroll to **App Updates**.
3. Paste `https://github.com/rhsingh114/Sentinel-Safe/releases/latest/download/SentinelSafe.apk` into **Update Link**, enter the version number and notes, and tap **Publish Update**.

---

## Installing on Android Phones (Important Play Protect Note)

- **First-Time Sideload Prompt:** On Android 13–16, **any** APK downloaded outside Google Play Store shows Google Play Protect's one-time **"App scan recommended"** dialog. Tap **Scan app** (wait ~5–10 seconds, then tap **Install** — do **not** tap *"Don't install app"*).
- **If an older test build was installed before:** Go to **Settings → Apps → Sentinel Safe → ⋮ (top right) → Uninstall for all users** (also check Work Profile / Dual Apps), then tap `SentinelSafe.apk` again.
- **Google Play Store (Optional Future Upgrade):** Only publishing an `.aab` on Google Play Console (Google's one-time $25 fee) removes sideload prompts completely on brand-new phones. If you ever create your own Play Store upload key later, add `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` to GitHub Secrets and the workflow will automatically use it as Tier 1.
