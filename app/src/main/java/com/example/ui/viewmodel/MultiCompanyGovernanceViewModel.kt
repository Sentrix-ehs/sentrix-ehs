package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.security.AuditActionType
import com.example.data.security.AuditLogEntry
import com.example.data.security.CompanyAdminAssignment
import com.example.data.security.CompanyInvitationToken
import com.example.data.security.CompanyPreApprovalRecord
import com.example.data.security.CompanyProfile
import com.example.data.security.CompanySiteProfile
import com.example.data.security.EhsCollectionSpec
import com.example.data.security.MultiCompanyRepository
import com.example.data.security.PlatformRole
import com.example.data.security.SiteMemberRecord
import com.example.data.security.SoftDeletedEhsRecord
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Governance ViewModel powering:
 * 1. Platform Super Admin Console (global tenant provisioning & Company Admin assignment)
 * 2. Company Admin Console (own-company profile, sites, high-entropy invites, pre-approvals, site members & viewers)
 * 3. Soft-Delete Recovery & Immutable Audit Log Viewer
 */
class MultiCompanyGovernanceViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = MultiCompanyRepository(application)

    // ===== COMMON FEEDBACK =====
    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    // ===== PLATFORM SUPER ADMIN STATE =====
    private val _allCompanies = MutableStateFlow<List<CompanyProfile>>(emptyList())
    val allCompanies: StateFlow<List<CompanyProfile>> = _allCompanies.asStateFlow()

    private val _selectedPlatformCompanyId = MutableStateFlow("")
    val selectedPlatformCompanyId: StateFlow<String> = _selectedPlatformCompanyId.asStateFlow()

    private val _selectedPlatformCompanyAdmins = MutableStateFlow<List<CompanyAdminAssignment>>(emptyList())
    val selectedPlatformCompanyAdmins: StateFlow<List<CompanyAdminAssignment>> =
        _selectedPlatformCompanyAdmins.asStateFlow()

    // ===== COMPANY ADMIN STATE =====
    private val _managedCompanyId = MutableStateFlow("")
    val managedCompanyId: StateFlow<String> = _managedCompanyId.asStateFlow()

    private val _companySites = MutableStateFlow<List<CompanySiteProfile>>(emptyList())
    val companySites: StateFlow<List<CompanySiteProfile>> = _companySites.asStateFlow()

    private val _companyInvites = MutableStateFlow<List<CompanyInvitationToken>>(emptyList())
    val companyInvites: StateFlow<List<CompanyInvitationToken>> = _companyInvites.asStateFlow()

    private val _companyPreApprovals = MutableStateFlow<List<CompanyPreApprovalRecord>>(emptyList())
    val companyPreApprovals: StateFlow<List<CompanyPreApprovalRecord>> = _companyPreApprovals.asStateFlow()

    private val _companyAdminAndViewerRoster = MutableStateFlow<List<CompanyAdminAssignment>>(emptyList())
    val companyAdminAndViewerRoster: StateFlow<List<CompanyAdminAssignment>> =
        _companyAdminAndViewerRoster.asStateFlow()

    private val _selectedSiteIdForMembers = MutableStateFlow("")
    val selectedSiteIdForMembers: StateFlow<String> = _selectedSiteIdForMembers.asStateFlow()

    private val _siteMembers = MutableStateFlow<List<SiteMemberRecord>>(emptyList())
    val siteMembers: StateFlow<List<SiteMemberRecord>> = _siteMembers.asStateFlow()

    // ===== SOFT-DELETE RECOVERY & AUDIT LOG STATE =====
    private val _selectedCollection = MutableStateFlow(EhsCollectionSpec.OBSERVATIONS)
    val selectedCollection: StateFlow<EhsCollectionSpec> = _selectedCollection.asStateFlow()

    private val _softDeletedRecords = MutableStateFlow<List<SoftDeletedEhsRecord>>(emptyList())
    val softDeletedRecords: StateFlow<List<SoftDeletedEhsRecord>> = _softDeletedRecords.asStateFlow()

    private val _auditScopeCompany = MutableStateFlow(false)
    val auditScopeCompany: StateFlow<Boolean> = _auditScopeCompany.asStateFlow()

    private val _auditActionFilter = MutableStateFlow<AuditActionType?>(null)
    val auditActionFilter: StateFlow<AuditActionType?> = _auditActionFilter.asStateFlow()

    private val _auditSearchQuery = MutableStateFlow("")
    val auditSearchQuery: StateFlow<String> = _auditSearchQuery.asStateFlow()

    private val _siteAuditLogs = MutableStateFlow<List<AuditLogEntry>>(emptyList())
    private val _companyAuditLogs = MutableStateFlow<List<AuditLogEntry>>(emptyList())

    val filteredAuditLogs: StateFlow<List<AuditLogEntry>> = combine(
        _auditScopeCompany,
        _siteAuditLogs,
        _companyAuditLogs,
        _auditActionFilter,
        _auditSearchQuery
    ) { isCompanyScope, siteLogs, companyLogs, actionFilter, query ->
        val source = if (isCompanyScope) companyLogs else siteLogs
        val q = query.trim().lowercase()
        source.filter { entry ->
            val matchesAction = actionFilter == null || entry.actionEnum == actionFilter
            val matchesQuery = q.isBlank() ||
                entry.actorEmail.lowercase().contains(q) ||
                entry.actorUid.lowercase().contains(q) ||
                entry.recordId.lowercase().contains(q) ||
                entry.entityType.lowercase().contains(q) ||
                entry.reason.lowercase().contains(q)
            matchesAction && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    // Active listener jobs
    private var platformCompaniesJob: Job? = null
    private var platformAdminsJob: Job? = null
    private var companySitesJob: Job? = null
    private var companyInvitesJob: Job? = null
    private var companyPreApprovalsJob: Job? = null
    private var companyRosterJob: Job? = null
    private var siteMembersJob: Job? = null
    private var softDeletedJob: Job? = null
    private var siteAuditJob: Job? = null
    private var companyAuditJob: Job? = null

    private var activeRecoveryCompanyId: String = ""
    private var activeRecoverySiteId: String = ""

    // ===== PLATFORM SUPER ADMIN ACTIONS =====

    fun startObservingPlatformConsole() {
        if (platformCompaniesJob?.isActive == true) return
        platformCompaniesJob = viewModelScope.launch {
            repo.observeAllCompanies().collect { list ->
                _allCompanies.value = list
                if (_selectedPlatformCompanyId.value.isBlank() && list.isNotEmpty()) {
                    selectPlatformCompany(list.first().id)
                }
            }
        }
    }

    fun selectPlatformCompany(companyId: String) {
        if (_selectedPlatformCompanyId.value == companyId && platformAdminsJob?.isActive == true) return
        _selectedPlatformCompanyId.value = companyId
        platformAdminsJob?.cancel()
        if (companyId.isBlank()) {
            _selectedPlatformCompanyAdmins.value = emptyList()
            return
        }
        platformAdminsJob = viewModelScope.launch {
            repo.observeCompanyAdmins(companyId).collect { _selectedPlatformCompanyAdmins.value = it }
        }
    }

    fun registerCompany(companyName: String, displayName: String, industry: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repo.createCompany(companyName, displayName, industry)
            _isBusy.value = false
            res.onSuccess { created ->
                _statusMessage.value = "Registered company \"${created.displayName}\" (${created.id})."
                selectPlatformCompany(created.id)
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to register company."
            }
        }
    }

    fun toggleCompanyStatus(company: CompanyProfile) {
        val nextStatus = if (company.status == "ACTIVE") "SUSPENDED" else "ACTIVE"
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repo.updateCompanyStatus(company.id, nextStatus)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Updated ${company.displayName} status to $nextStatus."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to update company status."
            }
        }
    }

    fun assignCompanyAdmin(companyId: String, targetUid: String, email: String, displayName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repo.assignCompanyAdmin(companyId, targetUid, email, displayName)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Assigned Company Admin privileges to $email."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to assign Company Admin."
            }
        }
    }

    fun updateCompanyAdminStatus(companyId: String, targetUid: String, newStatus: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repo.updateCompanyAdminStatus(companyId, targetUid, newStatus)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Updated assignment status to $newStatus."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to update admin assignment."
            }
        }
    }

    // ===== COMPANY ADMIN ACTIONS =====

    fun bindCompanyAdminConsole(companyId: String, initialSiteId: String = "") {
        if (_managedCompanyId.value == companyId && companySitesJob?.isActive == true) {
            if (initialSiteId.isNotBlank() && _selectedSiteIdForMembers.value.isBlank()) {
                selectSiteForMembers(initialSiteId)
            }
            return
        }
        _managedCompanyId.value = companyId
        companySitesJob?.cancel()
        companyInvitesJob?.cancel()
        companyPreApprovalsJob?.cancel()
        companyRosterJob?.cancel()
        siteMembersJob?.cancel()

        if (companyId.isBlank()) {
            _companySites.value = emptyList()
            _companyInvites.value = emptyList()
            _companyPreApprovals.value = emptyList()
            _companyAdminAndViewerRoster.value = emptyList()
            _siteMembers.value = emptyList()
            return
        }

        companySitesJob = viewModelScope.launch {
            repo.observeCompanySites(companyId).collect { sites ->
                _companySites.value = sites
                if (_selectedSiteIdForMembers.value.isBlank()) {
                    val target = initialSiteId.takeIf { it.isNotBlank() } ?: sites.firstOrNull()?.id.orEmpty()
                    if (target.isNotBlank()) selectSiteForMembers(target)
                }
            }
        }
        companyInvitesJob = viewModelScope.launch {
            repo.observeCompanyInvites(companyId).collect { _companyInvites.value = it }
        }
        companyPreApprovalsJob = viewModelScope.launch {
            repo.observeCompanyPreApprovals(companyId).collect { _companyPreApprovals.value = it }
        }
        companyRosterJob = viewModelScope.launch {
            repo.observeCompanyAdmins(companyId).collect { _companyAdminAndViewerRoster.value = it }
        }
    }

    fun selectSiteForMembers(siteId: String) {
        val companyId = _managedCompanyId.value
        if (companyId.isBlank() || siteId.isBlank()) return
        if (_selectedSiteIdForMembers.value == siteId && siteMembersJob?.isActive == true) return
        _selectedSiteIdForMembers.value = siteId
        siteMembersJob?.cancel()
        siteMembersJob = viewModelScope.launch {
            repo.observeSiteMembers(companyId, siteId).collect { _siteMembers.value = it }
        }
    }

    fun updateCompanyProfile(
        companyId: String,
        previousName: String,
        companyName: String,
        displayName: String,
        industry: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repo.updateOwnCompanyProfile(companyId, previousName, companyName, displayName, industry)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Saved company profile."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to update company profile."
            }
        }
    }

    fun createSite(companyId: String, siteName: String, siteLocation: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repo.createCompanySite(companyId, siteName, siteLocation)
            _isBusy.value = false
            res.onSuccess { created ->
                _statusMessage.value = "Created site \"${created.siteName}\"."
                selectSiteForMembers(created.id)
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to create site."
            }
        }
    }

    fun generateSiteInvite(
        companyId: String,
        siteId: String,
        assignedRole: PlatformRole,
        expiryHours: Int,
        maxUses: Int
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repo.createSiteInvite(companyId, siteId, assignedRole, expiryHours, maxUses)
            _isBusy.value = false
            res.onSuccess { invite ->
                _statusMessage.value = "Generated expiring invite for ${assignedRole.displayLabel}: ${invite.token.take(8)}…"
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to create site invite."
            }
        }
    }

    fun revokeSiteInvite(companyId: String, token: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repo.revokeSiteInvite(companyId, token)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Invite token revoked."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to revoke invite token."
            }
        }
    }

    fun savePreApproval(
        companyId: String,
        siteId: String,
        email: String,
        displayName: String,
        assignedRole: PlatformRole
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repo.upsertCompanyPreApproval(companyId, siteId, email, displayName, assignedRole)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Pre-approved $email as ${assignedRole.displayLabel}."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to save pre-approval."
            }
        }
    }

    fun saveSiteMember(
        companyId: String,
        siteId: String,
        targetUid: String,
        email: String,
        displayName: String,
        role: PlatformRole,
        canLogFirstAid: Boolean,
        status: String = "APPROVED",
        actorRole: PlatformRole = PlatformRole.COMPANY_ADMIN
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repo.upsertSiteMember(
                companyId = companyId,
                siteId = siteId,
                targetUid = targetUid,
                email = email,
                displayName = displayName,
                role = role,
                canLogFirstAid = canLogFirstAid,
                status = status,
                actorRole = actorRole
            )
            _isBusy.value = false
            res.onSuccess {
                val firstAidTag = if (canLogFirstAid && role != PlatformRole.VIEWER) " (First Aider)" else ""
                _statusMessage.value = "Updated $email to ${role.displayLabel}$firstAidTag."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to update site member."
            }
        }
    }

    fun assignCompanyViewer(companyId: String, targetUid: String, email: String, displayName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repo.assignCompanyViewer(companyId, targetUid, email, displayName)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Granted company-level Viewer access to $email."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to assign company Viewer."
            }
        }
    }

    // ===== SOFT-DELETE RECOVERY & AUDIT VIEWER ACTIONS =====

    fun bindAuditAndRecoveryHub(companyId: String, siteId: String, canReadCompanyAudit: Boolean) {
        val changed = activeRecoveryCompanyId != companyId || activeRecoverySiteId != siteId
        activeRecoveryCompanyId = companyId
        activeRecoverySiteId = siteId
        if (!canReadCompanyAudit && _auditScopeCompany.value) {
            _auditScopeCompany.value = false
        }
        if (changed || softDeletedJob?.isActive != true) {
            observeSoftDeletedForSelection()
        }
        if (changed || siteAuditJob?.isActive != true) {
            siteAuditJob?.cancel()
            siteAuditJob = viewModelScope.launch {
                repo.observeSiteAuditLogs(companyId, siteId).collect { _siteAuditLogs.value = it }
            }
        }
        if (canReadCompanyAudit && (changed || companyAuditJob?.isActive != true)) {
            companyAuditJob?.cancel()
            companyAuditJob = viewModelScope.launch {
                repo.observeCompanyAuditLogs(companyId).collect { _companyAuditLogs.value = it }
            }
        } else if (!canReadCompanyAudit) {
            companyAuditJob?.cancel()
            _companyAuditLogs.value = emptyList()
        }
    }

    fun selectCollectionForRecovery(spec: EhsCollectionSpec) {
        if (_selectedCollection.value == spec) return
        _selectedCollection.value = spec
        observeSoftDeletedForSelection()
    }

    fun setAuditScopeCompany(isCompanyScope: Boolean) {
        _auditScopeCompany.value = isCompanyScope
    }

    fun setAuditActionFilter(action: AuditActionType?) {
        _auditActionFilter.value = action
    }

    fun setAuditSearchQuery(query: String) {
        _auditSearchQuery.value = query
    }

    fun restoreSoftDeletedRecord(
        record: SoftDeletedEhsRecord,
        actorRole: PlatformRole,
        restoreReason: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repo.restoreSiteRecord(
                companyId = record.companyId,
                siteId = record.siteId,
                collectionName = record.collectionName,
                recordId = record.id,
                actorRole = actorRole,
                restoreReason = restoreReason,
                previousSnapshotJson = record.rawSnapshotJson
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Restored \"${record.titleSummary}\" with audit log entry."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to restore record."
            }
        }
    }

    fun clearMessages() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    private fun observeSoftDeletedForSelection() {
        softDeletedJob?.cancel()
        if (activeRecoveryCompanyId.isBlank() || activeRecoverySiteId.isBlank()) {
            _softDeletedRecords.value = emptyList()
            return
        }
        val spec = _selectedCollection.value
        softDeletedJob = viewModelScope.launch {
            repo.observeSoftDeletedRecords(
                companyId = activeRecoveryCompanyId,
                siteId = activeRecoverySiteId,
                collectionName = spec.collectionName
            ).collect { _softDeletedRecords.value = it }
        }
    }
}
