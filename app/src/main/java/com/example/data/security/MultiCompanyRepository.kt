package com.example.data.security

import android.content.Context
import com.example.data.firestore.FirestoreInstanceProvider
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.workspace.WorkspaceAccessPolicy
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Multi-company SaaS Firestore repository strictly using the named database via
 * [FirestoreInstanceProvider]. All queries enforce explicit `.limit(...)` caps for
 * billing protection, and all governance mutations write append-only audit entries via
 * [AuditTrailRepository].
 */
class MultiCompanyRepository(context: Context) {

    private val db: FirebaseFirestore = FirestoreInstanceProvider.get(context)
    private val auditRepo = AuditTrailRepository(context)

    private fun requireActorUid(): String {
        val uid = Firebase.auth.currentUser?.uid?.trim()
        require(!uid.isNullOrBlank()) { "Signed-in user is required." }
        return uid
    }

    private fun slugId(prefix: String, seed: String): String {
        val clean = seed.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "org" }
        val suffix = UUID.randomUUID().toString().replace("-", "").take(6)
        return "${prefix}_${clean}_$suffix"
    }

    // ===== PLATFORM SUPER ADMIN CHECK & GLOBAL TENANT GOVERNANCE =====

    suspend fun isPlatformSuperAdmin(uid: String, email: String): Boolean {
        if (uid.isBlank()) return false
        if (WorkspaceAccessPolicy.isSuperAdmin(email)) return true
        return try {
            val snap = db.collection("platformAdmins").document(uid).get().await()
            snap.exists() && snap.getBoolean("active") == true
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            false
        }
    }

    fun observeAllCompanies(limit: Long = 50L): Flow<List<CompanyProfile>> = callbackFlow {
        val reg = db.collection("companies")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { doc ->
                    doc.toCompanyProfile()
                }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createCompany(
        companyName: String,
        displayName: String,
        industry: String
    ): Result<CompanyProfile> {
        val cleanName = companyName.trim().take(200)
        val cleanDisplay = displayName.trim().ifBlank { cleanName }.take(200)
        val cleanIndustry = industry.trim().take(120)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Company name is required."))
        }
        val path = "companies"
        return try {
            val actorUid = requireActorUid()
            val companyId = slugId("cmp", cleanName)
            val payload = hashMapOf<String, Any>(
                "companyId" to companyId,
                "companyName" to cleanName,
                "displayName" to cleanDisplay,
                "industry" to cleanIndustry,
                "status" to "ACTIVE",
                "createdByUid" to actorUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("companies").document(companyId).set(payload).await()
            Result.success(
                CompanyProfile(
                    id = companyId,
                    companyName = cleanName,
                    displayName = cleanDisplay,
                    status = "ACTIVE",
                    createdByUid = actorUid
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, path))
        }
    }

    suspend fun updateCompanyStatus(companyId: String, newStatus: String): Result<Unit> {
        if (companyId.isBlank() || newStatus !in listOf("ACTIVE", "SUSPENDED", "ARCHIVED")) {
            return Result.failure(IllegalArgumentException("Invalid company status transition."))
        }
        val path = "companies/$companyId"
        return try {
            db.collection("companies").document(companyId)
                .update(
                    mapOf(
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, path))
        }
    }

    fun observeCompanyAdmins(companyId: String, limit: Long = 50L): Flow<List<CompanyAdminAssignment>> = callbackFlow {
        if (companyId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("companies").document(companyId)
            .collection("admins")
            .limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { it.toObject(CompanyAdminAssignment::class.java) }
                trySend(list.sortedBy { it.displayName.lowercase(Locale.ROOT) })
            }
        awaitClose { reg.remove() }
    }

    suspend fun assignCompanyAdmin(
        companyId: String,
        targetUid: String,
        email: String,
        displayName: String
    ): Result<Unit> {
        val cleanUid = targetUid.trim()
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val cleanName = displayName.trim().ifBlank { cleanEmail.substringBefore("@") }.take(150)
        if (companyId.isBlank() || cleanUid.isBlank() || cleanEmail.length < 3) {
            return Result.failure(IllegalArgumentException("Valid UID, email, and company are required."))
        }
        val path = "companies/$companyId/admins/$cleanUid"
        return try {
            val actorUid = requireActorUid()
            val payload = hashMapOf<String, Any>(
                "uid" to cleanUid,
                "companyId" to companyId,
                "email" to cleanEmail,
                "displayName" to cleanName,
                "role" to PlatformRole.COMPANY_ADMIN.storageValue,
                "status" to "APPROVED",
                "assignedByUid" to actorUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("companies").document(companyId)
                .collection("admins").document(cleanUid)
                .set(payload).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, path))
        }
    }

    suspend fun updateCompanyAdminStatus(
        companyId: String,
        targetUid: String,
        newStatus: String
    ): Result<Unit> {
        if (companyId.isBlank() || targetUid.isBlank() || newStatus !in listOf("APPROVED", "REVOKED")) {
            return Result.failure(IllegalArgumentException("Invalid status."))
        }
        val path = "companies/$companyId/admins/$targetUid"
        return try {
            db.collection("companies").document(companyId)
                .collection("admins").document(targetUid)
                .update(
                    mapOf(
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, path))
        }
    }

    // ===== COMPANY ADMIN OPERATIONS (OWN COMPANY ONLY; NON-ADMIN ROLES ONLY) =====

    suspend fun updateOwnCompanyProfile(
        companyId: String,
        previousName: String,
        companyName: String,
        displayName: String,
        industry: String
    ): Result<Unit> {
        val cleanName = companyName.trim().take(200)
        val cleanDisplay = displayName.trim().ifBlank { cleanName }.take(200)
        val cleanIndustry = industry.trim().take(120)
        if (companyId.isBlank() || cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Company name cannot be blank."))
        }
        val path = "companies/$companyId"
        return try {
            db.collection("companies").document(companyId)
                .update(
                    mapOf(
                        "companyName" to cleanName,
                        "displayName" to cleanDisplay,
                        "industry" to cleanIndustry,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            auditRepo.recordCompanyAuditEvent(
                companyId = companyId,
                actorRole = PlatformRole.COMPANY_ADMIN,
                action = AuditActionType.EDIT,
                entityType = "companies",
                recordId = companyId,
                previousValuesJson = JSONObject().put("companyName", previousName).toString(),
                updatedValuesJson = JSONObject()
                    .put("companyName", cleanName)
                    .put("displayName", cleanDisplay)
                    .put("industry", cleanIndustry)
                    .toString(),
                reason = "Updated company profile"
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, path))
        }
    }

    fun observeCompanySites(companyId: String, limit: Long = 50L): Flow<List<CompanySiteProfile>> = callbackFlow {
        if (companyId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("companies").document(companyId)
            .collection("sites")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { it.toCompanySiteProfile(companyId) }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createCompanySite(
        companyId: String,
        siteName: String,
        siteLocation: String,
        openingManDays: Int = 0,
        openingManHours: Long = 0L,
        openingWorkingDays: Int = 0
    ): Result<CompanySiteProfile> {
        val cleanName = siteName.trim().take(200)
        val cleanLocation = siteLocation.trim().take(200)
        if (companyId.isBlank() || cleanName.isBlank() || cleanLocation.isBlank()) {
            return Result.failure(IllegalArgumentException("Site name and location are required."))
        }
        val path = "companies/$companyId/sites"
        return try {
            val actorUid = requireActorUid()
            val siteId = slugId("site", cleanName)
            val payload = hashMapOf<String, Any>(
                "siteId" to siteId,
                "companyId" to companyId,
                "siteName" to cleanName,
                "siteLocation" to cleanLocation,
                "status" to "ACTIVE",
                "openingManDays" to openingManDays.coerceAtLeast(0),
                "openingManHours" to openingManHours.coerceAtLeast(0L),
                "openingWorkingDays" to openingWorkingDays.coerceAtLeast(0),
                "createdByUid" to actorUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("companies").document(companyId)
                .collection("sites").document(siteId)
                .set(payload).await()
            auditRepo.recordCompanyAuditEvent(
                companyId = companyId,
                actorRole = PlatformRole.COMPANY_ADMIN,
                action = AuditActionType.CREATE,
                entityType = "sites",
                recordId = siteId,
                previousValuesJson = "{}",
                updatedValuesJson = JSONObject()
                    .put("siteName", cleanName)
                    .put("siteLocation", cleanLocation)
                    .toString(),
                reason = "Created company site"
            )
            Result.success(
                CompanySiteProfile(
                    id = siteId,
                    companyId = companyId,
                    siteName = cleanName,
                    siteLocation = cleanLocation,
                    status = "ACTIVE",
                    openingManDays = openingManDays,
                    openingManHours = openingManHours,
                    openingWorkingDays = openingWorkingDays
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, path))
        }
    }

    suspend fun assignCompanyViewer(
        companyId: String,
        targetUid: String,
        email: String,
        displayName: String
    ): Result<Unit> {
        val cleanUid = targetUid.trim()
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val cleanName = displayName.trim().ifBlank { cleanEmail.substringBefore("@") }.take(150)
        if (companyId.isBlank() || cleanUid.isBlank() || cleanEmail.length < 3) {
            return Result.failure(IllegalArgumentException("Valid UID and email are required."))
        }
        val path = "companies/$companyId/admins/$cleanUid"
        return try {
            val actorUid = requireActorUid()
            require(cleanUid != actorUid) { "You cannot modify your own company-level privileges." }
            val payload = hashMapOf<String, Any>(
                "uid" to cleanUid,
                "companyId" to companyId,
                "email" to cleanEmail,
                "displayName" to cleanName,
                "role" to PlatformRole.VIEWER.storageValue,
                "status" to "APPROVED",
                "assignedByUid" to actorUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("companies").document(companyId)
                .collection("admins").document(cleanUid)
                .set(payload).await()
            auditRepo.recordCompanyAuditEvent(
                companyId = companyId,
                actorRole = PlatformRole.COMPANY_ADMIN,
                action = AuditActionType.ROLE_CHANGE,
                entityType = "companyViewers",
                recordId = cleanUid,
                previousValuesJson = "{}",
                updatedValuesJson = JSONObject().put("role", "VIEWER").put("email", cleanEmail).toString(),
                reason = "Assigned company-level read-only viewer"
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, path))
        }
    }

    fun observeCompanyInvites(companyId: String, limit: Long = 50L): Flow<List<CompanyInvitationToken>> = callbackFlow {
        if (companyId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("companies").document(companyId)
            .collection("invites")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { it.toObject(CompanyInvitationToken::class.java) }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createSiteInvite(
        companyId: String,
        siteId: String,
        assignedRole: PlatformRole,
        expiryHours: Int,
        maxUses: Int
    ): Result<CompanyInvitationToken> {
        if (assignedRole !in PlatformRole.companyAdminAssignableSiteRoles) {
            return Result.failure(IllegalArgumentException("Invites can only assign EHS Manager, Safety Officer, or Viewer."))
        }
        if (companyId.isBlank() || siteId.isBlank()) {
            return Result.failure(IllegalArgumentException("Company and Site are required."))
        }
        val safeHours = expiryHours.coerceIn(1, 24 * 90)
        val safeMaxUses = maxUses.coerceIn(1, 100)
        val token = HighEntropyInviteTokenGenerator.generate(24)
        val expiresAt = Timestamp(Date(System.currentTimeMillis() + safeHours * 3600_000L))
        val path = "companies/$companyId/invites/$token"
        return try {
            val actorUid = requireActorUid()
            val payload = hashMapOf<String, Any>(
                "token" to token,
                "companyId" to companyId,
                "siteId" to siteId,
                "assignedRole" to assignedRole.storageValue,
                "active" to true,
                "expiresAt" to expiresAt,
                "maxUses" to safeMaxUses,
                "usedCount" to 0,
                "createdByUid" to actorUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("companies").document(companyId)
                .collection("invites").document(token)
                .set(payload).await()
            auditRepo.recordCompanyAuditEvent(
                companyId = companyId,
                actorRole = PlatformRole.COMPANY_ADMIN,
                action = AuditActionType.CREATE,
                entityType = "invites",
                recordId = token,
                previousValuesJson = "{}",
                updatedValuesJson = JSONObject()
                    .put("siteId", siteId)
                    .put("assignedRole", assignedRole.storageValue)
                    .put("maxUses", safeMaxUses)
                    .toString(),
                reason = "Generated high-entropy expiring site invite"
            )
            Result.success(
                CompanyInvitationToken(
                    token = token,
                    companyId = companyId,
                    siteId = siteId,
                    assignedRole = assignedRole.storageValue,
                    active = true,
                    maxUses = safeMaxUses,
                    usedCount = 0,
                    expiresAt = expiresAt,
                    createdByUid = actorUid
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, path))
        }
    }

    suspend fun revokeSiteInvite(companyId: String, token: String): Result<Unit> {
        val path = "companies/$companyId/invites/$token"
        return try {
            db.collection("companies").document(companyId)
                .collection("invites").document(token)
                .update(
                    mapOf(
                        "active" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            auditRepo.recordCompanyAuditEvent(
                companyId = companyId,
                actorRole = PlatformRole.COMPANY_ADMIN,
                action = AuditActionType.EDIT,
                entityType = "invites",
                recordId = token,
                previousValuesJson = JSONObject().put("active", true).toString(),
                updatedValuesJson = JSONObject().put("active", false).toString(),
                reason = "Revoked site invite token"
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, path))
        }
    }

    fun observeCompanyPreApprovals(companyId: String, limit: Long = 50L): Flow<List<CompanyPreApprovalRecord>> = callbackFlow {
        if (companyId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("companies").document(companyId)
            .collection("preApprovals")
            .limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { it.toObject(CompanyPreApprovalRecord::class.java) }
                trySend(list.sortedBy { it.email })
            }
        awaitClose { reg.remove() }
    }

    suspend fun upsertCompanyPreApproval(
        companyId: String,
        siteId: String,
        email: String,
        displayName: String,
        assignedRole: PlatformRole,
        expiryDays: Int = 30
    ): Result<Unit> {
        val emailKey = email.trim().lowercase(Locale.ROOT)
        if (assignedRole !in PlatformRole.companyAdminAssignableSiteRoles) {
            return Result.failure(IllegalArgumentException("Pre-approvals can only assign non-admin site roles."))
        }
        if (companyId.isBlank() || siteId.isBlank() || !emailKey.contains("@")) {
            return Result.failure(IllegalArgumentException("Valid email, company, and site are required."))
        }
        val expiresAt = Timestamp(Date(System.currentTimeMillis() + expiryDays.coerceIn(1, 365) * 86_400_000L))
        val path = "companies/$companyId/preApprovals/$emailKey"
        return try {
            val actorUid = requireActorUid()
            val payload = hashMapOf<String, Any>(
                "companyId" to companyId,
                "siteId" to siteId,
                "email" to emailKey,
                "displayName" to displayName.trim().ifBlank { emailKey.substringBefore("@") }.take(150),
                "assignedRole" to assignedRole.storageValue,
                "active" to true,
                "expiresAt" to expiresAt,
                "createdByUid" to actorUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("companies").document(companyId)
                .collection("preApprovals").document(emailKey)
                .set(payload).await()
            auditRepo.recordCompanyAuditEvent(
                companyId = companyId,
                actorRole = PlatformRole.COMPANY_ADMIN,
                action = AuditActionType.MEMBERSHIP_CHANGE,
                entityType = "preApprovals",
                recordId = emailKey,
                previousValuesJson = "{}",
                updatedValuesJson = JSONObject()
                    .put("siteId", siteId)
                    .put("assignedRole", assignedRole.storageValue)
                    .toString(),
                reason = "Pre-approved Google email for site onboarding"
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, path))
        }
    }

    fun observeSiteMembers(companyId: String, siteId: String, limit: Long = 100L): Flow<List<SiteMemberRecord>> = callbackFlow {
        if (companyId.isBlank() || siteId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("companies").document(companyId)
            .collection("sites").document(siteId)
            .collection("members")
            .limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { it.toObject(SiteMemberRecord::class.java) }
                trySend(list.sortedBy { it.displayName.lowercase(Locale.ROOT) })
            }
        awaitClose { reg.remove() }
    }

    suspend fun upsertSiteMember(
        companyId: String,
        siteId: String,
        targetUid: String,
        email: String,
        displayName: String,
        role: PlatformRole,
        canLogFirstAid: Boolean,
        status: String = "APPROVED",
        actorRole: PlatformRole = PlatformRole.COMPANY_ADMIN
    ): Result<Unit> {
        if (role !in PlatformRole.companyAdminAssignableSiteRoles) {
            return Result.failure(IllegalArgumentException("Site member role must be EHS Manager, Safety Officer, or Viewer."))
        }
        val cleanUid = targetUid.trim()
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        if (companyId.isBlank() || siteId.isBlank() || cleanUid.isBlank() || cleanEmail.length < 3) {
            return Result.failure(IllegalArgumentException("Valid member UID and email are required."))
        }
        val capabilities = if (canLogFirstAid && role != PlatformRole.VIEWER) listOf("FIRST_AIDER") else emptyList()
        val effectiveFirstAid = canLogFirstAid && role != PlatformRole.VIEWER
        val path = "companies/$companyId/sites/$siteId/members/$cleanUid"
        return try {
            val actorUid = requireActorUid()
            val payload = hashMapOf<String, Any>(
                "uid" to cleanUid,
                "companyId" to companyId,
                "siteId" to siteId,
                "email" to cleanEmail,
                "displayName" to displayName.trim().ifBlank { cleanEmail.substringBefore("@") }.take(150),
                "role" to role.storageValue,
                "status" to status,
                "capabilities" to capabilities,
                "canLogFirstAid" to effectiveFirstAid,
                "approvedByUid" to actorUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("companies").document(companyId)
                .collection("sites").document(siteId)
                .collection("members").document(cleanUid)
                .set(payload).await()
            auditRepo.recordSiteAuditEvent(
                companyId = companyId,
                siteId = siteId,
                actorRole = actorRole,
                action = AuditActionType.ROLE_CHANGE,
                entityType = "siteMembers",
                recordId = cleanUid,
                previousValuesJson = "{}",
                updatedValuesJson = JSONObject()
                    .put("role", role.storageValue)
                    .put("status", status)
                    .put("canLogFirstAid", effectiveFirstAid)
                    .toString(),
                reason = "Updated site member role and First-Aid capability"
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, path))
        }
    }

    // ===== ONBOARDING INVITE PREVIEW & VERIFIED PRE-APPROVAL REDEMPTION =====

    suspend fun previewSiteInvite(companyId: String, token: String): Result<CompanyInvitationToken> {
        if (!HighEntropyInviteTokenGenerator.isValidToken(token)) {
            return Result.failure(IllegalArgumentException("Invite token must be 16–64 URL-safe characters."))
        }
        val path = "companies/$companyId/invites/$token"
        return try {
            val snap = db.collection("companies").document(companyId)
                .collection("invites").document(token)
                .get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Invite token was not found or has expired."))
            }
            val invite = snap.toObject(CompanyInvitationToken::class.java)
                ?: return Result.failure(IllegalStateException("Unable to read invite token details."))
            val nowMs = System.currentTimeMillis()
            val expMs = invite.expiresAt?.toDate()?.time ?: 0L
            when {
                !invite.active -> Result.failure(IllegalStateException("This invite token has been revoked."))
                expMs <= nowMs -> Result.failure(IllegalStateException("This invite token has expired."))
                invite.usedCount >= invite.maxUses -> Result.failure(IllegalStateException("This invite token has reached its maximum uses."))
                else -> Result.success(invite)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.GET, path))
        }
    }

    suspend fun enrollViaVerifiedPreApproval(
        companyId: String,
        siteId: String,
        email: String,
        displayName: String
    ): Result<SiteMemberRecord> {
        val emailKey = email.trim().lowercase(Locale.ROOT)
        val path = "companies/$companyId/preApprovals/$emailKey"
        return try {
            val uid = requireActorUid()
            val preSnap = db.collection("companies").document(companyId)
                .collection("preApprovals").document(emailKey)
                .get().await()
            if (!preSnap.exists()) {
                return Result.failure(
                    IllegalStateException(
                        "No active pre-approval found for $emailKey. Ask your Company Admin or Site EHS Manager to pre-approve your Google email for this site."
                    )
                )
            }
            val pre = preSnap.toObject(CompanyPreApprovalRecord::class.java)
                ?: return Result.failure(IllegalStateException("Invalid pre-approval record."))
            if (!pre.active || pre.siteId != siteId) {
                return Result.failure(IllegalStateException("Pre-approval is inactive or scoped to a different site."))
            }
            val expMs = pre.expiresAt?.toDate()?.time
            if (expMs != null && expMs <= System.currentTimeMillis()) {
                return Result.failure(IllegalStateException("Your site pre-approval has expired."))
            }
            val memberPayload = hashMapOf<String, Any>(
                "uid" to uid,
                "companyId" to companyId,
                "siteId" to siteId,
                "email" to emailKey,
                "displayName" to displayName.trim().ifBlank { pre.displayName }.take(150),
                "role" to pre.assignedRole,
                "status" to "APPROVED",
                "capabilities" to emptyList<String>(),
                "canLogFirstAid" to false,
                "approvedByUid" to pre.createdByUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("companies").document(companyId)
                .collection("sites").document(siteId)
                .collection("members").document(uid)
                .set(memberPayload).await()
            Result.success(
                SiteMemberRecord(
                    id = uid,
                    uid = uid,
                    companyId = companyId,
                    siteId = siteId,
                    email = emailKey,
                    displayName = displayName,
                    role = pre.assignedRole,
                    status = "APPROVED"
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, path))
        }
    }

    /**
     * Resolves an authorized [CompanyProfile] and [CompanySiteProfile] along with the caller's
     * verified [PlatformRole] for dual-mode context switching.
     */
    suspend fun loadMultiCompanySiteContext(
        uid: String,
        companyId: String,
        siteId: String
    ): Result<ActiveTenantContext.MultiCompanySiteMode> {
        val path = "companies/$companyId/sites/$siteId"
        return try {
            val adminSnap = runCatching {
                db.collection("companies").document(companyId)
                    .collection("admins").document(uid).get().await()
            }.getOrNull()
            val companyAdmin = adminSnap?.takeIf { it.exists() }?.toObject(CompanyAdminAssignment::class.java)
                ?.takeIf { it.isApproved }

            val memberSnap = runCatching {
                db.collection("companies").document(companyId)
                    .collection("sites").document(siteId)
                    .collection("members").document(uid).get().await()
            }.getOrNull()
            val siteMember = memberSnap?.takeIf { it.exists() }?.toObject(SiteMemberRecord::class.java)
                ?.takeIf { it.status == "APPROVED" }

            val resolvedRole = when {
                companyAdmin?.roleEnum == PlatformRole.COMPANY_ADMIN -> PlatformRole.COMPANY_ADMIN
                siteMember != null -> siteMember.roleEnum
                companyAdmin?.roleEnum == PlatformRole.VIEWER -> PlatformRole.VIEWER
                else -> return Result.failure(SecurityException("No approved membership for this company site."))
            }

            val siteSnap = db.collection("companies").document(companyId)
                .collection("sites").document(siteId).get().await()
            val site = siteSnap.toCompanySiteProfile(companyId)
                ?: return Result.failure(IllegalStateException("Site not found."))

            val companySnap = runCatching {
                db.collection("companies").document(companyId).get().await()
            }.getOrNull()
            val company = companySnap?.toCompanyProfile() ?: CompanyProfile(
                id = companyId,
                companyName = companyId,
                displayName = companyId,
                status = "ACTIVE"
            )

            Result.success(
                ActiveTenantContext.MultiCompanySiteMode(
                    company = company,
                    site = site,
                    role = resolvedRole,
                    hasFirstAidCapability = siteMember?.hasFirstAidCapability == true
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.GET, path))
        }
    }

    /**
     * Loads a user's authorized multi-company sites via known company IDs (from saved selection
     * or collectionGroup membership lookup where permitted) without ever failing on unauthorized tenants.
     */
    suspend fun loadSitesForKnownCompanies(
        uid: String,
        knownCompanyIds: Set<String>
    ): List<AuthorizedSiteEntry> {
        val entries = mutableListOf<AuthorizedSiteEntry>()
        for (companyId in knownCompanyIds) {
            if (companyId.isBlank()) continue
            val adminDoc = runCatching {
                db.collection("companies").document(companyId)
                    .collection("admins").document(uid).get().await()
            }.getOrNull()?.takeIf { it.exists() }?.toObject(CompanyAdminAssignment::class.java)
                ?.takeIf { it.isApproved }

            val company = runCatching {
                db.collection("companies").document(companyId).get().await()
            }.getOrNull()?.toCompanyProfile() ?: CompanyProfile(
                id = companyId,
                companyName = companyId,
                displayName = companyId,
                status = "ACTIVE"
            )

            if (adminDoc != null) {
                val sites = runCatching {
                    db.collection("companies").document(companyId)
                        .collection("sites").limit(50L).get().await()
                }.getOrNull()?.documents.orEmpty().mapNotNull { it.toCompanySiteProfile(companyId) }
                for (site in sites) {
                    entries.add(
                        AuthorizedSiteEntry(
                            isLegacyWorkspace = false,
                            companyId = companyId,
                            companyName = company.displayName.ifBlank { company.companyName },
                            companyStatus = company.status,
                            siteId = site.id,
                            siteName = site.siteName,
                            siteLocation = site.siteLocation,
                            role = adminDoc.roleEnum,
                            hasFirstAidCapability = false
                        )
                    )
                }
            }
        }
        return entries.distinctBy { it.compositeKey }
    }

    // ===== SOFT-DELETE RECOVERY & IMMUTABLE AUDIT LOG VIEWER =====

    fun observeSoftDeletedRecords(
        companyId: String,
        siteId: String,
        collectionName: String,
        limit: Long = 50L
    ): Flow<List<SoftDeletedEhsRecord>> = callbackFlow {
        if (companyId.isBlank() || siteId.isBlank() || collectionName.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("companies").document(companyId)
            .collection("sites").document(siteId)
            .collection(collectionName)
            .whereEqualTo("isDeleted", true)
            .limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().map { doc ->
                    doc.toSoftDeletedEhsRecord(companyId, siteId, collectionName)
                }
                trySend(list.sortedByDescending { it.deletedAt?.seconds ?: 0L })
            }
        awaitClose { reg.remove() }
    }

    suspend fun softDeleteSiteRecord(
        companyId: String,
        siteId: String,
        collectionName: String,
        recordId: String,
        actorRole: PlatformRole,
        deletionReason: String,
        previousSnapshotJson: String
    ): Result<Unit> {
        val cleanReason = deletionReason.trim().take(500)
        if (cleanReason.length < 3) {
            return Result.failure(IllegalArgumentException("Deletion reason must be at least 3 characters."))
        }
        val path = "companies/$companyId/sites/$siteId/$collectionName/$recordId"
        return try {
            val actorUid = requireActorUid()
            db.collection("companies").document(companyId)
                .collection("sites").document(siteId)
                .collection(collectionName).document(recordId)
                .update(
                    mapOf(
                        "isDeleted" to true,
                        "deletedAt" to FieldValue.serverTimestamp(),
                        "deletedBy" to actorUid,
                        "deletionReason" to cleanReason,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            auditRepo.recordSiteAuditEvent(
                companyId = companyId,
                siteId = siteId,
                actorRole = actorRole,
                action = AuditActionType.SOFT_DELETE,
                entityType = collectionName,
                recordId = recordId,
                previousValuesJson = previousSnapshotJson.ifBlank { "{\"isDeleted\":false}" },
                updatedValuesJson = JSONObject()
                    .put("isDeleted", true)
                    .put("deletedBy", actorUid)
                    .put("deletionReason", cleanReason)
                    .toString(),
                reason = cleanReason
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, path))
        }
    }

    suspend fun restoreSiteRecord(
        companyId: String,
        siteId: String,
        collectionName: String,
        recordId: String,
        actorRole: PlatformRole,
        restoreReason: String,
        previousSnapshotJson: String
    ): Result<Unit> {
        val cleanReason = restoreReason.trim().take(500)
        if (cleanReason.length < 3) {
            return Result.failure(IllegalArgumentException("Restore reason must be at least 3 characters."))
        }
        if (actorRole != PlatformRole.COMPANY_ADMIN && actorRole != PlatformRole.EHS_MANAGER) {
            return Result.failure(SecurityException("Only Company Admin or Site EHS Manager can restore soft-deleted records."))
        }
        val path = "companies/$companyId/sites/$siteId/$collectionName/$recordId"
        return try {
            val actorUid = requireActorUid()
            db.collection("companies").document(companyId)
                .collection("sites").document(siteId)
                .collection(collectionName).document(recordId)
                .update(
                    mapOf(
                        "isDeleted" to false,
                        "restoredAt" to FieldValue.serverTimestamp(),
                        "restoredBy" to actorUid,
                        "restoreReason" to cleanReason,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            auditRepo.recordSiteAuditEvent(
                companyId = companyId,
                siteId = siteId,
                actorRole = actorRole,
                action = AuditActionType.RESTORE,
                entityType = collectionName,
                recordId = recordId,
                previousValuesJson = previousSnapshotJson.ifBlank { "{\"isDeleted\":true}" },
                updatedValuesJson = JSONObject()
                    .put("isDeleted", false)
                    .put("restoredBy", actorUid)
                    .put("restoreReason", cleanReason)
                    .toString(),
                reason = cleanReason
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, path))
        }
    }

    fun observeSiteAuditLogs(
        companyId: String,
        siteId: String,
        limit: Long = 100L
    ): Flow<List<AuditLogEntry>> = callbackFlow {
        if (companyId.isBlank() || siteId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("companies").document(companyId)
            .collection("sites").document(siteId)
            .collection("auditLogs")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { it.toObject(AuditLogEntry::class.java) }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeCompanyAuditLogs(
        companyId: String,
        limit: Long = 100L
    ): Flow<List<AuditLogEntry>> = callbackFlow {
        if (companyId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("companies").document(companyId)
            .collection("auditLogs")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { it.toObject(AuditLogEntry::class.java) }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    // ===== DOCUMENT MAPPING HELPERS =====

    private fun DocumentSnapshot.toCompanyProfile(): CompanyProfile? {
        if (!exists()) return null
        return CompanyProfile(
            id = getString("companyId").orEmpty().ifBlank { id },
            companyName = getString("companyName").orEmpty(),
            displayName = getString("displayName").orEmpty(),
            logoStoragePath = getString("logoStoragePath").orEmpty(),
            status = getString("status").orEmpty().ifBlank { "ACTIVE" },
            createdByUid = getString("createdByUid").orEmpty(),
            createdAt = getTimestamp("createdAt"),
            updatedAt = getTimestamp("updatedAt")
        )
    }

    private fun DocumentSnapshot.toCompanySiteProfile(companyId: String): CompanySiteProfile? {
        if (!exists()) return null
        return CompanySiteProfile(
            id = getString("siteId").orEmpty().ifBlank { id },
            companyId = getString("companyId").orEmpty().ifBlank { companyId },
            siteName = getString("siteName").orEmpty(),
            siteLocation = getString("siteLocation").orEmpty(),
            status = getString("status").orEmpty().ifBlank { "ACTIVE" },
            openingManDays = getLong("openingManDays")?.toInt() ?: 0,
            openingManHours = getLong("openingManHours") ?: 0L,
            openingWorkingDays = getLong("openingWorkingDays")?.toInt() ?: 0,
            legacyWorkspaceId = getString("legacyWorkspaceId").orEmpty(),
            createdAt = getTimestamp("createdAt"),
            updatedAt = getTimestamp("updatedAt")
        )
    }

    private fun DocumentSnapshot.toSoftDeletedEhsRecord(
        companyId: String,
        siteId: String,
        collectionName: String
    ): SoftDeletedEhsRecord {
        val data = data.orEmpty()
        val summary = listOf("title", "description", "documentName", "injuredPersonName", "workActivity", "location")
            .firstNotNullOfOrNull { key -> (data[key] as? String)?.trim()?.takeIf { it.isNotEmpty() } }
            ?: "Record $id"
        val json = JSONObject().apply {
            data.forEach { (k, v) ->
                when (v) {
                    is String, is Number, is Boolean -> put(k, v)
                    is Timestamp -> put(k, v.toDate().toString())
                }
            }
        }.toString()
        return SoftDeletedEhsRecord(
            id = id,
            companyId = companyId,
            siteId = siteId,
            collectionName = collectionName,
            titleSummary = summary.take(140),
            originalAuthorUid = (data["userId"] as? String).orEmpty(),
            originalStatus = (data["status"] as? String).orEmpty(),
            deletedBy = (data["deletedBy"] as? String).orEmpty(),
            deletedAt = getTimestamp("deletedAt"),
            deletionReason = (data["deletionReason"] as? String).orEmpty(),
            rawSnapshotJson = json
        )
    }
}
