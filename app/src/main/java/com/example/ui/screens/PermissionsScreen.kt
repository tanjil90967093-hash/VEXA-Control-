package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.permissions.ManagedPermissionItem
import com.example.permissions.PermissionActionType
import com.example.permissions.PermissionDashboardSnapshot
import com.example.permissions.PermissionState
import com.example.ui.components.VexaSectionCard
import com.example.ui.components.VexaStatusPill
import com.example.ui.theme.VexaStatusDenied
import com.example.ui.theme.VexaStatusGranted
import com.example.ui.theme.VexaStatusNeutral

@Composable
fun PermissionsScreen(
    snapshot: PermissionDashboardSnapshot?,
    onRefresh: () -> Unit,
    onPermissionAction: (PermissionActionType) -> Unit
) {
    val data = snapshot ?: return

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("permissions_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VexaSectionCard(
                title = "Permission Management Center",
                subtitle = "Protected Android permissions require manual user approval in system dialogs. VEXA rechecks status automatically when returning from Settings.",
                trailing = {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("permissions_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Recheck permissions",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryMetricBox(
                        label = "Granted",
                        count = data.grantedCount,
                        color = VexaStatusGranted,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricBox(
                        label = "Denied",
                        count = data.deniedCount,
                        color = VexaStatusDenied,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricBox(
                        label = "Not Required",
                        count = data.notRequiredCount,
                        color = VexaStatusNeutral,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (!data.accessibilityGranted) {
            item {
                VexaSectionCard(
                    title = "Fix 'Restricted setting' (Accessibility Blocked)",
                    subtitle = "Android 13–16 blocks sideloaded APK Accessibility services until you allow restricted settings once.",
                    trailing = {
                        VexaStatusPill(
                            label = "Action Needed",
                            color = VexaStatusDenied
                        )
                    }
                ) {
                    Text(
                        text = "1. Tap 'Open App Info' below to open VEXA Control settings.\n" +
                            "2. Tap the top-right ⋮ (three-dot) menu and select 'Allow restricted settings'.\n" +
                            "3. Tap 'Open Accessibility Settings' and turn ON 'VEXA Power & Lock Action'.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FilledTonalButton(
                        onClick = { onPermissionAction(PermissionActionType.APP_DETAILS_SETTINGS) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_restricted_settings_app_info_button")
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open App Info (Allow Restricted Settings)")
                    }
                    OutlinedButton(
                        onClick = { onPermissionAction(PermissionActionType.ACCESSIBILITY_SETTINGS) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_restricted_accessibility_button")
                    ) {
                        Text("Open Accessibility Settings")
                    }
                }
            }
        }

        items(data.items, key = { it.id }) { item ->
            PermissionCard(
                item = item,
                onAction = { onPermissionAction(item.actionType) }
            )
        }

        item {
            VexaSectionCard(
                title = "Privacy & Least-Privilege Audit",
                subtitle = "Permissions VEXA Control intentionally omits from AndroidManifest.xml",
                trailing = {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = VexaStatusGranted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            ) {
                data.excludedPermissions.forEach { (permName, rationale) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = permName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = rationale,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        VexaStatusPill(
                            label = "Not Required",
                            color = VexaStatusNeutral
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricBox(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineSmall,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PermissionCard(
    item: ManagedPermissionItem,
    onAction: () -> Unit
) {
    val stateColor = when (item.state) {
        PermissionState.GRANTED -> VexaStatusGranted
        PermissionState.DENIED -> VexaStatusDenied
        PermissionState.NOT_REQUIRED -> VexaStatusNeutral
    }

    VexaSectionCard(
        title = item.title,
        subtitle = item.manifestName,
        trailing = {
            VexaStatusPill(label = item.state.label, color = stateColor)
        }
    ) {
        Text(
            text = item.purpose,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = item.systemNote,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (item.actionLabel != null && item.actionType != PermissionActionType.NONE) {
            if (item.state == PermissionState.DENIED) {
                FilledTonalButton(
                    onClick = onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("permission_action_${item.id}")
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(item.actionLabel)
                }
            } else {
                OutlinedButton(
                    onClick = onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("permission_action_${item.id}")
                ) {
                    Text(item.actionLabel)
                }
            }
        }
    }
}
