package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.media.PhotoProcessor
import com.example.data.notifications.EhsNotificationHelper
import com.example.data.notifications.NotificationActionType
import com.example.data.notifications.NotificationModuleKey
import com.example.data.notifications.WorkspaceNotificationRepository
import com.example.data.workspace.ManagerAccessRequest
import com.example.data.workspace.ManagerRequestStatus
import com.example.data.workspace.MemberStatus
import com.example.data.workspace.UserMembershipPointer
import com.example.data.workspace.UserProfile
import com.example.data.workspace.WorkspaceAccessPolicy
import com.example.data.workspace.WorkspaceContext
import com.example.data.workspace.WorkspaceInfo
import com.example.data.workspace.WorkspaceInvitePreview
import com.example.data.workspace.WorkspaceMember
import com.example.data.workspace.WorkspacePreApproval
import com.example.data.workspace.WorkspaceRepository
import com.example.data.workspace.WorkspaceRole
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface WorkspaceGateState {
    data object Loading : WorkspaceGateState
    data class NeedsProfileDetails(
        val existingProfile: UserProfile?,
        val defaultName: String,
        val defaultEmail: String,
        val defaultPhone: String
    ) : WorkspaceGateState

    data class NoWorkspace(
        val canCreateWorkspaceDirectly: Boolean,
        val ownManagerRequest: ManagerAccessRequest?
    ) : WorkspaceGateState

    data class PendingApproval(
        val workspace: WorkspaceInfo?,
        val member: WorkspaceMember?,
        val pointer: UserMembershipPointer
    ) : WorkspaceGateState

    data class Revoked(val workspaceName: String) : WorkspaceGateState
    data class NeedsProfilePhoto(val context: WorkspaceContext) : WorkspaceGateState
    data class Ready(val context: WorkspaceContext) : WorkspaceGateState
}

data class AccessApprovalAlert(
    val title: String,
    val message: String
)

private const val APPROVAL_ALERT_PREFS = "sentinel_access_approval_alerts"

@OptIn(ExperimentalCoroutinesApi::class)
class WorkspaceViewModel(
    application: Application,
    val currentUid: String,
    val currentEmail: String,
    val currentDisplayName: String,
    val currentPhoneNumber: String = ""
) : AndroidViewModel(application) {

    private val repository = WorkspaceRepository(application)
    private val notificationRepo = WorkspaceNotificationRepository(application)
    private val alertPrefs = application.getSharedPreferences(APPROVAL_ALERT_PREFS, Context.MODE_PRIVATE)

    val isSuperAdmin: Boolean = WorkspaceAccessPolicy.isSuperAdmin(currentEmail)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _invitePreview = MutableStateFlow<WorkspaceInvitePreview?>(null)
    val invitePreview: StateFlow<WorkspaceInvitePreview?> = _invitePreview.asStateFlow()

    private val _accessApprovalAlert = MutableStateFlow<AccessApprovalAlert?>(null)
    val accessApprovalAlert: StateFlow<AccessApprovalAlert?> = _accessApprovalAlert.asStateFlow()

    private var preApprovalAttempted = false
    private var profileLoaded = false
    private var lastObservedManagerStatus: ManagerRequestStatus? = null
    private var lastObservedMemberStatus: MemberStatus? = null

    val userProfile: StateFlow<UserProfile?> =
        repository.observeUserProfile(currentUid)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val ownManagerRequest: StateFlow<ManagerAccessRequest?> =
        repository.observeOwnManagerRequest(currentUid)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allManagerRequests: StateFlow<List<ManagerAccessRequest>> =
        repository.observeAllManagerRequests(isSuperAdmin)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val profileSentinelFlow = MutableStateFlow<Pair<Boolean, UserProfile?>>(false to null)

    init {
        viewModelScope.launch {
            repository.observeUserProfile(currentUid).collect { prof ->
                profileLoaded = true
                profileSentinelFlow.value = true to prof
            }
        }

        // Notify user immediately whenever their Manager Workspace Request is approved by Super-Admin
        viewModelScope.launch {
            ownManagerRequest.collect { req ->
                val status = req?.statusEnum
                if (req != null && status == ManagerRequestStatus.APPROVED) {
                    val key = "mgr_req_approved_${currentUid}_${req.updatedAt?.seconds ?: 0L}"
                    val transitionedLive = lastObservedManagerStatus == ManagerRequestStatus.PENDING
                    if (transitionedLive || !alertPrefs.getBoolean(key, false)) {
                        alertPrefs.edit().putBoolean(key, true).apply()
                        val title = "Manager Workspace Access Approved!"
                        val body = "Your Manager Workspace request for ${req.companyName} (${req.siteName}) was approved. You can now launch your site workspace."
                        EhsNotificationHelper.postAccessApprovedNotification(
                            context = getApplication(),
                            title = title,
                            body = body,
                            notificationId = 5201
                        )
                        _accessApprovalAlert.value = AccessApprovalAlert(title = title, message = body)
                    }
                }
                if (status != null) {
                    lastObservedManagerStatus = status
                }
            }
        }
    }

    val gateState: StateFlow<WorkspaceGateState> =
        combine(
            profileSentinelFlow,
            repository.observeUserMembership(currentUid)
        ) { (loaded, profile), pointer ->
            Triple(loaded, profile, pointer)
        }.flatMapLatest { (loaded, profile, pointer) ->
            if (!loaded) {
                flowOf<WorkspaceGateState>(WorkspaceGateState.Loading)
            } else if (profile == null || !profile.isComplete) {
                flowOf<WorkspaceGateState>(
                    WorkspaceGateState.NeedsProfileDetails(
                        existingProfile = profile,
                        defaultName = profile?.fullName?.ifBlank { currentDisplayName } ?: currentDisplayName,
                        defaultEmail = profile?.email?.ifBlank { currentEmail } ?: currentEmail,
                        defaultPhone = profile?.phoneNumber?.ifBlank { currentPhoneNumber } ?: currentPhoneNumber
                    )
                )
            } else if (pointer == null || pointer.workspaceId.isBlank()) {
                triggerAutoPreApprovalIfNeeded(profile)
                ownManagerRequest.flatMapLatest { req ->
                    val canCreate = isSuperAdmin || req?.statusEnum == ManagerRequestStatus.APPROVED
                    flowOf<WorkspaceGateState>(
                        WorkspaceGateState.NoWorkspace(
                            canCreateWorkspaceDirectly = canCreate,
                            ownManagerRequest = req
                        )
                    )
                }
            } else {
                combine(
                    repository.observeWorkspace(pointer.workspaceId),
                    repository.observeMember(pointer.workspaceId, currentUid),
                    repository.observeTeamMembers(pointer.workspaceId)
                ) { workspace, member, members ->
                    val effectiveStatus = member?.statusEnum ?: pointer.statusEnum
                    // Notify teammate immediately when their pending workspace join request gets approved
                    if (effectiveStatus == MemberStatus.APPROVED && workspace != null) {
                        val wasPendingLive = lastObservedMemberStatus == MemberStatus.PENDING
                        val notifiedKey = "ws_join_approved_${currentUid}_${workspace.id}"
                        if (wasPendingLive || (member != null && member.approvedByUid.isNotBlank() &&
                                member.approvedByUid != currentUid &&
                                !alertPrefs.getBoolean(notifiedKey, false))
                        ) {
                            alertPrefs.edit().putBoolean(notifiedKey, true).apply()
                            val title = "Site Access Approved!"
                            val body = "You have been approved to join ${workspace.companyName} (${workspace.siteName}). Welcome to the team!"
                            EhsNotificationHelper.postAccessApprovedNotification(
                                context = getApplication(),
                                title = title,
                                body = body,
                                notificationId = 5202
                            )
                            _accessApprovalAlert.value = AccessApprovalAlert(title = title, message = body)
                        }
                    }
                    lastObservedMemberStatus = effectiveStatus

                    // Auto-sync user's completed profile details into workspace member record
                    // so EHS Team Contacts always shows their live mobile number & role details
                    if (workspace != null && member != null && profile.isComplete) {
                        val needsSync = member.phoneNumber.trim() != profile.phoneNumber.trim() ||
                            member.designation.trim() != profile.designation.trim() ||
                            member.department.trim() != profile.department.trim() ||
                            member.employeeId.trim() != profile.employeeId.trim() ||
                            (profile.fullName.isNotBlank() && member.displayName.trim() != profile.fullName.trim())
                        if (needsSync) {
                            syncMemberContactDetailsIfNeeded(workspace.id, profile)
                        }
                    }

                    when {
                        effectiveStatus == MemberStatus.REVOKED -> {
                            WorkspaceGateState.Revoked(workspace?.companyName ?: "your site workspace")
                        }
                        effectiveStatus == MemberStatus.PENDING -> {
                            WorkspaceGateState.PendingApproval(workspace, member, pointer)
                        }
                        workspace == null || member == null -> {
                            WorkspaceGateState.Loading
                        }
                        !member.hasProfilePhoto -> {
                            WorkspaceGateState.NeedsProfilePhoto(
                                WorkspaceContext(
                                    workspace = workspace,
                                    currentMember = member,
                                    teamMembers = members
                                )
                            )
                        }
                        else -> {
                            WorkspaceGateState.Ready(
                                WorkspaceContext(
                                    workspace = workspace,
                                    currentMember = member,
                                    teamMembers = members
                                )
                            )
                        }
                    }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WorkspaceGateState.Loading)

    private var lastSyncedMemberProfileSignature: String? = null

    private fun syncMemberContactDetailsIfNeeded(workspaceId: String, profile: UserProfile) {
        val signature = "$workspaceId|${profile.fullName}|${profile.designation}|${profile.phoneNumber}|${profile.department}|${profile.employeeId}"
        if (lastSyncedMemberProfileSignature == signature) return
        lastSyncedMemberProfileSignature = signature
        viewModelScope.launch {
            repository.syncMemberContactDetails(
                workspaceId = workspaceId,
                uid = currentUid,
                profile = profile
            )
        }
    }

    val preApprovals: StateFlow<List<WorkspacePreApproval>> =
        gateState.flatMapLatest { state ->
            val ctx = when (state) {
                is WorkspaceGateState.Ready -> state.context
                is WorkspaceGateState.NeedsProfilePhoto -> state.context
                else -> null
            }
            if (ctx != null && ctx.isManager) {
                repository.observeWorkspacePreApprovals(ctx.workspaceId)
            } else {
                flowOf(emptyList())
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun triggerAutoPreApprovalIfNeeded(profile: UserProfile?) {
        if (preApprovalAttempted || currentEmail.isBlank()) return
        preApprovalAttempted = true
        viewModelScope.launch {
            val res = repository.checkAndApplyPreApproval(
                uid = currentUid,
                email = currentEmail,
                displayName = profile?.fullName?.ifBlank { currentDisplayName } ?: currentDisplayName,
                userProfile = profile
            )
            res.onSuccess { matched ->
                if (matched != null) {
                    _statusMessage.value = "Auto-approved into your site workspace via pre-approved roster."
                }
            }
        }
    }

    fun dismissAccessApprovalAlert() {
        _accessApprovalAlert.value = null
    }

    fun saveOwnProfileDetails(
        fullName: String,
        designation: String,
        phoneNumber: String,
        department: String,
        employeeId: String,
        activeWorkspaceId: String? = null
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repository.saveUserProfile(
                uid = currentUid,
                fullName = fullName,
                designation = designation,
                phoneNumber = phoneNumber,
                department = department,
                employeeId = employeeId,
                email = currentEmail,
                activeWorkspaceId = activeWorkspaceId
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Your profile details have been saved."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Could not save profile details."
            }
        }
    }

    fun clearMessages() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    fun clearInvitePreview() {
        _invitePreview.value = null
    }

    fun lookupInvite(code: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val result = repository.lookupInviteCode(code)
            _isBusy.value = false
            result.onSuccess { preview ->
                _invitePreview.value = preview
            }.onFailure { err ->
                _invitePreview.value = null
                _errorMessage.value = err.message ?: "Invalid Site Invite Code."
            }
        }
    }

    fun confirmJoinWorkspace(invite: WorkspaceInvitePreview) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val profile = userProfile.value
            val result = repository.requestJoinWorkspace(
                invite = invite,
                uid = currentUid,
                email = currentEmail,
                displayName = profile?.fullName?.ifBlank { currentDisplayName } ?: currentDisplayName,
                userProfile = profile
            )
            _isBusy.value = false
            result.onSuccess { autoApproved ->
                _invitePreview.value = null
                _statusMessage.value = if (autoApproved) {
                    "Welcome! Auto-approved into ${invite.companyName}."
                } else {
                    "Join request sent to ${invite.companyName}."
                }
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Could not submit join request."
            }
        }
    }

    fun toggleAutoApproveInvites(workspace: WorkspaceInfo, enabled: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repository.setAutoApproveInviteJoins(workspace, enabled)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = if (enabled) {
                    "Auto-approve ON: staff joining with code ${workspace.inviteCode} enter immediately."
                } else {
                    "Auto-approve OFF: new invite-code joins will wait for Manager approval."
                }
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Could not update auto-approve setting."
            }
        }
    }

    fun addPreApprovedEmail(
        workspaceId: String,
        email: String,
        displayName: String,
        assignedRole: WorkspaceRole = WorkspaceRole.OFFICER
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repository.upsertPreApproval(
                workspaceId = workspaceId,
                rawEmail = email,
                displayName = displayName,
                assignedRole = assignedRole,
                creatorUid = currentUid
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Added ${email.trim().lowercase()} for instant auto-entry."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Could not save pre-approved email."
            }
        }
    }

    fun removePreApprovedEmail(email: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repository.deletePreApproval(email)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Removed $email from pre-approved roster."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Could not remove pre-approved email."
            }
        }
    }

    fun cancelPendingRequest(workspaceId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.cancelPendingJoin(workspaceId, currentUid)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Join request withdrawn."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to withdraw request."
            }
        }
    }

    fun leaveRevokedWorkspace() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.clearRevokedPointer(currentUid)
            _isBusy.value = false
            result.onFailure { err ->
                _errorMessage.value = err.message ?: "Could not clear access status."
            }
        }
    }

    fun createManagerWorkspace(
        companyName: String,
        siteName: String,
        siteLocation: String,
        logoUri: Uri?
    ) {
        if (companyName.isBlank() || siteName.isBlank() || siteLocation.isBlank()) {
            _errorMessage.value = "Company Name, Site Name, and Site Location are required."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val logoB64 = if (logoUri != null) {
                PhotoProcessor.compressUriToBase64(
                    context = getApplication(),
                    uri = logoUri,
                    maxDimension = 512,
                    maxBase64Chars = 170_000
                ).getOrNull()?.base64
            } else {
                null
            }
            val profile = userProfile.value
            val res = repository.createWorkspace(
                ownerUid = currentUid,
                ownerEmail = currentEmail,
                ownerDisplayName = profile?.fullName?.ifBlank { currentDisplayName } ?: currentDisplayName,
                companyName = companyName,
                siteName = siteName,
                siteLocation = siteLocation,
                logoBase64 = logoB64,
                userProfile = profile
            )
            _isBusy.value = false
            res.onSuccess { ws ->
                _statusMessage.value = "Workspace created for ${ws.companyName}. Invite Code: ${ws.inviteCode}"
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to create workspace."
            }
        }
    }

    fun submitManagerAccessRequest(
        companyName: String,
        siteName: String,
        siteLocation: String,
        reason: String
    ) {
        if (companyName.isBlank() || siteName.isBlank() || siteLocation.isBlank()) {
            _errorMessage.value = "Enter company, site name, and location."
            return
        }
        val existing = ownManagerRequest.value
        val isResubmit = existing != null &&
            (existing.statusEnum == ManagerRequestStatus.DECLINED || existing.isExpiredAt())
        val profile = userProfile.value
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repository.submitManagerAccessRequest(
                uid = currentUid,
                email = currentEmail,
                phoneNumber = profile?.phoneNumber?.ifBlank { currentPhoneNumber } ?: currentPhoneNumber,
                displayName = profile?.fullName?.ifBlank { currentDisplayName } ?: currentDisplayName,
                companyName = companyName,
                siteName = siteName,
                siteLocation = siteLocation,
                reason = reason,
                isResubmission = isResubmit
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Manager workspace request submitted (valid for 24 hours). You will be notified upon approval."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Could not submit request."
            }
        }
    }

    fun reviewManagerAccessRequest(req: ManagerAccessRequest, approve: Boolean) {
        if (!isSuperAdmin) return
        if (approve && req.isExpiredAt()) {
            _errorMessage.value = "This request expired after 24 hours and cannot be approved. Ask ${req.displayName} to resubmit."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repository.reviewManagerAccessRequest(req.effectiveUid, approve, currentEmail)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = if (approve) {
                    "Approved ${req.displayName} — they will be notified immediately."
                } else {
                    "Request declined."
                }
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to update request."
            }
        }
    }

    fun deleteManagerAccessRequest(req: ManagerAccessRequest) {
        if (!isSuperAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repository.deleteManagerAccessRequest(req.effectiveUid)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Removed Manager Workspace request from ${req.displayName}."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to remove request."
            }
        }
    }

    fun uploadOwnProfilePhoto(workspaceId: String, photoUri: Uri, updatedDisplayName: String? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val encoded = PhotoProcessor.compressUriToBase64(
                context = getApplication(),
                uri = photoUri,
                maxDimension = 480,
                maxBase64Chars = 155_000
            )
            encoded.onFailure { err ->
                _isBusy.value = false
                _errorMessage.value = err.message ?: "Failed to process profile photo."
                return@launch
            }
            val b64 = encoded.getOrThrow().base64
            val res = repository.updateOwnProfilePhoto(workspaceId, currentUid, b64, updatedDisplayName)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Profile photo updated."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to save profile photo."
            }
        }
    }

    fun updateMemberRoleOrStatus(
        workspaceId: String,
        targetMember: WorkspaceMember,
        newRole: WorkspaceRole,
        newStatus: MemberStatus
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateMemberAccess(
                workspaceId = workspaceId,
                targetUid = targetMember.effectiveUid,
                role = newRole,
                status = newStatus,
                approverUid = currentUid
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = if (newStatus == MemberStatus.APPROVED) {
                    "Approved ${targetMember.displayName} — they will be notified immediately."
                } else {
                    "Updated ${targetMember.displayName} (${newStatus.displayLabel})."
                }
                notificationRepo.broadcast(
                    workspaceId = workspaceId,
                    actorUid = currentUid,
                    actorName = userProfile.value?.fullName?.ifBlank { currentDisplayName } ?: currentDisplayName.ifBlank { currentEmail },
                    moduleKey = NotificationModuleKey.WORKSPACE,
                    actionType = NotificationActionType.STATUS_CHANGED,
                    recordId = targetMember.effectiveUid,
                    recordTitle = targetMember.displayName,
                    summaryText = if (newStatus == MemberStatus.APPROVED) {
                        "Approved workspace access for ${targetMember.displayName}"
                    } else {
                        "Updated access status to ${newStatus.displayLabel}"
                    }
                )
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to update team member."
            }
        }
    }

    fun rotateSiteInviteCode(workspace: WorkspaceInfo) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.rotateInviteCode(workspace, currentUid)
            _isBusy.value = false
            res.onSuccess { newCode ->
                _statusMessage.value = "New Site Invite Code: $newCode"
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to rotate invite code."
            }
        }
    }

    fun updateSiteProfile(
        workspace: WorkspaceInfo,
        companyName: String,
        siteName: String,
        siteLocation: String,
        newLogoUri: Uri?,
        removeLogo: Boolean,
        openingManDays: Int = workspace.openingManDays,
        openingManHours: Long = workspace.openingManHours,
        openingWorkingDays: Int = workspace.openingWorkingDays,
        companyDisplayName: String = companyName
    ) {
        if (companyName.isBlank() || siteName.isBlank() || siteLocation.isBlank()) {
            _errorMessage.value = "Company Name, Site Name, and Site Location are required."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val finalLogo = when {
                removeLogo -> null
                newLogoUri != null -> {
                    val enc = PhotoProcessor.compressUriToBase64(
                        context = getApplication(),
                        uri = newLogoUri,
                        maxDimension = 512,
                        maxBase64Chars = 170_000
                    )
                    if (enc.isFailure) {
                        _isBusy.value = false
                        _errorMessage.value = enc.exceptionOrNull()?.message ?: "Could not process logo."
                        return@launch
                    }
                    enc.getOrThrow().base64
                }
                else -> workspace.logoBase64
            }
            val res = repository.updateWorkspaceProfile(
                workspace = workspace,
                companyName = companyName,
                siteName = siteName,
                siteLocation = siteLocation,
                logoBase64 = finalLogo,
                openingManDays = openingManDays,
                openingManHours = openingManHours,
                openingWorkingDays = openingWorkingDays,
                companyDisplayName = companyDisplayName
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Site profile updated."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Could not save site profile."
            }
        }
    }

    class Factory(
        private val application: Application,
        private val uid: String,
        private val email: String,
        private val displayName: String,
        private val phoneNumber: String = ""
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WorkspaceViewModel(application, uid, email, displayName, phoneNumber) as T
        }
    }
}
