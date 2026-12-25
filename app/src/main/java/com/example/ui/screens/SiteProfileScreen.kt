package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Widgets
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.media.PhotoProcessor
import com.example.data.workspace.WorkspaceContext
import com.example.ui.components.CompanyLogoBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.UserAvatar
import com.example.ui.security.BiometricLockManager
import com.example.ui.shortcuts.LauncherShortcutManager
import com.example.ui.shortcuts.SentinelShortcutPreset
import com.example.ui.screens.notifications.EhsShiftAlarmsCard
import com.example.ui.theme.EhsThemeStudioCard
import com.example.ui.theme.SentinelColors
import com.example.ui.updates.AppUpdateViewModel
import com.example.ui.updates.SiteProfileAppUpdateCard
import com.example.ui.viewmodel.WorkspaceViewModel

@Composable
fun SiteProfileScreen(
    workspaceContext: WorkspaceContext,
    viewModel: WorkspaceViewModel,
    appUpdateViewModel: AppUpdateViewModel? = null,
    isSuperAdmin: Boolean = false,
    onTriggerUpdate: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val colors = SentinelColors.current
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMsg by viewModel.errorMessage.collectAsStateWithLifecycle()
    val ws = workspaceContext.workspace

    var companyName by remember(ws.id, ws.companyName) { mutableStateOf(ws.companyName) }
    var siteName by remember(ws.id, ws.siteName) { mutableStateOf(ws.siteName) }
    var siteLocation by remember(ws.id, ws.siteLocation) { mutableStateOf(ws.siteLocation) }
    var openingManDays by remember(ws.id, ws.openingManDays) { mutableStateOf(ws.openingManDays.toString()) }
    var openingManHours by remember(ws.id, ws.openingManHours) { mutableStateOf(ws.openingManHours.toString()) }
    var openingWorkingDays by remember(ws.id, ws.openingWorkingDays) { mutableStateOf(ws.openingWorkingDays.toString()) }
    var newLogoUri by remember { mutableStateOf<Uri?>(null) }
    var removeLogo by remember { mutableStateOf(false) }

    val uid = workspaceContext.currentMember.effectiveUid
    val canUseBiometrics = remember(context) { BiometricLockManager.canUseBiometrics(context) }
    val biometricSummary = remember(context) { BiometricLockManager.biometricStatusSummary(context) }
    var biometricEnabled by remember(uid) { mutableStateOf(BiometricLockManager.isLockEnabled(context, uid)) }
    var biometricNotice by remember { mutableStateOf<String?>(null) }

    var shortcutNotice by remember { mutableStateOf<String?>(null) }

    var pendingAvatarCameraUri by remember { mutableStateOf<Uri?>(null) }
    val avatarCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingAvatarCameraUri
        if (ok && uri != null) viewModel.uploadOwnProfilePhoto(ws.id, uri)
    }
    val avatarGalleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.uploadOwnProfilePhoto(ws.id, uri)
    }
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            newLogoUri = uri
            removeLogo = false
        }
    }

    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val member = workspaceContext.currentMember
    var profileFullName by remember(userProfile?.fullName, member.displayName) {
        mutableStateOf(userProfile?.fullName?.ifBlank { member.displayName } ?: member.displayName)
    }
    var profileDesignation by remember(userProfile?.designation, member.designation) {
        mutableStateOf(userProfile?.designation?.ifBlank { member.designation } ?: member.designation)
    }
    var profilePhone by remember(userProfile?.phoneNumber, member.phoneNumber) {
        mutableStateOf(userProfile?.phoneNumber?.ifBlank { member.phoneNumber } ?: member.phoneNumber)
    }
    var profileDepartment by remember(userProfile?.department, member.department) {
        mutableStateOf(userProfile?.department?.ifBlank { member.department } ?: member.department)
    }
    var profileEmployeeId by remember(userProfile?.employeeId, member.employeeId) {
        mutableStateOf(userProfile?.employeeId?.ifBlank { member.employeeId } ?: member.employeeId)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        statusMsg?.takeIf { it.isNotBlank() }?.let { msg ->
            Surface(shape = MaterialTheme.shapes.medium, color = colors.closedGreenSoft, modifier = Modifier.fillMaxWidth()) {
                Text(msg, color = colors.closedGreen, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
        errorMsg?.takeIf { it.isNotBlank() }?.let { msg ->
            Surface(shape = MaterialTheme.shapes.medium, color = colors.openRedSoft, modifier = Modifier.fillMaxWidth()) {
                Text(msg, color = colors.openRed, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
            }
        }

        // My Profile Photo & Details Section
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader("My Field Profile", "Visible to your site team on records, progress graphs, and live alerts.")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UserAvatar(
                        displayName = workspaceContext.currentMember.displayName,
                        photoBase64 = workspaceContext.currentMember.profilePhotoBase64,
                        size = 58.dp
                    )
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(workspaceContext.currentMember.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        val contactLine = listOf(
                            workspaceContext.currentMember.email,
                            workspaceContext.currentMember.phoneNumber
                        ).filter { it.isNotBlank() }.joinToString(" · ")
                        if (contactLine.isNotBlank()) {
                            Text(contactLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = workspaceContext.currentMember.displayTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.emeraldHeader,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            val uri = PhotoProcessor.createTempCameraUri(context, "avatar_update")
                            pendingAvatarCameraUri = uri
                            avatarCameraLauncher.launch(uri)
                        },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Selfie")
                    }
                    OutlinedButton(
                        onClick = {
                            avatarGalleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gallery")
                    }
                }
            }
        }

        // Editable Teammate Details (Full Name, Designation, Mobile, Department/Company, Employee ID)
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = colors.emeraldSoft,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Badge,
                            contentDescription = "Teammate Details",
                            tint = colors.emeraldHeader,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Column {
                        Text("My Teammate Details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Stored securely in your profile and synced to your site roster.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedTextField(
                    value = profileFullName,
                    onValueChange = { profileFullName = it.take(150) },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_edit_name")
                )
                OutlinedTextField(
                    value = profileDesignation,
                    onValueChange = { profileDesignation = it.take(120) },
                    label = { Text("Designation / Role Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_edit_designation")
                )
                OutlinedTextField(
                    value = profilePhone,
                    onValueChange = { profilePhone = it.take(30) },
                    label = { Text("Mobile Number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_edit_phone")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = profileDepartment,
                        onValueChange = { profileDepartment = it.take(120) },
                        label = { Text("Dept / Company *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("profile_edit_department")
                    )
                    OutlinedTextField(
                        value = profileEmployeeId,
                        onValueChange = { profileEmployeeId = it.take(60) },
                        label = { Text("Employee ID") },
                        singleLine = true,
                        modifier = Modifier.weight(0.85f).testTag("profile_edit_emp_id")
                    )
                }
                Button(
                    onClick = {
                        viewModel.saveOwnProfileDetails(
                            fullName = profileFullName,
                            designation = profileDesignation,
                            phoneNumber = profilePhone,
                            department = profileDepartment,
                            employeeId = profileEmployeeId,
                            activeWorkspaceId = ws.id
                        )
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_teammate_details_button")
                ) {
                    Text("Save Teammate Details", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Dynamic EHS Color Themes (Auto-Rotate Every Launch + Manual Picker)
        EhsThemeStudioCard()

        // Custom Daily EHS Shift Alarms & Overdue Safety Alerts
        EhsShiftAlarmsCard()

        // App Security — Optional Fingerprint / Biometric Lock
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = colors.emeraldSoft,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = "Fingerprint App Lock",
                                tint = colors.emeraldHeader,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Fingerprint / Biometric App Lock",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = biometricSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = biometricEnabled,
                        enabled = canUseBiometrics,
                        onCheckedChange = { wantEnabled ->
                            biometricNotice = null
                            if (!wantEnabled) {
                                BiometricLockManager.setLockEnabled(context, uid, false)
                                biometricEnabled = false
                                biometricNotice = "Fingerprint App Lock disabled."
                            } else {
                                val fragmentActivity = context as? FragmentActivity
                                if (fragmentActivity != null) {
                                    BiometricLockManager.authenticate(
                                        activity = fragmentActivity,
                                        title = "Enable Fingerprint Lock",
                                        subtitle = "Verify your identity to protect SENTRIX on launch",
                                        onSuccess = {
                                            BiometricLockManager.setLockEnabled(context, uid, true)
                                            BiometricLockManager.markSetupPromptShown(context, uid)
                                            biometricEnabled = true
                                            biometricNotice = "Fingerprint App Lock enabled."
                                        },
                                        onError = { msg ->
                                            biometricNotice = msg
                                        }
                                    )
                                } else {
                                    BiometricLockManager.setLockEnabled(context, uid, true)
                                    biometricEnabled = true
                                    biometricNotice = "Fingerprint App Lock enabled."
                                }
                            }
                        },
                        modifier = Modifier.testTag("biometric_lock_toggle")
                    )
                }
                biometricNotice?.takeIf { it.isNotBlank() }?.let { notice ->
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.emeraldHeader,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Home Screen Widget & Launcher Quick Shortcuts
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = colors.emeraldSoft,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Widgets,
                            contentDescription = "Home Screen Widget and Shortcuts",
                            tint = colors.emeraldHeader,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Home Screen Widget & Shortcuts",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Access EHS logging in 1 tap from your phone Home Screen or by long-pressing the app icon.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = {
                        val ok = LauncherShortcutManager.requestPinWidget(context)
                        shortcutNotice = if (ok) {
                            "Confirm the prompt to add the iCLEAN EHS Quick-Launch Widget to your Home Screen."
                        } else {
                            "Long-press your Home Screen → Widgets → SENTRIX to add the iCLEAN EHS Quick-Launch Widget."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_home_widget_button")
                ) {
                    Icon(Icons.Filled.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add Home Screen Quick-Launch Widget", fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "Pin 1-Tap Icons to Home Screen",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SentinelShortcutPreset.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { preset ->
                                OutlinedButton(
                                    onClick = {
                                        val ok = LauncherShortcutManager.requestPinShortcut(context, preset)
                                        shortcutNotice = if (ok) {
                                            "Pin prompt opened for \"${preset.shortLabel}\"."
                                        } else {
                                            "Your launcher supports long-pressing the SENTRIX icon for quick shortcuts."
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pin_shortcut_${preset.name.lowercase()}")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(preset.shortLabel, maxLines = 1)
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                shortcutNotice?.takeIf { it.isNotBlank() }?.let { notice ->
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.emeraldHeader,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Site Branding & Manpower Baselines
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CompanyLogoBadge(ws.companyName, ws.logoBase64, size = 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Site Branding & Exports", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            if (workspaceContext.isManager) "Editable by Site Managers" else "View-only (Manager controlled)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it },
                    label = { Text("Company Name") },
                    enabled = workspaceContext.isManager,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = siteName,
                    onValueChange = { siteName = it },
                    label = { Text("Site / Project Name") },
                    enabled = workspaceContext.isManager,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = siteLocation,
                    onValueChange = { siteLocation = it },
                    label = { Text("Site Location") },
                    enabled = workspaceContext.isManager,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (workspaceContext.isManager) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (newLogoUri != null) "New Logo Ready ✓" else "Change Logo")
                        }
                        if (!ws.logoBase64.isNullOrBlank() || newLogoUri != null) {
                            OutlinedButton(onClick = { newLogoUri = null; removeLogo = true }) {
                                Text("Remove")
                            }
                        }
                    }

                    SectionHeader(
                        title = "Opening Safe Man-Hours Baseline",
                        subtitle = "Carried forward into Cumulative totals on Daily Manpower Register."
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = openingWorkingDays,
                            onValueChange = { openingWorkingDays = it.filter(Char::isDigit) },
                            label = { Text("Opening Days") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = openingManDays,
                            onValueChange = { openingManDays = it.filter(Char::isDigit) },
                            label = { Text("Man-Days") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = openingManHours,
                        onValueChange = { openingManHours = it.filter(Char::isDigit) },
                        label = { Text("Opening Cumulative Safe Man-Hours") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            viewModel.updateSiteProfile(
                                workspace = ws,
                                companyName = companyName,
                                siteName = siteName,
                                siteLocation = siteLocation,
                                newLogoUri = newLogoUri,
                                removeLogo = removeLogo,
                                openingManDays = openingManDays.toIntOrNull() ?: 0,
                                openingManHours = openingManHours.toLongOrNull() ?: 0L,
                                openingWorkingDays = openingWorkingDays.toIntOrNull() ?: 0,
                                companyDisplayName = companyName
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_site_profile_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Save Site Profile", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        if (appUpdateViewModel != null) {
            val updateUiState by appUpdateViewModel.uiState.collectAsStateWithLifecycle()
            SiteProfileAppUpdateCard(
                state = updateUiState,
                isSuperAdmin = isSuperAdmin,
                onCheckForUpdates = { appUpdateViewModel.checkForUpdates(userInitiated = true) },
                onTriggerUpdate = onTriggerUpdate,
                onPublishRelease = { code, name, minCode, title, notes, url, force ->
                    appUpdateViewModel.publishReleaseBroadcast(
                        latestVersionCode = code,
                        latestVersionName = name,
                        minSupportedVersionCode = minCode,
                        releaseTitle = title,
                        releaseNotes = notes,
                        updateUrl = url,
                        forceUpdate = force
                    )
                }
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
