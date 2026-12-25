package com.example.ui.screens.governance

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.security.ActiveTenantContext
import com.example.data.security.AuditActionType
import com.example.data.security.AuditLogEntry
import com.example.data.security.EhsCollectionSpec
import com.example.data.security.PlatformRole
import com.example.data.security.SoftDeletedEhsRecord
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.StatusPill
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.MultiCompanyGovernanceViewModel
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Governance & Audit Hub (Phase 4):
 * - Tab 0: Soft-Deleted Records & Audited Restoration (strictly COMPANY_ADMIN / EHS_MANAGER)
 * - Tab 1: Immutable Audit Log Viewer with action filters, search, and JSON diff preview
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditAndRecoveryHubScreen(
    activeContext: ActiveTenantContext?,
    viewModel: MultiCompanyGovernanceViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val colors = SentinelColors.current
    val multiContext = activeContext as? ActiveTenantContext.MultiCompanySiteMode

    if (multiContext == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.Center
        ) {
            EmptyModuleState(
                icon = Icons.Filled.History,
                title = "Switch to a Multi-Company Site",
                subtitle = "Soft-delete recovery and immutable audit timelines operate on multi-company sites. Use the top site switcher to open a registered company site; legacy workspace records remain untouched."
            )
        }
        return
    }

    val selectedCollection by viewModel.selectedCollection.collectAsStateWithLifecycle()
    val softDeletedRecords by viewModel.softDeletedRecords.collectAsStateWithLifecycle()
    val auditScopeCompany by viewModel.auditScopeCompany.collectAsStateWithLifecycle()
    val auditActionFilter by viewModel.auditActionFilter.collectAsStateWithLifecycle()
    val auditSearchQuery by viewModel.auditSearchQuery.collectAsStateWithLifecycle()
    val filteredAuditLogs by viewModel.filteredAuditLogs.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var recordPendingRestore by remember { mutableStateOf<SoftDeletedEhsRecord?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US) }

    val canRestoreRecords = multiContext.role == PlatformRole.COMPANY_ADMIN ||
        multiContext.role == PlatformRole.EHS_MANAGER
    val canReadCompanyAudit = multiContext.role == PlatformRole.COMPANY_ADMIN ||
        multiContext.role == PlatformRole.VIEWER

    LaunchedEffect(multiContext.company.id, multiContext.site.id, canReadCompanyAudit) {
        viewModel.bindAuditAndRecoveryHub(
            companyId = multiContext.company.id,
            siteId = multiContext.site.id,
            canReadCompanyAudit = canReadCompanyAudit
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = colors.emeraldHeader
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Soft-Deleted (${softDeletedRecords.size})", fontWeight = FontWeight.SemiBold) },
                modifier = Modifier.testTag("audit_hub_tab_deleted")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Audit Log (${filteredAuditLogs.size})", fontWeight = FontWeight.SemiBold) },
                modifier = Modifier.testTag("audit_hub_tab_logs")
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!errorMessage.isNullOrBlank()) {
                item { FeedbackBanner(text = errorMessage!!, isError = true, onDismiss = viewModel::clearMessages) }
            }
            if (!statusMessage.isNullOrBlank()) {
                item { FeedbackBanner(text = statusMessage!!, isError = false, onDismiss = viewModel::clearMessages) }
            }

            if (selectedTab == 0) {
                item {
                    Text(
                        text = "Original EHS records are preserved on soft deletion. Permanent deletion is blocked by Firestore Security Rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EhsCollectionSpec.entries.forEach { spec ->
                            FilterChip(
                                selected = selectedCollection == spec,
                                onClick = { viewModel.selectCollectionForRecovery(spec) },
                                label = { Text(spec.displayLabel) },
                                modifier = Modifier.testTag("recovery_filter_${spec.collectionName}")
                            )
                        }
                    }
                }

                if (softDeletedRecords.isEmpty()) {
                    item {
                        EmptyModuleState(
                            icon = Icons.Filled.DeleteSweep,
                            title = "No Soft-Deleted ${selectedCollection.displayLabel}",
                            subtitle = "Archived records from ${multiContext.site.siteName} will appear here with original details, actor UID, timestamp, and deletion reason."
                        )
                    }
                } else {
                    items(softDeletedRecords, key = { "${it.collectionName}_${it.id}" }) { record ->
                        val deletedAtStr = record.deletedAt?.toDate()?.let { dateFmt.format(it) } ?: "Pending timestamp"
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = record.titleSummary,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusPill(
                                        label = "ARCHIVED",
                                        containerColor = colors.wipAmberSoft,
                                        contentColor = colors.wipAmber
                                    )
                                }
                                Text(
                                    text = "Record ID: ${record.id} · Status: ${record.originalStatus.ifBlank { "Submitted" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Deleted by: ${record.deletedBy.ifBlank { "Unknown" }} · $deletedAtStr",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Reason: ${record.deletionReason.ifBlank { "Not specified" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.openRed
                                )
                                if (canRestoreRecords) {
                                    Button(
                                        onClick = { recordPendingRestore = record },
                                        enabled = !isBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp)
                                            .testTag("restore_record_button_${record.id}")
                                    ) {
                                        Icon(Icons.Filled.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Restore Record (Audited)", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // ===== TAB 1: IMMUTABLE AUDIT LOG VIEWER =====
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = colors.infoBlueSoft,
                        border = BorderStroke(1.dp, colors.infoBlue.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = colors.infoBlue, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Audit entries are append-only in Firestore Rules (edits and deletions are denied). Client-written audit logs are transparent and not tamper-proof until server-side Cloud Functions triggers are enabled in a later paid phase.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (canReadCompanyAudit) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !auditScopeCompany,
                                    onClick = { viewModel.setAuditScopeCompany(false) },
                                    label = { Text("Site Audit Log") },
                                    modifier = Modifier.testTag("audit_scope_site")
                                )
                                FilterChip(
                                    selected = auditScopeCompany,
                                    onClick = { viewModel.setAuditScopeCompany(true) },
                                    label = { Text("Company Audit Log") },
                                    modifier = Modifier.testTag("audit_scope_company")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = auditSearchQuery,
                            onValueChange = viewModel::setAuditSearchQuery,
                            placeholder = { Text("Search actor, record ID, module, or reason…") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search audit logs") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("audit_search_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = auditActionFilter == null,
                                onClick = { viewModel.setAuditActionFilter(null) },
                                label = { Text("All Actions") }
                            )
                            listOf(
                                AuditActionType.CREATE,
                                AuditActionType.EDIT,
                                AuditActionType.APPROVE,
                                AuditActionType.REJECT,
                                AuditActionType.SOFT_DELETE,
                                AuditActionType.RESTORE,
                                AuditActionType.ROLE_CHANGE,
                                AuditActionType.OVERRIDE_24H
                            ).forEach { action ->
                                FilterChip(
                                    selected = auditActionFilter == action,
                                    onClick = { viewModel.setAuditActionFilter(action) },
                                    label = { Text(action.storageValue) }
                                )
                            }
                        }
                    }
                }

                if (filteredAuditLogs.isEmpty()) {
                    item {
                        EmptyModuleState(
                            icon = Icons.Filled.History,
                            title = "No Matching Audit Entries",
                            subtitle = "Create, edit, approve, soft-delete, restore, and role-change actions will appear here in chronological order."
                        )
                    }
                } else {
                    items(filteredAuditLogs, key = { it.id.ifBlank { "${it.recordId}_${it.timestamp?.seconds}" } }) { entry ->
                        AuditLogEntryCard(entry = entry, dateFmt = dateFmt)
                    }
                }
            }
        }
    }

    recordPendingRestore?.let { target ->
        RestoreRecordDialog(
            record = target,
            onDismiss = { recordPendingRestore = null },
            onConfirm = { reason ->
                viewModel.restoreSoftDeletedRecord(target, multiContext.role, reason)
                recordPendingRestore = null
            }
        )
    }
}

@Composable
private fun AuditLogEntryCard(
    entry: AuditLogEntry,
    dateFmt: SimpleDateFormat
) {
    val colors = SentinelColors.current
    var expanded by remember { mutableStateOf(false) }
    val timestampStr = entry.timestamp?.toDate()?.let { dateFmt.format(it) } ?: "Server timestamp pending"

    val (pillBg, pillFg) = when (entry.actionEnum) {
        AuditActionType.SOFT_DELETE, AuditActionType.REJECT -> colors.openRedSoft to colors.openRed
        AuditActionType.RESTORE, AuditActionType.APPROVE, AuditActionType.CREATE -> colors.closedGreenSoft to colors.closedGreen
        AuditActionType.OVERRIDE_24H, AuditActionType.ROLE_CHANGE -> colors.wipAmberSoft to colors.wipAmber
        else -> colors.infoBlueSoft to colors.infoBlue
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(label = entry.action, containerColor = pillBg, contentColor = pillFg)
                    Text(
                        text = entry.entityType,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse details" else "Expand details",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Actor: ${entry.actorEmail.ifBlank { entry.actorUid }} (${entry.actorRole.ifBlank { "Member" }})",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Record: ${entry.recordId} · $timestampStr",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (entry.reason.isNotBlank()) {
                Text(
                    text = "Reason: ${entry.reason}",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (expanded) {
                HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Previous Values",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.openRed
                )
                Text(
                    text = entry.previousValuesJson.ifBlank { "{}" },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                )
                Text(
                    text = "Updated Values",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.closedGreen
                )
                Text(
                    text = entry.updatedValuesJson.ifBlank { "{}" },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                )
            }
        }
    }
}

@Composable
private fun RestoreRecordDialog(
    record: SoftDeletedEhsRecord,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restore Soft-Deleted Record", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Restoring \"${record.titleSummary}\" sets isDeleted = false and appends a permanent RESTORE entry to the site audit log.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Restore Reason (min 3 chars) *") },
                    minLines = 2,
                    modifier = Modifier.testTag("restore_reason_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(reason.trim()) },
                enabled = reason.trim().length >= 3,
                modifier = Modifier.testTag("confirm_restore_record_button")
            ) {
                Text("Confirm Restore", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
