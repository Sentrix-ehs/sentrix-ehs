package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.qrcodes.TataQrCodeItem
import com.example.data.qrcodes.TataQrCodeRepository
import com.example.data.qrcodes.TataQrSourceType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TataQrCodeViewModel(
    private val appContext: Context,
    private val workspaceId: String,
    private val submittedByName: String,
    private val repository: TataQrCodeRepository
) : ViewModel() {

    val items: StateFlow<List<TataQrCodeItem>> = repository
        .observeWorkspaceQrCodes(workspaceId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        viewModelScope.launch {
            repository.seedDefaultsIfNeeded(appContext, workspaceId, submittedByName)
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun addQrCode(
        title: String,
        url: String,
        category: String,
        sourceType: TataQrSourceType,
        qrImageBase64: String?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val nextOrder = (items.value.maxOfOrNull { it.sortOrder } ?: 16) + 1
            repository.addQrCode(
                workspaceId = workspaceId,
                submittedByName = submittedByName,
                title = title,
                rawUrl = url,
                category = category,
                sourceType = sourceType,
                qrImageBase64 = qrImageBase64,
                nextSortOrder = nextOrder
            ).onSuccess {
                _message.value = "Added \"$title\" to TATA QR CODES."
                onDone()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not add QR code."
            }
            _isBusy.value = false
        }
    }

    fun updateQrCode(
        existing: TataQrCodeItem,
        title: String,
        url: String,
        category: String,
        sourceType: TataQrSourceType,
        qrImageBase64: String?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateQrCode(
                existing = existing,
                title = title,
                rawUrl = url,
                category = category,
                sourceType = sourceType,
                qrImageBase64 = qrImageBase64
            ).onSuccess {
                _message.value = "Updated \"$title\"."
                onDone()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not update QR code."
            }
            _isBusy.value = false
        }
    }

    fun deleteQrCode(item: TataQrCodeItem) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteQrCode(item.id).onSuccess {
                _message.value = "Removed \"${item.title}\"."
            }.onFailure { err ->
                _message.value = err.message ?: "Could not remove QR code."
            }
            _isBusy.value = false
        }
    }
}
