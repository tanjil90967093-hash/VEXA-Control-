package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.biometric.BiometricCapabilityStatus
import com.example.ui.VexaMainUiState
import com.example.ui.components.VexaSectionCard
import com.example.ui.components.VexaStatusPill
import com.example.ui.theme.VexaStatusCaution
import com.example.ui.theme.VexaStatusDenied
import com.example.ui.theme.VexaStatusGranted
import com.example.ui.theme.VexaStatusNeutral
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    uiState: VexaMainUiState,
    onStartFloating: () -> Unit,
    onStopFloating: () -> Unit,
    onToggleVisibility: () -> Unit,
    onLaunchWakePad: () -> Unit,
    onVolumeUp: () -> Unit,
    onVolumeDown: () -> Unit,
    onSetVolume: (Int) -> Unit,
    onNavigateToVolumeSettings: () -> Unit,
    onNavigateToBiometric: () -> Unit,
    onNavigateToPermissions: () -> Unit,
    onNavigateToAppearance: () -> Unit,
    onNavigateToCompatibility: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onDismissBanner: () -> Unit
) {
    val serviceActive = uiState.serviceState.isServiceRunning
    val overlayGranted = uiState.permissions?.overlayGranted == true
    val bioStatus = uiState.biometricCapabilities?.strongBiometricStatus

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            HeroStatusBanner(
                serviceActive = serviceActive,
                overlayGranted = overlayGranted,
                floatingVisible = uiState.settings.floatingVisible
            )
        }

        if (uiState.statusBannerMessage != null || uiState.serviceState.lastError != null) {
            item {
                val message = uiState.serviceState.lastError ?: uiState.statusBannerMessage.orEmpty()
                AnimatedVisibility(visible = message.isNotBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDismissBanner() }
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }

        // Quick Start / Stop Floating Service Card
        item {
            VexaSectionCard(
                title = "Floating Volume Controller",
                subtitle = if (serviceActive) {
                    if (uiState.settings.floatingVisible) "Overlay active above apps" else "Service running (overlay hidden)"
                } else {
                    "Ready to launch over other applications"
                },
                trailing = {
                    VexaStatusPill(
                        label = when {
                            serviceActive && uiState.settings.floatingVisible -> "ACTIVE"
                            serviceActive -> "HIDDEN"
                            else -> "STOPPED"
                        },
                        color = when {
                            serviceActive && uiState.settings.floatingVisible -> VexaStatusGranted
                            serviceActive -> VexaStatusCaution
                            else -> VexaStatusNeutral
                        }
                    )
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!serviceActive) {
                        Button(
                            onClick = onStartFloating,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("start_floating_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (overlayGranted) "Start Controller" else "Grant & Start")
                        }
                    } else {
                        Button(
                            onClick = onStopFloating,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VexaStatusDenied,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("stop_floating_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Stop Service")
                        }
                    }

                    FilledTonalButton(
                        onClick = onToggleVisibility,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("toggle_visibility_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.settings.floatingVisible) {
                                Icons.Rounded.VisibilityOff
                            } else {
                                Icons.Rounded.Visibility
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (uiState.settings.floatingVisible) "Hide" else "Show")
                    }
                }

                OutlinedButton(
                    onClick = onLaunchWakePad,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("home_launch_wake_pad_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Launch AOD Fingerprint Wake Orb")
                }
            }
        }

        // Live AudioManager Volume Telemetry Card
        item {
            val vol = uiState.volumeState
            VexaSectionCard(
                title = "Media Audio Stream",
                subtitle = if (vol.isVolumeFixed) {
                    "Hardware reports fixed-volume output"
                } else {
                    "Android AudioManager STREAM_MUSIC"
                },
                trailing = {
                    Text(
                        text = "${vol.percentage}%",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onVolumeDown,
                        modifier = Modifier.testTag("home_volume_down_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeDown,
                            contentDescription = stringResource(R.string.cd_volume_down),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Slider(
                        value = vol.current.toFloat(),
                        onValueChange = { onSetVolume(it.roundToInt()) },
                        valueRange = vol.min.toFloat()..vol.max.coerceAtLeast(1).toFloat(),
                        enabled = !vol.isVolumeFixed,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_volume_slider")
                    )

                    IconButton(
                        onClick = onVolumeUp,
                        modifier = Modifier.testTag("home_volume_up_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.cd_volume_up),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Step ${vol.current} / ${vol.max}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Size ${uiState.settings.buttonSizeDp}dp • ${(uiState.settings.opacity * 100).roundToInt()}% alpha",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Permission & Biometric Summary Row
        item {
            val perms = uiState.permissions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatusTileCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Security,
                    title = "Permissions",
                    statusText = if (perms?.overlayGranted == true) {
                        "${perms.grantedCount} Granted"
                    } else {
                        "Overlay Needed"
                    },
                    statusColor = if (perms?.overlayGranted == true) VexaStatusGranted else VexaStatusCaution,
                    onClick = onNavigateToPermissions,
                    testTag = "home_permissions_card"
                )

                val bioReady = bioStatus == BiometricCapabilityStatus.READY
                StatusTileCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Fingerprint,
                    title = "Biometrics",
                    statusText = when (bioStatus) {
                        BiometricCapabilityStatus.READY -> "Enrolled"
                        BiometricCapabilityStatus.NONE_ENROLLED -> "Not Enrolled"
                        BiometricCapabilityStatus.NO_HARDWARE -> "No Sensor"
                        else -> "Check Status"
                    },
                    statusColor = when (bioStatus) {
                        BiometricCapabilityStatus.READY -> VexaStatusGranted
                        BiometricCapabilityStatus.NONE_ENROLLED -> VexaStatusCaution
                        else -> VexaStatusNeutral
                    },
                    onClick = onNavigateToBiometric,
                    testTag = "home_biometric_card"
                )
            }
        }

        // Navigation Shortcut Modules
        item {
            VexaSectionCard(
                title = "Control Modules",
                subtitle = "Configure floating behavior, appearance, and OEM compatibility"
            ) {
                QuickModuleRow(
                    icon = Icons.Rounded.Tune,
                    title = "Floating Volume Settings",
                    subtitle = "Drag coordinates, position presets, individual buttons",
                    onClick = onNavigateToVolumeSettings,
                    testTag = "module_volume_settings"
                )
                QuickModuleRow(
                    icon = Icons.Rounded.Palette,
                    title = "Appearance Studio",
                    subtitle = "Light/Dark/Auto theme, colors, shapes, opacity & icons",
                    onClick = onNavigateToAppearance,
                    testTag = "module_appearance"
                )
                QuickModuleRow(
                    icon = Icons.Rounded.Devices,
                    title = "System Compatibility",
                    subtitle = "${uiState.compatibilityReport?.oemGuidance?.manufacturerName ?: "Android"} • Android 12–16+ diagnostics",
                    onClick = onNavigateToCompatibility,
                    testTag = "module_compatibility"
                )
                QuickModuleRow(
                    icon = Icons.Rounded.Info,
                    title = "About VEXA & System Edition",
                    subtitle = "Security guarantees & AOSP Keyguard architecture",
                    onClick = onNavigateToAbout,
                    testTag = "module_about"
                )
            }
        }
    }
}

@Composable
private fun HeroStatusBanner(
    serviceActive: Boolean,
    overlayGranted: Boolean,
    floatingVisible: Boolean
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_vexa_hero_1797441999832),
                contentDescription = stringResource(R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xCC0A0D12),
                                Color(0x990A0D12),
                                Color(0xEE0A0D12)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VexaStatusPill(
                        label = if (serviceActive) "SERVICE ONLINE" else "SYSTEM STANDBY",
                        color = if (serviceActive) VexaStatusGranted else Color(0xFF00E5C3)
                    )
                    Text(
                        text = if (overlayGranted) "OVERLAY READY" else "SETUP NEEDED",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (overlayGranted) Color(0xFF94A3B8) else VexaStatusCaution
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "VEXA Control",
                        style = MaterialTheme.typography.displaySmall,
                        color = Color(0xFFF8FAFC)
                    )
                    Text(
                        text = if (serviceActive && !floatingVisible) {
                            "Floating controller is running in hidden mode."
                        } else {
                            "Floating media audio overlay & Android BiometricPrompt hub."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusTileCard(
    icon: ImageVector,
    title: String,
    statusText: String,
    statusColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = modifier.testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = statusColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor
                )
            }
        }
    }
}

@Composable
private fun QuickModuleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
