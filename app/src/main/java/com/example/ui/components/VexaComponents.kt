package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.OverlayButtonShape
import com.example.data.OverlayIconStyle
import com.example.data.VexaSettings

@Composable
fun VexaSectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (title != null || trailing != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (title != null) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (trailing != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        trailing()
                    }
                }
            }
            content()
        }
    }
}

@Composable
fun VexaStatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun VexaToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VexaColorSwatchPicker(
    title: String,
    options: List<Pair<String, Long>>,
    selectedArgb: Long,
    onSelect: (Long) -> Unit,
    testTagPrefix: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            options.forEachIndexed { index, (name, argb) ->
                val color = Color(argb)
                val isSelected = selectedArgb == argb
                val checkTint = if (color.luminance() > 0.5f) Color.Black else Color.White

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                        .clickable { onSelect(argb) }
                        .testTag("${testTagPrefix}_$index")
                        .semantics { contentDescription = name },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected $name",
                            tint = checkTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LiveOverlayPreview(
    settings: VexaSettings,
    volumePercent: Int,
    isMuted: Boolean = false,
    onTestVolumeUp: () -> Unit,
    onTestVolumeDown: () -> Unit,
    onTestMute: () -> Unit = {},
    onTestPower: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = Color(settings.backgroundColorArgb),
        label = "preview_bg"
    )
    val accentColor by animateColorAsState(
        targetValue = Color(settings.buttonColorArgb),
        label = "preview_accent"
    )
    val onBgColor = if (bgColor.luminance() > 0.5f) Color(0xFF0F172A) else Color(0xFFF1F5F9)
    val onAccentColor = if (accentColor.luminance() > 0.45f) Color(0xFF06131A) else Color.White

    val containerShape: Shape = when (settings.buttonShape) {
        OverlayButtonShape.CIRCLE -> RoundedCornerShape(42.dp)
        OverlayButtonShape.PILL -> RoundedCornerShape(36.dp)
        OverlayButtonShape.SHARP -> RoundedCornerShape(6.dp)
        OverlayButtonShape.ROUNDED_SQUARE -> RoundedCornerShape(settings.borderRadiusDp.dp)
    }

    val buttonShape: Shape = when (settings.buttonShape) {
        OverlayButtonShape.CIRCLE -> CircleShape
        OverlayButtonShape.PILL -> CircleShape
        OverlayButtonShape.SHARP -> RoundedCornerShape(4.dp)
        OverlayButtonShape.ROUNDED_SQUARE -> RoundedCornerShape(settings.borderRadiusDp.coerceAtMost(24).dp)
    }

    val (upIcon, downIcon) = when (settings.iconStyle) {
        OverlayIconStyle.ROUNDED -> Icons.AutoMirrored.Rounded.VolumeUp to Icons.AutoMirrored.Rounded.VolumeDown
        OverlayIconStyle.OUTLINED -> Icons.Rounded.Add to Icons.Rounded.Remove
        OverlayIconStyle.CHEVRON -> Icons.Rounded.KeyboardArrowUp to Icons.Rounded.KeyboardArrowDown
        OverlayIconStyle.MINIMAL -> Icons.Rounded.Add to Icons.Rounded.Remove
    }

    val scale by animateFloatAsState(
        targetValue = if (settings.floatingVisible) 1f else 0.92f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "preview_scale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), MaterialTheme.shapes.large)
            .padding(vertical = 20.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (settings.floatingVisible) {
                    "SPLIT OVERLAYS PREVIEW (AUTO-TUCK ${if (settings.autoDockToEdge) "ON" else "OFF"})"
                } else {
                    "OVERLAY HIDDEN (PREVIEW)"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .scale(scale)
                        .alpha(if (settings.floatingVisible) settings.opacity else 0.45f),
                    shape = containerShape,
                    color = bgColor,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            contentDescription = "Drag handle preview",
                            tint = onBgColor.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp)
                        )

                        if (settings.volumeUpEnabled) {
                            Surface(
                                onClick = onTestVolumeUp,
                                shape = buttonShape,
                                color = accentColor,
                                modifier = Modifier
                                    .size(settings.buttonSizeDp.dp)
                                    .testTag("preview_volume_up_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = upIcon,
                                        contentDescription = "Test volume up",
                                        tint = onAccentColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(settings.buttonSizeDp.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(onBgColor.copy(alpha = 0.16f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction = (volumePercent / 100f).coerceIn(0f, 1f))
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                        }

                        Text(
                            text = if (isMuted) "MUTE" else "$volumePercent%",
                            style = MaterialTheme.typography.labelSmall,
                            color = onBgColor
                        )

                        if (settings.volumeDownEnabled) {
                            Surface(
                                onClick = onTestVolumeDown,
                                shape = buttonShape,
                                color = accentColor,
                                modifier = Modifier
                                    .size(settings.buttonSizeDp.dp)
                                    .testTag("preview_volume_down_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = downIcon,
                                        contentDescription = "Test volume down",
                                        tint = onAccentColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        if (settings.muteButtonEnabled) {
                            Surface(
                                onClick = onTestMute,
                                shape = buttonShape,
                                color = if (isMuted) accentColor else onBgColor.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .width(settings.buttonSizeDp.dp)
                                    .height(40.dp)
                                    .testTag("preview_mute_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeDown,
                                        contentDescription = "Test mute toggle",
                                        tint = if (isMuted) onAccentColor else onBgColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (!settings.volumeUpEnabled && !settings.volumeDownEnabled && !settings.muteButtonEnabled) {
                            Text(
                                text = "Vol Off",
                                style = MaterialTheme.typography.labelSmall,
                                color = onBgColor.copy(alpha = 0.8f),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                if (settings.powerButtonEnabled) {
                    val powerColor = Color(0xFFEF4444)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .scale(scale)
                            .alpha(if (settings.floatingVisible) settings.opacity else 0.45f)
                    ) {
                        Surface(
                            onClick = onTestPower,
                            shape = CircleShape,
                            color = bgColor.copy(alpha = 0.92f),
                            border = BorderStroke(2.dp, powerColor.copy(alpha = 0.85f)),
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .size((settings.buttonSizeDp + 4).dp)
                                .testTag("preview_power_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PowerSettingsNew,
                                    contentDescription = "Test power lock action",
                                    tint = powerColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Text(
                            text = "Power Orb",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
