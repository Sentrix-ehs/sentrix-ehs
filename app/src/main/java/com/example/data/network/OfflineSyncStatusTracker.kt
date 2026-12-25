package com.example.data.network

import android.content.Context
import androidx.compose.runtime.Immutable
import com.example.data.firestore.FirestoreInstanceProvider
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class OfflineSyncUiState(
    val pendingWritesCount: Int = 0,
    val isRetrying: Boolean = false,
    val lastSyncedLabel: String? = null,
    val lastRetryMessage: String? = null
)

/**
 * Tracks real Firestore local pending writes across core workspace collections
 * so field teams always see how many edits are queued offline and can tap Sync Now.
 */
object OfflineSyncStatusTracker {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val trackedCollections = listOf(
        "observations",
        "goodPractices",
        "permitRecords",
        "tbtRecords",
        "checklistRecords",
        "kyRecords",
        "dailyManpowerLogs",
        "dailyPermitLogs",
        "nearMissRecords",
        "capaRecords",
        "firstAidRecords",
        "certificateDocuments"
    )

    private val _state = MutableStateFlow(OfflineSyncUiState())
    val state: StateFlow<OfflineSyncUiState> = _state.asStateFlow()

    private val countsByCollection = ConcurrentHashMap<String, Int>()
    private val registrations = mutableListOf<ListenerRegistration>()
    private var activeWorkspaceId: String = ""
    private val lock = Any()

    private fun currentTimeLabel(): String =
        SimpleDateFormat("HH:mm", Locale.US).format(Date())

    fun startTracking(context: Context, workspaceId: String) {
        if (workspaceId.isBlank()) return
        synchronized(lock) {
            if (activeWorkspaceId == workspaceId && registrations.isNotEmpty()) return
            stopInternal()
            activeWorkspaceId = workspaceId
            countsByCollection.clear()

            val db = runCatching { FirestoreInstanceProvider.get(context) }.getOrNull() ?: return
            trackedCollections.forEach { colName ->
                runCatching {
                    val reg = db.collection(colName)
                        .whereEqualTo("workspaceId", workspaceId)
                        .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                            if (err != null || snap == null) return@addSnapshotListener
                            val pending = snap.documents.count { it.metadata.hasPendingWrites() }
                            countsByCollection[colName] = pending
                            val total = countsByCollection.values.sum()
                            val current = _state.value
                            _state.value = current.copy(
                                pendingWritesCount = total,
                                lastSyncedLabel = if (total == 0 && !snap.metadata.isFromCache) {
                                    currentTimeLabel()
                                } else {
                                    current.lastSyncedLabel
                                },
                                lastRetryMessage = if (total == 0 && current.pendingWritesCount > 0) {
                                    "All queued changes synced."
                                } else {
                                    current.lastRetryMessage
                                }
                            )
                        }
                    registrations.add(reg)
                }
            }
        }
    }

    fun stopTracking() {
        synchronized(lock) {
            stopInternal()
        }
    }

    private fun stopInternal() {
        registrations.forEach { runCatching { it.remove() } }
        registrations.clear()
        countsByCollection.clear()
        activeWorkspaceId = ""
    }

    fun retrySyncNow(context: Context) {
        if (_state.value.isRetrying) return
        _state.value = _state.value.copy(isRetrying = true, lastRetryMessage = null)
        scope.launch {
            val online = ConnectivityMonitor.isCurrentlyOnline(context)
            if (!online) {
                _state.value = _state.value.copy(
                    isRetrying = false,
                    lastRetryMessage = "No internet signal yet — changes stay safely queued."
                )
                return@launch
            }
            val result = runCatching {
                val db = FirestoreInstanceProvider.get(context)
                withTimeoutOrNull(12_000L) {
                    db.waitForPendingWrites().await()
                    true
                } ?: false
            }.getOrDefault(false)

            val remaining = countsByCollection.values.sum()
            _state.value = _state.value.copy(
                isRetrying = false,
                pendingWritesCount = if (result) 0 else remaining,
                lastSyncedLabel = if (result) currentTimeLabel() else _state.value.lastSyncedLabel,
                lastRetryMessage = if (result) {
                    "Synced all queued changes with cloud."
                } else {
                    "Still syncing in background — will retry automatically."
                }
            )
        }
    }

    fun clearRetryMessage() {
        _state.value = _state.value.copy(lastRetryMessage = null)
    }
}
