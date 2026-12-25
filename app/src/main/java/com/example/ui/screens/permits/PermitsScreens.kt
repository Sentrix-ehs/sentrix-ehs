package com.example.ui.screens.permits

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.media.EncodedPhoto
import com.example.data.media.PhotoProcessor
import com.example.data.model.MergeablePermitRecord
import com.example.data.model.PermitModuleType
import com.example.data.model.toMergeable
import com.example.data.workspace.WorkspaceContext
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.PhotoAttachmentsStrip
import com.example.ui.components.RenameDocumentDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.todayIsoDate
import com.example.ui.theme.SentinelColors
import androidx.compose.runtime.LaunchedEffect
import com.example.ui.shortcuts.AssistantActionRequest
import com.example.ui.viewmodel.PermitAndKyViewModel
import kotlinx.coroutines.launch

@Composable
fun PermitsModuleScreen(
    workspaceContext: WorkspaceContext,
    viewModel: PermitAndKyViewModel,
    actionRequest: AssistantActionRequest? = null,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(PermitModuleType.TBT) }
    var activeFormModule by remember { mutableStateOf<PermitModuleType?>(null) }
    var editingRecordId by remember { mutableStateOf<String?>(null) }
    var showMergeScreen by remember { mutableStateOf(false) }
    var pendingDeleteRecord by remember { mutableStateOf<MergeablePermitRecord?>(null) }

    val tbts by viewModel.tbts.collectAsStateWithLifecycle()
    val permits by viewModel.permits.collectAsStateWithLifecycle()
    val checklists by viewModel.checklists.collectAsStateWithLifecycle()

    LaunchedEffect(actionRequest?.id) {
        val req = actionRequest ?: return@LaunchedEffect
        val tabIdx = req.targetTab?.coerceIn(0, PermitModuleType.entries.lastIndex)
        val mod = if (tabIdx != null) PermitModuleType.entries[tabIdx] else selectedTab
        selectedTab = mod
        if (req.openCreateDialog) {
            showMergeScreen = false
            editingRecordId = null
            activeFormModule = mod
        }
    }

    val formModule = activeFormModule
    when {
        formModule != null -> {
            val editId = editingRecordId
            val existingTbt = if (formModule == PermitModuleType.TBT && editId != null) tbts.firstOrNull { it.id == editId } else null
            val existingPermit = if (formModule == PermitModuleType.PERMIT && editId != null) permits.firstOrNull { it.id == editId } else null
            val existingChecklist = if (formModule == PermitModuleType.CHECKLIST && editId != null) checklists.firstOrNull { it.id == editId } else null
            PermitModuleFormScreen(
                module = formModule,
                existingTbt = existingTbt,
                existingPermit = existingPermit,
                existingChecklist = existingChecklist,
                workspaceContext = workspaceContext,
                viewModel = viewModel,
                onClose = {
                    activeFormModule = null
                    editingRecordId = null
                }
            )
        }
        showMergeScreen -> {
            PermitPdfMergeScreen(
                workspaceContext = workspaceContext,
                viewModel = viewModel,
                onClose = { showMergeScreen = false }
            )
        }
        else -> {
            BackHandler { onBack() }
            val colors = SentinelColors.current
            val message by viewModel.message.collectAsStateWithLifecycle()

            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    TabRow(
                        selectedTabIndex = PermitModuleType.entries.indexOf(selectedTab),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        PermitModuleType.entries.forEach { mod ->
                            val count = when (mod) {
                                PermitModuleType.TBT -> tbts.size
                                PermitModuleType.PERMIT -> permits.size
                                PermitModuleType.CHECKLIST -> checklists.size
                            }
                            Tab(
                                selected = selectedTab == mod,
                                onClick = { selectedTab = mod },
                                text = { Text("${mod.tabLabel} ($count)", fontWeight = FontWeight.SemiBold) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(selectedTab.displayTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedButton(
                            onClick = { showMergeScreen = true },
                            modifier = Modifier.testTag("open_pdf_merger_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = "Merge PDF", modifier = Modifier.size(18.dp), tint = colors.safetyOrange)
                            Spacer(Modifier.width(6.dp))
                            Text("PDF Merger")
                        }
                    }

                    message?.takeIf { it.isNotBlank() }?.let { statusMsg ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = colors.emeraldSoft,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Text(statusMsg, color = colors.emeraldHeader, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    val mergeableList: List<MergeablePermitRecord> = when (selectedTab) {
                        PermitModuleType.TBT -> tbts.map { it.toMergeable() }
                        PermitModuleType.PERMIT -> permits.map { it.toMergeable() }
                        PermitModuleType.CHECKLIST -> checklists.map { it.toMergeable() }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (mergeableList.isEmpty()) {
                            item {
                                EmptyModuleState(
                                    icon = Icons.Filled.AssignmentTurnedIn,
                                    title = "No ${selectedTab.displayTitle} records yet",
                                    subtitle = "Tap + to upload signed sheets and up to 10 photos."
                                )
                            }
                        } else {
                            items(mergeableList, key = { it.id }) { rec ->
                                val canModify = rec.userId == workspaceContext.currentMember.effectiveUid || workspaceContext.isManager
                                Card(
                                    shape = MaterialTheme.shapes.large,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, colors.cardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = canModify) {
                                            editingRecordId = rec.id
                                            activeFormModule = rec.module
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(rec.formattedSerial, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = colors.emeraldHeader)
                                                StatusPill("${rec.photoIds.size} photos", colors.emeraldSoft, colors.emeraldHeader)
                                            }
                                            if (canModify) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = {
                                                            editingRecordId = rec.id
                                                            activeFormModule = rec.module
                                                        },
                                                        modifier = Modifier.testTag("edit_permit_record_${rec.id}")
                                                    ) {
                                                        Icon(Icons.Filled.Edit, contentDescription = "Edit record", tint = colors.emeraldHeader)
                                                    }
                                                    IconButton(
                                                        onClick = { pendingDeleteRecord = rec },
                                                        modifier = Modifier.testTag("delete_permit_record_${rec.id}")
                                                    ) {
                                                        Icon(Icons.Filled.Delete, contentDescription = "Delete record", tint = colors.openRed)
                                                    }
                                                }
                                            }
                                        }
                                        Text(rec.summary, style = MaterialTheme.typography.bodyMedium)
                                        Text("${rec.location} · ${rec.date} · By ${rec.submittedByName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(84.dp)) }
                    }
                }

                FloatingActionButton(
                    onClick = {
                        editingRecordId = null
                        activeFormModule = selectedTab
                    },
                    containerColor = colors.emeraldHeader,
                    contentColor = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(18.dp)
                        .testTag("add_permit_record_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add ${selectedTab.displayTitle}")
                }
            }

            pendingDeleteRecord?.let { rec ->
                AlertDialog(
                    onDismissRequest = { pendingDeleteRecord = null },
                    title = { Text("Delete ${rec.module.tabLabel} Record?", fontWeight = FontWeight.Bold) },
                    text = { Text("Permanently remove ${rec.formattedSerial} (${rec.location}) from the workspace?") },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.deletePermitModuleRecord(rec.module, rec.id)
                                pendingDeleteRecord = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.openRed)
                        ) {
                            Text("Delete")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingDeleteRecord = null }) { Text("Cancel") }
                    }
                )
            }
        }
    }
}

private data class FormPhotoSlot(
    val existingId: String?,
    val encoded: EncodedPhoto?,
    val base64: String
)

@Composable
private fun PermitModuleFormScreen(
    module: PermitModuleType,
    existingTbt: com.example.data.model.TbtRecord?,
    existingPermit: com.example.data.model.PermitRecord?,
    existingChecklist: com.example.data.model.ChecklistRecord?,
    workspaceContext: WorkspaceContext,
    viewModel: PermitAndKyViewModel,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val colors = SentinelColors.current
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val editingId = existingTbt?.id ?: existingPermit?.id ?: existingChecklist?.id
    val isEditMode = editingId != null

    var customSerial by remember(editingId) {
        mutableStateOf(
            existingTbt?.customSerial
                ?: existingPermit?.customSerial
                ?: existingChecklist?.customSerial
                ?: ""
        )
    }
    var date by remember(editingId) {
        mutableStateOf(
            existingTbt?.date
                ?: existingPermit?.date
                ?: existingChecklist?.date
                ?: todayIsoDate()
        )
    }
    var location by remember(editingId) {
        mutableStateOf(
            existingTbt?.location
                ?: existingPermit?.location
                ?: existingChecklist?.location
                ?: ""
        )
    }
    var description by remember(editingId) {
        mutableStateOf(
            existingTbt?.description
                ?: existingChecklist?.description
                ?: ""
        )
    }
    var permitRequester by remember(editingId) {
        mutableStateOf(existingPermit?.permitRequester ?: "")
    }
    var permitIssued by remember(editingId) {
        mutableStateOf(existingPermit?.permitIssued ?: "")
    }
    var verifiedByEhs by remember(editingId) {
        mutableStateOf(existingPermit?.verifiedByEhs ?: workspaceContext.submittedByName)
    }
    val photoSlots = remember(editingId) { mutableStateListOf<FormPhotoSlot>() }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(editingId) {
        val existingIds = existingTbt?.photoIds
            ?: existingPermit?.photoIds
            ?: existingChecklist?.photoIds
            ?: emptyList()
        if (existingIds.isNotEmpty() && photoSlots.isEmpty()) {
            val loaded = viewModel.loadPhotos(existingIds)
            existingIds.forEach { pid ->
                val b64 = loaded[pid]?.dataBase64.orEmpty()
                if (b64.isNotBlank()) {
                    photoSlots.add(FormPhotoSlot(existingId = pid, encoded = null, base64 = b64))
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingUri
        if (ok && uri != null) {
            scope.launch {
                viewModel.compressUri(uri).onSuccess { enc ->
                    if (photoSlots.size < 10) {
                        photoSlots.add(FormPhotoSlot(existingId = null, encoded = enc, base64 = enc.base64))
                    }
                }
            }
        }
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.compressUri(uri).onSuccess { enc ->
                    if (photoSlots.size < 10) {
                        photoSlots.add(FormPhotoSlot(existingId = null, encoded = enc, base64 = enc.base64))
                    }
                }
            }
        }
    }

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
            Text(
                text = if (isEditMode) "Edit ${module.displayTitle}" else "New ${module.displayTitle}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.emeraldHeader
            )
            OutlinedButton(onClick = onClose) { Text("Back") }
        }

        IsoDatePickerField("Date", date, { date = it })
        OutlinedTextField(
            value = customSerial,
            onValueChange = { customSerial = it },
            label = { Text("Custom Serial No. (Optional)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = location,
            onValueChange = { location = it },
            label = { Text("Area / Location *") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth()
        )

        if (module == PermitModuleType.PERMIT) {
            OutlinedTextField(
                value = permitRequester,
                onValueChange = { permitRequester = it },
                label = { Text("Permit Requester *") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = permitIssued,
                onValueChange = { permitIssued = it },
                label = { Text("Permit Issued By *") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = verifiedByEhs,
                onValueChange = { verifiedByEhs = it },
                label = { Text("Verified by EHS *") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(if (module == PermitModuleType.TBT) "Toolbox Talk Topic & Summary *" else "Checklist Description *") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }

        PhotoAttachmentsStrip(
            title = "Signed Sheets & Evidence Photos (${photoSlots.size}/10)",
            base64Photos = photoSlots.map { it.base64 },
            maxPhotos = 10,
            onCaptureCamera = {
                val uri = PhotoProcessor.createTempCameraUri(context, module.moduleKey)
                pendingUri = uri
                cameraLauncher.launch(uri)
            },
            onPickFromGallery = {
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onRemoveAt = { idx -> if (idx in photoSlots.indices) photoSlots.removeAt(idx) }
        )

        Button(
            onClick = {
                val keptIds = photoSlots.mapNotNull { it.existingId }
                val newUploads = photoSlots.mapNotNull { it.encoded }
                if (isEditMode && editingId != null) {
                    if (module == PermitModuleType.PERMIT) {
                        viewModel.updatePermit(
                            recordId = editingId,
                            customSerial = customSerial,
                            permitRequester = permitRequester,
                            permitIssued = permitIssued,
                            verifiedByEhs = verifiedByEhs,
                            location = location,
                            date = date,
                            keptPhotoIds = keptIds,
                            newPhotos = newUploads,
                            onSaved = onClose
                        )
                    } else {
                        viewModel.updateTbtOrChecklist(
                            module = module,
                            recordId = editingId,
                            customSerial = customSerial,
                            date = date,
                            description = description,
                            location = location,
                            keptPhotoIds = keptIds,
                            newPhotos = newUploads,
                            onSaved = onClose
                        )
                    }
                } else {
                    if (module == PermitModuleType.PERMIT) {
                        viewModel.savePermit(customSerial, permitRequester, permitIssued, verifiedByEhs, location, date, newUploads, onClose)
                    } else {
                        viewModel.saveTbtOrChecklist(module, customSerial, date, description, location, newUploads, onClose)
                    }
                }
            },
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_permit_record_button"),
            colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
        ) {
            if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            else Text(if (isEditMode) "Update ${module.tabLabel} Record" else "Save ${module.tabLabel} Record", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PermitPdfMergeScreen(
    workspaceContext: WorkspaceContext,
    viewModel: PermitAndKyViewModel,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val colors = SentinelColors.current
    val tbts by viewModel.tbts.collectAsStateWithLifecycle()
    val permits by viewModel.permits.collectAsStateWithLifecycle()
    val checklists by viewModel.checklists.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val allRecords = remember(tbts, permits, checklists) {
        tbts.map { it.toMergeable() } + permits.map { it.toMergeable() } + checklists.map { it.toMergeable() }
    }
    val selectedIds = remember { mutableStateListOf<String>() }
    var showRenameDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Multi-Record PDF Merger", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
                Text("Select TBTs, Permits, and Checklists to merge in TBT → Permit → Checklist order.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = onClose) { Text("Back") }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(allRecords, key = { "${it.module.moduleKey}_${it.id}" }) { rec ->
                val checked = rec.id in selectedIds
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { if (checked) selectedIds.remove(rec.id) else selectedIds.add(rec.id) },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, if (checked) colors.emeraldHeader else colors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { if (it) selectedIds.add(rec.id) else selectedIds.remove(rec.id) }
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${rec.formattedSerial} (${rec.module.tabLabel})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${rec.date} · ${rec.location} · ${rec.photoIds.size} photos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        Button(
            onClick = { showRenameDialog = true },
            enabled = !isBusy && selectedIds.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.safetyOrange)
        ) {
            if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            else Text("Merge ${selectedIds.size} Record(s) into PDF", fontWeight = FontWeight.Bold)
        }
    }

    val saveMergedPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(com.example.data.export.DocumentSaveHelper.MIME_PDF)
    ) { uri ->
        if (uri != null) {
            val chosen = allRecords.filter { it.id in selectedIds }
            viewModel.saveMergedPermitsPdfToUri(uri, chosen, workspaceContext.toSiteProfile())
        }
    }

    if (showRenameDialog) {
        RenameDocumentDialog(
            title = "Export Merged Permits Pack (.pdf)",
            defaultFileName = "Site_Permits_Pack_${todayIsoDate()}.pdf",
            extension = "pdf",
            onDismiss = { showRenameDialog = false },
            onShareNow = { fileName ->
                showRenameDialog = false
                val chosen = allRecords.filter { it.id in selectedIds }
                viewModel.exportMergedPermitsPdf(context, chosen, workspaceContext.toSiteProfile(), fileName)
            },
            onSaveToDevice = { fileName ->
                showRenameDialog = false
                saveMergedPdfLauncher.launch(fileName)
            }
        )
    }
}
