# VEXA Control

**VEXA Control** is a native Kotlin & Jetpack Compose Android utility for Android 12 through Android 16+ providing:

1. **Floating Media Volume Controller** (`WindowManager` + `AudioManager` + `specialUse` Foreground Service)
   - Draggable floating `+` / `-` media volume controller above other apps.
   - Prevents duplicate overlay instances and persists position, size, opacity, colors, shapes, icon styles, and visibility in Jetpack DataStore.
   - Instant Start / Stop service controls both in-app and in the persistent service notification.
2. **Real Android Biometric Authentication** (`androidx.biometric`)
   - Inspects biometric hardware, enrollment state, and `DEVICE_CREDENTIAL` support via `BiometricManager`.
   - Launches the official Android `BiometricPrompt` (`BIOMETRIC_STRONG` + optional PIN/Pattern/Password fallback).
   - Handles success, failed attempts, user cancellation, temporary/permanent lockout, and missing enrollment without storing or simulating biometric data.
3. **Permission Management Center**
   - Real-time `Granted`, `Denied`, and `Not Required` status dashboard for `SYSTEM_ALERT_WINDOW`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `USE_BIOMETRIC`, and `VIBRATE`.
   - Automatic status recheck when returning from Android Settings.
   - Least-privilege audit confirming restricted permissions (Contacts, SMS, Location, Camera, Storage, Accessibility, Device Admin) are never requested.
4. **Appearance Studio & Device Compatibility**
   - Light, Dark, and Auto (system) themes, button/background color swatches, shapes, border radius, icon styles, and tap animation toggle.
   - Device-specific diagnostics and guidance for Xiaomi/Redmi/POCO, Samsung, Realme/OPPO/OnePlus, Vivo, Motorola, and Google Pixel.

---

## Mobile-Only GitHub Upload & APK Build Guide (No PC Required)

You can push this project to GitHub and build an installable APK directly from your phone:

### Option 1: Push Directly from Google AI Studio
1. Open the **GitHub** menu in Google AI Studio on your mobile browser.
2. Authorize your GitHub account and create/select a repository (for example `VEXA-Control`) on branch `main`.
3. Push the project files to `main`. GitHub Actions will start automatically.

### Option 2: Upload via Mobile Browser
1. Download/export the project ZIP from AI Studio to your phone's **Downloads** folder.
2. Unzip the archive using your phone's Files app (or ZArchiver on Android).
3. In Chrome/mobile browser, switch to **Desktop site** on `https://github.com`, create a new repository, and tap **uploading an existing file** to upload the extracted project folders (including `.github/workflows/build-apk.yml`, `gradle/`, `gradlew`, `app/`, `build.gradle.kts`, `settings.gradle.kts`, and `gradle.properties`).
4. Commit directly to the `main` branch.

---

## Automatic APK Build via GitHub Actions

The workflow at `.github/workflows/build-apk.yml` runs automatically on every push to `main` (and can also be triggered manually):

1. Open your GitHub repository in your mobile browser.
2. Tap the **Actions** tab.
3. Select **Build VEXA Control Debug APK** (or tap **Run workflow** to trigger manually).
4. Once the job turns green:
   - Unit & Robolectric tests (`:app:testDebugUnitTest`) passed.
   - Debug APK (`com.vexa.control`) was aligned, signed (v1/v2/v3), and verified.
5. Scroll down to **Artifacts** and tap **`VEXA-Control-debug.apk`** to download the APK directly (no unzip needed), or **`VEXA-Control-debug-apk`** if you prefer the ZIP archive.
6. Tap `VEXA-Control-debug.apk` from your phone's **Files** app (not inside a ZIP previewer) and allow **Install unknown apps** for your file manager when prompted.

---

## Troubleshooting

### Build & GitHub Actions Issues
- **Gradle wrapper permission denied:** The workflow runs `chmod +x ./gradlew` automatically before invoking `./gradlew`.
- **Android SDK license prompt failure:** The workflow accepts SDK licenses before building. Ensure `gradle/wrapper/gradle-wrapper.jar` and `gradle/wrapper/gradle-wrapper.properties` were committed inside `gradle/wrapper/`.
- **Missing `app-debug.apk`:** Check the **Build Debug APK** step logs in GitHub Actions for exact compiler errors.

### Android APK Installation ("The app wasn't installed")
- **Play Protect prompt:** Instead of turning Play Protect off mid-install, tap **More details → Install anyway** on the Play Protect dialog, or turn Play Protect off cleanly before starting a fresh install from the **Files** app.
- **Hidden leftover package or signature conflict:** Check **Settings → Apps → See all apps** (and any **Private Space**, **Work Profile**, or **Second User** on your phone) for `VEXA Control`, `com.vexa.control`, or `com.example` and uninstall completely (do not check "Keep app data").
- **ZIP viewer / browser cache failures:** Download **`VEXA-Control-debug.apk`** directly (no ZIP) or extract completely into `Downloads` first and install from Google **Files**.

### Device & OEM Runtime Issues
- **Floating overlay doesn't appear on Xiaomi / Redmi / POCO (MIUI / HyperOS):**
  Open **App Info → Other permissions** and enable **Display pop-up windows while running in the background** in addition to standard **Display over other apps**.
- **Floating service closes after leaving the app (Samsung / OPPO / Realme / Vivo):**
  Set Battery usage for VEXA Control to **Unrestricted** / **Don't optimize**, and ensure **Allow Notifications** is enabled on Android 13+.
- **"No fingerprint enrolled" in Biometric screen:**
  Third-party apps cannot enroll fingerprints directly. Tap **Enroll Fingerprint in Android Settings** to add a fingerprint under **Settings → Security & Privacy**.

---

## Architecture Documentation

See [`SYSTEM_EDITION_ROADMAP.md`](SYSTEM_EDITION_ROADMAP.md) for the technical separation between this standard Android application and a future AOSP/SystemUI Keyguard System Edition.
