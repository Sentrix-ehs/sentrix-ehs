package com.example.ui.screens.permits

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SentinelColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class DateRangePreset(val label: String) {
    TODAY("Today"),
    LAST_7_DAYS("Last 7d"),
    LAST_30_DAYS("Last 30d"),
    THIS_MONTH("This Month"),
    CUSTOM("Custom")
}

data class ActiveDateRange(
    val preset: DateRangePreset,
    val startIso: String,
    val endIso: String
) {
    val exportSlug: String
        get() = if (startIso == endIso) startIso else "${startIso}_to_${endIso}"

    fun contains(isoDate: String): Boolean {
        val d = isoDate.trim()
        return d.length >= 10 && d >= startIso && d <= endIso
    }

    fun shortLabel(): String = formatShortDateRange(startIso, endIso)
}

fun computePresetRange(preset: DateRangePreset, todayIso: String): Pair<String, String> {
    val cal = parseIsoToLocalCalendar(todayIso)
    return when (preset) {
        DateRangePreset.TODAY -> todayIso to todayIso
        DateRangePreset.LAST_7_DAYS -> {
            cal.add(Calendar.DAY_OF_MONTH, -6)
            formatLocalCalendarIso(cal) to todayIso
        }
        DateRangePreset.LAST_30_DAYS -> {
            cal.add(Calendar.DAY_OF_MONTH, -29)
            formatLocalCalendarIso(cal) to todayIso
        }
        DateRangePreset.THIS_MONTH -> {
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH) + 1
            val lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            String.format(Locale.US, "%04d-%02d-01", year, month) to
                String.format(Locale.US, "%04d-%02d-%02d", year, month, lastDay)
        }
        DateRangePreset.CUSTOM -> todayIso to todayIso
    }
}

fun formatShortDateRange(startIso: String, endIso: String): String {
    val s = formatShortDayMonth(startIso)
    if (startIso == endIso) return s
    val e = formatShortDayMonth(endIso)
    return "$s – $e"
}

private fun formatShortDayMonth(isoDate: String): String {
    return runCatching {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dt = parser.parse(isoDate) ?: return isoDate
        SimpleDateFormat("d MMM", Locale.US).format(dt)
    }.getOrDefault(isoDate)
}

private fun parseIsoToLocalCalendar(isoDate: String): Calendar {
    val parts = isoDate.split("-")
    val cal = Calendar.getInstance()
    if (parts.size == 3) {
        val y = parts[0].toIntOrNull()
        val m = parts[1].toIntOrNull()
        val d = parts[2].toIntOrNull()
        if (y != null && m != null && d != null) {
            cal.set(y, m - 1, d, 0, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
        }
    }
    return cal
}

private fun formatLocalCalendarIso(cal: Calendar): String =
    String.format(
        Locale.US,
        "%04d-%02d-%02d",
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )

private fun isoToUtcMillis(isoDate: String): Long? = runCatching {
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.parse(isoDate)?.time
}.getOrNull()

private fun utcMillisToIso(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(millis))

@Composable
fun PermitDateRangeQuickFilterBar(
    activeRange: ActiveDateRange?,
    onSelectPreset: (DateRangePreset) -> Unit,
    onOpenCustomPicker: () -> Unit,
    onClearRange: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SentinelColors.current
    val electricBlue = Color(0xFF0070D1)
    val limeAccent = Color(0xFF7ED900)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .testTag("date_range_quick_filter_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DateRangePreset.entries.forEach { preset ->
            val isSelected = activeRange?.preset == preset
            val isCustom = preset == DateRangePreset.CUSTOM
            val chipLabel = if (isCustom && isSelected && activeRange != null) {
                activeRange.shortLabel()
            } else {
                preset.label
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = when {
                    isSelected -> colors.emeraldHeader
                    isCustom -> electricBlue.copy(alpha = 0.08f)
                    else -> MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    width = if (isSelected) 1.2.dp else 1.dp,
                    color = when {
                        isSelected -> limeAccent.copy(alpha = 0.85f)
                        isCustom -> electricBlue.copy(alpha = 0.45f)
                        else -> colors.cardBorder
                    }
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        if (isCustom) {
                            onOpenCustomPicker()
                        } else if (isSelected) {
                            onClearRange()
                        } else {
                            onSelectPreset(preset)
                        }
                    }
                    .testTag("date_range_chip_${preset.name.lowercase()}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    if (isCustom) {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = "Pick custom date range",
                            tint = if (isSelected) limeAccent else electricBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = chipLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = when {
                            isSelected -> Color.White
                            isCustom -> electricBlue
                            else -> colors.emeraldHeader
                        },
                        maxLines = 1
                    )
                }
            }
        }

        if (activeRange != null) {
            IconButton(
                onClick = onClearRange,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("date_range_clear_button")
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.openRed.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, colors.openRed.copy(alpha = 0.35f)),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear date range filter",
                            tint = colors.openRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SentrixCustomDateRangeDialog(
    initialStartIso: String?,
    initialEndIso: String?,
    onDismiss: () -> Unit,
    onConfirmRange: (startIso: String, endIso: String) -> Unit
) {
    val colors = SentinelColors.current
    val electricBlue = Color(0xFF0070D1)
    val limeAccent = Color(0xFF7ED900)

    val pickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialStartIso?.let(::isoToUtcMillis),
        initialSelectedEndDateMillis = initialEndIso?.let(::isoToUtcMillis)
    )
    val startMs = pickerState.selectedStartDateMillis
    val endMs = pickerState.selectedEndDateMillis
    val canConfirm = startMs != null && endMs != null

    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        confirmButton = {
            Button(
                enabled = canConfirm,
                onClick = {
                    if (startMs != null && endMs != null) {
                        val s = utcMillisToIso(minOf(startMs, endMs))
                        val e = utcMillisToIso(maxOf(startMs, endMs))
                        onConfirmRange(s, e)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.emeraldHeader,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("custom_range_apply_button")
            ) {
                Text("Apply Range", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = colors.emeraldHeader, fontWeight = FontWeight.SemiBold)
            }
        }
    ) {
        DateRangePicker(
            state = pickerState,
            title = {
                Text(
                    text = "Select Export Date Interval",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.emeraldHeader,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 2.dp)
                )
            },
            headline = {
                val previewText = when {
                    startMs != null && endMs != null -> formatShortDateRange(
                        utcMillisToIso(minOf(startMs, endMs)),
                        utcMillisToIso(maxOf(startMs, endMs))
                    )
                    startMs != null -> "${formatShortDayMonth(utcMillisToIso(startMs))} – End date"
                    else -> "Pick start & end dates"
                }
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = electricBlue
                    )
                    Text(
                        text = "All matching TBTs, Permits & Checklists will auto-select.",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            showModeToggle = false,
            colors = DatePickerDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = colors.emeraldHeader,
                headlineContentColor = electricBlue,
                selectedDayContainerColor = colors.emeraldHeader,
                selectedDayContentColor = Color.White,
                dayInSelectionRangeContainerColor = electricBlue.copy(alpha = 0.16f),
                dayInSelectionRangeContentColor = colors.emeraldHeader,
                todayDateBorderColor = limeAccent,
                todayContentColor = colors.emeraldHeader
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
        )
    }
}
