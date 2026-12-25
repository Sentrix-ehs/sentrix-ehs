package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.AiDraftMode
import com.example.data.ai.AiReportSnapshot
import com.example.data.analytics.SafetyAlertEvaluator
import com.example.data.export.DocumentSaveHelper
import com.example.data.model.toMergeable
import com.example.data.workspace.WorkspaceContext
import com.example.ui.components.RenameDocumentDialog
import com.example.ui.components.SafetyAlertsStrip
import com.example.ui.components.SectionHeader
import com.example.ui.components.todayIsoDate
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.AiDraftUiState
import com.example.ui.viewmodel.CertificateViewModel
import com.example.ui.viewmodel.DailyOperationsViewModel
import com.example.ui.viewmodel.EhsAiViewModel
import com.example.ui.viewmodel.EhsViewModel
import com.example.ui.viewmodel.IncidentSafetyViewModel
import com.example.ui.viewmodel.PermitAndKyViewModel
import java.text.NumberFormat
import java.util.Locale

private enum class ReportExportKind {
    OBSERVATIONS_XLSX,
    OBSERVATIONS_PDF,
    GOOD_PRACTICES_XLSX,
    GOOD_PRACTICES_PDF,
    MERGED_PERMITS_PDF,
    MANPOWER_XLSX,
    MANPOWER_PDF,
    DAILY_PERMITS_XLSX,
    DAILY_PERMITS_PDF,
    NEAR_MISS_XLSX,
    CAPA_XLSX,
    FIRST_AID_XLSX,
    FIRST_AID_PDF
}

@Composable
fun ReportsScreen(
    workspaceContext: WorkspaceContext,
    ehsViewModel: EhsViewModel,
    permitAndKyViewModel: PermitAndKyViewModel,
    dailyOpsViewModel: DailyOperationsViewModel,
    incidentViewModel: IncidentSafetyViewModel,
    certificateViewModel: CertificateViewModel? = null,
    onOpenOverdueObservations: () -> Unit = {},
    onOpenExpiringCerts: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val colors = SentinelColors.current
    val siteProfile = remember(workspaceContext.workspace) { workspaceContext.workspace.toSiteProfile() }
    val snackbarHostState = remember { SnackbarHostState() }
    val todayIso = remember { todayIsoDate() }

    val observations by ehsViewModel.observations.collectAsStateWithLifecycle()
    val goodPractices by ehsViewModel.goodPractices.collectAsStateWithLifecycle()
    val tbts by permitAndKyViewModel.tbts.collectAsStateWithLifecycle()
    val permits by permitAndKyViewModel.permits.collectAsStateWithLifecycle()
    val checklists by permitAndKyViewModel.checklists.collectAsStateWithLifecycle()
    val manpowerLogs by dailyOpsViewModel.manpowerLogs.collectAsStateWithLifecycle()
    val dailyPermits by dailyOpsViewModel.dailyPermitLogs.collectAsStateWithLifecycle()
    val nearMisses by incidentViewModel.nearMisses.collectAsStateWithLifecycle()
    val capas by incidentViewModel.capas.collectAsStateWithLifecycle()
    val firstAids by incidentViewModel.firstAids.collectAsStateWithLifecycle()
    val certSummary = certificateViewModel?.dashboardSummary?.collectAsStateWithLifecycle()?.value
    val expiredCertsCount = certSummary?.expiredDocuments ?: 0
    val expiringSoonCertsCount = certSummary?.expiringSoonDocuments ?: 0
    val overdueObsCount = remember(observations, todayIso) {
        observations.count { SafetyAlertEvaluator.isObservationOverdue(it, todayIso) }
    }
    val aiViewModel: EhsAiViewModel = viewModel()
    val aiDraftState by aiViewModel.draftState.collectAsStateWithLifecycle()
    var selectedDraftMode by remember { mutableStateOf(AiDraftMode.SHIFT_BRIEFING) }
    var draftFocusInput by remember { mutableStateOf("") }

    val ehsMsg by ehsViewModel.message.collectAsStateWithLifecycle()
    val permitMsg by permitAndKyViewModel.message.collectAsStateWithLifecycle()
    val dailyMsg by dailyOpsViewModel.message.collectAsStateWithLifecycle()
    val incMsg by incidentViewModel.message.collectAsStateWithLifecycle()

    LaunchedEffect(ehsMsg, permitMsg, dailyMsg, incMsg) {
        val m = ehsMsg ?: permitMsg ?: dailyMsg ?: incMsg
        if (!m.isNullOrBlank()) {
            snackbarHostState.showSnackbar(m)
            ehsViewModel.clearMessage()
            permitAndKyViewModel.clearMessage()
            dailyOpsViewModel.clearMessage()
            incidentViewModel.clearMessage()
        }
    }

    var pendingExportKind by remember { mutableStateOf<ReportExportKind?>(null) }
    var renameDefaultName by remember { mutableStateOf("") }
    var renameExtension by remember { mutableStateOf("xlsx") }
    var showRenameDialog by remember { mutableStateOf(false) }

    val createXlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentSaveHelper.MIME_XLSX)
    ) { uri ->
        val kind = pendingExportKind
        pendingExportKind = null
        if (uri != null && kind != null) {
            when (kind) {
                ReportExportKind.OBSERVATIONS_XLSX -> ehsViewModel.saveObservationsExcelToUri(uri, siteProfile)
                ReportExportKind.GOOD_PRACTICES_XLSX -> ehsViewModel.saveGoodPracticesExcelToUri(uri, siteProfile)
                ReportExportKind.MANPOWER_XLSX -> dailyOpsViewModel.exportManpowerXlsx(uri)
                ReportExportKind.DAILY_PERMITS_XLSX -> dailyOpsViewModel.exportDailyPermitsXlsx(uri)
                ReportExportKind.NEAR_MISS_XLSX -> incidentViewModel.exportNearMissXlsx(uri)
                ReportExportKind.CAPA_XLSX -> incidentViewModel.exportCapaXlsx(uri)
                ReportExportKind.FIRST_AID_XLSX -> incidentViewModel.exportFirstAidXlsx(uri)
                else -> Unit
            }
        }
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentSaveHelper.MIME_PDF)
    ) { uri ->
        val kind = pendingExportKind
        pendingExportKind = null
        if (uri != null && kind != null) {
            when (kind) {
                ReportExportKind.OBSERVATIONS_PDF -> ehsViewModel.saveObservationsPdfToUri(uri, siteProfile)
                ReportExportKind.GOOD_PRACTICES_PDF -> ehsViewModel.saveGoodPracticesPdfToUri(uri, siteProfile)
                ReportExportKind.MERGED_PERMITS_PDF -> {
                    val allMergeable = permits.map { it.toMergeable() } +
                        tbts.map { it.toMergeable() } +
                        checklists.map { it.toMergeable() }
                    permitAndKyViewModel.saveMergedPermitsPdfToUri(uri, allMergeable, siteProfile)
                }
                ReportExportKind.MANPOWER_PDF -> dailyOpsViewModel.exportManpowerPdf(uri)
                ReportExportKind.DAILY_PERMITS_PDF -> dailyOpsViewModel.exportDailyPermitsPdf(uri)
                ReportExportKind.FIRST_AID_PDF -> incidentViewModel.exportFirstAidPdf(uri)
                else -> Unit
            }
        }
    }

    fun requestExport(kind: ReportExportKind, baseName: String, ext: String) {
        pendingExportKind = kind
        renameDefaultName = "${baseName}_${todayIsoDate()}"
        renameExtension = ext
        showRenameDialog = true
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("reports_hub_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader("Site EHS Registers & Compliance Exports")
                Text(
                    text = "Generate branded Excel (.xlsx) and print-ready PDF reports for ${workspaceContext.workspace.companyName} (${workspaceContext.workspace.siteName}). Every export supports 1-tap Share or Save to Device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (overdueObsCount > 0 || expiredCertsCount > 0 || expiringSoonCertsCount > 0) {
                item {
                    SafetyAlertsStrip(
                        overdueObservations = overdueObsCount,
                        expiredCerts = expiredCertsCount,
                        expiringSoonCerts = expiringSoonCertsCount,
                        onOpenOverdueObservations = onOpenOverdueObservations,
                        onOpenExpiringCerts = onOpenExpiringCerts
                    )
                }
            }

            item {
                val latestManpower = manpowerLogs.maxByOrNull { it.dateIso }
                val totalSafeHours = workspaceContext.workspace.openingManHours +
                    manpowerLogs.sumOf { it.totalManHoursPerDay }
                val safeHoursText = NumberFormat.getIntegerInstance(Locale.US).format(totalSafeHours)
                val openObsList = observations.filter { !it.statusEnum.name.equals("CLOSED", true) }
                val snapshot = AiReportSnapshot(
                    siteName = workspaceContext.workspace.siteName,
                    companyName = workspaceContext.workspace.companyName,
                    reportDate = todayIso,
                    safeManHoursText = safeHoursText,
                    latestManpowerSummary = latestManpower?.let {
                        "${it.manDaysPerDay} workers, ${it.totalManHoursPerDay} hrs (${it.dateIso})"
                    } ?: "No daily manpower logged yet",
                    openObservations = observations.count { it.statusEnum.name.equals("OPEN", true) },
                    wipObservations = observations.count { it.statusEnum.name.equals("WORK_IN_PROGRESS", true) },
                    closedObservations = observations.count { it.statusEnum.name.equals("CLOSED", true) },
                    topOpenFindings = openObsList.take(6).map { obs ->
                        val overdueTag = if (SafetyAlertEvaluator.isObservationOverdue(obs, todayIso)) " [OVERDUE]" else ""
                        "${obs.formattedSerial}$overdueTag [${obs.category}] ${obs.areaLocation}: ${obs.description.take(120)}"
                    },
                    goodPracticesCount = goodPractices.size,
                    permitsCount = permits.size,
                    tbtsCount = tbts.size,
                    checklistsCount = checklists.size,
                    nearMissCount = nearMisses.size,
                    openCapaCount = capas.count { !it.status.name.equals("CLOSED", true) },
                    firstAidCount = firstAids.size,
                    expiringCertsCount = expiredCertsCount + expiringSoonCertsCount
                )
                AiReportDraftStudioCard(
                    selectedMode = selectedDraftMode,
                    focusInput = draftFocusInput,
                    draftState = aiDraftState,
                    onSelectMode = { selectedDraftMode = it },
                    onFocusChange = { draftFocusInput = it },
                    onGenerate = {
                        aiViewModel.generateReportDraft(selectedDraftMode, snapshot, draftFocusInput)
                    },
                    onCopy = { text ->
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("SENTRIX AI Draft", text))
                    },
                    onShare = { text ->
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "${selectedDraftMode.label} — ${workspaceContext.workspace.siteName}")
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        runCatching { context.startActivity(Intent.createChooser(share, "Share AI Safety Draft")) }
                    }
                )
            }

            item {
                ReportExportCard(
                    icon = Icons.Filled.ReportProblem,
                    title = "Observations Register",
                    subtitle = "${observations.size} observations (${observations.count { !it.statusEnum.name.equals("CLOSED", true) }} active)",
                    primaryLabel = "Excel (.xlsx)",
                    primaryIcon = Icons.Filled.Download,
                    onPrimary = { requestExport(ReportExportKind.OBSERVATIONS_XLSX, "Observations_Register", "xlsx") },
                    secondaryLabel = "PDF w/ Photos",
                    secondaryIcon = Icons.Filled.PictureAsPdf,
                    onSecondary = { requestExport(ReportExportKind.OBSERVATIONS_PDF, "Observations_Report", "pdf") },
                    enabled = observations.isNotEmpty()
                )
            }

            item {
                ReportExportCard(
                    icon = Icons.Filled.ThumbUp,
                    title = "Good Practices Register",
                    subtitle = "${goodPractices.size} positive safety practices recorded",
                    primaryLabel = "Excel (.xlsx)",
                    primaryIcon = Icons.Filled.Download,
                    onPrimary = { requestExport(ReportExportKind.GOOD_PRACTICES_XLSX, "Good_Practices", "xlsx") },
                    secondaryLabel = "PDF w/ Photos",
                    secondaryIcon = Icons.Filled.PictureAsPdf,
                    onSecondary = { requestExport(ReportExportKind.GOOD_PRACTICES_PDF, "Good_Practices_Report", "pdf") },
                    enabled = goodPractices.isNotEmpty()
                )
            }

            item {
                val mergeCount = tbts.size + permits.size + checklists.size
                ReportExportCard(
                    icon = Icons.Filled.AssignmentTurnedIn,
                    title = "Permits, TBTs & Checklists Pack",
                    subtitle = "${permits.size} Permits · ${tbts.size} TBTs · ${checklists.size} Checklists",
                    primaryLabel = "Merged PDF Pack",
                    primaryIcon = Icons.Filled.PictureAsPdf,
                    onPrimary = { requestExport(ReportExportKind.MERGED_PERMITS_PDF, "Permits_TBT_Pack", "pdf") },
                    enabled = mergeCount > 0
                )
            }

            item {
                ReportExportCard(
                    icon = Icons.Filled.Groups,
                    title = "Daily Manpower & Man-Hours",
                    subtitle = "${manpowerLogs.size} daily shift entries with cumulative totals",
                    primaryLabel = "Excel (.xlsx)",
                    primaryIcon = Icons.Filled.Download,
                    onPrimary = { requestExport(ReportExportKind.MANPOWER_XLSX, "Daily_Manpower_Register", "xlsx") },
                    secondaryLabel = "Landscape PDF",
                    secondaryIcon = Icons.Filled.PictureAsPdf,
                    onSecondary = { requestExport(ReportExportKind.MANPOWER_PDF, "Daily_Manpower_Register", "pdf") },
                    enabled = manpowerLogs.isNotEmpty()
                )
            }

            item {
                ReportExportCard(
                    icon = Icons.Filled.Security,
                    title = "Daily Work Permit Summary",
                    subtitle = "${dailyPermits.size} daily permit tally records",
                    primaryLabel = "Excel (.xlsx)",
                    primaryIcon = Icons.Filled.Download,
                    onPrimary = { requestExport(ReportExportKind.DAILY_PERMITS_XLSX, "Daily_Permits_Summary", "xlsx") },
                    secondaryLabel = "Landscape PDF",
                    secondaryIcon = Icons.Filled.PictureAsPdf,
                    onSecondary = { requestExport(ReportExportKind.DAILY_PERMITS_PDF, "Daily_Permits_Summary", "pdf") },
                    enabled = dailyPermits.isNotEmpty()
                )
            }

            item {
                ReportExportCard(
                    icon = Icons.Filled.Warning,
                    title = "Near Miss & CAPA Registers",
                    subtitle = "${nearMisses.size} Near Misses · ${capas.size} CAPA investigations",
                    primaryLabel = "Near Miss (.xlsx)",
                    primaryIcon = Icons.Filled.Download,
                    onPrimary = { requestExport(ReportExportKind.NEAR_MISS_XLSX, "Near_Miss_Register", "xlsx") },
                    secondaryLabel = "CAPA (.xlsx)",
                    secondaryIcon = Icons.Filled.Download,
                    onSecondary = { requestExport(ReportExportKind.CAPA_XLSX, "CAPA_Register", "xlsx") },
                    enabled = nearMisses.isNotEmpty() || capas.isNotEmpty(),
                    primaryEnabled = nearMisses.isNotEmpty(),
                    secondaryEnabled = capas.isNotEmpty()
                )
            }

            item {
                ReportExportCard(
                    icon = Icons.Filled.MedicalServices,
                    title = "First Aid Cases Register",
                    subtitle = "${firstAids.size} First Aid cases with before/after evidence",
                    primaryLabel = "Excel (.xlsx)",
                    primaryIcon = Icons.Filled.Download,
                    onPrimary = { requestExport(ReportExportKind.FIRST_AID_XLSX, "First_Aid_Register", "xlsx") },
                    secondaryLabel = "PDF w/ Photos",
                    secondaryIcon = Icons.Filled.PictureAsPdf,
                    onSecondary = { requestExport(ReportExportKind.FIRST_AID_PDF, "First_Aid_Report", "pdf") },
                    enabled = firstAids.isNotEmpty()
                )
            }
        }
    }

    if (showRenameDialog) {
        RenameDocumentDialog(
            title = "Export & Share Report",
            defaultFileName = renameDefaultName,
            extension = renameExtension,
            onDismiss = {
                showRenameDialog = false
                pendingExportKind = null
            },
            onShareNow = { sanitizedName ->
                showRenameDialog = false
                val kind = pendingExportKind
                pendingExportKind = null
                when (kind) {
                    ReportExportKind.OBSERVATIONS_XLSX ->
                        ehsViewModel.exportObservationsExcel(context, siteProfile, sanitizedName)
                    ReportExportKind.OBSERVATIONS_PDF ->
                        ehsViewModel.exportObservationsPdf(context, siteProfile, sanitizedName)
                    ReportExportKind.GOOD_PRACTICES_XLSX ->
                        ehsViewModel.exportGoodPracticesExcel(context, siteProfile, sanitizedName)
                    ReportExportKind.GOOD_PRACTICES_PDF ->
                        ehsViewModel.exportGoodPracticesPdf(context, siteProfile, sanitizedName)
                    ReportExportKind.MERGED_PERMITS_PDF -> {
                        val allMergeable = permits.map { it.toMergeable() } +
                            tbts.map { it.toMergeable() } +
                            checklists.map { it.toMergeable() }
                        permitAndKyViewModel.exportMergedPermitsPdf(context, allMergeable, siteProfile, sanitizedName)
                    }
                    ReportExportKind.MANPOWER_XLSX ->
                        dailyOpsViewModel.shareManpowerXlsx(context, sanitizedName)
                    ReportExportKind.MANPOWER_PDF ->
                        dailyOpsViewModel.shareManpowerPdf(context, sanitizedName)
                    ReportExportKind.DAILY_PERMITS_XLSX ->
                        dailyOpsViewModel.shareDailyPermitsXlsx(context, sanitizedName)
                    ReportExportKind.DAILY_PERMITS_PDF ->
                        dailyOpsViewModel.shareDailyPermitsPdf(context, sanitizedName)
                    ReportExportKind.NEAR_MISS_XLSX ->
                        incidentViewModel.shareNearMissXlsx(context, sanitizedName)
                    ReportExportKind.CAPA_XLSX ->
                        incidentViewModel.shareCapaXlsx(context, sanitizedName)
                    ReportExportKind.FIRST_AID_XLSX ->
                        incidentViewModel.shareFirstAidXlsx(context, sanitizedName)
                    ReportExportKind.FIRST_AID_PDF ->
                        incidentViewModel.shareFirstAidPdf(context, sanitizedName)
                    null -> Unit
                }
            },
            onSaveToDevice = { sanitizedName ->
                showRenameDialog = false
                if (renameExtension == "pdf") {
                    createPdfLauncher.launch(sanitizedName)
                } else {
                    createXlsxLauncher.launch(sanitizedName)
                }
            }
        )
    }
}

@Composable
private fun ReportExportCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    primaryLabel: String,
    primaryIcon: ImageVector,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    secondaryIcon: ImageVector? = null,
    onSecondary: (() -> Unit)? = null,
    enabled: Boolean = true,
    primaryEnabled: Boolean = enabled,
    secondaryEnabled: Boolean = enabled
) {
    val colors = SentinelColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(icon, contentDescription = null, tint = colors.emeraldHeader, modifier = Modifier.size(26.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPrimary,
                    enabled = primaryEnabled,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
                ) {
                    Icon(primaryIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(primaryLabel, maxLines = 1)
                }
                if (secondaryLabel != null && secondaryIcon != null && onSecondary != null) {
                    OutlinedButton(
                        onClick = onSecondary,
                        enabled = secondaryEnabled,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(secondaryIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(secondaryLabel, maxLines = 1)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiReportDraftStudioCard(
    selectedMode: AiDraftMode,
    focusInput: String,
    draftState: AiDraftUiState,
    onSelectMode: (AiDraftMode) -> Unit,
    onFocusChange: (String) -> Unit,
    onGenerate: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit
) {
    val colors = SentinelColors.current
    var copiedFeedback by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_report_draft_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.emeraldSoft.copy(alpha = 0.55f)),
        border = BorderStroke(1.2.dp, colors.emeraldHeader.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = colors.emeraldHeader, modifier = Modifier.size(22.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Safety Report Drafts",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.emeraldHeader
                    )
                    Text(
                        text = "Instant drafts built from your live site numbers — ready for WhatsApp, email, or TBT.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AiDraftMode.entries.forEach { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { onSelectMode(mode) },
                        label = { Text(mode.label, maxLines = 1) }
                    )
                }
            }

            OutlinedTextField(
                value = focusInput,
                onValueChange = onFocusChange,
                label = { Text("Optional focus (e.g., scaffolding, night shift)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_report_focus_input")
            )

            Button(
                onClick = {
                    copiedFeedback = false
                    onGenerate()
                },
                enabled = draftState !is AiDraftUiState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generate_ai_report_button")
            ) {
                if (draftState is AiDraftUiState.Loading || draftState is AiDraftUiState.Streaming) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(if (draftState is AiDraftUiState.Streaming) "Drafting with Gemini..." else "Preparing live data...")
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Draft ${selectedMode.label}")
                }
            }

            val draftText = when (draftState) {
                is AiDraftUiState.Streaming -> draftState.text
                is AiDraftUiState.Success -> draftState.text
                else -> null
            }

            if (draftState is AiDraftUiState.Error) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = colors.openRedSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = draftState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.openRed,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (!draftText.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = draftText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                if (draftState is AiDraftUiState.Success) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onCopy(draftText)
                                copiedFeedback = true
                            },
                            modifier = Modifier.weight(1f).testTag("copy_ai_draft_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (copiedFeedback) "Copied" else "Copy")
                        }
                        Button(
                            onClick = { onShare(draftText) },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.safetyOrange),
                            modifier = Modifier.weight(1f).testTag("share_ai_draft_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }
    }
}
