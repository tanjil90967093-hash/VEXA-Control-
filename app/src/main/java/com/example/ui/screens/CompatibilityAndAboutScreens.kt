package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.compatibility.DeviceCompatibilityAnalyzer
import com.example.compatibility.DeviceCompatibilityReport
import com.example.ui.components.VexaSectionCard
import com.example.ui.components.VexaStatusPill
import com.example.ui.theme.VexaStatusCaution
import com.example.ui.theme.VexaStatusGranted
import com.example.ui.theme.VexaStatusNeutral

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompatibilityScreen(
    report: DeviceCompatibilityReport?,
    onOpenBatterySettings: () -> Unit
) {
    val data = report ?: return
    val oemChoices = listOf(
        "Current (${data.oemGuidance.manufacturerName})" to data.manufacturer,
        "Xiaomi / Redmi / POCO" to "Xiaomi",
        "Samsung" to "Samsung",
        "OPPO / Realme" to "Realme",
        "Vivo" to "Vivo",
        "Motorola" to "Motorola",
        "Google Pixel" to "Google"
    )
    var selectedManufacturerKey by remember(data.manufacturer) { mutableStateOf(data.manufacturer) }
    val activeGuidance = remember(selectedManufacturerKey, data) {
        if (selectedManufacturerKey == data.manufacturer) {
            data.oemGuidance
        } else {
            DeviceCompatibilityAnalyzer.buildOemGuidance(selectedManufacturerKey, selectedManufacturerKey)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("compatibility_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VexaSectionCard(
                title = "${data.manufacturer} ${data.model}",
                subtitle = data.androidVersionLabel,
                trailing = {
                    VexaStatusPill(
                        label = if (data.isAndroid12OrHigher) "SUPPORTED" else "LEGACY API",
                        color = if (data.isAndroid12OrHigher) VexaStatusGranted else VexaStatusCaution
                    )
                }
            ) {
                CompatSpecRow("OEM Skin Profile", data.oemGuidance.osSkinLabel)
                CompatSpecRow(
                    "Overlay Layer",
                    if (data.sdkInt >= 26) "TYPE_APPLICATION_OVERLAY" else "Legacy TYPE_PHONE"
                )
                CompatSpecRow(
                    "Android 13+ Notification Gate",
                    if (data.isAndroid13NotificationRuntimeRequired) "Enforced (POST_NOTIFICATIONS)" else "Install-time"
                )
                CompatSpecRow(
                    "Android 14+ Special-Use FGS",
                    if (data.isAndroid14SpecialUseFgsRequired) "Active (specialUse)" else "Standard FGS"
                )
                CompatSpecRow(
                    "Battery Optimization Exemption",
                    if (data.isBatteryOptimizationIgnored) "Unrestricted" else "Standard (OS Managed)"
                )
                CompatSpecRow(
                    "Audio Volume Mode",
                    if (data.isVolumeFixed) "Fixed Volume Hardware" else "Variable STREAM_MUSIC"
                )

                OutlinedButton(
                    onClick = onOpenBatterySettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_battery_optimization_button")
                ) {
                    Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Review Battery Optimization Settings")
                }
            }
        }

        item {
            VexaSectionCard(
                title = "Manufacturer Guidance",
                subtitle = "Inspect OEM-specific overlay, background process, and biometric behavior"
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    oemChoices.forEach { (label, key) ->
                        FilterChip(
                            selected = selectedManufacturerKey == key,
                            onClick = { selectedManufacturerKey = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("oem_chip_${key.lowercase()}")
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                Text(
                    text = "${activeGuidance.manufacturerName} (${activeGuidance.osSkinLabel})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(text = "Overlay: ${activeGuidance.overlayBehaviorNote}", style = MaterialTheme.typography.bodySmall)
                Text(text = "Background Service: ${activeGuidance.backgroundServiceNote}", style = MaterialTheme.typography.bodySmall)
                Text(text = "Biometrics: ${activeGuidance.biometricNote}", style = MaterialTheme.typography.bodySmall)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Recommended Setup Steps", style = MaterialTheme.typography.labelLarge)
                    activeGuidance.recommendedSteps.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            VexaSectionCard(
                title = "Android 12–16+ Compatibility Matrix",
                subtitle = "Platform behaviors handled by VEXA Control"
            ) {
                data.supportedAndroidMatrix.forEach { row ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (row.isCurrentDevice) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        },
                        border = if (row.isCurrentDevice) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${row.versionName} (${row.apiRange})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (row.isCurrentDevice) {
                                    VexaStatusPill(label = "THIS DEVICE", color = VexaStatusGranted)
                                }
                            }
                            Text(
                                text = row.keyRequirements,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompatSpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun AboutVexaScreen() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("about_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VexaSectionCard(
                title = "VEXA Control",
                subtitle = "Version ${BuildConfig.VERSION_NAME} • Android Utility",
                trailing = {
                    VexaStatusPill(label = "STANDARD APP", color = VexaStatusGranted)
                }
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_vexa_hero_1797441999832),
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
                Text(
                    text = "VEXA Control provides a customizable floating media volume overlay using WindowManager and AudioManager alongside authentic AndroidX BiometricPrompt verification.",
                    style = MaterialTheme.typography.bodyMedium
                )
                CompatSpecRow("Application ID", BuildConfig.APPLICATION_ID)
                CompatSpecRow("Persistence Engine", "Jetpack DataStore Preferences")
                CompatSpecRow("Service Type", "foregroundServiceType = specialUse")
            }
        }

        item {
            VexaSectionCard(
                title = "Standard App vs. System Edition",
                subtitle = "Clear architectural separation per Android platform security",
                trailing = {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            ) {
                ArchitectureBlock(
                    badge = "PART A • STANDARD ANDROID APP (THIS BUILD)",
                    badgeColor = VexaStatusGranted,
                    bullets = listOf(
                        "In-app fingerprint and device credential verification via BiometricPrompt & BiometricManager.",
                        "Floating media volume controller rendered above apps via TYPE_APPLICATION_OVERLAY.",
                        "Full visual customization persisted locally in DataStore Preferences.",
                        "Zero raw biometric access, zero lock-screen spoofing, zero restricted system permissions."
                    )
                )

                ArchitectureBlock(
                    badge = "PART B • FUTURE VEXA SYSTEM EDITION (AOSP / OEM)",
                    badgeColor = VexaStatusNeutral,
                    bullets = listOf(
                        "Custom Lock Screen UI implemented inside AOSP SystemUI (KeyguardViewMediator / KeyguardSecurityContainer).",
                        "Direct BiometricService & vendor IFingerprint / Biometrics HAL integration for hardware unlock.",
                        "LockSettingsService / Gatekeeper verification for device-wide PIN/password fallback.",
                        "Requires platform certificate signing, /system/priv-app privileged install, or custom ROM integration."
                    )
                )
            }
        }

        item {
            VexaSectionCard(
                title = "Security & Honesty Guarantees",
                trailing = {
                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            ) {
                listOf(
                    "Never stores fingerprint images or raw biometric templates.",
                    "Never simulates or fakes biometric authentication results.",
                    "Never claims to bypass Android lock-screen security or hardware volume limits.",
                    "See SYSTEM_EDITION_ROADMAP.md in the repository for the full AOSP integration specification."
                ).forEach { line ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = VexaStatusGranted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(text = line, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchitectureBlock(
    badge: String,
    badgeColor: androidx.compose.ui.graphics.Color,
    bullets: List<String>
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = badgeColor
            )
            bullets.forEach { bullet ->
                Text(
                    text = "• $bullet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
