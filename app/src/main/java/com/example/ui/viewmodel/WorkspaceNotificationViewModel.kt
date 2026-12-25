package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.notifications.EhsNotificationHelper
import com.example.data.notifications.WorkspaceNotification
import com.example.data.notifications.WorkspaceNotificationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WorkspaceNotificationViewModel(
    application: Application,
    private val workspaceId: String,
    private val currentUid: String
) : AndroidViewModel(application) {

    private val repo = WorkspaceNotificationRepository(application)
    private val prefs = application.getSharedPreferences("sentinel_notif_prefs", Context.MODE_PRIVATE)
    private val lastReadKey = "last_read_${workspaceId}_${currentUid}"
    private val clearedBeforeKey = "cleared_before_${workspaceId}_${currentUid}"

    private val _lastReadAtMillis = MutableStateFlow(prefs.getLong(lastReadKey, 0L))
    private val _clearedBeforeMillis = MutableStateFlow(prefs.getLong(clearedBeforeKey, 0L))
    private var initializedFeed = false
    private val seenIds = mutableSetOf<String>()

    private val rawNotifications: StateFlow<List<WorkspaceNotification>> =
        repo.observeNotifications(workspaceId)
            .onEach { list ->
                if (!initializedFeed) {
                    initializedFeed = true
                    list.forEach { seenIds.add(it.id) }
                } else {
                    val freshFromTeammates = list.filter { item ->
                        item.id !in seenIds && item.actorUid != currentUid
                    }
                    freshFromTeammates.forEach { item ->
                        seenIds.add(item.id)
                        EhsNotificationHelper.postActivityNotification(getApplication(), item)
                    }
                    list.forEach { seenIds.add(it.id) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<WorkspaceNotification>> =
        combine(rawNotifications, _clearedBeforeMillis) { list, clearedBefore ->
            if (clearedBefore <= 0L) {
                list
            } else {
                list.filter { item ->
                    val ts = item.createdAt?.toDate()?.time ?: Long.MAX_VALUE
                    ts > clearedBefore
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadCount: StateFlow<Int> =
        combine(notifications, _lastReadAtMillis) { list, lastRead ->
            list.count { item ->
                val ts = item.createdAt?.toDate()?.time ?: 0L
                item.actorUid != currentUid && ts > lastRead
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun markAllRead() {
        val now = System.currentTimeMillis()
        _lastReadAtMillis.value = now
        prefs.edit().putLong(lastReadKey, now).apply()
    }

    /**
     * Immediately clears the visible activity feed locally (instant UI response) and removes
     * eligible Firestore notification records (all workspace notifications for managers, or
     * own authored entries for non-managers).
     */
    fun clearFeed(isManager: Boolean) {
        val now = System.currentTimeMillis()
        _clearedBeforeMillis.value = now
        _lastReadAtMillis.value = now
        prefs.edit()
            .putLong(clearedBeforeKey, now)
            .putLong(lastReadKey, now)
            .apply()
        viewModelScope.launch {
            repo.clearNotifications(
                workspaceId = workspaceId,
                currentUid = currentUid,
                isManager = isManager
            )
        }
    }

    class Factory(
        private val application: Application,
        private val workspaceId: String,
        private val currentUid: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WorkspaceNotificationViewModel(application, workspaceId, currentUid) as T
        }
    }
}
