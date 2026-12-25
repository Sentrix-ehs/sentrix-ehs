package com.example.ui.screens.references

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.export.DocumentSaveHelper
import com.example.data.references.SiteReferenceCategory
import com.example.data.references.SiteReferenceDocument
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.StatusPill
import com.example.ui.components.todayIsoDate
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.SiteReferenceViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteReferenceDocumentsScreen(
    viewModel: SiteReferenceViewModel,
    isManager: Boolean,
    openUploadTrigger: Int = 0,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val colors = SentinelColors.current
    val allDocs by viewModel.documents.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMsg by viewModel.errorMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val categories = remember { SiteReferenceCategory.entries }
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    var showUploadDialog by remember { mutableStateOf(false) }
    var editingDoc by remember { mutableStateOf<SiteReferenceDocument?>(null) }
    var deletingDoc by remember { mutableStateOf<SiteReferenceDocument?>(null) }
    var viewerPair by remember { mutableStateOf<Pair<SiteReferenceDocument, File>?>(null) }
    var shareTargetPair by remember { mutableStateOf<Pair<SiteReferenceDocument, File>?>(null) }

    LaunchedEffect(openUploadTrigger) {
        if (openUploadTrigger > 0 && isManager) {
            showUploadDialog = true
        }
    }

    LaunchedEffect(statusMsg, errorMsg) {
        val msg = errorMsg ?: statusMsg
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    val activeCategory = categories[selectedTabIndex.coerceIn(categories.indices)]
    val filteredDocs = remember(allDocs, activeCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        allDocs.filter { doc ->
            doc.categoryEnum == activeCategory && (
                q.isEmpty() ||
                    doc.title.lowercase().contains(q) ||
                    doc.documentNumber.lowercase().contains(q) ||
                    doc.revisionNumber.lowercase().contains(q) ||
                    doc.activityOrArea.lowercase().contains(q) ||
                    doc.fileName.lowercase().contains(q) ||
                    doc.notes.lowercase().contains(q)
                )
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (isManager) {
                FloatingActionButton(
                    onClick = { showUploadDialog = true },
                    containerColor = colors.emeraldHeader,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("reference_upload_fab")
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = "Upload ${activeCategory.shortLabel} PDF")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isBusy) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.emeraldHeader
                )
            }

            // 3 Dedicated Tabs: HIRA | JSA | WMS
            PrimaryTabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                categories.forEachIndexed { idx, cat ->
                    val count = allDocs.count { it.categoryEnum == cat }
                    Tab(
                        selected = selectedTabIndex == idx,
                        onClick = { selectedTabIndex = idx },
                        text = {
                            Text(
                                text = "${cat.shortLabel} ($count)",
                                fontWeight = if (selectedTabIndex == idx) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("ref_tab_${cat.storageValue.lowercase()}")
                    )
                }
            }

            // Search Bar & Category Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    placeholder = { Text("Search ${activeCategory.shortLabel} title, activity, doc no. or rev...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search documents") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ref_search_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeCategory.fullTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.emeraldHeader,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(
                        label = "PDF · In-App Reader",
                        containerColor = colors.closedGreenSoft,
                        contentColor = colors.emeraldHeader
                    )
                }
            }

            // Document List
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("ref_documents_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredDocs.isEmpty()) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Filled.PictureAsPdf,
                                    contentDescription = null,
                                    tint = colors.emeraldHeader.copy(alpha = 0.7f),
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = if (searchQuery.isBlank()) {
                                        "No ${activeCategory.shortLabel} PDFs Uploaded Yet"
                                    } else {
                                        "No matching ${activeCategory.shortLabel} documents"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isManager) {
                                        activeCategory.emptyHint
                                    } else {
                                        "Once your Site Manager or EHS Lead uploads approved ${activeCategory.shortLabel} PDFs, you can read them in-app right here."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isManager && searchQuery.isBlank()) {
                                    Button(
                                        onClick = { showUploadDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                                        modifier = Modifier.testTag("ref_empty_upload_button")
                                    ) {
                                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Upload ${activeCategory.shortLabel} PDF")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredDocs, key = { it.id }) { doc ->
                        SiteReferenceDocCard(
                            doc = doc,
                            isManager = isManager,
                            onOpenInApp = {
                                viewModel.openPdfForViewing(doc) { file ->
                                    viewerPair = doc to file
                                }
                            },
                            onShare = {
                                viewModel.openPdfForViewing(doc) { file ->
                                    shareTargetPair = doc to file
                                }
                            },
                            onEdit = { editingDoc = doc },
                            onDelete = { deletingDoc = doc }
                        )
                    }
                }
            }
        }
    }

    if (showUploadDialog && isManager) {
        UploadReferencePdfDialog(
            initialCategory = activeCategory,
            isBusy = isBusy,
            onDismiss = { showUploadDialog = false },
            onUpload = { uri, category, title, docNo, revNo, area, effDate, notes ->
                viewModel.uploadPdf(
                    uri = uri,
                    category = category,
                    title = title,
                    documentNumber = docNo,
                    revisionNumber = revNo,
                    activityOrArea = area,
                    effectiveDateIso = effDate,
                    notes = notes
                ) {
                    selectedTabIndex = categories.indexOf(category).coerceAtLeast(0)
                    showUploadDialog = false
                }
            }
        )
    }

    editingDoc?.let { target ->
        EditReferenceMetadataDialog(
            doc = target,
            isBusy = isBusy,
            onDismiss = { editingDoc = null },
            onSave = { category, title, docNo, revNo, area, effDate, notes, editedFileName ->
                viewModel.updateMetadata(
                    doc = target,
                    category = category,
                    title = title,
                    documentNumber = docNo,
                    revisionNumber = revNo,
                    activityOrArea = area,
                    effectiveDateIso = effDate,
                    notes = notes,
                    fileName = editedFileName
                ) {
                    editingDoc = null
                }
            }
        )
    }

    deletingDoc?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingDoc = null },
            title = { Text("Delete ${target.categoryEnum.shortLabel} PDF?", fontWeight = FontWeight.Bold) },
            text = { Text("Remove \"${target.title}\" permanently from your site workspace? Approved team members will no longer see it.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteDocument(target)
                        deletingDoc = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.openRed)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingDoc = null }) { Text("Cancel") }
            }
        )
    }

    viewerPair?.let { (doc, file) ->
        InAppPdfReaderDialog(
            doc = doc,
            pdfFile = file,
            onShare = { shareTargetPair = doc to file },
            onDismiss = { viewerPair = null }
        )
    }

    shareTargetPair?.let { (doc, sourceFile) ->
        ShareReferencePdfDialog(
            doc = doc,
            canPersistRename = isManager,
            onDismiss = { shareTargetPair = null },
            onConfirmShare = { desiredName, persistRename ->
                val cleanPdfName = DocumentSaveHelper.sanitizeDisplayShareFileName(desiredName, "pdf")
                if (persistRename && isManager && cleanPdfName != doc.fileName) {
                    viewModel.renameDocumentFile(doc, cleanPdfName)
                    if (viewerPair?.first?.id == doc.id) {
                        viewerPair = doc.copy(fileName = cleanPdfName) to sourceFile
                    }
                }
                shareTargetPair = null
                scope.launch {
                    DocumentSaveHelper.prepareNamedShareFile(
                        context = context,
                        sourceFile = sourceFile,
                        desiredName = cleanPdfName,
                        defaultExtension = "pdf"
                    ).onSuccess { namedFile ->
                        DocumentSaveHelper.shareFile(
                            context = context,
                            file = namedFile,
                            mimeType = DocumentSaveHelper.MIME_PDF,
                            chooserTitle = "Share ${namedFile.name}"
                        ).onFailure { err ->
                            snackbarHostState.showSnackbar(err.message ?: "Unable to share PDF.")
                        }
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(err.message ?: "Could not prepare PDF for sharing.")
                    }
                }
            }
        )
    }
}

@Composable
private fun SiteReferenceDocCard(
    doc: SiteReferenceDocument,
    isManager: Boolean,
    onOpenInApp: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = SentinelColors.current
    val (accentBg, accentFg) = when (doc.categoryEnum) {
        SiteReferenceCategory.HIRA -> colors.closedGreenSoft to colors.emeraldHeader
        SiteReferenceCategory.JSA -> Color(0xFFE0F2FE) to Color(0xFF0369A1)
        SiteReferenceCategory.WMS -> colors.wipAmberSoft to colors.wipAmber
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenInApp)
            .testTag("ref_doc_card_${doc.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentBg,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.PictureAsPdf,
                            contentDescription = "${doc.categoryEnum.shortLabel} PDF",
                            tint = accentFg,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = "${doc.categoryEnum.shortLabel} · ${doc.revisionNumber.ifBlank { "Rev 00" }}",
                            containerColor = accentBg,
                            contentColor = accentFg
                        )
                        Text(
                            text = doc.formattedFileSize,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaParts = buildList {
                        if (doc.documentNumber.isNotBlank()) add("Doc: ${doc.documentNumber}")
                        if (doc.activityOrArea.isNotBlank()) add(doc.activityOrArea)
                        if (doc.effectiveDateIso.isNotBlank()) add("Eff: ${doc.effectiveDateIso}")
                    }
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (doc.notes.isNotBlank()) {
                        Text(
                            text = doc.notes,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = colors.cardBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onOpenInApp,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("ref_open_pdf_${doc.id}")
                    ) {
                        Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open PDF", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onShare,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("ref_share_pdf_${doc.id}")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share PDF", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share", style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (isManager) {
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("ref_edit_${doc.id}")) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit details", tint = colors.emeraldHeader)
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("ref_delete_${doc.id}")) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete document", tint = colors.openRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UploadReferencePdfDialog(
    initialCategory: SiteReferenceCategory,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onUpload: (
        uri: Uri,
        category: SiteReferenceCategory,
        title: String,
        documentNumber: String,
        revisionNumber: String,
        activityOrArea: String,
        effectiveDateIso: String,
        notes: String
    ) -> Unit
) {
    val colors = SentinelColors.current
    var category by remember { mutableStateOf(initialCategory) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedFileLabel by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var docNumber by remember { mutableStateOf("") }
    var revision by remember { mutableStateOf("Rev 00") }
    var activityOrArea by remember { mutableStateOf("") }
    var effectiveDate by remember { mutableStateOf(todayIsoDate()) }
    var notes by remember { mutableStateOf("") }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            val guessName = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':').orEmpty()
            selectedFileLabel = guessName.ifBlank { "Selected PDF Document" }
            if (title.isBlank() && guessName.isNotBlank()) {
                title = guessName.removeSuffix(".pdf").replace('_', ' ').replace('-', ' ').trim()
            }
        }
    }

    Dialog(onDismissRequest = { if (!isBusy) onDismiss() }) {
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 650.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Upload Site Reference PDF",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "PDF files only (max 8 MB). Approved site members can read it directly inside SENTRIX.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SiteReferenceCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortLabel, fontWeight = FontWeight.Bold) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ref_pick_pdf_button")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = colors.openRed)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (selectedUri == null) "Select PDF Document (.pdf)" else "PDF: $selectedFileLabel",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Document Title *") },
                    placeholder = { Text("e.g., Cleanroom AHU Installation HIRA") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ref_title_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = docNumber,
                        onValueChange = { docNumber = it },
                        label = { Text("Doc Number") },
                        placeholder = { Text("ICLEAN-HIRA-01") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = revision,
                        onValueChange = { revision = it },
                        label = { Text("Revision") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                }
                OutlinedTextField(
                    value = activityOrArea,
                    onValueChange = { activityOrArea = it },
                    label = { Text("Work Activity / Site Area") },
                    placeholder = { Text("e.g., Cleanroom Level 2 / Utility Yard") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                IsoDatePickerField(
                    label = "Effective / Approval Date",
                    isoDate = effectiveDate,
                    onDateSelected = { effectiveDate = it }
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Reference Notes (Optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val uri = selectedUri ?: return@Button
                            onUpload(uri, category, title, docNumber, revision, activityOrArea, effectiveDate, notes)
                        },
                        enabled = !isBusy && selectedUri != null && title.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                        modifier = Modifier.testTag("ref_confirm_upload_button")
                    ) {
                        Text(if (isBusy) "Uploading..." else "Upload PDF")
                    }
                }
            }
        }
    }
}

@Composable
private fun EditReferenceMetadataDialog(
    doc: SiteReferenceDocument,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        category: SiteReferenceCategory,
        title: String,
        documentNumber: String,
        revisionNumber: String,
        activityOrArea: String,
        effectiveDateIso: String,
        notes: String,
        fileName: String
    ) -> Unit
) {
    val colors = SentinelColors.current
    var category by remember { mutableStateOf(doc.categoryEnum) }
    var title by remember { mutableStateOf(doc.title) }
    var fileNameInput by remember {
        mutableStateOf(
            doc.fileName.ifBlank { "${doc.title}.pdf" }.removeSuffix(".pdf").removeSuffix(".PDF")
        )
    }
    var docNumber by remember { mutableStateOf(doc.documentNumber) }
    var revision by remember { mutableStateOf(doc.revisionNumber) }
    var activityOrArea by remember { mutableStateOf(doc.activityOrArea) }
    var effectiveDate by remember { mutableStateOf(doc.effectiveDateIso) }
    var notes by remember { mutableStateOf(doc.notes) }

    Dialog(onDismissRequest = { if (!isBusy) onDismiss() }) {
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Edit Reference Details", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SiteReferenceCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortLabel, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Document Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fileNameInput,
                    onValueChange = { fileNameInput = it },
                    label = { Text("Share / PDF File Name") },
                    suffix = { Text(".pdf") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_ref_filename_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = docNumber,
                        onValueChange = { docNumber = it },
                        label = { Text("Doc Number") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = revision,
                        onValueChange = { revision = it },
                        label = { Text("Revision") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                }
                OutlinedTextField(
                    value = activityOrArea,
                    onValueChange = { activityOrArea = it },
                    label = { Text("Work Activity / Site Area") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                IsoDatePickerField(
                    label = "Effective / Approval Date",
                    isoDate = effectiveDate,
                    onDateSelected = { effectiveDate = it }
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val cleanFileName = DocumentSaveHelper.sanitizeDisplayShareFileName(
                                fileNameInput.ifBlank { title },
                                "pdf"
                            )
                            onSave(category, title, docNumber, revision, activityOrArea, effectiveDate, notes, cleanFileName)
                        },
                        enabled = !isBusy && title.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
                    ) {
                        Text(if (isBusy) "Saving..." else "Save Changes")
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareReferencePdfDialog(
    doc: SiteReferenceDocument,
    canPersistRename: Boolean,
    onDismiss: () -> Unit,
    onConfirmShare: (desiredName: String, persistRename: Boolean) -> Unit
) {
    val colors = SentinelColors.current
    val defaultBaseName = remember(doc.id, doc.fileName, doc.title) {
        val raw = doc.fileName.ifBlank { doc.title.ifBlank { "${doc.categoryEnum.shortLabel}_Document" } }
        raw.removeSuffix(".pdf").removeSuffix(".PDF").trim()
    }
    var fileNameInput by remember(doc.id, defaultBaseName) { mutableStateOf(defaultBaseName) }
    var persistRename by remember(doc.id) { mutableStateOf(true) }
    val previewName = DocumentSaveHelper.sanitizeDisplayShareFileName(
        fileNameInput.ifBlank { defaultBaseName },
        "pdf"
    )
    val isRenamed = previewName != DocumentSaveHelper.sanitizeDisplayShareFileName(defaultBaseName, "pdf")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Share ${doc.categoryEnum.shortLabel} PDF",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Keeps your uploaded file name by default, or edit below before sharing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = fileNameInput,
                    onValueChange = { fileNameInput = it },
                    label = { Text("File Name") },
                    suffix = { Text(".pdf") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("share_ref_filename_input")
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colors.closedGreenSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Will share as: $previewName",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.emeraldHeader,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                if (canPersistRename && isRenamed) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { persistRename = !persistRename }
                    ) {
                        Checkbox(
                            checked = persistRename,
                            onCheckedChange = { persistRename = it }
                        )
                        Text(
                            text = "Save new file name for all team members",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmShare(previewName, persistRename && isRenamed) },
                colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                modifier = Modifier.testTag("confirm_share_ref_pdf_button")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Full-Screen Continuous Vertical-Scroll HD In-App PDF Reader powered by Android's PdfRenderer.
 * - Continuous vertical scrolling across all pages with exact pre-measured page aspect ratios.
 * - Two-tier thread-safe (Mutex) rendering: fast 1600px LRU cache for smooth scrolling +
 *   debounced ultra-HD re-rendering (up to 3400px wide) whenever zoomed in > 130%.
 * - Smooth pinch-to-zoom (100% - 400%), double-tap zoom (100% <-> 250%), full pan when zoomed,
 *   safe-area status/navigation bar padding, and 1-tap Share with clean uploaded filename.
 */
@Composable
fun InAppPdfReaderDialog(
    doc: SiteReferenceDocument,
    pdfFile: File,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SentinelColors.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val renderMutex = remember(pdfFile.absolutePath) { Mutex() }

    var pageCount by remember(pdfFile.absolutePath) { mutableIntStateOf(0) }
    var pageAspectRatios by remember(pdfFile.absolutePath) { mutableStateOf<List<Float>>(emptyList()) }
    var renderError by remember(pdfFile.absolutePath) { mutableStateOf<String?>(null) }

    var zoomScale by remember(pdfFile.absolutePath) { mutableFloatStateOf(1f) }
    var panOffset by remember(pdfFile.absolutePath) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize(1080, 1920)) }

    // Tier-1 LRU bitmap cache (fast crisp scroll bitmaps) + Tier-2 HD zoom bitmap for active page
    val pageCache = remember(pdfFile.absolutePath) {
        object : LruCache<Int, Bitmap>(6) {}
    }
    var hdPageOverlay by remember(pdfFile.absolutePath) { mutableStateOf<Pair<Int, Bitmap>?>(null) }
    var isRenderingHd by remember(pdfFile.absolutePath) { mutableStateOf(false) }

    val rendererHolder = remember(pdfFile.absolutePath) {
        runCatching {
            val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            pfd to renderer
        }.onFailure {
            renderError = it.message ?: "Unable to open PDF."
        }.getOrNull()
    }

    // Pre-read all page dimensions so LazyColumn has exact page heights before scrolling
    LaunchedEffect(rendererHolder) {
        val renderer = rendererHolder?.second ?: return@LaunchedEffect
        val ratios = withContext(Dispatchers.IO) {
            renderMutex.withLock {
                val count = renderer.pageCount
                List(count) { idx ->
                    runCatching {
                        renderer.openPage(idx).use { page ->
                            val w = page.width.coerceAtLeast(1).toFloat()
                            val h = page.height.coerceAtLeast(1).toFloat()
                            (w / h).coerceIn(0.45f, 2.4f)
                        }
                    }.getOrDefault(0.707f)
                }
            }
        }
        pageCount = ratios.size
        pageAspectRatios = ratios
    }

    DisposableEffect(rendererHolder) {
        onDispose {
            pageCache.evictAll()
            hdPageOverlay = null
            runCatching { rendererHolder?.second?.close() }
            runCatching { rendererHolder?.first?.close() }
        }
    }

    val currentVisiblePage by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) {
                listState.firstVisibleItemIndex
            } else {
                val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                visibleItems.minByOrNull { item ->
                    kotlin.math.abs((item.offset + item.size / 2) - viewportCenter)
                }?.index ?: listState.firstVisibleItemIndex
            }
        }
    }

    val zoomTier = when {
        zoomScale >= 2.35f -> 3
        zoomScale >= 1.30f -> 2
        else -> 1
    }

    // Debounced Tier-2 Ultra-HD re-render when user zooms in on dense HIRA / JSA / WMS tables
    LaunchedEffect(rendererHolder, currentVisiblePage, zoomTier) {
        val renderer = rendererHolder?.second ?: return@LaunchedEffect
        if (zoomTier <= 1) {
            hdPageOverlay = null
            isRenderingHd = false
            return@LaunchedEffect
        }
        if (currentVisiblePage !in 0 until renderer.pageCount) return@LaunchedEffect
        delay(130L)
        isRenderingHd = true
        val targetMaxWidth = if (zoomTier == 3) 3400 else 2400
        val hdBmp = withContext(Dispatchers.IO) {
            renderMutex.withLock {
                renderPdfPageBitmap(renderer, currentVisiblePage, targetMaxWidth, maxPixels = 10_500_000)
            }
        }
        if (hdBmp != null) {
            hdPageOverlay = currentVisiblePage to hdBmp
        }
        isRenderingHd = false
    }

    fun clampPan(rawOffset: Offset, scale: Float): Offset {
        if (scale <= 1.02f) return Offset.Zero
        val maxX = ((viewportSize.width * (scale - 1f)) / 2f).coerceAtLeast(0f) + 48f
        val maxY = ((viewportSize.height * (scale - 1f)) / 2f).coerceAtLeast(0f) + 120f
        return Offset(
            x = rawOffset.x.coerceIn(-maxX, maxX),
            y = rawOffset.y.coerceIn(-maxY, maxY)
        )
    }

    fun resetZoom() {
        zoomScale = 1f
        panOffset = Offset.Zero
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF0F172A)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Safe-Area Top Reader Bar
                Surface(
                    color = colors.emeraldHeader,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("pdf_reader_close_button")) {
                            Icon(Icons.Filled.Close, contentDescription = "Close PDF Reader", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = doc.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${doc.categoryEnum.shortLabel} · ${doc.revisionNumber.ifBlank { "Rev 00" }} · Page ${if (pageCount > 0) (currentVisiblePage + 1).coerceIn(1, pageCount) else 0} of $pageCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onShare, modifier = Modifier.testTag("pdf_reader_share_button")) {
                            Icon(Icons.Filled.Share, contentDescription = "Share PDF", tint = Color.White)
                        }
                    }
                }

                // Continuous Vertical-Scroll + Pinch/Double-Tap HD Zoom Viewport
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF1E293B))
                        .clipToBounds()
                        .onSizeChanged { viewportSize = it }
                        .pointerInput(pdfFile.absolutePath) {
                            detectTapGestures(
                                onDoubleTap = { tap ->
                                    if (zoomScale > 1.15f) {
                                        resetZoom()
                                    } else {
                                        val targetScale = 2.5f
                                        val centerX = viewportSize.width / 2f
                                        val centerY = viewportSize.height / 2f
                                        val offset = Offset(
                                            x = (centerX - tap.x) * (targetScale - 1f),
                                            y = (centerY - tap.y) * (targetScale - 1f)
                                        )
                                        zoomScale = targetScale
                                        panOffset = clampPan(offset, targetScale)
                                    }
                                }
                            )
                        }
                        .pointerInput(pdfFile.absolutePath) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    val pressedCount = event.changes.count { it.pressed }
                                    if (pressedCount >= 2) {
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        val nextScale = (zoomScale * zoomChange).coerceIn(1f, 4f)
                                        zoomScale = nextScale
                                        panOffset = clampPan(panOffset + panChange, nextScale)
                                        event.changes.forEach { it.consume() }
                                    } else if (pressedCount == 1 && zoomScale > 1.02f) {
                                        val panChange = event.calculatePan()
                                        if (panChange != Offset.Zero) {
                                            panOffset = clampPan(panOffset + panChange, zoomScale)
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        renderError != null -> {
                            Text(
                                text = renderError ?: "Error loading PDF",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                        pageCount == 0 -> {
                            CircularProgressIndicator(color = Color.White)
                        }
                        else -> {
                            LazyColumn(
                                state = listState,
                                userScrollEnabled = zoomScale <= 1.02f,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = zoomScale
                                        scaleY = zoomScale
                                        translationX = panOffset.x
                                        translationY = panOffset.y
                                    }
                                    .testTag("pdf_pages_lazy_column")
                            ) {
                                items(
                                    count = pageCount,
                                    key = { pageIdx -> pageIdx }
                                ) { pageIdx ->
                                    val ratio = pageAspectRatios.getOrElse(pageIdx) { 0.707f }
                                    val hdBmp = hdPageOverlay?.takeIf { it.first == pageIdx }?.second
                                    PdfScrollPageCard(
                                        pageIndex = pageIdx,
                                        pageCount = pageCount,
                                        aspectRatio = ratio,
                                        renderer = rendererHolder?.second,
                                        renderMutex = renderMutex,
                                        pageCache = pageCache,
                                        hdBitmap = hdBmp
                                    )
                                }
                            }
                        }
                    }

                    // Subtle helper pill when zoomed in so user always knows they can pan or tap Fit
                    if (zoomScale > 1.05f) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xCC0F172A),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp)
                        ) {
                            Text(
                                text = if (isRenderingHd) "Sharpening HD view..." else "HD ${(zoomScale * 100).toInt()}% · Drag to pan · Double-tap to reset",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Safe-Area Bottom Zoom + Page Jump Bar
                Surface(
                    color = Color(0xFF0F172A),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Zoom Controls + 1-Tap Fit Reset
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val next = (zoomScale - 0.5f).coerceAtLeast(1f)
                                    zoomScale = next
                                    panOffset = clampPan(panOffset, next)
                                },
                                modifier = Modifier.testTag("pdf_zoom_out_button")
                            ) {
                                Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out", tint = Color.White)
                            }
                            Text(
                                text = "${(zoomScale * 100).toInt()}%",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = {
                                    val next = (zoomScale + 0.5f).coerceAtMost(4f)
                                    zoomScale = next
                                    panOffset = clampPan(panOffset, next)
                                },
                                modifier = Modifier.testTag("pdf_zoom_in_button")
                            ) {
                                Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in", tint = Color.White)
                            }
                            if (zoomScale > 1.05f) {
                                TextButton(
                                    onClick = { resetZoom() },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("pdf_zoom_fit_button")
                                ) {
                                    Text("Fit", color = Color(0xFFBEF264), fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // Page Jump Controls (scrolls smoothly to Prev/Next page & resets zoom)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val target = (currentVisiblePage - 1).coerceAtLeast(0)
                                    resetZoom()
                                    scope.launch { listState.animateScrollToItem(target) }
                                },
                                enabled = currentVisiblePage > 0,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("pdf_prev_page_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous page", tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Prev", color = Color.White)
                            }
                            OutlinedButton(
                                onClick = {
                                    val target = (currentVisiblePage + 1).coerceAtMost((pageCount - 1).coerceAtLeast(0))
                                    resetZoom()
                                    scope.launch { listState.animateScrollToItem(target) }
                                },
                                enabled = currentVisiblePage + 1 < pageCount,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("pdf_next_page_button")
                            ) {
                                Text("Next", color = Color.White)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next page", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfScrollPageCard(
    pageIndex: Int,
    pageCount: Int,
    aspectRatio: Float,
    renderer: PdfRenderer?,
    renderMutex: Mutex,
    pageCache: LruCache<Int, Bitmap>,
    hdBitmap: Bitmap?
) {
    var baseBitmap by remember(pageIndex, renderer) { mutableStateOf(pageCache.get(pageIndex)) }

    LaunchedEffect(pageIndex, renderer) {
        val pdfRenderer = renderer ?: return@LaunchedEffect
        val cached = pageCache.get(pageIndex)
        if (cached != null && !cached.isRecycled) {
            baseBitmap = cached
            return@LaunchedEffect
        }
        val rendered = withContext(Dispatchers.IO) {
            renderMutex.withLock {
                renderPdfPageBitmap(pdfRenderer, pageIndex, targetWidthPx = 1600, maxPixels = 5_000_000)
            }
        }
        if (rendered != null) {
            pageCache.put(pageIndex, rendered)
            baseBitmap = rendered
        }
    }

    val displayBitmap = hdBitmap?.takeIf { !it.isRecycled } ?: baseBitmap?.takeIf { !it.isRecycled }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Page ${pageIndex + 1} of $pageCount",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f)
            )
            if (hdBitmap != null && !hdBitmap.isRecycled) {
                Text(
                    text = "HD",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFBEF264)
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = Color.White,
            shadowElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
        ) {
            if (displayBitmap != null) {
                Image(
                    bitmap = displayBitmap.asImageBitmap(),
                    contentDescription = "PDF Page ${pageIndex + 1}",
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.High,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = Color(0xFF044E39),
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

private fun renderPdfPageBitmap(
    renderer: PdfRenderer,
    pageIndex: Int,
    targetWidthPx: Int,
    maxPixels: Int
): Bitmap? {
    if (pageIndex !in 0 until renderer.pageCount) return null
    return runCatching {
        renderer.openPage(pageIndex).use { page ->
            val srcW = page.width.coerceAtLeast(1)
            val srcH = page.height.coerceAtLeast(1)
            var outW = targetWidthPx
            var outH = ((srcH.toLong() * outW) / srcW).toInt().coerceAtLeast(240)
            // Keep bitmap allocation strictly within safe memory bounds
            val totalPx = outW.toLong() * outH.toLong()
            if (totalPx > maxPixels) {
                val factor = kotlin.math.sqrt(maxPixels.toDouble() / totalPx.toDouble())
                outW = (outW * factor).toInt().coerceAtLeast(320)
                outH = (outH * factor).toInt().coerceAtLeast(240)
            }
            val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(AndroidColor.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }
    }.getOrNull()
}
