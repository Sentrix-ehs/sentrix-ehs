package com.example.ui.screens.governance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CorporateFare
import androidx.compose.material.icons.filled.DomainAdd
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.security.ActiveTenantContext
import com.example.data.security.AuthorizedSiteEntry
import com.example.data.security.InviteRedemptionState
import com.example.data.security.PlatformRole
import com.example.ui.components.StatusPill
import com.example.ui.theme.SentinelColors
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Compact interactive pill placed inside the emerald TopAppBar displaying the active
 * company, site, and role, opening the multi-company / legacy site switcher sheet on tap.
 */
@Composable
fun TopBarSiteContextPill(
    activeContext: ActiveTenantContext?,
    fallbackCompany: String,
    fallbackSite: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val companyLabel = activeContext?.displayCompanyName?.ifBlank { fallbackCompany } ?: fallbackCompany
    val siteLabel = activeContext?.displaySiteName?.ifBlank { fallbackSite } ?: fallbackSite
    val modeBadge = when (activeContext) {
        is ActiveTenantContext.MultiCompanySiteMode -> activeContext.displayRoleLabel
        is ActiveTenantContext.LegacyWorkspaceMode -> activeContext.displayRoleLabel
        null -> "Legacy"
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("top_bar_site_switcher_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = companyLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$siteLabel · $modeBadge",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription = "Switch company or site",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Subtle read-only notice displayed whenever a user switches into a multi-company site with
 * the `VIEWER` role.
 */
@Composable
fun ViewerReadOnlyBanner(
    companyName: String,
    siteName: String,
    modifier: Modifier = Modifier
) {
    val colors = SentinelColors.current
    Surface(
        color = colors.infoBlueSoft,
        border = BorderStroke(1.dp, colors.infoBlue.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("viewer_read_only_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Visibility,
                contentDescription = "Read-only mode",
                tint = colors.infoBlue,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Read-Only Viewer · $companyName ($siteName). Creating, editing, and deleting records are disabled.",
                style = MaterialTheme.typography.labelMedium,
                color = colors.infoBlue,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanySiteSwitcherSheet(
    activeContext: ActiveTenantContext?,
    authorizedSites: List<AuthorizedSiteEntry>,
    isPlatformSuperAdmin: Boolean,
    isBusy: Boolean,
    onSelectEntry: (AuthorizedSiteEntry) -> Unit,
    onOpenJoinCompanySite: () -> Unit,
    onOpenPlatformAdminConsole: () -> Unit,
    onOpenCompanyAdminConsole: () -> Unit,
    onOpenAuditAndRecovery: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SentinelColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }

    val activeCompositeKey = when (activeContext) {
        is ActiveTenantContext.LegacyWorkspaceMode -> "legacy:${activeContext.workspaceContext.workspaceId}"
        is ActiveTenantContext.MultiCompanySiteMode -> "saas:${activeContext.company.id}:${activeContext.site.id}"
        null -> ""
    }

    val filtered = remember(authorizedSites, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) authorizedSites
        else authorizedSites.filter { entry ->
            entry.companyName.lowercase().contains(q) ||
                entry.siteName.lowercase().contains(q) ||
                entry.siteLocation.lowercase().contains(q) ||
                entry.effectiveRoleLabel.lowercase().contains(q)
        }
    }

    val legacyEntries = filtered.filter { it.isLegacyWorkspace }
    val multiCompanyGroups = filtered.filterNot { it.isLegacyWorkspace }.groupBy { it.companyName }

    val canOpenCompanyAdmin = activeContext is ActiveTenantContext.MultiCompanySiteMode &&
        activeContext.role == PlatformRole.COMPANY_ADMIN
    val canOpenAuditHub = activeContext is ActiveTenantContext.MultiCompanySiteMode

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Switch Company & Site",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Dual-mode access across legacy workspaces and registered multi-company sites.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = colors.emeraldHeader
                    )
                }
            }

            if (authorizedSites.size >= 4) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter companies or sites…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search sites") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("switcher_search_input")
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (multiCompanyGroups.isNotEmpty()) {
                    multiCompanyGroups.forEach { (companyName, sites) ->
                        item(key = "hdr_$companyName") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Icon(
                                    Icons.Filled.CorporateFare,
                                    contentDescription = null,
                                    tint = colors.emeraldHeader,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = companyName.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.emeraldHeader,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        items(sites, key = { it.compositeKey }) { entry ->
                            SwitcherSiteRow(
                                entry = entry,
                                isSelected = entry.compositeKey == activeCompositeKey,
                                onClick = {
                                    onSelectEntry(entry)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }

                if (legacyEntries.isNotEmpty()) {
                    item(key = "hdr_legacy") {
                        Text(
                            text = "LEGACY SITE WORKSPACE (PRESERVED)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(legacyEntries, key = { it.compositeKey }) { entry ->
                        SwitcherSiteRow(
                            entry = entry,
                            isSelected = entry.compositeKey == activeCompositeKey,
                            onClick = {
                                onSelectEntry(entry)
                                onDismiss()
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = colors.cardBorder)

            Button(
                onClick = {
                    onDismiss()
                    onOpenJoinCompanySite()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("switcher_join_company_site_button"),
                colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
            ) {
                Icon(Icons.Filled.DomainAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Join Company Site (Invite Token)", fontWeight = FontWeight.Bold)
            }

            if (isPlatformSuperAdmin || canOpenCompanyAdmin || canOpenAuditHub) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isPlatformSuperAdmin) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenPlatformAdminConsole()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("switcher_platform_admin_button")
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = colors.emeraldHeader)
                            Spacer(Modifier.width(8.dp))
                            Text("Platform Super Admin Console", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (canOpenCompanyAdmin) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenCompanyAdminConsole()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("switcher_company_admin_button")
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = colors.emeraldHeader)
                            Spacer(Modifier.width(8.dp))
                            Text("Company Admin Console", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (canOpenAuditHub) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenAuditAndRecovery()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("switcher_audit_hub_button")
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = colors.safetyOrange)
                            Spacer(Modifier.width(8.dp))
                            Text("Soft-Delete Recovery & Audit Log", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SwitcherSiteRow(
    entry: AuthorizedSiteEntry,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = SentinelColors.current
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) colors.emeraldSoft else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) colors.emeraldHeader else colors.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("switcher_entry_${entry.siteId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (entry.isLegacyWorkspace) Icons.Filled.Apartment else Icons.Filled.LocationOn,
                contentDescription = null,
                tint = if (isSelected) colors.emeraldHeader else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = entry.siteName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${entry.companyName} · ${entry.siteLocation.ifBlank { "Site Workspace" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        label = entry.effectiveRoleLabel,
                        containerColor = if (entry.role == PlatformRole.VIEWER && !entry.isLegacyWorkspace) {
                            colors.infoBlueSoft
                        } else {
                            colors.emeraldSoft
                        },
                        contentColor = if (entry.role == PlatformRole.VIEWER && !entry.isLegacyWorkspace) {
                            colors.infoBlue
                        } else {
                            colors.emeraldHeader
                        }
                    )
                    if (entry.hasFirstAidCapability) {
                        StatusPill(
                            label = "First Aid",
                            containerColor = colors.safetyOrangeSoft,
                            contentColor = colors.safetyOrange
                        )
                    }
                    if (entry.companyStatus == "SUSPENDED") {
                        StatusPill(
                            label = "Suspended",
                            containerColor = colors.openRedSoft,
                            contentColor = colors.openRed
                        )
                    }
                }
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected site",
                    tint = colors.emeraldHeader
                )
            }
        }
    }
}

/**
 * Reusable high-entropy multi-company invite verification and verified-email pre-approval
 * redemption card used in both Onboarding (Tab 2) and the in-app Join Company Site dialog.
 */
@Composable
fun CompanyInviteRedemptionCard(
    state: InviteRedemptionState,
    onPreviewInvite: (combinedOrCompanyId: String, explicitToken: String) -> Unit,
    onEnrollWithPreApproval: (companyId: String, siteId: String) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SentinelColors.current
    var combinedOrCompanyId by remember { mutableStateOf("") }
    var explicitToken by remember { mutableStateOf("") }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US) }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DomainAdd,
                    contentDescription = "Join Company Site",
                    tint = colors.emeraldHeader
                )
                Column {
                    Text(
                        text = "Join a Multi-Company Site",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Paste a shareable companyId:token string or enter your Company ID and high-entropy invite token.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = combinedOrCompanyId,
                onValueChange = {
                    combinedOrCompanyId = it
                    if (state !is InviteRedemptionState.Idle) onReset()
                },
                label = { Text("Company ID or companyId:token *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("company_invite_id_input")
            )

            OutlinedTextField(
                value = explicitToken,
                onValueChange = {
                    explicitToken = it
                    if (state !is InviteRedemptionState.Idle) onReset()
                },
                label = { Text("Invite Token (optional if pasted above)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("company_invite_token_input")
            )

            val isLoading = state is InviteRedemptionState.Validating || state is InviteRedemptionState.Submitting
            Button(
                onClick = { onPreviewInvite(combinedOrCompanyId, explicitToken) },
                enabled = !isLoading && combinedOrCompanyId.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("verify_company_invite_button"),
                colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
            ) {
                if (state is InviteRedemptionState.Validating) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("Verify High-Entropy Invite", fontWeight = FontWeight.Bold)
                }
            }

            when (state) {
                is InviteRedemptionState.Error -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = colors.openRedSoft,
                        border = BorderStroke(1.dp, colors.openRed.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.openRed,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                is InviteRedemptionState.Success -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = colors.closedGreenSoft,
                        border = BorderStroke(1.dp, colors.closedGreen.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.closedGreen,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                is InviteRedemptionState.PreviewReady -> {
                    val invite = state.invite
                    val roleLabel = PlatformRole.fromStorage(invite.assignedRole).displayLabel
                    val expText = invite.expiresAt?.toDate()?.let { dateFmt.format(it) } ?: "No expiry"
                    val remaining = (invite.maxUses - invite.usedCount).coerceAtLeast(0)
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = colors.emeraldSoft,
                        border = BorderStroke(1.dp, colors.emeraldHeader.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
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
                                Text(
                                    text = "Verified Invite Token",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.emeraldHeader,
                                    fontWeight = FontWeight.Bold
                                )
                                StatusPill(
                                    label = roleLabel,
                                    containerColor = colors.emeraldHeader,
                                    contentColor = Color.White
                                )
                            }
                            Text(
                                text = "Company: ${invite.companyId}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Site: ${invite.siteId}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Expires: $expText · Remaining uses: $remaining",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = { onEnrollWithPreApproval(invite.companyId, invite.siteId) },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("confirm_enroll_company_site_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.safetyOrange)
                            ) {
                                Text("Complete Verified-Email Enrollment", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                else -> Unit
            }
        }
    }
}

@Composable
fun JoinCompanySiteDialog(
    state: InviteRedemptionState,
    onPreviewInvite: (combinedOrCompanyId: String, explicitToken: String) -> Unit,
    onEnrollWithPreApproval: (companyId: String, siteId: String) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {
            onReset()
            onDismiss()
        },
        title = { Text("Join Company Site", fontWeight = FontWeight.Bold) },
        text = {
            CompanyInviteRedemptionCard(
                state = state,
                onPreviewInvite = onPreviewInvite,
                onEnrollWithPreApproval = onEnrollWithPreApproval,
                onReset = onReset
            )
        },
        confirmButton = {
            if (state is InviteRedemptionState.Success) {
                TextButton(
                    onClick = {
                        onReset()
                        onDismiss()
                    }
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onReset()
                    onDismiss()
                }
            ) {
                Text("Close")
            }
        }
    )
}
