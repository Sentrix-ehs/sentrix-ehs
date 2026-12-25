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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import com.example.ui.components.formatIsoDateDisplay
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
    var calendarViewMode by remember { mutableStateOf(false) }
    var activeFormModule by remember { mutableStateOf<PermitModuleType?>(null) }
    var editingRecordId by remember { mutableStateOf<String?>(null) }
    var showMergeScreen by remember { mutableStateOf(false) }
    var pendingDeleteRecord by remember { mutableStateOf<MergeablePermitRecord?>(null) }
    val calendarSelectedKeys = remember { mutableStateListOf<String>() }
    var showCalendarRenameDialog by remember { mutableStateOf(false) }
    var calendarExportDateLabel by remember { mutableStateOf(todayIsoDate()) }

    val tbts by viewModel.tbts.collectAsStateWithLifecycle()
    val permits by viewModel.permits.collectAsStateWithLifecycle()
    val checklists by viewModel.checklists.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val allMergeable = remember(tbts, permits, checklists) {
        tbts.map { it.toMergeable() } + permits.map { it.toMergeable() } + checklists.map { it.toMergeable() }
    }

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
                    // Compact View Switcher: List Tabs vs Calendar / Date View
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.mutedSurface,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(modifier = Modifier.padding(2.dp)) {
                                listOf(
                                    Triple(false, Icons.Filled.ViewList, "List Tabs"),
                                    Triple(true, Icons.Filled.CalendarMonth, "Calendar")
                                ).forEach { (isCal, icon, label) ->
                                    val active = calendarViewMode == isCal
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (active) colors.emeraldHeader else Color.Transparent,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { calendarViewMode = isCal }
                                            .testTag(if (isCal) "permits_mode_calendar" else "permits_mode_list")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = label,
                                                tint = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { showMergeScreen = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("open_pdf_merger_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = "Merge PDF", modifier = Modifier.size(16.dp), tint = colors.emeraldAccent)
                            Spacer(Modifier.width(4.dp))
                            Text("PDF Pack", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }

                    message?.takeIf { it.isNotBlank() }?.let { statusMsg ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = colors.emeraldSoft,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                        ) {
                            Text(statusMsg, color = colors.emeraldHeader, modifier = Modifier.padding(8.dp), style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    if (calendarViewMode) {
                        PermitCalendarDateView(
                            allRecords = allMergeable,
                            selectedExportKeys = calendarSelectedKeys,
                            currentUid = workspaceContext.currentMember.effectiveUid,
                            isManager = workspaceContext.isManager,
                            isBusy = isBusy,
                            onEditRecord = { rec ->
                                editingRecordId = rec.id
                                activeFormModule = rec.module
                            },
                            onDeleteRecord = { rec -> pendingDeleteRecord = rec },
                            onExportSelected = { activeDate ->
                                calendarExportDateLabel = activeDate
                                showCalendarRenameDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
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

                        val mergeableList: List<MergeablePermitRecord> = when (selectedTab) {
                            PermitModuleType.TBT -> tbts.map { it.toMergeable() }
                            PermitModuleType.PERMIT -> permits.map { it.toMergeable() }
                            PermitModuleType.CHECKLIST -> checklists.map { it.toMergeable() }
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = canModify) {
                                                editingRecordId = rec.id
                                                activeFormModule = rec.module
                                            }
                                    ) {
                                        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Text(rec.formattedSerial, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = colors.emeraldHeader)
                                                    StatusPill(photoCountLabel(rec.photoIds.size), colors.emeraldSoft, colors.emeraldHeader)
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
                            item { Spacer(Modifier.height(80.dp)) }
                        }
                    }
                }

                if (!(calendarViewMode && calendarSelectedKeys.isNotEmpty())) {
                    FloatingActionButton(
                        onClick = {
                            editingRecordId = null
                            activeFormModule = selectedTab
                        },
                        containerColor = colors.emeraldHeader,
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp)
                            .testTag("add_permit_record_fab")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add ${selectedTab.displayTitle}")
                    }
                }
            }

            val context = LocalContext.current
            val saveCalendarPdfLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument(com.example.data.export.DocumentSaveHelper.MIME_PDF)
            ) { uri ->
                if (uri != null) {
                    val chosen = allMergeable.filter { "${it.module.moduleKey}_${it.id}" in calendarSelectedKeys }
                    viewModel.saveMergedPermitsPdfToUri(uri, chosen, workspaceContext.toSiteProfile())
                }
            }

            if (showCalendarRenameDialog) {
                RenameDocumentDialog(
                    title = "Export Selected Documents (.pdf)",
                    defaultFileName = "SENTRIX_Site_Pack_${calendarExportDateLabel}.pdf",
                    extension = "pdf",
                    onDismiss = { showCalendarRenameDialog = false },
                    onShareNow = { fileName ->
                        showCalendarRenameDialog = false
                        val chosen = allMergeable.filter { "${it.module.moduleKey}_${it.id}" in calendarSelectedKeys }
                        viewModel.exportMergedPermitsPdf(context, chosen, workspaceContext.toSiteProfile(), fileName)
                    },
                    onSaveToDevice = { fileName ->
                        showCalendarRenameDialog = false
                        saveCalendarPdfLauncher.launch(fileName)
                    }
                )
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
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
            onRemoveAt = { idx -> if (idx in photoSlots.indices) photoSlots.removeAt(idx) },
            onRotateAt = { idx, rotated ->
                if (idx in photoSlots.indices) {
                    photoSlots[idx] = FormPhotoSlot(
                        existingId = null,
                        encoded = rotated,
                        base64 = rotated.base64
                    )
                }
            }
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

@OptIn(ExperimentalLayoutApi::class)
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
        (tbts.map { it.toMergeable() } + permits.map { it.toMergeable() } + checklists.map { it.toMergeable() })
            .sortedWith(
                compareByDescending<MergeablePermitRecord> { it.date }
                    .thenBy { it.module.mergeOrder }
                    .thenBy { it.serialNumber }
            )
    }
    var filterModule by remember { mutableStateOf<PermitModuleType?>(null) }
    val filteredRecords = remember(allRecords, filterModule) {
        if (filterModule == null) allRecords else allRecords.filter { it.module == filterModule }
    }
    val groupedByDate = remember(filteredRecords) {
        filteredRecords.groupBy { it.date.ifBlank { "Undated" } }
    }
    val selectedKeys = remember { mutableStateListOf<String>() }
    var showRenameDialog by remember { mutableStateOf(false) }

    fun recKey(rec: MergeablePermitRecord): String = "${rec.module.moduleKey}_${rec.id}"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Date-Wise PDF Pack", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = colors.emeraldHeader)
                Text("Auto-oriented & tightly packed · Date → TBT → Permit → Checklist", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = onClose) { Text("Back") }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(null to "All (${allRecords.size})")
                .plus(PermitModuleType.entries.map { m -> m to "${m.tabLabel} (${allRecords.count { it.module == m }})" })
                .forEach { (mod, label) ->
                    val active = filterModule == mod
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) colors.emeraldHeader else colors.mutedSurface,
                        border = BorderStroke(1.dp, if (active) colors.emeraldHeader else colors.cardBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { filterModule = mod }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            if (selectedKeys.isNotEmpty()) {
                TextButton(onClick = { selectedKeys.clear() }) {
                    Text("Clear (${selectedKeys.size})", style = MaterialTheme.typography.labelSmall, color = colors.openRed, fontWeight = FontWeight.Bold)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            groupedByDate.forEach { (isoDate, dayList) ->
                val allDaySelected = dayList.all { recKey(it) in selectedKeys }
                item(key = "hdr_$isoDate") {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.emeraldSoft,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (allDaySelected) {
                                    dayList.forEach { selectedKeys.remove(recKey(it)) }
                                } else {
                                    dayList.forEach { r ->
                                        val k = recKey(r)
                                        if (k !in selectedKeys) selectedKeys.add(k)
                                    }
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
                                    checked = allDaySelected,
                                    onCheckedChange = { checkAll ->
                                        if (checkAll) {
                                            dayList.forEach { r ->
                                                val k = recKey(r)
                                                if (k !in selectedKeys) selectedKeys.add(k)
                                            }
                                        } else {
                                            dayList.forEach { selectedKeys.remove(recKey(it)) }
                                        }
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
                items(dayList, key = { recKey(it) }) { rec ->
                    val k = recKey(rec)
                    val checked = k in selectedKeys
                    val accent = rec.module.accentColor()
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (checked) selectedKeys.remove(k) else selectedKeys.add(k) },
                        shape = MaterialTheme.shapes.medium,
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (checked) colors.emeraldSoft.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, if (checked) accent else colors.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { if (it && k !in selectedKeys) selectedKeys.add(k) else if (!it) selectedKeys.remove(k) }
                            )
                            Spacer(Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(rec.formattedSerial, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = accent)
                                    StatusPill(rec.module.tabLabel, accent.copy(alpha = 0.12f), accent)
                                    Text(photoCountLabel(rec.photoIds.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("${rec.location} · ${rec.summary}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = { showRenameDialog = true },
            enabled = !isBusy && selectedKeys.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
        ) {
            if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            else Text("Export ${selectedKeys.size} Selected into Auto-Aligned PDF", fontWeight = FontWeight.Bold)
        }
    }

    val saveMergedPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(com.example.data.export.DocumentSaveHelper.MIME_PDF)
    ) { uri ->
        if (uri != null) {
            val chosen = allRecords.filter { recKey(it) in selectedKeys }
            viewModel.saveMergedPermitsPdfToUri(uri, chosen, workspaceContext.toSiteProfile())
        }
    }

    if (showRenameDialog) {
        RenameDocumentDialog(
            title = "Export Merged Permits Pack (.pdf)",
            defaultFileName = "SENTRIX_Permits_Pack_${todayIsoDate()}.pdf",
            extension = "pdf",
            onDismiss = { showRenameDialog = false },
            onShareNow = { fileName ->
                showRenameDialog = false
                val chosen = allRecords.filter { recKey(it) in selectedKeys }
                viewModel.exportMergedPermitsPdf(context, chosen, workspaceContext.toSiteProfile(), fileName)
            },
            onSaveToDevice = { fileName ->
                showRenameDialog = false
                saveMergedPdfLauncher.launch(fileName)
            }
        )
    }
}
