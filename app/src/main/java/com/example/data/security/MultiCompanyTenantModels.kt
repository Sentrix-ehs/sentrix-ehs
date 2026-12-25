package com.example.data.security

import android.content.Context
import androidx.annotation.Keep
import com.example.data.workspace.WorkspaceContext
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.net.URLDecoder

/**
 * Company-level administrative or viewer assignment stored at
 * `/companies/{companyId}/admins/{uid}`.
 */
@Keep
@IgnoreExtraProperties
data class CompanyAdminAssignment(
    @DocumentId val id: String = "",
    val uid: String = "",
    val companyId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = PlatformRole.VIEWER.storageValue,
    val status: String = "APPROVED",
    val assignedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val roleEnum: PlatformRole
        get() = PlatformRole.fromStorage(role)

    @get:Exclude
    val isApproved: Boolean
        get() = status == "APPROVED"
}

/**
 * Verified-email pre-approval roster entry stored at
 * `/companies/{companyId}/preApprovals/{emailKey}`.
 */
@Keep
@IgnoreExtraProperties
data class CompanyPreApprovalRecord(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val siteId: String = "",
    val email: String = "",
    val displayName: String = "",
    val assignedRole: String = PlatformRole.SAFETY_OFFICER.storageValue,
    val active: Boolean = true,
    val expiresAt: Timestamp? = null,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val roleEnum: PlatformRole
        get() = PlatformRole.fromStorage(assignedRole)
}

/**
 * Multi-company EHS collection catalog supported by the Soft-Delete Recovery & Audit Hub.
 */
enum class EhsCollectionSpec(
    val collectionName: String,
    val displayLabel: String,
    val isControlledReference: Boolean = false
) {
    OBSERVATIONS("observations", "Observations"),
    GOOD_PRACTICES("goodPractices", "Good Practices"),
    INCIDENTS("incidents", "Incidents"),
    NEAR_MISSES("nearMissRecords", "Near Miss"),
    CAPAS("capaRecords", "CAPA"),
    FIRST_AID("firstAidRecords", "First Aid"),
    PERMITS("permitRecords", "Work Permits"),
    CHECKLISTS("checklistRecords", "Checklists"),
    TBTS("tbtRecords", "Toolbox Talks"),
    KY_RECORDS("kyRecords", "K.Y. Sheets"),
    PPE_CERTS("ppeCertificates", "PPE Certificates"),
    TPI_CERTS("tpiCertificates", "TPI Certificates"),
    SAFETY_LIBRARY("safetyDocuments", "Safety Library", isControlledReference = true),
    SITE_REFERENCES("siteReferenceDocuments", "HIRA / JSA / WMS", isControlledReference = true)
}

/**
 * Presentation model for a soft-deleted multi-company EHS document preserving original payload
 * details alongside deletion metadata so authorized managers can inspect and restore it.
 */
data class SoftDeletedEhsRecord(
    val id: String,
    val companyId: String,
    val siteId: String,
    val collectionName: String,
    val titleSummary: String,
    val originalAuthorUid: String,
    val originalStatus: String,
    val deletedBy: String,
    val deletedAt: Timestamp?,
    val deletionReason: String,
    val rawSnapshotJson: String
)

/**
 * Unified switcher entry representing either a multi-company site or the user's legacy workspace.
 */
data class AuthorizedSiteEntry(
    val isLegacyWorkspace: Boolean,
    val companyId: String,
    val companyName: String,
    val companyStatus: String = "ACTIVE",
    val siteId: String,
    val siteName: String,
    val siteLocation: String,
    val role: PlatformRole,
    val legacyRoleLabel: String? = null,
    val hasFirstAidCapability: Boolean = false
) {
    val compositeKey: String
        get() = if (isLegacyWorkspace) "legacy:$siteId" else "saas:$companyId:$siteId"

    val effectiveRoleLabel: String
        get() = when {
            isLegacyWorkspace && !legacyRoleLabel.isNullOrBlank() -> legacyRoleLabel
            hasFirstAidCapability && role == PlatformRole.SAFETY_OFFICER -> "Safety Officer · First Aider"
            else -> role.displayLabel
        }
}

/**
 * Dual-mode active tenant context allowing seamless operation across existing legacy workspaces
 * and Phase 2+ multi-company sites without any forced data migration.
 */
sealed interface ActiveTenantContext {
    val displayCompanyName: String
    val displaySiteName: String
    val displayRoleLabel: String
    val isReadOnly: Boolean

    data class LegacyWorkspaceMode(
        val workspaceContext: WorkspaceContext
    ) : ActiveTenantContext {
        override val displayCompanyName: String
            get() = workspaceContext.workspace.companyName.ifBlank { "SENTRIX" }
        override val displaySiteName: String
            get() = workspaceContext.workspace.siteName
        override val displayRoleLabel: String
            get() = workspaceContext.currentRole.displayLabel
        override val isReadOnly: Boolean
            get() = false
    }

    data class MultiCompanySiteMode(
        val company: CompanyProfile,
        val site: CompanySiteProfile,
        val role: PlatformRole,
        val hasFirstAidCapability: Boolean
    ) : ActiveTenantContext {
        override val displayCompanyName: String
            get() = company.displayName.ifBlank { company.companyName }
        override val displaySiteName: String
            get() = site.siteName
        override val displayRoleLabel: String
            get() = if (hasFirstAidCapability && role == PlatformRole.SAFETY_OFFICER) {
                "Safety Officer · First Aider"
            } else {
                role.displayLabel
            }
        override val isReadOnly: Boolean
            get() = role == PlatformRole.VIEWER
    }
}

/**
 * State machine for high-entropy company site invitation lookup and redemption.
 */
sealed interface InviteRedemptionState {
    data object Idle : InviteRedemptionState
    data object Validating : InviteRedemptionState
    data class PreviewReady(
        val invite: CompanyInvitationToken,
        val companyName: String,
        val siteName: String
    ) : InviteRedemptionState
    data object Submitting : InviteRedemptionState
    data class Success(val message: String, val companyId: String, val siteId: String) : InviteRedemptionState
    data class Error(val message: String) : InviteRedemptionState
}

/**
 * Parsed high-entropy company invite input supporting `companyId:token`,
 * deep-link query form (`sentinelsafe://invite?companyId=...&token=...`), or explicit fields.
 */
data class ParsedCompanyInviteInput(
    val companyId: String,
    val token: String
)

object CompanyInviteParser {
    private val ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

    fun parseCombinedOrSeparate(
        combinedOrCompanyId: String,
        explicitToken: String = ""
    ): ParsedCompanyInviteInput? {
        val rawFirst = combinedOrCompanyId.trim()
        val rawSecond = explicitToken.trim()

        if (rawSecond.isNotEmpty()) {
            return validate(rawFirst, rawSecond)
        }

        // Format 1: companyId:token
        if (rawFirst.contains(":") && !rawFirst.startsWith("sentinelsafe://", ignoreCase = true)) {
            val parts = rawFirst.split(":", limit = 2)
            if (parts.size == 2) {
                return validate(parts[0].trim(), parts[1].trim())
            }
        }

        // Format 2: URI query params (?companyId=...&token=...)
        if (rawFirst.contains("companyId=") && rawFirst.contains("token=")) {
            val query = rawFirst.substringAfter("?", "")
            val params = query.split("&").mapNotNull { kv ->
                val idx = kv.indexOf('=')
                if (idx <= 0) null
                else URLDecoder.decode(kv.substring(0, idx), "UTF-8") to
                    URLDecoder.decode(kv.substring(idx + 1), "UTF-8")
            }.toMap()
            val cid = params["companyId"].orEmpty().trim()
            val tok = params["token"].orEmpty().trim()
            return validate(cid, tok)
        }

        return null
    }

    fun formatShareableCode(companyId: String, token: String): String =
        "${companyId.trim()}:${token.trim()}"

    fun validate(companyId: String, token: String): ParsedCompanyInviteInput? {
        if (!ID_REGEX.matches(companyId)) return null
        if (!HighEntropyInviteTokenGenerator.isValidToken(token)) return null
        return ParsedCompanyInviteInput(companyId = companyId, token = token)
    }
}

/**
 * Lightweight per-user local preference storing last selected dual-mode site context.
 * Security note: Never stores or trusts role/permission claims; live Firestore membership
 * is always verified before activating any multi-company site.
 */
data class SavedTenantSelection(
    val mode: String, // "LEGACY" or "MULTI_COMPANY"
    val companyId: String = "",
    val siteId: String = ""
)

class TenantSelectionPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(uid: String): SavedTenantSelection? {
        if (uid.isBlank()) return null
        val mode = prefs.getString(key(uid, "mode"), null) ?: return null
        val companyId = prefs.getString(key(uid, "companyId"), "").orEmpty()
        val siteId = prefs.getString(key(uid, "siteId"), "").orEmpty()
        return SavedTenantSelection(mode = mode, companyId = companyId, siteId = siteId)
    }

    fun saveLegacy(uid: String) {
        if (uid.isBlank()) return
        prefs.edit()
            .putString(key(uid, "mode"), MODE_LEGACY)
            .remove(key(uid, "companyId"))
            .remove(key(uid, "siteId"))
            .apply()
    }

    fun saveMultiCompanySite(uid: String, companyId: String, siteId: String) {
        if (uid.isBlank() || companyId.isBlank() || siteId.isBlank()) return
        prefs.edit()
            .putString(key(uid, "mode"), MODE_MULTI_COMPANY)
            .putString(key(uid, "companyId"), companyId)
            .putString(key(uid, "siteId"), siteId)
            .apply()
    }

    fun clear(uid: String) {
        if (uid.isBlank()) return
        prefs.edit()
            .remove(key(uid, "mode"))
            .remove(key(uid, "companyId"))
            .remove(key(uid, "siteId"))
            .apply()
    }

    private fun key(uid: String, field: String): String = "tenant_${uid}_$field"

    companion object {
        private const val PREFS_NAME = "sentinel_tenant_selection_prefs"
        const val MODE_LEGACY = "LEGACY"
        const val MODE_MULTI_COMPANY = "MULTI_COMPANY"
    }
}
