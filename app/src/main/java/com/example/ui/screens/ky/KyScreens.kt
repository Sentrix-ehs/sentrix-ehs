package com.example.ui.screens.ky

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.KyApprovalRow
import com.example.data.model.KyCatalog
import com.example.data.model.KyCheckAnswer
import com.example.data.model.KyContent
import com.example.data.model.KyHazardMeasureRow
import com.example.data.model.KyRecord
import com.example.data.workspace.WorkspaceContext
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.RenameDocumentDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.todayIsoDate
import com.example.ui.shortcuts.AssistantActionRequest
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.PermitAndKyViewModel

@Composable
fun KyModuleScreen(
    workspaceContext: WorkspaceContext,
    viewModel: PermitAndKyViewModel,
    actionRequest: AssistantActionRequest? = null,
    onBack: () -> Unit
) {
    var editingRecord by remember { mutableStateOf<KyRecord?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }

    LaunchedEffect(actionRequest?.id) {
        if (actionRequest != null && actionRequest.openCreateDialog) {
            editingRecord = null
            isCreatingNew = true
        }
    }

    if (isCreatingNew || editingRecord != null) {
        KyFormScreen(
            existing = editingRecord,
            workspaceContext = workspaceContext,
            viewModel = viewModel,
            onClose = {
                isCreatingNew = false
                editingRecord = null
            }
        )
    } else {
        BackHandler { onBack() }
        val context = LocalContext.current
        val colors = SentinelColors.current
        val records by viewModel.kyRecords.collectAsStateWithLifecycle()
        val message by viewModel.message.collectAsStateWithLifecycle()
        var pdfTarget by remember { mutableStateOf<KyRecord?>(null) }

        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(Modifier.height(4.dp)) }
                message?.takeIf { it.isNotBlank() }?.let { statusMsg ->
                    item {
                        Surface(shape = MaterialTheme.shapes.medium, color = colors.emeraldSoft, modifier = Modifier.fillMaxWidth()) {
                            Text(statusMsg, color = colors.emeraldHeader, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    SectionHeader(
                        title = "K.Y. Hazard Assessment Sheets (${records.size})",
                        subtitle = "15-point Work Area Readiness check, Stop-Work protocol, hazards, and attendee sign-offs."
                    )
                }

                if (records.isEmpty()) {
                    item {
                        EmptyModuleState(
                            icon = Icons.AutoMirrored.Filled.FactCheck,
                            title = "No K.Y. sheets logged yet",
                            subtitle = "Tap + to complete a Pre-Work Hazard Assessment Sheet and export A4 PDF."
                        )
                    }
                } else {
                    items(records, key = { it.id }) { rec ->
                        val content = rec.content
                        val canDelete = rec.userId == workspaceContext.currentMember.effectiveUid || workspaceContext.isManager
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingRecord = rec },
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, if (content.hasStopWorkCondition) colors.openRed.copy(alpha = 0.5f) else colors.cardBorder)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${rec.formattedSerial} · ${rec.displayDate}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = colors.emeraldHeader)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        StatusPill(
                                            label = if (content.hasStopWorkCondition) "STOP WORK (${content.noCount} No)" else "READY",
                                            containerColor = if (content.hasStopWorkCondition) colors.openRedSoft else colors.closedGreenSoft,
                                            contentColor = if (content.hasStopWorkCondition) colors.openRed else colors.closedGreen
                                        )
                                        IconButton(onClick = { pdfTarget = rec }) {
                                            Icon(Icons.Filled.PictureAsPdf, contentDescription = "Export K.Y. PDF", tint = colors.safetyOrange)
                                        }
                                        if (canDelete) {
                                            IconButton(onClick = { viewModel.deleteKyRecord(rec.id) }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Delete K.Y. Sheet", tint = colors.openRed)
                                            }
                                        }
                                    }
                                }
                                Text(rec.workActivity, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${rec.location} · Team: ${rec.companyTeam.ifBlank { "-" }} · Supervisor: ${rec.supervisor.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(84.dp)) }
            }

            FloatingActionButton(
                onClick = { isCreatingNew = true },
                containerColor = colors.emeraldHeader,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .testTag("add_ky_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "New K.Y. Sheet")
            }
        }

        var saveKyTarget by remember { mutableStateOf<KyRecord?>(null) }
        val saveKyPdfLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument(com.example.data.export.DocumentSaveHelper.MIME_PDF)
        ) { uri ->
            val rec = saveKyTarget
            saveKyTarget = null
            if (uri != null && rec != null) {
                viewModel.saveKyPdfToUri(uri, rec, workspaceContext.toSiteProfile())
            }
        }

        pdfTarget?.let { target ->
            RenameDocumentDialog(
                title = "Export K.Y. Sheet (.pdf)",
                defaultFileName = "${target.formattedSerial}_${target.date}.pdf",
                extension = "pdf",
                onDismiss = { pdfTarget = null },
                onShareNow = { name ->
                    pdfTarget = null
                    viewModel.exportKyPdf(context, target, workspaceContext.toSiteProfile(), name)
                },
                onSaveToDevice = { name ->
                    pdfTarget = null
                    saveKyTarget = target
                    saveKyPdfLauncher.launch(name)
                }
            )
        }
    }
}

@Composable
private fun KyFormScreen(
    existing: KyRecord?,
    workspaceContext: WorkspaceContext,
    viewModel: PermitAndKyViewModel,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val colors = SentinelColors.current
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val initContent = remember(existing?.id) { existing?.content ?: KyContent() }

    var customSerial by remember(existing?.id) { mutableStateOf(existing?.customSerial.orEmpty()) }
    var date by remember(existing?.id) { mutableStateOf(existing?.date?.ifBlank { todayIsoDate() } ?: todayIsoDate()) }
    var project by remember(existing?.id) { mutableStateOf(existing?.project?.ifBlank { workspaceContext.workspace.siteName } ?: workspaceContext.workspace.siteName) }
    var workActivity by remember(existing?.id) { mutableStateOf(existing?.workActivity.orEmpty()) }
    var location by remember(existing?.id) { mutableStateOf(existing?.location.orEmpty()) }
    var companyTeam by remember(existing?.id) { mutableStateOf(existing?.companyTeam?.ifBlank { workspaceContext.workspace.companyName } ?: workspaceContext.workspace.companyName) }
    var workerCount by remember(existing?.id) { mutableStateOf(existing?.workerCount.orEmpty()) }
    var supervisor by remember(existing?.id) { mutableStateOf(existing?.supervisor.orEmpty()) }
    var permitNo by remember(existing?.id) { mutableStateOf(existing?.permitNo.orEmpty()) }

    val answers = remember(existing?.id) { mutableStateListOf<KyCheckAnswer>().apply { addAll(initContent.readinessAnswers) } }
    val kyPoints = remember(existing?.id) { mutableStateListOf<KyHazardMeasureRow>().apply { addAll(initContent.kyPoints) } }
    val workers = remember(existing?.id) { mutableStateListOf<String>().apply { addAll(initContent.workers) } }
    val approvals = remember(existing?.id) { mutableStateListOf<KyApprovalRow>().apply { addAll(initContent.approvals) } }

    val hasStopWork = answers.any { it == KyCheckAnswer.NO }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(existing?.formattedSerial ?: "New K.Y. Assessment", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
            OutlinedButton(onClick = onClose) { Text("Back") }
        }

        SectionHeader("1. Basic Information")
        IsoDatePickerField("Date", date, { date = it })
        OutlinedTextField(value = customSerial, onValueChange = { customSerial = it }, label = { Text("Custom K.Y. No. (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = project, onValueChange = { project = it }, label = { Text("Project") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = workActivity, onValueChange = { workActivity = it }, label = { Text("Work Activity *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("ky_activity_input"))
        OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location / Area *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("ky_location_input"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = companyTeam, onValueChange = { companyTeam = it }, label = { Text("Company / Team") }, singleLine = true, modifier = Modifier.weight(1.4f))
            OutlinedTextField(value = workerCount, onValueChange = { workerCount = it }, label = { Text("Workers") }, singleLine = true, modifier = Modifier.weight(0.8f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = supervisor,
                onValueChange = { supervisor = it },
                label = { Text("Supervisor / Foreman") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(value = permitNo, onValueChange = { permitNo = it }, label = { Text("Permit No.") }, singleLine = true, modifier = Modifier.weight(1f))
        }

        SectionHeader("2. Work Area Readiness Check (15 Points)", "Select Yes / No / N/A for every readiness condition.")
        KyCatalog.readinessItems.forEachIndexed { idx, label ->
            val ans = answers.getOrNull(idx) ?: KyCheckAnswer.YES
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = if (ans == KyCheckAnswer.NO) colors.openRedSoft else MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, if (ans == KyCheckAnswer.NO) colors.openRed.copy(alpha = 0.45f) else colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${idx + 1}. $label", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KyCheckAnswer.entries.forEach { option ->
                            FilterChip(
                                selected = ans == option,
                                onClick = { answers[idx] = option },
                                label = { Text(option.label) }
                            )
                        }
                    }
                }
            }
        }

        if (hasStopWork) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = colors.openRedSoft,
                border = BorderStroke(1.5.dp, colors.openRed),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Filled.Warning, contentDescription = "Stop Work Warning", tint = colors.openRed)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("3. STOP WORK CONDITION ACTIVE", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = colors.openRed)
                        Text(
                            "Work must be stopped immediately if any Work Area Readiness check is 'No'. Sequence: Stop Work > Correct Conditions > Re-check Work Area > Reassess / TBM > Supervisor Confirmation > Resume Work.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.openRed
                        )
                    }
                }
            }
        }

        SectionHeader("4. Today's K.Y. Points", "Identify hazards of this work and exact safety measures.")
        kyPoints.forEachIndexed { idx, row ->
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Point ${idx + 1}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
                    OutlinedTextField(
                        value = row.hazard,
                        onValueChange = { kyPoints[idx] = row.copy(hazard = it) },
                        label = { Text("Hazard of this work") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = row.safetyMeasure,
                        onValueChange = { kyPoints[idx] = row.copy(safetyMeasure = it) },
                        label = { Text("What we will do (Safety Measure)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        OutlinedButton(onClick = { if (kyPoints.size < 8) kyPoints.add(KyHazardMeasureRow()) }) {
            Text("+ Add K.Y. Point")
        }

        SectionHeader("5. Workers Who Attended This K.Y. (Up to 12)")
        for (pair in 0 until 6) {
            val i1 = pair * 2
            val i2 = i1 + 1
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = workers[i1],
                    onValueChange = { workers[i1] = it },
                    label = { Text("Worker ${i1 + 1}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = workers[i2],
                    onValueChange = { workers[i2] = it },
                    label = { Text("Worker ${i2 + 1}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        SectionHeader("6. Check / Approval Sign-Offs")
        approvals.forEachIndexed { idx, ap ->
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(ap.role, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = ap.name, onValueChange = { approvals[idx] = ap.copy(name = it) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = ap.company, onValueChange = { approvals[idx] = ap.copy(company = it) }, label = { Text("Company") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = ap.signature, onValueChange = { approvals[idx] = ap.copy(signature = it) }, label = { Text("Signature / Initials") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = ap.dateTime, onValueChange = { approvals[idx] = ap.copy(dateTime = it) }, label = { Text("Date / Time") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Button(
            onClick = {
                viewModel.saveKyRecord(
                    existing = existing,
                    customSerial = customSerial,
                    date = date,
                    project = project,
                    workActivity = workActivity,
                    location = location,
                    companyTeam = companyTeam,
                    workerCount = workerCount,
                    supervisor = supervisor,
                    permitNo = permitNo,
                    content = KyContent(
                        readinessAnswers = answers.toList(),
                        kyPoints = kyPoints.toList(),
                        workers = workers.toList(),
                        approvals = approvals.toList()
                    ),
                    onSaved = onClose
                )
            },
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_ky_button"),
            colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
        ) {
            if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            else Text(if (existing == null) "Save K.Y. Sheet" else "Update K.Y. Sheet", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(28.dp))
    }
}
