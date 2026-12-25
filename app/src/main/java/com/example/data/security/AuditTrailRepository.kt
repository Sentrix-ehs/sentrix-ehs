package com.example.data.security

import android.content.Context
import com.example.data.firestore.FirestoreInstanceProvider
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Append-only client-side audit trail writer for multi-company EHS events.
 *
 * Writes immutable audit entries to:
 * - `/companies/{companyId}/auditLogs/{logId}` (company-level actions)
 * - `/companies/{companyId}/sites/{siteId}/auditLogs/{logId}` (site-level actions)
 *
 * IMPORTANT SECURITY LIMITATION:
 * Firestore Security Rules block any update or deletion of submitted audit documents
 * (`allow update, delete: if false`), and validate actor UID and server timestamp.
 * However, client-generated audit entries are NOT tamper-proof against a compromised client
 * skipping audit writes. Trusted server-side audit generation requires Cloud Functions or
 * another managed backend service (NOT activated in Phase 2).
 */
class AuditTrailRepository(context: Context) {

    private val db: FirebaseFirestore = FirestoreInstanceProvider.get(context)

    private fun requireActorUid(): String {
        val uid = Firebase.auth.currentUser?.uid?.trim()
        require(!uid.isNullOrBlank()) { "Authenticated user is required to record an audit entry." }
        return uid
    }

    suspend fun recordSiteAuditEvent(
        companyId: String,
        siteId: String,
        actorRole: PlatformRole,
        action: AuditActionType,
        entityType: String,
        recordId: String,
        previousValuesJson: String = "",
        updatedValuesJson: String = "",
        reason: String = ""
    ): Result<String> {
        val cleanCompanyId = companyId.trim()
        val cleanSiteId = siteId.trim()
        val cleanEntityType = entityType.trim().take(80)
        val cleanRecordId = recordId.trim().take(128)
        val cleanReason = reason.trim().take(500)

        if (cleanCompanyId.isEmpty() || cleanSiteId.isEmpty() || cleanEntityType.isEmpty() || cleanRecordId.isEmpty()) {
            return Result.failure(IllegalArgumentException("companyId, siteId, entityType, and recordId are required."))
        }
        if (requiresReason(action) && cleanReason.length < 3) {
            return Result.failure(IllegalArgumentException("A reason of at least 3 characters is required for ${action.storageValue}."))
        }

        val path = "companies/$cleanCompanyId/sites/$cleanSiteId/auditLogs"
        return try {
            val actorUid = requireActorUid()
            val actorEmail = Firebase.auth.currentUser?.email?.trim().orEmpty().take(200)
            val logId = "aud_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val payload = hashMapOf<String, Any>(
                "companyId" to cleanCompanyId,
                "siteId" to cleanSiteId,
                "actorUid" to actorUid,
                "actorEmail" to actorEmail,
                "actorRole" to actorRole.storageValue,
                "action" to action.storageValue,
                "entityType" to cleanEntityType.take(64),
                "recordId" to cleanRecordId,
                "previousValuesJson" to previousValuesJson.take(16000),
                "updatedValuesJson" to updatedValuesJson.take(16000),
                "reason" to cleanReason,
                "clientSource" to "android-client",
                "timestamp" to FieldValue.serverTimestamp()
            )
            db.collection("companies")
                .document(cleanCompanyId)
                .collection("sites")
                .document(cleanSiteId)
                .collection("auditLogs")
                .document(logId)
                .set(payload)
                .await()
            Result.success(logId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, path))
        }
    }

    suspend fun recordCompanyAuditEvent(
        companyId: String,
        actorRole: PlatformRole,
        action: AuditActionType,
        entityType: String,
        recordId: String,
        previousValuesJson: String = "",
        updatedValuesJson: String = "",
        reason: String = ""
    ): Result<String> {
        val cleanCompanyId = companyId.trim()
        val cleanEntityType = entityType.trim().take(80)
        val cleanRecordId = recordId.trim().take(128)
        val cleanReason = reason.trim().take(500)

        if (cleanCompanyId.isEmpty() || cleanEntityType.isEmpty() || cleanRecordId.isEmpty()) {
            return Result.failure(IllegalArgumentException("companyId, entityType, and recordId are required."))
        }
        if (requiresReason(action) && cleanReason.length < 3) {
            return Result.failure(IllegalArgumentException("A reason of at least 3 characters is required for ${action.storageValue}."))
        }

        val path = "companies/$cleanCompanyId/auditLogs"
        return try {
            val actorUid = requireActorUid()
            val actorEmail = Firebase.auth.currentUser?.email?.trim().orEmpty().take(200)
            val logId = "aud_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val payload = hashMapOf<String, Any>(
                "companyId" to cleanCompanyId,
                "siteId" to "",
                "actorUid" to actorUid,
                "actorEmail" to actorEmail,
                "actorRole" to actorRole.storageValue,
                "action" to action.storageValue,
                "entityType" to cleanEntityType.take(64),
                "recordId" to cleanRecordId,
                "previousValuesJson" to previousValuesJson.take(16000),
                "updatedValuesJson" to updatedValuesJson.take(16000),
                "reason" to cleanReason,
                "clientSource" to "android-client",
                "timestamp" to FieldValue.serverTimestamp()
            )
            db.collection("companies")
                .document(cleanCompanyId)
                .collection("auditLogs")
                .document(logId)
                .set(payload)
                .await()
            Result.success(logId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, path))
        }
    }

    private fun requiresReason(action: AuditActionType): Boolean =
        action == AuditActionType.REJECT ||
            action == AuditActionType.SOFT_DELETE ||
            action == AuditActionType.RESTORE ||
            action == AuditActionType.OVERRIDE_24H
}
