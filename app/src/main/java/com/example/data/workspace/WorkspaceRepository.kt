package com.example.data.workspace

import android.content.Context
import com.example.data.firestore.FirestoreInstanceProvider
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

class WorkspaceRepository(context: Context) {

    private val db: FirebaseFirestore = FirestoreInstanceProvider.get(context)
    private val workspacesCol = db.collection("workspaces")
    private val invitesCol = db.collection("workspaceInvites")
    private val pointersCol = db.collection("userMemberships")
    private val managerRequestsCol = db.collection("managerAccessRequests")
    private val preApprovalsCol = db.collection("workspacePreApprovals")
    private val userProfilesCol = db.collection("userProfiles")

    /**
     * Server-confirmed listener for the signed-in user's workspace pointer.
     * Suppresses premature empty cache-only snapshots on fresh logins so returning members
     * are never wrongly bounced to Onboarding while the first server sync is in flight.
     */
    fun observeUserMembership(uid: String): Flow<UserMembershipPointer?> = callbackFlow {
        if (uid.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        var emittedInitial = false
        val reg: ListenerRegistration = pointersCol.document(uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, "userMemberships/$uid")
                    trySend(null)
                    return@addSnapshotListener
                }
                if (snap == null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                if (!snap.exists() && snap.metadata.isFromCache && !emittedInitial) {
                    return@addSnapshotListener
                }
                emittedInitial = true
                val pointer = if (snap.exists()) {
                    snap.toObject(
                        UserMembershipPointer::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.copy(id = snap.id)
                } else {
                    null
                }
                trySend(pointer)
            }
        awaitClose { reg.remove() }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = callbackFlow {
        if (uid.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        var emittedInitial = false
        val reg: ListenerRegistration = userProfilesCol.document(uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, "userProfiles/$uid")
                    trySend(null)
                    return@addSnapshotListener
                }
                if (snap == null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                if (!snap.exists() && snap.metadata.isFromCache && !emittedInitial) {
                    return@addSnapshotListener
                }
                emittedInitial = true
                val profile = if (snap.exists()) {
                    snap.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.copy(id = snap.id)
                } else {
                    null
                }
                trySend(profile)
            }
        awaitClose { reg.remove() }
    }

    suspend fun saveUserProfile(
        uid: String,
        fullName: String,
        designation: String,
        phoneNumber: String,
        department: String,
        employeeId: String,
        email: String,
        activeWorkspaceId: String? = null
    ): Result<Unit> {
        val cleanName = fullName.trim().take(150)
        val cleanDesignation = designation.trim().take(120)
        val cleanPhone = phoneNumber.trim().take(32)
        val cleanDept = department.trim().take(150)
        val cleanEmpId = employeeId.trim().take(64)
        val cleanEmail = email.trim().take(200)
        if (cleanName.isBlank() || cleanDesignation.isBlank() || cleanPhone.length < 6 ||
            cleanDept.isBlank() || cleanEmpId.isBlank()
        ) {
            return Result.failure(IllegalArgumentException("Please fill in all required profile details."))
        }
        return try {
            val docRef = userProfilesCol.document(uid)
            val existing = runCatching { docRef.get(Source.DEFAULT).await() }.getOrNull()
            if (existing != null && existing.exists()) {
                docRef.update(
                    mapOf(
                        "fullName" to cleanName,
                        "designation" to cleanDesignation,
                        "phoneNumber" to cleanPhone,
                        "department" to cleanDept,
                        "employeeId" to cleanEmpId,
                        "email" to cleanEmail,
                        "profileCompleted" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    hashMapOf<String, Any>(
                        "uid" to uid,
                        "fullName" to cleanName,
                        "designation" to cleanDesignation,
                        "phoneNumber" to cleanPhone,
                        "department" to cleanDept,
                        "employeeId" to cleanEmpId,
                        "email" to cleanEmail,
                        "profileCompleted" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val resolvedWorkspaceId = activeWorkspaceId?.takeIf { it.isNotBlank() }
                ?: runCatching {
                    pointersCol.document(uid).get(Source.DEFAULT).await()
                        .getString("workspaceId")
                        ?.takeIf { it.isNotBlank() }
                }.getOrNull()

            if (!resolvedWorkspaceId.isNullOrBlank()) {
                runCatching {
                    val memberRef = workspacesCol.document(resolvedWorkspaceId)
                        .collection("members")
                        .document(uid)
                    val memberSnap = memberRef.get(Source.DEFAULT).await()
                    if (memberSnap.exists()) {
                        memberRef.update(
                            mapOf(
                                "displayName" to cleanName,
                                "designation" to cleanDesignation,
                                "phoneNumber" to cleanPhone,
                                "department" to cleanDept,
                                "employeeId" to cleanEmpId,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, "userProfiles/$uid"))
        }
    }

    suspend fun syncMemberContactDetails(
        workspaceId: String,
        uid: String,
        profile: UserProfile
    ): Result<Unit> {
        if (workspaceId.isBlank() || uid.isBlank() || !profile.isComplete) return Result.success(Unit)
        return try {
            workspacesCol.document(workspaceId)
                .collection("members")
                .document(uid)
                .update(
                    mapOf(
                        "displayName" to profile.fullName.trim().take(150),
                        "designation" to profile.designation.trim().take(120),
                        "phoneNumber" to profile.phoneNumber.trim().take(32),
                        "department" to profile.department.trim().take(150),
                        "employeeId" to profile.employeeId.trim().take(64),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "workspaces/$workspaceId/members/$uid"))
        }
    }

    fun observeWorkspace(workspaceId: String): Flow<WorkspaceInfo?> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val reg = workspacesCol.document(workspaceId).addSnapshotListener { snap, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, "workspaces/$workspaceId")
                trySend(null)
                return@addSnapshotListener
            }
            val ws = snap?.takeIf { it.exists() }?.toObject(
                WorkspaceInfo::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.copy(id = snap.id)
            trySend(ws)
        }
        awaitClose { reg.remove() }
    }

    fun observeMember(workspaceId: String, uid: String): Flow<WorkspaceMember?> = callbackFlow {
        if (workspaceId.isBlank() || uid.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val reg = workspacesCol.document(workspaceId)
            .collection("members")
            .document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, "workspaces/$workspaceId/members/$uid")
                    trySend(null)
                    return@addSnapshotListener
                }
                val member = snap?.takeIf { it.exists() }?.toObject(
                    WorkspaceMember::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.copy(id = snap.id)
                trySend(member)
            }
        awaitClose { reg.remove() }
    }

    fun observeTeamMembers(workspaceId: String): Flow<List<WorkspaceMember>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = workspacesCol.document(workspaceId)
            .collection("members")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "workspaces/$workspaceId/members")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val members = snap?.documents?.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            WorkspaceMember::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(id = doc.id)
                    }.getOrNull()
                }.orEmpty().sortedWith(
                    compareBy<WorkspaceMember> {
                        when (it.statusEnum) {
                            MemberStatus.PENDING -> 0
                            MemberStatus.APPROVED -> 1
                            MemberStatus.REVOKED -> 2
                        }
                    }.thenBy { it.displayName.lowercase() }
                )
                trySend(members)
            }
        awaitClose { reg.remove() }
    }

    fun observeOwnManagerRequest(uid: String): Flow<ManagerAccessRequest?> = callbackFlow {
        if (uid.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val reg = managerRequestsCol.document(uid).addSnapshotListener { snap, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, "managerAccessRequests/$uid")
                trySend(null)
                return@addSnapshotListener
            }
            val req = snap?.takeIf { it.exists() }?.toObject(
                ManagerAccessRequest::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.copy(id = snap.id)
            trySend(req)
        }
        awaitClose { reg.remove() }
    }

    fun observeAllManagerRequests(isSuperAdmin: Boolean): Flow<List<ManagerAccessRequest>> = callbackFlow {
        if (!isSuperAdmin) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = managerRequestsCol.addSnapshotListener { snap, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, "managerAccessRequests")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val items = snap?.documents?.mapNotNull { doc ->
                runCatching {
                    doc.toObject(
                        ManagerAccessRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.copy(id = doc.id)
                }.getOrNull()
            }.orEmpty().sortedWith(
                compareBy<ManagerAccessRequest> {
                    when (it.statusEnum) {
                        ManagerRequestStatus.PENDING -> 0
                        ManagerRequestStatus.APPROVED -> 1
                        ManagerRequestStatus.DECLINED -> 2
                    }
                }.thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            )
            trySend(items)
        }
        awaitClose { reg.remove() }
    }

    suspend fun createWorkspace(
        ownerUid: String,
        ownerEmail: String,
        ownerDisplayName: String,
        companyName: String,
        siteName: String,
        siteLocation: String,
        logoBase64: String?,
        userProfile: UserProfile? = null
    ): Result<WorkspaceInfo> {
        return try {
            val wsId = "ws_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val inviteCode = InviteCodeGenerator.generate(6)
            val cleanCompany = companyName.trim().take(200)
            val cleanSite = siteName.trim().take(200)
            val cleanLocation = siteLocation.trim().take(200)
            val cleanName = userProfile?.fullName?.trim()?.ifBlank { null }
                ?: ownerDisplayName.trim().ifBlank { ownerEmail.substringBefore("@").ifBlank { "Safety Manager" } }.take(150)

            val wsData = hashMapOf<String, Any?>(
                "ownerUid" to ownerUid,
                "companyName" to cleanCompany,
                "siteName" to cleanSite,
                "siteLocation" to cleanLocation,
                "logoBase64" to logoBase64,
                "inviteCode" to inviteCode,
                "openingManDays" to 0,
                "openingManHours" to 0L,
                "openingWorkingDays" to 0,
                "companyDisplayName" to cleanCompany,
                "autoApproveInviteJoins" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            workspacesCol.document(wsId).set(wsData).await()

            val memberData = hashMapOf<String, Any?>(
                "uid" to ownerUid,
                "workspaceId" to wsId,
                "email" to ownerEmail.trim().take(200),
                "displayName" to cleanName.take(150),
                "role" to WorkspaceRole.SUPERUSER.storageValue,
                "status" to MemberStatus.APPROVED.storageValue,
                "approvedByUid" to ownerUid,
                "profilePhotoBase64" to null,
                "designation" to (userProfile?.designation?.trim().orEmpty().take(120)),
                "phoneNumber" to (userProfile?.phoneNumber?.trim().orEmpty().take(32)),
                "department" to (userProfile?.department?.trim().orEmpty().take(150)),
                "employeeId" to (userProfile?.employeeId?.trim().orEmpty().take(64)),
                "requestedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            workspacesCol.document(wsId).collection("members").document(ownerUid).set(memberData).await()

            val inviteData = hashMapOf<String, Any>(
                "workspaceId" to wsId,
                "ownerUid" to ownerUid,
                "companyName" to cleanCompany,
                "siteName" to cleanSite,
                "active" to true,
                "autoApprove" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            invitesCol.document(inviteCode).set(inviteData).await()

            val pointerData = hashMapOf<String, Any>(
                "uid" to ownerUid,
                "workspaceId" to wsId,
                "role" to WorkspaceRole.SUPERUSER.storageValue,
                "status" to MemberStatus.APPROVED.storageValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            pointersCol.document(ownerUid).set(pointerData).await()

            Result.success(
                WorkspaceInfo(
                    id = wsId,
                    ownerUid = ownerUid,
                    companyName = cleanCompany,
                    siteName = cleanSite,
                    siteLocation = cleanLocation,
                    logoBase64 = logoBase64,
                    inviteCode = inviteCode,
                    companyDisplayName = cleanCompany
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, "workspaces"))
        }
    }

    suspend fun lookupInviteCode(rawCode: String): Result<WorkspaceInvitePreview> {
        val code = InviteCodeGenerator.normalize(rawCode)
        if (!InviteCodeGenerator.isValidFormat(code)) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character Site Invite Code."))
        }
        return try {
            val snap = invitesCol.document(code).get(Source.DEFAULT).await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("No site found for invite code $code."))
            }
            val preview = snap.toObject(
                WorkspaceInvitePreview::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.copy(code = snap.id)
                ?: return Result.failure(IllegalStateException("Invalid invite record."))
            if (!preview.active) {
                return Result.failure(IllegalStateException("This Site Invite Code has been rotated. Ask your EHS Manager for the latest code."))
            }
            Result.success(preview)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.GET, "workspaceInvites/$code"))
        }
    }

    suspend fun requestJoinWorkspace(
        invite: WorkspaceInvitePreview,
        uid: String,
        email: String,
        displayName: String,
        userProfile: UserProfile? = null
    ): Result<Boolean> {
        return try {
            val cleanName = userProfile?.fullName?.trim()?.ifBlank { null }
                ?: displayName.trim().ifBlank { email.substringBefore("@").ifBlank { "Team Member" } }.take(150)
            val autoApproved = invite.autoApprove
            val targetStatus = if (autoApproved) MemberStatus.APPROVED else MemberStatus.PENDING
            val approverUid = if (autoApproved) "AUTO_INVITE" else ""

            val memberRef = workspacesCol.document(invite.workspaceId).collection("members").document(uid)
            val memberData = hashMapOf<String, Any?>(
                "uid" to uid,
                "workspaceId" to invite.workspaceId,
                "email" to email.trim().take(200),
                "displayName" to cleanName.take(150),
                "role" to WorkspaceRole.OFFICER.storageValue,
                "status" to targetStatus.storageValue,
                "approvedByUid" to approverUid,
                "profilePhotoBase64" to null,
                "designation" to (userProfile?.designation?.trim().orEmpty().take(120)),
                "phoneNumber" to (userProfile?.phoneNumber?.trim().orEmpty().take(32)),
                "department" to (userProfile?.department?.trim().orEmpty().take(150)),
                "employeeId" to (userProfile?.employeeId?.trim().orEmpty().take(64)),
                "requestedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            memberRef.set(memberData).await()

            val pointerData = hashMapOf<String, Any>(
                "uid" to uid,
                "workspaceId" to invite.workspaceId,
                "role" to WorkspaceRole.OFFICER.storageValue,
                "status" to targetStatus.storageValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            pointersCol.document(uid).set(pointerData).await()
            Result.success(autoApproved)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, "workspaces/${invite.workspaceId}/members/$uid"))
        }
    }

    /**
     * Zoho-style instant auto-approval check: looks up workspacePreApprovals/{normalizedEmail}
     * and, if active, automatically enrolls the signed-in user as APPROVED.
     */
    suspend fun checkAndApplyPreApproval(
        uid: String,
        email: String,
        displayName: String,
        userProfile: UserProfile? = null
    ): Result<WorkspacePreApproval?> {
        val emailKey = EmailKeyNormalizer.normalize(email)
        if (!EmailKeyNormalizer.isValid(emailKey) || uid.isBlank()) {
            return Result.success(null)
        }
        return try {
            val snap = preApprovalsCol.document(emailKey).get(Source.DEFAULT).await()
            if (!snap.exists()) {
                return Result.success(null)
            }
            val preApproval = snap.toObject(
                WorkspacePreApproval::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.copy(id = snap.id) ?: return Result.success(null)

            if (!preApproval.active || preApproval.workspaceId.isBlank()) {
                return Result.success(null)
            }

            val cleanName = userProfile?.fullName?.trim()?.ifBlank { null }
                ?: displayName.trim()
                    .ifBlank { preApproval.displayName.trim() }
                    .ifBlank { emailKey.substringBefore("@") }
                    .take(150)

            val memberData = hashMapOf<String, Any?>(
                "uid" to uid,
                "workspaceId" to preApproval.workspaceId,
                "email" to emailKey,
                "displayName" to cleanName.take(150),
                "role" to preApproval.assignedRole,
                "status" to MemberStatus.APPROVED.storageValue,
                "approvedByUid" to preApproval.createdByUid,
                "profilePhotoBase64" to null,
                "designation" to (userProfile?.designation?.trim().orEmpty().take(120)),
                "phoneNumber" to (userProfile?.phoneNumber?.trim().orEmpty().take(32)),
                "department" to (userProfile?.department?.trim().orEmpty().take(150)),
                "employeeId" to (userProfile?.employeeId?.trim().orEmpty().take(64)),
                "requestedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            workspacesCol.document(preApproval.workspaceId)
                .collection("members")
                .document(uid)
                .set(memberData)
                .await()

            val pointerData = hashMapOf<String, Any>(
                "uid" to uid,
                "workspaceId" to preApproval.workspaceId,
                "role" to preApproval.assignedRole,
                "status" to MemberStatus.APPROVED.storageValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            pointersCol.document(uid).set(pointerData).await()
            Result.success(preApproval)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.GET, "workspacePreApprovals/$emailKey"))
        }
    }

    fun observeWorkspacePreApprovals(workspaceId: String): Flow<List<WorkspacePreApproval>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = preApprovalsCol
            .whereEqualTo("workspaceId", workspaceId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "workspacePreApprovals")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            WorkspacePreApproval::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(id = doc.id)
                    }.getOrNull()
                }.orEmpty().sortedBy { it.emailKey }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun upsertPreApproval(
        workspaceId: String,
        rawEmail: String,
        displayName: String,
        assignedRole: WorkspaceRole,
        creatorUid: String
    ): Result<Unit> {
        val emailKey = EmailKeyNormalizer.normalize(rawEmail)
        if (!EmailKeyNormalizer.isValid(emailKey)) {
            return Result.failure(IllegalArgumentException("Enter a valid Google email address."))
        }
        val safeRole = if (assignedRole == WorkspaceRole.SUPERUSER) WorkspaceRole.MANAGER else assignedRole
        return try {
            val docRef = preApprovalsCol.document(emailKey)
            val existing = runCatching { docRef.get(Source.DEFAULT).await() }.getOrNull()
            if (existing != null && existing.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to displayName.trim().take(150),
                        "assignedRole" to safeRole.storageValue,
                        "active" to true,
                        "createdByUid" to creatorUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = hashMapOf<String, Any>(
                    "workspaceId" to workspaceId,
                    "email" to emailKey,
                    "displayName" to displayName.trim().take(150),
                    "assignedRole" to safeRole.storageValue,
                    "active" to true,
                    "createdByUid" to creatorUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, "workspacePreApprovals/$emailKey"))
        }
    }

    suspend fun deletePreApproval(rawEmail: String): Result<Unit> {
        val emailKey = EmailKeyNormalizer.normalize(rawEmail)
        if (!EmailKeyNormalizer.isValid(emailKey)) {
            return Result.success(Unit)
        }
        return try {
            preApprovalsCol.document(emailKey).delete().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "workspacePreApprovals/$emailKey"))
        }
    }

    suspend fun setAutoApproveInviteJoins(
        workspace: WorkspaceInfo,
        enabled: Boolean
    ): Result<Unit> {
        return try {
            workspacesCol.document(workspace.id).update(
                mapOf(
                    "autoApproveInviteJoins" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (workspace.inviteCode.isNotBlank()) {
                runCatching {
                    invitesCol.document(workspace.inviteCode).update(
                        mapOf(
                            "autoApprove" to enabled,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "workspaces/${workspace.id}"))
        }
    }

    suspend fun cancelPendingJoin(workspaceId: String, uid: String): Result<Unit> {
        return try {
            runCatching {
                workspacesCol.document(workspaceId).collection("members").document(uid).delete().await()
            }
            pointersCol.document(uid).delete().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "userMemberships/$uid"))
        }
    }

    suspend fun clearRevokedPointer(uid: String): Result<Unit> {
        return try {
            pointersCol.document(uid).delete().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "userMemberships/$uid"))
        }
    }

    suspend fun updateMemberAccess(
        workspaceId: String,
        targetUid: String,
        role: WorkspaceRole,
        status: MemberStatus,
        approverUid: String
    ): Result<Unit> {
        return try {
            val memberUpdates = hashMapOf<String, Any>(
                "role" to role.storageValue,
                "status" to status.storageValue,
                "approvedByUid" to approverUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            workspacesCol.document(workspaceId)
                .collection("members")
                .document(targetUid)
                .update(memberUpdates)
                .await()

            val pointerData = hashMapOf<String, Any>(
                "uid" to targetUid,
                "workspaceId" to workspaceId,
                "role" to role.storageValue,
                "status" to status.storageValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            pointersCol.document(targetUid).set(pointerData).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "workspaces/$workspaceId/members/$targetUid"))
        }
    }

    suspend fun updateOwnProfilePhoto(
        workspaceId: String,
        uid: String,
        photoBase64: String,
        displayName: String? = null
    ): Result<Unit> {
        return try {
            val updates = hashMapOf<String, Any>(
                "profilePhotoBase64" to photoBase64,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!displayName.isNullOrBlank()) {
                updates["displayName"] = displayName.trim().take(150)
            }
            workspacesCol.document(workspaceId)
                .collection("members")
                .document(uid)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "workspaces/$workspaceId/members/$uid"))
        }
    }

    suspend fun updateWorkspaceProfile(
        workspace: WorkspaceInfo,
        companyName: String,
        siteName: String,
        siteLocation: String,
        logoBase64: String?,
        openingManDays: Int = workspace.openingManDays,
        openingManHours: Long = workspace.openingManHours,
        openingWorkingDays: Int = workspace.openingWorkingDays,
        companyDisplayName: String = companyName
    ): Result<Unit> {
        return try {
            val cleanCompany = companyName.trim().take(200)
            val cleanSite = siteName.trim().take(200)
            val cleanLocation = siteLocation.trim().take(200)
            val updates = hashMapOf<String, Any?>(
                "companyName" to cleanCompany,
                "siteName" to cleanSite,
                "siteLocation" to cleanLocation,
                "logoBase64" to logoBase64,
                "openingManDays" to openingManDays.coerceAtLeast(0),
                "openingManHours" to openingManHours.coerceAtLeast(0L),
                "openingWorkingDays" to openingWorkingDays.coerceAtLeast(0),
                "companyDisplayName" to companyDisplayName.trim().take(200),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            workspacesCol.document(workspace.id).update(updates).await()

            if (workspace.inviteCode.isNotBlank()) {
                runCatching {
                    invitesCol.document(workspace.inviteCode).update(
                        mapOf(
                            "companyName" to cleanCompany,
                            "siteName" to cleanSite,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "workspaces/${workspace.id}"))
        }
    }

    suspend fun rotateInviteCode(workspace: WorkspaceInfo, managerUid: String): Result<String> {
        return try {
            val newCode = InviteCodeGenerator.generate(6)
            val inviteData = hashMapOf<String, Any>(
                "workspaceId" to workspace.id,
                "ownerUid" to managerUid,
                "companyName" to workspace.companyName,
                "siteName" to workspace.siteName,
                "active" to true,
                "autoApprove" to workspace.autoApproveInviteJoins,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            invitesCol.document(newCode).set(inviteData).await()
            workspacesCol.document(workspace.id).update(
                mapOf(
                    "inviteCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (workspace.inviteCode.isNotBlank() && workspace.inviteCode != newCode) {
                runCatching {
                    invitesCol.document(workspace.inviteCode).update(
                        mapOf("active" to false, "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                }
            }
            Result.success(newCode)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "workspaceInvites"))
        }
    }

    suspend fun submitManagerAccessRequest(
        uid: String,
        email: String,
        phoneNumber: String,
        displayName: String,
        companyName: String,
        siteName: String,
        siteLocation: String,
        reason: String,
        isResubmission: Boolean
    ): Result<Unit> {
        return try {
            val cleanName = displayName.trim()
                .ifBlank { email.substringBefore("@").ifBlank { phoneNumber.ifBlank { "Safety Manager" } } }
                .take(150)
            val expiresAtTs = Timestamp(Date(System.currentTimeMillis() + ManagerAccessRequest.REQUEST_VALIDITY_MS))
            if (isResubmission) {
                managerRequestsCol.document(uid).update(
                    mapOf(
                        "displayName" to cleanName,
                        "email" to email.trim().take(200),
                        "phoneNumber" to phoneNumber.trim().take(32),
                        "companyName" to companyName.trim().take(200),
                        "siteName" to siteName.trim().take(200),
                        "siteLocation" to siteLocation.trim().take(200),
                        "reason" to reason.trim().take(500),
                        "status" to ManagerRequestStatus.PENDING.storageValue,
                        "reviewedByEmail" to "",
                        "expiresAt" to expiresAtTs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = hashMapOf<String, Any>(
                    "uid" to uid,
                    "email" to email.trim().take(200),
                    "phoneNumber" to phoneNumber.trim().take(32),
                    "displayName" to cleanName,
                    "companyName" to companyName.trim().take(200),
                    "siteName" to siteName.trim().take(200),
                    "siteLocation" to siteLocation.trim().take(200),
                    "reason" to reason.trim().take(500),
                    "status" to ManagerRequestStatus.PENDING.storageValue,
                    "reviewedByEmail" to "",
                    "expiresAt" to expiresAtTs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                managerRequestsCol.document(uid).set(payload).await()
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, "managerAccessRequests/$uid"))
        }
    }

    suspend fun reviewManagerAccessRequest(
        targetUid: String,
        approve: Boolean,
        reviewerEmail: String
    ): Result<Unit> {
        return try {
            val nextStatus = if (approve) ManagerRequestStatus.APPROVED else ManagerRequestStatus.DECLINED
            managerRequestsCol.document(targetUid).update(
                mapOf(
                    "status" to nextStatus.storageValue,
                    "reviewedByEmail" to reviewerEmail.trim().take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "managerAccessRequests/$targetUid"))
        }
    }

    suspend fun deleteManagerAccessRequest(targetUid: String): Result<Unit> {
        if (targetUid.isBlank()) return Result.success(Unit)
        return try {
            managerRequestsCol.document(targetUid).delete().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "managerAccessRequests/$targetUid"))
        }
    }
}
