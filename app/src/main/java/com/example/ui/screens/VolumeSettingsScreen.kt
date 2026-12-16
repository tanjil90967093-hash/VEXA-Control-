package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.OverlayPositionPreset
import com.example.data.PowerActionMode
import com.example.ui.VexaMainUiState
import com.example.ui.components.LiveOverlayPreview
import com.example.ui.components.VexaSectionCard
import com.example.ui.components.VexaStatusPill
import com.example.ui.components.VexaToggleRow
import com.example.ui.theme.VexaStatusCaution
import com.example.ui.theme.VexaStatusDenied
import com.example.ui.theme.VexaStatusGranted
import com.example.ui.theme.VexaStatusNeutral
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VolumeSettingsScreen(
    uiState: VexaMainUiState,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
    onToggleVisible: () -> Unit,
    onTestVolumeUp: () -> Unit,
    onTestVolumeDown: () -> Unit,
    onTestMute: () -> Unit,
    onTestPowerAction: () -> Unit,
    onTestPowerLock: () -> Unit,
    onLaunchWakePad: () -> Unit,
    onOpenPowerMenu: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit,
    onOpenDisplayWakeSettings: () -> Unit,
    onPositionPresetSelected: (OverlayPositionPreset) -> Unit,
    onVolumeUpEnabledChange: (Boolean) -> Unit,
    onVolumeDownEnabledChange: (Boolean) -> Unit,
    onMuteButtonEnabledChange: (Boolean) -> Unit,
    onPowerButtonEnabledChange: (Boolean) -> Unit,
    onPowerActionModeChange: (PowerActionMode) -> Unit,
    onWakeOrbPositionChange: (Int) -> Unit,
    onWakeOrbSizeChange: (Int) -> Unit,
    onRequireBiometricOnWakeOrbChange: (Boolean) -> Unit,
    onWaveToWakeChange: (Boolean) -> Unit,
    onLiftShakeToWakeChange: (Boolean) -> Unit,
    onAutoDockToEdgeChange: (Boolean) -> Unit,
    onSnapToEdgeChange: (Boolean) -> Unit,
    onShowSystemUiChange: (Boolean) -> Unit,
    onHapticChange: (Boolean) -> Unit,
    onButtonSizeChange: (Int) -> Unit,
    onOpacityChange: (Float) -> Unit
) {
    val settings = uiState.settings
    val serviceRunning = uiState.serviceState.isServiceRunning

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("volume_settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LiveOverlayPreview(
                settings = settings,
                volumePercent = uiState.volumeState.percentage,
                isMuted = uiState.volumeState.isMuted,
                onTestVolumeUp = onTestVolumeUp,
                onTestVolumeDown = onTestVolumeDown,
                onTestMute = onTestMute,
                onTestPower = onTestPowerAction
            )
        }

        item {
            VexaSectionCard(
                title = "Overlay Service Control",
                subtitle = "Drag the floating controller directly over any app using its top grip bar.",
                trailing = {
                    VexaStatusPill(
                        label = if (serviceRunning) "RUNNING" else "STOPPED",
                        color = if (serviceRunning) VexaStatusGranted else VexaStatusNeutral
                    )
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onStartService,
                        enabled = !serviceRunning,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("volume_start_service_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start Overlay")
                    }

                    Button(
                        onClick = onStopService,
                        enabled = serviceRunning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VexaStatusDenied,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("volume_stop_service_button")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Stop Service")
                    }
                }

                OutlinedButton(
                    onClick = onToggleVisible,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("volume_toggle_visible_button")
                ) {
                    Icon(
                        imageVector = if (settings.floatingVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (settings.floatingVisible) "Hide Floating Controller" else "Show Floating Controller")
                }
            }
        }

        item {
            VexaSectionCard(
                title = "Active Controls & Audio Behavior",
                subtitle = "VEXA adjusts STREAM_MUSIC via AudioManager and respects device hardware limits."
            ) {
                VexaToggleRow(
                    title = "Enable Volume Up Button",
                    description = "Display the raise-media-volume button on the floating controller.",
                    checked = settings.volumeUpEnabled,
                    onCheckedChange = onVolumeUpEnabledChange,
                    testTag = "toggle_volume_up"
                )
                VexaToggleRow(
                    title = "Enable Volume Down Button",
                    description = "Display the lower-media-volume button on the floating controller.",
                    checked = settings.volumeDownEnabled,
                    onCheckedChange = onVolumeDownEnabledChange,
                    testTag = "toggle_volume_down"
                )
                VexaToggleRow(
                    title = "Enable Standalone Floating Power Orb",
                    description = "Adds a separate circular Power Orb you can drag anywhere independently from Volume.",
                    checked = settings.powerButtonEnabled,
                    onCheckedChange = onPowerButtonEnabledChange,
                    testTag = "toggle_power_button"
                )
                VexaToggleRow(
                    title = "Enable Quick Mute Button",
                    description = "Adds a one-tap Mute / Unmute toggle inside the floating Volume dock.",
                    checked = settings.muteButtonEnabled,
                    onCheckedChange = onMuteButtonEnabledChange,
                    testTag = "toggle_mute_button"
                )
                VexaToggleRow(
                    title = "Auto-Tuck to Screen Edge (Idle)",
                    description = "Slides Volume & Power into the nearest display edge after ~3s idle; tap the edge tab to pop back out.",
                    checked = settings.autoDockToEdge,
                    onCheckedChange = onAutoDockToEdgeChange,
                    testTag = "toggle_auto_dock_to_edge"
                )
                VexaToggleRow(
                    title = "Snap to Edge Immediately on Drop",
                    description = "Snaps dragged widgets to the nearest left or right margin right when released.",
                    checked = settings.snapToEdge,
                    onCheckedChange = onSnapToEdgeChange,
                    testTag = "toggle_snap_to_edge"
                )
                VexaToggleRow(
                    title = "Show Android Volume Slider UI",
                    description = "Triggers AudioManager.FLAG_SHOW_UI feedback when buttons are pressed.",
                    checked = settings.showSystemVolumeUi,
                    onCheckedChange = onShowSystemUiChange,
                    testTag = "toggle_system_volume_ui"
                )
                VexaToggleRow(
                    title = "Haptic Vibration Feedback",
                    description = "Delivers a crisp click pulse when adjusting volume.",
                    checked = settings.hapticFeedbackEnabled,
                    onCheckedChange = onHapticChange,
                    testTag = "toggle_haptic_feedback"
                )
            }
        }

        item {
            val accessibilityReady = uiState.permissions?.accessibilityGranted == true
            VexaSectionCard(
                title = "Power Button & Lockscreen Wake Orb",
                subtitle = "Android prevents apps from drawing over hardware-off screens. Use AOD Wake Orb for an in-display fingerprint-style tap-to-light orb, or pair Deep Sleep Lock with sensor wake gestures.",
                trailing = {
                    VexaStatusPill(
                        label = settings.powerActionMode.label.uppercase(),
                        color = if (settings.powerActionMode == PowerActionMode.WAKE_ORB) VexaStatusGranted else VexaStatusCaution
                    )
                }
            ) {
                Text(
                    text = "Floating Power Button Tap Action",
                    style = MaterialTheme.typography.titleSmall
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PowerActionMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.powerActionMode == mode,
                            onClick = { onPowerActionModeChange(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("power_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                Button(
                    onClick = onLaunchWakePad,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("launch_wake_pad_button")
                ) {
                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open AOD Fingerprint Power Orb Now")
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Fingerprint Orb Height", style = MaterialTheme.typography.titleSmall)
                        Text("${settings.wakeOrbPositionPercent}% down", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = settings.wakeOrbPositionPercent.toFloat(),
                        onValueChange = { onWakeOrbPositionChange(it.roundToInt()) },
                        valueRange = 65f..90f,
                        modifier = Modifier.testTag("wake_orb_position_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Fingerprint Orb Size", style = MaterialTheme.typography.titleSmall)
                        Text("${settings.wakeOrbSizeDp} dp", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = settings.wakeOrbSizeDp.toFloat(),
                        onValueChange = { onWakeOrbSizeChange(it.roundToInt()) },
                        valueRange = 56f..96f,
                        modifier = Modifier.testTag("wake_orb_size_slider")
                    )
                }

                VexaToggleRow(
                    title = "Verify Biometric / PIN on Orb Tap",
                    description = "Prompts Android BiometricPrompt before closing the black Wake Orb pad.",
                    checked = settings.requireBiometricOnWakeOrb,
                    onCheckedChange = onRequireBiometricOnWakeOrbChange,
                    testTag = "toggle_wake_orb_biometric"
                )

                VexaToggleRow(
                    title = "Wave Proximity to Wake (Screen Off)",
                    description = "When hardware screen is off, pass your hand over the top sensor to wake the display.",
                    checked = settings.waveToWakeEnabled,
                    onCheckedChange = onWaveToWakeChange,
                    testTag = "toggle_wave_to_wake"
                )

                VexaToggleRow(
                    title = "Double-Shake to Wake (Screen Off)",
                    description = "When hardware screen is off, briskly shake the phone twice to turn on the screen.",
                    checked = settings.liftShakeToWakeEnabled,
                    onCheckedChange = onLiftShakeToWakeChange,
                    testTag = "toggle_shake_to_wake"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onTestPowerLock,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_power_lock_button")
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Deep Sleep")
                    }
                    OutlinedButton(
                        onClick = onOpenPowerMenu,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_power_menu_button")
                    ) {
                        Text("Power Menu")
                    }
                }

                if (!accessibilityReady) {
                    Text(
                        text = "Seeing 'Restricted setting' when enabling VEXA Power & Lock Action? Open App Info below → tap top-right ⋮ menu → 'Allow restricted settings' → return to Accessibility.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VexaStatusCaution
                    )
                    OutlinedButton(
                        onClick = onOpenAppDetailsSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("volume_open_restricted_app_info_button")
                    ) {
                        Text("Step 1: Open App Info (Allow Restricted Settings)")
                    }
                    OutlinedButton(
                        onClick = onOpenAccessibilitySettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_accessibility_setup_button")
                    ) {
                        Text("Step 2: Enable 'VEXA Power & Lock Action'")
                    }
                }

                OutlinedButton(
                    onClick = onOpenDisplayWakeSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_display_wake_settings_button")
                ) {
                    Icon(Icons.Rounded.BrightnessHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Display Settings (Double-Tap / Lift to Wake)")
                }
            }
        }

        item {
            val powerPosLabel = if (settings.powerOverlayX >= 0 && settings.powerOverlayY >= 0) {
                "Power Orb: X=${settings.powerOverlayX}px, Y=${settings.powerOverlayY}px"
            } else {
                "Power Orb: Auto Edge"
            }
            VexaSectionCard(
                title = "Floating Position",
                subtitle = "Volume: X=${settings.overlayX}px, Y=${settings.overlayY}px • $powerPosLabel",
                trailing = {
                    VexaStatusPill(
                        label = settings.positionPreset.label,
                        color = VexaStatusCaution
                    )
                }
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OverlayPositionPreset.entries
                        .filter { it != OverlayPositionPreset.CUSTOM }
                        .forEach { preset ->
                            FilterChip(
                                selected = settings.positionPreset == preset,
                                onClick = { onPositionPresetSelected(preset) },
                                label = { Text(preset.label) },
                                modifier = Modifier.testTag("preset_${preset.name.lowercase()}")
                            )
                        }
                }
            }
        }

        item {
            VexaSectionCard(
                title = "Dimensions & Opacity",
                subtitle = "Quick adjustments persisted automatically via DataStore"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Button Size", style = MaterialTheme.typography.titleSmall)
                        Text("${settings.buttonSizeDp} dp", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = settings.buttonSizeDp.toFloat(),
                        onValueChange = { onButtonSizeChange(it.roundToInt()) },
                        valueRange = 48f..76f,
                        modifier = Modifier.testTag("volume_button_size_slider")
                    )

                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Transparency / Opacity", style = MaterialTheme.typography.titleSmall)
                        Text("${(settings.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = settings.opacity,
                        onValueChange = onOpacityChange,
                        valueRange = 0.35f..1.0f,
                        modifier = Modifier.testTag("volume_opacity_slider")
                    )
                }
            }
        }
    }
}
