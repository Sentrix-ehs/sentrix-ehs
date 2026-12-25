package com.example.data.permits

import android.content.Context
import com.example.data.firestore.EhsRepository
import com.example.data.firestore.FirestoreInstanceProvider
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.media.EncodedPhoto
import com.example.data.model.ChecklistRecord
import com.example.data.model.EhsPhoto
import com.example.data.model.PermitModuleType
import com.example.data.model.PermitRecord
import com.example.data.model.PhotoKind
import com.example.data.model.TbtRecord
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

class FirestorePermitRepository(context: Context) {

    private val db: FirebaseFirestore = FirestoreInstanceProvider.get(context)
    private val tbtCol = db.collection("tbtRecords")
    private val permitCol = db.collection("permitRecords")
    private val checklistCol = db.collection("checklistRecords")
    private val ehsRepo = EhsRepository(context)
    private val notifRepo = WorkspaceNotificationRepository(context)

    fun observeTbts(workspaceId: String): Flow<List<TbtRecord>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList()); close(); return@callbackFlow
        }
        val reg = tbtCol.whereEqualTo("workspaceId", workspaceId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "tbtRecords")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { doc ->
                runCatching {
                    doc.toObject(TbtRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.copy(id = doc.id)
                }.getOrNull()
            }.orEmpty().sortedByDescending { it.serialNumber }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observePermits(workspaceId: String): Flow<List<PermitRecord>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList()); close(); return@callbackFlow
        }
        val reg = permitCol.whereEqualTo("workspaceId", workspaceId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "permitRecords")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { doc ->
                runCatching {
                    doc.toObject(PermitRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.copy(id = doc.id)
                }.getOrNull()
            }.orEmpty().sortedByDescending { it.serialNumber }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeChecklists(workspaceId: String): Flow<List<ChecklistRecord>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList()); close(); return@callbackFlow
        }
        val reg = checklistCol.whereEqualTo("workspaceId", workspaceId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "checklistRecords")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { doc ->
                runCatching {
                    doc.toObject(ChecklistRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.copy(id = doc.id)
                }.getOrNull()
            }.orEmpty().sortedByDescending { it.serialNumber }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun getPhotosByIds(photoIds: List<String>): Map<String, EhsPhoto> =
        ehsRepo.getPhotosByIds(photoIds)

    suspend fun createTbtOrChecklist(
        module: PermitModuleType,
        workspaceId: String,
        userId: String,
        submittedByName: String,
        nextSerial: Long,
        customSerial: String,
        date: String,
        description: String,
        location: String,
        photos: List<EncodedPhoto>
    ): Result<String> {
        val col = if (module == PermitModuleType.TBT) tbtCol else checklistCol
        val prefix = if (module == PermitModuleType.TBT) "tbt" else "chk"
        return try {
            val docId = "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val photoIds = ehsRepo.uploadPhotos(
                workspaceId, userId, module.collectionName, docId, PhotoKind.PERMIT_PHOTO, photos.take(10)
            ).getOrThrow()

            val payload = hashMapOf<String, Any>(
                "workspaceId" to workspaceId,
                "userId" to userId,
                "submittedByName" to submittedByName.take(150),
                "serialNumber" to nextSerial,
                "customSerial" to customSerial.trim().take(80),
                "date" to date,
                "description" to description.trim().take(2000),
                "location" to location.trim().take(200),
                "photoIds" to photoIds,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            col.document(docId).set(payload).await()

            val serialLabel = customSerial.trim().ifBlank { "${module.serialPrefix}-${nextSerial.toString().padStart(4, '0')}" }
            notifRepo.broadcast(
                workspaceId = workspaceId,
                actorUid = userId,
                actorName = submittedByName,
                moduleKey = if (module == PermitModuleType.TBT) NotificationModuleKey.TBT else NotificationModuleKey.CHECKLIST,
                actionType = NotificationActionType.UPLOADED,
                recordId = docId,
                recordTitle = "$serialLabel · $location",
                summaryText = description.trim().take(120)
            )
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, module.collectionName))
        }
    }

    suspend fun createPermit(
        workspaceId: String,
        userId: String,
        submittedByName: String,
        nextSerial: Long,
        customSerial: String,
        permitRequester: String,
        permitIssued: String,
        verifiedByEhs: String,
        location: String,
        date: String,
        photos: List<EncodedPhoto>
    ): Result<String> {
        return try {
            val docId = "prm_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val photoIds = ehsRepo.uploadPhotos(
                workspaceId, userId, "permitRecords", docId, PhotoKind.PERMIT_PHOTO, photos.take(10)
            ).getOrThrow()

            val payload = hashMapOf<String, Any>(
                "workspaceId" to workspaceId,
                "userId" to userId,
                "submittedByName" to submittedByName.take(150),
                "serialNumber" to nextSerial,
                "customSerial" to customSerial.trim().take(80),
                "permitRequester" to permitRequester.trim().take(200),
                "permitIssued" to permitIssued.trim().take(200),
                "verifiedByEhs" to verifiedByEhs.trim().take(200),
                "location" to location.trim().take(200),
                "date" to date,
                "photoIds" to photoIds,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            permitCol.document(docId).set(payload).await()

            val serialLabel = customSerial.trim().ifBlank { "PERM-${nextSerial.toString().padStart(4, '0')}" }
            notifRepo.broadcast(
                workspaceId = workspaceId,
                actorUid = userId,
                actorName = submittedByName,
                moduleKey = NotificationModuleKey.PERMIT,
                actionType = NotificationActionType.UPLOADED,
                recordId = docId,
                recordTitle = "$serialLabel · $location",
                summaryText = "Requester: $permitRequester · Verified by $verifiedByEhs"
            )
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, "permitRecords"))
        }
    }

    suspend fun updateTbtOrChecklist(
        module: PermitModuleType,
        recordId: String,
        workspaceId: String,
        actorUid: String,
        actorName: String,
        customSerial: String,
        date: String,
        description: String,
        location: String,
        keptPhotoIds: List<String>,
        newPhotos: List<EncodedPhoto>
    ): Result<Unit> {
        val col = if (module == PermitModuleType.TBT) tbtCol else checklistCol
        return try {
            val remainingSlots = (10 - keptPhotoIds.size).coerceAtLeast(0)
            val uploadedIds = if (newPhotos.isNotEmpty() && remainingSlots > 0) {
                ehsRepo.uploadPhotos(
                    workspaceId, actorUid, module.collectionName, recordId, PhotoKind.PERMIT_PHOTO, newPhotos.take(remainingSlots)
                ).getOrThrow()
            } else emptyList()
            val mergedPhotoIds = (keptPhotoIds + uploadedIds).take(10)

            val updates = hashMapOf<String, Any>(
                "customSerial" to customSerial.trim().take(80),
                "date" to date,
                "description" to description.trim().take(2000),
                "location" to location.trim().take(200),
                "photoIds" to mergedPhotoIds,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            col.document(recordId).update(updates).await()

            notifRepo.broadcast(
                workspaceId = workspaceId,
                actorUid = actorUid,
                actorName = actorName,
                moduleKey = if (module == PermitModuleType.TBT) NotificationModuleKey.TBT else NotificationModuleKey.CHECKLIST,
                actionType = NotificationActionType.UPDATED,
                recordId = recordId,
                recordTitle = "${customSerial.trim().ifBlank { module.tabLabel }} · $location",
                summaryText = description.trim().take(120)
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "${module.collectionName}/$recordId"))
        }
    }

    suspend fun updatePermit(
        recordId: String,
        workspaceId: String,
        actorUid: String,
        actorName: String,
        customSerial: String,
        permitRequester: String,
        permitIssued: String,
        verifiedByEhs: String,
        location: String,
        date: String,
        keptPhotoIds: List<String>,
        newPhotos: List<EncodedPhoto>
    ): Result<Unit> {
        return try {
            val remainingSlots = (10 - keptPhotoIds.size).coerceAtLeast(0)
            val uploadedIds = if (newPhotos.isNotEmpty() && remainingSlots > 0) {
                ehsRepo.uploadPhotos(
                    workspaceId, actorUid, "permitRecords", recordId, PhotoKind.PERMIT_PHOTO, newPhotos.take(remainingSlots)
                ).getOrThrow()
            } else emptyList()
            val mergedPhotoIds = (keptPhotoIds + uploadedIds).take(10)

            val updates = hashMapOf<String, Any>(
                "customSerial" to customSerial.trim().take(80),
                "permitRequester" to permitRequester.trim().take(200),
                "permitIssued" to permitIssued.trim().take(200),
                "verifiedByEhs" to verifiedByEhs.trim().take(200),
                "location" to location.trim().take(200),
                "date" to date,
                "photoIds" to mergedPhotoIds,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            permitCol.document(recordId).update(updates).await()

            notifRepo.broadcast(
                workspaceId = workspaceId,
                actorUid = actorUid,
                actorName = actorName,
                moduleKey = NotificationModuleKey.PERMIT,
                actionType = NotificationActionType.UPDATED,
                recordId = recordId,
                recordTitle = "${customSerial.trim().ifBlank { "Work Permit" }} · $location",
                summaryText = "Updated · Req: $permitRequester · Verified by $verifiedByEhs"
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "permitRecords/$recordId"))
        }
    }

    suspend fun deleteRecord(module: PermitModuleType, recordId: String, workspaceId: String = ""): Result<Unit> {
        val col = when (module) {
            PermitModuleType.TBT -> tbtCol
            PermitModuleType.PERMIT -> permitCol
            PermitModuleType.CHECKLIST -> checklistCol
        }
        return try {
            col.document(recordId).delete().await()
            if (workspaceId.isNotBlank()) {
                notifRepo.deleteByRecordId(workspaceId, recordId)
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "${module.collectionName}/$recordId"))
        }
    }
}
