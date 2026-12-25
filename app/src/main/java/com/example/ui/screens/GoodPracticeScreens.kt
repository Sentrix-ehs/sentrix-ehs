package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.data.workspace.WorkspaceContext
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.PhotoAttachmentsStrip
import com.example.ui.components.RenameDocumentDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.UserAvatar
import com.example.ui.components.todayIsoDate
import com.example.ui.shortcuts.AssistantActionRequest
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.EhsViewModel
import kotlinx.coroutines.launch

@Composable
fun GoodPracticesModuleScreen(
    workspaceContext: WorkspaceContext,
    viewModel: EhsViewModel,
    actionRequest: AssistantActionRequest? = null,
    onBack: () -> Unit
) {
    var creatingNew by remember { mutableStateOf(false) }

    LaunchedEffect(actionRequest?.id) {
        if (actionRequest != null && actionRequest.openCreateDialog) {
            creatingNew = true
        }
    }

    if (creatingNew) {
        GoodPracticeFormScreen(
            workspaceContext = workspaceContext,
            viewModel = viewModel,
            onClose = { creatingNew = false }
        )
    } else {
        BackHandler { onBack() }
        val context = LocalContext.current
        val colors = SentinelColors.current
        val practices by viewModel.goodPractices.collectAsStateWithLifecycle()
        val message by viewModel.message.collectAsStateWithLifecycle()
        var showExportDialog by remember { mutableStateOf(false) }
        var exportFormat by remember { mutableStateOf("xlsx") }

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
                        Surface(shape = MaterialTheme.shapes.medium, color = colors.closedGreenSoft, modifier = Modifier.fillMaxWidth()) {
                            Text(statusMsg, color = colors.closedGreen, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    SectionHeader(
                        title = "Good Practices (${practices.size})",
                        subtitle = "Recognize safe behaviors, housekeeping excellence, and positive field initiatives.",
                        trailing = {
                            Row {
                                IconButton(
                                    onClick = {
                                        exportFormat = "xlsx"
                                        showExportDialog = true
                                    }
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = "Export Good Practices Excel", tint = colors.emeraldHeader)
                                }
                                IconButton(
                                    onClick = {
                                        exportFormat = "pdf"
                                        showExportDialog = true
                                    }
                                ) {
                                    Icon(Icons.Filled.PictureAsPdf, contentDescription = "Export Good Practices PDF with Photos", tint = colors.emeraldHeader)
                                }
                            }
                        }
                    )
                }

                if (practices.isEmpty()) {
                    item {
                        EmptyModuleState(
                            icon = Icons.Filled.ThumbUp,
                            title = "No good practices recorded yet",
                            subtitle = "Tap + to capture a safety good practice with up to 6 site photos."
                        )
                    }
                } else {
                    items(practices, key = { it.id }) { gp ->
                        val author = workspaceContext.memberByUid(gp.userId)
                        val canDelete = gp.userId == workspaceContext.currentMember.effectiveUid || workspaceContext.isManager
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${gp.formattedSerial} · ${gp.displayDate}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.closedGreen)
                                    if (canDelete) {
                                        IconButton(onClick = { viewModel.deleteGoodPractice(gp) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete Good Practice", tint = colors.openRed)
                                        }
                                    }
                                }
                                Text(gp.description, style = MaterialTheme.typography.bodyMedium)
                                if (gp.remarks.isNotBlank()) {
                                    Text("Remarks: ${gp.remarks}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        UserAvatar(gp.observedBy, author?.profilePhotoBase64, size = 24.dp)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Observed by ${gp.observedBy}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("${gp.photoIds.size} photo(s)", style = MaterialTheme.typography.labelSmall, color = colors.emeraldHeader)
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(84.dp)) }
            }

            FloatingActionButton(
                onClick = { creatingNew = true },
                containerColor = colors.emeraldHeader,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .testTag("add_good_practice_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Good Practice")
            }
        }

        val saveGpXlsxLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument(com.example.data.export.DocumentSaveHelper.MIME_XLSX)
        ) { uri -> if (uri != null) viewModel.saveGoodPracticesExcelToUri(uri, workspaceContext.toSiteProfile()) }

        val saveGpPdfLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument(com.example.data.export.DocumentSaveHelper.MIME_PDF)
        ) { uri -> if (uri != null) viewModel.saveGoodPracticesPdfToUri(uri, workspaceContext.toSiteProfile()) }

        if (showExportDialog) {
            val isPdf = exportFormat == "pdf"
            RenameDocumentDialog(
                title = if (isPdf) "Export Good Practices PDF (.pdf)" else "Export Good Practices (.xlsx)",
                defaultFileName = "Good_Practices_${todayIsoDate()}.$exportFormat",
                extension = exportFormat,
                onDismiss = { showExportDialog = false },
                onShareNow = { name ->
                    showExportDialog = false
                    if (isPdf) {
                        viewModel.exportGoodPracticesPdf(context, workspaceContext.toSiteProfile(), name)
                    } else {
                        viewModel.exportGoodPracticesExcel(context, workspaceContext.toSiteProfile(), name)
                    }
                },
                onSaveToDevice = { name ->
                    showExportDialog = false
                    if (isPdf) saveGpPdfLauncher.launch(name) else saveGpXlsxLauncher.launch(name)
                }
            )
        }
    }
}

@Composable
private fun GoodPracticeFormScreen(
    workspaceContext: WorkspaceContext,
    viewModel: EhsViewModel,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = SentinelColors.current
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var practiceDate by remember { mutableStateOf(todayIsoDate()) }
    var description by remember { mutableStateOf("") }
    var observedBy by remember { mutableStateOf(workspaceContext.submittedByName) }
    var remarks by remember { mutableStateOf("") }
    val photos = remember { mutableStateListOf<EncodedPhoto>() }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingUri
        if (ok && uri != null) {
            scope.launch { viewModel.compressUri(uri).onSuccess { if (photos.size < 6) photos.add(it) } }
        }
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch { viewModel.compressUri(uri).onSuccess { if (photos.size < 6) photos.add(it) } }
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
            Text("Log Good Practice", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.emeraldHeader)
            OutlinedButton(onClick = onClose) { Text("Back") }
        }

        IsoDatePickerField("Practice Date", practiceDate, { practiceDate = it })
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Positive Safety Practice *") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("gp_description_input")
        )
        OutlinedTextField(
            value = observedBy,
            onValueChange = { observedBy = it },
            label = { Text("Observed By") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = remarks,
            onValueChange = { remarks = it },
            label = { Text("Remarks") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        PhotoAttachmentsStrip(
            title = "Site Evidence Photos",
            base64Photos = photos.map { it.base64 },
            maxPhotos = 6,
            onCaptureCamera = {
                val uri = PhotoProcessor.createTempCameraUri(context, "gp_photo")
                pendingUri = uri
                cameraLauncher.launch(uri)
            },
            onPickFromGallery = {
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onRemoveAt = { photos.removeAt(it) },
            onRotateAt = { idx, rotated ->
                if (idx in photos.indices) photos[idx] = rotated
            }
        )

        Button(
            onClick = {
                viewModel.saveGoodPractice(practiceDate, description, observedBy, remarks, photos.toList(), onClose)
            },
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_good_practice_button"),
            colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
        ) {
            if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            else Text("Submit Good Practice", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(24.dp))
    }
}
