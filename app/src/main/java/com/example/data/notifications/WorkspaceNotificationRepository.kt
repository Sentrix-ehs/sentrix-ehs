package com.example.data.notifications

import android.content.Context
import android.util.Log
import com.example.data.firestore.FirestoreInstanceProvider
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class WorkspaceNotificationRepository(context: Context) {

    private val db: FirebaseFirestore = FirestoreInstanceProvider.get(context)
    private val collection = db.collection("workspaceNotifications")

    fun observeNotifications(workspaceId: String): Flow<List<WorkspaceNotification>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg: ListenerRegistration = collection
            .whereEqualTo("workspaceId", workspaceId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "workspaceNotifications")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            WorkspaceNotification::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(id = doc.id)
                    }.getOrNull()
                }.orEmpty().sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.take(60)
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    suspend fun broadcast(
        workspaceId: String,
        actorUid: String,
        actorName: String,
        moduleKey: NotificationModuleKey,
        actionType: NotificationActionType,
        recordId: String,
        recordTitle: String,
        summaryText: String
    ) {
        if (workspaceId.isBlank() || actorUid.isBlank()) return
        try {
            val docId = "ntf_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val payload = hashMapOf<String, Any>(
                "workspaceId" to workspaceId,
                "actorUid" to actorUid,
                "actorName" to actorName.trim().ifBlank { "Team Member" }.take(150),
                "moduleKey" to moduleKey.storageValue,
                "actionType" to actionType.storageValue,
                "recordId" to recordId.take(128),
                "recordTitle" to recordTitle.trim().ifBlank { moduleKey.displayLabel }.take(240),
                "summaryText" to summaryText.trim().take(500),
                "createdAt" to FieldValue.serverTimestamp()
            )
            collection.document(docId).set(payload).await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Non-fatal notification broadcast failed: ${e.message}")
        }
    }

    /**
     * Immediately removes all activity notification cards tied to a deleted record so deleted
     * documents disappear right away from "What's Updated on Site" and Notification Center.
     */
    suspend fun deleteByRecordId(
        workspaceId: String,
        recordId: String
    ) {
        if (workspaceId.isBlank() || recordId.isBlank()) return
        try {
            val snapshot = collection
                .whereEqualTo("workspaceId", workspaceId)
                .whereEqualTo("recordId", recordId)
                .get()
                .await()
            if (snapshot.isEmpty) return
            snapshot.documents.forEach { doc ->
                runCatching { doc.reference.delete().await() }
                    .onFailure { err ->
                        Log.w(TAG, "Could not delete notification ${doc.id}: ${err.message}")
                    }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Non-fatal cascade notification delete failed for $recordId: ${e.message}")
        }
    }

    /**
     * Deletes workspace activity feed entries (for managers clearing the site feed, or
     * individual authors deleting their own authored entries).
     */
    suspend fun clearNotifications(
        workspaceId: String,
        currentUid: String,
        isManager: Boolean
    ) {
        if (workspaceId.isBlank()) return
        try {
            val snapshot = collection
                .whereEqualTo("workspaceId", workspaceId)
                .get()
                .await()
            val targets = snapshot.documents.filter { doc ->
                isManager || doc.getString("actorUid") == currentUid
            }
            targets.forEach { doc ->
                runCatching { doc.reference.delete().await() }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Non-fatal clearNotifications failed: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "WorkspaceNotifRepo"
    }
}
