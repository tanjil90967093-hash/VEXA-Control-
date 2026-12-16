# VEXA System Edition — Architecture & Integration Roadmap

This document defines the strict technical boundary between **VEXA Control (Standard Android Application)** and a future **VEXA System Edition (AOSP / OEM Privileged Integration)**.

---

## Part A: Standard Android Application (Current Codebase)

The standard Android app runs within Android's public SDK and application sandbox across Android 12 (API 31) through Android 16+ without root, custom ROMs, or OEM system signing.

### Capabilities
1. **In-App Biometric Verification (`androidx.biometric`)**
   - Queries hardware capability and enrollment state via `BiometricManager.canAuthenticate(...)`.
   - Launches the system-rendered `BiometricPrompt` dialog with `BIOMETRIC_STRONG` and optional `DEVICE_CREDENTIAL` fallback.
   - Never accesses raw fingerprint imagery, templates, or sensor HALs.
2. **Floating Media Volume Controller (`WindowManager` + `AudioManager`)**
   - Renders user-customizable controls using `WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY` after explicit user consent (`SYSTEM_ALERT_WINDOW`).
   - Adjusts `AudioManager.STREAM_MUSIC` and respects hardware fixed-volume restrictions (`AudioManager.isVolumeFixed`).
   - Runs in a user-initiated `specialUse` foreground service (`FOREGROUND_SERVICE_SPECIAL_USE`) with persistent status notification.
3. **Local Preferences (`Jetpack DataStore`)**
   - Persists overlay position, size, opacity, colors, shapes, icon style, theme mode, and control toggles locally on device.

### Security & Platform Limits of Standard Apps
- Cannot enroll fingerprints directly into hardware-backed biometric storage (must open `Settings.ACTION_BIOMETRIC_ENROLL`).
- Cannot replace Android's secure Lock Screen (`Keyguard`) or unlock the device cryptographically.
- Cannot intercept hardware power/volume keys globally while the screen is off without system privileges.

---

## Part B: Future VEXA System Edition (AOSP / OEM ROM Integration)

A true lock-screen and system-level biometric edition cannot be shipped as an ordinary Play Store app. It requires source-level integration into **AOSP** or an OEM firmware build.

### 1. AOSP Keyguard & SystemUI Integration
- **Module Target:** `frameworks/base/packages/SystemUI/`
- **Core Classes:**
  - `com.android.systemui.keyguard.KeyguardViewMediator` — coordinates lock/unlock lifecycle with `WindowManagerService`.
  - `com.android.keyguard.KeyguardSecurityContainer` & `KeyguardBouncer` — hosts lock-screen authentication views.
  - `NotificationShadeWindowViewController` — manages lock-screen surface layering (`TYPE_NOTIFICATION_SHADE` / `STATUS_BAR`).
- **Integration Plan:**
  - Implement a custom `KeyguardClockSwitch` / `KeyguardMediaAndVolumePanel` inside SystemUI rather than an overlay window.
  - Route lock-screen volume controls directly through `AudioService` / `VolumeDialogImpl` so lock-screen policies (e.g., disallowing unauthenticated changes when configured by Device Policy) are respected.

### 2. BiometricService & Fingerprint HAL Integration
- **Framework Service:** `frameworks/base/services/core/java/com/android/server/biometrics/BiometricService.java` and `FingerprintService.java`.
- **HAL Layer:** `android.hardware.biometrics.fingerprint.IFingerprint` (AIDL HAL on Android 12–16+) communicating with vendor TEE / TrustZone / Titan M2 / StrongBox secure hardware.
- **Sensor Placement Metadata:** Under-display optical/ultrasonic (`UDFPS`) coordinates (`UdfpsController.kt` in SystemUI) or side-mounted capacitive sensor prompts (`SideFpsController.kt`).
- **Security Requirement:** Only `SystemUI` / `BiometricService` holding `USE_BIOMETRIC_INTERNAL` (`signature|privileged`) may communicate with `AuthService` to unlock Keyguard and release synthetic unlock tokens to `TrustManagerService` / `LockSettingsService`.

### 3. Secure Device Credential Fallback
- **PIN / Pattern / Password Verification:** Handled via `LockPatternUtils` -> `ILockSettings` -> `Gatekeeper` HAL inside TEE.
- Never implemented in app-layer Kotlin code; SystemUI delegates credential verification to `LockSettingsService` to trigger `Keystore` user-auth-bound key unlocking on first unlock (Direct Boot / File-Based Encryption).

### 4. Privileges & Distribution Requirements
| Feature | Standard App (Part A) | System Edition (Part B) |
|---|---|---|
| In-app `BiometricPrompt` | Public SDK (`USE_BIOMETRIC`) | Same + `USE_BIOMETRIC_INTERNAL` |
| Replace Lock Screen (`Keyguard`) | Impossible | Requires `SystemUI` integration & platform key signing |
| Unlock Device / FBE Storage | Impossible | Requires `TrustManagerService` & `LockSettingsService` |
| Enrollment Flow | Redirects to Android Settings | System Settings (`com.android.settings`) + `MANAGE_FINGERPRINT` |
| Install Location | Standard `/data/app/` | `/system_ext/priv-app/VexaSystemUI/` or ROM build |
| Signing | Developer upload key | OEM / AOSP Platform Certificate |
