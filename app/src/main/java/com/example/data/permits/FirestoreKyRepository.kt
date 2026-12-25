package com.example.data.permits

import android.content.Context
import com.example.data.firestore.FirestoreInstanceProvider
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.KyContent
import com.example.data.model.KyContentJson
import com.example.data.model.KyRecord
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

class FirestoreKyRepository(context: Context) {

    private val db: FirebaseFirestore = FirestoreInstanceProvider.get(context)
    private val col = db.collection("kyRecords")
    private val notifRepo = WorkspaceNotificationRepository(context)

    fun observeKyRecords(workspaceId: String): Flow<List<KyRecord>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList()); close(); return@callbackFlow
        }
        val reg = col.whereEqualTo("workspaceId", workspaceId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "kyRecords")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { doc ->
                runCatching {
                    doc.toObject(KyRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.copy(id = doc.id)
                }.getOrNull()
            }.orEmpty().sortedByDescending { it.serialNumber }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun saveKyRecord(
        existing: KyRecord?,
        workspaceId: String,
        userId: String,
        submittedByName: String,
        nextSerial: Long,
        customSerial: String,
        date: String,
        project: String,
        workActivity: String,
        location: String,
        companyTeam: String,
        workerCount: String,
        supervisor: String,
        permitNo: String,
        content: KyContent
    ): Result<String> {
        return try {
            val encodedJson = KyContentJson.encode(content).take(59_500)
            if (existing == null) {
                val docId = "ky_${UUID.randomUUID().toString().replace("-", "").take(14)}"
                val payload = hashMapOf<String, Any>(
                    "workspaceId" to workspaceId,
                    "userId" to userId,
                    "submittedByName" to submittedByName.take(150),
                    "serialNumber" to nextSerial,
                    "customSerial" to customSerial.trim().take(80),
                    "date" to date,
                    "project" to project.trim().take(200),
                    "workActivity" to workActivity.trim().take(300),
                    "location" to location.trim().take(200),
                    "companyTeam" to companyTeam.trim().take(200),
                    "workerCount" to workerCount.trim().take(30),
                    "supervisor" to supervisor.trim().take(150),
                    "permitNo" to permitNo.trim().take(100),
                    "contentJson" to encodedJson,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                col.document(docId).set(payload).await()
                val label = customSerial.trim().ifBlank { "KY-${nextSerial.toString().padStart(4, '0')}" }
                notifRepo.broadcast(
                    workspaceId = workspaceId,
                    actorUid = userId,
                    actorName = submittedByName,
                    moduleKey = NotificationModuleKey.KY,
                    actionType = NotificationActionType.UPLOADED,
                    recordId = docId,
                    recordTitle = "$label · $workActivity",
                    summaryText = "$location · Supervisor: $supervisor"
                )
                Result.success(docId)
            } else {
                val updates = hashMapOf<String, Any>(
                    "customSerial" to customSerial.trim().take(80),
                    "date" to date,
                    "project" to project.trim().take(200),
                    "workActivity" to workActivity.trim().take(300),
                    "location" to location.trim().take(200),
                    "companyTeam" to companyTeam.trim().take(200),
                    "workerCount" to workerCount.trim().take(30),
                    "supervisor" to supervisor.trim().take(150),
                    "permitNo" to permitNo.trim().take(100),
                    "contentJson" to encodedJson,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                col.document(existing.id).update(updates).await()
                notifRepo.broadcast(
                    workspaceId = workspaceId,
                    actorUid = userId,
                    actorName = submittedByName,
                    moduleKey = NotificationModuleKey.KY,
                    actionType = NotificationActionType.UPDATED,
                    recordId = existing.id,
                    recordTitle = "${existing.formattedSerial} · $workActivity",
                    summaryText = "$location updated"
                )
                Result.success(existing.id)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, if (existing == null) OperationType.CREATE else OperationType.UPDATE, "kyRecords"))
        }
    }

    suspend fun deleteKyRecord(recordId: String, workspaceId: String = ""): Result<Unit> {
        return try {
            col.document(recordId).delete().await()
            if (workspaceId.isNotBlank()) {
                notifRepo.deleteByRecordId(workspaceId, recordId)
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "kyRecords/$recordId"))
        }
    }
}
