package com.example.ui.screens.workspace

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.BuildConfig
import com.example.data.export.ApkShareHelper
import com.example.data.workspace.ManagerAccessRequest
import com.example.data.workspace.ManagerRequestStatus
import com.example.data.workspace.MemberStatus
import com.example.data.workspace.WorkspaceContext
import com.example.data.workspace.WorkspaceMember
import com.example.data.workspace.WorkspaceRole
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UserAvatar
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.WorkspaceViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ManagerTeamConsoleScreen(
    workspaceContext: WorkspaceContext,
    viewModel: WorkspaceViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val colors = SentinelColors.current
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMsg by viewModel.errorMessage.collectAsStateWithLifecycle()
    val managerRequests by viewModel.allManagerRequests.collectAsStateWithLifecycle()
    val preApprovals by viewModel.preApprovals.collectAsStateWithLifecycle()

    var preApproveEmail by remember { mutableStateOf("") }
    var preApproveName by remember { mutableStateOf("") }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pendingRemoveRequest by remember { mutableStateOf<ManagerAccessRequest?>(null) }
    var isSharingApk by remember { mutableStateOf(false) }
    var apkShareMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val workspace = workspaceContext.workspace

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        statusMsg?.takeIf { it.isNotBlank() }?.let { msg ->
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = colors.closedGreenSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(msg, color = colors.closedGreen, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        errorMsg?.takeIf { it.isNotBlank() }?.let { msg ->
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = colors.openRedSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(msg, color = colors.openRed, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Site Invite Code Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = colors.emeraldHeader),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "SITE INVITE CODE",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = workspace.inviteCode,
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Share this code with your team for ${workspace.companyName} — ${workspace.siteName}. Teammates enter their own name, designation, mobile, department, and Employee ID on sign-in.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Site Invite Code", workspace.inviteCode))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = colors.emeraldHeader),
                            modifier = Modifier.testTag("copy_invite_code_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Code", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                        Button(
                            onClick = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join ${workspace.companyName} (${workspace.siteName}) on SENTRIX using Site Invite Code: ${workspace.inviteCode}"
                                    )
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(share, "Share Site Invite Code"))
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.safetyOrange, contentColor = Color.White)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share Code", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                        if (workspaceContext.isManager) {
                            IconButton(
                                onClick = { viewModel.rotateSiteInviteCode(workspace) },
                                enabled = !isBusy
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Rotate Invite Code", tint = Color.White)
                            }
                        }
                    }

                    if (workspaceContext.isManager) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = Color(0xFFFFD166),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Auto-Approve Invite Code Joins",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = if (workspace.autoApproveInviteJoins) {
                                        "ON · Anyone entering code ${workspace.inviteCode} gets instant team access."
                                    } else {
                                        "OFF · New joiners wait in Pending Requests for your approval."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                            Switch(
                                checked = workspace.autoApproveInviteJoins,
                                onCheckedChange = { checked ->
                                    viewModel.toggleAutoApproveInvites(workspace, checked)
                                },
                                enabled = !isBusy,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.emeraldHeader,
                                    checkedTrackColor = Color(0xFFA7F3D0),
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = Color.White.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier.testTag("auto_approve_invite_switch")
                            )
                        }
                    }
                }
            }
        }

        // Pre-Approved Email Roster (No fixed Safety Officer / First Aider / Manager role chips)
        if (workspaceContext.isManager) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.PersonAdd,
                                contentDescription = null,
                                tint = colors.emeraldHeader,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Pre-Approved Email Roster (${preApprovals.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Add a teammate's Google email for instant auto-entry. They will enter their own profile details upon sign-in.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = preApproveEmail,
                            onValueChange = { preApproveEmail = it },
                            label = { Text("Google Email Address") },
                            placeholder = { Text("teammate@gmail.com") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preapprove_email_input")
                        )

                        OutlinedTextField(
                            value = preApproveName,
                            onValueChange = { preApproveName = it },
                            label = { Text("Full Name (Optional)") },
                            placeholder = { Text("e.g., Gopi Kumar") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                val cleanEmail = preApproveEmail.trim()
                                if (cleanEmail.isNotBlank()) {
                                    viewModel.addPreApprovedEmail(
                                        workspaceId = workspace.id,
                                        email = cleanEmail,
                                        displayName = preApproveName.trim(),
                                        assignedRole = WorkspaceRole.OFFICER
                                    )
                                    preApproveEmail = ""
                                    preApproveName = ""
                                }
                            },
                            enabled = !isBusy && preApproveEmail.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_preapprove_email_button")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pre-Approve Email for Auto Entry")
                        }

                        if (preApprovals.isNotEmpty()) {
                            HorizontalDivider(color = colors.cardBorder)
                            preApprovals.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.displayName.ifBlank { item.emailKey },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = item.emailKey,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.removePreApprovedEmail(item.emailKey) },
                                        enabled = !isBusy
                                    ) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = "Remove pre-approval",
                                            tint = colors.openRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pending Join Requests (with self-entered teammate details & instant approval notification)
        if (workspaceContext.pendingMembers.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Pending Join Requests (${workspaceContext.pendingMembers.size})",
                    subtitle = "Approve teammates to grant instant access and notify them immediately."
                )
            }
            items(workspaceContext.pendingMembers, key = { it.effectiveUid }) { member ->
                PendingMemberCard(
                    member = member,
                    isBusy = isBusy,
                    onApprove = {
                        viewModel.updateMemberRoleOrStatus(
                            workspaceId = workspace.id,
                            targetMember = member,
                            newRole = WorkspaceRole.OFFICER,
                            newStatus = MemberStatus.APPROVED
                        )
                    },
                    onDecline = {
                        viewModel.updateMemberRoleOrStatus(
                            workspaceId = workspace.id,
                            targetMember = member,
                            newRole = member.roleEnum,
                            newStatus = MemberStatus.REVOKED
                        )
                    }
                )
            }
        }

        // Approved Team Roster (displays self-entered Designation, Department, Phone, Employee ID)
        item {
            SectionHeader(
                title = "Active Site Team (${workspaceContext.approvedMembers.size})",
                subtitle = "All approved teammates share live site records, progress, and documents."
            )
        }
        items(workspaceContext.approvedMembers, key = { it.effectiveUid }) { member ->
            ApprovedMemberCard(
                member = member,
                canManage = workspaceContext.isManager && member.roleEnum != WorkspaceRole.SUPERUSER,
                isBusy = isBusy,
                onRevoke = {
                    viewModel.updateMemberRoleOrStatus(
                        workspaceId = workspace.id,
                        targetMember = member,
                        newRole = member.roleEnum,
                        newStatus = MemberStatus.REVOKED
                    )
                }
            )
        }

        // Super-Admin Governance: Whole APK Share (As On Date) + Manager Workspace Requests
        if (viewModel.isSuperAdmin) {
            item {
                val todayHuman = remember { ApkShareHelper.todayHumanLabel() }
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, colors.emeraldHeader.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("super_admin_apk_share_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = colors.emeraldSoft,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Android,
                                    contentDescription = "Share SENTRIX APK",
                                    tint = colors.emeraldHeader,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Super-Admin · Share Whole App APK",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.emeraldHeader
                                )
                                Text(
                                    text = "SENTRIX v${BuildConfig.VERSION_NAME} · As on $todayHuman",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "Share the installed SENTRIX APK file directly via WhatsApp, email, or Bluetooth. Visible only to the Super Admin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        apkShareMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.emeraldHeader,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    isSharingApk = true
                                    apkShareMessage = null
                                    val result = ApkShareHelper.prepareAndShareApk(context)
                                    isSharingApk = false
                                    apkShareMessage = result.fold(
                                        onSuccess = { name -> "Ready to share $name" },
                                        onFailure = { err -> err.message ?: "Unable to share APK right now." }
                                    )
                                }
                            },
                            enabled = !isSharingApk,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("share_whole_apk_button")
                        ) {
                            if (isSharingApk) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Preparing APK...")
                            } else {
                                Icon(Icons.Filled.Share, contentDescription = "Share Full APK", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Share Full APK (As on $todayHuman)")
                            }
                        }
                    }
                }
            }

            item {
                HorizontalDivider(color = colors.cardBorder)
                Spacer(Modifier.height(6.dp))
                SectionHeader(
                    title = "Super-Admin · Manager Workspace Requests (${managerRequests.size})",
                    subtitle = "Pending requests are valid for 24 hours. Approving notifies the requester immediately."
                )
            }
            if (managerRequests.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = colors.emeraldHeader)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "No external Manager Workspace requests right now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(managerRequests, key = { it.effectiveUid }) { req ->
                    val isExpired = req.isExpiredAt(nowMillis)
                    val validityLabel = req.remainingValidityLabel(nowMillis)

                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (isExpired) colors.openRed.copy(alpha = 0.45f) else colors.cardBorder
                        ),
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
                                Text(req.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusPill(
                                    label = if (isExpired) "Expired (24h)" else req.statusEnum.displayLabel,
                                    containerColor = when {
                                        isExpired -> colors.openRedSoft
                                        req.statusEnum == ManagerRequestStatus.PENDING -> colors.wipAmberSoft
                                        req.statusEnum == ManagerRequestStatus.APPROVED -> colors.closedGreenSoft
                                        else -> colors.openRedSoft
                                    },
                                    contentColor = when {
                                        isExpired -> colors.openRed
                                        req.statusEnum == ManagerRequestStatus.PENDING -> colors.wipAmber
                                        req.statusEnum == ManagerRequestStatus.APPROVED -> colors.closedGreen
                                        else -> colors.openRed
                                    }
                                )
                            }
                            val contactLine = listOf(req.email, req.phoneNumber)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            if (contactLine.isNotBlank()) {
                                Text(contactLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                "${req.companyName} · ${req.siteName} (${req.siteLocation})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            if (req.reason.isNotBlank()) {
                                Text("Reason: ${req.reason}", style = MaterialTheme.typography.bodySmall)
                            }
                            if (req.statusEnum == ManagerRequestStatus.PENDING) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = if (isExpired) colors.openRedSoft else colors.emeraldSoft,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isExpired) colors.openRed.copy(alpha = 0.35f) else colors.emeraldHeader.copy(alpha = 0.25f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Schedule,
                                            contentDescription = "24-hour validity",
                                            tint = if (isExpired) colors.openRed else colors.emeraldHeader,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "24h Validity: $validityLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isExpired) colors.openRed else colors.emeraldHeader
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Button(
                                        onClick = { viewModel.reviewManagerAccessRequest(req, true) },
                                        enabled = !isBusy && !isExpired,
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                                        modifier = Modifier.testTag("approve_manager_req_${req.effectiveUid}")
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = "Approve", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isExpired) "Expired" else "Approve & Notify")
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.reviewManagerAccessRequest(req, false) },
                                        enabled = !isBusy
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Decline", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Decline")
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                OutlinedButton(
                                    onClick = { pendingRemoveRequest = req },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.openRed),
                                    border = BorderStroke(1.dp, colors.openRed.copy(alpha = 0.45f)),
                                    modifier = Modifier.testTag("remove_manager_request_${req.effectiveUid}")
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remove request", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    pendingRemoveRequest?.let { req ->
        AlertDialog(
            onDismissRequest = { pendingRemoveRequest = null },
            title = { Text("Remove Manager Request?") },
            text = {
                Text("Permanently remove the Manager Workspace request from ${req.displayName} (${req.companyName})?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteManagerAccessRequest(req)
                        pendingRemoveRequest = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.openRed),
                    modifier = Modifier.testTag("confirm_remove_manager_request_button")
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveRequest = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun PendingMemberCard(
    member: WorkspaceMember,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onDecline: () -> Unit
) {
    val colors = SentinelColors.current

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.wipAmber.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(member.displayName, member.profilePhotoBase64, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(member.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    val contact = listOf(member.email, member.phoneNumber).filter { it.isNotBlank() }.joinToString(" · ")
                    if (contact.isNotBlank()) {
                        Text(contact, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                StatusPill("Pending", colors.wipAmberSoft, colors.wipAmber)
            }
            MemberProfileDetailsStrip(member)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onApprove,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("approve_pending_member_${member.effectiveUid}")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Approve & Notify")
                }
                OutlinedButton(onClick = onDecline, enabled = !isBusy) {
                    Text("Decline")
                }
            }
        }
    }
}

@Composable
private fun ApprovedMemberCard(
    member: WorkspaceMember,
    canManage: Boolean,
    isBusy: Boolean,
    onRevoke: () -> Unit
) {
    val colors = SentinelColors.current
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(member.displayName, member.profilePhotoBase64, size = 42.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(member.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    val contact = listOf(member.email, member.phoneNumber).filter { it.isNotBlank() }.joinToString(" · ")
                    if (contact.isNotBlank()) {
                        Text(contact, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                StatusPill(
                    label = member.displayTitle,
                    containerColor = if (member.roleEnum.isManager) colors.emeraldSoft else colors.infoBlueSoft,
                    contentColor = if (member.roleEnum.isManager) colors.emeraldHeader else colors.infoBlue
                )
                if (canManage) {
                    IconButton(onClick = onRevoke, enabled = !isBusy) {
                        Icon(Icons.Filled.Close, contentDescription = "Revoke access", tint = colors.openRed)
                    }
                }
            }
            MemberProfileDetailsStrip(member)
        }
    }
}

@Composable
private fun MemberProfileDetailsStrip(member: WorkspaceMember) {
    val details = buildList {
        if (member.designation.isNotBlank()) add(member.designation)
        if (member.department.isNotBlank()) add(member.department)
        if (member.employeeId.isNotBlank()) add("ID: ${member.employeeId}")
    }
    if (details.isEmpty() && member.phoneNumber.isBlank()) return
    val colors = SentinelColors.current
    Surface(
        shape = MaterialTheme.shapes.small,
        color = colors.mutedSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (details.isNotEmpty()) Icons.Filled.Badge else Icons.Filled.Phone,
                contentDescription = null,
                tint = colors.emeraldHeader,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (details.isNotEmpty()) details.joinToString(" · ") else member.phoneNumber,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
