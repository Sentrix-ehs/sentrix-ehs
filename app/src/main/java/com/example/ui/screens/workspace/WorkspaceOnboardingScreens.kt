package com.example.ui.screens.workspace

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.media.PhotoProcessor
import com.example.data.workspace.InviteCodeGenerator
import com.example.data.workspace.ManagerAccessRequest
import com.example.data.workspace.ManagerRequestStatus
import com.example.data.workspace.WorkspaceContext
import com.example.data.workspace.WorkspaceInfo
import com.example.ui.components.StatusPill
import com.example.ui.screens.governance.CompanyInviteRedemptionCard
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.TenantSwitcherViewModel
import com.example.ui.viewmodel.WorkspaceViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceOnboardingScreen(
    viewModel: WorkspaceViewModel,
    canCreateWorkspaceDirectly: Boolean,
    ownManagerRequest: ManagerAccessRequest?,
    onSignOut: () -> Unit,
    tenantSwitcherViewModel: TenantSwitcherViewModel? = null
) {
    val colors = SentinelColors.current
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val invitePreview by viewModel.invitePreview.collectAsStateWithLifecycle()

    var onboardingTabIndex by remember { mutableIntStateOf(0) }
    var inviteCodeInput by remember { mutableStateOf("") }
    var showCreateWorkspaceForm by remember { mutableStateOf(false) }
    var showManagerRequestDialog by remember { mutableStateOf(false) }

    var companyName by remember { mutableStateOf(ownManagerRequest?.companyName.orEmpty()) }
    var siteName by remember { mutableStateOf(ownManagerRequest?.siteName.orEmpty()) }
    var siteLocation by remember { mutableStateOf(ownManagerRequest?.siteLocation.orEmpty()) }
    var selectedLogoUri by remember { mutableStateOf<Uri?>(null) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) selectedLogoUri = uri
    }

    Scaffold(
        contentWindowInsets = WindowInsets.systemBars,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("SENTRIX", fontWeight = FontWeight.Bold)
                        Text(
                            text = viewModel.currentEmail.ifBlank { viewModel.currentPhoneNumber },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.emeraldHeader,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                actions = {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("onboarding_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (tenantSwitcherViewModel != null) {
                    PrimaryTabRow(
                        selectedTabIndex = onboardingTabIndex,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = colors.emeraldHeader
                    ) {
                        Tab(
                            selected = onboardingTabIndex == 0,
                            onClick = { onboardingTabIndex = 0 },
                            text = { Text("Legacy Site Code", fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("onboarding_tab_legacy")
                        )
                        Tab(
                            selected = onboardingTabIndex == 1,
                            onClick = { onboardingTabIndex = 1 },
                            text = { Text("Company Site Invite", fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("onboarding_tab_company")
                        )
                    }
                }

                if (tenantSwitcherViewModel != null && onboardingTabIndex == 1) {
                    val inviteState by tenantSwitcherViewModel.inviteRedemptionState.collectAsStateWithLifecycle()
                    CompanyInviteRedemptionCard(
                        state = inviteState,
                        onPreviewInvite = { first, second ->
                            tenantSwitcherViewModel.previewCompanyInvite(first, second)
                        },
                        onEnrollWithPreApproval = { cid, sid ->
                            tenantSwitcherViewModel.enrollWithPreApproval(cid, sid)
                        },
                        onReset = { tenantSwitcherViewModel.clearInviteState() }
                    )
                } else {
                    errorMessage?.takeIf { it.isNotBlank() }?.let { errText ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = colors.openRedSoft,
                            border = BorderStroke(1.dp, colors.openRed.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errText,
                                color = colors.openRed,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    statusMessage?.takeIf { it.isNotBlank() }?.let { statusText ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = colors.closedGreenSoft,
                            border = BorderStroke(1.dp, colors.closedGreen.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statusText,
                                color = colors.closedGreen,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    // Primary Card: Join a Site Team via Invite Code
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.GroupAdd,
                                contentDescription = "Join Site Team",
                                tint = colors.emeraldHeader
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Join a Site Team",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Enter the 6-character Site Invite Code shared by your EHS Manager.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = inviteCodeInput,
                            onValueChange = {
                                inviteCodeInput = InviteCodeGenerator.normalize(it).take(16)
                                if (invitePreview != null) viewModel.clearInvitePreview()
                            },
                            label = { Text("Site Invite Code (e.g. SAFE26)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invite_code_input")
                        )

                        Button(
                            onClick = { viewModel.lookupInvite(inviteCodeInput) },
                            enabled = !isBusy && inviteCodeInput.length >= 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("verify_invite_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
                        ) {
                            if (isBusy && invitePreview == null) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Text("Verify Site Invite Code", fontWeight = FontWeight.Bold)
                            }
                        }

                        invitePreview?.let { preview ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = colors.emeraldSoft,
                                border = BorderStroke(1.dp, colors.emeraldHeader.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Site Found",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.emeraldHeader,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = preview.companyName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Site: ${preview.siteName}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Button(
                                        onClick = { viewModel.confirmJoinWorkspace(preview) },
                                        enabled = !isBusy,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("confirm_join_workspace_button"),
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.safetyOrange)
                                    ) {
                                        Text("Request Access to This Site", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Super-Admin or Approved Manager: Create Manager Workspace
                if (canCreateWorkspaceDirectly) {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, colors.emeraldHeader.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.AdminPanelSettings,
                                        contentDescription = "Manager Workspace",
                                        tint = colors.emeraldHeader
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Create Manager Workspace",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                StatusPill(
                                    label = if (viewModel.isSuperAdmin) "Super-Admin" else "Approved",
                                    containerColor = colors.emeraldSoft,
                                    contentColor = colors.emeraldHeader
                                )
                            }

                            if (!showCreateWorkspaceForm) {
                                Text(
                                    text = "Launch a dedicated site EHS workspace with your company branding and a 6-character Site Invite Code.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = { showCreateWorkspaceForm = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("open_create_workspace_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
                                ) {
                                    Text("Set Up New Site Workspace", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                OutlinedTextField(
                                    value = companyName,
                                    onValueChange = { companyName = it },
                                    label = { Text("Company Name *") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("workspace_company_input")
                                )
                                OutlinedTextField(
                                    value = siteName,
                                    onValueChange = { siteName = it },
                                    label = { Text("Project / Site Name *") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("workspace_site_input")
                                )
                                OutlinedTextField(
                                    value = siteLocation,
                                    onValueChange = { siteLocation = it },
                                    label = { Text("Site Location *") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("workspace_location_input")
                                )
                                OutlinedButton(
                                    onClick = {
                                        logoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.PhotoLibrary, contentDescription = "Pick Company Logo")
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (selectedLogoUri != null) "Company Logo Selected ✓" else "Upload Company Logo (Optional)")
                                }
                                Button(
                                    onClick = {
                                        viewModel.createManagerWorkspace(
                                            companyName = companyName,
                                            siteName = siteName,
                                            siteLocation = siteLocation,
                                            logoUri = selectedLogoUri
                                        )
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("submit_create_workspace_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.safetyOrange)
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                    } else {
                                        Text("Create Site Workspace", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Discreet secondary Manager Access Request flow for non-super-admins (with 24h validity)
                    val isReqExpired = ownManagerRequest?.isExpiredAt() == true
                    val canSubmitOrResubmit = ownManagerRequest == null ||
                        ownManagerRequest.statusEnum == ManagerRequestStatus.DECLINED ||
                        isReqExpired

                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = colors.mutedSurface),
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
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
                                Text(
                                    text = "Setting up a new site as EHS Manager?",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                ownManagerRequest?.let { req ->
                                    StatusPill(
                                        label = if (isReqExpired) "Expired (24h)" else req.statusEnum.displayLabel,
                                        containerColor = when {
                                            isReqExpired -> colors.openRedSoft
                                            req.statusEnum == ManagerRequestStatus.PENDING -> colors.wipAmberSoft
                                            req.statusEnum == ManagerRequestStatus.APPROVED -> colors.closedGreenSoft
                                            else -> colors.openRedSoft
                                        },
                                        contentColor = when {
                                            isReqExpired -> colors.openRed
                                            req.statusEnum == ManagerRequestStatus.PENDING -> colors.wipAmber
                                            req.statusEnum == ManagerRequestStatus.APPROVED -> colors.closedGreen
                                            else -> colors.openRed
                                        }
                                    )
                                }
                            }
                            Text(
                                text = when {
                                    isReqExpired ->
                                        "Your manager workspace request expired after 24 hours. Please submit a fresh request."
                                    ownManagerRequest?.statusEnum == ManagerRequestStatus.PENDING ->
                                        "Your request for ${ownManagerRequest.companyName} (${ownManagerRequest.siteName}) is awaiting Super-Admin review (${ownManagerRequest.remainingValidityLabel()}). You will be notified immediately once approved."
                                    ownManagerRequest?.statusEnum == ManagerRequestStatus.DECLINED ->
                                        "Your previous request was declined. You may update your site details and resubmit."
                                    else ->
                                        "New site workspaces require Super-Admin approval (requests stay valid for 24 hours)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (canSubmitOrResubmit) {
                                TextButton(
                                    onClick = { showManagerRequestDialog = true },
                                    modifier = Modifier.testTag("request_manager_access_button")
                                ) {
                                    Icon(Icons.Filled.Business, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (ownManagerRequest != null) {
                                            "Resubmit Manager Access Request"
                                        } else {
                                            "Request Manager Access"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    if (showManagerRequestDialog) {
        ManagerAccessRequestDialog(
            initialCompany = ownManagerRequest?.companyName.orEmpty(),
            initialSite = ownManagerRequest?.siteName.orEmpty(),
            initialLocation = ownManagerRequest?.siteLocation.orEmpty(),
            initialReason = ownManagerRequest?.reason.orEmpty(),
            onDismiss = { showManagerRequestDialog = false },
            onSubmit = { comp, site, loc, reason ->
                showManagerRequestDialog = false
                viewModel.submitManagerAccessRequest(comp, site, loc, reason)
            }
        )
    }
}

@Composable
private fun ManagerAccessRequestDialog(
    initialCompany: String,
    initialSite: String,
    initialLocation: String,
    initialReason: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String) -> Unit
) {
    var comp by remember { mutableStateOf(initialCompany) }
    var site by remember { mutableStateOf(initialSite) }
    var loc by remember { mutableStateOf(initialLocation) }
    var reason by remember { mutableStateOf(initialReason) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Request Manager Access") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = comp, onValueChange = { comp = it }, label = { Text("Company Name *") }, singleLine = true)
                OutlinedTextField(value = site, onValueChange = { site = it }, label = { Text("Site / Project Name *") }, singleLine = true)
                OutlinedTextField(value = loc, onValueChange = { loc = it }, label = { Text("Site Location *") }, singleLine = true)
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Role / Reason") },
                    minLines = 2
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(comp, site, loc, reason) },
                enabled = comp.isNotBlank() && site.isNotBlank() && loc.isNotBlank()
            ) {
                Text("Submit Request")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingApprovalScreen(
    workspace: WorkspaceInfo?,
    workspaceId: String,
    isBusy: Boolean,
    onWithdraw: () -> Unit,
    onSignOut: () -> Unit
) {
    val colors = SentinelColors.current
    Scaffold(
        contentWindowInsets = WindowInsets.systemBars,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("SENTRIX", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.emeraldHeader,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                actions = {
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.wipAmberSoft,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.HourglassTop,
                                contentDescription = "Pending Approval",
                                tint = colors.wipAmber,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Text(
                        text = "Awaiting Manager Approval",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (workspace != null) {
                            "Your request to join ${workspace.companyName} (${workspace.siteName}) has been sent. Once approved by your Site Manager, this screen will unlock automatically."
                        } else {
                            "Your join request ($workspaceId) is pending Site Manager review. This screen will unlock automatically once approved."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onWithdraw,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Withdraw Request & Enter Different Code")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccessRevokedScreen(
    workspaceName: String,
    isBusy: Boolean,
    onContinueToOnboarding: () -> Unit,
    onSignOut: () -> Unit
) {
    val colors = SentinelColors.current
    Scaffold(
        contentWindowInsets = WindowInsets.systemBars,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("SENTRIX", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.emeraldHeader,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                actions = {
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Filled.ReportProblem,
                        contentDescription = "Access Revoked",
                        tint = colors.openRed,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "Workspace Access Revoked",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Your access to $workspaceName has been revoked by a Site Manager. Contact your EHS Manager or join another site workspace.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onContinueToOnboarding,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
                    ) {
                        Text("Join Another Site")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MandatoryProfilePhotoGateScreen(
    context: WorkspaceContext,
    viewModel: WorkspaceViewModel,
    onSignOut: () -> Unit
) {
    val androidContext = LocalContext.current
    val colors = SentinelColors.current
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var displayNameInput by remember(context.currentMember.displayName) {
        mutableStateOf(context.currentMember.displayName)
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) {
            viewModel.uploadOwnProfilePhoto(context.workspaceId, uri, displayNameInput)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.uploadOwnProfilePhoto(context.workspaceId, uri, displayNameInput)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.systemBars,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(context.workspace.companyName, fontWeight = FontWeight.Bold)
                        Text(
                            text = context.workspace.siteName,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.emeraldHeader,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                actions = {
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_safety_officer_mascot_1796744133199),
                        contentDescription = "Profile photo prompt",
                        modifier = Modifier
                            .size(110.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    StatusPill(
                        label = "SITE ACCESS APPROVED · ${context.currentRole.displayLabel.uppercase()}",
                        containerColor = colors.closedGreenSoft,
                        contentColor = colors.closedGreen
                    )
                    Text(
                        text = "Add Your Site Profile Photo",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "A clear profile photo is required so your teammates can recognize you in live activity updates, inspections, and K.Y. sheets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    OutlinedTextField(
                        value = displayNameInput,
                        onValueChange = { displayNameInput = it },
                        label = { Text("Your Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    errorMessage?.takeIf { it.isNotBlank() }?.let { errText ->
                        Text(
                            text = errText,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.openRed
                        )
                    }

                    Button(
                        onClick = {
                            val uri = PhotoProcessor.createTempCameraUri(androidContext, "profile_selfie")
                            pendingCameraUri = uri
                            cameraLauncher.launch(uri)
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("profile_gate_camera_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.AddAPhoto, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Take Profile Photo", fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_gate_gallery_button")
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Choose Photo from Gallery")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeammateProfileSetupScreen(
    viewModel: WorkspaceViewModel,
    defaultName: String,
    defaultEmail: String,
    defaultPhone: String,
    onSignOut: () -> Unit
) {
    val colors = SentinelColors.current
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    var fullName by remember(defaultName) { mutableStateOf(defaultName) }
    var designation by remember { mutableStateOf("") }
    var phoneNumber by remember(defaultPhone) { mutableStateOf(defaultPhone) }
    var department by remember { mutableStateOf("") }
    var employeeId by remember { mutableStateOf("") }

    val canSubmit = fullName.trim().isNotBlank() &&
        designation.trim().isNotBlank() &&
        phoneNumber.trim().length >= 6 &&
        department.trim().isNotBlank() &&
        employeeId.trim().isNotBlank()

    Scaffold(
        contentWindowInsets = WindowInsets.systemBars,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Your Teammate Details", fontWeight = FontWeight.Bold)
                        Text(
                            text = defaultEmail.ifBlank { defaultPhone },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.emeraldHeader,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                actions = {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("profile_setup_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, colors.cardBorder)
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
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = "Teammate profile details",
                            tint = colors.emeraldHeader,
                            modifier = Modifier.size(26.dp)
                        )
                        Column {
                            Text(
                                text = "Complete Your Profile",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Enter your details once so your team and safety reports display your identity accurately.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    errorMessage?.takeIf { it.isNotBlank() }?.let { errText ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = colors.openRedSoft,
                            border = BorderStroke(1.dp, colors.openRed.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errText,
                                color = colors.openRed,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name *") },
                        placeholder = { Text("e.g., Ramesh Kumar") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_full_name_input")
                    )

                    OutlinedTextField(
                        value = designation,
                        onValueChange = { designation = it },
                        label = { Text("Designation / Role Title *") },
                        placeholder = { Text("e.g., EHS Engineer, Site Supervisor, Technician") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_designation_input")
                    )

                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it },
                        label = { Text("Mobile Number *") },
                        placeholder = { Text("+91 9876543210") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_phone_input")
                    )

                    OutlinedTextField(
                        value = department,
                        onValueChange = { department = it },
                        label = { Text("Department / Company *") },
                        placeholder = { Text("e.g., Cleanroom EHS / iCLEAN") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_department_input")
                    )

                    OutlinedTextField(
                        value = employeeId,
                        onValueChange = { employeeId = it },
                        label = { Text("Employee ID *") },
                        placeholder = { Text("e.g., EMP-1042") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_employee_id_input")
                    )

                    Spacer(Modifier.height(4.dp))

                    Button(
                        onClick = {
                            viewModel.saveOwnProfileDetails(
                                fullName = fullName,
                                designation = designation,
                                phoneNumber = phoneNumber,
                                department = department,
                                employeeId = employeeId
                            )
                        },
                        enabled = !isBusy && canSubmit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_teammate_profile_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Save Details & Continue", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
