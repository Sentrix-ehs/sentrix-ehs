package com.example.ui.screens.permits

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MergeablePermitRecord
import com.example.data.model.PermitModuleType
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.StatusPill
import com.example.ui.components.formatIsoDateDisplay
import com.example.ui.components.todayIsoDate
import com.example.ui.theme.SentinelColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val DotColorTbt = Color(0xFF0070D1)       // SENTRIX Electric Blue
private val DotColorPermit = Color(0xFF49A800)    // SENTRIX Safety Lime
private val DotColorChecklist = Color(0xFF032340) // SENTRIX Deep Navy

fun PermitModuleType.accentColor(): Color = when (this) {
    PermitModuleType.TBT -> DotColorTbt
    PermitModuleType.PERMIT -> DotColorPermit
    PermitModuleType.CHECKLIST -> DotColorChecklist
}

fun photoCountLabel(count: Int): String = if (count == 1) "1 photo" else "$count photos"

private fun recordKey(rec: MergeablePermitRecord): String = "${rec.module.moduleKey}_${rec.id}"

private fun monthKeyFromIso(isoDate: String): String =
    if (isoDate.length >= 7) isoDate.take(7) else todayIsoDate().take(7)

private fun parseYearMonth(yearMonth: String): Pair<Int, Int> {
    val parts = yearMonth.split("-")
    val y = parts.getOrNull(0)?.toIntOrNull()
    val m = parts.getOrNull(1)?.toIntOrNull()
    if (y != null && m != null && m in 1..12) return y to m
    val cal = Calendar.getInstance()
    return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
}

private fun shiftYearMonth(yearMonth: String, deltaMonths: Int): String {
    val (y, m) = parseYearMonth(yearMonth)
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, y)
        set(Calendar.MONTH, m - 1)
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, deltaMonths)
    }
    return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
}

private fun formatYearMonthTitle(yearMonth: String): String {
    val (y, m) = parseYearMonth(yearMonth)
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, y)
        set(Calendar.MONTH, m - 1)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
}

private fun buildMonthGridCells(yearMonth: String): List<String> {
    val (y, m) = parseYearMonth(yearMonth)
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, y)
        set(Calendar.MONTH, m - 1)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val leadingBlanks = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
    val cells = mutableListOf<String>()
    repeat(leadingBlanks) { cells.add("") }
    for (day in 1..daysInMonth) {
        cells.add(String.format(Locale.US, "%04d-%02d-%02d", y, m, day))
    }
    while (cells.size % 7 != 0) cells.add("")
    return cells
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PermitCalendarDateView(
    allRecords: List<MergeablePermitRecord>,
    selectedExportKeys: MutableList<String>,
    currentUid: String,
    isManager: Boolean,
    isBusy: Boolean,
    onEditRecord: (MergeablePermitRecord) -> Unit,
    onDeleteRecord: (MergeablePermitRecord) -> Unit,
    onExportSelected: (exportLabel: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SentinelColors.current
    val today = remember { todayIsoDate() }

    val recordsByDate = remember(allRecords) {
        allRecords.groupBy { it.date.trim().ifBlank { today } }
    }

    val initialDate = remember(recordsByDate) {
        when {
            recordsByDate.containsKey(today) -> today
            else -> recordsByDate.keys.maxOrNull() ?: today
        }
    }

    var selectedDate by remember { mutableStateOf(initialDate) }
    var displayedMonth by remember { mutableStateOf(monthKeyFromIso(initialDate)) }
    var activeRange by remember { mutableStateOf<ActiveDateRange?>(null) }
    var showCustomRangeDialog by remember { mutableStateOf(false) }

    fun applyDateRange(preset: DateRangePreset, startIso: String, endIso: String) {
        val normalizedStart = minOf(startIso, endIso)
        val normalizedEnd = maxOf(startIso, endIso)
        val range = ActiveDateRange(preset, normalizedStart, normalizedEnd)
        activeRange = range
        displayedMonth = monthKeyFromIso(normalizedEnd)
        selectedDate = normalizedEnd
        // Auto-select every matching document in the interval for one-tap export
        selectedExportKeys.clear()
        allRecords.filter { range.contains(it.date) }.forEach { rec ->
            val k = recordKey(rec)
            if (k !in selectedExportKeys) selectedExportKeys.add(k)
        }
    }

    val monthCells = remember(displayedMonth) { buildMonthGridCells(displayedMonth) }

    val activeRecords = remember(recordsByDate, allRecords, selectedDate, activeRange) {
        val range = activeRange
        if (range == null) {
            recordsByDate[selectedDate].orEmpty()
                .sortedWith(compareBy<MergeablePermitRecord> { it.module.mergeOrder }.thenBy { it.serialNumber })
        } else {
            allRecords.filter { range.contains(it.date) }
                .sortedWith(
                    compareByDescending<MergeablePermitRecord> { it.date }
                        .thenBy { it.module.mergeOrder }
                        .thenBy { it.serialNumber }
                )
        }
    }

    val singleDayGroupedByModule = remember(activeRecords, activeRange) {
        if (activeRange != null) emptyList()
        else PermitModuleType.entries.mapNotNull { mod ->
            val list = activeRecords.filter { it.module == mod }
            if (list.isEmpty()) null else mod to list
        }
    }

    val rangeGroupedByDate = remember(activeRecords, activeRange) {
        if (activeRange == null) emptyMap()
        else activeRecords.groupBy { it.date.trim().ifBlank { today } }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // 0. Dedicated Quick-Filter Date Range Picker Strip (always visible above calendar)
        PermitDateRangeQuickFilterBar(
            activeRange = activeRange,
            onSelectPreset = { preset ->
                val (s, e) = computePresetRange(preset, today)
                applyDateRange(preset, s, e)
            },
            onOpenCustomPicker = { showCustomRangeDialog = true },
            onClearRange = {
                activeRange = null
                selectedExportKeys.clear()
            }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("permit_calendar_list"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Compact Interactive Month Calendar Card with Range Band Highlighting
            item(key = "calendar_card") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { displayedMonth = shiftYearMonth(displayedMonth, -1) },
                                modifier = Modifier.testTag("calendar_prev_month")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month", tint = colors.emeraldHeader)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = colors.emeraldAccent, modifier = Modifier.size(16.dp))
                                Text(
                                    text = formatYearMonthTitle(displayedMonth),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.emeraldHeader
                                )
                                if (displayedMonth != monthKeyFromIso(today) || selectedDate != today) {
                                    TextButton(
                                        onClick = {
                                            activeRange = null
                                            selectedDate = today
                                            displayedMonth = monthKeyFromIso(today)
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("calendar_jump_today")
                                    ) {
                                        Text("Today", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.emeraldAccent)
                                    }
                                }
                            }
                            IconButton(
                                onClick = { displayedMonth = shiftYearMonth(displayedMonth, 1) },
                                modifier = Modifier.testTag("calendar_next_month")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month", tint = colors.emeraldHeader)
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                                Text(
                                    text = d,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        val range = activeRange
                        monthCells.chunked(7).forEach { week ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                week.forEach { iso ->
                                    if (iso.isEmpty()) {
                                        Spacer(modifier = Modifier.weight(1f).height(48.dp))
                                    } else {
                                        val dayNum = iso.takeLast(2).trimStart('0').ifEmpty { "0" }
                                        val dayRecs = recordsByDate[iso].orEmpty()
                                        val hasTbt = dayRecs.any { it.module == PermitModuleType.TBT }
                                        val hasPermit = dayRecs.any { it.module == PermitModuleType.PERMIT }
                                        val hasChecklist = dayRecs.any { it.module == PermitModuleType.CHECKLIST }

                                        val isRangeEndpoint = range != null && (iso == range.startIso || iso == range.endIso)
                                        val isInRangeInterior = range != null && range.contains(iso) && !isRangeEndpoint
                                        val isSelected = if (range != null) isRangeEndpoint else iso == selectedDate
                                        val isToday = iso == today

                                        val bandColor = if (isInRangeInterior || (range != null && range.startIso != range.endIso && isRangeEndpoint)) {
                                            DotColorTbt.copy(alpha = 0.14f)
                                        } else Color.Transparent

                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .padding(vertical = 2.dp)
                                                .background(bandColor)
                                                .clickable {
                                                    activeRange = null
                                                    selectedDate = iso
                                                }
                                                .testTag("calendar_day_$iso")
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 2.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(
                                                        when {
                                                            isSelected -> colors.emeraldHeader
                                                            isInRangeInterior -> Color.Transparent
                                                            dayRecs.isNotEmpty() -> colors.emeraldSoft.copy(alpha = 0.7f)
                                                            else -> Color.Transparent
                                                        }
                                                    )
                                                    .then(
                                                        if (isToday && !isSelected) {
                                                            Modifier.border(1.2.dp, colors.emeraldAccent, RoundedCornerShape(8.dp))
                                                        } else if (dayRecs.isNotEmpty() && !isSelected && !isInRangeInterior) {
                                                            Modifier.border(0.7.dp, colors.cardBorder, RoundedCornerShape(8.dp))
                                                        } else Modifier
                                                    )
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = dayNum,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (isSelected || dayRecs.isNotEmpty() || isToday || isInRangeInterior) FontWeight.ExtraBold else FontWeight.Normal,
                                                        color = when {
                                                            isSelected -> Color.White
                                                            isInRangeInterior || dayRecs.isNotEmpty() -> colors.emeraldHeader
                                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                        }
                                                    )
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.height(6.dp)
                                                    ) {
                                                        if (hasTbt) {
                                                            Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) Color(0xFF7DD3FC) else DotColorTbt))
                                                        }
                                                        if (hasPermit) {
                                                            Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) Color(0xFF7ED900) else DotColorPermit))
                                                        }
                                                        if (hasChecklist) {
                                                            Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) Color.White else DotColorChecklist))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                CalendarLegendDot("TBT", DotColorTbt)
                                CalendarLegendDot("Permit", DotColorPermit)
                                CalendarLegendDot("Checklist", DotColorChecklist)
                            }
                            Text(
                                text = "${recordsByDate.size} active day${if (recordsByDate.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 2. Single-Day or Range Summary Header + 48.dp Module Select Chips
            item(key = "active_scope_header") {
                val range = activeRange
                val tbtCnt = activeRecords.count { it.module == PermitModuleType.TBT }
                val permitCnt = activeRecords.count { it.module == PermitModuleType.PERMIT }
                val chkCnt = activeRecords.count { it.module == PermitModuleType.CHECKLIST }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (range != null) "Range: ${range.shortLabel()}" else formatIsoDateDisplay(selectedDate),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.emeraldHeader
                            )
                            Text(
                                text = when {
                                    activeRecords.isEmpty() && range != null -> "No documents logged in this date interval"
                                    activeRecords.isEmpty() -> "No documents logged on this date"
                                    else -> "$tbtCnt TBT · $permitCnt Permit · $chkCnt Checklist"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (activeRecords.isNotEmpty()) {
                            val allChecked = activeRecords.all { recordKey(it) in selectedExportKeys }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (allChecked) colors.emeraldHeader else colors.emeraldSoft,
                                border = BorderStroke(1.dp, colors.emeraldHeader.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (allChecked) {
                                            activeRecords.forEach { selectedExportKeys.remove(recordKey(it)) }
                                        } else {
                                            activeRecords.forEach { rec ->
                                                val k = recordKey(rec)
                                                if (k !in selectedExportKeys) selectedExportKeys.add(k)
                                            }
                                        }
                                    }
                                    .testTag("calendar_select_all_scope")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                    Text(
                                        text = when {
                                            range != null && allChecked -> "Clear Range"
                                            range != null -> "Select Range"
                                            allChecked -> "Clear Day"
                                            else -> "Select Day"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (allChecked) Color.White else colors.emeraldHeader
                                    )
                                }
                            }
                        }
                    }

                    if (activeRecords.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PermitModuleType.entries.forEach { mod ->
                                val modRecs = activeRecords.filter { it.module == mod }
                                if (modRecs.isNotEmpty()) {
                                    val allModSelected = modRecs.all { recordKey(it) in selectedExportKeys }
                                    val accent = mod.accentColor()
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (allModSelected) accent else accent.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                if (allModSelected) {
                                                    modRecs.forEach { selectedExportKeys.remove(recordKey(it)) }
                                                } else {
                                                    modRecs.forEach { r ->
                                                        val k = recordKey(r)
                                                        if (k !in selectedExportKeys) selectedExportKeys.add(k)
                                                    }
                                                }
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                            Text(
                                                text = "${if (allModSelected) "✓ " else ""}${mod.tabLabel} (${modRecs.size})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (allModSelected) Color.White else accent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Grouped Records (Single-Day: Module | Range: Date desc -> Module)
            if (activeRecords.isEmpty()) {
                item(key = "calendar_empty_scope") {
                    val range = activeRange
                    EmptyModuleState(
                        icon = Icons.Filled.AssignmentTurnedIn,
                        title = if (range != null) "No docs in ${range.shortLabel()}" else "Nothing logged on ${formatIsoDateDisplay(selectedDate)}",
                        subtitle = if (range != null) "Try Last 30d, Custom range, or tap a highlighted date." else "Pick a highlighted day above or tap + to add a TBT, Permit, or Checklist."
                    )
                }
            } else if (activeRange == null) {
                singleDayGroupedByModule.forEach { (mod, list) ->
                    item(key = "group_hdr_${mod.moduleKey}") {
                        ModuleGroupHeader(mod, list.size)
                    }
                    items(list, key = { "cal_${it.module.moduleKey}_${it.id}" }) { rec ->
                        CalendarSelectableRecordCard(
                            rec = rec,
                            checked = recordKey(rec) in selectedExportKeys,
                            canModify = rec.userId == currentUid || isManager,
                            onToggleChecked = { isNowChecked ->
                                val k = recordKey(rec)
                                if (isNowChecked && k !in selectedExportKeys) selectedExportKeys.add(k)
                                else if (!isNowChecked) selectedExportKeys.remove(k)
                            },
                            onEdit = { onEditRecord(rec) },
                            onDelete = { onDeleteRecord(rec) }
                        )
                    }
                }
            } else {
                rangeGroupedByDate.forEach { (isoDate, dayList) ->
                    val allDayChecked = dayList.all { recordKey(it) in selectedExportKeys }
                    item(key = "range_date_hdr_$isoDate") {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.emeraldSoft,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (allDayChecked) dayList.forEach { selectedExportKeys.remove(recordKey(it)) }
                                    else dayList.forEach { r ->
                                        val k = recordKey(r)
                                        if (k !in selectedExportKeys) selectedExportKeys.add(k)
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = allDayChecked,
                                        onCheckedChange = { nowChecked ->
                                            if (nowChecked) dayList.forEach { r ->
                                                val k = recordKey(r)
                                                if (k !in selectedExportKeys) selectedExportKeys.add(k)
                                            } else dayList.forEach { selectedExportKeys.remove(recordKey(it)) }
                                        }
                                    )
                                    Text(
                                        text = formatIsoDateDisplay(isoDate),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.emeraldHeader
                                    )
                                }
                                Text(
                                    text = "${dayList.size} doc${if (dayList.size == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.emeraldAccent,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                            }
                        }
                    }
                    PermitModuleType.entries.forEach { mod ->
                        val modList = dayList.filter { it.module == mod }
                        if (modList.isNotEmpty()) {
                            item(key = "range_mod_${isoDate}_${mod.moduleKey}") {
                                ModuleGroupHeader(mod, modList.size, modifier = Modifier.padding(start = 6.dp))
                            }
                            items(modList, key = { "rng_${it.module.moduleKey}_${it.id}" }) { rec ->
                                CalendarSelectableRecordCard(
                                    rec = rec,
                                    checked = recordKey(rec) in selectedExportKeys,
                                    canModify = rec.userId == currentUid || isManager,
                                    onToggleChecked = { isNowChecked ->
                                        val k = recordKey(rec)
                                        if (isNowChecked && k !in selectedExportKeys) selectedExportKeys.add(k)
                                        else if (!isNowChecked) selectedExportKeys.remove(k)
                                    },
                                    onEdit = { onEditRecord(rec) },
                                    onDelete = { onDeleteRecord(rec) }
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(78.dp)) }
        }

        // 4. Sticky Export Bar (Single Day or Range PDF)
        if (selectedExportKeys.isNotEmpty()) {
            val range = activeRange
            Surface(
                color = colors.emeraldHeader,
                border = BorderStroke(1.dp, Color(0xFF7ED900).copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${selectedExportKeys.size} doc${if (selectedExportKeys.size == 1) "" else "s"} selected",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = if (range != null) "${range.shortLabel()} · Auto-oriented PDF" else "Auto-oriented & gap-free PDF",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = Color(0xFF7ED900),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = { selectedExportKeys.clear() },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Clear", color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { onExportSelected(range?.exportSlug ?: selectedDate) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF7ED900),
                            contentColor = Color(0xFF032340)
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("calendar_export_selected_pdf_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF032340))
                        } else {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (range != null) "Export Range PDF" else "Export PDF", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }

    if (showCustomRangeDialog) {
        SentrixCustomDateRangeDialog(
            initialStartIso = activeRange?.startIso ?: selectedDate,
            initialEndIso = activeRange?.endIso ?: selectedDate,
            onDismiss = { showCustomRangeDialog = false },
            onConfirmRange = { s, e ->
                showCustomRangeDialog = false
                applyDateRange(DateRangePreset.CUSTOM, s, e)
            }
        )
    }
}

@Composable
private fun ModuleGroupHeader(
    module: PermitModuleType,
    count: Int,
    modifier: Modifier = Modifier
) {
    val accent = module.accentColor()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.padding(top = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Text(
            text = "${module.displayTitle} ($count)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = accent
        )
    }
}

@Composable
private fun CalendarSelectableRecordCard(
    rec: MergeablePermitRecord,
    checked: Boolean,
    canModify: Boolean,
    onToggleChecked: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = SentinelColors.current
    val accent = rec.module.accentColor()
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (checked) colors.emeraldSoft.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (checked) 1.4.dp else 1.dp,
            color = if (checked) accent else colors.cardBorder
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleChecked(!checked) }
            .testTag("calendar_record_${rec.module.moduleKey}_${rec.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onToggleChecked,
                modifier = Modifier.testTag("calendar_checkbox_${rec.id}")
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = rec.formattedSerial,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent
                    )
                    StatusPill(photoCountLabel(rec.photoIds.size), accent.copy(alpha = 0.12f), accent)
                }
                Text(
                    text = rec.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${rec.location} · By ${rec.submittedByName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (canModify) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit record", tint = colors.emeraldHeader, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete record", tint = colors.openRed, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun CalendarLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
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
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
