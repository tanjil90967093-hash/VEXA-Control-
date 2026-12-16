package com.example.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.service.VexaAccessibilityService

enum class PermissionState(val label: String) {
    GRANTED("Granted"),
    DENIED("Denied"),
    NOT_REQUIRED("Not Required")
}

enum class PermissionActionType {
    OVERLAY_SETTINGS,
    REQUEST_NOTIFICATION_RUNTIME,
    NOTIFICATION_SETTINGS,
    ACCESSIBILITY_SETTINGS,
    BIOMETRIC_SETTINGS,
    APP_DETAILS_SETTINGS,
    NONE
}

data class ManagedPermissionItem(
    val id: String,
    val title: String,
    val manifestName: String,
    val state: PermissionState,
    val purpose: String,
    val systemNote: String,
    val actionLabel: String?,
    val actionType: PermissionActionType
)

data class PermissionDashboardSnapshot(
    val items: List<ManagedPermissionItem>,
    val excludedPermissions: List<Pair<String, String>>,
    val overlayGranted: Boolean,
    val accessibilityGranted: Boolean,
    val notificationsReady: Boolean
) {
    val grantedCount: Int get() = items.count { it.state == PermissionState.GRANTED }
    val deniedCount: Int get() = items.count { it.state == PermissionState.DENIED }
    val notRequiredCount: Int get() = items.count { it.state == PermissionState.NOT_REQUIRED }
    val isCoreReady: Boolean get() = overlayGranted
}

object PermissionManager {

    fun inspect(
        context: Context,
        hapticEnabled: Boolean,
        powerButtonEnabled: Boolean = true,
        sensorWakeEnabled: Boolean = false
    ): PermissionDashboardSnapshot {
        val overlayGranted = Settings.canDrawOverlays(context)
        val accessibilityGranted = VexaAccessibilityService.isEnabled(context)

        val notificationState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) PermissionState.GRANTED else PermissionState.DENIED
        } else {
            PermissionState.NOT_REQUIRED
        }

        val fgsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PermissionState.GRANTED
        } else {
            PermissionState.NOT_REQUIRED
        }

        val specialUseState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            PermissionState.GRANTED
        } else {
            PermissionState.NOT_REQUIRED
        }

        val biometricState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PermissionState.GRANTED
        } else {
            PermissionState.NOT_REQUIRED
        }

        val vibrateState = if (hapticEnabled) PermissionState.GRANTED else PermissionState.NOT_REQUIRED

        val accessibilityState = when {
            accessibilityGranted -> PermissionState.GRANTED
            !powerButtonEnabled -> PermissionState.NOT_REQUIRED
            else -> PermissionState.DENIED
        }

        val items = listOf(
            ManagedPermissionItem(
                id = "overlay",
                title = "Display Over Other Apps",
                manifestName = "SYSTEM_ALERT_WINDOW",
                state = if (overlayGranted) PermissionState.GRANTED else PermissionState.DENIED,
                purpose = "Required to render the floating Volume Up, Volume Down, and Power buttons over active apps.",
                systemNote = "Must be approved manually by you inside Android Special App Access settings.",
                actionLabel = if (overlayGranted) "Manage Overlay" else "Grant Overlay",
                actionType = PermissionActionType.OVERLAY_SETTINGS
            ),
            ManagedPermissionItem(
                id = "accessibility",
                title = "Power & Lock Accessibility Action",
                manifestName = "BIND_ACCESSIBILITY_SERVICE",
                state = accessibilityState,
                purpose = "Required ONLY when using the floating Power button to lock the screen or open the system Power Menu without disabling fingerprint unlock.",
                systemNote = "Configured with canRetrieveWindowContent=false. VEXA never reads screen content or keystrokes.",
                actionLabel = if (accessibilityGranted) "Manage Accessibility" else "Enable Power Service",
                actionType = PermissionActionType.ACCESSIBILITY_SETTINGS
            ),
            ManagedPermissionItem(
                id = "notifications",
                title = "Post Notifications",
                manifestName = "POST_NOTIFICATIONS",
                state = notificationState,
                purpose = "Displays the persistent foreground service notification with quick Toggle and Stop Service controls on Android 13+.",
                systemNote = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    "Required on Android 13+ for visible service status notifications."
                } else {
                    "Automatic on Android 12 and earlier; no runtime prompt is required."
                },
                actionLabel = when (notificationState) {
                    PermissionState.DENIED -> "Allow Notifications"
                    PermissionState.GRANTED -> "Notification Settings"
                    PermissionState.NOT_REQUIRED -> "Channel Settings"
                },
                actionType = if (notificationState == PermissionState.DENIED) {
                    PermissionActionType.REQUEST_NOTIFICATION_RUNTIME
                } else {
                    PermissionActionType.NOTIFICATION_SETTINGS
                }
            ),
            ManagedPermissionItem(
                id = "fgs",
                title = "Foreground Service",
                manifestName = "FOREGROUND_SERVICE",
                state = fgsGranted,
                purpose = "Allows the user-started floating controller service to remain active while switching between apps.",
                systemNote = "Install-time permission; only starts when you explicitly tap Start Controller.",
                actionLabel = "App Info",
                actionType = PermissionActionType.APP_DETAILS_SETTINGS
            ),
            ManagedPermissionItem(
                id = "fgs_special_use",
                title = "Special-Use Foreground Service",
                manifestName = "FOREGROUND_SERVICE_SPECIAL_USE",
                state = specialUseState,
                purpose = "Declares the user-initiated floating utility overlay service type required on Android 14 (API 34) and newer.",
                systemNote = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    "Declared in AndroidManifest with PROPERTY_SPECIAL_USE_FGS_SUBTYPE metadata."
                } else {
                    "Only enforced on Android 14+ (API 34+)."
                },
                actionLabel = null,
                actionType = PermissionActionType.NONE
            ),
            ManagedPermissionItem(
                id = "biometric",
                title = "Biometric Authentication",
                manifestName = "USE_BIOMETRIC",
                state = biometricState,
                purpose = "Invokes Android's official BiometricPrompt dialog for hardware-backed fingerprint or device credential verification.",
                systemNote = "VEXA never accesses raw fingerprint imagery. Enrollment is managed in Android Security settings.",
                actionLabel = "Biometric Settings",
                actionType = PermissionActionType.BIOMETRIC_SETTINGS
            ),
            ManagedPermissionItem(
                id = "vibrate",
                title = "Haptic Vibration Feedback",
                manifestName = "VIBRATE",
                state = vibrateState,
                purpose = "Provides subtle tactile confirmation when tapping the floating controller buttons (when Haptic Feedback is enabled).",
                systemNote = if (hapticEnabled) {
                    "Install-time permission actively used for button haptics."
                } else {
                    "Currently disabled in Volume Settings; marked Not Required while off."
                },
                actionLabel = null,
                actionType = PermissionActionType.NONE
            ),
            ManagedPermissionItem(
                id = "wake_lock",
                title = "Screen Wake Lock",
                manifestName = "WAKE_LOCK",
                state = if (sensorWakeEnabled) PermissionState.GRANTED else PermissionState.NOT_REQUIRED,
                purpose = "Used exclusively when Wave-to-Wake or Shake-to-Wake is enabled to turn the screen on from Deep Sleep.",
                systemNote = if (sensorWakeEnabled) {
                    "Install-time permission actively used by Deep Sleep wake gestures."
                } else {
                    "Disabled while Wave/Shake-to-Wake toggles are off."
                },
                actionLabel = null,
                actionType = PermissionActionType.NONE
            )
        )

        val excluded = listOf(
            "Contacts / SMS / Call Logs" to "Never requested — zero personal communication access.",
            "Camera / Microphone / Location" to "Never requested — no sensor surveillance.",
            "Storage / Media Library" to "Never requested — settings use private App DataStore.",
            "Device Administrator" to "Never requested — uses non-destructive Accessibility Lock Screen instead.",
            "QUERY_ALL_PACKAGES / Boot Auto-Start" to "Never requested — respects least-privilege and Android 14+ FGS rules."
        )

        return PermissionDashboardSnapshot(
            items = items,
            excludedPermissions = excluded,
            overlayGranted = overlayGranted,
            accessibilityGranted = accessibilityGranted,
            notificationsReady = notificationState != PermissionState.DENIED
        )
    }

    fun openOverlaySettings(context: Context) {
        val packageIntent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        runCatching {
            context.startActivity(packageIntent)
        }.onFailure {
            openAppDetailsSettings(context)
        }
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            openAppDetailsSettings(context)
        }
    }

    fun openDisplayWakeSettings(context: Context) {
        val intent = Intent(Settings.ACTION_DISPLAY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            openAppDetailsSettings(context)
        }
    }

    fun openNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        runCatching {
            context.startActivity(intent)
        }.onFailure {
            openAppDetailsSettings(context)
        }
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            openAppDetailsSettings(context)
        }
    }
}
