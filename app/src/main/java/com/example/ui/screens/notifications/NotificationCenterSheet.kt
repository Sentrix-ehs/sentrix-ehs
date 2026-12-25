package com.example.ui.screens.notifications

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessAlarm
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.notifications.EhsAlarmController
import com.example.data.notifications.WorkspaceNotification
import com.example.data.workspace.WorkspaceContext
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.StatusPill
import com.example.ui.components.UserAvatar
import com.example.ui.theme.SentinelColors
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterSheet(
    notifications: List<WorkspaceNotification>,
    workspaceContext: WorkspaceContext,
    onDismiss: () -> Unit,
    onMarkAllRead: () -> Unit,
    onClearFeed: () -> Unit = {},
    onSelectNotification: (WorkspaceNotification) -> Unit
) {
    val colors = SentinelColors.current
    val timeFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.US) }
    val memberMap = remember(workspaceContext.teamMembers) {
        workspaceContext.teamMembers.associateBy { it.effectiveUid }
    }
    val alarmSettings by EhsAlarmController.state.collectAsStateWithLifecycle()
    var showAlarmsTab by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Site Activity & Alarms",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${workspaceContext.workspace.companyName} · ${workspaceContext.workspace.siteName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!showAlarmsTab && notifications.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onMarkAllRead) {
                            Text("Mark read")
                        }
                        TextButton(onClick = onClearFeed) {
                            Text("Clear", color = colors.openRed)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Quick switcher between Live Activity Feed & Custom Shift Alarms
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showAlarmsTab,
                    onClick = { showAlarmsTab = false },
                    label = { Text("Live Feed (${notifications.size})", fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.emeraldSoft,
                        selectedLabelColor = colors.emeraldHeader
                    ),
                    modifier = Modifier.testTag("notif_tab_feed")
                )
                FilterChip(
                    selected = showAlarmsTab,
                    onClick = { showAlarmsTab = true },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.AccessAlarm,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (alarmSettings.masterEnabled) "Shift Alarms (ON)" else "Shift Alarms",
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.safetyOrangeSoft,
                        selectedLabelColor = colors.safetyOrange
                    ),
                    modifier = Modifier.testTag("notif_tab_alarms")
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = colors.cardBorder)
            Spacer(Modifier.height(10.dp))

            if (showAlarmsTab) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                ) {
                    item(key = "shift_alarms_panel") {
                        EhsShiftAlarmsCard()
                    }
                }
            } else if (notifications.isEmpty()) {
                EmptyModuleState(
                    icon = Icons.Filled.NotificationsNone,
                    title = "No recent site activity",
                    subtitle = "When teammates submit observations, permits, daily logs, or certificates, live alerts appear here."
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(notifications, key = { it.id }, contentType = { "notification_item" }) { item ->
                        val actorMember = memberMap[item.actorUid]
                        val timestampLabel = item.createdAt?.toDate()?.let { timeFmt.format(it) } ?: "Just now"
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectNotification(item) },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, colors.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                UserAvatar(
                                    displayName = item.actorName,
                                    photoBase64 = actorMember?.profilePhotoBase64,
                                    size = 38.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusPill(
                                            label = item.moduleEnum.displayLabel,
                                            containerColor = colors.emeraldSoft,
                                            contentColor = colors.emeraldHeader
                                        )
                                        Text(
                                            text = timestampLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = item.recordTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.actorName} ${item.actionEnum.verb} · ${item.summaryText}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
