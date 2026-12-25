package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.example.data.ai.AiSafetyAnalysis
import com.example.data.analytics.SafetyAlertEvaluator
import com.example.data.media.EncodedPhoto
import com.example.data.media.PhotoProcessor
import com.example.data.model.EhsCatalog
import com.example.data.model.EhsObservation
import com.example.data.model.EhsPhoto
import com.example.data.model.ObservationStatus
import com.example.data.model.ObservationType
import com.example.data.workspace.WorkspaceContext
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.PhotoAttachmentsStrip
import com.example.ui.components.RenameDocumentDialog
import com.example.ui.components.SafetyAlertsStrip
import com.example.ui.components.StatusPill
import com.example.ui.components.UserAvatar
import com.example.ui.components.todayIsoDate
import com.example.ui.shortcuts.AssistantActionRequest
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.AiPhotoUiState
import com.example.ui.viewmodel.EhsAiViewModel
import com.example.ui.viewmodel.EhsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ObservationsModuleScreen(
    workspaceContext: WorkspaceContext,
    viewModel: EhsViewModel,
    actionRequest: AssistantActionRequest? = null,
    onBack: () -> Unit
) {
    var editingObservation by remember { mutableStateOf<EhsObservation?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var prefillDescription by remember { mutableStateOf("") }
    var startOverdueFilter by remember { mutableStateOf(false) }

    LaunchedEffect(actionRequest?.id) {
        if (actionRequest != null) {
            if (actionRequest.openCreateDialog) {
                editingObservation = null
                prefillDescription = actionRequest.prefillText
                isCreatingNew = true
            } else if (actionRequest.prefillText == "FILTER_OVERDUE") {
                editingObservation = null
                isCreatingNew = false
                startOverdueFilter = true
            }
        }
    }

    if (isCreatingNew || editingObservation != null) {
        ObservationFormScreen(
            existing = editingObservation,
            workspaceContext = workspaceContext,
            viewModel = viewModel,
            prefillDescription = prefillDescription,
            onClose = {
                isCreatingNew = false
                editingObservation = null
                prefillDescription = ""
            }
        )
    } else {
        BackHandler { onBack() }
        ObservationRegisterList(
            workspaceContext = workspaceContext,
            viewModel = viewModel,
            initialOverdueOnly = startOverdueFilter,
            onConsumeInitialOverdue = { startOverdueFilter = false },
            onCreateNew = {
                prefillDescription = ""
                isCreatingNew = true
            },
            onSelectObservation = { editingObservation = it }
        )
    }
}

@Composable
private fun ObservationRegisterList(
    workspaceContext: WorkspaceContext,
    viewModel: EhsViewModel,
    initialOverdueOnly: Boolean = false,
    onConsumeInitialOverdue: () -> Unit = {},
    onCreateNew: () -> Unit,
    onSelectObservation: (EhsObservation) -> Unit
) {
    val context = LocalContext.current
    val colors = SentinelColors.current
    val observations by viewModel.observations.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val todayIso = remember { todayIsoDate() }
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<ObservationStatus?>(null) }
    var overdueOnly by remember { mutableStateOf(false) }
    var exportPrompt by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialOverdueOnly) {
        if (initialOverdueOnly) {
            statusFilter = null
            overdueOnly = true
            onConsumeInitialOverdue()
        }
    }

    val overdueCount = remember(observations, todayIso) {
        observations.count { SafetyAlertEvaluator.isObservationOverdue(it, todayIso) }
    }

    val filtered = remember(observations, search, statusFilter, overdueOnly, todayIso) {
        observations.filter { o ->
            val matchesStatus = if (overdueOnly) {
                SafetyAlertEvaluator.isObservationOverdue(o, todayIso)
            } else {
                statusFilter == null || o.statusEnum == statusFilter
            }
            val q = search.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                o.formattedSerial.lowercase().contains(q) ||
                o.description.lowercase().contains(q) ||
                o.category.lowercase().contains(q) ||
                o.areaLocation.lowercase().contains(q) ||
                o.responsiblePerson.lowercase().contains(q) ||
                o.subcontractorName.lowercase().contains(q)
            matchesStatus && matchesQuery
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { Spacer(Modifier.height(4.dp)) }

            message?.takeIf { it.isNotBlank() }?.let { statusMsg ->
                item {
                    Surface(shape = MaterialTheme.shapes.medium, color = colors.emeraldSoft, modifier = Modifier.fillMaxWidth()) {
                        Text(statusMsg, color = colors.emeraldHeader, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (overdueCount > 0 && !overdueOnly) {
                item {
                    SafetyAlertsStrip(
                        overdueObservations = overdueCount,
                        expiredCerts = 0,
                        expiringSoonCerts = 0,
                        onOpenOverdueObservations = {
                            statusFilter = null
                            overdueOnly = true
                        },
                        onOpenExpiringCerts = {}
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search serial, location, category, contractor…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search observations") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = statusFilter == null && !overdueOnly,
                                onClick = {
                                    statusFilter = null
                                    overdueOnly = false
                                },
                                label = { Text("All (${observations.size})") }
                            )
                        }
                        if (overdueCount > 0 || overdueOnly) {
                            item {
                                FilterChip(
                                    selected = overdueOnly,
                                    onClick = {
                                        overdueOnly = !overdueOnly
                                        if (overdueOnly) statusFilter = null
                                    },
                                    label = { Text("Overdue ($overdueCount)", color = if (overdueOnly) colors.openRed else Color.Unspecified, fontWeight = if (overdueOnly) FontWeight.Bold else FontWeight.Normal) },
                                    modifier = Modifier.testTag("filter_chip_overdue")
                                )
                            }
                        }
                        items(ObservationStatus.entries) { st ->
                            val count = observations.count { it.statusEnum == st }
                            FilterChip(
                                selected = statusFilter == st && !overdueOnly,
                                onClick = {
                                    overdueOnly = false
                                    statusFilter = if (statusFilter == st) null else st
                                },
                                label = { Text("${st.displayLabel} ($count)") }
                            )
                        }
                    }
                    IconButton(onClick = { exportPrompt = "XLSX" }) {
                        Icon(Icons.Filled.Download, contentDescription = "Export Observations Excel", tint = colors.emeraldHeader)
                    }
                    IconButton(onClick = { exportPrompt = "PDF" }) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = "Export Observations PDF", tint = colors.safetyOrange)
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyModuleState(
                        icon = Icons.Filled.ReportProblem,
                        title = "No observations found",
                        subtitle = "Tap + to log an Unsafe Act or Unsafe Condition with photo evidence."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { obs ->
                    val author = workspaceContext.memberByUid(obs.userId)
                    val overdueDays = remember(obs, todayIso) { SafetyAlertEvaluator.observationDaysOverdue(obs, todayIso) }
                    val isOverdue = overdueDays != null && overdueDays > 0
                    val (pillBg, pillFg) = when (obs.statusEnum) {
                        ObservationStatus.OPEN -> colors.openRedSoft to colors.openRed
                        ObservationStatus.WORK_IN_PROGRESS -> colors.wipAmberSoft to colors.wipAmber
                        ObservationStatus.CLOSED -> colors.closedGreenSoft to colors.closedGreen
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectObservation(obs) },
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            width = if (isOverdue) 1.4.dp else 1.dp,
                            color = if (isOverdue) colors.openRed.copy(alpha = 0.55f) else colors.cardBorder
                        )
                    ) {
                        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(obs.formattedSerial, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = colors.emeraldHeader)
                                    StatusPill(obs.typeEnum.displayLabel, colors.mutedSurface, MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (isOverdue) {
                                        StatusPill("OVERDUE ${overdueDays}d", colors.openRed, Color.White)
                                    }
                                }
                                StatusPill(obs.statusEnum.displayLabel, pillBg, pillFg)
                            }
                            Text(
                                text = obs.description,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${obs.category} · ${obs.areaLocation} · ${obs.displayObservationDate}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    UserAvatar(obs.submittedByName.ifBlank { obs.reportedBy }, author?.profilePhotoBase64, size = 24.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text(obs.submittedByName.ifBlank { obs.reportedBy }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = "Photos: ${obs.openPhotoIds.size} open / ${obs.closingPhotoIds.size} closed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.emeraldHeader
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(84.dp)) }
        }

        FloatingActionButton(
            onClick = onCreateNew,
            containerColor = colors.safetyOrange,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_observation_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Log Observation")
        }
    }

    val saveXlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(com.example.data.export.DocumentSaveHelper.MIME_XLSX)
    ) { uri -> if (uri != null) viewModel.saveObservationsExcelToUri(uri, workspaceContext.toSiteProfile()) }
    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(com.example.data.export.DocumentSaveHelper.MIME_PDF)
    ) { uri -> if (uri != null) viewModel.saveObservationsPdfToUri(uri, workspaceContext.toSiteProfile()) }

    exportPrompt?.let { type ->
        RenameDocumentDialog(
            title = if (type == "XLSX") "Export Observation Register (.xlsx)" else "Export Observation Report (.pdf)",
            defaultFileName = if (type == "XLSX") "EHS_Observations_${todayIsoDate()}.xlsx" else "EHS_Observations_${todayIsoDate()}.pdf",
            extension = if (type == "XLSX") "xlsx" else "pdf",
            onDismiss = { exportPrompt = null },
            onShareNow = { fileName ->
                exportPrompt = null
                if (type == "XLSX") {
                    viewModel.exportObservationsExcel(context, workspaceContext.toSiteProfile(), fileName)
                } else {
                    viewModel.exportObservationsPdf(context, workspaceContext.toSiteProfile(), fileName)
                }
            },
            onSaveToDevice = { fileName ->
                exportPrompt = null
                if (type == "XLSX") {
                    saveXlsxLauncher.launch(fileName)
                } else {
                    savePdfLauncher.launch(fileName)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ObservationFormScreen(
    existing: EhsObservation?,
    workspaceContext: WorkspaceContext,
    viewModel: EhsViewModel,
    prefillDescription: String = "",
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = SentinelColors.current
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val aiViewModel: EhsAiViewModel = viewModel()
    val aiPhotoState by aiViewModel.photoState.collectAsStateWithLifecycle()

    LaunchedEffect(existing?.id) {
        aiViewModel.resetPhotoState()
    }

    val canModify = existing == null ||
        existing.userId == workspaceContext.currentMember.effectiveUid ||
        workspaceContext.isManager

    var obsDate by remember(existing?.id) { mutableStateOf(existing?.observationDate?.ifBlank { todayIsoDate() } ?: todayIsoDate()) }
    var obsType by remember(existing?.id) { mutableStateOf(existing?.typeEnum ?: ObservationType.UNSAFE_CONDITION) }
    var category by remember(existing?.id) { mutableStateOf(existing?.category?.ifBlank { EhsCatalog.categories.first() } ?: EhsCatalog.categories.first()) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var areaLocation by remember(existing?.id) { mutableStateOf(existing?.areaLocation.orEmpty()) }
    var description by remember(existing?.id, prefillDescription) {
        mutableStateOf(existing?.description?.ifBlank { prefillDescription } ?: prefillDescription)
    }
    var subcontractor by remember(existing?.id) { mutableStateOf(existing?.subcontractorName.orEmpty()) }
    var responsible by remember(existing?.id) { mutableStateOf(existing?.responsiblePerson.orEmpty()) }
    var corrective by remember(existing?.id) { mutableStateOf(existing?.correctiveMeasure.orEmpty()) }
    var status by remember(existing?.id) { mutableStateOf(existing?.statusEnum ?: ObservationStatus.OPEN) }
    var complianceDate by remember(existing?.id) { mutableStateOf(existing?.complianceDate.orEmpty()) }
    var reportedBy by remember(existing?.id) { mutableStateOf(existing?.reportedBy?.ifBlank { workspaceContext.submittedByName } ?: workspaceContext.submittedByName) }
    var remarks by remember(existing?.id) { mutableStateOf(existing?.remarks.orEmpty()) }

    val loadedPhotos = remember { mutableStateOf<Map<String, EhsPhoto>>(emptyMap()) }
    val keptOpenIds = remember(existing?.id) { mutableStateListOf<String>().apply { addAll(existing?.openPhotoIds.orEmpty()) } }
    val newOpenPhotos = remember { mutableStateListOf<EncodedPhoto>() }
    val keptClosingIds = remember(existing?.id) { mutableStateListOf<String>().apply { addAll(existing?.closingPhotoIds.orEmpty()) } }
    val newClosingPhotos = remember { mutableStateListOf<EncodedPhoto>() }

    LaunchedEffect(existing?.id) {
        if (existing != null) {
            val all = existing.openPhotoIds + existing.closingPhotoIds
            if (all.isNotEmpty()) loadedPhotos.value = viewModel.loadPhotos(all)
        }
    }

    var targetKind by remember { mutableStateOf("OPEN") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun ingestUri(uri: Uri) {
        scope.launch {
            viewModel.compressUri(uri).onSuccess { encoded ->
                if (targetKind == "OPEN") {
                    if (keptOpenIds.size + newOpenPhotos.size < 6) newOpenPhotos.add(encoded)
                } else {
                    if (keptClosingIds.size + newClosingPhotos.size < 6) newClosingPhotos.add(encoded)
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) ingestUri(uri)
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) ingestUri(uri)
    }

    val openPreviewB64 = keptOpenIds.mapNotNull { loadedPhotos.value[it]?.dataBase64 } + newOpenPhotos.map { it.base64 }
    val closingPreviewB64 = keptClosingIds.mapNotNull { loadedPhotos.value[it]?.dataBase64 } + newClosingPhotos.map { it.base64 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = existing?.formattedSerial ?: "Log New Observation",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.emeraldHeader
            )
            Row {
                if (existing != null && canModify) {
                    IconButton(onClick = { viewModel.deleteObservation(existing, onClose) }, enabled = !isBusy) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete observation", tint = colors.openRed)
                    }
                }
                OutlinedButton(onClick = onClose) { Text("Back") }
            }
        }

        if (!canModify) {
            Surface(shape = MaterialTheme.shapes.medium, color = colors.infoBlueSoft, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Read-only view: Only the creator (${existing.submittedByName}) or a Site Manager can modify this record.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.infoBlue,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        IsoDatePickerField("Observation Date", obsDate, { obsDate = it }, enabled = canModify && existing?.statusEnum != ObservationStatus.CLOSED)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ObservationType.entries.forEach { t ->
                FilterChip(
                    selected = obsType == t,
                    onClick = { if (canModify) obsType = t },
                    label = { Text(t.displayLabel) }
                )
            }
        }

        ExposedDropdownMenuBox(expanded = categoryExpanded, onExpandedChange = { if (canModify) categoryExpanded = !categoryExpanded }) {
            OutlinedTextField(
                value = category,
                onValueChange = {},
                readOnly = true,
                enabled = canModify,
                label = { Text("Hazard Category") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                EhsCatalog.categories.forEach { cat ->
                    DropdownMenuItem(text = { Text(cat) }, onClick = { category = cat; categoryExpanded = false })
                }
            }
        }

        OutlinedTextField(
            value = areaLocation,
            onValueChange = { areaLocation = it },
            label = { Text("Area / Location *") },
            enabled = canModify,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("obs_location_input")
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Observation Description *") },
            enabled = canModify,
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("obs_description_input")
        )

        OutlinedTextField(
            value = subcontractor,
            onValueChange = { subcontractor = it },
            label = { Text("Subcontractor / Agency") },
            enabled = canModify,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = responsible,
            onValueChange = { responsible = it },
            label = { Text("Responsible Person") },
            enabled = canModify,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = corrective,
            onValueChange = { corrective = it },
            label = { Text("Corrective / Preventive Measure") },
            enabled = canModify,
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Status", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ObservationStatus.entries.forEach { st ->
                FilterChip(
                    selected = status == st,
                    onClick = {
                        if (canModify) {
                            status = st
                            if (st == ObservationStatus.CLOSED && complianceDate.isBlank()) {
                                complianceDate = todayIsoDate()
                            }
                        }
                    },
                    label = { Text(st.displayLabel) }
                )
            }
        }

        if (status == ObservationStatus.CLOSED || complianceDate.isNotBlank()) {
            IsoDatePickerField("Compliance / Closure Date", complianceDate, { complianceDate = it }, enabled = canModify)
        }

        OutlinedTextField(
            value = reportedBy,
            onValueChange = { reportedBy = it },
            label = { Text("Reported By") },
            enabled = canModify,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = remarks,
            onValueChange = { remarks = it },
            label = { Text("Remarks") },
            enabled = canModify,
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

        PhotoAttachmentsStrip(
            title = "Open Observation Photos",
            base64Photos = openPreviewB64,
            maxPhotos = 6,
            onCaptureCamera = {
                if (!canModify) return@PhotoAttachmentsStrip
                targetKind = "OPEN"
                val uri = PhotoProcessor.createTempCameraUri(context, "obs_open")
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            },
            onPickFromGallery = {
                if (!canModify) return@PhotoAttachmentsStrip
                targetKind = "OPEN"
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onRemoveAt = { idx ->
                if (!canModify) return@PhotoAttachmentsStrip
                if (idx < keptOpenIds.size) keptOpenIds.removeAt(idx)
                else newOpenPhotos.removeAt(idx - keptOpenIds.size)
            },
            onRotateAt = if (canModify) { idx, rotated ->
                if (idx < keptOpenIds.size) {
                    keptOpenIds.removeAt(idx)
                    newOpenPhotos.add(0, rotated)
                } else {
                    val newIdx = idx - keptOpenIds.size
                    if (newIdx in newOpenPhotos.indices) newOpenPhotos[newIdx] = rotated
                }
            } else null
        )

        if (canModify && openPreviewB64.isNotEmpty() && existing?.statusEnum != ObservationStatus.CLOSED) {
            AiSafetyPhotoAssistantCard(
                photoState = aiPhotoState,
                onAnalyze = {
                    val latestB64 = openPreviewB64.lastOrNull()
                    scope.launch {
                        val bmp = withContext(Dispatchers.IO) {
                            PhotoProcessor.decodeFreshBitmapForPdf(latestB64)
                        }
                        if (bmp != null) {
                            aiViewModel.analyzePhoto(
                                bitmap = bmp,
                                locationHint = areaLocation,
                                extraContext = description
                            )
                        }
                    }
                },
                onApply = { analysis ->
                    obsType = analysis.observationType
                    category = analysis.category
                    if (analysis.hazardSummary.isNotBlank()) {
                        description = analysis.hazardSummary
                    }
                    if (analysis.correctiveMeasure.isNotBlank()) {
                        corrective = analysis.correctiveMeasure
                    }
                    val aiNote = listOfNotNull(
                        "AI Risk: ${analysis.riskLevel}",
                        analysis.ppeNotes.takeIf { it.isNotBlank() }?.let { "Controls/PPE: $it" }
                    ).joinToString(" · ")
                    if (remarks.isBlank()) {
                        remarks = aiNote
                    } else if (!remarks.contains("AI Risk:")) {
                        remarks = "$remarks\n$aiNote"
                    }
                    aiViewModel.resetPhotoState()
                },
                onDismiss = { aiViewModel.resetPhotoState() }
            )
        }

        PhotoAttachmentsStrip(
            title = "Closing Compliance Photos",
            base64Photos = closingPreviewB64,
            maxPhotos = 6,
            onCaptureCamera = {
                if (!canModify) return@PhotoAttachmentsStrip
                targetKind = "CLOSING"
                val uri = PhotoProcessor.createTempCameraUri(context, "obs_close")
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            },
            onPickFromGallery = {
                if (!canModify) return@PhotoAttachmentsStrip
                targetKind = "CLOSING"
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onRemoveAt = { idx ->
                if (!canModify) return@PhotoAttachmentsStrip
                if (idx < keptClosingIds.size) keptClosingIds.removeAt(idx)
                else newClosingPhotos.removeAt(idx - keptClosingIds.size)
            },
            onRotateAt = if (canModify) { idx, rotated ->
                if (idx < keptClosingIds.size) {
                    keptClosingIds.removeAt(idx)
                    newClosingPhotos.add(0, rotated)
                } else {
                    val newIdx = idx - keptClosingIds.size
                    if (newIdx in newClosingPhotos.indices) newClosingPhotos[newIdx] = rotated
                }
            } else null
        )

        if (canModify) {
            Button(
                onClick = {
                    viewModel.saveObservation(
                        existing = existing,
                        observationDate = obsDate,
                        observationType = obsType,
                        description = description,
                        category = category,
                        areaLocation = areaLocation,
                        subcontractorName = subcontractor,
                        responsiblePerson = responsible,
                        correctiveMeasure = corrective,
                        complianceDate = complianceDate,
                        status = status,
                        reportedBy = reportedBy,
                        remarks = remarks,
                        keptOpenPhotoIds = keptOpenIds.toList(),
                        newOpenPhotos = newOpenPhotos.toList(),
                        keptClosingPhotoIds = keptClosingIds.toList(),
                        newClosingPhotos = newClosingPhotos.toList(),
                        onSaved = onClose
                    )
                },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_observation_button"),
                colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text(if (existing == null) "Submit Observation" else "Update Observation", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiSafetyPhotoAssistantCard(
    photoState: AiPhotoUiState,
    onAnalyze: () -> Unit,
    onApply: (AiSafetyAnalysis) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SentinelColors.current
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.emeraldSoft.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, colors.emeraldHeader.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_photo_analysis_card")
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "AI Safety Analysis",
                    tint = colors.emeraldHeader,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Safety Photo Analysis",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.emeraldHeader
                    )
                    Text(
                        text = "Inspect the latest open photo to auto-draft hazard type, category, finding & corrective action.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (photoState) {
                is AiPhotoUiState.Idle -> {
                    Button(
                        onClick = onAnalyze,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("analyze_photo_ai_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Analyze Latest Photo with AI")
                    }
                }
                is AiPhotoUiState.Analyzing -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.emeraldHeader
                        )
                        Text(
                            text = "Analyzing photo hazards with Gemini...",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.emeraldHeader
                        )
                    }
                }
                is AiPhotoUiState.Error -> {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = colors.openRedSoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = photoState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.openRed,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onAnalyze,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                            modifier = Modifier.weight(1f)
                        ) { Text("Retry") }
                        OutlinedButton(onClick = onDismiss) { Text("Dismiss") }
                    }
                }
                is AiPhotoUiState.Success -> {
                    val a = photoState.analysis
                    val (riskBg, riskFg) = when (a.riskLevel) {
                        "CRITICAL", "HIGH" -> colors.openRedSoft to colors.openRed
                        "LOW" -> colors.closedGreenSoft to colors.closedGreen
                        else -> colors.wipAmberSoft to colors.wipAmber
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(a.observationType.displayLabel, colors.mutedSurface, MaterialTheme.colorScheme.onSurface)
                                StatusPill("Risk: ${a.riskLevel}", riskBg, riskFg)
                            }
                            Text(
                                text = "Category: ${a.category}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.emeraldHeader
                            )
                            Text(a.hazardSummary, style = MaterialTheme.typography.bodySmall)
                            if (a.correctiveMeasure.isNotBlank()) {
                                Text(
                                    text = "Action: ${a.correctiveMeasure}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (a.detectedHazards.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    a.detectedHazards.forEach { hz ->
                                        StatusPill(hz, colors.emeraldSoft, colors.emeraldHeader)
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onApply(a) },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("apply_ai_analysis_button")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Apply to Form")
                        }
                        OutlinedButton(onClick = onDismiss) { Text("Discard") }
                    }
                }
            }
        }
    }
}
