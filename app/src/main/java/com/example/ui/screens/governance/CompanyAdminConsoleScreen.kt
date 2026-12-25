package com.example.ui.screens.governance

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.security.ActiveTenantContext
import com.example.data.security.CompanyInviteParser
import com.example.data.security.PlatformRole
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.MultiCompanyGovernanceViewModel
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Company Admin Console (Phase 4).
 *
 * Scoped strictly to the authenticated Company Admin's own company:
 * - Tab 0: Profile & Sites (read-only lifecycle status; create/view company sites)
 * - Tab 1: Invites & Pre-Approval (high-entropy expiring non-admin tokens + verified-email roster)
 * - Tab 2: Team & Viewers (site member roles + First-Aider capability toggle + company-level Viewers)
 *
 * Structurally prevents assigning `COMPANY_ADMIN` or `PLATFORM_SUPER_ADMIN`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanyAdminConsoleScreen(
    activeContext: ActiveTenantContext?,
    viewModel: MultiCompanyGovernanceViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val colors = SentinelColors.current
    val context = LocalContext.current
    val multiContext = activeContext as? ActiveTenantContext.MultiCompanySiteMode
    val isAuthorizedCompanyAdmin = multiContext?.role == PlatformRole.COMPANY_ADMIN

    if (!isAuthorizedCompanyAdmin || multiContext == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.Center
        ) {
            EmptyModuleState(
                icon = Icons.Filled.Block,
                title = "Company Admin Access Required",
                subtitle = "Switch into a registered multi-company site where you hold the Company Admin role to manage sites, invites, and site staff."
            )
        }
        return
    }

    val company = multiContext.company
    val sites by viewModel.companySites.collectAsStateWithLifecycle()
    val invites by viewModel.companyInvites.collectAsStateWithLifecycle()
    val preApprovals by viewModel.companyPreApprovals.collectAsStateWithLifecycle()
    val roster by viewModel.companyAdminAndViewerRoster.collectAsStateWithLifecycle()
    val selectedSiteId by viewModel.selectedSiteIdForMembers.collectAsStateWithLifecycle()
    val siteMembers by viewModel.siteMembers.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateSiteDialog by remember { mutableStateOf(false) }
    var showCreateInviteDialog by remember { mutableStateOf(false) }
    var showPreApprovalDialog by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var showAddViewerDialog by remember { mutableStateOf(false) }

    var companyNameEdit by remember(company.id, company.companyName) { mutableStateOf(company.companyName) }
    var displayNameEdit by remember(company.id, company.displayName) { mutableStateOf(company.displayName) }
    var industryEdit by remember(company.id) { mutableStateOf("Construction & EHS") }

    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    LaunchedEffect(company.id, multiContext.site.id) {
        viewModel.bindCompanyAdminConsole(company.id, multiContext.site.id)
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
                text = { Text("Profile & Sites", fontWeight = FontWeight.SemiBold) },
                modifier = Modifier.testTag("company_admin_tab_sites")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Invites", fontWeight = FontWeight.SemiBold) },
                modifier = Modifier.testTag("company_admin_tab_invites")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Team & Viewers", fontWeight = FontWeight.SemiBold) },
                modifier = Modifier.testTag("company_admin_tab_team")
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            if (!errorMessage.isNullOrBlank()) {
                item { FeedbackBanner(text = errorMessage!!, isError = true, onDismiss = viewModel::clearMessages) }
            }
            if (!statusMessage.isNullOrBlank()) {
                item { FeedbackBanner(text = statusMessage!!, isError = false, onDismiss = viewModel::clearMessages) }
            }

            when (selectedTab) {
                // ===== TAB 0: COMPANY PROFILE & SITES =====
                0 -> {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Company Profile",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusPill(
                                        label = "STATUS: ${company.status}",
                                        containerColor = if (company.status == "ACTIVE") colors.closedGreenSoft else colors.openRedSoft,
                                        contentColor = if (company.status == "ACTIVE") colors.closedGreen else colors.openRed
                                    )
                                }
                                Text(
                                    text = "Company ID: ${company.id} (Lifecycle status is managed by Platform Super Admin)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = companyNameEdit,
                                    onValueChange = { companyNameEdit = it },
                                    label = { Text("Company Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = displayNameEdit,
                                    onValueChange = { displayNameEdit = it },
                                    label = { Text("Display Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = industryEdit,
                                    onValueChange = { industryEdit = it },
                                    label = { Text("Industry") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        viewModel.updateCompanyProfile(
                                            companyId = company.id,
                                            previousName = company.companyName,
                                            companyName = companyNameEdit,
                                            displayName = displayNameEdit,
                                            industry = industryEdit
                                        )
                                    },
                                    enabled = !isBusy && companyNameEdit.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("save_company_profile_button")
                                ) {
                                    Text("Save Company Profile", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Company Sites (${sites.size})",
                            subtitle = "Create isolated project sites under ${company.displayName.ifBlank { company.companyName }}.",
                            trailing = {
                                Button(
                                    onClick = { showCreateSiteDialog = true },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.safetyOrange),
                                    modifier = Modifier.testTag("company_create_site_button")
                                ) {
                                    Icon(Icons.Filled.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Site", fontWeight = FontWeight.Bold)
                                }
                            }
                        )
                    }

                    items(sites, key = { it.id }) { site ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(site.siteName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${site.siteLocation} · ID: ${site.id}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    label = site.status,
                                    containerColor = colors.closedGreenSoft,
                                    contentColor = colors.closedGreen
                                )
                            }
                        }
                    }
                }

                // ===== TAB 1: HIGH-ENTROPY INVITES & VERIFIED PRE-APPROVALS =====
                1 -> {
                    item {
                        SectionHeader(
                            title = "Expiring Site Invites (${invites.size})",
                            subtitle = "24-character tokens restricted strictly to non-admin roles.",
                            trailing = {
                                Button(
                                    onClick = { showCreateInviteDialog = true },
                                    enabled = !isBusy && sites.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                                    modifier = Modifier.testTag("generate_site_invite_button")
                                ) {
                                    Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Generate", fontWeight = FontWeight.Bold)
                                }
                            }
                        )
                    }

                    if (invites.isEmpty()) {
                        item {
                            EmptyModuleState(
                                icon = Icons.Filled.Key,
                                title = "No Site Invites Generated",
                                subtitle = "Generate a high-entropy expiring token for EHS Managers, Safety Officers, or Viewers."
                            )
                        }
                    } else {
                        items(invites, key = { it.token }) { invite ->
                            val shareCode = CompanyInviteParser.formatShareableCode(invite.companyId, invite.token)
                            val expText = invite.expiresAt?.toDate()?.let { dateFmt.format(it) } ?: "N/A"
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, colors.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(11.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusPill(
                                            label = PlatformRole.fromStorage(invite.assignedRole).displayLabel,
                                            containerColor = colors.emeraldSoft,
                                            contentColor = colors.emeraldHeader
                                        )
                                        StatusPill(
                                            label = if (invite.active) "ACTIVE" else "REVOKED",
                                            containerColor = if (invite.active) colors.closedGreenSoft else colors.openRedSoft,
                                            contentColor = if (invite.active) colors.closedGreen else colors.openRed
                                        )
                                    }
                                    Text(
                                        text = "Site: ${invite.siteId} · Uses: ${invite.usedCount}/${invite.maxUses} · Expires $expText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = shareCode,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        IconButton(
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("SentrixEHS Invite", shareCode))
                                                Toast.makeText(context, "Copied companyId:token", Toast.LENGTH_SHORT).show()
                                            }
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy invite code")
                                        }
                                        IconButton(
                                            onClick = {
                                                val intent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(
                                                        Intent.EXTRA_TEXT,
                                                        "Join ${company.displayName} on SENTRIX using Company Invite:\n$shareCode"
                                                    )
                                                }
                                                context.startActivity(Intent.createChooser(intent, "Share Site Invite"))
                                            }
                                        ) {
                                            Icon(Icons.Filled.Share, contentDescription = "Share invite code")
                                        }
                                        Spacer(Modifier.weight(1f))
                                        if (invite.active) {
                                            TextButton(
                                                onClick = { viewModel.revokeSiteInvite(company.id, invite.token) },
                                                enabled = !isBusy
                                            ) {
                                                Text("Revoke", color = colors.openRed, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Verified-Email Pre-Approvals (${preApprovals.size})",
                            subtitle = "Pre-authorize Google emails to self-enroll with their assigned non-admin role.",
                            trailing = {
                                OutlinedButton(
                                    onClick = { showPreApprovalDialog = true },
                                    enabled = !isBusy && sites.isNotEmpty(),
                                    modifier = Modifier.testTag("add_pre_approval_button")
                                ) {
                                    Icon(Icons.Filled.MarkEmailRead, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pre-Approve")
                                }
                            }
                        )
                    }

                    items(preApprovals, key = { it.id.ifBlank { it.email } }) { pre ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pre.email, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Site: ${pre.siteId}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    label = pre.roleEnum.displayLabel,
                                    containerColor = colors.emeraldSoft,
                                    contentColor = colors.emeraldHeader
                                )
                            }
                        }
                    }
                }

                // ===== TAB 2: SITE MEMBERS (WITH FIRST-AID CAPABILITY) & COMPANY VIEWERS =====
                2 -> {
                    item {
                        SectionHeader(
                            title = "Site Members (${siteMembers.size})",
                            subtitle = "Assign EHS Manager, Safety Officer, or Viewer with optional First-Aider capability.",
                            trailing = {
                                Button(
                                    onClick = { showAddMemberDialog = true },
                                    enabled = !isBusy && selectedSiteId.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                                    modifier = Modifier.testTag("add_site_member_button")
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Assign", fontWeight = FontWeight.Bold)
                                }
                            }
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            sites.forEach { site ->
                                FilterChip(
                                    selected = site.id == selectedSiteId,
                                    onClick = { viewModel.selectSiteForMembers(site.id) },
                                    label = { Text(site.siteName) }
                                )
                            }
                        }
                    }

                    items(siteMembers, key = { it.uid.ifBlank { it.id } }) { member ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = member.displayName.ifBlank { member.email },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = member.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(
                                            label = member.roleEnum.displayLabel,
                                            containerColor = colors.emeraldSoft,
                                            contentColor = colors.emeraldHeader
                                        )
                                        if (member.hasFirstAidCapability) {
                                            StatusPill(
                                                label = "First Aider",
                                                containerColor = colors.safetyOrangeSoft,
                                                contentColor = colors.safetyOrange
                                            )
                                        }
                                    }
                                }
                                if (member.roleEnum != PlatformRole.VIEWER) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "First-Aid Logging Capability (FIRST_AIDER)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Switch(
                                            checked = member.hasFirstAidCapability,
                                            onCheckedChange = { enabled ->
                                                viewModel.saveSiteMember(
                                                    companyId = company.id,
                                                    siteId = selectedSiteId,
                                                    targetUid = member.uid.ifBlank { member.id },
                                                    email = member.email,
                                                    displayName = member.displayName,
                                                    role = member.roleEnum,
                                                    canLogFirstAid = enabled,
                                                    status = member.status
                                                )
                                            },
                                            enabled = !isBusy
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        val viewers = roster.filter { it.roleEnum == PlatformRole.VIEWER }
                        SectionHeader(
                            title = "Company-Level Read-Only Viewers (${viewers.size})",
                            subtitle = "Company Admins can grant read-only VIEWER access across sites. Admin promotion is blocked.",
                            trailing = {
                                OutlinedButton(
                                    onClick = { showAddViewerDialog = true },
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("add_company_viewer_button")
                                ) {
                                    Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Viewer")
                                }
                            }
                        )
                    }

                    items(roster.filter { it.roleEnum == PlatformRole.VIEWER }, key = { "v_${it.uid}" }) { viewer ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(viewer.displayName.ifBlank { viewer.email }, fontWeight = FontWeight.Bold)
                                    Text(viewer.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(
                                    label = if (viewer.isApproved) "VIEWER" else "REVOKED",
                                    containerColor = if (viewer.isApproved) colors.infoBlueSoft else colors.openRedSoft,
                                    contentColor = if (viewer.isApproved) colors.infoBlue else colors.openRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSiteDialog) {
        CreateSiteDialog(
            onDismiss = { showCreateSiteDialog = false },
            onSubmit = { name, loc ->
                showCreateSiteDialog = false
                viewModel.createSite(company.id, name, loc)
            }
        )
    }

    if (showCreateInviteDialog && sites.isNotEmpty()) {
        GenerateInviteDialog(
            siteIds = sites.map { it.id to it.siteName },
            onDismiss = { showCreateInviteDialog = false },
            onSubmit = { siteId, role, hours, maxUses ->
                showCreateInviteDialog = false
                viewModel.generateSiteInvite(company.id, siteId, role, hours, maxUses)
            }
        )
    }

    if (showPreApprovalDialog && sites.isNotEmpty()) {
        PreApprovalDialog(
            siteIds = sites.map { it.id to it.siteName },
            onDismiss = { showPreApprovalDialog = false },
            onSubmit = { siteId, email, name, role ->
                showPreApprovalDialog = false
                viewModel.savePreApproval(company.id, siteId, email, name, role)
            }
        )
    }

    if (showAddMemberDialog && selectedSiteId.isNotBlank()) {
        AssignSiteMemberDialog(
            onDismiss = { showAddMemberDialog = false },
            onSubmit = { uid, email, name, role, firstAid ->
                showAddMemberDialog = false
                viewModel.saveSiteMember(company.id, selectedSiteId, uid, email, name, role, firstAid)
            }
        )
    }

    if (showAddViewerDialog) {
        AssignCompanyViewerDialog(
            onDismiss = { showAddViewerDialog = false },
            onSubmit = { uid, email, name ->
                showAddViewerDialog = false
                viewModel.assignCompanyViewer(company.id, uid, email, name)
            }
        )
    }
}

@Composable
private fun CreateSiteDialog(
    onDismiss: () -> Unit,
    onSubmit: (siteName: String, location: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var loc by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Company Site", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Site / Project Name *") }, singleLine = true)
                OutlinedTextField(value = loc, onValueChange = { loc = it }, label = { Text("Location *") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(name, loc) }, enabled = name.isNotBlank() && loc.isNotBlank()) {
                Text("Create Site", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun GenerateInviteDialog(
    siteIds: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSubmit: (siteId: String, role: PlatformRole, expiryHours: Int, maxUses: Int) -> Unit
) {
    var chosenSite by remember { mutableStateOf(siteIds.first().first) }
    var chosenRole by remember { mutableStateOf(PlatformRole.SAFETY_OFFICER) }
    var expiryHours by remember { mutableIntStateOf(168) }
    var maxUsesText by remember { mutableStateOf("5") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Generate Expiring Site Invite", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Select Site", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    siteIds.forEach { (id, label) ->
                        FilterChip(selected = chosenSite == id, onClick = { chosenSite = id }, label = { Text(label) })
                    }
                }
                Text("Non-Admin Role", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlatformRole.companyAdminAssignableSiteRoles.forEach { role ->
                        FilterChip(selected = chosenRole == role, onClick = { chosenRole = role }, label = { Text(role.displayLabel) })
                    }
                }
                Text("Expiry Window", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(24 to "24h", 168 to "7d", 720 to "30d").forEach { (hrs, lbl) ->
                        FilterChip(selected = expiryHours == hrs, onClick = { expiryHours = hrs }, label = { Text(lbl) })
                    }
                }
                OutlinedTextField(
                    value = maxUsesText,
                    onValueChange = { maxUsesText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Max Uses (1–100)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(chosenSite, chosenRole, expiryHours, maxUsesText.toIntOrNull() ?: 1) }) {
                Text("Generate Token", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PreApprovalDialog(
    siteIds: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSubmit: (siteId: String, email: String, displayName: String, role: PlatformRole) -> Unit
) {
    var chosenSite by remember { mutableStateOf(siteIds.first().first) }
    var chosenRole by remember { mutableStateOf(PlatformRole.SAFETY_OFFICER) }
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pre-Approve Google Email", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    siteIds.forEach { (id, label) ->
                        FilterChip(selected = chosenSite == id, onClick = { chosenSite = id }, label = { Text(label) })
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlatformRole.companyAdminAssignableSiteRoles.forEach { role ->
                        FilterChip(selected = chosenRole == role, onClick = { chosenRole = role }, label = { Text(role.displayLabel) })
                    }
                }
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Verified Google Email *") }, singleLine = true)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(chosenSite, email, name, chosenRole) }, enabled = email.contains("@")) {
                Text("Save Pre-Approval", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AssignSiteMemberDialog(
    onDismiss: () -> Unit,
    onSubmit: (uid: String, email: String, name: String, role: PlatformRole, canLogFirstAid: Boolean) -> Unit
) {
    var uid by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(PlatformRole.SAFETY_OFFICER) }
    var canLogFirstAid by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign Site Member", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = uid, onValueChange = { uid = it }, label = { Text("User Firebase UID *") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email *") }, singleLine = true)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlatformRole.companyAdminAssignableSiteRoles.forEach { candidate ->
                        FilterChip(selected = role == candidate, onClick = { role = candidate }, label = { Text(candidate.displayLabel) })
                    }
                }
                if (role != PlatformRole.VIEWER) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("First-Aider Capability", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Switch(checked = canLogFirstAid, onCheckedChange = { canLogFirstAid = it })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(uid, email, name, role, canLogFirstAid && role != PlatformRole.VIEWER) },
                enabled = uid.isNotBlank() && email.contains("@")
            ) {
                Text("Save Member", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AssignCompanyViewerDialog(
    onDismiss: () -> Unit,
    onSubmit: (uid: String, email: String, name: String) -> Unit
) {
    var uid by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Company-Level Viewer", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Read-only access across sites in this company. Cannot submit, edit, or approve records.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(value = uid, onValueChange = { uid = it }, label = { Text("User Firebase UID *") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email *") }, singleLine = true)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(uid, email, name) }, enabled = uid.isNotBlank() && email.contains("@")) {
                Text("Grant Viewer", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
