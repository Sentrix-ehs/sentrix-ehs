package com.example.ui.screens.incidents

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BuildCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.export.DocumentSaveHelper
import com.example.data.incidents.CapaDetails
import com.example.data.incidents.CapaRecord
import com.example.data.incidents.ControlHierarchy
import com.example.data.incidents.CorrectiveActionItem
import com.example.data.incidents.IncidentSeverity
import com.example.data.incidents.IncidentStatus
import com.example.data.incidents.NearMissDetails
import com.example.data.incidents.NearMissRecord
import com.example.data.incidents.PreventiveActionItem
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.RenameDocumentDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.currentTimeDisplay
import com.example.ui.components.todayIsoDate
import com.example.ui.theme.SentinelColors
import com.example.ui.shortcuts.AssistantActionRequest
import com.example.ui.viewmodel.IncidentSafetyViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearMissCapaScreen(
    viewModel: IncidentSafetyViewModel,
    currentUid: String,
    isManager: Boolean,
    initialTab: Int = 0,
    actionRequest: AssistantActionRequest? = null
) {
    val nearMisses by viewModel.nearMisses.collectAsStateWithLifecycle()
    val capas by viewModel.capas.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val colors = SentinelColors.current

    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var editingNm by remember { mutableStateOf<NearMissRecord?>(null) }
    var showNmForm by remember { mutableStateOf(false) }
    var editingCapa by remember { mutableStateOf<CapaRecord?>(null) }
    var seedFromNm by remember { mutableStateOf<NearMissRecord?>(null) }
    var showCapaForm by remember { mutableStateOf(false) }
    var exportDialogKind by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(actionRequest?.id) {
        val req = actionRequest ?: return@LaunchedEffect
        val tab = req.targetTab?.coerceIn(0, 1) ?: selectedTab
        selectedTab = tab
        if (req.openCreateDialog) {
            if (tab == 0) {
                editingNm = null
                showNmForm = true
            } else {
                editingCapa = null
                seedFromNm = null
                showCapaForm = true
            }
        }
    }

    val nmXlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentSaveHelper.MIME_XLSX)
    ) { uri -> if (uri != null) viewModel.exportNearMissXlsx(uri) }
    val capaXlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentSaveHelper.MIME_XLSX)
    ) { uri -> if (uri != null) viewModel.exportCapaXlsx(uri) }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    if (showNmForm) {
        NearMissFormScreen(
            existing = editingNm,
            isBusy = isBusy,
            onBack = { showNmForm = false; editingNm = null },
            onSave = { customSerial, date, time, title, location, dept, reportedBy, sev, status, desc, details ->
                viewModel.saveNearMiss(editingNm, customSerial, date, time, title, location, dept, reportedBy, sev, status, desc, details) {
                    showNmForm = false
                    editingNm = null
                }
            }
        )
        return
    }

    if (showCapaForm) {
        CapaFormScreen(
            existing = editingCapa,
            linkedNearMiss = seedFromNm,
            isBusy = isBusy,
            onBack = { showCapaForm = false; editingCapa = null; seedFromNm = null },
            onSave = { customSerial, srcType, srcId, srcSerial, title, dateRaised, location, sev, status, problem, details ->
                viewModel.saveCapa(editingCapa, customSerial, srcType, srcId, srcSerial, title, dateRaised, location, sev, status, problem, details) {
                    showCapaForm = false
                    editingCapa = null
                    seedFromNm = null
                }
            }
        )
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) {
                        editingNm = null; showNmForm = true
                    } else {
                        editingCapa = null; seedFromNm = null; showCapaForm = true
                    }
                },
                containerColor = colors.emeraldHeader,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_incident_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Log Near Miss or CAPA")
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Near Miss (${nearMisses.size})") },
                    modifier = Modifier.testTag("tab_near_miss")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("CAPA (${capas.size})") },
                    modifier = Modifier.testTag("tab_capa")
                )
            }
            if (isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = { exportDialogKind = if (selectedTab == 0) "nm" else "capa" },
                    modifier = Modifier.testTag("export_incident_xlsx_button")
                ) {
                    Icon(Icons.Filled.TableView, contentDescription = "Export Excel", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export Excel (.xlsx)")
                }
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (nearMisses.isEmpty()) {
                        item {
                            EmptyModuleState(
                                icon = Icons.Filled.ReportProblem,
                                title = "No Near Miss Reports",
                                subtitle = "Tap + to report a near miss with 5-Why root cause analysis and containment."
                            )
                        }
                    } else {
                        items(nearMisses, key = { it.id }) { nm ->
                            val canModify = isManager || nm.userId == currentUid
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, colors.cardBorder),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(nm.formattedSerial, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            SeverityBadge(nm.severity)
                                            IncidentStatusBadge(nm.status)
                                        }
                                    }
                                    Text(nm.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${nm.displayDate} ${nm.time} · ${nm.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(nm.description, style = MaterialTheme.typography.bodySmall, maxLines = 3)
                                    if (nm.details.rootCauseSummary.isNotBlank()) {
                                        Text("Root Cause: ${nm.details.rootCauseSummary}", style = MaterialTheme.typography.labelSmall, color = colors.emeraldHeader)
                                    }
                                    HorizontalDivider(color = colors.cardBorder)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                editingCapa = null
                                                seedFromNm = nm
                                                selectedTab = 1
                                                showCapaForm = true
                                            }
                                        ) {
                                            Icon(Icons.Filled.Link, contentDescription = "Create CAPA", modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Create CAPA")
                                        }
                                        Row {
                                            if (canModify) {
                                                IconButton(onClick = { editingNm = nm; showNmForm = true }) {
                                                    Icon(Icons.Filled.Edit, contentDescription = "Edit near miss")
                                                }
                                                IconButton(onClick = { viewModel.deleteNearMiss(nm.id) }) {
                                                    Icon(Icons.Filled.Delete, contentDescription = "Delete near miss", tint = colors.danger)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (capas.isEmpty()) {
                        item {
                            EmptyModuleState(
                                icon = Icons.Filled.BuildCircle,
                                title = "No CAPA Records",
                                subtitle = "Tap + to open a Corrective & Preventive Action tracker or link one from a Near Miss."
                            )
                        }
                    } else {
                        items(capas, key = { it.id }) { capa ->
                            val canModify = isManager || capa.userId == currentUid
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, colors.cardBorder),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(capa.formattedSerial, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            SeverityBadge(capa.severity)
                                            IncidentStatusBadge(capa.status)
                                        }
                                    }
                                    if (capa.linkedSourceSerial.isNotBlank()) {
                                        StatusPill(
                                            label = "Linked: ${capa.linkedSourceSerial}",
                                            containerColor = colors.emeraldSoft,
                                            contentColor = colors.emeraldHeader
                                        )
                                    }
                                    Text(capa.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${capa.displayDate} · ${capa.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(capa.problemStatement, style = MaterialTheme.typography.bodySmall, maxLines = 3)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Actions: ${capa.totalActionsCount} (${capa.openActionsCount} open)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.emeraldHeader
                                        )
                                        if (canModify) {
                                            Row {
                                                IconButton(onClick = { editingCapa = capa; seedFromNm = null; showCapaForm = true }) {
                                                    Icon(Icons.Filled.Edit, contentDescription = "Edit CAPA")
                                                }
                                                IconButton(onClick = { viewModel.deleteCapa(capa.id) }) {
                                                    Icon(Icons.Filled.Delete, contentDescription = "Delete CAPA", tint = colors.danger)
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
        }
    }

    exportDialogKind?.let { kind ->
        val ctx = androidx.compose.ui.platform.LocalContext.current
        RenameDocumentDialog(
            title = if (kind == "nm") "Export Near Miss Register" else "Export CAPA Tracker",
            defaultFileName = if (kind == "nm") "Near_Miss_Register_${todayIsoDate()}" else "CAPA_Tracker_${todayIsoDate()}",
            extension = "xlsx",
            onDismiss = { exportDialogKind = null },
            onShareNow = { fileName ->
                exportDialogKind = null
                if (kind == "nm") viewModel.shareNearMissXlsx(ctx, fileName)
                else viewModel.shareCapaXlsx(ctx, fileName)
            },
            onSaveToDevice = { fileName ->
                exportDialogKind = null
                if (kind == "nm") nmXlsxLauncher.launch(fileName) else capaXlsxLauncher.launch(fileName)
            }
        )
    }
}

@Composable
private fun SeverityBadge(severity: IncidentSeverity) {
    val colors = SentinelColors.current
    val (bg, fg) = when (severity) {
        IncidentSeverity.CRITICAL -> colors.dangerSoft to colors.danger
        IncidentSeverity.HIGH -> colors.amberSoft to colors.amberAccent
        IncidentSeverity.MEDIUM -> colors.mutedSurface to MaterialTheme.colorScheme.onSurface
        IncidentSeverity.LOW -> colors.emeraldSoft to colors.emeraldHeader
    }
    StatusPill(severity.label, bg, fg)
}

@Composable
private fun IncidentStatusBadge(status: IncidentStatus) {
    val colors = SentinelColors.current
    val (bg, fg) = when (status) {
        IncidentStatus.OPEN -> colors.dangerSoft to colors.danger
        IncidentStatus.IN_PROGRESS -> colors.amberSoft to colors.amberAccent
        IncidentStatus.CLOSED -> colors.emeraldSoft to colors.emeraldHeader
    }
    StatusPill(status.label, bg, fg)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NearMissFormScreen(
    existing: NearMissRecord?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSave: (String, String, String, String, String, String, String, IncidentSeverity, IncidentStatus, String, NearMissDetails) -> Unit
) {
    BackHandler { onBack() }
    val colors = SentinelColors.current
    var customSerial by remember { mutableStateOf(existing?.customSerial.orEmpty()) }
    var date by remember { mutableStateOf(existing?.date ?: todayIsoDate()) }
    var time by remember { mutableStateOf(existing?.time?.ifBlank { currentTimeDisplay() } ?: currentTimeDisplay()) }
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var location by remember { mutableStateOf(existing?.location.orEmpty()) }
    var department by remember { mutableStateOf(existing?.department.orEmpty()) }
    var reportedBy by remember { mutableStateOf(existing?.reportedBy.orEmpty()) }
    var severity by remember { mutableStateOf(existing?.severity ?: IncidentSeverity.MEDIUM) }
    var status by remember { mutableStateOf(existing?.status ?: IncidentStatus.OPEN) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var hazardsText by remember { mutableStateOf(existing?.details?.hazards?.joinToString(", ").orEmpty()) }
    var factorsText by remember { mutableStateOf(existing?.details?.contributingFactors?.joinToString(", ").orEmpty()) }
    var containment by remember { mutableStateOf(existing?.details?.immediateContainment.orEmpty()) }
    val fiveWhys = remember {
        mutableStateListOf<String>().apply {
            val init = existing?.details?.fiveWhys.orEmpty()
            for (i in 0 until 5) add(init.getOrElse(i) { "" })
        }
    }
    var rootCause by remember { mutableStateOf(existing?.details?.rootCauseSummary.orEmpty()) }

    Scaffold(
        contentWindowInsets = WindowInsets.systemBars,
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "Log Near Miss" else "Edit ${existing.formattedSerial}") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } }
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
            OutlinedTextField(value = customSerial, onValueChange = { customSerial = it }, label = { Text("Custom Serial (optional, auto NM-0001)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IsoDatePickerField(label = "Date", isoDate = date, onDateSelected = { date = it }, modifier = Modifier.weight(1.4f))
                OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("Time") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Event Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("nm_title_input"))
            OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Site Area / Location *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = department, onValueChange = { department = it }, label = { Text("Department") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = reportedBy, onValueChange = { reportedBy = it }, label = { Text("Reported By") }, singleLine = true, modifier = Modifier.weight(1f))
            }

            Text("Severity", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IncidentSeverity.entries.forEach { s ->
                    FilterChip(selected = severity == s, onClick = { severity = s }, label = { Text(s.label) })
                }
            }

            Text("Status", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IncidentStatus.entries.forEach { st ->
                    FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                }
            }

            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Near Miss Description *") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = hazardsText, onValueChange = { hazardsText = it }, label = { Text("Hazards Involved (comma separated)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = factorsText, onValueChange = { factorsText = it }, label = { Text("Contributing Factors (comma separated)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = containment, onValueChange = { containment = it }, label = { Text("Immediate Containment Taken") }, minLines = 2, modifier = Modifier.fillMaxWidth())

            Text("5-Why Root Cause Analysis", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
            fiveWhys.forEachIndexed { idx, value ->
                OutlinedTextField(
                    value = value,
                    onValueChange = { fiveWhys[idx] = it },
                    label = { Text("Why ${idx + 1}?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            OutlinedTextField(value = rootCause, onValueChange = { rootCause = it }, label = { Text("Root Cause Summary") }, minLines = 2, modifier = Modifier.fillMaxWidth())

            Button(
                onClick = {
                    val details = NearMissDetails(
                        hazards = hazardsText.split(",").map { it.trim() }.filter { it.isNotBlank() },
                        contributingFactors = factorsText.split(",").map { it.trim() }.filter { it.isNotBlank() },
                        immediateContainment = containment.trim(),
                        fiveWhys = fiveWhys.map { it.trim() }.filter { it.isNotBlank() },
                        rootCauseSummary = rootCause.trim()
                    )
                    onSave(customSerial, date, time, title, location, department, reportedBy, severity, status, description, details)
                },
                enabled = !isBusy && title.isNotBlank() && location.isNotBlank() && description.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_nm_button")
            ) {
                Text(if (existing == null) "Save Near Miss Report" else "Update Near Miss")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CapaFormScreen(
    existing: CapaRecord?,
    linkedNearMiss: NearMissRecord?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSave: (String, String, String, String, String, String, String, IncidentSeverity, IncidentStatus, String, CapaDetails) -> Unit
) {
    BackHandler { onBack() }
    val colors = SentinelColors.current
    var customSerial by remember { mutableStateOf(existing?.customSerial.orEmpty()) }
    var title by remember { mutableStateOf(existing?.title ?: linkedNearMiss?.let { "CAPA: ${it.title}" }.orEmpty()) }
    var dateRaised by remember { mutableStateOf(existing?.dateRaised ?: todayIsoDate()) }
    var location by remember { mutableStateOf(existing?.location ?: linkedNearMiss?.location.orEmpty()) }
    var severity by remember { mutableStateOf(existing?.severity ?: linkedNearMiss?.severity ?: IncidentSeverity.MEDIUM) }
    var status by remember { mutableStateOf(existing?.status ?: IncidentStatus.OPEN) }
    var problem by remember { mutableStateOf(existing?.problemStatement ?: linkedNearMiss?.description.orEmpty()) }
    var rootCause by remember { mutableStateOf(existing?.details?.rootCauseSummary ?: linkedNearMiss?.details?.rootCauseSummary.orEmpty()) }
    var verificationNotes by remember { mutableStateOf(existing?.details?.verificationNotes.orEmpty()) }

    val caItems = remember {
        mutableStateListOf<CorrectiveActionItem>().apply {
            addAll(existing?.details?.correctiveActions.orEmpty())
        }
    }
    val paItems = remember {
        mutableStateListOf<PreventiveActionItem>().apply {
            addAll(existing?.details?.preventiveActions.orEmpty())
        }
    }

    var newCaText by remember { mutableStateOf("") }
    var newCaOwner by remember { mutableStateOf("") }
    var newPaText by remember { mutableStateOf("") }
    var newPaControl by remember { mutableStateOf(ControlHierarchy.ENGINEERING) }

    val srcType = existing?.linkedSourceType ?: if (linkedNearMiss != null) "NEAR_MISS" else ""
    val srcId = existing?.linkedSourceId ?: linkedNearMiss?.id.orEmpty()
    val srcSerial = existing?.linkedSourceSerial ?: linkedNearMiss?.formattedSerial.orEmpty()

    Scaffold(
        contentWindowInsets = WindowInsets.systemBars,
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "Create CAPA" else "Edit ${existing.formattedSerial}") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } }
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
            if (srcSerial.isNotBlank()) {
                Surface(shape = MaterialTheme.shapes.small, color = colors.emeraldSoft) {
                    Text(
                        "Linked to Near Miss: $srcSerial",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.emeraldHeader,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth().padding(12.dp)
                    )
                }
            }
            OutlinedTextField(value = customSerial, onValueChange = { customSerial = it }, label = { Text("Custom Serial (optional, auto CAPA-0001)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            IsoDatePickerField(label = "Date Raised", isoDate = dateRaised, onDateSelected = { dateRaised = it })
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("CAPA Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("capa_title_input"))
            OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location *") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Text("Severity & Status", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IncidentSeverity.entries.forEach { s -> FilterChip(selected = severity == s, onClick = { severity = s }, label = { Text(s.label) }) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IncidentStatus.entries.forEach { st -> FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) }) }
            }

            OutlinedTextField(value = problem, onValueChange = { problem = it }, label = { Text("Problem Statement *") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = rootCause, onValueChange = { rootCause = it }, label = { Text("Root Cause Summary") }, minLines = 2, modifier = Modifier.fillMaxWidth())

            Text("Corrective Actions (${caItems.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
            caItems.forEachIndexed { idx, item ->
                Surface(shape = MaterialTheme.shapes.small, color = colors.mutedSurface) {
                    Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.action, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("Owner: ${item.responsiblePerson.ifBlank { "Unassigned" }} · ${item.status.label}", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { caItems.removeAt(idx) }) { Icon(Icons.Filled.Close, contentDescription = "Remove action") }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = newCaText, onValueChange = { newCaText = it }, label = { Text("Corrective action") }, singleLine = true, modifier = Modifier.weight(1.4f))
                OutlinedTextField(value = newCaOwner, onValueChange = { newCaOwner = it }, label = { Text("Owner") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedButton(
                onClick = {
                    if (newCaText.isNotBlank()) {
                        caItems.add(CorrectiveActionItem(action = newCaText.trim(), responsiblePerson = newCaOwner.trim(), targetDate = todayIsoDate()))
                        newCaText = ""; newCaOwner = ""
                    }
                }
            ) { Text("Add Corrective Action") }

            Text("Preventive Actions — Hierarchy of Controls (${paItems.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
            paItems.forEachIndexed { idx, item ->
                Surface(shape = MaterialTheme.shapes.small, color = colors.mutedSurface) {
                    Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.action, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("Control: ${item.controlLevel.label}", style = MaterialTheme.typography.labelSmall, color = colors.emeraldHeader)
                        }
                        IconButton(onClick = { paItems.removeAt(idx) }) { Icon(Icons.Filled.Close, contentDescription = "Remove preventive action") }
                    }
                }
            }
            OutlinedTextField(value = newPaText, onValueChange = { newPaText = it }, label = { Text("Preventive action") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ControlHierarchy.entries.forEach { ch ->
                    FilterChip(selected = newPaControl == ch, onClick = { newPaControl = ch }, label = { Text(ch.label) })
                }
            }
            OutlinedButton(
                onClick = {
                    if (newPaText.isNotBlank()) {
                        paItems.add(PreventiveActionItem(action = newPaText.trim(), controlLevel = newPaControl, targetDate = todayIsoDate()))
                        newPaText = ""
                    }
                }
            ) { Text("Add Preventive Action") }

            OutlinedTextField(value = verificationNotes, onValueChange = { verificationNotes = it }, label = { Text("Effectiveness Verification Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())

            Button(
                onClick = {
                    val details = CapaDetails(
                        rootCauseSummary = rootCause.trim(),
                        correctiveActions = caItems.toList(),
                        preventiveActions = paItems.toList(),
                        verificationNotes = verificationNotes.trim()
                    )
                    onSave(customSerial, srcType, srcId, srcSerial, title, dateRaised, location, severity, status, problem, details)
                },
                enabled = !isBusy && title.isNotBlank() && location.isNotBlank() && problem.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_capa_button")
            ) {
                Text(if (existing == null) "Save CAPA" else "Update CAPA")
            }
        }
    }
}
