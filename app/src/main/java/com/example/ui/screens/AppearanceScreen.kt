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
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.OverlayButtonShape
import com.example.data.OverlayIconStyle
import com.example.data.ThemeMode
import com.example.data.VexaColorPresets
import com.example.ui.VexaMainUiState
import com.example.ui.components.LiveOverlayPreview
import com.example.ui.components.VexaColorSwatchPicker
import com.example.ui.components.VexaSectionCard
import com.example.ui.components.VexaToggleRow
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceScreen(
    uiState: VexaMainUiState,
    onTestVolumeUp: () -> Unit,
    onTestVolumeDown: () -> Unit,
    onTestMute: () -> Unit,
    onTestPower: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onButtonColorChange: (Long) -> Unit,
    onBackgroundColorChange: (Long) -> Unit,
    onButtonShapeChange: (OverlayButtonShape) -> Unit,
    onBorderRadiusChange: (Int) -> Unit,
    onIconStyleChange: (OverlayIconStyle) -> Unit,
    onButtonSizeChange: (Int) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onAnimationsChange: (Boolean) -> Unit,
    onFloatingVisibleChange: (Boolean) -> Unit,
    onResetDefaults: () -> Unit
) {
    val settings = uiState.settings

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("appearance_screen"),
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
                onTestPower = onTestPower
            )
        }

        // App Theme (Dark / Light / Auto)
        item {
            VexaSectionCard(
                title = "Application Theme",
                subtitle = "Changes VEXA Control across all screens immediately"
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text("${mode.label} Theme") },
                            modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Overlay Colors
        item {
            VexaSectionCard(
                title = "Floating Controller Colors",
                subtitle = "Updates both the live preview and the active overlay window"
            ) {
                VexaColorSwatchPicker(
                    title = "Button Accent Color",
                    options = VexaColorPresets.buttonColors,
                    selectedArgb = settings.buttonColorArgb,
                    onSelect = onButtonColorChange,
                    testTagPrefix = "button_color"
                )
                VexaColorSwatchPicker(
                    title = "Controller Surface Color",
                    options = VexaColorPresets.backgroundColors,
                    selectedArgb = settings.backgroundColorArgb,
                    onSelect = onBackgroundColorChange,
                    testTagPrefix = "bg_color"
                )
            }
        }

        // Shape, Border Radius, Icon Style
        item {
            VexaSectionCard(
                title = "Geometry & Iconography",
                subtitle = "Shape, corner curvature, and button icon glyph style"
            ) {
                Text("Button Shape", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OverlayButtonShape.entries.forEach { shape ->
                        FilterChip(
                            selected = settings.buttonShape == shape,
                            onClick = { onButtonShapeChange(shape) },
                            label = { Text(shape.label) },
                            modifier = Modifier.testTag("shape_${shape.name.lowercase()}")
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Border Radius", style = MaterialTheme.typography.titleSmall)
                        Text("${settings.borderRadiusDp} dp", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = settings.borderRadiusDp.toFloat(),
                        onValueChange = { onBorderRadiusChange(it.roundToInt()) },
                        valueRange = 0f..32f,
                        enabled = settings.buttonShape == OverlayButtonShape.ROUNDED_SQUARE,
                        modifier = Modifier.testTag("border_radius_slider")
                    )
                }

                Text("Icon Style", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OverlayIconStyle.entries.forEach { style ->
                        FilterChip(
                            selected = settings.iconStyle == style,
                            onClick = { onIconStyleChange(style) },
                            label = { Text(style.label) },
                            modifier = Modifier.testTag("icon_style_${style.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Size, Opacity, Animation & Visibility
        item {
            VexaSectionCard(
                title = "Scale, Transparency & Motion",
                subtitle = "All preferences persist across app restarts"
            ) {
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
                    modifier = Modifier.testTag("appearance_size_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Overlay Opacity", style = MaterialTheme.typography.titleSmall)
                    Text("${(settings.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = settings.opacity,
                    onValueChange = onOpacityChange,
                    valueRange = 0.35f..1.0f,
                    modifier = Modifier.testTag("appearance_opacity_slider")
                )

                VexaToggleRow(
                    title = "Tap Scale Animation",
                    description = "Smooth spring bounce when pressing floating volume buttons.",
                    checked = settings.animationsEnabled,
                    onCheckedChange = onAnimationsChange,
                    testTag = "toggle_animations"
                )

                VexaToggleRow(
                    title = "Floating Controller Visible",
                    description = "Show or hide the floating overlay while keeping the service ready.",
                    checked = settings.floatingVisible,
                    onCheckedChange = onFloatingVisibleChange,
                    testTag = "toggle_floating_visibility"
                )

                OutlinedButton(
                    onClick = onResetDefaults,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("reset_appearance_defaults_button")
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Reset Appearance to Defaults")
                }
            }
        }
    }
}
