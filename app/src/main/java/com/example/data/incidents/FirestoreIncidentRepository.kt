package com.example.data.incidents

import android.content.Context
import com.example.data.firestore.EhsRepository
import com.example.data.firestore.FirestoreInstanceProvider
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.media.EncodedPhoto
import com.example.data.model.EhsPhoto
import com.example.data.model.PhotoKind
import com.example.data.notifications.NotificationActionType
import com.example.data.notifications.NotificationModuleKey
import com.example.data.notifications.WorkspaceNotificationRepository
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreIncidentRepository(context: Context) {

    private val db: FirebaseFirestore = FirestoreInstanceProvider.get(context)
    private val nearMissCol = db.collection("nearMissRecords")
    private val capaCol = db.collection("capaRecords")
    private val firstAidCol = db.collection("firstAidRecords")
    private val ehsRepo = EhsRepository(context)
    private val notifRepo = WorkspaceNotificationRepository(context)

    fun observeNearMisses(workspaceId: String): Flow<List<NearMissRecord>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList()); close(); return@callbackFlow
        }
        val reg = nearMissCol.whereEqualTo("workspaceId", workspaceId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "nearMissRecords")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { parseNearMiss(it) }.orEmpty().sortedByDescending { it.serialNumber }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeCapas(workspaceId: String): Flow<List<CapaRecord>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList()); close(); return@callbackFlow
        }
        val reg = capaCol.whereEqualTo("workspaceId", workspaceId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "capaRecords")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { parseCapa(it) }.orEmpty().sortedByDescending { it.serialNumber }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeFirstAids(workspaceId: String): Flow<List<FirstAidRecord>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList()); close(); return@callbackFlow
        }
        val reg = firstAidCol.whereEqualTo("workspaceId", workspaceId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "firstAidRecords")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { parseFirstAid(it) }.orEmpty().sortedByDescending { it.serialNumber }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun getPhotosByIds(ids: List<String>): Map<String, EhsPhoto> = ehsRepo.getPhotosByIds(ids)

    suspend fun saveNearMiss(
        existing: NearMissRecord?,
        workspaceId: String,
        userId: String,
        submittedByName: String,
        nextSerial: Long,
        customSerial: String,
        date: String,
        time: String,
        title: String,
        location: String,
        department: String,
        reportedBy: String,
        severity: IncidentSeverity,
        status: IncidentStatus,
        description: String,
        details: NearMissDetails
    ): Result<String> {
        return try {
            val detailsJson = IncidentJsonCodec.encodeNearMissDetails(details).take(59_500)
            if (existing == null) {
                val docId = "nm_${UUID.randomUUID().toString().replace("-", "").take(14)}"
                val payload = hashMapOf<String, Any>(
                    "workspaceId" to workspaceId,
                    "userId" to userId,
                    "submittedByName" to submittedByName.take(150),
                    "serialNumber" to nextSerial,
                    "customSerial" to customSerial.trim().take(80),
                    "date" to date,
                    "time" to time.trim().take(40),
                    "title" to title.trim().take(300),
                    "location" to location.trim().take(200),
                    "department" to department.trim().take(150),
                    "reportedBy" to reportedBy.trim().ifBlank { submittedByName }.take(150),
                    "severity" to severity.key,
                    "status" to status.key,
                    "description" to description.trim().take(4000),
                    "detailsJson" to detailsJson,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                nearMissCol.document(docId).set(payload).await()
                val label = customSerial.trim().ifBlank { "NM-${nextSerial.toString().padStart(4, '0')}" }
                notifRepo.broadcast(
                    workspaceId, userId, submittedByName,
                    NotificationModuleKey.NEAR_MISS, NotificationActionType.UPLOADED,
                    docId, "$label · $title", "$location · Severity: ${severity.label}"
                )
                Result.success(docId)
            } else {
                val updates = hashMapOf<String, Any>(
                    "customSerial" to customSerial.trim().take(80),
                    "date" to date,
                    "time" to time.trim().take(40),
                    "title" to title.trim().take(300),
                    "location" to location.trim().take(200),
                    "department" to department.trim().take(150),
                    "reportedBy" to reportedBy.trim().take(150),
                    "severity" to severity.key,
                    "status" to status.key,
                    "description" to description.trim().take(4000),
                    "detailsJson" to detailsJson,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                nearMissCol.document(existing.id).update(updates).await()
                notifRepo.broadcast(
                    workspaceId, userId, submittedByName,
                    NotificationModuleKey.NEAR_MISS, NotificationActionType.UPDATED,
                    existing.id, "${existing.formattedSerial} · $title", "Status: ${status.label}"
                )
                Result.success(existing.id)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, "nearMissRecords"))
        }
    }

    suspend fun saveCapa(
        existing: CapaRecord?,
        workspaceId: String,
        userId: String,
        submittedByName: String,
        nextSerial: Long,
        customSerial: String,
        linkedSourceType: String,
        linkedSourceId: String,
        linkedSourceSerial: String,
        title: String,
        dateRaised: String,
        location: String,
        severity: IncidentSeverity,
        status: IncidentStatus,
        problemStatement: String,
        details: CapaDetails
    ): Result<String> {
        return try {
            val detailsJson = IncidentJsonCodec.encodeCapaDetails(details).take(59_500)
            if (existing == null) {
                val docId = "capa_${UUID.randomUUID().toString().replace("-", "").take(14)}"
                val payload = hashMapOf<String, Any>(
                    "workspaceId" to workspaceId,
                    "userId" to userId,
                    "submittedByName" to submittedByName.take(150),
                    "serialNumber" to nextSerial,
                    "customSerial" to customSerial.trim().take(80),
                    "linkedSourceType" to linkedSourceType.trim().take(60),
                    "linkedSourceId" to linkedSourceId.trim().take(128),
                    "linkedSourceSerial" to linkedSourceSerial.trim().take(80),
                    "title" to title.trim().take(300),
                    "dateRaised" to dateRaised,
                    "location" to location.trim().take(200),
                    "severity" to severity.key,
                    "status" to status.key,
                    "problemStatement" to problemStatement.trim().take(4000),
                    "detailsJson" to detailsJson,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                capaCol.document(docId).set(payload).await()
                val label = customSerial.trim().ifBlank { "CAPA-${nextSerial.toString().padStart(4, '0')}" }
                notifRepo.broadcast(
                    workspaceId, userId, submittedByName,
                    NotificationModuleKey.CAPA, NotificationActionType.UPLOADED,
                    docId, "$label · $title", "$location · Severity: ${severity.label}"
                )
                Result.success(docId)
            } else {
                val updates = hashMapOf<String, Any>(
                    "customSerial" to customSerial.trim().take(80),
                    "linkedSourceType" to linkedSourceType.trim().take(60),
                    "linkedSourceId" to linkedSourceId.trim().take(128),
                    "linkedSourceSerial" to linkedSourceSerial.trim().take(80),
                    "title" to title.trim().take(300),
                    "dateRaised" to dateRaised,
                    "location" to location.trim().take(200),
                    "severity" to severity.key,
                    "status" to status.key,
                    "problemStatement" to problemStatement.trim().take(4000),
                    "detailsJson" to detailsJson,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                capaCol.document(existing.id).update(updates).await()
                notifRepo.broadcast(
                    workspaceId, userId, submittedByName,
                    NotificationModuleKey.CAPA, NotificationActionType.UPDATED,
                    existing.id, "${existing.formattedSerial} · $title", "Status: ${status.label}"
                )
                Result.success(existing.id)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, "capaRecords"))
        }
    }

    suspend fun saveFirstAid(
        existing: FirstAidRecord?,
        workspaceId: String,
        userId: String,
        submittedByName: String,
        nextSerial: Long,
        customSerial: String,
        date: String,
        time: String,
        location: String,
        injuredPersonName: String,
        companyTeam: String,
        workerRole: String,
        injuryType: String,
        bodyPart: String,
        incidentDescription: String,
        treatmentGiven: String,
        firstAiderName: String,
        referralOutcome: FirstAidOutcome,
        returnToWorkStatus: String,
        followUpNotes: String,
        keptBeforeIds: List<String>,
        newBeforePhotos: List<EncodedPhoto>,
        keptAfterIds: List<String>,
        newAfterPhotos: List<EncodedPhoto>
    ): Result<String> {
        return try {
            val docId = existing?.id ?: "fa_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val uploadedBefore = ehsRepo.uploadPhotos(
                workspaceId, userId, "firstAidRecords", docId, PhotoKind.FIRST_AID_BEFORE,
                newBeforePhotos.take((4 - keptBeforeIds.size).coerceAtLeast(0))
            ).getOrThrow()
            val uploadedAfter = ehsRepo.uploadPhotos(
                workspaceId, userId, "firstAidRecords", docId, PhotoKind.FIRST_AID_AFTER,
                newAfterPhotos.take((4 - keptAfterIds.size).coerceAtLeast(0))
            ).getOrThrow()

            val finalBefore = (keptBeforeIds + uploadedBefore).take(4)
            val finalAfter = (keptAfterIds + uploadedAfter).take(4)

            if (existing == null) {
                val payload = hashMapOf<String, Any>(
                    "workspaceId" to workspaceId,
                    "userId" to userId,
                    "submittedByName" to submittedByName.take(150),
                    "serialNumber" to nextSerial,
                    "customSerial" to customSerial.trim().take(80),
                    "date" to date,
                    "time" to time.trim().take(40),
                    "location" to location.trim().take(200),
                    "injuredPersonName" to injuredPersonName.trim().take(150),
                    "companyTeam" to companyTeam.trim().take(150),
                    "workerRole" to workerRole.trim().take(150),
                    "injuryType" to injuryType.trim().take(150),
                    "bodyPart" to bodyPart.trim().take(150),
                    "incidentDescription" to incidentDescription.trim().take(3000),
                    "treatmentGiven" to treatmentGiven.trim().take(3000),
                    "firstAiderName" to firstAiderName.trim().ifBlank { submittedByName }.take(150),
                    "referralOutcome" to referralOutcome.key,
                    "returnToWorkStatus" to returnToWorkStatus.trim().take(150),
                    "followUpNotes" to followUpNotes.trim().take(2000),
                    "beforePhotoIds" to finalBefore,
                    "afterPhotoIds" to finalAfter,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                firstAidCol.document(docId).set(payload).await()
                val label = customSerial.trim().ifBlank { "FA-${nextSerial.toString().padStart(4, '0')}" }
                notifRepo.broadcast(
                    workspaceId, userId, submittedByName,
                    NotificationModuleKey.FIRST_AID, NotificationActionType.UPLOADED,
                    docId, "$label · $injuryType", "$injuredPersonName at $location (${referralOutcome.label})"
                )
                Result.success(docId)
            } else {
                val updates = hashMapOf<String, Any>(
                    "customSerial" to customSerial.trim().take(80),
                    "date" to date,
                    "time" to time.trim().take(40),
                    "location" to location.trim().take(200),
                    "injuredPersonName" to injuredPersonName.trim().take(150),
                    "companyTeam" to companyTeam.trim().take(150),
                    "workerRole" to workerRole.trim().take(150),
                    "injuryType" to injuryType.trim().take(150),
                    "bodyPart" to bodyPart.trim().take(150),
                    "incidentDescription" to incidentDescription.trim().take(3000),
                    "treatmentGiven" to treatmentGiven.trim().take(3000),
                    "firstAiderName" to firstAiderName.trim().take(150),
                    "referralOutcome" to referralOutcome.key,
                    "returnToWorkStatus" to returnToWorkStatus.trim().take(150),
                    "followUpNotes" to followUpNotes.trim().take(2000),
                    "beforePhotoIds" to finalBefore,
                    "afterPhotoIds" to finalAfter,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                firstAidCol.document(docId).update(updates).await()
                notifRepo.broadcast(
                    workspaceId, userId, submittedByName,
                    NotificationModuleKey.FIRST_AID, NotificationActionType.UPDATED,
                    docId, "${existing.formattedSerial} · $injuryType", "Updated case for $injuredPersonName"
                )
                Result.success(docId)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, "firstAidRecords"))
        }
    }

    suspend fun deleteNearMiss(id: String, workspaceId: String = ""): Result<Unit> =
        deleteFrom(nearMissCol, "nearMissRecords", id, workspaceId)
    suspend fun deleteCapa(id: String, workspaceId: String = ""): Result<Unit> =
        deleteFrom(capaCol, "capaRecords", id, workspaceId)
    suspend fun deleteFirstAid(id: String, workspaceId: String = ""): Result<Unit> =
        deleteFrom(firstAidCol, "firstAidRecords", id, workspaceId)

    private suspend fun deleteFrom(
        col: com.google.firebase.firestore.CollectionReference,
        name: String,
        id: String,
        workspaceId: String
    ): Result<Unit> {
        return try {
            col.document(id).delete().await()
            if (workspaceId.isNotBlank()) {
                notifRepo.deleteByRecordId(workspaceId, id)
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "$name/$id"))
        }
    }

    private fun parseNearMiss(doc: DocumentSnapshot): NearMissRecord? {
        if (!doc.exists()) return null
        return runCatching {
            NearMissRecord(
                id = doc.id,
                workspaceId = doc.getString("workspaceId").orEmpty(),
                userId = doc.getString("userId").orEmpty(),
                submittedByName = doc.getString("submittedByName").orEmpty(),
                serialNumber = doc.getLong("serialNumber") ?: 1L,
                customSerial = doc.getString("customSerial"),
                date = doc.getString("date").orEmpty(),
                time = doc.getString("time").orEmpty(),
                title = doc.getString("title").orEmpty(),
                location = doc.getString("location").orEmpty(),
                department = doc.getString("department").orEmpty(),
                reportedBy = doc.getString("reportedBy").orEmpty(),
                severity = IncidentSeverity.fromKey(doc.getString("severity")),
                status = IncidentStatus.fromKey(doc.getString("status")),
                description = doc.getString("description").orEmpty(),
                details = IncidentJsonCodec.decodeNearMissDetails(doc.getString("detailsJson")),
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L,
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
            )
        }.getOrNull()
    }

    private fun parseCapa(doc: DocumentSnapshot): CapaRecord? {
        if (!doc.exists()) return null
        return runCatching {
            CapaRecord(
                id = doc.id,
                workspaceId = doc.getString("workspaceId").orEmpty(),
                userId = doc.getString("userId").orEmpty(),
                submittedByName = doc.getString("submittedByName").orEmpty(),
                serialNumber = doc.getLong("serialNumber") ?: 1L,
                customSerial = doc.getString("customSerial"),
                linkedSourceType = doc.getString("linkedSourceType").orEmpty(),
                linkedSourceId = doc.getString("linkedSourceId").orEmpty(),
                linkedSourceSerial = doc.getString("linkedSourceSerial").orEmpty(),
                title = doc.getString("title").orEmpty(),
                dateRaised = doc.getString("dateRaised").orEmpty(),
                location = doc.getString("location").orEmpty(),
                severity = IncidentSeverity.fromKey(doc.getString("severity")),
                status = IncidentStatus.fromKey(doc.getString("status")),
                problemStatement = doc.getString("problemStatement").orEmpty(),
                details = IncidentJsonCodec.decodeCapaDetails(doc.getString("detailsJson")),
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L,
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
            )
        }.getOrNull()
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseFirstAid(doc: DocumentSnapshot): FirstAidRecord? {
        if (!doc.exists()) return null
        return runCatching {
            FirstAidRecord(
                id = doc.id,
                workspaceId = doc.getString("workspaceId").orEmpty(),
                userId = doc.getString("userId").orEmpty(),
                submittedByName = doc.getString("submittedByName").orEmpty(),
                serialNumber = doc.getLong("serialNumber") ?: 1L,
                customSerial = doc.getString("customSerial"),
                date = doc.getString("date").orEmpty(),
                time = doc.getString("time").orEmpty(),
                location = doc.getString("location").orEmpty(),
                injuredPersonName = doc.getString("injuredPersonName").orEmpty(),
                companyTeam = doc.getString("companyTeam").orEmpty(),
                workerRole = doc.getString("workerRole").orEmpty(),
                injuryType = doc.getString("injuryType").orEmpty(),
                bodyPart = doc.getString("bodyPart").orEmpty(),
                incidentDescription = doc.getString("incidentDescription").orEmpty(),
                treatmentGiven = doc.getString("treatmentGiven").orEmpty(),
                firstAiderName = doc.getString("firstAiderName").orEmpty(),
                referralOutcome = FirstAidOutcome.fromKey(doc.getString("referralOutcome")),
                returnToWorkStatus = doc.getString("returnToWorkStatus").orEmpty(),
                followUpNotes = doc.getString("followUpNotes").orEmpty(),
                beforePhotoIds = (doc.get("beforePhotoIds") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                afterPhotoIds = (doc.get("afterPhotoIds") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L,
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
            )
        }.getOrNull()
    }
}
