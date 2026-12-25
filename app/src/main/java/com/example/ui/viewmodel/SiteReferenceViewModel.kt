package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.references.ReferencePdfValidator
import com.example.data.references.SiteReferenceCategory
import com.example.data.references.SiteReferenceDocument
import com.example.data.references.SiteReferenceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class SiteReferenceViewModel(
    application: Application,
    val workspaceId: String,
    val currentUid: String,
    val uploadedByName: String
) : AndroidViewModel(application) {

    private val repository = SiteReferenceRepository(application)

    val documents: StateFlow<List<SiteReferenceDocument>> =
        repository.observeDocuments(workspaceId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun clearMessages() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    fun uploadPdf(
        uri: Uri,
        category: SiteReferenceCategory,
        title: String,
        documentNumber: String,
        revisionNumber: String,
        activityOrArea: String,
        effectiveDateIso: String,
        notes: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            _statusMessage.value = null

            val validated = withContext(Dispatchers.IO) {
                ReferencePdfValidator.validateFromUri(getApplication(), uri)
            }
            if (validated.isFailure) {
                _isBusy.value = false
                _errorMessage.value = validated.exceptionOrNull()?.message ?: "Invalid PDF file."
                return@launch
            }

            val res = repository.uploadDocument(
                workspaceId = workspaceId,
                userId = currentUid,
                uploadedBy = uploadedByName,
                category = category,
                title = title,
                documentNumber = documentNumber,
                revisionNumber = revisionNumber,
                activityOrArea = activityOrArea,
                effectiveDateIso = effectiveDateIso,
                notes = notes,
                validatedPdf = validated.getOrThrow()
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Uploaded ${category.shortLabel} PDF successfully."
                onComplete()
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to upload PDF."
            }
        }
    }

    fun updateMetadata(
        doc: SiteReferenceDocument,
        category: SiteReferenceCategory,
        title: String,
        documentNumber: String,
        revisionNumber: String,
        activityOrArea: String,
        effectiveDateIso: String,
        notes: String,
        fileName: String? = null,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repository.updateDocumentMetadata(
                doc = doc,
                actorUid = currentUid,
                actorName = uploadedByName,
                category = category,
                title = title,
                documentNumber = documentNumber,
                revisionNumber = revisionNumber,
                activityOrArea = activityOrArea,
                effectiveDateIso = effectiveDateIso,
                notes = notes,
                fileName = fileName
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Updated ${category.shortLabel} details."
                onComplete()
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Could not update document."
            }
        }
    }

    fun renameDocumentFile(doc: SiteReferenceDocument, newFileName: String) {
        updateMetadata(
            doc = doc,
            category = doc.categoryEnum,
            title = doc.title,
            documentNumber = doc.documentNumber,
            revisionNumber = doc.revisionNumber,
            activityOrArea = doc.activityOrArea,
            effectiveDateIso = doc.effectiveDateIso,
            notes = doc.notes,
            fileName = newFileName
        )
    }

    fun openPdfForViewing(doc: SiteReferenceDocument, onReady: (File) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repository.fetchPdfFile(doc)
            _isBusy.value = false
            res.onSuccess { file ->
                onReady(file)
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to load PDF for viewing."
            }
        }
    }

    fun deleteDocument(doc: SiteReferenceDocument) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = repository.deleteDocument(doc)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Deleted ${doc.title}."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Could not delete document."
            }
        }
    }

    class Factory(
        private val application: Application,
        private val workspaceId: String,
        private val uid: String,
        private val uploadedByName: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SiteReferenceViewModel(application, workspaceId, uid, uploadedByName) as T
        }
    }
}
