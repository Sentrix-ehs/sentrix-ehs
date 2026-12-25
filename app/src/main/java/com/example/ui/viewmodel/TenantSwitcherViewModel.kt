package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.security.ActiveTenantContext
import com.example.data.security.AuthorizedSiteEntry
import com.example.data.security.CompanyInviteParser
import com.example.data.security.InviteRedemptionState
import com.example.data.security.MultiCompanyRepository
import com.example.data.security.PlatformRole
import com.example.data.security.TenantSelectionPrefs
import com.example.data.workspace.WorkspaceContext
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Dual-mode tenant context ViewModel managing seamless switching between existing legacy
 * workspaces and Phase 2+ multi-company sites without modifying or migrating legacy records.
 */
class TenantSwitcherViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = MultiCompanyRepository(application)
    private val prefs = TenantSelectionPrefs(application)

    private val _isPlatformSuperAdmin = MutableStateFlow(false)
    val isPlatformSuperAdmin: StateFlow<Boolean> = _isPlatformSuperAdmin.asStateFlow()

    private val _activeContext = MutableStateFlow<ActiveTenantContext?>(null)
    val activeContext: StateFlow<ActiveTenantContext?> = _activeContext.asStateFlow()

    private val _authorizedSites = MutableStateFlow<List<AuthorizedSiteEntry>>(emptyList())
    val authorizedSites: StateFlow<List<AuthorizedSiteEntry>> = _authorizedSites.asStateFlow()

    private val _inviteRedemptionState = MutableStateFlow<InviteRedemptionState>(InviteRedemptionState.Idle)
    val inviteRedemptionState: StateFlow<InviteRedemptionState> = _inviteRedemptionState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var boundLegacyContext: WorkspaceContext? = null
    private var lastSyncedUid: String? = null
    private val knownCompanyIds = linkedSetOf<String>()
    private val verifiedMultiCompanyEntries = linkedMapOf<String, AuthorizedSiteEntry>()

    /**
     * Checks global Platform Super Admin status for the signed-in user and restores their
     * previously selected multi-company site (if still authorized).
     */
    fun syncSignedInUser(uid: String, email: String) {
        if (uid.isBlank()) {
            resetSession()
            return
        }
        val uidChanged = lastSyncedUid != uid
        lastSyncedUid = uid
        viewModelScope.launch {
            val isPlatformAdmin = repo.isPlatformSuperAdmin(uid, email)
            _isPlatformSuperAdmin.value = isPlatformAdmin

            if (uidChanged) {
                verifiedMultiCompanyEntries.clear()
                knownCompanyIds.clear()
                val saved = prefs.load(uid)
                if (saved != null &&
                    saved.mode == TenantSelectionPrefs.MODE_MULTI_COMPANY &&
                    saved.companyId.isNotBlank() &&
                    saved.siteId.isNotBlank()
                ) {
                    knownCompanyIds.add(saved.companyId)
                    restoreSavedMultiCompanySite(uid, saved.companyId, saved.siteId)
                }
            }
            refreshAuthorizedSites(uid)
        }
    }

    /**
     * Binds the active legacy [WorkspaceContext] so dual-mode switching always preserves
     * instant access to the user's legacy single-site workspace.
     */
    fun bindLegacyWorkspace(workspaceContext: WorkspaceContext?) {
        boundLegacyContext = workspaceContext
        val current = _activeContext.value
        if (workspaceContext != null) {
            if (current == null || current is ActiveTenantContext.LegacyWorkspaceMode) {
                _activeContext.value = ActiveTenantContext.LegacyWorkspaceMode(workspaceContext)
            }
        } else if (current is ActiveTenantContext.LegacyWorkspaceMode) {
            _activeContext.value = null
        }
        rebuildAuthorizedSitesList()
    }

    fun selectLegacyWorkspace() {
        val legacy = boundLegacyContext ?: return
        val uid = Firebase.auth.currentUser?.uid.orEmpty()
        if (uid.isNotBlank()) {
            prefs.saveLegacy(uid)
        }
        _activeContext.value = ActiveTenantContext.LegacyWorkspaceMode(legacy)
        _statusMessage.value = "Switched to legacy site workspace: ${legacy.workspace.siteName}"
        rebuildAuthorizedSitesList()
    }

    fun selectMultiCompanySite(companyId: String, siteId: String) {
        val uid = Firebase.auth.currentUser?.uid.orEmpty()
        if (uid.isBlank() || companyId.isBlank() || siteId.isBlank()) {
            _errorMessage.value = "Sign in to switch company sites."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val result = repo.loadMultiCompanySiteContext(uid, companyId, siteId)
            _isBusy.value = false
            result.onSuccess { mode ->
                knownCompanyIds.add(companyId)
                prefs.saveMultiCompanySite(uid, companyId, siteId)
                val entry = mode.toAuthorizedEntry()
                verifiedMultiCompanyEntries[entry.compositeKey] = entry
                _activeContext.value = mode
                _statusMessage.value = "Active site: ${mode.displayCompanyName} · ${mode.displaySiteName}"
                rebuildAuthorizedSitesList()
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to open company site."
                fallbackToLegacyIfAvailable()
            }
        }
    }

    fun registerKnownCompanyId(companyId: String) {
        val clean = companyId.trim()
        if (clean.isBlank()) return
        knownCompanyIds.add(clean)
        val uid = Firebase.auth.currentUser?.uid.orEmpty()
        if (uid.isNotBlank()) {
            viewModelScope.launch { refreshAuthorizedSites(uid) }
        }
    }

    fun previewCompanyInvite(combinedOrCompanyId: String, explicitToken: String = "") {
        val parsed = CompanyInviteParser.parseCombinedOrSeparate(combinedOrCompanyId, explicitToken)
        if (parsed == null) {
            _inviteRedemptionState.value = InviteRedemptionState.Error(
                "Enter a valid Company ID and 16–64 character invite token (or paste companyId:token)."
            )
            return
        }
        viewModelScope.launch {
            _inviteRedemptionState.value = InviteRedemptionState.Validating
            val preview = repo.previewSiteInvite(parsed.companyId, parsed.token)
            preview.onSuccess { invite ->
                knownCompanyIds.add(invite.companyId)
                _inviteRedemptionState.value = InviteRedemptionState.PreviewReady(
                    invite = invite,
                    companyName = invite.companyId,
                    siteName = invite.siteId
                )
            }.onFailure { err ->
                _inviteRedemptionState.value = InviteRedemptionState.Error(
                    err.message ?: "Could not verify invite token."
                )
            }
        }
    }

    fun enrollWithPreApproval(companyId: String, siteId: String) {
        val user = Firebase.auth.currentUser
        val uid = user?.uid.orEmpty()
        val email = user?.email.orEmpty()
        val displayName = user?.displayName.orEmpty().ifBlank { email.substringBefore("@") }
        if (uid.isBlank() || email.isBlank()) {
            _inviteRedemptionState.value = InviteRedemptionState.Error("Please sign in with Google first.")
            return
        }
        viewModelScope.launch {
            _inviteRedemptionState.value = InviteRedemptionState.Submitting
            val enrollResult = repo.enrollViaVerifiedPreApproval(
                companyId = companyId,
                siteId = siteId,
                email = email,
                displayName = displayName
            )
            enrollResult.onSuccess { member ->
                knownCompanyIds.add(companyId)
                prefs.saveMultiCompanySite(uid, companyId, siteId)
                val ctxResult = repo.loadMultiCompanySiteContext(uid, companyId, siteId)
                ctxResult.onSuccess { mode ->
                    val entry = mode.toAuthorizedEntry()
                    verifiedMultiCompanyEntries[entry.compositeKey] = entry
                    _activeContext.value = mode
                    rebuildAuthorizedSitesList()
                }
                _inviteRedemptionState.value = InviteRedemptionState.Success(
                    message = "Joined site as ${member.roleEnum.displayLabel}.",
                    companyId = companyId,
                    siteId = siteId
                )
                refreshAuthorizedSites(uid)
            }.onFailure { err ->
                _inviteRedemptionState.value = InviteRedemptionState.Error(
                    err.message ?: "Enrollment could not be completed."
                )
            }
        }
    }

    fun clearInviteState() {
        _inviteRedemptionState.value = InviteRedemptionState.Idle
    }

    fun clearMessages() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    fun resetSession() {
        lastSyncedUid = null
        boundLegacyContext = null
        knownCompanyIds.clear()
        verifiedMultiCompanyEntries.clear()
        _isPlatformSuperAdmin.value = false
        _activeContext.value = null
        _authorizedSites.value = emptyList()
        _inviteRedemptionState.value = InviteRedemptionState.Idle
        _statusMessage.value = null
        _errorMessage.value = null
    }

    private suspend fun restoreSavedMultiCompanySite(uid: String, companyId: String, siteId: String) {
        val result = repo.loadMultiCompanySiteContext(uid, companyId, siteId)
        result.onSuccess { mode ->
            val entry = mode.toAuthorizedEntry()
            verifiedMultiCompanyEntries[entry.compositeKey] = entry
            _activeContext.value = mode
            rebuildAuthorizedSitesList()
        }.onFailure {
            // Live Firestore membership is no longer valid — gracefully clear stale selection.
            prefs.clear(uid)
            fallbackToLegacyIfAvailable()
        }
    }

    private suspend fun refreshAuthorizedSites(uid: String) {
        if (knownCompanyIds.isNotEmpty()) {
            val loaded = repo.loadSitesForKnownCompanies(uid, knownCompanyIds.toSet())
            loaded.forEach { entry ->
                verifiedMultiCompanyEntries[entry.compositeKey] = entry
            }
        }
        rebuildAuthorizedSitesList()
    }

    private fun fallbackToLegacyIfAvailable() {
        val legacy = boundLegacyContext
        if (legacy != null) {
            _activeContext.value = ActiveTenantContext.LegacyWorkspaceMode(legacy)
        }
    }

    private fun rebuildAuthorizedSitesList() {
        val combined = mutableListOf<AuthorizedSiteEntry>()
        boundLegacyContext?.let { ctx ->
            combined.add(
                AuthorizedSiteEntry(
                    isLegacyWorkspace = true,
                    companyId = ctx.workspace.id,
                    companyName = ctx.workspace.companyName.ifBlank { "Legacy Workspace" },
                    companyStatus = "ACTIVE",
                    siteId = ctx.workspace.id,
                    siteName = ctx.workspace.siteName,
                    siteLocation = ctx.workspace.siteLocation,
                    role = when (ctx.currentRole) {
                        com.example.data.workspace.WorkspaceRole.MANAGER -> PlatformRole.EHS_MANAGER
                        com.example.data.workspace.WorkspaceRole.OFFICER,
                        com.example.data.workspace.WorkspaceRole.FIRST_AIDER -> PlatformRole.SAFETY_OFFICER
                        com.example.data.workspace.WorkspaceRole.SUPERUSER -> PlatformRole.EHS_MANAGER
                    },
                    legacyRoleLabel = ctx.currentRole.displayLabel,
                    hasFirstAidCapability = ctx.currentRole == com.example.data.workspace.WorkspaceRole.FIRST_AIDER
                )
            )
        }
        combined.addAll(
            verifiedMultiCompanyEntries.values.sortedWith(
                compareBy<AuthorizedSiteEntry> { it.companyName.lowercase() }
                    .thenBy { it.siteName.lowercase() }
            )
        )
        _authorizedSites.value = combined.distinctBy { it.compositeKey }
    }

    private fun ActiveTenantContext.MultiCompanySiteMode.toAuthorizedEntry(): AuthorizedSiteEntry =
        AuthorizedSiteEntry(
            isLegacyWorkspace = false,
            companyId = company.id,
            companyName = displayCompanyName,
            companyStatus = company.status,
            siteId = site.id,
            siteName = site.siteName,
            siteLocation = site.siteLocation,
            role = role,
            hasFirstAidCapability = hasFirstAidCapability
        )
}
