package com.example.ui.screens.dailyops

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.dailyops.AuditEditEntry
import com.example.data.dailyops.DailyEditWindowState
import com.example.data.dailyops.DailyLockPolicy
import com.example.data.dailyops.DailyManpowerCalculator
import com.example.data.dailyops.DailyManpowerLog
import com.example.data.dailyops.DailyManpowerRow
import com.example.data.dailyops.DailyPermitCalculator
import com.example.data.dailyops.DailyPermitCustomCategory
import com.example.data.dailyops.DailyPermitCustomConfig
import com.example.data.dailyops.DailyPermitCustomSerializer
import com.example.data.dailyops.DailyPermitLog
import com.example.data.export.DocumentSaveHelper
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.RenameDocumentDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.todayIsoDate
import com.example.ui.shortcuts.AssistantActionRequest
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.DailyOperationsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class EditableCustomCategoryRow(
    val id: String,
    val name: String,
    val dayValue: String,
    val nightValue: String
)

private data class RenameTarget(
    val slotKey: String, // "hot", "gen", "lift", "hgt", "oth", or custom category id
    val currentName: String,
    val isCustom: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyOperationsScreen(
    viewModel: DailyOperationsViewModel,
    currentUid: String,
    isManager: Boolean,
    isSuperAdmin: Boolean = viewModel.isSuperAdmin,
    initialTab: Int = 0,
    actionRequest: AssistantActionRequest? = null
) {
    val rows by viewModel.chronologicalManpowerRows.collectAsStateWithLifecycle()
    val permitLogs by viewModel.dailyPermitLogs.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val colors = SentinelColors.current

    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var editingManpower by remember { mutableStateOf<DailyManpowerLog?>(null) }
    var showManpowerForm by remember { mutableStateOf(false) }
    var editingPermit by remember { mutableStateOf<DailyPermitLog?>(null) }
    var showPermitForm by remember { mutableStateOf(false) }
    var auditHistoryToShow by remember { mutableStateOf<List<AuditEditEntry>?>(null) }
    var pendingExportKind by remember { mutableStateOf<String?>(null) }
    var pendingDeleteManpower by remember { mutableStateOf<DailyManpowerLog?>(null) }
    var pendingDeletePermit by remember { mutableStateOf<DailyPermitLog?>(null) }

    LaunchedEffect(actionRequest?.id) {
        val req = actionRequest ?: return@LaunchedEffect
        val tab = req.targetTab?.coerceIn(0, 1) ?: initialTab.coerceIn(0, 1)
        selectedTab = tab
        if (req.openCreateDialog && isSuperAdmin) {
            if (tab == 0) {
                editingManpower = null
                showManpowerForm = true
            } else {
                editingPermit = null
                showPermitForm = true
            }
        }
    }

    val manpowerXlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentSaveHelper.MIME_XLSX)
    ) { uri -> if (uri != null) viewModel.exportManpowerXlsx(uri) }
    val manpowerPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentSaveHelper.MIME_PDF)
    ) { uri -> if (uri != null) viewModel.exportManpowerPdf(uri) }
    val permitXlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentSaveHelper.MIME_XLSX)
    ) { uri -> if (uri != null) viewModel.exportDailyPermitsXlsx(uri) }
    val permitPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentSaveHelper.MIME_PDF)
    ) { uri -> if (uri != null) viewModel.exportDailyPermitsPdf(uri) }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    if (showManpowerForm && isSuperAdmin) {
        ManpowerEntryFormScreen(
            existing = editingManpower,
            currentUid = currentUid,
            isSuperAdmin = isSuperAdmin,
            isBusy = isBusy,
            onBack = { showManpowerForm = false; editingManpower = null },
            onSave = { dateIso, dStaff, dWorkers, dHrs, nStaff, nWorkers, nHrs, remarks, auditReason ->
                viewModel.saveManpower(dateIso, dStaff, dWorkers, dHrs, nStaff, nWorkers, nHrs, remarks, auditReason) {
                    showManpowerForm = false
                    editingManpower = null
                }
            }
        )
        return
    }

    if (showPermitForm && isSuperAdmin) {
        val initialTemplate = remember(editingPermit?.id) {
            editingPermit?.parsedCustomConfig ?: viewModel.loadPermitCategoryTemplate()
        }
        DailyPermitEntryFormScreen(
            existing = editingPermit,
            initialCustomConfig = initialTemplate,
            currentUid = currentUid,
            isSuperAdmin = isSuperAdmin,
            isBusy = isBusy,
            onBack = { showPermitForm = false; editingPermit = null },
            onSave = { dateIso, customSerial, dHot, dGen, dLift, dHgt, dOth, nHot, nGen, nLift, nHgt, nOth, remarks, customConfig, auditReason ->
                viewModel.savePermitCategoryTemplate(customConfig)
                val customJson = DailyPermitCustomSerializer.encode(customConfig)
                viewModel.saveDailyPermits(
                    dateIso = dateIso,
                    customSerial = customSerial,
                    dayHotWork = dHot,
                    dayGeneralCold = dGen,
                    dayLifting = dLift,
                    dayHeight = dHgt,
                    dayOtherPermits = dOth,
                    nightHotWork = nHot,
                    nightGeneralCold = nGen,
                    nightLifting = nLift,
                    nightHeight = nHgt,
                    nightOtherPermits = nOth,
                    remarks = remarks,
                    customCategoriesJson = customJson,
                    auditReason = auditReason
                ) {
                    showPermitForm = false
                    editingPermit = null
                }
            }
        )
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (isSuperAdmin) {
                FloatingActionButton(
                    onClick = {
                        if (selectedTab == 0) {
                            editingManpower = null
                            showManpowerForm = true
                        } else {
                            editingPermit = null
                            showPermitForm = true
                        }
                    },
                    containerColor = colors.emeraldHeader,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_daily_log_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Log Daily Entry")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Daily Manpower (${rows.size})") },
                    modifier = Modifier.testTag("tab_daily_manpower")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Permit Summary (${permitLogs.size})") },
                    modifier = Modifier.testTag("tab_daily_permits")
                )
            }
            if (isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { pendingExportKind = if (selectedTab == 0) "manpower_xlsx" else "permit_xlsx" },
                    modifier = Modifier.weight(1f).testTag("export_daily_xlsx_button")
                ) {
                    Icon(Icons.Filled.TableView, contentDescription = "Export Excel", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Excel (.xlsx)")
                }
                OutlinedButton(
                    onClick = { pendingExportKind = if (selectedTab == 0) "manpower_pdf" else "permit_pdf" },
                    modifier = Modifier.weight(1f).testTag("export_daily_pdf_button")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = "Export PDF", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF (Landscape)")
                }
            }

            if (!isSuperAdmin) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = colors.amberSoft,
                    border = BorderStroke(1.dp, colors.amberAccent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp)
                        .testTag("daily_ops_view_only_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.AdminPanelSettings,
                            contentDescription = "Super Admin only",
                            tint = colors.amberAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            "View & Export Only · Daily Manpower and Permit Summary updates are restricted to the Super Admin.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (selectedTab == 0) {
                ManpowerTabBody(
                    rows = rows.reversed(),
                    currentUid = currentUid,
                    isSuperAdmin = isSuperAdmin,
                    onEdit = { log -> editingManpower = log; showManpowerForm = true },
                    onViewHistory = { auditHistoryToShow = it },
                    onDelete = { pendingDeleteManpower = it }
                )
            } else {
                DailyPermitTabBody(
                    logs = permitLogs,
                    currentUid = currentUid,
                    isSuperAdmin = isSuperAdmin,
                    onEdit = { log -> editingPermit = log; showPermitForm = true },
                    onViewHistory = { auditHistoryToShow = it },
                    onDelete = { pendingDeletePermit = it }
                )
            }
        }
    }

    pendingDeleteManpower?.let { log ->
        AlertDialog(
            onDismissRequest = { pendingDeleteManpower = null },
            title = { Text("Delete Manpower Log?") },
            text = { Text("Remove the Daily Manpower entry for ${log.displayDate}? This will recalculate cumulative totals.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteManpower(log.id)
                        pendingDeleteManpower = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteManpower = null }) { Text("Cancel") }
            }
        )
    }

    pendingDeletePermit?.let { log ->
        AlertDialog(
            onDismissRequest = { pendingDeletePermit = null },
            title = { Text("Delete Permit Summary?") },
            text = { Text("Remove the Daily Work Permit Summary for ${log.displayDate} (#${log.formattedSerial})?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteDailyPermit(log.id)
                        pendingDeletePermit = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePermit = null }) { Text("Cancel") }
            }
        )
    }

    pendingExportKind?.let { kind ->
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val isXlsx = kind.endsWith("xlsx")
        val defaultName = when (kind) {
            "manpower_xlsx" -> "Daily_Manpower_Register_${todayIsoDate()}"
            "manpower_pdf" -> "Daily_Manpower_Register_${todayIsoDate()}"
            "permit_xlsx" -> "Daily_Work_Permit_Summary_${todayIsoDate()}"
            else -> "Daily_Work_Permit_Summary_${todayIsoDate()}"
        }
        RenameDocumentDialog(
            title = if (isXlsx) "Export Excel Register" else "Export Landscape PDF",
            defaultFileName = defaultName,
            extension = if (isXlsx) "xlsx" else "pdf",
            onDismiss = { pendingExportKind = null },
            onShareNow = { fileName ->
                pendingExportKind = null
                when (kind) {
                    "manpower_xlsx" -> viewModel.shareManpowerXlsx(ctx, fileName)
                    "manpower_pdf" -> viewModel.shareManpowerPdf(ctx, fileName)
                    "permit_xlsx" -> viewModel.shareDailyPermitsXlsx(ctx, fileName)
                    "permit_pdf" -> viewModel.shareDailyPermitsPdf(ctx, fileName)
                }
            },
            onSaveToDevice = { fileName ->
                pendingExportKind = null
                when (kind) {
                    "manpower_xlsx" -> manpowerXlsxLauncher.launch(fileName)
                    "manpower_pdf" -> manpowerPdfLauncher.launch(fileName)
                    "permit_xlsx" -> permitXlsxLauncher.launch(fileName)
                    "permit_pdf" -> permitPdfLauncher.launch(fileName)
                }
            }
        )
    }

    auditHistoryToShow?.let { entries ->
        AlertDialog(
            onDismissRequest = { auditHistoryToShow = null },
            title = { Text("Super-Admin Audit Override History") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    entries.reversed().forEach { e ->
                        val ts = remember(e.editedAtMillis) {
                            SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date(e.editedAtMillis))
                        }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = colors.mutedSurface
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                Text("${e.editedByName} · $ts", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text("Reason: ${e.reason}", style = MaterialTheme.typography.bodySmall)
                                if (e.summary.isNotBlank()) {
                                    Text(e.summary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { auditHistoryToShow = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ManpowerTabBody(
    rows: List<DailyManpowerRow>,
    currentUid: String,
    isSuperAdmin: Boolean,
    onEdit: (DailyManpowerLog) -> Unit,
    onViewHistory: (List<AuditEditEntry>) -> Unit,
    onDelete: (DailyManpowerLog) -> Unit
) {
    val colors = SentinelColors.current
    val latest = rows.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (latest != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = colors.emeraldHeader),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Cumulative Safe Man-Hours",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                        Text(
                            DailyManpowerCalculator.formatNumber(latest.cumulativeManHours),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            Text(
                                "Man-Days: ${latest.cumulativeManDays}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                "Working Days: ${latest.cumulativeWorkingDays}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }

        if (rows.isEmpty()) {
            item {
                EmptyModuleState(
                    icon = Icons.Filled.Groups,
                    title = "No Daily Manpower Logs",
                    subtitle = if (isSuperAdmin) {
                        "Tap + to record today's Day & Night shift personnel and safe man-hours."
                    } else {
                        "Daily manpower logs will appear here once updated by the Super Admin."
                    }
                )
            }
        } else {
            items(rows, key = { it.log.id }) { row ->
                val log = row.log
                val lockState = remember(log.createdAtMillis, log.userId, currentUid, isSuperAdmin) {
                    if (!isSuperAdmin) {
                        DailyEditWindowState.ReadOnlyOtherMember
                    } else {
                        DailyLockPolicy.evaluate(log.createdAtMillis, log.userId, currentUid, isManager = true)
                    }
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(log.displayDate, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "By ${log.submittedByName.ifBlank { "Super Admin" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LockStatusBadge(lockState)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricMini("Day Shift", "${log.dayStaff}S + ${log.dayWorkers}W · ${DailyManpowerCalculator.formatPlainNumber(log.dayManHours)} mh")
                            MetricMini("Night Shift", "${log.nightStaff}S + ${log.nightWorkers}W · ${DailyManpowerCalculator.formatPlainNumber(log.nightManHours)} mh")
                        }
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = colors.cardBorder)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Total: ${log.manDaysPerDay} personnel · ${DailyManpowerCalculator.formatNumber(log.totalManHoursPerDay)} man-hrs",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.emeraldHeader,
                                modifier = Modifier.weight(1f)
                            )
                            Row {
                                if (log.editHistory.isNotEmpty()) {
                                    IconButton(onClick = { onViewHistory(log.editHistory) }) {
                                        Icon(Icons.Filled.History, contentDescription = "Audit history", tint = colors.amberAccent)
                                    }
                                }
                                if (isSuperAdmin) {
                                    IconButton(
                                        onClick = { onEdit(log) },
                                        modifier = Modifier.testTag("edit_manpower_${log.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit manpower log")
                                    }
                                    IconButton(
                                        onClick = { onDelete(log) },
                                        modifier = Modifier.testTag("delete_manpower_${log.id}")
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete manpower log", tint = colors.danger)
                                    }
                                }
                            }
                        }
                        if (log.remarks.isNotBlank()) {
                            Text(log.remarks, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyPermitTabBody(
    logs: List<DailyPermitLog>,
    currentUid: String,
    isSuperAdmin: Boolean,
    onEdit: (DailyPermitLog) -> Unit,
    onViewHistory: (List<AuditEditEntry>) -> Unit,
    onDelete: (DailyPermitLog) -> Unit
) {
    val colors = SentinelColors.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (logs.isEmpty()) {
            item {
                EmptyModuleState(
                    icon = Icons.Filled.AssignmentTurnedIn,
                    title = "No Daily Permit Summaries",
                    subtitle = if (isSuperAdmin) {
                        "Tap + to record Day & Night shift permit counts and add custom permit categories."
                    } else {
                        "Daily work permit summaries will appear here once updated by the Super Admin."
                    }
                )
            }
        } else {
            items(logs, key = { it.id }) { log ->
                val cfg = remember(log.customCategoriesJson) { log.parsedCustomConfig }
                val lockState = remember(log.createdAtMillis, log.userId, currentUid, isSuperAdmin) {
                    if (!isSuperAdmin) {
                        DailyEditWindowState.ReadOnlyOtherMember
                    } else {
                        DailyLockPolicy.evaluate(log.createdAtMillis, log.userId, currentUid, isManager = true)
                    }
                }
                val dayExtraSummary = cfg.extraCategories
                    .filter { it.dayCount > 0 }
                    .joinToString(" · ") { "${it.name} ${it.dayCount}" }
                val nightExtraSummary = cfg.extraCategories
                    .filter { it.nightCount > 0 }
                    .joinToString(" · ") { "${it.name} ${it.nightCount}" }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("${log.displayDate}  (#${log.formattedSerial})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "By ${log.submittedByName.ifBlank { "Super Admin" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LockStatusBadge(lockState)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            buildString {
                                append("Day (${log.totalDayPermits}): ")
                                append("${cfg.hotWorkLabel} ${log.dayHotWork} · ${cfg.generalColdLabel} ${log.dayGeneralCold} · ")
                                append("${cfg.liftingLabel} ${log.dayLifting} · ${cfg.heightLabel} ${log.dayHeight} · ${cfg.otherLabel} ${log.dayOtherPermits}")
                                if (dayExtraSummary.isNotBlank()) append(" · $dayExtraSummary")
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            buildString {
                                append("Night (${log.totalNightPermits}): ")
                                append("${cfg.hotWorkLabel} ${log.nightHotWork} · ${cfg.generalColdLabel} ${log.nightGeneralCold} · ")
                                append("${cfg.liftingLabel} ${log.nightLifting} · ${cfg.heightLabel} ${log.nightHeight} · ${cfg.otherLabel} ${log.nightOtherPermits}")
                                if (nightExtraSummary.isNotBlank()) append(" · $nightExtraSummary")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (log.remarks.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(log.remarks, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = "Grand Total: ${log.grandTotal} Permits",
                                containerColor = colors.emeraldSoft,
                                contentColor = colors.emeraldHeader
                            )
                            Row {
                                if (log.editHistory.isNotEmpty()) {
                                    IconButton(onClick = { onViewHistory(log.editHistory) }) {
                                        Icon(Icons.Filled.History, contentDescription = "Audit history", tint = colors.amberAccent)
                                    }
                                }
                                if (isSuperAdmin) {
                                    IconButton(
                                        onClick = { onEdit(log) },
                                        modifier = Modifier.testTag("edit_daily_permit_${log.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit permit log")
                                    }
                                    IconButton(
                                        onClick = { onDelete(log) },
                                        modifier = Modifier.testTag("delete_daily_permit_${log.id}")
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete permit log", tint = colors.danger)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LockStatusBadge(state: DailyEditWindowState) {
    val colors = SentinelColors.current
    when (state) {
        is DailyEditWindowState.EditableWithinWindow -> StatusPill(
            label = DailyLockPolicy.formatRemaining(state.remainingMillis),
            containerColor = colors.emeraldSoft,
            contentColor = colors.emeraldHeader
        )
        DailyEditWindowState.ManagerAuditOverrideRequired -> StatusPill(
            label = "Audit Edit",
            containerColor = colors.amberSoft,
            contentColor = colors.amberAccent
        )
        DailyEditWindowState.LockedAfter24Hours -> Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = colors.danger, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("Locked (24h)", style = MaterialTheme.typography.labelSmall, color = colors.danger, fontWeight = FontWeight.Bold)
        }
        DailyEditWindowState.ReadOnlyOtherMember -> StatusPill(
            label = "View Only",
            containerColor = colors.mutedSurface,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MetricMini(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManpowerEntryFormScreen(
    existing: DailyManpowerLog?,
    currentUid: String,
    isSuperAdmin: Boolean,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSave: (String, Int, Int, Double, Int, Int, Double, String, String) -> Unit
) {
    BackHandler { onBack() }
    val colors = SentinelColors.current
    val focusManager = LocalFocusManager.current
    val lockState = remember(existing, currentUid, isSuperAdmin) {
        if (existing == null) DailyEditWindowState.EditableWithinWindow(0L)
        else DailyLockPolicy.evaluate(existing.createdAtMillis, existing.userId, currentUid, isManager = isSuperAdmin)
    }

    var dateIso by remember { mutableStateOf(existing?.dateIso ?: todayIsoDate()) }
    var dayStaff by remember { mutableStateOf((existing?.dayStaff ?: 0).toString()) }
    var dayWorkers by remember { mutableStateOf((existing?.dayWorkers ?: 0).toString()) }
    var dayHrs by remember { mutableStateOf(if (existing != null) DailyManpowerCalculator.formatPlainNumber(existing.dayWorkingHours) else "8") }
    var nightStaff by remember { mutableStateOf((existing?.nightStaff ?: 0).toString()) }
    var nightWorkers by remember { mutableStateOf((existing?.nightWorkers ?: 0).toString()) }
    var nightHrs by remember { mutableStateOf(if (existing != null) DailyManpowerCalculator.formatPlainNumber(existing.nightWorkingHours) else "0") }
    var remarks by remember { mutableStateOf(existing?.remarks.orEmpty()) }
    var auditReason by remember { mutableStateOf("") }

    val preview = DailyManpowerCalculator.calculate(
        dayStaff.toIntOrNull() ?: 0,
        dayWorkers.toIntOrNull() ?: 0,
        dayHrs.toDoubleOrNull() ?: 0.0,
        nightStaff.toIntOrNull() ?: 0,
        nightWorkers.toIntOrNull() ?: 0,
        nightHrs.toDoubleOrNull() ?: 0.0
    )

    Scaffold(
        contentWindowInsets = WindowInsets.systemBars,
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "Log Daily Manpower" else "Edit Manpower · ${existing.displayDate}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IsoDatePickerField(
                label = "Date",
                isoDate = dateIso,
                onDateSelected = { dateIso = it },
                enabled = existing == null
            )

            Text("Day Shift", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(
                    label = "Staff (A)",
                    value = dayStaff,
                    onChange = { dayStaff = it },
                    modifier = Modifier.weight(1f).testTag("manpower_day_staff"),
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
                NumField(
                    label = "Workers (B)",
                    value = dayWorkers,
                    onChange = { dayWorkers = it },
                    modifier = Modifier.weight(1f).testTag("manpower_day_workers"),
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
                NumField(
                    label = "Hours (E)",
                    value = dayHrs,
                    onChange = { dayHrs = it },
                    modifier = Modifier.weight(1f).testTag("manpower_day_hours"),
                    decimal = true,
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
            }

            Text("Night Shift", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(
                    label = "Staff (C)",
                    value = nightStaff,
                    onChange = { nightStaff = it },
                    modifier = Modifier.weight(1f).testTag("manpower_night_staff"),
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
                NumField(
                    label = "Workers (D)",
                    value = nightWorkers,
                    onChange = { nightWorkers = it },
                    modifier = Modifier.weight(1f).testTag("manpower_night_workers"),
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
                NumField(
                    label = "Hours (G)",
                    value = nightHrs,
                    onChange = { nightHrs = it },
                    modifier = Modifier.weight(1f).testTag("manpower_night_hours"),
                    decimal = true,
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = colors.emeraldSoft),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Live Corporate Formula Preview", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
                    Text("Day Man-Hours (F): ${DailyManpowerCalculator.formatNumber(preview.dayManHours)}", style = MaterialTheme.typography.bodySmall)
                    Text("Night Man-Hours (H): ${DailyManpowerCalculator.formatNumber(preview.nightManHours)}", style = MaterialTheme.typography.bodySmall)
                    Text("Man-Days / Day: ${preview.manDaysPerDay}   |   Working Hrs/Day: ${DailyManpowerCalculator.formatPlainNumber(preview.workingHoursPerDay)}", style = MaterialTheme.typography.bodySmall)
                    Text("Total Safe Man-Hours: ${DailyManpowerCalculator.formatNumber(preview.totalManHoursPerDay)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
                }
            }

            OutlinedTextField(
                value = remarks,
                onValueChange = { remarks = it },
                label = { Text("Remarks / Shift Notes") },
                minLines = 2,
                keyboardOptions = KeyboardOptions(
                    imeAction = if (lockState.requiresAuditReason) ImeAction.Next else ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Next) },
                    onDone = { focusManager.clearFocus() }
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (lockState.requiresAuditReason) {
                OutlinedTextField(
                    value = auditReason,
                    onValueChange = { auditReason = it },
                    label = { Text("Super-Admin Audit Override Reason (Required after 24h)") },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().testTag("manpower_audit_reason_input")
                )
            }

            val canSubmit = !isBusy && (!lockState.requiresAuditReason || auditReason.trim().length >= 4)
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSave(
                        dateIso,
                        dayStaff.toIntOrNull() ?: 0,
                        dayWorkers.toIntOrNull() ?: 0,
                        dayHrs.toDoubleOrNull() ?: 0.0,
                        nightStaff.toIntOrNull() ?: 0,
                        nightWorkers.toIntOrNull() ?: 0,
                        nightHrs.toDoubleOrNull() ?: 0.0,
                        remarks,
                        auditReason
                    )
                },
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_manpower_button")
            ) {
                Text(if (existing == null) "Save Daily Manpower" else "Update Manpower Log")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DailyPermitEntryFormScreen(
    existing: DailyPermitLog?,
    initialCustomConfig: DailyPermitCustomConfig,
    currentUid: String,
    isSuperAdmin: Boolean,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSave: (String, String, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, String, DailyPermitCustomConfig, String) -> Unit
) {
    BackHandler { onBack() }
    val colors = SentinelColors.current
    val focusManager = LocalFocusManager.current
    val lockState = remember(existing, currentUid, isSuperAdmin) {
        if (existing == null) DailyEditWindowState.EditableWithinWindow(0L)
        else DailyLockPolicy.evaluate(existing.createdAtMillis, existing.userId, currentUid, isManager = isSuperAdmin)
    }

    var dateIso by remember { mutableStateOf(existing?.dateIso ?: todayIsoDate()) }
    var customSerial by remember { mutableStateOf(existing?.customSerial.orEmpty()) }

    // Editable labels for the 5 core permit categories
    var hotWorkLabel by remember { mutableStateOf(initialCustomConfig.hotWorkLabel) }
    var generalColdLabel by remember { mutableStateOf(initialCustomConfig.generalColdLabel) }
    var liftingLabel by remember { mutableStateOf(initialCustomConfig.liftingLabel) }
    var heightLabel by remember { mutableStateOf(initialCustomConfig.heightLabel) }
    var otherLabel by remember { mutableStateOf(initialCustomConfig.otherLabel) }

    // Dynamic + custom permit categories
    val extraCategories = remember {
        mutableStateListOf<EditableCustomCategoryRow>().apply {
            initialCustomConfig.extraCategories.forEach { cat ->
                add(
                    EditableCustomCategoryRow(
                        id = cat.id,
                        name = cat.name,
                        dayValue = cat.dayCount.toString(),
                        nightValue = cat.nightCount.toString()
                    )
                )
            }
        }
    }

    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<RenameTarget?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    var dHot by remember { mutableStateOf((existing?.dayHotWork ?: 0).toString()) }
    var dGen by remember { mutableStateOf((existing?.dayGeneralCold ?: 0).toString()) }
    var dLift by remember { mutableStateOf((existing?.dayLifting ?: 0).toString()) }
    var dHgt by remember { mutableStateOf((existing?.dayHeight ?: 0).toString()) }
    var dOth by remember { mutableStateOf((existing?.dayOtherPermits ?: 0).toString()) }
    var nHot by remember { mutableStateOf((existing?.nightHotWork ?: 0).toString()) }
    var nGen by remember { mutableStateOf((existing?.nightGeneralCold ?: 0).toString()) }
    var nLift by remember { mutableStateOf((existing?.nightLifting ?: 0).toString()) }
    var nHgt by remember { mutableStateOf((existing?.nightHeight ?: 0).toString()) }
    var nOth by remember { mutableStateOf((existing?.nightOtherPermits ?: 0).toString()) }
    var remarks by remember { mutableStateOf(existing?.remarks.orEmpty()) }
    var auditReason by remember { mutableStateOf("") }

    val extraDayTotal = extraCategories.sumOf { it.dayValue.toIntOrNull() ?: 0 }
    val extraNightTotal = extraCategories.sumOf { it.nightValue.toIntOrNull() ?: 0 }

    val (dayTotal, nightTotal, grandTotal) = DailyPermitCalculator.computeTotals(
        dHot.toIntOrNull() ?: 0, dGen.toIntOrNull() ?: 0, dLift.toIntOrNull() ?: 0,
        dHgt.toIntOrNull() ?: 0, dOth.toIntOrNull() ?: 0,
        nHot.toIntOrNull() ?: 0, nGen.toIntOrNull() ?: 0, nLift.toIntOrNull() ?: 0,
        nHgt.toIntOrNull() ?: 0, nOth.toIntOrNull() ?: 0,
        extraDay = extraDayTotal,
        extraNight = extraNightTotal
    )

    Scaffold(
        contentWindowInsets = WindowInsets.systemBars,
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "Log Daily Work Permits" else "Edit Permits · ${existing.displayDate}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IsoDatePickerField(label = "Date", isoDate = dateIso, onDateSelected = { dateIso = it }, enabled = existing == null)

            OutlinedTextField(
                value = customSerial,
                onValueChange = { customSerial = it },
                label = { Text("Custom Serial No. (optional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                modifier = Modifier.fillMaxWidth().testTag("permit_custom_serial_input")
            )

            // Customizable Permit Category Tabs + Add (+) button + Editable Renaming
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = colors.mutedSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Permit Categories (Tap any tab to rename)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.emeraldHeader
                            )
                            Text(
                                "Use + to add custom permit types · Press Next on keyboard to jump fields",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AssistChip(
                            onClick = {
                                newCategoryName = ""
                                showAddCategoryDialog = true
                            },
                            label = { Text("+ Add Category", fontWeight = FontWeight.Bold) },
                            leadingIcon = {
                                Icon(Icons.Filled.Add, contentDescription = "Add permit category", modifier = Modifier.size(16.dp))
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = colors.emeraldHeader,
                                labelColor = MaterialTheme.colorScheme.onPrimary,
                                leadingIconContentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("add_custom_permit_category_button")
                        )

                        val coreChips = listOf(
                            Triple("hot", hotWorkLabel, false),
                            Triple("gen", generalColdLabel, false),
                            Triple("lift", liftingLabel, false),
                            Triple("hgt", heightLabel, false),
                            Triple("oth", otherLabel, false)
                        )
                        coreChips.forEach { (key, lbl, _) ->
                            InputChip(
                                selected = false,
                                onClick = {
                                    renameTarget = RenameTarget(key, lbl, isCustom = false)
                                    renameDraft = lbl
                                },
                                label = { Text(lbl) },
                                trailingIcon = {
                                    Icon(Icons.Filled.Edit, contentDescription = "Rename $lbl", modifier = Modifier.size(14.dp))
                                },
                                modifier = Modifier.testTag("rename_permit_cat_$key")
                            )
                        }
                        extraCategories.forEach { extra ->
                            InputChip(
                                selected = true,
                                onClick = {
                                    renameTarget = RenameTarget(extra.id, extra.name, isCustom = true)
                                    renameDraft = extra.name
                                },
                                label = { Text(extra.name) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Edit or remove ${extra.name}",
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                modifier = Modifier.testTag("custom_permit_cat_${extra.id}")
                            )
                        }
                    }
                }
            }

            Text("Day Shift Permits (Total: $dayTotal)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(
                    label = hotWorkLabel,
                    value = dHot,
                    onChange = { dHot = it },
                    modifier = Modifier.weight(1f).testTag("day_permit_hot"),
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
                NumField(
                    label = generalColdLabel,
                    value = dGen,
                    onChange = { dGen = it },
                    modifier = Modifier.weight(1f).testTag("day_permit_gen"),
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
                NumField(
                    label = liftingLabel,
                    value = dLift,
                    onChange = { dLift = it },
                    modifier = Modifier.weight(1f).testTag("day_permit_lift"),
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(
                    label = heightLabel,
                    value = dHgt,
                    onChange = { dHgt = it },
                    modifier = Modifier.weight(1f).testTag("day_permit_hgt"),
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
                NumField(
                    label = otherLabel,
                    value = dOth,
                    onChange = { dOth = it },
                    modifier = Modifier.weight(1f).testTag("day_permit_oth"),
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
            }
            if (extraCategories.isNotEmpty()) {
                extraCategories.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { cat ->
                            val idx = extraCategories.indexOfFirst { it.id == cat.id }
                            NumField(
                                label = cat.name,
                                value = cat.dayValue,
                                onChange = { updated ->
                                    if (idx >= 0) extraCategories[idx] = extraCategories[idx].copy(dayValue = updated)
                                },
                                modifier = Modifier.weight(1f).testTag("day_custom_${cat.id}"),
                                imeAction = ImeAction.Next,
                                onNext = { focusManager.moveFocus(FocusDirection.Next) }
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            Text("Night Shift Permits (Total: $nightTotal)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(
                    label = hotWorkLabel,
                    value = nHot,
                    onChange = { nHot = it },
                    modifier = Modifier.weight(1f).testTag("night_permit_hot"),
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
                NumField(
                    label = generalColdLabel,
                    value = nGen,
                    onChange = { nGen = it },
                    modifier = Modifier.weight(1f).testTag("night_permit_gen"),
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
                NumField(
                    label = liftingLabel,
                    value = nLift,
                    onChange = { nLift = it },
                    modifier = Modifier.weight(1f).testTag("night_permit_lift"),
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(
                    label = heightLabel,
                    value = nHgt,
                    onChange = { nHgt = it },
                    modifier = Modifier.weight(1f).testTag("night_permit_hgt"),
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
                NumField(
                    label = otherLabel,
                    value = nOth,
                    onChange = { nOth = it },
                    modifier = Modifier.weight(1f).testTag("night_permit_oth"),
                    imeAction = ImeAction.Next,
                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                )
            }
            if (extraCategories.isNotEmpty()) {
                extraCategories.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { cat ->
                            val idx = extraCategories.indexOfFirst { it.id == cat.id }
                            NumField(
                                label = cat.name,
                                value = cat.nightValue,
                                onChange = { updated ->
                                    if (idx >= 0) extraCategories[idx] = extraCategories[idx].copy(nightValue = updated)
                                },
                                modifier = Modifier.weight(1f).testTag("night_custom_${cat.id}"),
                                imeAction = ImeAction.Next,
                                onNext = { focusManager.moveFocus(FocusDirection.Next) }
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            Surface(shape = MaterialTheme.shapes.medium, color = colors.emeraldSoft) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Grand Total Issued", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
                    Text("$grandTotal Permits", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = colors.emeraldHeader)
                }
            }

            OutlinedTextField(
                value = remarks,
                onValueChange = { remarks = it },
                label = { Text("Remarks") },
                minLines = 2,
                keyboardOptions = KeyboardOptions(
                    imeAction = if (lockState.requiresAuditReason) ImeAction.Next else ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Next) },
                    onDone = { focusManager.clearFocus() }
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (lockState.requiresAuditReason) {
                OutlinedTextField(
                    value = auditReason,
                    onValueChange = { auditReason = it },
                    label = { Text("Super-Admin Audit Override Reason (Required after 24h)") },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().testTag("permit_audit_reason_input")
                )
            }

            val canSubmit = !isBusy && (!lockState.requiresAuditReason || auditReason.trim().length >= 4)
            Button(
                onClick = {
                    focusManager.clearFocus()
                    val customConfig = DailyPermitCustomConfig(
                        hotWorkLabel = hotWorkLabel.trim().ifEmpty { "Hot Work" },
                        generalColdLabel = generalColdLabel.trim().ifEmpty { "Gen/Cold" },
                        liftingLabel = liftingLabel.trim().ifEmpty { "Lifting" },
                        heightLabel = heightLabel.trim().ifEmpty { "Height" },
                        otherLabel = otherLabel.trim().ifEmpty { "Other" },
                        extraCategories = extraCategories.map {
                            DailyPermitCustomCategory(
                                id = it.id,
                                name = it.name.trim(),
                                dayCount = it.dayValue.toIntOrNull() ?: 0,
                                nightCount = it.nightValue.toIntOrNull() ?: 0
                            )
                        }
                    )
                    onSave(
                        dateIso, customSerial,
                        dHot.toIntOrNull() ?: 0, dGen.toIntOrNull() ?: 0, dLift.toIntOrNull() ?: 0,
                        dHgt.toIntOrNull() ?: 0, dOth.toIntOrNull() ?: 0,
                        nHot.toIntOrNull() ?: 0, nGen.toIntOrNull() ?: 0, nLift.toIntOrNull() ?: 0,
                        nHgt.toIntOrNull() ?: 0, nOth.toIntOrNull() ?: 0,
                        remarks, customConfig, auditReason
                    )
                },
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_daily_permits_button")
            ) {
                Text(if (existing == null) "Save Daily Permit Summary" else "Update Permit Summary")
            }
        }
    }

    if (showAddCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showAddCategoryDialog = false },
            title = { Text("Add Custom Permit Category") },
            text = {
                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = { newCategoryName = it.take(36) },
                    label = { Text("Category Name (e.g., Confined Space, Electrical)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_permit_category_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = newCategoryName.trim()
                        if (clean.isNotEmpty() && extraCategories.size < 15) {
                            extraCategories.add(
                                EditableCustomCategoryRow(
                                    id = "cat_${System.currentTimeMillis()}",
                                    name = clean,
                                    dayValue = "0",
                                    nightValue = "0"
                                )
                            )
                            showAddCategoryDialog = false
                        }
                    },
                    enabled = newCategoryName.trim().isNotEmpty(),
                    modifier = Modifier.testTag("confirm_add_permit_category_button")
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategoryDialog = false }) { Text("Cancel") }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(if (target.isCustom) "Edit Custom Category" else "Rename Permit Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it.take(36) },
                        label = { Text("Category Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("rename_permit_category_input")
                    )
                    if (target.isCustom) {
                        OutlinedButton(
                            onClick = {
                                extraCategories.removeAll { it.id == target.slotKey }
                                renameTarget = null
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Remove Category")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = renameDraft.trim()
                        if (clean.isNotEmpty()) {
                            when (target.slotKey) {
                                "hot" -> hotWorkLabel = clean
                                "gen" -> generalColdLabel = clean
                                "lift" -> liftingLabel = clean
                                "hgt" -> heightLabel = clean
                                "oth" -> otherLabel = clean
                                else -> {
                                    val idx = extraCategories.indexOfFirst { it.id == target.slotKey }
                                    if (idx >= 0) {
                                        extraCategories[idx] = extraCategories[idx].copy(name = clean)
                                    }
                                }
                            }
                            renameTarget = null
                        }
                    },
                    enabled = renameDraft.trim().isNotEmpty(),
                    modifier = Modifier.testTag("confirm_rename_permit_category_button")
                ) { Text("Save Name") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun NumField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    decimal: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    onNext: () -> Unit = {},
    onDone: () -> Unit = {}
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            val filtered = raw.filter { it.isDigit() || (decimal && it == '.') }
            val normalized = when {
                decimal && filtered.count { it == '.' } > 1 -> value
                value == "0" && filtered.length == 2 && filtered.startsWith("0") && filtered[1].isDigit() ->
                    filtered.substring(1)
                value == "0" && filtered.length == 2 && filtered.endsWith("0") && filtered[0].isDigit() ->
                    filtered.substring(0, 1)
                else -> filtered
            }
            onChange(normalized)
        },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(
            onNext = { onNext() },
            onDone = { onDone() }
        ),
        modifier = modifier
    )
}
