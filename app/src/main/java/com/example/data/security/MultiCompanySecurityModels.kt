package com.example.data.security

import androidx.annotation.Keep
import com.example.data.workspace.WorkspaceInfo
import com.example.data.workspace.WorkspaceMember
import com.example.data.workspace.WorkspaceRole
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.security.SecureRandom

/**
 * Approved 5-role SaaS RBAC hierarchy for SENTRIX.
 *
 * Role separation invariants enforced server-side in firestore.rules:
 * - [PLATFORM_SUPER_ADMIN] is a strictly separate global governance role and is NEVER
 *   auto-assigned as a Company Admin or Site EHS Manager.
 * - [COMPANY_ADMIN] is scoped strictly to one registered companyId and CANNOT assign
 *   [PLATFORM_SUPER_ADMIN] or [COMPANY_ADMIN] privileges to themselves or others.
 * - [EHS_MANAGER] and [SAFETY_OFFICER] are scoped strictly to assigned siteId(s).
 * - [VIEWER] has strictly read-only access to explicitly authorized company/site data.
 */
enum class PlatformRole(val storageValue: String, val displayLabel: String) {
    PLATFORM_SUPER_ADMIN("PLATFORM_SUPER_ADMIN", "Platform Super Admin"),
    COMPANY_ADMIN("COMPANY_ADMIN", "Company Admin"),
    EHS_MANAGER("EHS_MANAGER", "EHS Manager"),
    SAFETY_OFFICER("SAFETY_OFFICER", "Safety Officer"),
    VIEWER("VIEWER", "Viewer");

    @get:Exclude
    val isReadOnly: Boolean
        get() = this == VIEWER

    companion object {
        fun fromStorage(raw: String?): PlatformRole =
            entries.firstOrNull { it.storageValue == raw } ?: VIEWER

        val companyAdminAssignableSiteRoles: List<PlatformRole> =
            listOf(EHS_MANAGER, SAFETY_OFFICER, VIEWER)

        val ehsManagerAssignableSiteRoles: List<PlatformRole> =
            listOf(SAFETY_OFFICER, VIEWER)
    }
}

enum class AuditActionType(val storageValue: String) {
    CREATE("CREATE"),
    EDIT("EDIT"),
    APPROVE("APPROVE"),
    REJECT("REJECT"),
    SOFT_DELETE("SOFT_DELETE"),
    RESTORE("RESTORE"),
    MEMBERSHIP_CHANGE("MEMBERSHIP_CHANGE"),
    ROLE_CHANGE("ROLE_CHANGE"),
    ADMIN_ACTION("ADMIN_ACTION"),
    OVERRIDE_24H("OVERRIDE_24H"),
    EXPORT("EXPORT");

    companion object {
        fun fromStorage(raw: String?): AuditActionType =
            entries.firstOrNull { it.storageValue == raw } ?: EDIT
    }
}

/**
 * Soft-deletion & audited restoration metadata embedded on submitted multi-company EHS records.
 * Original record fields remain immutable; permanent Firestore deletion is blocked in firestore.rules.
 */
@Keep
@IgnoreExtraProperties
data class SoftDeleteMetadata(
    @get:PropertyName("isDeleted") @PropertyName("isDeleted")
    val isDeleted: Boolean = false,
    val deletedBy: String = "",
    val deletedAt: Timestamp? = null,
    val deletionReason: String = "",
    val restoredBy: String = "",
    val restoredAt: Timestamp? = null,
    val restoreReason: String = ""
)

/**
 * Append-only audit log entry stored under:
 * - `/companies/{companyId}/auditLogs/{logId}`
 * - `/companies/{companyId}/sites/{siteId}/auditLogs/{logId}`
 *
 * SECURITY NOTE: Client-submitted audit records are append-only in firestore.rules
 * (`allow update, delete: if false`), but are NOT tamper-proof against a malicious client
 * omitting a log entry. Trusted server-side audit generation requires Cloud Functions
 * (a paid service NOT activated in Phase 2).
 */
@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val siteId: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val actorRole: String = "",
    val action: String = AuditActionType.CREATE.storageValue,
    val entityType: String = "",
    val recordId: String = "",
    val previousValuesJson: String = "",
    val updatedValuesJson: String = "",
    val reason: String = "",
    val clientSource: String = "android-client",
    @ServerTimestamp val timestamp: Timestamp? = null
) {
    @get:Exclude
    val actionEnum: AuditActionType
        get() = AuditActionType.fromStorage(action)
}

@Keep
@IgnoreExtraProperties
data class CompanyProfile(
    @DocumentId val id: String = "",
    val companyName: String = "",
    val displayName: String = "",
    val logoStoragePath: String = "",
    val status: String = "ACTIVE",
    val createdByUid: String = "",
    val legacyWorkspaceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CompanySiteProfile(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val siteName: String = "",
    val siteLocation: String = "",
    val status: String = "ACTIVE",
    val openingManDays: Int = 0,
    val openingManHours: Long = 0L,
    val openingWorkingDays: Int = 0,
    val legacyWorkspaceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Multi-company site member record preserving First-Aid capability metadata
 * (`canLogFirstAid` and `capabilities`) alongside `legacyRole` for backward compatibility.
 */
@Keep
@IgnoreExtraProperties
data class SiteMemberRecord(
    @DocumentId val id: String = "",
    val uid: String = "",
    val companyId: String = "",
    val siteId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = PlatformRole.SAFETY_OFFICER.storageValue,
    val status: String = "APPROVED",
    val capabilities: List<String> = emptyList(),
    val canLogFirstAid: Boolean = false,
    val legacyRole: String = "",
    val profilePhotoPath: String = "",
    val assignedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val roleEnum: PlatformRole
        get() = PlatformRole.fromStorage(role)

    @get:Exclude
    val hasFirstAidCapability: Boolean
        get() = canLogFirstAid || capabilities.contains("FIRST_AIDER") || legacyRole == WorkspaceRole.FIRST_AIDER.storageValue
}

/**
 * High-entropy, expiring, company/site-bound invitation token model.
 * Enforces >= 16-character URL-safe tokens, mandatory expiration timestamp, bounded uses,
 * and strictly non-admin assignable roles (`EHS_MANAGER`, `SAFETY_OFFICER`, `VIEWER`).
 */
@Keep
@IgnoreExtraProperties
data class CompanyInvitationToken(
    @DocumentId val token: String = "",
    val companyId: String = "",
    val siteId: String = "",
    val assignedRole: String = PlatformRole.SAFETY_OFFICER.storageValue,
    val active: Boolean = true,
    val maxUses: Int = 1,
    val usedCount: Int = 0,
    val expiresAt: Timestamp? = null,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object HighEntropyInviteTokenGenerator {
    private const val URL_SAFE_ALPHABET =
        "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
    private val secureRandom = SecureRandom()

    fun generate(length: Int = 24): String {
        val safeLen = length.coerceIn(16, 64)
        val sb = StringBuilder(safeLen)
        repeat(safeLen) {
            sb.append(URL_SAFE_ALPHABET[secureRandom.nextInt(URL_SAFE_ALPHABET.length)])
        }
        return sb.toString()
    }

    fun isValidToken(token: String): Boolean =
        token.length in 16..64 && token.matches(Regex("^[A-Za-z0-9_\\-]+$"))
}

/**
 * Documented, non-destructive mapping specification for a future separately-approved
 * migration from legacy `workspaces/{workspaceId}` to `companies/{companyId}/sites/{siteId}`.
 *
 * IMPORTANT: Phase 2 does NOT execute any migration writes.
 * Legacy `SUPERUSER` is NEVER automatically converted into `COMPANY_ADMIN`.
 */
data class LegacyWorkspaceMigrationPlan(
    val legacyWorkspaceId: String,
    val proposedCompanyId: String,
    val proposedSiteId: String,
    val companyProfile: CompanyProfile,
    val siteProfile: CompanySiteProfile,
    val requiresManualSuperuserAssignment: Boolean
)

object LegacyToMultiCompanyMigrationMapper {

    fun proposedCompanyId(workspaceId: String): String =
        "cmp_${workspaceId.trim().take(100)}"

    fun proposedSiteId(workspaceId: String): String =
        "site_${workspaceId.trim().take(100)}"

    fun planWorkspaceMapping(workspace: WorkspaceInfo): LegacyWorkspaceMigrationPlan {
        val companyId = proposedCompanyId(workspace.id)
        val siteId = proposedSiteId(workspace.id)
        return LegacyWorkspaceMigrationPlan(
            legacyWorkspaceId = workspace.id,
            proposedCompanyId = companyId,
            proposedSiteId = siteId,
            companyProfile = CompanyProfile(
                id = companyId,
                companyName = workspace.companyName,
                displayName = workspace.companyDisplayName.ifBlank { workspace.companyName },
                status = "ACTIVE",
                createdByUid = workspace.ownerUid,
                legacyWorkspaceId = workspace.id
            ),
            siteProfile = CompanySiteProfile(
                id = siteId,
                companyId = companyId,
                siteName = workspace.siteName,
                siteLocation = workspace.siteLocation,
                status = "ACTIVE",
                openingManDays = workspace.openingManDays,
                openingManHours = workspace.openingManHours,
                openingWorkingDays = workspace.openingWorkingDays,
                legacyWorkspaceId = workspace.id
            ),
            // Legacy SUPERUSER requires explicit Platform Super Admin approval before any Company Admin assignment.
            requiresManualSuperuserAssignment = true
        )
    }

    /**
     * Maps non-SUPERUSER legacy workspace members while strictly preserving First-Aid capability
     * metadata. Returns null for legacy SUPERUSER so it is never silently converted to Company Admin.
     */
    fun planSiteMemberMapping(
        member: WorkspaceMember,
        companyId: String,
        siteId: String,
        assignedByUid: String
    ): SiteMemberRecord? {
        if (member.roleEnum == WorkspaceRole.SUPERUSER) {
            return null
        }
        val mappedRole = when (member.roleEnum) {
            WorkspaceRole.MANAGER -> PlatformRole.EHS_MANAGER
            WorkspaceRole.OFFICER, WorkspaceRole.FIRST_AIDER -> PlatformRole.SAFETY_OFFICER
            WorkspaceRole.SUPERUSER -> return null
        }
        val isFirstAider = member.roleEnum == WorkspaceRole.FIRST_AIDER
        return SiteMemberRecord(
            id = member.effectiveUid,
            uid = member.effectiveUid,
            companyId = companyId,
            siteId = siteId,
            email = member.email,
            displayName = member.displayName,
            role = mappedRole.storageValue,
            status = member.status,
            capabilities = if (isFirstAider) listOf("FIRST_AIDER") else emptyList(),
            canLogFirstAid = isFirstAider,
            legacyRole = member.role,
            assignedByUid = assignedByUid
        )
    }
}
