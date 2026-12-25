package com.example.ui.screens.certificates

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.analytics.SafetyAlertEvaluator
import com.example.data.certificates.CertificateCategorySummary
import com.example.data.certificates.CertificateDocument
import com.example.data.certificates.CertificateStatus
import com.example.data.certificates.CertificateStatusFilter
import com.example.data.certificates.PredefinedCertificateCategory
import com.example.data.export.DocumentSaveHelper
import com.example.data.media.PhotoProcessor
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.SafetyAlertsStrip
import com.example.ui.components.StatusPill
import com.example.ui.shortcuts.AssistantActionRequest
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.CertificateViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CertificateManagementScreen(
    viewModel: CertificateViewModel,
    currentUid: String,
    isManager: Boolean,
    actionRequest: AssistantActionRequest? = null
) {
    val summary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val tpiSummaries by viewModel.tpiSummaries.collectAsStateWithLifecycle()
    val ppeSummaries by viewModel.ppeSummaries.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val colors = SentinelColors.current
    val context = LocalContext.current

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var statusFilter by remember { mutableStateOf(CertificateStatusFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    val expandedCategories = remember { mutableStateMapOf<String, Boolean>() }

    var uploadTargetCategory by remember { mutableStateOf<PredefinedCertificateCategory?>(null) }
    var viewerPair by remember { mutableStateOf<Pair<CertificateDocument, File>?>(null) }

    LaunchedEffect(actionRequest?.id) {
        val req = actionRequest ?: return@LaunchedEffect
        val targetTab = req.targetTab?.coerceIn(0, 1) ?: selectedTab
        selectedTab = targetTab
        if (req.openCreateDialog) {
            val list = if (targetTab == 0) tpiSummaries else ppeSummaries
            val preferred = list.firstOrNull { it.status == CertificateStatus.EXPIRED }
                ?: list.firstOrNull { it.status == CertificateStatus.NOT_UPLOADED }
                ?: list.firstOrNull { it.status == CertificateStatus.EXPIRING_SOON }
                ?: list.firstOrNull()
            uploadTargetCategory = preferred?.category
        } else if (req.prefillText == "FILTER_ALERTS") {
            val tpiExpired = tpiSummaries.any { it.status == CertificateStatus.EXPIRED }
            val ppeExpired = ppeSummaries.any { it.status == CertificateStatus.EXPIRED }
            val tpiSoon = tpiSummaries.any { it.status == CertificateStatus.EXPIRING_SOON }
            val ppeSoon = ppeSummaries.any { it.status == CertificateStatus.EXPIRING_SOON }
            when {
                tpiExpired -> { selectedTab = 0; statusFilter = CertificateStatusFilter.EXPIRED }
                ppeExpired -> { selectedTab = 1; statusFilter = CertificateStatusFilter.EXPIRED }
                tpiSoon -> { selectedTab = 0; statusFilter = CertificateStatusFilter.EXPIRING_SOON }
                ppeSoon -> { selectedTab = 1; statusFilter = CertificateStatusFilter.EXPIRING_SOON }
            }
        }
    }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    val activeList = if (selectedTab == 0) tpiSummaries else ppeSummaries
    val filteredList = remember(activeList, statusFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        activeList.filter { item ->
            val matchesFilter = when (statusFilter) {
                CertificateStatusFilter.ALL -> true
                CertificateStatusFilter.VALID_OR_UPLOADED -> item.status.isGreen
                CertificateStatusFilter.EXPIRING_SOON -> item.status == CertificateStatus.EXPIRING_SOON
                CertificateStatusFilter.EXPIRED -> item.status == CertificateStatus.EXPIRED
                CertificateStatusFilter.NOT_UPLOADED -> item.status == CertificateStatus.NOT_UPLOADED
            }
            val matchesSearch = q.isEmpty() ||
                item.category.name.lowercase().contains(q) ||
                item.documents.any { it.documentName.lowercase().contains(q) || it.contractorName.lowercase().contains(q) }
            matchesFilter && matchesSearch
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("TPI (${summary.uploadedTpiCategories}/${summary.totalTpiCategories})") },
                    modifier = Modifier.testTag("tab_tpi_certs")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("PPE (${summary.uploadedPpeCategories}/${summary.totalPpeCategories})") },
                    modifier = Modifier.testTag("tab_ppe_certs")
                )
            }
            if (isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = colors.emeraldHeader),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Certificate Compliance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                                Text("${summary.progressPercent}%", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimary)
                            }
                            LinearProgressIndicator(
                                progress = { summary.progressFraction },
                                modifier = Modifier.fillMaxWidth().height(8.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f)
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Uploaded: ${summary.totalDocumentsUploaded}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary)
                                Text("Expiring ≤30d: ${summary.expiringSoonDocuments}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary)
                                Text("Expired: ${summary.expiredDocuments}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                    }
                }

                if (summary.expiredDocuments > 0 || summary.expiringSoonDocuments > 0) {
                    item {
                        SafetyAlertsStrip(
                            overdueObservations = 0,
                            expiredCerts = summary.expiredDocuments,
                            expiringSoonCerts = summary.expiringSoonDocuments,
                            onOpenOverdueObservations = {},
                            onOpenExpiringCerts = {
                                val tpiExpired = tpiSummaries.any { it.status == CertificateStatus.EXPIRED }
                                val ppeExpired = ppeSummaries.any { it.status == CertificateStatus.EXPIRED }
                                val tpiSoon = tpiSummaries.any { it.status == CertificateStatus.EXPIRING_SOON }
                                when {
                                    tpiExpired -> { selectedTab = 0; statusFilter = CertificateStatusFilter.EXPIRED }
                                    ppeExpired -> { selectedTab = 1; statusFilter = CertificateStatusFilter.EXPIRED }
                                    tpiSoon -> { selectedTab = 0; statusFilter = CertificateStatusFilter.EXPIRING_SOON }
                                    else -> { selectedTab = 1; statusFilter = CertificateStatusFilter.EXPIRING_SOON }
                                }
                            }
                        )
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search equipment, PPE, or contractor...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CertificateStatusFilter.entries.forEach { f ->
                            FilterChip(
                                selected = statusFilter == f,
                                onClick = { statusFilter = f },
                                label = { Text(f.label) }
                            )
                        }
                    }
                }

                items(filteredList, key = { it.category.id }) { catSummary ->
                    val expanded = expandedCategories[catSummary.category.id] ?: catSummary.isUploaded
                    CertificateCategoryCard(
                        summary = catSummary,
                        expanded = expanded,
                        currentUid = currentUid,
                        isManager = isManager,
                        onToggleExpand = { expandedCategories[catSummary.category.id] = !expanded },
                        onUploadClick = { uploadTargetCategory = catSummary.category },
                        onViewDoc = { doc ->
                            viewModel.openCertificateFile(doc) { file ->
                                viewerPair = doc to file
                            }
                        },
                        onDeleteDoc = { doc -> viewModel.deleteCertificate(doc) }
                    )
                }
            }
        }
    }

    uploadTargetCategory?.let { category ->
        CertificateUploadDialog(
            category = category,
            isBusy = isBusy,
            onDismiss = { uploadTargetCategory = null },
            onUpload = { uri, docName, contractor, expiry ->
                viewModel.uploadFromUri(uri, category, docName, contractor, expiry) {
                    uploadTargetCategory = null
                }
            }
        )
    }

    val shareScope = rememberCoroutineScope()
    viewerPair?.let { (doc, file) ->
        CertificateViewerDialog(
            document = doc,
            file = file,
            onShare = {
                shareScope.launch {
                    val desired = doc.documentName.ifBlank { doc.categoryName }
                    val ext = doc.fileExtension.ifBlank { if (doc.isPdf) "pdf" else file.extension.ifBlank { "jpg" } }
                    val prepared = DocumentSaveHelper.prepareNamedShareFile(context, file, desired, ext).getOrDefault(file)
                    DocumentSaveHelper.shareFile(context, prepared, doc.mimeType, "Share ${prepared.name}")
                }
            },
            onDismiss = { viewerPair = null }
        )
    }
}

@Composable
private fun CertificateCategoryCard(
    summary: CertificateCategorySummary,
    expanded: Boolean,
    currentUid: String,
    isManager: Boolean,
    onToggleExpand: () -> Unit,
    onUploadClick: () -> Unit,
    onViewDoc: (CertificateDocument) -> Unit,
    onDeleteDoc: (CertificateDocument) -> Unit
) {
    val colors = SentinelColors.current
    val (bg, fg) = statusColors(summary.status)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.cardBorder),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(11.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(summary.category.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${summary.documentCount} document(s) uploaded",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(summary.status.label, bg, fg)
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = "Expand category"
                )
            }

            if (expanded) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = colors.cardBorder)
                Spacer(Modifier.height(10.dp))

                summary.documents.forEach { doc ->
                    val docStatus = doc.evaluateStatus()
                    val (dBg, dFg) = statusColors(docStatus)
                    val canDelete = isManager || doc.userId == currentUid
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = colors.mutedSurface,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (doc.isPdf) Icons.Filled.Description else Icons.Filled.Image,
                                contentDescription = doc.documentType.storageValue,
                                tint = colors.emeraldHeader,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.documentName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                val meta = buildString {
                                    if (doc.contractorName.isNotBlank()) append("${doc.contractorName} · ")
                                    append(doc.formattedFileSize)
                                    if (doc.displayExpiryDate.isNotBlank()) append(" · Exp: ${doc.displayExpiryDate}")
                                }
                                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(4.dp))
                                val countdown = SafetyAlertEvaluator.certificateCountdownLabel(doc)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(docStatus.label, dBg, dFg)
                                    if (!countdown.isNullOrBlank()) {
                                        StatusPill(countdown, dFg, androidx.compose.ui.graphics.Color.White)
                                    }
                                }
                            }
                            IconButton(onClick = { onViewDoc(doc) }) {
                                Icon(Icons.Filled.Visibility, contentDescription = "View certificate")
                            }
                            if (canDelete) {
                                IconButton(onClick = { onDeleteDoc(doc) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete certificate", tint = colors.danger)
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onUploadClick,
                    modifier = Modifier.fillMaxWidth().testTag("upload_cert_${summary.category.id}")
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = "Upload certificate", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Upload PDF / Image (up to 8 MB)")
                }
            }
        }
    }
}

@Composable
private fun statusColors(status: CertificateStatus): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> {
    val colors = SentinelColors.current
    return when (status) {
        CertificateStatus.EXPIRED -> colors.dangerSoft to colors.danger
        CertificateStatus.EXPIRING_SOON -> colors.amberSoft to colors.amberAccent
        CertificateStatus.VALID, CertificateStatus.UPLOADED -> colors.emeraldSoft to colors.emeraldHeader
        CertificateStatus.NOT_UPLOADED -> colors.mutedSurface to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
private fun CertificateUploadDialog(
    category: PredefinedCertificateCategory,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onUpload: (Uri, String, String, String) -> Unit
) {
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var docName by remember { mutableStateOf("") }
    var contractor by remember { mutableStateOf("") }
    var expiryIso by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) selectedUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Upload ${category.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("application/pdf", "image/jpeg", "image/png")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = "Choose file", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (selectedUri == null) "Select PDF / JPG / PNG" else "File Selected (Tap to Change)")
                }
                OutlinedTextField(
                    value = docName,
                    onValueChange = { docName = it },
                    label = { Text("Certificate Title (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contractor,
                    onValueChange = { contractor = it },
                    label = { Text("Contractor / Issuing Lab") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                IsoDatePickerField(
                    label = "Expiry Date (optional)",
                    isoDate = expiryIso,
                    onDateSelected = { expiryIso = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { selectedUri?.let { onUpload(it, docName, contractor, expiryIso) } },
                enabled = !isBusy && selectedUri != null
            ) {
                Text("Upload")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CertificateViewerDialog(
    document: CertificateDocument,
    file: File,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    var renderedPages by remember(file.absolutePath) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var loadError by remember(file.absolutePath) { mutableStateOf<String?>(null) }

    LaunchedEffect(file.absolutePath) {
        withContext(Dispatchers.IO) {
            runCatching {
                if (document.isPdf) {
                    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    pfd.use { fd ->
                        PdfRenderer(fd).use { renderer ->
                            val count = renderer.pageCount.coerceAtMost(20)
                            val list = ArrayList<Bitmap>(count)
                            for (i in 0 until count) {
                                renderer.openPage(i).use { page ->
                                    val scale = 1200f / page.width.coerceAtLeast(1)
                                    val w = (page.width * scale).toInt().coerceIn(300, 1400)
                                    val h = (page.height * scale).toInt().coerceIn(300, 2000)
                                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                    bmp.eraseColor(android.graphics.Color.WHITE)
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    list.add(bmp)
                                }
                            }
                            list
                        }
                    }
                } else {
                    listOfNotNull(PhotoProcessor.decodeFileSampled(file.absolutePath, maxDimension = 1600))
                }
            }.fold(
                onSuccess = { renderedPages = it },
                onFailure = { loadError = it.message ?: "Unable to preview file." }
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close viewer") }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(document.documentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("${document.categoryName} · ${document.formattedFileSize}", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = onShare) { Icon(Icons.Filled.Share, contentDescription = "Share certificate") }
                }
                HorizontalDivider()
                val errText = loadError
                if (errText != null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(errText, color = MaterialTheme.colorScheme.error)
                    }
                } else if (renderedPages.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Rendering document…")
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        renderedPages.forEachIndexed { idx, bmp ->
                            Card(elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Page ${idx + 1}",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
