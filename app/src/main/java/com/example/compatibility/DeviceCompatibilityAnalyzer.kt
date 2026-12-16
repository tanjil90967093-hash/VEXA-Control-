package com.example.compatibility

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import androidx.biometric.BiometricManager

data class OemGuidance(
    val manufacturerName: String,
    val osSkinLabel: String,
    val overlayBehaviorNote: String,
    val backgroundServiceNote: String,
    val biometricNote: String,
    val recommendedSteps: List<String>
)

data class DeviceCompatibilityReport(
    val manufacturer: String,
    val brand: String,
    val model: String,
    val androidVersionLabel: String,
    val sdkInt: Int,
    val isAndroid12OrHigher: Boolean,
    val isAndroid13NotificationRuntimeRequired: Boolean,
    val isAndroid14SpecialUseFgsRequired: Boolean,
    val isBatteryOptimizationIgnored: Boolean,
    val isVolumeFixed: Boolean,
    val hasStrongBiometricHardware: Boolean,
    val oemGuidance: OemGuidance,
    val supportedAndroidMatrix: List<AndroidVersionRow>
)

data class AndroidVersionRow(
    val versionName: String,
    val apiRange: String,
    val keyRequirements: String,
    val isCurrentDevice: Boolean
)

object DeviceCompatibilityAnalyzer {

    fun analyze(context: Context): DeviceCompatibilityReport {
        val manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { "Unknown" }
        val brand = Build.BRAND.orEmpty().ifBlank { manufacturer }
        val model = Build.MODEL.orEmpty().ifBlank { "Android Device" }
        val sdkInt = Build.VERSION.SDK_INT
        val release = Build.VERSION.RELEASE.orEmpty().ifBlank { sdkInt.toString() }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoringBatteryOpt = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val isVolumeFixed = audioManager?.isVolumeFixed == true

        val biometricManager = BiometricManager.from(context)
        val bioStatus = biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        val hasStrongBiometric = bioStatus != BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE &&
            bioStatus != BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE

        val matrix = listOf(
            AndroidVersionRow(
                versionName = "Android 12 / 12L",
                apiRange = "API 31–32",
                keyRequirements = "Foreground service launch restrictions from background; TYPE_APPLICATION_OVERLAY; BiometricPrompt.",
                isCurrentDevice = sdkInt in 31..32
            ),
            AndroidVersionRow(
                versionName = "Android 13",
                apiRange = "API 33",
                keyRequirements = "POST_NOTIFICATIONS runtime permission required to display the active service notification.",
                isCurrentDevice = sdkInt == 33
            ),
            AndroidVersionRow(
                versionName = "Android 14",
                apiRange = "API 34",
                keyRequirements = "FOREGROUND_SERVICE_SPECIAL_USE declaration + PROPERTY_SPECIAL_USE_FGS_SUBTYPE manifest metadata.",
                isCurrentDevice = sdkInt == 34
            ),
            AndroidVersionRow(
                versionName = "Android 15",
                apiRange = "API 35",
                keyRequirements = "Edge-to-edge enforcement, Foreground Service boot/timeout hardening, BiometricPrompt updates.",
                isCurrentDevice = sdkInt == 35
            ),
            AndroidVersionRow(
                versionName = "Android 16+",
                apiRange = "API 36+",
                keyRequirements = "Predictive back, adaptive window insets, strict foreground service lifecycle and overlay validation.",
                isCurrentDevice = sdkInt >= 36
            )
        )

        return DeviceCompatibilityReport(
            manufacturer = manufacturer,
            brand = brand,
            model = model,
            androidVersionLabel = "Android $release (API $sdkInt)",
            sdkInt = sdkInt,
            isAndroid12OrHigher = sdkInt >= Build.VERSION_CODES.S,
            isAndroid13NotificationRuntimeRequired = sdkInt >= Build.VERSION_CODES.TIRAMISU,
            isAndroid14SpecialUseFgsRequired = sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            isBatteryOptimizationIgnored = ignoringBatteryOpt,
            isVolumeFixed = isVolumeFixed,
            hasStrongBiometricHardware = hasStrongBiometric,
            oemGuidance = buildOemGuidance(manufacturer, brand),
            supportedAndroidMatrix = matrix
        )
    }

    fun buildOemGuidance(manufacturer: String, brand: String): OemGuidance {
        val key = "${manufacturer.lowercase()} ${brand.lowercase()}"
        return when {
            key.contains("xiaomi") || key.contains("redmi") || key.contains("poco") -> OemGuidance(
                manufacturerName = "Xiaomi / Redmi / POCO",
                osSkinLabel = "HyperOS / MIUI",
                overlayBehaviorNote = "MIUI/HyperOS enforces an extra 'Display pop-up windows while running in the background' toggle beyond standard SYSTEM_ALERT_WINDOW.",
                backgroundServiceNote = "Aggressive memory killer may terminate foreground services if Battery Saver is set to 'MIUI Battery Saver'.",
                biometricNote = "Optical/side-mounted fingerprint sensors use standard Class 3 BiometricPrompt; lock-screen unlocking remains managed solely by MIUI SystemUI.",
                recommendedSteps = listOf(
                    "Enable 'Display over other apps' in VEXA Access Center.",
                    "Open App Info > Other permissions > allow 'Display pop-up windows while running in the background'.",
                    "Set Battery saver to 'No restrictions' if the floating bar stops after screen-off."
                )
            )
            key.contains("samsung") -> OemGuidance(
                manufacturerName = "Samsung",
                osSkinLabel = "One UI",
                overlayBehaviorNote = "One UI supports TYPE_APPLICATION_OVERLAY cleanly, though Edge Panels or Game Booster may temporarily hide overlays in fullscreen games.",
                backgroundServiceNote = "Ensure VEXA Control is not placed in 'Sleeping apps' or 'Deep sleeping apps' under Device Care.",
                biometricNote = "Ultrasonic and optical Galaxy sensors support BIOMETRIC_STRONG via BiometricPrompt with Knox-backed Keystore.",
                recommendedSteps = listOf(
                    "Grant 'Appear on top' in Settings > Apps > VEXA Control.",
                    "In Battery settings, select 'Unrestricted' if One UI puts the service to sleep.",
                    "Verify Game Booster 'Block touch' settings if using the overlay during games."
                )
            )
            key.contains("realme") || key.contains("oppo") || key.contains("oneplus") -> OemGuidance(
                manufacturerName = "OPPO / Realme / OnePlus",
                osSkinLabel = "ColorOS / Realme UI / OxygenOS",
                overlayBehaviorNote = "ColorOS-derived ROMs allow standard overlays once granted, though floating window limits may hide overlays in split-screen.",
                backgroundServiceNote = "Background freeze ('Auto-optimize') can pause foreground services shortly after swiping the app from Recents.",
                biometricNote = "In-display optical sensors follow Android BiometricPrompt standards; face unlock is typically Class 1/2 (WEAK) and excluded from BIOMETRIC_STRONG.",
                recommendedSteps = listOf(
                    "Allow 'Display over other apps' for VEXA Control.",
                    "Under Battery usage, allow 'Foreground activity' and 'Background activity'.",
                    "Optional: Lock VEXA Control in the Recents switcher if killed on swipe."
                )
            )
            key.contains("vivo") || key.contains("iqoo") -> OemGuidance(
                manufacturerName = "Vivo / iQOO",
                osSkinLabel = "Funtouch OS / OriginOS",
                overlayBehaviorNote = "Funtouch/OriginOS requires explicit Floating Window permission inside iManager or App Info > Permissions.",
                backgroundServiceNote = "High background power consumption alerts may prompt users to restrict services; set Battery to Unrestricted.",
                biometricNote = "Supports BiometricPrompt BIOMETRIC_STRONG for fingerprint; device unlock stays exclusively with System Keyguard.",
                recommendedSteps = listOf(
                    "Enable 'Floating window' / 'Display over other apps' in App Info.",
                    "Set Background power consumption management to 'Don't restrict'.",
                    "Allow notifications so the foreground service stays visible."
                )
            )
            key.contains("motorola") -> OemGuidance(
                manufacturerName = "Motorola",
                osSkinLabel = "MyUX / Hello UI",
                overlayBehaviorNote = "Near-stock AOSP overlay behavior; TYPE_APPLICATION_OVERLAY works reliably across apps.",
                backgroundServiceNote = "Adaptive Battery and Moto Gametime can pause background utilities unless excluded.",
                biometricNote = "Side-mounted/under-display fingerprint sensors follow standard AOSP BiometricPrompt.",
                recommendedSteps = listOf(
                    "Grant 'Display over other apps' and notification permissions.",
                    "Set Battery usage to 'Unrestricted' for continuous floating sessions."
                )
            )
            key.contains("google") || key.contains("pixel") -> OemGuidance(
                manufacturerName = "Google Pixel",
                osSkinLabel = "Pixel Experience / AOSP",
                overlayBehaviorNote = "Reference Android behavior for SYSTEM_ALERT_WINDOW and window insets across Android 12–16.",
                backgroundServiceNote = "Standard Android 14+ specialUse foreground service lifecycle applies cleanly without OEM task-killer interference.",
                biometricNote = "Pixel Titan M2 / StrongBox hardware supports BIOMETRIC_STRONG on Class 3 sensors.",
                recommendedSteps = listOf(
                    "Grant 'Display over other apps' in VEXA Access Center.",
                    "Allow Notifications on Android 13+ so the active status notification displays."
                )
            )
            else -> OemGuidance(
                manufacturerName = manufacturer,
                osSkinLabel = "Android $manufacturer",
                overlayBehaviorNote = "Uses standard Android SYSTEM_ALERT_WINDOW (TYPE_APPLICATION_OVERLAY) window layer.",
                backgroundServiceNote = "Some OEMs restrict background services under Battery Optimization; keep foreground notification enabled.",
                biometricNote = "Uses AndroidX BiometricPrompt (BIOMETRIC_STRONG + DEVICE_CREDENTIAL fallback where supported).",
                recommendedSteps = listOf(
                    "Grant 'Display over other apps' permission.",
                    "Allow Notifications on Android 13+.",
                    "Disable aggressive battery restriction for VEXA Control if the overlay is closed by the OS."
                )
            )
        }
    }
}
