package com.example.ui.screens.incidents

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.export.DocumentSaveHelper
import com.example.data.incidents.FirstAidOutcome
import com.example.data.incidents.FirstAidRecord
import com.example.data.incidents.IncidentCatalog
import com.example.data.media.EncodedPhoto
import com.example.data.media.PhotoProcessor
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.PhotoAttachmentsStrip
import com.example.ui.components.RenameDocumentDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.currentTimeDisplay
import com.example.ui.components.todayIsoDate
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.IncidentSafetyViewModel
import com.example.ui.shortcuts.AssistantActionRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun FirstAidScreen(
    viewModel: IncidentSafetyViewModel,
    currentUid: String,
    isManager: Boolean,
    actionRequest: AssistantActionRequest? = null
) {
    val cases by viewModel.firstAids.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val colors = SentinelColors.current

    var editingCase by remember { mutableStateOf<FirstAidRecord?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var exportKind by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(actionRequest?.id) {
        val req = actionRequest ?: return@LaunchedEffect
        if (req.openCreateDialog) {
            editingCase = null
            showForm = true
        }
    }

    val xlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentSaveHelper.MIME_XLSX)
    ) { uri -> if (uri != null) viewModel.exportFirstAidXlsx(uri) }
    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentSaveHelper.MIME_PDF)
    ) { uri -> if (uri != null) viewModel.exportFirstAidPdf(uri) }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    if (showForm) {
        FirstAidFormScreen(
            existing = editingCase,
            viewModel = viewModel,
            isBusy = isBusy,
            onBack = { showForm = false; editingCase = null }
        )
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingCase = null; showForm = true },
                containerColor = colors.emeraldHeader,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_first_aid_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Log First Aid Case")
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { exportKind = "xlsx" },
                    modifier = Modifier.weight(1f).testTag("export_fa_xlsx_button")
                ) {
                    Icon(Icons.Filled.TableView, contentDescription = "Export Excel", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Excel (.xlsx)")
                }
                OutlinedButton(
                    onClick = { exportKind = "pdf" },
                    modifier = Modifier.weight(1f).testTag("export_fa_pdf_button")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = "Export PDF", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF w/ Photos")
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (cases.isEmpty()) {
                    item {
                        EmptyModuleState(
                            icon = Icons.Filled.MedicalServices,
                            title = "No First Aid Cases",
                            subtitle = "Tap + to log a first aid treatment case with Before & After photos."
                        )
                    }
                } else {
                    items(cases, key = { it.id }) { fa ->
                        val canModify = isManager || fa.userId == currentUid
                        val (bg, fg) = when (fa.referralOutcome) {
                            FirstAidOutcome.ON_SITE_ONLY -> colors.emeraldSoft to colors.emeraldHeader
                            FirstAidOutcome.CLINIC_VISIT -> colors.amberSoft to colors.amberAccent
                            FirstAidOutcome.HOSPITAL_REFERRAL -> colors.dangerSoft to colors.danger
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(fa.formattedSerial, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
                                    StatusPill(fa.referralOutcome.label, bg, fg)
                                }
                                Text("${fa.injuredPersonName} · ${fa.injuryType}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${fa.displayDate} ${fa.time} · ${fa.location} · Body Part: ${fa.bodyPart}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Treatment: ${fa.treatmentGiven}", style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Photos: ${fa.beforePhotoIds.size} before · ${fa.afterPhotoIds.size} after",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.emeraldHeader
                                    )
                                    if (canModify) {
                                        Row {
                                            IconButton(onClick = { editingCase = fa; showForm = true }) {
                                                Icon(Icons.Filled.Edit, contentDescription = "Edit case")
                                            }
                                            IconButton(onClick = { viewModel.deleteFirstAid(fa.id) }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Delete case", tint = colors.danger)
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

    exportKind?.let { kind ->
        val ctx = LocalContext.current
        RenameDocumentDialog(
            title = if (kind == "xlsx") "Export First Aid Register" else "Export First Aid PDF Report",
            defaultFileName = "First_Aid_Report_${todayIsoDate()}",
            extension = kind,
            onDismiss = { exportKind = null },
            onShareNow = { fileName ->
                exportKind = null
                if (kind == "xlsx") viewModel.shareFirstAidXlsx(ctx, fileName)
                else viewModel.shareFirstAidPdf(ctx, fileName)
            },
            onSaveToDevice = { fileName ->
                exportKind = null
                if (kind == "xlsx") xlsxLauncher.launch(fileName) else pdfLauncher.launch(fileName)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FirstAidFormScreen(
    existing: FirstAidRecord?,
    viewModel: IncidentSafetyViewModel,
    isBusy: Boolean,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var customSerial by remember { mutableStateOf(existing?.customSerial.orEmpty()) }
    var date by remember { mutableStateOf(existing?.date ?: todayIsoDate()) }
    var time by remember { mutableStateOf(existing?.time?.ifBlank { currentTimeDisplay() } ?: currentTimeDisplay()) }
    var location by remember { mutableStateOf(existing?.location.orEmpty()) }
    var injuredPersonName by remember { mutableStateOf(existing?.injuredPersonName.orEmpty()) }
    var companyTeam by remember { mutableStateOf(existing?.companyTeam.orEmpty()) }
    var workerRole by remember { mutableStateOf(existing?.workerRole.orEmpty()) }
    var injuryType by remember { mutableStateOf(existing?.injuryType ?: IncidentCatalog.INJURY_TYPES.first()) }
    var bodyPart by remember { mutableStateOf(existing?.bodyPart.orEmpty()) }
    var incidentDescription by remember { mutableStateOf(existing?.incidentDescription.orEmpty()) }
    var treatmentGiven by remember { mutableStateOf(existing?.treatmentGiven.orEmpty()) }
    var firstAiderName by remember { mutableStateOf(existing?.firstAiderName.orEmpty()) }
    var referralOutcome by remember { mutableStateOf(existing?.referralOutcome ?: FirstAidOutcome.ON_SITE_ONLY) }
    var returnToWork by remember { mutableStateOf(existing?.returnToWorkStatus ?: IncidentCatalog.RETURN_TO_WORK_OPTIONS.first()) }
    var followUpNotes by remember { mutableStateOf(existing?.followUpNotes.orEmpty()) }

    val keptBeforeIds = remember { mutableStateListOf<String>().apply { addAll(existing?.beforePhotoIds.orEmpty()) } }
    val keptBeforeB64 = remember { mutableStateListOf<String>() }
    val newBeforePhotos = remember { mutableStateListOf<EncodedPhoto>() }

    val keptAfterIds = remember { mutableStateListOf<String>().apply { addAll(existing?.afterPhotoIds.orEmpty()) } }
    val keptAfterB64 = remember { mutableStateListOf<String>() }
    val newAfterPhotos = remember { mutableStateListOf<EncodedPhoto>() }

    LaunchedEffect(existing?.id) {
        val ids = (existing?.beforePhotoIds.orEmpty() + existing?.afterPhotoIds.orEmpty()).distinct()
        if (ids.isNotEmpty()) {
            val map = viewModel.loadPhotos(ids)
            keptBeforeB64.clear()
            keptBeforeIds.forEach { keptBeforeB64.add(map[it]?.dataBase64.orEmpty()) }
            keptAfterB64.clear()
            keptAfterIds.forEach { keptAfterB64.add(map[it]?.dataBase64.orEmpty()) }
        }
    }

    var activeSection by remember { mutableStateOf("before") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun handleSelectedUri(uri: Uri) {
        scope.launch {
            val encoded = PhotoProcessor.compressUriToBase64(context, uri).getOrNull() ?: return@launch
            if (activeSection == "before") {
                if (keptBeforeIds.size + newBeforePhotos.size < 4) newBeforePhotos.add(encoded)
            } else {
                if (keptAfterIds.size + newAfterPhotos.size < 4) newAfterPhotos.add(encoded)
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) handleSelectedUri(uri)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) handleSelectedUri(uri)
    }

    fun launchCamera(section: String) {
        activeSection = section
        val uri = PhotoProcessor.createTempCameraUri(context, "fa_$section")
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    Scaffold(
        contentWindowInsets = WindowInsets.systemBars,
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "Log First Aid Case" else "Edit ${existing.formattedSerial}") },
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
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(value = customSerial, onValueChange = { customSerial = it }, label = { Text("Custom Serial (optional, auto FA-0001)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IsoDatePickerField(label = "Date", isoDate = date, onDateSelected = { date = it }, modifier = Modifier.weight(1.4f))
                OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("Time") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Site Location *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = injuredPersonName, onValueChange = { injuredPersonName = it }, label = { Text("Injured Person Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("fa_injured_input"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = companyTeam, onValueChange = { companyTeam = it }, label = { Text("Contractor / Team") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = workerRole, onValueChange = { workerRole = it }, label = { Text("Trade / Role") }, singleLine = true, modifier = Modifier.weight(1f))
            }

            Text("Injury Type", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IncidentCatalog.INJURY_TYPES.forEach { t ->
                    FilterChip(selected = injuryType == t, onClick = { injuryType = t }, label = { Text(t) })
                }
            }

            OutlinedTextField(value = bodyPart, onValueChange = { bodyPart = it }, label = { Text("Affected Body Part *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = incidentDescription, onValueChange = { incidentDescription = it }, label = { Text("How It Happened *") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = treatmentGiven, onValueChange = { treatmentGiven = it }, label = { Text("First Aid Treatment Provided *") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = firstAiderName, onValueChange = { firstAiderName = it }, label = { Text("First Aider Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Text("Referral Outcome", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FirstAidOutcome.entries.forEach { out ->
                    FilterChip(selected = referralOutcome == out, onClick = { referralOutcome = out }, label = { Text(out.label) })
                }
            }

            Text("Return to Work Status", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IncidentCatalog.RETURN_TO_WORK_OPTIONS.forEach { opt ->
                    FilterChip(selected = returnToWork == opt, onClick = { returnToWork = opt }, label = { Text(opt) })
                }
            }

            OutlinedTextField(value = followUpNotes, onValueChange = { followUpNotes = it }, label = { Text("Follow-up Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())

            PhotoAttachmentsStrip(
                title = "Before First Aid Photos",
                base64Photos = keptBeforeB64 + newBeforePhotos.map { it.base64 },
                maxPhotos = 4,
                onPickFromGallery = {
                    activeSection = "before"
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onCaptureCamera = { launchCamera("before") },
                onRemoveAt = { idx ->
                    if (idx < keptBeforeIds.size) {
                        keptBeforeIds.removeAt(idx); keptBeforeB64.removeAt(idx)
                    } else {
                        newBeforePhotos.removeAt(idx - keptBeforeIds.size)
                    }
                },
                onRotateAt = { idx, rotated ->
                    if (idx < keptBeforeIds.size) {
                        keptBeforeIds.removeAt(idx)
                        if (idx in keptBeforeB64.indices) keptBeforeB64.removeAt(idx)
                        newBeforePhotos.add(0, rotated)
                    } else {
                        val ni = idx - keptBeforeIds.size
                        if (ni in newBeforePhotos.indices) newBeforePhotos[ni] = rotated
                    }
                }
            )

            PhotoAttachmentsStrip(
                title = "After First Aid Photos",
                base64Photos = keptAfterB64 + newAfterPhotos.map { it.base64 },
                maxPhotos = 4,
                onPickFromGallery = {
                    activeSection = "after"
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onCaptureCamera = { launchCamera("after") },
                onRemoveAt = { idx ->
                    if (idx < keptAfterIds.size) {
                        keptAfterIds.removeAt(idx); keptAfterB64.removeAt(idx)
                    } else {
                        newAfterPhotos.removeAt(idx - keptAfterIds.size)
                    }
                },
                onRotateAt = { idx, rotated ->
                    if (idx < keptAfterIds.size) {
                        keptAfterIds.removeAt(idx)
                        if (idx in keptAfterB64.indices) keptAfterB64.removeAt(idx)
                        newAfterPhotos.add(0, rotated)
                    } else {
                        val ni = idx - keptAfterIds.size
                        if (ni in newAfterPhotos.indices) newAfterPhotos[ni] = rotated
                    }
                }
            )

            Button(
                onClick = {
                    viewModel.saveFirstAid(
                        existing = existing,
                        customSerial = customSerial,
                        date = date,
                        time = time,
                        location = location,
                        injuredPersonName = injuredPersonName,
                        companyTeam = companyTeam,
                        workerRole = workerRole,
                        injuryType = injuryType,
                        bodyPart = bodyPart,
                        incidentDescription = incidentDescription,
                        treatmentGiven = treatmentGiven,
                        firstAiderName = firstAiderName,
                        referralOutcome = referralOutcome,
                        returnToWorkStatus = returnToWork,
                        followUpNotes = followUpNotes,
                        keptBeforeIds = keptBeforeIds.toList(),
                        newBeforePhotos = newBeforePhotos.toList(),
                        keptAfterIds = keptAfterIds.toList(),
                        newAfterPhotos = newAfterPhotos.toList(),
                        onSaved = onBack
                    )
                },
                enabled = !isBusy && injuredPersonName.isNotBlank() && location.isNotBlank() && bodyPart.isNotBlank() && treatmentGiven.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_fa_button")
            ) {
                Text(if (existing == null) "Save First Aid Case" else "Update Case")
            }
        }
    }
}
