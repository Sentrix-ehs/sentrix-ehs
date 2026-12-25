package com.example.ui.screens.governance

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CorporateFare
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.security.CompanyAdminAssignment
import com.example.data.security.CompanyProfile
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.MultiCompanyGovernanceViewModel

/**
 * Platform Super Admin Console (Phase 4).
 *
 * Strictly scoped to global tenant provisioning (registering/suspending companies and assigning or
 * revoking Company Admins). Platform Super Admin has zero implicit access to tenant EHS records.
 */
@Composable
fun PlatformSuperAdminConsoleScreen(
    viewModel: MultiCompanyGovernanceViewModel,
    isPlatformSuperAdmin: Boolean,
    onRegisterKnownCompany: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val colors = SentinelColors.current
    val companies by viewModel.allCompanies.collectAsStateWithLifecycle()
    val selectedCompanyId by viewModel.selectedPlatformCompanyId.collectAsStateWithLifecycle()
    val companyAdmins by viewModel.selectedPlatformCompanyAdmins.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    var showCreateCompanyDialog by remember { mutableStateOf(false) }
    var showAssignAdminDialog by remember { mutableStateOf(false) }
    var pendingStatusToggle by remember { mutableStateOf<CompanyProfile?>(null) }
    var pendingAdminToggle by remember { mutableStateOf<CompanyAdminAssignment?>(null) }

    LaunchedEffect(isPlatformSuperAdmin) {
        if (isPlatformSuperAdmin) {
            viewModel.startObservingPlatformConsole()
        }
    }

    LaunchedEffect(companies) {
        companies.forEach { onRegisterKnownCompany(it.id) }
    }

    if (!isPlatformSuperAdmin) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.Center
        ) {
            EmptyModuleState(
                icon = Icons.Filled.Block,
                title = "Platform Super Admin Required",
                subtitle = "Global company registration and Company Admin governance are restricted to verified Platform Super Admins."
            )
        }
        return
    }

    val selectedCompany = companies.firstOrNull { it.id == selectedCompanyId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = colors.infoBlueSoft,
                border = BorderStroke(1.dp, colors.infoBlue.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.PrivacyTip,
                        contentDescription = "Tenant Privacy Boundary",
                        tint = colors.infoBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Strict Tenant Privacy Separation",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.infoBlue,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Platform Super Admin manages company registration and Company Admin delegation only. Tenant site EHS records remain isolated by Firestore Security Rules.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            item {
                FeedbackBanner(text = errorMessage!!, isError = true, onDismiss = viewModel::clearMessages)
            }
        }
        if (!statusMessage.isNullOrBlank()) {
            item {
                FeedbackBanner(text = statusMessage!!, isError = false, onDismiss = viewModel::clearMessages)
            }
        }

        item {
            SectionHeader(
                title = "Registered Companies (${companies.size})",
                subtitle = "Provision independent client tenants or suspend compromised accounts.",
                trailing = {
                    Button(
                        onClick = { showCreateCompanyDialog = true },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                        modifier = Modifier.testTag("platform_register_company_button")
                    ) {
                        Icon(Icons.Filled.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Register", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        if (companies.isEmpty()) {
            item {
                EmptyModuleState(
                    icon = Icons.Filled.CorporateFare,
                    title = "No Registered Companies Yet",
                    subtitle = "Tap Register to create a new multi-company tenant. Existing legacy workspaces remain untouched."
                )
            }
        } else {
            items(companies, key = { it.id }) { company ->
                val isSelected = company.id == selectedCompanyId
                val isActive = company.status == "ACTIVE"
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) colors.emeraldSoft else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) colors.emeraldHeader else colors.cardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.selectPlatformCompany(company.id) }
                        .testTag("platform_company_card_${company.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = company.displayName.ifBlank { company.companyName },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Company ID: ${company.id}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                label = company.status,
                                containerColor = if (isActive) colors.closedGreenSoft else colors.openRedSoft,
                                contentColor = if (isActive) colors.closedGreen else colors.openRed
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.selectPlatformCompany(company.id) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Manage Admins")
                            }
                            OutlinedButton(
                                onClick = { pendingStatusToggle = company },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("toggle_company_status_${company.id}")
                            ) {
                                Text(
                                    text = if (isActive) "Suspend" else "Activate",
                                    color = if (isActive) colors.openRed else colors.closedGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectedCompany != null) {
            item {
                Spacer(Modifier.height(6.dp))
                SectionHeader(
                    title = "Company Admins · ${selectedCompany.displayName.ifBlank { selectedCompany.companyName }}",
                    subtitle = "Assign or revoke COMPANY_ADMIN delegations (hard deletion is disabled).",
                    trailing = {
                        Button(
                            onClick = { showAssignAdminDialog = true },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.safetyOrange),
                            modifier = Modifier.testTag("platform_assign_company_admin_button")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Assign", fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }

            if (companyAdmins.isEmpty()) {
                item {
                    EmptyModuleState(
                        icon = Icons.Filled.AdminPanelSettings,
                        title = "No Company Admins Assigned",
                        subtitle = "Assign at least one Company Admin by their Firebase UID and verified Google email."
                    )
                }
            } else {
                items(companyAdmins, key = { "${it.companyId}_${it.uid}" }) { admin ->
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = admin.displayName.ifBlank { admin.email },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = admin.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(
                                        label = admin.roleEnum.displayLabel,
                                        containerColor = colors.emeraldSoft,
                                        contentColor = colors.emeraldHeader
                                    )
                                    StatusPill(
                                        label = admin.status,
                                        containerColor = if (admin.isApproved) colors.closedGreenSoft else colors.openRedSoft,
                                        contentColor = if (admin.isApproved) colors.closedGreen else colors.openRed
                                    )
                                }
                            }
                            TextButton(
                                onClick = { pendingAdminToggle = admin },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("toggle_admin_${admin.uid}")
                            ) {
                                Text(
                                    text = if (admin.isApproved) "Revoke" else "Reinstate",
                                    color = if (admin.isApproved) colors.openRed else colors.closedGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateCompanyDialog) {
        RegisterCompanyDialog(
            isBusy = isBusy,
            onDismiss = { showCreateCompanyDialog = false },
            onSubmit = { name, display, industry ->
                showCreateCompanyDialog = false
                viewModel.registerCompany(name, display, industry)
            }
        )
    }

    if (showAssignAdminDialog && selectedCompany != null) {
        AssignCompanyAdminDialog(
            companyName = selectedCompany.displayName.ifBlank { selectedCompany.companyName },
            onDismiss = { showAssignAdminDialog = false },
            onSubmit = { uid, email, displayName ->
                showAssignAdminDialog = false
                viewModel.assignCompanyAdmin(selectedCompany.id, uid, email, displayName)
            }
        )
    }

    pendingStatusToggle?.let { company ->
        val next = if (company.status == "ACTIVE") "SUSPENDED" else "ACTIVE"
        AlertDialog(
            onDismissRequest = { pendingStatusToggle = null },
            title = { Text("${if (next == "SUSPENDED") "Suspend" else "Activate"} Company?") },
            text = {
                Text(
                    "Change lifecycle status of ${company.displayName.ifBlank { company.companyName }} to $next? Existing data will be preserved."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.toggleCompanyStatus(company)
                        pendingStatusToggle = null
                    }
                ) {
                    Text("Confirm", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingStatusToggle = null }) { Text("Cancel") }
            }
        )
    }

    pendingAdminToggle?.let { admin ->
        val next = if (admin.isApproved) "REVOKED" else "APPROVED"
        AlertDialog(
            onDismissRequest = { pendingAdminToggle = null },
            title = { Text("${if (next == "REVOKED") "Revoke" else "Reinstate"} Admin Access?") },
            text = {
                Text(
                    "Update ${admin.email} (${admin.roleEnum.displayLabel}) status to $next? Record history is preserved for auditing."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateCompanyAdminStatus(admin.companyId, admin.uid, next)
                        pendingAdminToggle = null
                    }
                ) {
                    Text("Confirm", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingAdminToggle = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun RegisterCompanyDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (companyName: String, displayName: String, industry: String) -> Unit
) {
    var companyName by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var industry by remember { mutableStateOf("Construction & Infrastructure") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register New Company", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it },
                    label = { Text("Legal Company Name *") },
                    singleLine = true,
                    modifier = Modifier.testTag("register_company_name_input")
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name (Optional)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = industry,
                    onValueChange = { industry = it },
                    label = { Text("Industry Sector") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(companyName, displayName, industry) },
                enabled = !isBusy && companyName.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_register_company_button")
            ) {
                if (isBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Text("Create Tenant", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AssignCompanyAdminDialog(
    companyName: String,
    onDismiss: () -> Unit,
    onSubmit: (uid: String, email: String, displayName: String) -> Unit
) {
    var targetUid by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign Company Admin", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Delegate COMPANY_ADMIN access for $companyName. They will manage sites, invites, and site staff for this company only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = targetUid,
                    onValueChange = { targetUid = it },
                    label = { Text("User Firebase UID *") },
                    singleLine = true,
                    modifier = Modifier.testTag("assign_admin_uid_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Verified Google Email *") },
                    singleLine = true,
                    modifier = Modifier.testTag("assign_admin_email_input")
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Full Name") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(targetUid, email, displayName) },
                enabled = targetUid.trim().isNotEmpty() && email.contains("@"),
                modifier = Modifier.testTag("confirm_assign_admin_button")
            ) {
                Text("Assign Admin", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun FeedbackBanner(
    text: String,
    isError: Boolean,
    onDismiss: () -> Unit
) {
    val colors = SentinelColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isError) colors.openRedSoft else colors.closedGreenSoft,
        border = BorderStroke(
            1.dp,
            (if (isError) colors.openRed else colors.closedGreen).copy(alpha = 0.35f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isError) Icons.Filled.Block else Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = if (isError) colors.openRed else colors.closedGreen,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) colors.openRed else colors.closedGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }
            TextButton(onClick = onDismiss) {
                Text("Dismiss", color = if (isError) colors.openRed else colors.closedGreen)
            }
        }
    }
}
