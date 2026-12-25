package com.example.ui.screens.notifications

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessAlarm
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.notifications.EhsAlarmController
import com.example.data.notifications.EhsNotificationHelper
import com.example.data.notifications.ShiftAlarmSlot
import com.example.ui.theme.SentinelColors
import java.util.Calendar

private val WeekdayChipItems = listOf(
    Calendar.MONDAY to "M",
    Calendar.TUESDAY to "T",
    Calendar.WEDNESDAY to "W",
    Calendar.THURSDAY to "T",
    Calendar.FRIDAY to "F",
    Calendar.SATURDAY to "S",
    Calendar.SUNDAY to "S"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EhsShiftAlarmsCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = SentinelColors.current
    val settings by EhsAlarmController.state.collectAsStateWithLifecycle()

    var editingSlot by remember { mutableStateOf<ShiftAlarmSlot?>(null) }
    var pendingActionAfterPermission by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingActionAfterPermission?.invoke()
        } else {
            Toast.makeText(
                context,
                "Please allow Notifications in Android settings so EHS shift alarms can alert you.",
                Toast.LENGTH_LONG
            ).show()
        }
        pendingActionAfterPermission = null
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (EhsNotificationHelper.hasNotificationPermission(context)) {
            action()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingActionAfterPermission = action
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ehs_shift_alarms_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = colors.safetyOrangeSoft,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccessAlarm,
                        contentDescription = "EHS Shift Alarms",
                        tint = colors.safetyOrange,
                        modifier = Modifier.padding(9.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "EHS Shift Alarms & Overdue Alerts",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = EhsAlarmController.nextScheduledAlarmLabel(settings),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (settings.masterEnabled) colors.emeraldHeader else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (settings.masterEnabled) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
                Switch(
                    checked = settings.masterEnabled,
                    onCheckedChange = { wantEnable ->
                        if (wantEnable) {
                            runWithNotificationPermission {
                                EhsAlarmController.setMasterEnabled(context, true)
                                Toast.makeText(context, "EHS shift alarms activated!", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            EhsAlarmController.setMasterEnabled(context, false)
                        }
                    },
                    modifier = Modifier.testTag("ehs_alarms_master_switch")
                )
            }

            // Live Overdue Status Summary Pill
            val snap = settings.overdueSnapshot
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (snap.totalCriticalCount > 0) colors.openRedSoft else colors.emeraldSoft.copy(alpha = 0.7f),
                border = BorderStroke(
                    1.dp,
                    if (snap.totalCriticalCount > 0) colors.openRed.copy(alpha = 0.3f) else colors.emeraldHeader.copy(alpha = 0.2f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = snap.buildSummaryLine(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (snap.totalCriticalCount > 0) colors.openRed else colors.emeraldHeader,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }

            // Active Days of Week Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Active Shift Days",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    WeekdayChipItems.forEach { (dayConst, shortLabel) ->
                        val active = dayConst in settings.activeDaysOfWeek
                        Surface(
                            shape = CircleShape,
                            color = if (active) colors.emeraldHeader else colors.mutedSurface,
                            border = BorderStroke(
                                1.dp,
                                if (active) colors.emeraldHeader else colors.cardBorder
                            ),
                            modifier = Modifier
                                .size(38.dp)
                                .clickable { EhsAlarmController.toggleWeekday(context, dayConst) }
                                .testTag("alarm_day_$dayConst")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 3 Custom Daily Shift Alarm Slots
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                settings.slots.forEach { slot ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = slot.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = slot.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.emeraldSoft,
                                border = BorderStroke(1.dp, colors.emeraldHeader.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .clickable { editingSlot = slot }
                                    .testTag("alarm_time_button_${slot.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = "Edit alarm time",
                                        tint = colors.emeraldHeader,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = slot.formattedTime(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.emeraldHeader,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Switch(
                                checked = slot.enabled,
                                onCheckedChange = { checked ->
                                    EhsAlarmController.updateSlot(context, slot.id, enabled = checked)
                                },
                                modifier = Modifier.testTag("alarm_slot_switch_${slot.id}")
                            )
                        }
                    }
                }
            }

            // Alarm Sound & Overdue EHS Alert toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = colors.emeraldHeader, modifier = Modifier.size(18.dp))
                    Text("Alarm Sound & Vibration", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                Switch(
                    checked = settings.alarmSoundEnabled,
                    onCheckedChange = { EhsAlarmController.setAlarmSoundEnabled(context, it) },
                    modifier = Modifier.testTag("alarm_sound_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = colors.openRed, modifier = Modifier.size(18.dp))
                    Text("Daily Overdue EHS Alerts", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                Switch(
                    checked = settings.overdueAlertsEnabled,
                    onCheckedChange = { EhsAlarmController.setOverdueAlertsEnabled(context, it) },
                    modifier = Modifier.testTag("overdue_alerts_switch")
                )
            }

            OutlinedButton(
                onClick = {
                    runWithNotificationPermission {
                        val ok = EhsAlarmController.fireTestAlarm(context)
                        Toast.makeText(
                            context,
                            if (ok) "Test EHS Alarm sent!" else "Enable notifications to preview alarm.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("test_ehs_alarm_button")
            ) {
                Icon(Icons.Filled.AccessAlarm, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Test Alarm Now", fontWeight = FontWeight.Bold)
            }
        }
    }

    // Material 3 Time Picker Dialog for editing a shift alarm slot
    editingSlot?.let { slot ->
        val pickerState = rememberTimePickerState(
            initialHour = slot.hour,
            initialMinute = slot.minute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { editingSlot = null },
            title = { Text("Set ${slot.title}", fontWeight = FontWeight.Bold) },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        EhsAlarmController.updateSlot(
                            context = context,
                            slotId = slot.id,
                            hour = pickerState.hour,
                            minute = pickerState.minute
                        )
                        editingSlot = null
                    }
                ) {
                    Text("Save Time", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSlot = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
