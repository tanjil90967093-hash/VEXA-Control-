package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.biometric.BiometricAuthResult
import com.example.biometric.BiometricCapabilities
import com.example.biometric.BiometricCapabilityStatus
import com.example.ui.components.VexaSectionCard
import com.example.ui.components.VexaStatusPill
import com.example.ui.components.VexaToggleRow
import com.example.ui.theme.VexaStatusCaution
import com.example.ui.theme.VexaStatusDenied
import com.example.ui.theme.VexaStatusGranted
import com.example.ui.theme.VexaStatusNeutral
import java.text.DateFormat
import java.util.Date

@Composable
fun BiometricScreen(
    capabilities: BiometricCapabilities?,
    authResult: BiometricAuthResult,
    allowDeviceCredentialFallback: Boolean,
    onToggleCredentialFallback: (Boolean) -> Unit,
    onLaunchBiometricPrompt: () -> Unit,
    onOpenEnrollSettings: () -> Unit,
    onResetResult: () -> Unit
) {
    val canLaunch = capabilities?.strongBiometricStatus == BiometricCapabilityStatus.READY ||
        (allowDeviceCredentialFallback && capabilities?.supportsDeviceCredentialFallback == true)

    val statusColor = when (authResult) {
        is BiometricAuthResult.Succeeded -> VexaStatusGranted
        is BiometricAuthResult.FailedAttempt,
        is BiometricAuthResult.Cancelled,
        is BiometricAuthResult.NotEnrolled -> VexaStatusCaution
        is BiometricAuthResult.Lockout,
        is BiometricAuthResult.Error -> VexaStatusDenied
        BiometricAuthResult.Authenticating -> MaterialTheme.colorScheme.primary
        BiometricAuthResult.Idle -> MaterialTheme.colorScheme.primary
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("biometric_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Biometric Scanner Visual & Launch Card
        item {
            VexaSectionCard(
                title = "Android Biometric Authentication",
                subtitle = "Genuine hardware verification via AndroidX BiometricPrompt",
                trailing = {
                    VexaStatusPill(
                        label = when (capabilities?.strongBiometricStatus) {
                            BiometricCapabilityStatus.READY -> "READY"
                            BiometricCapabilityStatus.NONE_ENROLLED -> "UNENROLLED"
                            BiometricCapabilityStatus.NO_HARDWARE -> "NO SENSOR"
                            else -> "CHECK"
                        },
                        color = when (capabilities?.strongBiometricStatus) {
                            BiometricCapabilityStatus.READY -> VexaStatusGranted
                            BiometricCapabilityStatus.NONE_ENROLLED -> VexaStatusCaution
                            else -> VexaStatusNeutral
                        }
                    )
                }
            ) {
                BiometricPulseScanner(
                    accentColor = statusColor,
                    isSuccess = authResult is BiometricAuthResult.Succeeded,
                    isError = authResult is BiometricAuthResult.Lockout || authResult is BiometricAuthResult.Error
                )

                Text(
                    text = capabilities?.statusSummary ?: "Inspecting biometric hardware...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = onLaunchBiometricPrompt,
                    enabled = canLaunch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("launch_biometric_prompt_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Authenticate with Android BiometricPrompt")
                }

                if (capabilities?.hasEnrolledBiometrics != true) {
                    OutlinedButton(
                        onClick = onOpenEnrollSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_biometric_enroll_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Enroll Fingerprint in Android Settings")
                    }
                }
            }
        }

        // Verification Result State Card
        item {
            BiometricResultCard(
                result = authResult,
                onReset = onResetResult,
                onOpenSettings = onOpenEnrollSettings
            )
        }

        // Hardware Capabilities & Fallback Controls
        item {
            VexaSectionCard(
                title = "Hardware & Policy Diagnostics",
                subtitle = "Real BiometricManager query results"
            ) {
                DiagnosticRow(
                    label = "Biometric Sensor Hardware",
                    value = if (capabilities?.hasHardware == true) "Detected" else "Not Detected",
                    valueColor = if (capabilities?.hasHardware == true) VexaStatusGranted else VexaStatusNeutral
                )
                DiagnosticRow(
                    label = "Enrolled Fingerprints / Biometrics",
                    value = if (capabilities?.hasEnrolledBiometrics == true) "Enrolled" else "None Enrolled",
                    valueColor = if (capabilities?.hasEnrolledBiometrics == true) VexaStatusGranted else VexaStatusCaution
                )
                DiagnosticRow(
                    label = "Device Credential Fallback",
                    value = if (capabilities?.supportsDeviceCredentialFallback == true) "PIN / Pattern / Password Ready" else "Unavailable",
                    valueColor = if (capabilities?.supportsDeviceCredentialFallback == true) VexaStatusGranted else VexaStatusNeutral
                )

                VexaToggleRow(
                    title = "Allow Device Credential Fallback",
                    description = "Permits PIN, pattern, or password fallback inside BiometricPrompt when supported by Android.",
                    checked = allowDeviceCredentialFallback,
                    onCheckedChange = onToggleCredentialFallback,
                    testTag = "toggle_device_credential_fallback"
                )
            }
        }

        // Security Architecture Transparency Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Android Security Boundary",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Standard Android apps cannot enroll raw fingerprints, scan prints on a screen without dedicated biometric hardware, or replace the system lock screen (Keyguard) even if every permission is granted. On custom ROMs where the fingerprint sensor fails, fixing unlock requires a ROM/Vendor Fingerprint HAL patch or SystemUI integration (see About VEXA > System Edition). VEXA strictly uses official BiometricPrompt and supports Device Credential (PIN/Pattern/Password) fallback when hardware is unavailable.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun BiometricPulseScanner(
    accentColor: Color,
    isSuccess: Boolean,
    isError: Boolean
) {
    val infiniteTransition = rememberInfiniteTransition(label = "bio_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(132.dp)) {
            val baseRadius = size.minDimension / 2f
            drawCircle(
                color = accentColor.copy(alpha = 0.14f),
                radius = baseRadius * pulse
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.35f),
                radius = baseRadius * 0.76f,
                style = Stroke(width = 3f)
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.7f),
                radius = baseRadius * 0.54f,
                style = Stroke(width = 2f)
            )
        }

        Icon(
            imageVector = when {
                isSuccess -> Icons.Rounded.CheckCircle
                isError -> Icons.Rounded.ErrorOutline
                else -> Icons.Rounded.Fingerprint
            },
            contentDescription = "Biometric verification emblem",
            tint = accentColor,
            modifier = Modifier.size(48.dp)
        )
    }
}

@Composable
private fun BiometricResultCard(
    result: BiometricAuthResult,
    onReset: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val (title, detail, color) = when (result) {
        BiometricAuthResult.Idle -> Triple(
            "Awaiting Verification",
            "Tap Authenticate above to invoke the genuine system BiometricPrompt dialog.",
            VexaStatusNeutral
        )
        BiometricAuthResult.Authenticating -> Triple(
            "System Prompt Active",
            "Waiting for Android BiometricPrompt confirmation...",
            MaterialTheme.colorScheme.primary
        )
        is BiometricAuthResult.Succeeded -> {
            val timeStr = DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(result.timestampMillis))
            Triple(
                "Authentication Verified",
                "${result.authenticationType} confirmed at $timeStr.",
                VexaStatusGranted
            )
        }
        is BiometricAuthResult.FailedAttempt -> Triple(
            "Biometric Not Recognized",
            "Failed attempt #${result.attemptCount}. Try again with an enrolled finger or fallback.",
            VexaStatusCaution
        )
        is BiometricAuthResult.Cancelled -> Triple(
            "Prompt Cancelled",
            result.reason,
            VexaStatusCaution
        )
        is BiometricAuthResult.Lockout -> Triple(
            if (result.isPermanent) "Biometric Permanently Locked" else "Temporary Sensor Lockout",
            if (result.isPermanent) {
                "${result.message}. Unlock your device with your screen lock PIN/password to re-enable biometrics."
            } else {
                "${result.message}. Wait 30 seconds or use Device Credential fallback."
            },
            VexaStatusDenied
        )
        BiometricAuthResult.NotEnrolled -> Triple(
            "No Fingerprint Enrolled",
            "Open Android Settings > Security & Privacy to enroll a fingerprint first.",
            VexaStatusCaution
        )
        is BiometricAuthResult.Error -> Triple(
            "Authentication Error (${result.errorCode})",
            result.message,
            VexaStatusDenied
        )
    }

    VexaSectionCard(
        title = title,
        subtitle = detail,
        trailing = {
            VexaStatusPill(
                label = when (result) {
                    is BiometricAuthResult.Succeeded -> "VERIFIED"
                    is BiometricAuthResult.Lockout, is BiometricAuthResult.Error -> "BLOCKED"
                    BiometricAuthResult.Idle -> "IDLE"
                    else -> "NOTICE"
                },
                color = color
            )
        }
    ) {
        if (result == BiometricAuthResult.NotEnrolled) {
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("biometric_result_enroll_button")
            ) {
                Text("Go to Fingerprint Enrollment")
            }
        } else if (result != BiometricAuthResult.Idle && result != BiometricAuthResult.Authenticating) {
            OutlinedButton(
                onClick = onReset,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("biometric_reset_result_button")
            ) {
                Text("Clear Verification Status")
            }
        }
    }
}

@Composable
private fun DiagnosticRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = valueColor
        )
    }
}
