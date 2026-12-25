package com.example

import android.Manifest
import android.app.Application
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.configureAppCheck
import com.example.data.dailyops.ManpowerOpeningBaseline
import com.example.data.firestore.FirestoreInstanceProvider
import com.example.data.incidents.IncidentStatus
import com.example.data.model.ObservationStatus
import com.example.data.notifications.EhsAlarmController
import com.example.data.qrcodes.TataQrCodeRepository
import com.example.ui.viewmodel.TataQrCodeViewModel
import com.google.firebase.auth.FirebaseAuth
import com.example.data.notifications.EhsNotificationHelper
import com.example.data.notifications.NotificationModuleKey
import com.example.data.notifications.OverdueEhsSnapshot
import com.example.data.notifications.ShiftReminderManager
import com.example.data.security.ActiveTenantContext
import com.example.data.security.PlatformRole
import com.example.data.workspace.ManagerRequestStatus
import com.example.data.workspace.MemberStatus
import com.example.data.workspace.WorkspaceContext
import com.example.ui.assistant.AssistantQuickActionType
import com.example.ui.assistant.EhsAssistantBar
import com.example.ui.assistant.EhsAssistantEngine
import com.example.ui.assistant.EhsDashboardHubState
import com.example.ui.auth.AuthManager
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.AuthUiState
import com.example.ui.components.CelebrationEvent
import com.example.ui.components.CompanyLogoBadge
import com.example.ui.components.DailyHseTipAndPpeDialog
import com.example.ui.components.DailyPpePrefs
import com.example.ui.components.HseCelebrationOverlay
import com.example.ui.components.HseHeroGradients
import com.example.ui.components.UserAvatar
import com.example.ui.components.todayIsoDate
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GoodPracticesModuleScreen
import com.example.ui.screens.ObservationsModuleScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SentinelRoute
import com.example.ui.screens.SiteProfileScreen
import com.example.ui.screens.certificates.CertificateManagementScreen
import com.example.ui.screens.contacts.EhsTeamContactsScreen
import com.example.ui.screens.dailyops.DailyOperationsScreen
import com.example.ui.screens.governance.AuditAndRecoveryHubScreen
import com.example.ui.screens.governance.CompanyAdminConsoleScreen
import com.example.ui.screens.governance.CompanySiteSwitcherSheet
import com.example.ui.screens.governance.JoinCompanySiteDialog
import com.example.ui.screens.governance.PlatformSuperAdminConsoleScreen
import com.example.ui.screens.governance.TopBarSiteContextPill
import com.example.ui.screens.governance.ViewerReadOnlyBanner
import com.example.ui.screens.icleandocs.IcleanEhsDocumentsScreen
import com.example.ui.screens.incidents.FirstAidScreen
import com.example.ui.screens.incidents.NearMissCapaScreen
import com.example.ui.screens.ky.KyModuleScreen
import com.example.ui.screens.library.SafetyLibraryScreen
import com.example.ui.screens.notifications.NotificationCenterSheet
import com.example.ui.screens.permits.PermitsModuleScreen
import com.example.ui.screens.references.SiteReferenceDocumentsScreen
import com.example.ui.screens.toSentinelRoute
import com.example.ui.screens.workspace.AccessRevokedScreen
import com.example.ui.screens.workspace.ManagerTeamConsoleScreen
import com.example.ui.screens.workspace.MandatoryProfilePhotoGateScreen
import com.example.ui.screens.workspace.PendingApprovalScreen
import com.example.ui.screens.workspace.TeammateProfileSetupScreen
import com.example.ui.screens.workspace.WorkspaceOnboardingScreen
import com.example.ui.security.BiometricLockManager
import com.example.ui.security.BiometricLockScreen
import com.example.ui.shortcuts.AssistantActionRequest
import com.example.ui.shortcuts.LauncherShortcutManager
import com.example.ui.shortcuts.SentinelDeepLink
import com.example.ui.theme.EhsThemeController
import com.example.ui.theme.EhsThemePickerDialog
import com.example.ui.theme.SentinelColors
import com.example.ui.theme.SentinelSafeTheme
import com.example.ui.updates.AppUpdateViewModel
import com.example.ui.updates.LiveAppUpdateBanner
import com.example.ui.updates.MandatoryUpdateGateDialog
import com.example.ui.viewmodel.CertificateViewModel
import com.example.ui.viewmodel.DailyOperationsViewModel
import com.example.ui.viewmodel.EhsViewModel
import com.example.ui.viewmodel.IcleanEhsDocumentsViewModel
import com.example.ui.viewmodel.IncidentSafetyViewModel
import com.example.ui.viewmodel.MultiCompanyGovernanceViewModel
import com.example.ui.viewmodel.PermitAndKyViewModel
import com.example.ui.viewmodel.SafetyLibraryViewModel
import com.example.ui.viewmodel.SiteReferenceViewModel
import com.example.ui.viewmodel.TenantSwitcherViewModel
import com.example.ui.viewmodel.WorkspaceGateState
import com.example.ui.viewmodel.WorkspaceNotificationViewModel
import com.example.ui.viewmodel.WorkspaceViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class MainActivity : FragmentActivity() {
    private val pendingDeepLinkFlow = MutableStateFlow<AssistantActionRequest?>(null)
    private val isInPipModeState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        EhsThemeController.initAndRotateOnLaunch(this)
        EhsNotificationHelper.ensureChannel(this)
        com.example.data.pdf.SentrixPdfBranding.initContext(this)
        ShiftReminderManager.cancelAllReminders(this)
        EhsAlarmController.initialize(this)
        LauncherShortcutManager.registerDynamicShortcuts(this)
        handleIncomingIntent(intent)

        val authManager = AuthManager(applicationContext)

        setContent {
            val themeState by EhsThemeController.state.collectAsStateWithLifecycle()
            SentinelSafeTheme(preset = themeState.activePreset) {
                SentinelSafeRoot(
                    activity = this,
                    authManager = authManager,
                    pendingDeepLinkFlow = pendingDeepLinkFlow.asStateFlow(),
                    onConsumeDeepLink = { pendingDeepLinkFlow.value = null },
                    isInPipMode = isInPipModeState.value,
                    onEnterPipMode = { enterEhsPipMode() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState.value = isInPictureInPictureMode
    }

    private fun handleIncomingIntent(intent: Intent?) {
        SentinelDeepLink.parseIntent(intent)?.let { request ->
            pendingDeepLinkFlow.value = request
        }
    }

    private fun enterEhsPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            runCatching { enterPictureInPictureMode(params) }
        }
    }
}

@Composable
private fun SentinelSafeRoot(
    activity: FragmentActivity,
    authManager: AuthManager,
    pendingDeepLinkFlow: StateFlow<AssistantActionRequest?>,
    onConsumeDeepLink: () -> Unit,
    isInPipMode: Boolean,
    onEnterPipMode: () -> Unit
) {
    val authState by authManager.observeAuthState()
        .collectAsStateWithLifecycle(initialValue = AuthUiState.Loading)
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        authManager.attemptSilentSignIn(activity)
    }

    when (val state = authState) {
        AuthUiState.Loading -> {
            SentinelLoadingSurface("Signing into SENTRIX...")
        }
        AuthUiState.SignedOut -> {
            AuthScreen(authManager = authManager)
        }
        is AuthUiState.SignedIn -> {
            val user = state.user
            val performSignOut: () -> Unit = {
                com.example.data.network.OfflineSyncStatusTracker.stopTracking()
                scope.launch { authManager.signOut() }
            }
            val displayName = user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: user.phoneNumber?.takeIf { it.isNotBlank() }
                ?: "Team Member"
            var biometricUnlocked by remember(user.uid) {
                mutableStateOf(!BiometricLockManager.isLockEnabled(activity, user.uid))
            }

            if (!biometricUnlocked) {
                BiometricLockScreen(
                    activity = activity,
                    userName = displayName,
                    userEmail = user.email.orEmpty().ifBlank { user.phoneNumber.orEmpty() },
                    onUnlocked = { biometricUnlocked = true },
                    onSignOut = performSignOut
                )
            } else {
                key(user.uid) {
                    val workspaceViewModel: WorkspaceViewModel = viewModel(
                        key = "workspace_${user.uid}",
                        factory = WorkspaceViewModel.Factory(
                            application = activity.application,
                            uid = user.uid,
                            email = user.email.orEmpty(),
                            displayName = displayName,
                            phoneNumber = user.phoneNumber.orEmpty()
                        )
                    )
                    val tenantSwitcherViewModel: TenantSwitcherViewModel = viewModel(
                        key = "tenant_switcher_${user.uid}"
                    )
                    val governanceViewModel: MultiCompanyGovernanceViewModel = viewModel(
                        key = "governance_${user.uid}"
                    )

                    LaunchedEffect(user.uid, user.email) {
                        tenantSwitcherViewModel.syncSignedInUser(user.uid, user.email.orEmpty())
                    }

                    val gateState by workspaceViewModel.gateState.collectAsStateWithLifecycle()
                    val isBusy by workspaceViewModel.isBusy.collectAsStateWithLifecycle()
                    val accessApprovalAlert by workspaceViewModel.accessApprovalAlert.collectAsStateWithLifecycle()

                    when (val gate = gateState) {
                        WorkspaceGateState.Loading -> {
                            SentinelLoadingSurface("Loading your site workspace...")
                        }
                        is WorkspaceGateState.NeedsProfileDetails -> {
                            TeammateProfileSetupScreen(
                                viewModel = workspaceViewModel,
                                defaultName = gate.defaultName,
                                defaultEmail = gate.defaultEmail,
                                defaultPhone = gate.defaultPhone,
                                onSignOut = performSignOut
                            )
                        }
                        is WorkspaceGateState.NoWorkspace -> {
                            WorkspaceOnboardingScreen(
                                viewModel = workspaceViewModel,
                                canCreateWorkspaceDirectly = gate.canCreateWorkspaceDirectly,
                                ownManagerRequest = gate.ownManagerRequest,
                                onSignOut = performSignOut,
                                tenantSwitcherViewModel = tenantSwitcherViewModel
                            )
                        }
                        is WorkspaceGateState.PendingApproval -> {
                            PendingApprovalScreen(
                                workspace = gate.workspace,
                                workspaceId = gate.pointer.workspaceId,
                                isBusy = isBusy,
                                onWithdraw = { workspaceViewModel.cancelPendingRequest(gate.pointer.workspaceId) },
                                onSignOut = performSignOut
                            )
                        }
                        is WorkspaceGateState.Revoked -> {
                            AccessRevokedScreen(
                                workspaceName = gate.workspaceName,
                                isBusy = isBusy,
                                onContinueToOnboarding = { workspaceViewModel.leaveRevokedWorkspace() },
                                onSignOut = performSignOut
                            )
                        }
                        is WorkspaceGateState.NeedsProfilePhoto -> {
                            MandatoryProfilePhotoGateScreen(
                                context = gate.context,
                                viewModel = workspaceViewModel,
                                onSignOut = performSignOut
                            )
                        }
                        is WorkspaceGateState.Ready -> {
                            SentinelSafeWorkspaceShell(
                                activity = activity,
                                application = activity.application,
                                currentUid = user.uid,
                                workspaceContext = gate.context,
                                workspaceViewModel = workspaceViewModel,
                                tenantSwitcherViewModel = tenantSwitcherViewModel,
                                governanceViewModel = governanceViewModel,
                                pendingDeepLinkFlow = pendingDeepLinkFlow,
                                onConsumeDeepLink = onConsumeDeepLink,
                                isInPipMode = isInPipMode,
                                onEnterPipMode = onEnterPipMode,
                                onSignOut = performSignOut
                            )
                        }
                    }

                    accessApprovalAlert?.let { alert ->
                        AlertDialog(
                            onDismissRequest = { workspaceViewModel.dismissAccessApprovalAlert() },
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = "Access Approved",
                                    tint = SentinelColors.current.emeraldHeader,
                                    modifier = Modifier.size(32.dp)
                                )
                            },
                            title = {
                                Text(
                                    text = alert.title,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            },
                            text = {
                                Text(
                                    text = alert.message,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = { workspaceViewModel.dismissAccessApprovalAlert() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SentinelColors.current.emeraldHeader
                                    ),
                                    modifier = Modifier.testTag("access_approved_ok_button")
                                ) {
                                    Text("Continue", fontWeight = FontWeight.Bold)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SentinelLoadingSurface(label: String) {
    val colors = SentinelColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            com.example.ui.components.SentinelBrandEmblem(size = 80.dp)
            com.example.ui.components.SentrixBrandWordmark(fontSize = 24.sp, darkBackground = false)
            CircularProgressIndicator(
                color = colors.emeraldAccent,
                modifier = Modifier.size(28.dp),
                strokeWidth = 3.dp
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SentinelSafeWorkspaceShell(
    activity: FragmentActivity,
    application: Application,
    currentUid: String,
    workspaceContext: WorkspaceContext,
    workspaceViewModel: WorkspaceViewModel,
    tenantSwitcherViewModel: TenantSwitcherViewModel,
    governanceViewModel: MultiCompanyGovernanceViewModel,
    pendingDeepLinkFlow: StateFlow<AssistantActionRequest?>,
    onConsumeDeepLink: () -> Unit,
    isInPipMode: Boolean,
    onEnterPipMode: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val colors = SentinelColors.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    LaunchedEffect(workspaceContext) {
        tenantSwitcherViewModel.bindLegacyWorkspace(workspaceContext)
    }

    val activeTenantContext by tenantSwitcherViewModel.activeContext.collectAsStateWithLifecycle()
    val authorizedSites by tenantSwitcherViewModel.authorizedSites.collectAsStateWithLifecycle()
    val isPlatformSuperAdmin by tenantSwitcherViewModel.isPlatformSuperAdmin.collectAsStateWithLifecycle()
    val switcherBusy by tenantSwitcherViewModel.isBusy.collectAsStateWithLifecycle()
    val inviteRedemptionState by tenantSwitcherViewModel.inviteRedemptionState.collectAsStateWithLifecycle()

    var showTenantSwitcherSheet by remember { mutableStateOf(false) }
    var showJoinCompanySiteDialog by remember { mutableStateOf(false) }

    // Request Android 13+ POST_NOTIFICATIONS runtime permission once on entry
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Graceful regardless of grant/deny */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val latestContextRef = remember { mutableStateOf(workspaceContext) }
    latestContextRef.value = workspaceContext

    val vmKey = "${workspaceContext.workspaceId}_${currentUid}"

    key(vmKey) {
        val notificationViewModel: WorkspaceNotificationViewModel = viewModel(
            key = "notif_$vmKey",
            factory = WorkspaceNotificationViewModel.Factory(
                application = application,
                workspaceId = workspaceContext.workspaceId,
                currentUid = currentUid
            )
        )
        val ehsViewModel: EhsViewModel = viewModel(
            key = "ehs_$vmKey",
            factory = EhsViewModel.Factory(
                application = application,
                workspaceId = workspaceContext.workspaceId,
                currentUid = currentUid,
                submittedByName = workspaceContext.submittedByName
            )
        )
        val permitAndKyViewModel: PermitAndKyViewModel = viewModel(
            key = "permit_ky_$vmKey",
            factory = PermitAndKyViewModel.Factory(
                application = application,
                workspaceId = workspaceContext.workspaceId,
                currentUid = currentUid,
                submittedByName = workspaceContext.submittedByName
            )
        )
        val isEffectiveSuperAdmin = workspaceViewModel.isSuperAdmin || isPlatformSuperAdmin
        val dailyOpsViewModel: DailyOperationsViewModel = viewModel(
            key = "daily_ops_${vmKey}_$isEffectiveSuperAdmin",
            factory = remember(vmKey, isEffectiveSuperAdmin) {
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return DailyOperationsViewModel(
                            application = application,
                            workspaceId = workspaceContext.workspaceId,
                            currentUid = currentUid,
                            submittedByName = workspaceContext.submittedByName,
                            isManager = latestContextRef.value.isManager,
                            isSuperAdmin = isEffectiveSuperAdmin,
                            baselineProvider = {
                                val ws = latestContextRef.value.workspace
                                ManpowerOpeningBaseline(
                                    openingManDays = ws.openingManDays,
                                    openingManHours = ws.openingManHours.toDouble(),
                                    openingWorkingDays = ws.openingWorkingDays,
                                    companyDisplayName = ws.companyDisplayName.ifBlank { ws.companyName }
                                )
                            },
                            siteProfileProvider = { latestContextRef.value.workspace.toSiteProfile() }
                        ) as T
                    }
                }
            }
        )
        val tataQrCodeViewModel: TataQrCodeViewModel = viewModel(
            key = "tata_qr_$vmKey",
            factory = remember(vmKey) {
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return TataQrCodeViewModel(
                            appContext = application,
                            workspaceId = workspaceContext.workspaceId,
                            submittedByName = workspaceContext.submittedByName,
                            repository = TataQrCodeRepository(
                                db = FirestoreInstanceProvider.get(application),
                                auth = FirebaseAuth.getInstance()
                            )
                        ) as T
                    }
                }
            }
        )
        val incidentViewModel: IncidentSafetyViewModel = viewModel(
            key = "incidents_$vmKey",
            factory = remember(vmKey) {
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return IncidentSafetyViewModel(
                            application = application,
                            workspaceId = workspaceContext.workspaceId,
                            currentUid = currentUid,
                            submittedByName = workspaceContext.submittedByName,
                            siteProfileProvider = { latestContextRef.value.workspace.toSiteProfile() }
                        ) as T
                    }
                }
            }
        )
        val certificateViewModel: CertificateViewModel = viewModel(
            key = "certs_$vmKey",
            factory = remember(vmKey) {
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return CertificateViewModel(
                            application = application,
                            workspaceId = workspaceContext.workspaceId,
                            currentUid = currentUid,
                            uploadedByName = workspaceContext.submittedByName
                        ) as T
                    }
                }
            }
        )
        val safetyLibraryViewModel: SafetyLibraryViewModel = viewModel(
            key = "library_$vmKey",
            factory = remember(vmKey) {
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return SafetyLibraryViewModel(
                            application = application,
                            workspaceId = workspaceContext.workspaceId,
                            currentUid = currentUid,
                            actorName = workspaceContext.submittedByName,
                            isManager = latestContextRef.value.isManager,
                            siteProfileProvider = { latestContextRef.value.workspace.toSiteProfile() }
                        ) as T
                    }
                }
            }
        )
        val siteReferenceViewModel: SiteReferenceViewModel = viewModel(
            key = "site_refs_$vmKey",
            factory = SiteReferenceViewModel.Factory(
                application = application,
                workspaceId = workspaceContext.workspaceId,
                uid = currentUid,
                uploadedByName = workspaceContext.submittedByName
            )
        )
        val icleanDocsViewModel: IcleanEhsDocumentsViewModel = viewModel(
            key = "iclean_docs_$vmKey",
            factory = IcleanEhsDocumentsViewModel.Factory(
                application = application,
                workspaceId = workspaceContext.workspaceId,
                uid = currentUid,
                uploadedByName = workspaceContext.submittedByName
            )
        )
        val appUpdateViewModel: AppUpdateViewModel = viewModel(
            key = "app_update_$vmKey",
            factory = AppUpdateViewModel.Factory(
                application = application,
                publisherEmail = workspaceContext.currentMember.email
            )
        )
        val appUpdateState by appUpdateViewModel.uiState.collectAsStateWithLifecycle()
        val playUpdateLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult()
        ) {
            appUpdateViewModel.checkForUpdates(userInitiated = false)
        }
        val triggerAppUpdate: () -> Unit = {
            appUpdateViewModel.triggerUpdate(context, playUpdateLauncher)
        }

        LaunchedEffect(
            workspaceContext.workspace.openingManDays,
            workspaceContext.workspace.openingManHours,
            workspaceContext.workspace.openingWorkingDays
        ) {
            dailyOpsViewModel.refreshBaseline()
        }

        var currentRoute by rememberSaveable { mutableStateOf(SentinelRoute.DASHBOARD) }
        var showNotificationsSheet by remember { mutableStateOf(false) }
        val dismissedAssistantRoutes = remember { mutableStateMapOf<SentinelRoute, Boolean>() }
        var hiraUploadTrigger by remember { mutableIntStateOf(0) }
        var activeActionRequest by remember { mutableStateOf<AssistantActionRequest?>(null) }

        val pendingDeepLink by pendingDeepLinkFlow.collectAsStateWithLifecycle()

        // Optional one-time prompt to enable Fingerprint / Biometric App Lock
        var showBiometricSetupPrompt by remember(currentUid) {
            mutableStateOf(
                BiometricLockManager.canUseBiometrics(activity) &&
                    !BiometricLockManager.isLockEnabled(activity, currentUid) &&
                    !BiometricLockManager.hasShownSetupPrompt(activity, currentUid)
            )
        }

        // Dynamic HSE pop-ups: Daily Safety Tip & Pre-Shift PPE Quick-Check + Celebration Burst
        var ppeConfirmedToday by remember(currentUid) {
            mutableStateOf(DailyPpePrefs.isPpeConfirmedToday(context, currentUid))
        }
        var showDailyPpeDialog by remember(currentUid) {
            mutableStateOf(
                !showBiometricSetupPrompt && DailyPpePrefs.shouldAutoPromptToday(context, currentUid)
            )
        }
        var celebrationEvent by remember { mutableStateOf<CelebrationEvent?>(null) }

        // Observe live counts & records for Dashboard, Drawer & Context-Aware EHS Assistant
        val notifications by notificationViewModel.notifications.collectAsStateWithLifecycle()
        val unreadCount by notificationViewModel.unreadCount.collectAsStateWithLifecycle()
        val observations by ehsViewModel.observations.collectAsStateWithLifecycle()
        val goodPractices by ehsViewModel.goodPractices.collectAsStateWithLifecycle()
        val tbts by permitAndKyViewModel.tbts.collectAsStateWithLifecycle()
        val permits by permitAndKyViewModel.permits.collectAsStateWithLifecycle()
        val checklists by permitAndKyViewModel.checklists.collectAsStateWithLifecycle()
        val kyRecords by permitAndKyViewModel.kyRecords.collectAsStateWithLifecycle()
        val manpowerRows by dailyOpsViewModel.chronologicalManpowerRows.collectAsStateWithLifecycle()
        val dailyPermitLogs by dailyOpsViewModel.dailyPermitLogs.collectAsStateWithLifecycle()
        val nearMisses by incidentViewModel.nearMisses.collectAsStateWithLifecycle()
        val capas by incidentViewModel.capas.collectAsStateWithLifecycle()
        val firstAids by incidentViewModel.firstAids.collectAsStateWithLifecycle()
        val allCertificates by certificateViewModel.allCertificates.collectAsStateWithLifecycle()
        val certSummary by certificateViewModel.dashboardSummary.collectAsStateWithLifecycle()
        val tpiSummaries by certificateViewModel.tpiSummaries.collectAsStateWithLifecycle()
        val ppeSummaries by certificateViewModel.ppeSummaries.collectAsStateWithLifecycle()
        val managerRequests by workspaceViewModel.allManagerRequests.collectAsStateWithLifecycle()
        val siteReferences by siteReferenceViewModel.documents.collectAsStateWithLifecycle()
        val icleanDocs by icleanDocsViewModel.documents.collectAsStateWithLifecycle()

        // Trigger joyful celebration burst when a teammate closes an open safety observation
        val closedObservationsCount = remember(observations) {
            observations.count { it.statusEnum == ObservationStatus.CLOSED }
        }
        var prevClosedObsCount by remember(vmKey) { mutableIntStateOf(-1) }
        LaunchedEffect(closedObservationsCount) {
            if (prevClosedObsCount >= 0 && closedObservationsCount > prevClosedObsCount) {
                celebrationEvent = CelebrationEvent(
                    title = "Hazard Closed!",
                    subtitle = "Zero-harm corrective action verified and synced live."
                )
            }
            if (observations.isNotEmpty() || prevClosedObsCount >= 0) {
                prevClosedObsCount = closedObservationsCount
            }
        }

        // Live orphan guard: drop any activity notification whose underlying record was deleted
        val liveNotifications = remember(
            notifications,
            observations,
            goodPractices,
            tbts,
            permits,
            checklists,
            kyRecords,
            manpowerRows,
            dailyPermitLogs,
            nearMisses,
            capas,
            firstAids,
            allCertificates,
            siteReferences,
            icleanDocs
        ) {
            val obsIds = observations.map { it.id }.toSet()
            val gpIds = goodPractices.map { it.id }.toSet()
            val tbtIds = tbts.map { it.id }.toSet()
            val permitIds = permits.map { it.id }.toSet()
            val checklistIds = checklists.map { it.id }.toSet()
            val kyIds = kyRecords.map { it.id }.toSet()
            val manpowerIds = manpowerRows.map { it.log.id }.toSet()
            val dailyPermitIds = dailyPermitLogs.map { it.id }.toSet()
            val nearMissIds = nearMisses.map { it.id }.toSet()
            val capaIds = capas.map { it.id }.toSet()
            val firstAidIds = firstAids.map { it.id }.toSet()
            val certIds = allCertificates.map { it.id }.toSet()
            val refIds = siteReferences.map { it.id }.toSet()
            val icleanDocIds = icleanDocs.map { it.id }.toSet()

            notifications.filter { item ->
                if (item.moduleEnum == NotificationModuleKey.ORG_CHART) return@filter false
                val rid = item.recordId
                if (rid.isBlank()) return@filter true
                when (item.moduleEnum) {
                    NotificationModuleKey.OBSERVATION -> rid in obsIds
                    NotificationModuleKey.GOOD_PRACTICE -> rid in gpIds
                    NotificationModuleKey.TBT -> rid in tbtIds
                    NotificationModuleKey.PERMIT -> rid in permitIds
                    NotificationModuleKey.CHECKLIST -> rid in checklistIds
                    NotificationModuleKey.KY -> rid in kyIds
                    NotificationModuleKey.DAILY_MANPOWER -> rid in manpowerIds
                    NotificationModuleKey.DAILY_PERMIT -> rid in dailyPermitIds
                    NotificationModuleKey.NEAR_MISS -> rid in nearMissIds
                    NotificationModuleKey.CAPA -> rid in capaIds
                    NotificationModuleKey.FIRST_AID -> rid in firstAidIds
                    NotificationModuleKey.CERTIFICATE -> rid in certIds
                    NotificationModuleKey.ORG_CHART -> false
                    NotificationModuleKey.SITE_REFERENCE -> rid in refIds
                    NotificationModuleKey.ICLEAN_DOCS -> rid in icleanDocIds
                    NotificationModuleKey.SAFETY_LIBRARY,
                    NotificationModuleKey.WORKSPACE -> true
                }
            }
        }
        val effectiveUnreadCount = remember(unreadCount, liveNotifications) {
            unreadCount.coerceAtMost(liveNotifications.size)
        }

        val pendingMembersCount = remember(workspaceContext.teamMembers) {
            workspaceContext.teamMembers.count { it.statusEnum == MemberStatus.PENDING }
        }
        val pendingMgrReqCount = remember(workspaceViewModel.isSuperAdmin, managerRequests) {
            if (workspaceViewModel.isSuperAdmin) {
                managerRequests.count { it.statusEnum == ManagerRequestStatus.PENDING }
            } else 0
        }
        val totalPendingApprovals = pendingMembersCount + pendingMgrReqCount
        val openObservationsCount = remember(observations) {
            observations.count { it.statusEnum != ObservationStatus.CLOSED }
        }
        val openNearMissCount = remember(nearMisses) {
            nearMisses.count { it.status != IncidentStatus.CLOSED }
        }
        val openCapaCount = remember(capas) {
            capas.count { it.status != IncidentStatus.CLOSED }
        }
        val todayIso = remember { todayIsoDate() }
        val todayManpowerLogged = remember(manpowerRows, todayIso) {
            manpowerRows.any { it.log.dateIso == todayIso }
        }
        val overdueObservationsCount = remember(observations, todayIso) {
            observations.count {
                it.statusEnum != ObservationStatus.CLOSED &&
                    it.complianceDate.isNotBlank() &&
                    it.complianceDate < todayIso
            }
        }
        var showThemePickerDialog by remember { mutableStateOf(false) }

        LaunchedEffect(
            openObservationsCount,
            overdueObservationsCount,
            certSummary.expiredDocuments,
            certSummary.expiringSoonDocuments,
            openCapaCount,
            workspaceContext.workspace.siteName,
            workspaceContext.workspace.companyName
        ) {
            EhsAlarmController.updateOverdueSnapshot(
                context = activity,
                snapshot = OverdueEhsSnapshot(
                    openObservations = openObservationsCount,
                    highRiskOpen = overdueObservationsCount,
                    overdueTpiCount = certSummary.expiredDocuments + certSummary.expiringSoonDocuments,
                    expiringPermitsCount = openCapaCount,
                    siteName = workspaceContext.workspace.siteName.ifBlank {
                        workspaceContext.workspace.companyName
                    }
                )
            )
        }

        val needsDashboardHub = currentRoute == SentinelRoute.DASHBOARD || isInPipMode
        val dashboardHubState = remember(
            needsDashboardHub,
            workspaceContext.isManager,
            todayIso,
            observations,
            tbts,
            permits,
            checklists,
            kyRecords,
            manpowerRows,
            dailyPermitLogs,
            nearMisses,
            capas,
            tpiSummaries,
            ppeSummaries,
            siteReferences
        ) {
            if (!needsDashboardHub) {
                null
            } else {
                EhsAssistantEngine.buildDashboardHubState(
                    isManager = workspaceContext.isManager,
                    todayIso = todayIso,
                    observations = observations,
                    tbts = tbts,
                    permits = permits,
                    checklists = checklists,
                    kyRecords = kyRecords,
                    manpowerRows = manpowerRows,
                    dailyPermitLogs = dailyPermitLogs,
                    nearMisses = nearMisses,
                    capas = capas,
                    tpiSummaries = tpiSummaries,
                    ppeSummaries = ppeSummaries,
                    siteReferences = siteReferences
                )
            }
        }

        val assistantState = remember(
            currentRoute,
            workspaceContext.isManager,
            todayIso,
            observations,
            tbts,
            permits,
            checklists,
            kyRecords,
            manpowerRows,
            dailyPermitLogs,
            nearMisses,
            capas,
            firstAids,
            tpiSummaries,
            ppeSummaries,
            siteReferences
        ) {
            if (currentRoute == SentinelRoute.DASHBOARD) {
                null
            } else {
                EhsAssistantEngine.evaluate(
                    route = currentRoute,
                    isManager = workspaceContext.isManager,
                    todayIso = todayIso,
                    observations = observations,
                    tbts = tbts,
                    permits = permits,
                    checklists = checklists,
                    kyRecords = kyRecords,
                    manpowerRows = manpowerRows,
                    dailyPermitLogs = dailyPermitLogs,
                    nearMisses = nearMisses,
                    capas = capas,
                    firstAids = firstAids,
                    tpiSummaries = tpiSummaries,
                    ppeSummaries = ppeSummaries,
                    siteReferences = siteReferences
                )
            }
        }

        val dispatchAction: (AssistantActionRequest) -> Unit = { req ->
            currentRoute = req.route
            if (req.route == SentinelRoute.HIRA_JSA_WMS && req.openCreateDialog) {
                hiraUploadTrigger += 1
            }
            activeActionRequest = req
            scope.launch { drawerState.close() }
        }

        LaunchedEffect(pendingDeepLink?.id) {
            val req = pendingDeepLink
            if (req != null) {
                dispatchAction(req)
                onConsumeDeepLink()
            }
        }

        // Compact floating Picture-in-Picture iCLEAN EHS Mini-HUD
        if (isInPipMode && dashboardHubState != null) {
            val safeManHours: Long = manpowerRows.lastOrNull()?.cumulativeManHours?.toLong()
                ?: workspaceContext.workspace.openingManHours
            SentinelPipMiniHud(
                siteName = workspaceContext.workspace.siteName.ifBlank {
                    workspaceContext.workspace.companyName.ifBlank { "SENTRIX" }
                },
                hubState = dashboardHubState,
                openObservationsCount = openObservationsCount,
                certValidPercent = certSummary.progressPercent,
                safeManHours = safeManHours
            )
            return
        }

        BackHandler(enabled = drawerState.isOpen || currentRoute != SentinelRoute.DASHBOARD) {
            if (drawerState.isOpen) {
                scope.launch { drawerState.close() }
            } else if (currentRoute != SentinelRoute.DASHBOARD) {
                currentRoute = SentinelRoute.DASHBOARD
            }
        }

        val navigateTo: (SentinelRoute) -> Unit = { target ->
            currentRoute = target
            scope.launch { drawerState.close() }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        // SENTRIX Navy-to-Electric-Blue Site Drawer Header
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(HseHeroGradients.deepEmeraldVertical)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                com.example.ui.components.SentinelBrandEmblem(size = 20.dp)
                                com.example.ui.components.SentrixBrandWordmark(fontSize = 14.sp, darkBackground = true)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CompanyLogoBadge(
                                    companyName = workspaceContext.workspace.companyName,
                                    logoBase64 = workspaceContext.workspace.logoBase64,
                                    size = 38.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = workspaceContext.workspace.companyName.ifBlank { "SENTRIX" },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = workspaceContext.workspace.siteName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { navigateTo(SentinelRoute.SITE_PROFILE) }
                            ) {
                                UserAvatar(
                                    displayName = workspaceContext.submittedByName,
                                    photoBase64 = workspaceContext.currentMember.profilePhotoBase64,
                                    size = 34.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = workspaceContext.submittedByName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = workspaceContext.currentRole.displayLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            // Active Dynamic EHS Theme Quick Pill
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showThemePickerDialog = true }
                                    .testTag("drawer_theme_studio_pill")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Palette,
                                            contentDescription = "Switch EHS Theme",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = colors.activePreset.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "Theme",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.92f),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        // Sidebar Quick Search across EHS Modules (scoped locally so typing never recomposes active screens)
                        var drawerSearchQuery by remember { mutableStateOf("") }
                        OutlinedTextField(
                            value = drawerSearchQuery,
                            onValueChange = { drawerSearchQuery = it },
                            singleLine = true,
                            placeholder = {
                                Text(
                                    "Search EHS modules, HIRA, JSA, WMS...",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = "Search sidebar", modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                if (drawerSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { drawerSearchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .testTag("drawer_search_input")
                        )

                        Spacer(Modifier.height(6.dp))

                        val q = drawerSearchQuery.trim().lowercase()

                        val matchesIcleanDocs = q.isEmpty() ||
                            "iclean ehs documents pdf excel images docx".contains(q)

                        // Highlighted Featured Sidebar Card: ICLEAN EHS DOCUMENTS
                        if (matchesIcleanDocs) {
                            val isIcleanSelected = currentRoute == SentinelRoute.ICLEAN_EHS_DOCUMENTS
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                shadowElevation = 0.dp,
                                border = BorderStroke(
                                    width = if (isIcleanSelected) 1.6.dp else 1.dp,
                                    color = if (isIcleanSelected) Color(0xFF7ED900) else Color(0xFF0070D1).copy(alpha = 0.55f)
                                ),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { navigateTo(SentinelRoute.ICLEAN_EHS_DOCUMENTS) }
                                    .testTag("drawer_iclean_ehs_documents")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(HseHeroGradients.sidebarHighlightCard)
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White.copy(alpha = 0.16f),
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.FolderShared,
                                                contentDescription = "ICLEAN EHS DOCUMENTS",
                                                tint = Color(0xFF7ED900),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "ICLEAN EHS DOCUMENTS",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "PDF · Excel · Images · DOCX",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.88f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFF7ED900)
                                    ) {
                                        Text(
                                            text = if (icleanDocs.isNotEmpty()) "${icleanDocs.size}" else "TEAM",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF032340),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                        }

                        // Highlighted Sidebar Card: EHS Team Contacts (Synced Roster + WhatsApp & Call)
                        val approvedContactsCount = remember(workspaceContext.teamMembers) {
                            workspaceContext.teamMembers.count { it.statusEnum == MemberStatus.APPROVED }
                        }
                        val matchesTeamContacts = q.isEmpty() ||
                            "ehs team contacts whatsapp call phone directory roster mobile".contains(q)
                        if (matchesTeamContacts) {
                            val isContactsSelected = currentRoute == SentinelRoute.EHS_TEAM_CONTACTS
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isContactsSelected) colors.emeraldSoft else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isContactsSelected) 1.5.dp else 1.dp,
                                    color = if (isContactsSelected) colors.emeraldHeader else colors.cardBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { navigateTo(SentinelRoute.EHS_TEAM_CONTACTS) }
                                    .testTag("drawer_ehs_team_contacts")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = colors.emeraldSoft,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Contacts,
                                                contentDescription = "EHS Team Contacts",
                                                tint = colors.emeraldHeader,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "EHS Team Contacts",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.emeraldHeader,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "WhatsApp · Call · Synced Team",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFDCFCE7)
                                    ) {
                                        Text(
                                            text = "$approvedContactsCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF15803D),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }

                        val drawerItems = remember(
                            siteReferences.size,
                            openObservationsCount,
                            overdueObservationsCount,
                            certSummary.expiredDocuments,
                            certSummary.expiringSoonDocuments
                        ) {
                            val certAlerts = certSummary.expiredDocuments + certSummary.expiringSoonDocuments
                            listOf(
                                Triple(SentinelRoute.DASHBOARD, Icons.Filled.Dashboard, null),
                                Triple(SentinelRoute.HIRA_JSA_WMS, Icons.Filled.PictureAsPdf, siteReferences.size.takeIf { it > 0 }?.toString()),
                                Triple(
                                    SentinelRoute.OBSERVATIONS,
                                    Icons.Filled.ReportProblem,
                                    when {
                                        overdueObservationsCount > 0 -> "$overdueObservationsCount!"
                                        openObservationsCount > 0 -> openObservationsCount.toString()
                                        else -> null
                                    }
                                ),
                                Triple(SentinelRoute.GOOD_PRACTICES, Icons.Filled.ThumbUp, null),
                                Triple(SentinelRoute.PERMITS_TBT_CHECKLIST, Icons.Filled.AssignmentTurnedIn, null),
                                Triple(SentinelRoute.KY_SHEETS, Icons.AutoMirrored.Filled.FactCheck, null),
                                Triple(SentinelRoute.DAILY_MANPOWER, Icons.Filled.Groups, null),
                                Triple(SentinelRoute.DAILY_PERMITS, Icons.Filled.Security, null),
                                Triple(SentinelRoute.NEAR_MISS_CAPA, Icons.Filled.Warning, null),
                                Triple(SentinelRoute.FIRST_AID, Icons.Filled.MedicalServices, null),
                                Triple(
                                    SentinelRoute.CERTIFICATES,
                                    Icons.Filled.Verified,
                                    when {
                                        certSummary.expiredDocuments > 0 -> "${certSummary.expiredDocuments}!"
                                        certAlerts > 0 -> "$certAlerts"
                                        else -> null
                                    }
                                ),
                                Triple(SentinelRoute.SAFETY_LIBRARY, Icons.AutoMirrored.Filled.MenuBook, null),
                                Triple(SentinelRoute.REPORTS, Icons.Filled.Assessment, null)
                            )
                        }

                        val filteredDrawerItems = remember(drawerItems, q) {
                            if (q.isEmpty()) drawerItems
                            else drawerItems.filter { it.first.label.lowercase().contains(q) }
                        }

                        filteredDrawerItems.forEach { (route, icon, badge) ->
                            NavigationDrawerItem(
                                label = { Text(route.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                selected = currentRoute == route,
                                onClick = { navigateTo(route) },
                                icon = { Icon(icon, contentDescription = null) },
                                badge = badge?.let { { Text(it, fontWeight = FontWeight.Bold) } },
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 10.dp)
                                    .testTag("drawer_${route.name.lowercase()}")
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        if (workspaceContext.isManager || workspaceViewModel.isSuperAdmin) {
                            NavigationDrawerItem(
                                label = { Text("Team & Access Console") },
                                selected = currentRoute == SentinelRoute.TEAM_CONSOLE,
                                onClick = { navigateTo(SentinelRoute.TEAM_CONSOLE) },
                                icon = { Icon(Icons.Filled.AdminPanelSettings, contentDescription = null) },
                                badge = totalPendingApprovals.takeIf { it > 0 }?.let {
                                    { Text("$it", color = colors.wipAmber, fontWeight = FontWeight.Bold) }
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 10.dp)
                                    .testTag("drawer_team_console")
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        NavigationDrawerItem(
                            label = { Text("Switch Company / Site") },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                showTenantSwitcherSheet = true
                            },
                            icon = { Icon(Icons.Filled.SwapHoriz, contentDescription = null) },
                            modifier = Modifier
                                .padding(NavigationDrawerItemDefaults.ItemPadding)
                                .testTag("drawer_switch_company_site")
                        )

                        if (isPlatformSuperAdmin) {
                            NavigationDrawerItem(
                                label = { Text("Platform Super Admin") },
                                selected = currentRoute == SentinelRoute.PLATFORM_ADMIN_CONSOLE,
                                onClick = { navigateTo(SentinelRoute.PLATFORM_ADMIN_CONSOLE) },
                                icon = { Icon(Icons.Filled.Security, contentDescription = null) },
                                modifier = Modifier
                                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                                    .testTag("drawer_platform_admin_console")
                            )
                        }

                        val isCompanyAdminActive = activeTenantContext is ActiveTenantContext.MultiCompanySiteMode &&
                            (activeTenantContext as ActiveTenantContext.MultiCompanySiteMode).role == PlatformRole.COMPANY_ADMIN

                        if (isCompanyAdminActive) {
                            NavigationDrawerItem(
                                label = { Text("Company Admin Console") },
                                selected = currentRoute == SentinelRoute.COMPANY_ADMIN_CONSOLE,
                                onClick = { navigateTo(SentinelRoute.COMPANY_ADMIN_CONSOLE) },
                                icon = { Icon(Icons.Filled.Business, contentDescription = null) },
                                modifier = Modifier
                                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                                    .testTag("drawer_company_admin_console")
                            )
                        }

                        if (activeTenantContext is ActiveTenantContext.MultiCompanySiteMode || isPlatformSuperAdmin) {
                            NavigationDrawerItem(
                                label = { Text("Audit & Soft-Delete Hub") },
                                selected = currentRoute == SentinelRoute.AUDIT_AND_RECOVERY,
                                onClick = { navigateTo(SentinelRoute.AUDIT_AND_RECOVERY) },
                                icon = { Icon(Icons.Filled.History, contentDescription = null) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 10.dp)
                                    .testTag("drawer_audit_and_recovery")
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        NavigationDrawerItem(
                            label = { Text("Site Profile & Security") },
                            selected = currentRoute == SentinelRoute.SITE_PROFILE,
                            onClick = { navigateTo(SentinelRoute.SITE_PROFILE) },
                            icon = { Icon(Icons.Filled.Business, contentDescription = null) },
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 10.dp)
                                .testTag("drawer_site_profile")
                        )

                        NavigationDrawerItem(
                            label = { Text("Sign Out") },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                onSignOut()
                            },
                            icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 10.dp)
                                .testTag("drawer_sign_out")
                        )

                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        ) {
            Scaffold(
                contentWindowInsets = WindowInsets.systemBars,
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("open_drawer_button")
                            ) {
                                Icon(Icons.Filled.Menu, contentDescription = "Open navigation drawer")
                            }
                        },
                        title = {
                            if (currentRoute == SentinelRoute.DASHBOARD) {
                                TopBarSiteContextPill(
                                    activeContext = activeTenantContext,
                                    fallbackCompany = workspaceContext.workspace.companyName.ifBlank { "SENTRIX" },
                                    fallbackSite = workspaceContext.workspace.siteName,
                                    onClick = { showTenantSwitcherSheet = true }
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.clickable { showTenantSwitcherSheet = true }
                                ) {
                                    CompanyLogoBadge(
                                        companyName = workspaceContext.workspace.companyName,
                                        logoBase64 = workspaceContext.workspace.logoBase64,
                                        size = 30.dp
                                    )
                                    Column {
                                        Text(
                                            text = currentRoute.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = activeTenantContext?.displaySiteName ?: workspaceContext.workspace.siteName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.82f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            val supportsPip = remember(context) {
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                    context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
                            }
                            if (supportsPip) {
                                IconButton(
                                    onClick = onEnterPipMode,
                                    modifier = Modifier.testTag("top_bar_pip_button")
                                ) {
                                    Icon(
                                        Icons.Filled.PictureInPictureAlt,
                                        contentDescription = "Open Picture-in-Picture EHS mini HUD"
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showNotificationsSheet = true },
                                modifier = Modifier.testTag("notifications_bell_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (effectiveUnreadCount > 0) {
                                            Badge(containerColor = colors.wipAmber, contentColor = Color.White) {
                                                Text(if (effectiveUnreadCount > 99) "99+" else effectiveUnreadCount.toString())
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Filled.Notifications,
                                        contentDescription = "Site Notifications"
                                    )
                                }
                            }
                            Spacer(Modifier.width(2.dp))
                            Box(
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(48.dp)
                                    .clickable { currentRoute = SentinelRoute.SITE_PROFILE }
                                    .testTag("top_bar_avatar_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                UserAvatar(
                                    displayName = workspaceContext.submittedByName,
                                    photoBase64 = workspaceContext.currentMember.profilePhotoBase64,
                                    size = 34.dp
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = colors.emeraldHeader,
                            titleContentColor = Color.White,
                            navigationIconContentColor = Color.White,
                            actionIconContentColor = Color.White
                        )
                    )
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    val currentTenant = activeTenantContext
                    if (currentTenant != null && currentTenant.isReadOnly) {
                        ViewerReadOnlyBanner(
                            companyName = currentTenant.displayCompanyName,
                            siteName = currentTenant.displaySiteName
                        )
                    }

                    if (appUpdateState.shouldShowSoftBanner) {
                        LiveAppUpdateBanner(
                            state = appUpdateState,
                            onUpdateNow = triggerAppUpdate,
                            onDismiss = { appUpdateViewModel.dismissSoftBanner() }
                        )
                    }

                    // Sub-module contextual Green-Helmet iCLEAN EHS Assistant Bar (Dashboard renders full EhsAssistantHubCard)
                    if (currentRoute != SentinelRoute.DASHBOARD && assistantState != null) {
                        EhsAssistantBar(
                            state = assistantState,
                            isDismissed = dismissedAssistantRoutes[currentRoute] == true,
                            onDismiss = { dismissedAssistantRoutes[currentRoute] = true },
                            onExpand = { dismissedAssistantRoutes[currentRoute] = false },
                            onPrimaryAction = {
                                when (assistantState.actionType) {
                                    AssistantQuickActionType.NAVIGATE_ROUTE -> {
                                        val target = assistantState.actionTargetRoute ?: currentRoute
                                        dispatchAction(
                                            AssistantActionRequest(
                                                route = target,
                                                targetTab = assistantState.actionTargetTab,
                                                openCreateDialog = false
                                            )
                                        )
                                    }
                                    AssistantQuickActionType.TRIGGER_MODULE_CREATE -> {
                                        val target = assistantState.actionTargetRoute ?: currentRoute
                                        dispatchAction(
                                            AssistantActionRequest(
                                                route = target,
                                                targetTab = assistantState.actionTargetTab,
                                                openCreateDialog = true
                                            )
                                        )
                                    }
                                    AssistantQuickActionType.NONE -> Unit
                                }
                            }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        when (currentRoute) {
                                SentinelRoute.DASHBOARD -> {
                                    val weeklyTrendData = remember(
                                        observations,
                                        manpowerRows,
                                        dailyPermitLogs,
                                        permits,
                                        tbts,
                                        checklists,
                                        nearMisses,
                                        capas,
                                        firstAids,
                                        workspaceContext.approvedMembers,
                                        goodPractices,
                                        icleanDocs
                                    ) {
                                        com.example.data.analytics.WeeklyTrendSourceData(
                                            observations = observations,
                                            manpowerRows = manpowerRows,
                                            dailyPermitLogs = dailyPermitLogs,
                                            permitRecordDates = permits.map { it.date },
                                            tbtAndChecklistDates = tbts.map { it.date } + checklists.map { it.date },
                                            nearMisses = nearMisses,
                                            capas = capas,
                                            firstAids = firstAids,
                                            teamMembers = workspaceContext.approvedMembers,
                                            goodPractices = goodPractices,
                                            permits = permits,
                                            tbts = tbts,
                                            checklists = checklists,
                                            icleanDocs = icleanDocs
                                        )
                                    }
                                    DashboardScreen(
                                        workspaceContext = workspaceContext,
                                        openObservationsCount = openObservationsCount,
                                        totalObservationsCount = observations.size,
                                        goodPracticesCount = goodPractices.size,
                                        permitsAndTbtsCount = permits.size + tbts.size + checklists.size,
                                        kySheetsCount = kyRecords.size,
                                        latestManpowerRow = manpowerRows.lastOrNull(),
                                        dailyPermitsCount = dailyPermitLogs.size,
                                        openNearMissCount = openNearMissCount,
                                        openCapaCount = openCapaCount,
                                        firstAidCount = firstAids.size,
                                        certSummary = certSummary,
                                        recentNotifications = liveNotifications,
                                        pendingTeamCount = totalPendingApprovals,
                                        siteReferenceCount = siteReferences.size,
                                        icleanDocsCount = icleanDocs.size,
                                        todayManpowerLogged = todayManpowerLogged,
                                        ppeConfirmedToday = ppeConfirmedToday,
                                        assistantHubState = dashboardHubState,
                                        weeklyTrendData = weeklyTrendData,
                                        allCertificates = allCertificates,
                                        tataQrCodeViewModel = tataQrCodeViewModel,
                                        onAssistantAction = dispatchAction,
                                        onOpenDailyPpeCheck = { showDailyPpeDialog = true },
                                        onClearActivityFeed = {
                                            notificationViewModel.clearFeed(workspaceContext.isManager)
                                        },
                                        onOpenOverdueObservations = {
                                            dispatchAction(
                                                AssistantActionRequest(
                                                    route = SentinelRoute.OBSERVATIONS,
                                                    prefillText = "FILTER_OVERDUE"
                                                )
                                            )
                                        },
                                        onOpenExpiringCerts = {
                                            dispatchAction(
                                                AssistantActionRequest(
                                                    route = SentinelRoute.CERTIFICATES,
                                                    prefillText = "FILTER_ALERTS"
                                                )
                                            )
                                        },
                                        onNavigate = { currentRoute = it }
                                    )
                                }
                                SentinelRoute.ICLEAN_EHS_DOCUMENTS -> {
                                    val canDeleteDocs = workspaceContext.isManager ||
                                        workspaceViewModel.isSuperAdmin ||
                                        isPlatformSuperAdmin
                                    val canUploadDocs = !(activeTenantContext?.isReadOnly == true)
                                    IcleanEhsDocumentsScreen(
                                        viewModel = icleanDocsViewModel,
                                        canDeleteAsAdmin = canDeleteDocs,
                                        canUpload = canUploadDocs,
                                        onDocumentShared = { sharedTitle ->
                                            celebrationEvent = CelebrationEvent(
                                                title = "Shared with Your Team!",
                                                subtitle = "\"$sharedTitle\" is now live for all logged-in teammates."
                                            )
                                        },
                                        onBack = { currentRoute = SentinelRoute.DASHBOARD }
                                    )
                                }
                                SentinelRoute.OBSERVATIONS -> {
                                    ObservationsModuleScreen(
                                        workspaceContext = workspaceContext,
                                        viewModel = ehsViewModel,
                                        actionRequest = activeActionRequest?.takeIf { it.route == SentinelRoute.OBSERVATIONS },
                                        onBack = { currentRoute = SentinelRoute.DASHBOARD }
                                    )
                                }
                                SentinelRoute.GOOD_PRACTICES -> {
                                    GoodPracticesModuleScreen(
                                        workspaceContext = workspaceContext,
                                        viewModel = ehsViewModel,
                                        actionRequest = activeActionRequest?.takeIf { it.route == SentinelRoute.GOOD_PRACTICES },
                                        onBack = { currentRoute = SentinelRoute.DASHBOARD }
                                    )
                                }
                                SentinelRoute.PERMITS_TBT_CHECKLIST -> {
                                    PermitsModuleScreen(
                                        workspaceContext = workspaceContext,
                                        viewModel = permitAndKyViewModel,
                                        actionRequest = activeActionRequest?.takeIf { it.route == SentinelRoute.PERMITS_TBT_CHECKLIST },
                                        onBack = { currentRoute = SentinelRoute.DASHBOARD }
                                    )
                                }
                                SentinelRoute.KY_SHEETS -> {
                                    KyModuleScreen(
                                        workspaceContext = workspaceContext,
                                        viewModel = permitAndKyViewModel,
                                        actionRequest = activeActionRequest?.takeIf { it.route == SentinelRoute.KY_SHEETS },
                                        onBack = { currentRoute = SentinelRoute.DASHBOARD }
                                    )
                                }
                                SentinelRoute.DAILY_MANPOWER -> {
                                    DailyOperationsScreen(
                                        viewModel = dailyOpsViewModel,
                                        currentUid = currentUid,
                                        isManager = workspaceContext.isManager,
                                        isSuperAdmin = isEffectiveSuperAdmin,
                                        initialTab = 0,
                                        actionRequest = activeActionRequest?.takeIf { it.route == SentinelRoute.DAILY_MANPOWER }
                                    )
                                }
                                SentinelRoute.DAILY_PERMITS -> {
                                    DailyOperationsScreen(
                                        viewModel = dailyOpsViewModel,
                                        currentUid = currentUid,
                                        isManager = workspaceContext.isManager,
                                        isSuperAdmin = isEffectiveSuperAdmin,
                                        initialTab = 1,
                                        actionRequest = activeActionRequest?.takeIf { it.route == SentinelRoute.DAILY_PERMITS }
                                    )
                                }
                                SentinelRoute.NEAR_MISS_CAPA -> {
                                    NearMissCapaScreen(
                                        viewModel = incidentViewModel,
                                        currentUid = currentUid,
                                        isManager = workspaceContext.isManager,
                                        initialTab = 0,
                                        actionRequest = activeActionRequest?.takeIf { it.route == SentinelRoute.NEAR_MISS_CAPA }
                                    )
                                }
                                SentinelRoute.FIRST_AID -> {
                                    FirstAidScreen(
                                        viewModel = incidentViewModel,
                                        currentUid = currentUid,
                                        isManager = workspaceContext.isManager,
                                        actionRequest = activeActionRequest?.takeIf { it.route == SentinelRoute.FIRST_AID }
                                    )
                                }
                                SentinelRoute.CERTIFICATES -> {
                                    CertificateManagementScreen(
                                        viewModel = certificateViewModel,
                                        currentUid = currentUid,
                                        isManager = workspaceContext.isManager,
                                        actionRequest = activeActionRequest?.takeIf { it.route == SentinelRoute.CERTIFICATES }
                                    )
                                }
                                SentinelRoute.SAFETY_LIBRARY -> {
                                    SafetyLibraryScreen(
                                        viewModel = safetyLibraryViewModel,
                                        isManager = workspaceContext.isManager,
                                        onBack = { currentRoute = SentinelRoute.DASHBOARD }
                                    )
                                }
                                SentinelRoute.HIRA_JSA_WMS -> {
                                    SiteReferenceDocumentsScreen(
                                        viewModel = siteReferenceViewModel,
                                        isManager = workspaceContext.isManager,
                                        openUploadTrigger = hiraUploadTrigger,
                                        onBack = { currentRoute = SentinelRoute.DASHBOARD }
                                    )
                                }
                                SentinelRoute.REPORTS -> {
                                    ReportsScreen(
                                        workspaceContext = workspaceContext,
                                        ehsViewModel = ehsViewModel,
                                        permitAndKyViewModel = permitAndKyViewModel,
                                        dailyOpsViewModel = dailyOpsViewModel,
                                        incidentViewModel = incidentViewModel,
                                        certificateViewModel = certificateViewModel,
                                        onOpenOverdueObservations = {
                                            dispatchAction(
                                                AssistantActionRequest(
                                                    route = SentinelRoute.OBSERVATIONS,
                                                    prefillText = "FILTER_OVERDUE"
                                                )
                                            )
                                        },
                                        onOpenExpiringCerts = {
                                            dispatchAction(
                                                AssistantActionRequest(
                                                    route = SentinelRoute.CERTIFICATES,
                                                    prefillText = "FILTER_ALERTS"
                                                )
                                            )
                                        },
                                        onBack = { currentRoute = SentinelRoute.DASHBOARD }
                                    )
                                }
                                SentinelRoute.EHS_TEAM_CONTACTS -> {
                                    EhsTeamContactsScreen(
                                        workspaceContext = workspaceContext,
                                        onEditMyDetails = { currentRoute = SentinelRoute.SITE_PROFILE },
                                        onBack = { currentRoute = SentinelRoute.DASHBOARD }
                                    )
                                }
                                SentinelRoute.TEAM_CONSOLE -> {
                                    ManagerTeamConsoleScreen(
                                        workspaceContext = workspaceContext,
                                        viewModel = workspaceViewModel,
                                        onBack = { currentRoute = SentinelRoute.DASHBOARD }
                                    )
                                }
                                SentinelRoute.SITE_PROFILE -> {
                                    SiteProfileScreen(
                                        workspaceContext = workspaceContext,
                                        viewModel = workspaceViewModel,
                                        appUpdateViewModel = appUpdateViewModel,
                                        isSuperAdmin = workspaceViewModel.isSuperAdmin,
                                        onTriggerUpdate = triggerAppUpdate,
                                        onBack = { currentRoute = SentinelRoute.DASHBOARD }
                                    )
                                }
                                SentinelRoute.PLATFORM_ADMIN_CONSOLE -> {
                                    PlatformSuperAdminConsoleScreen(
                                        viewModel = governanceViewModel,
                                        isPlatformSuperAdmin = isPlatformSuperAdmin,
                                        onRegisterKnownCompany = { cid ->
                                            tenantSwitcherViewModel.registerKnownCompanyId(cid)
                                        },
                                        onBack = { currentRoute = SentinelRoute.DASHBOARD }
                                    )
                                }
                                SentinelRoute.COMPANY_ADMIN_CONSOLE -> {
                                    CompanyAdminConsoleScreen(
                                        activeContext = activeTenantContext,
                                        viewModel = governanceViewModel,
                                        onBack = { currentRoute = SentinelRoute.DASHBOARD }
                                    )
                                }
                                SentinelRoute.AUDIT_AND_RECOVERY -> {
                                    AuditAndRecoveryHubScreen(
                                        activeContext = activeTenantContext,
                                        viewModel = governanceViewModel,
                                        onBack = { currentRoute = SentinelRoute.DASHBOARD }
                                    )
                                }
                        }
                    }
                }
            }
        }

        if (showTenantSwitcherSheet) {
            CompanySiteSwitcherSheet(
                activeContext = activeTenantContext,
                authorizedSites = authorizedSites,
                isPlatformSuperAdmin = isPlatformSuperAdmin,
                isBusy = switcherBusy,
                onSelectEntry = { entry ->
                    if (entry.isLegacyWorkspace) {
                        tenantSwitcherViewModel.selectLegacyWorkspace()
                    } else {
                        tenantSwitcherViewModel.selectMultiCompanySite(entry.companyId, entry.siteId)
                    }
                },
                onOpenJoinCompanySite = { showJoinCompanySiteDialog = true },
                onOpenPlatformAdminConsole = { currentRoute = SentinelRoute.PLATFORM_ADMIN_CONSOLE },
                onOpenCompanyAdminConsole = { currentRoute = SentinelRoute.COMPANY_ADMIN_CONSOLE },
                onOpenAuditAndRecovery = { currentRoute = SentinelRoute.AUDIT_AND_RECOVERY },
                onDismiss = { showTenantSwitcherSheet = false }
            )
        }

        if (showJoinCompanySiteDialog) {
            JoinCompanySiteDialog(
                state = inviteRedemptionState,
                onPreviewInvite = { first, second ->
                    tenantSwitcherViewModel.previewCompanyInvite(first, second)
                },
                onEnrollWithPreApproval = { cid, sid ->
                    tenantSwitcherViewModel.enrollWithPreApproval(cid, sid)
                },
                onReset = { tenantSwitcherViewModel.clearInviteState() },
                onDismiss = { showJoinCompanySiteDialog = false }
            )
        }

        if (showThemePickerDialog) {
            EhsThemePickerDialog(
                onDismiss = { showThemePickerDialog = false }
            )
        }

        if (showNotificationsSheet) {
            NotificationCenterSheet(
                notifications = liveNotifications,
                workspaceContext = workspaceContext,
                onDismiss = { showNotificationsSheet = false },
                onMarkAllRead = { notificationViewModel.markAllRead() },
                onClearFeed = {
                    notificationViewModel.clearFeed(workspaceContext.isManager)
                    showNotificationsSheet = false
                },
                onSelectNotification = { notif ->
                    showNotificationsSheet = false
                    notificationViewModel.markAllRead()
                    currentRoute = notif.moduleEnum.toSentinelRoute()
                }
            )
        }

        if (showBiometricSetupPrompt) {
            AlertDialog(
                onDismissRequest = {
                    BiometricLockManager.markSetupPromptShown(activity, currentUid)
                    showBiometricSetupPrompt = false
                },
                icon = {
                    Icon(
                        Icons.Filled.Fingerprint,
                        contentDescription = "Fingerprint App Lock",
                        tint = colors.emeraldHeader,
                        modifier = Modifier.size(32.dp)
                    )
                },
                title = { Text("Enable Fingerprint App Lock?", fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "Protect your site EHS records, permits, and inspection documents with quick Fingerprint, Face, or Device PIN unlock each time you open SENTRIX. You can change this anytime in Site Profile & Security."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            BiometricLockManager.markSetupPromptShown(activity, currentUid)
                            showBiometricSetupPrompt = false
                            BiometricLockManager.authenticate(
                                activity = activity,
                                title = "Enable Fingerprint Lock",
                                subtitle = "Verify your fingerprint to activate quick app lock",
                                onSuccess = {
                                    BiometricLockManager.setLockEnabled(activity, currentUid, true)
                                },
                                onError = { /* Keep disabled if user cancels */ }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                        modifier = Modifier.testTag("biometric_prompt_enable_button")
                    ) {
                        Text("Enable Lock")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            BiometricLockManager.markSetupPromptShown(activity, currentUid)
                            showBiometricSetupPrompt = false
                        },
                        modifier = Modifier.testTag("biometric_prompt_later_button")
                    ) {
                        Text("Maybe Later")
                    }
                }
            )
        }
        if (showDailyPpeDialog && !showBiometricSetupPrompt) {
            DailyHseTipAndPpeDialog(
                userName = workspaceContext.submittedByName,
                onConfirmPpeReady = {
                    DailyPpePrefs.markPromptHandledToday(context, currentUid, confirmed = true)
                    ppeConfirmedToday = true
                    showDailyPpeDialog = false
                    celebrationEvent = CelebrationEvent(
                        title = "Shift PPE Verified!",
                        subtitle = "Zero-harm readiness confirmed for today's shift."
                    )
                },
                onDismiss = {
                    DailyPpePrefs.markPromptHandledToday(context, currentUid, confirmed = false)
                    showDailyPpeDialog = false
                }
            )
        }

        HseCelebrationOverlay(
            event = celebrationEvent,
            onDismiss = { celebrationEvent = null }
        )

        if (appUpdateState.isMandatoryUpdate && !workspaceViewModel.isSuperAdmin) {
            MandatoryUpdateGateDialog(
                state = appUpdateState,
                onUpdateNow = triggerAppUpdate
            )
        }
    }
}

@Composable
private fun SentinelPipMiniHud(
    siteName: String,
    hubState: EhsDashboardHubState,
    openObservationsCount: Int,
    certValidPercent: Int,
    safeManHours: Long
) {
    val colors = SentinelColors.current
    val nf = remember { NumberFormat.getNumberInstance(Locale.US) }
    val compactHours = remember(safeManHours) {
        when {
            safeManHours >= 1_000_000L -> String.format(Locale.US, "%.1fM", safeManHours / 1_000_000.0)
            safeManHours >= 10_000L -> String.format(Locale.US, "%.1fk", safeManHours / 1_000.0)
            else -> nf.format(safeManHours)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.emeraldHeader)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("pip_mini_hud")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(id = hubState.expression.drawableRes),
                    contentDescription = "iCLEAN Green-Helmet EHS Assistant",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(1.5.dp, Color.White, CircleShape)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = siteName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = hubState.summaryPill,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PipStatPill(
                    label = "Open Obs",
                    value = openObservationsCount.toString(),
                    accent = if (openObservationsCount > 0) colors.openRed else colors.closedGreen,
                    modifier = Modifier.weight(1f)
                )
                PipStatPill(
                    label = "Certs",
                    value = "$certValidPercent%",
                    accent = if (certValidPercent >= 80) colors.closedGreen else colors.wipAmber,
                    modifier = Modifier.weight(1f)
                )
                PipStatPill(
                    label = "Safe Hrs",
                    value = compactHours,
                    accent = colors.emeraldHeader,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PipStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = Color.White.copy(alpha = 0.94f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF475569),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
