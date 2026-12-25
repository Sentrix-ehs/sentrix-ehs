package com.example.data.firestore

import android.content.Context
import com.example.data.media.EncodedPhoto
import com.example.data.model.EhsObservation
import com.example.data.model.EhsPhoto
import com.example.data.model.GoodPractice
import com.example.data.model.ObservationStatus
import com.example.data.model.ObservationType
import com.example.data.model.PhotoKind
import com.example.data.notifications.NotificationActionType
import com.example.data.notifications.NotificationModuleKey
import com.example.data.notifications.WorkspaceNotificationRepository
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class EhsRepository(context: Context) {

    private val db: FirebaseFirestore = FirestoreInstanceProvider.get(context)
    private val observationsCol = db.collection("observations")
    private val goodPracticesCol = db.collection("goodPractices")
    private val photosCol = db.collection("ehsPhotos")
    private val notifRepo = WorkspaceNotificationRepository(context)

    companion object {
        private val sharedPhotoCache = ConcurrentHashMap<String, EhsPhoto>()
    }

    private val photoCache: ConcurrentHashMap<String, EhsPhoto> get() = sharedPhotoCache

    fun observeObservations(workspaceId: String): Flow<List<EhsObservation>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = observationsCol
            .whereEqualTo("workspaceId", workspaceId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "observations")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            EhsObservation::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(id = doc.id)
                    }.getOrNull()
                }.orEmpty().sortedByDescending { it.serialNumber }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeGoodPractices(workspaceId: String): Flow<List<GoodPractice>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = goodPracticesCol
            .whereEqualTo("workspaceId", workspaceId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "goodPractices")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            GoodPractice::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(id = doc.id)
                    }.getOrNull()
                }.orEmpty().sortedByDescending { it.serialNumber }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun uploadPhotos(
        workspaceId: String,
        userId: String,
        parentCollection: String,
        parentId: String,
        kind: PhotoKind,
        photos: List<EncodedPhoto>
    ): Result<List<String>> {
        return try {
            val ids = mutableListOf<String>()
            for (photo in photos) {
                val photoId = "ph_${UUID.randomUUID().toString().replace("-", "").take(14)}"
                val payload = hashMapOf<String, Any>(
                    "workspaceId" to workspaceId,
                    "userId" to userId,
                    "parentCollection" to parentCollection,
                    "parentId" to parentId,
                    "kind" to kind.storageValue,
                    "mimeType" to "image/jpeg",
                    "width" to photo.width.coerceIn(1, 2048),
                    "height" to photo.height.coerceIn(1, 2048),
                    "dataBase64" to photo.base64,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                photosCol.document(photoId).set(payload).await()
                photoCache[photoId] = EhsPhoto(
                    id = photoId,
                    workspaceId = workspaceId,
                    userId = userId,
                    parentCollection = parentCollection,
                    parentId = parentId,
                    kind = kind.storageValue,
                    width = photo.width.toLong(),
                    height = photo.height.toLong(),
                    dataBase64 = photo.base64
                )
                ids.add(photoId)
            }
            Result.success(ids)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, "ehsPhotos"))
        }
    }

    private fun parsePhotoSnapshot(snap: DocumentSnapshot): EhsPhoto? {
        if (!snap.exists()) return null
        val fromObject = runCatching {
            snap.toObject(
                EhsPhoto::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.copy(id = snap.id)
        }.getOrNull()
        if (fromObject != null && fromObject.dataBase64.isNotBlank()) {
            return fromObject
        }
        val rawB64 = snap.getString("dataBase64")?.takeIf { it.isNotBlank() }
            ?: snap.getString("base64")?.takeIf { it.isNotBlank() }
            ?: return fromObject
        return EhsPhoto(
            id = snap.id,
            workspaceId = snap.getString("workspaceId").orEmpty(),
            userId = snap.getString("userId").orEmpty(),
            parentCollection = snap.getString("parentCollection").orEmpty(),
            parentId = snap.getString("parentId").orEmpty(),
            kind = snap.getString("kind") ?: PhotoKind.OPEN.storageValue,
            mimeType = snap.getString("mimeType") ?: "image/jpeg",
            width = snap.getLong("width") ?: 0L,
            height = snap.getLong("height") ?: 0L,
            dataBase64 = rawB64
        )
    }

    suspend fun getPhoto(photoId: String): EhsPhoto? {
        val trimmed = photoId.trim()
        if (trimmed.isBlank()) return null
        photoCache[trimmed]?.takeIf { it.dataBase64.isNotBlank() }?.let { return it }
        return try {
            val defaultSnap = photosCol.document(trimmed).get().await()
            var photo = parsePhotoSnapshot(defaultSnap)
            if (photo == null || photo.dataBase64.isBlank()) {
                val serverSnap = runCatching {
                    photosCol.document(trimmed).get(Source.SERVER).await()
                }.getOrNull()
                if (serverSnap != null) {
                    photo = parsePhotoSnapshot(serverSnap) ?: photo
                }
            }
            if (photo != null && photo.dataBase64.isNotBlank()) {
                photoCache[trimmed] = photo
            }
            photo
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "ehsPhotos/$trimmed")
            null
        }
    }

    suspend fun getPhotosByIds(photoIds: List<String>): Map<String, EhsPhoto> = coroutineScope {
        val uniqueIds = photoIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (uniqueIds.isEmpty()) return@coroutineScope emptyMap()
        val fetched = uniqueIds.map { id ->
            async { id to getPhoto(id) }
        }.awaitAll()
        val result = linkedMapOf<String, EhsPhoto>()
        for ((id, photo) in fetched) {
            if (photo != null && photo.dataBase64.isNotBlank()) {
                result[id] = photo
            }
        }
        result
    }

    suspend fun createObservation(
        workspaceId: String,
        userId: String,
        submittedByName: String,
        nextSerial: Long,
        observationDate: String,
        observationType: ObservationType,
        description: String,
        category: String,
        areaLocation: String,
        subcontractorName: String,
        responsiblePerson: String,
        correctiveMeasure: String,
        complianceDate: String,
        status: ObservationStatus,
        reportedBy: String,
        remarks: String,
        openPhotos: List<EncodedPhoto>,
        closingPhotos: List<EncodedPhoto>
    ): Result<String> {
        return try {
            val docId = "obs_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val openIds = uploadPhotos(workspaceId, userId, "observations", docId, PhotoKind.OPEN, openPhotos.take(6)).getOrThrow()
            val closingIds = uploadPhotos(workspaceId, userId, "observations", docId, PhotoKind.CLOSING, closingPhotos.take(6)).getOrThrow()

            val payload = hashMapOf<String, Any>(
                "workspaceId" to workspaceId,
                "userId" to userId,
                "submittedByName" to submittedByName.take(150),
                "serialNumber" to nextSerial,
                "observationDate" to observationDate,
                "observationType" to observationType.storageValue,
                "openPhotoIds" to openIds,
                "description" to description.trim().take(2000),
                "category" to category.trim().take(100),
                "areaLocation" to areaLocation.trim().take(200),
                "subcontractorName" to subcontractorName.trim().take(200),
                "responsiblePerson" to responsiblePerson.trim().take(150),
                "correctiveMeasure" to correctiveMeasure.trim().take(2000),
                "closingPhotoIds" to closingIds,
                "complianceDate" to complianceDate,
                "status" to status.storageValue,
                "reportedBy" to reportedBy.trim().ifBlank { submittedByName }.take(150),
                "remarks" to remarks.trim().take(1500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            observationsCol.document(docId).set(payload).await()

            val serialLabel = "OBS-${nextSerial.toString().padStart(4, '0')}"
            notifRepo.broadcast(
                workspaceId = workspaceId,
                actorUid = userId,
                actorName = submittedByName,
                moduleKey = NotificationModuleKey.OBSERVATION,
                actionType = NotificationActionType.UPLOADED,
                recordId = docId,
                recordTitle = "$serialLabel · $category",
                summaryText = "$areaLocation — ${description.trim().take(120)}"
            )
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, "observations"))
        }
    }

    suspend fun updateObservation(
        existing: EhsObservation,
        actorUid: String,
        actorName: String,
        observationDate: String,
        observationType: ObservationType,
        description: String,
        category: String,
        areaLocation: String,
        subcontractorName: String,
        responsiblePerson: String,
        correctiveMeasure: String,
        complianceDate: String,
        status: ObservationStatus,
        reportedBy: String,
        remarks: String,
        keptOpenPhotoIds: List<String>,
        newOpenPhotos: List<EncodedPhoto>,
        keptClosingPhotoIds: List<String>,
        newClosingPhotos: List<EncodedPhoto>
    ): Result<Unit> {
        return try {
            val uploadedOpen = uploadPhotos(
                existing.workspaceId, actorUid, "observations", existing.id, PhotoKind.OPEN,
                newOpenPhotos.take((6 - keptOpenPhotoIds.size).coerceAtLeast(0))
            ).getOrThrow()
            val uploadedClosing = uploadPhotos(
                existing.workspaceId, actorUid, "observations", existing.id, PhotoKind.CLOSING,
                newClosingPhotos.take((6 - keptClosingPhotoIds.size).coerceAtLeast(0))
            ).getOrThrow()

            val finalOpen = (keptOpenPhotoIds + uploadedOpen).take(6)
            val finalClosing = (keptClosingPhotoIds + uploadedClosing).take(6)

            val updates: Map<String, Any> = if (existing.statusEnum == ObservationStatus.CLOSED) {
                hashMapOf(
                    "closingPhotoIds" to finalClosing,
                    "complianceDate" to complianceDate,
                    "remarks" to remarks.trim().take(1500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                hashMapOf(
                    "observationDate" to observationDate,
                    "observationType" to observationType.storageValue,
                    "openPhotoIds" to finalOpen,
                    "description" to description.trim().take(2000),
                    "category" to category.trim().take(100),
                    "areaLocation" to areaLocation.trim().take(200),
                    "subcontractorName" to subcontractorName.trim().take(200),
                    "responsiblePerson" to responsiblePerson.trim().take(150),
                    "correctiveMeasure" to correctiveMeasure.trim().take(2000),
                    "closingPhotoIds" to finalClosing,
                    "complianceDate" to complianceDate,
                    "status" to status.storageValue,
                    "reportedBy" to reportedBy.trim().ifBlank { existing.reportedBy }.take(150),
                    "remarks" to remarks.trim().take(1500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            observationsCol.document(existing.id).update(updates).await()

            notifRepo.broadcast(
                workspaceId = existing.workspaceId,
                actorUid = actorUid,
                actorName = actorName,
                moduleKey = NotificationModuleKey.OBSERVATION,
                actionType = if (existing.statusEnum != status) NotificationActionType.STATUS_CHANGED else NotificationActionType.UPDATED,
                recordId = existing.id,
                recordTitle = "${existing.formattedSerial} · ${status.displayLabel}",
                summaryText = "$areaLocation — ${description.trim().take(120)}"
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "observations/${existing.id}"))
        }
    }

    suspend fun deleteObservation(observation: EhsObservation): Result<Unit> {
        return try {
            observationsCol.document(observation.id).delete().await()
            notifRepo.deleteByRecordId(observation.workspaceId, observation.id)
            (observation.openPhotoIds + observation.closingPhotoIds).forEach { id ->
                runCatching { photosCol.document(id).delete().await() }
                photoCache.remove(id)
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "observations/${observation.id}"))
        }
    }

    suspend fun createGoodPractice(
        workspaceId: String,
        userId: String,
        submittedByName: String,
        nextSerial: Long,
        practiceDate: String,
        description: String,
        observedBy: String,
        remarks: String,
        photos: List<EncodedPhoto>
    ): Result<String> {
        return try {
            val docId = "gp_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val photoIds = uploadPhotos(workspaceId, userId, "goodPractices", docId, PhotoKind.GOOD_PRACTICE, photos.take(6)).getOrThrow()

            val payload = hashMapOf<String, Any>(
                "workspaceId" to workspaceId,
                "userId" to userId,
                "submittedByName" to submittedByName.take(150),
                "serialNumber" to nextSerial,
                "practiceDate" to practiceDate,
                "description" to description.trim().take(2000),
                "photoIds" to photoIds,
                "observedBy" to observedBy.trim().ifBlank { submittedByName }.take(150),
                "remarks" to remarks.trim().take(1500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            goodPracticesCol.document(docId).set(payload).await()

            val serialLabel = "GP-${nextSerial.toString().padStart(4, '0')}"
            notifRepo.broadcast(
                workspaceId = workspaceId,
                actorUid = userId,
                actorName = submittedByName,
                moduleKey = NotificationModuleKey.GOOD_PRACTICE,
                actionType = NotificationActionType.UPLOADED,
                recordId = docId,
                recordTitle = serialLabel,
                summaryText = description.trim().take(120)
            )
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, "goodPractices"))
        }
    }

    suspend fun deleteGoodPractice(gp: GoodPractice): Result<Unit> {
        return try {
            goodPracticesCol.document(gp.id).delete().await()
            notifRepo.deleteByRecordId(gp.workspaceId, gp.id)
            gp.photoIds.forEach { id ->
                runCatching { photosCol.document(id).delete().await() }
                photoCache.remove(id)
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "goodPractices/${gp.id}"))
        }
    }
}
