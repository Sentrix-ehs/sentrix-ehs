package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.export.DocumentSaveHelper
import com.example.data.icleandocs.IcleanDocCategory
import com.example.data.icleandocs.IcleanDocFileType
import com.example.data.icleandocs.IcleanDocumentValidator
import com.example.data.icleandocs.IcleanEhsCategory
import com.example.data.icleandocs.IcleanEhsDocument
import com.example.data.icleandocs.IcleanEhsDocumentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class IcleanDocsUiState(
    val isUploading: Boolean = false,
    val isSavingMeta: Boolean = false,
    val uploadProgressText: String? = null,
    val busyDocId: String? = null,
    val previewImageFile: File? = null,
    val previewImageDoc: IcleanEhsDocument? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val lastSharedTitle: String? = null
)

class IcleanEhsDocumentsViewModel(
    application: Application,
    private val workspaceId: String,
    private val currentUid: String,
    private val uploadedByName: String
) : AndroidViewModel(application) {

    private val repo = IcleanEhsDocumentRepository(application.applicationContext)

    val currentUserId: String get() = currentUid

    val documents: StateFlow<List<IcleanEhsDocument>> = repo.observeDocuments(workspaceId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<IcleanEhsCategory>> = repo.observeCategories(workspaceId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(IcleanDocsUiState())
    val uiState: StateFlow<IcleanDocsUiState> = _uiState.asStateFlow()

    fun createCustomCategory(
        name: String,
        onCreated: (createdCategoryName: String) -> Unit = {}
    ) {
        val clean = name.trim().take(60)
        if (clean.isEmpty()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Please enter a category name.")
            return
        }
        val duplicateBuiltIn = IcleanDocCategory.entries.any {
            it.displayLabel.equals(clean, ignoreCase = true) || it.storageValue.equals(clean, ignoreCase = true)
        }
        val duplicateCustom = categories.value.any { it.name.equals(clean, ignoreCase = true) }
        if (duplicateBuiltIn || duplicateCustom) {
            _uiState.value = _uiState.value.copy(errorMessage = "Category \"$clean\" already exists.")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingMeta = true, errorMessage = null, statusMessage = null)
            val res = repo.createCategory(
                workspaceId = workspaceId,
                userId = currentUid,
                createdByName = uploadedByName,
                name = clean
            )
            res.fold(
                onSuccess = { cat ->
                    _uiState.value = _uiState.value.copy(
                        isSavingMeta = false,
                        statusMessage = "Added category \"${cat.name}\" for all teammates."
                    )
                    onCreated(cat.name)
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isSavingMeta = false,
                        errorMessage = err.message ?: "Could not add category."
                    )
                }
            )
        }
    }

    fun renameCustomCategory(
        category: IcleanEhsCategory,
        newName: String,
        onSuccess: (renamedTo: String) -> Unit = {}
    ) {
        val clean = newName.trim().take(60)
        if (clean.isEmpty()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Category name cannot be empty.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingMeta = true, errorMessage = null, statusMessage = null)
            val res = repo.renameCategory(category, clean)
            res.fold(
                onSuccess = { renamed ->
                    _uiState.value = _uiState.value.copy(
                        isSavingMeta = false,
                        statusMessage = "Renamed category to \"$renamed\"."
                    )
                    onSuccess(renamed)
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isSavingMeta = false,
                        errorMessage = err.message ?: "Only Admins or the category creator can rename it."
                    )
                }
            )
        }
    }

    fun deleteCustomCategory(category: IcleanEhsCategory) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingMeta = true, errorMessage = null, statusMessage = null)
            val res = repo.deleteCategory(category.id)
            _uiState.value = res.fold(
                onSuccess = {
                    _uiState.value.copy(
                        isSavingMeta = false,
                        statusMessage = "Removed category \"${category.name}\"."
                    )
                },
                onFailure = { err ->
                    _uiState.value.copy(
                        isSavingMeta = false,
                        errorMessage = err.message ?: "Only workspace Admins can delete categories."
                    )
                }
            )
        }
    }

    fun renameDocument(
        doc: IcleanEhsDocument,
        newTitle: String,
        newCategory: String,
        newNotes: String,
        newTags: List<String> = doc.tags,
        onSuccess: () -> Unit = {}
    ) {
        val cleanTitle = newTitle.trim().take(200)
        if (cleanTitle.isEmpty()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Document title cannot be empty.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingMeta = true, errorMessage = null, statusMessage = null)
            val res = repo.renameDocument(doc, cleanTitle, newCategory, newNotes, newTags)
            res.fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        isSavingMeta = false,
                        statusMessage = "Updated \"$cleanTitle\"."
                    )
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isSavingMeta = false,
                        errorMessage = err.message ?: "Only Admins or the document uploader can edit this document."
                    )
                }
            )
        }
    }

    fun uploadFile(
        uri: Uri,
        title: String,
        category: String,
        notes: String,
        tags: List<String> = emptyList(),
        onSuccess: (sharedTitle: String) -> Unit
    ) {
        if (_uiState.value.isUploading) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isUploading = true,
                uploadProgressText = "Validating document format…",
                errorMessage = null,
                statusMessage = null
            )
            val validatedRes = IcleanDocumentValidator.validateAndRead(getApplication(), uri)
            val validated = validatedRes.getOrElse { err ->
                _uiState.value = _uiState.value.copy(
                    isUploading = false,
                    uploadProgressText = null,
                    errorMessage = err.message ?: "Unsupported file format."
                )
                return@launch
            }

            _uiState.value = _uiState.value.copy(
                uploadProgressText = "Syncing ${validated.fileType.displayLabel} to team…"
            )

            val uploadRes = repo.uploadDocument(
                workspaceId = workspaceId,
                userId = currentUid,
                uploadedByName = uploadedByName,
                title = title,
                category = category,
                notes = notes,
                tags = tags,
                validatedFile = validated,
                onChunkProgress = { uploaded, total ->
                    _uiState.value = _uiState.value.copy(
                        uploadProgressText = "Uploading part $uploaded of $total…"
                    )
                }
            )
            uploadRes.fold(
                onSuccess = {
                    val displayTitle = title.trim().ifBlank {
                        validated.fileName.substringBeforeLast('.', validated.fileName)
                    }
                    _uiState.value = _uiState.value.copy(
                        isUploading = false,
                        uploadProgressText = null,
                        statusMessage = "Shared \"$displayTitle\" with all logged-in teammates.",
                        lastSharedTitle = displayTitle
                    )
                    onSuccess(displayTitle)
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isUploading = false,
                        uploadProgressText = null,
                        errorMessage = err.message ?: "Could not upload document. Please retry."
                    )
                }
            )
        }
    }

    fun openDocument(context: Context, doc: IcleanEhsDocument) {
        if (_uiState.value.busyDocId != null) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busyDocId = doc.id, errorMessage = null, statusMessage = null)
            val fileRes = repo.fetchDocumentFile(doc)
            fileRes.fold(
                onSuccess = { file ->
                    if (doc.fileTypeEnum == IcleanDocFileType.IMAGE) {
                        _uiState.value = _uiState.value.copy(
                            busyDocId = null,
                            previewImageFile = file,
                            previewImageDoc = doc
                        )
                    } else {
                        val namedRes = DocumentSaveHelper.prepareNamedShareFile(
                            context = context,
                            sourceFile = file,
                            desiredName = doc.fileName.ifBlank { doc.title },
                            defaultExtension = doc.fileExtension.ifBlank { "pdf" }
                        )
                        val target = namedRes.getOrElse { file }
                        val openRes = DocumentSaveHelper.openFile(context, target, doc.mimeType)
                        _uiState.value = _uiState.value.copy(
                            busyDocId = null,
                            errorMessage = openRes.exceptionOrNull()?.let {
                                "No app installed to open ${doc.fileTypeEnum.displayLabel} files. Try tapping Share."
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        busyDocId = null,
                        errorMessage = err.message ?: "Unable to download document."
                    )
                }
            )
        }
    }

    fun shareDocument(context: Context, doc: IcleanEhsDocument) {
        if (_uiState.value.busyDocId != null) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busyDocId = doc.id, errorMessage = null, statusMessage = null)
            val fileRes = repo.fetchDocumentFile(doc)
            fileRes.fold(
                onSuccess = { file ->
                    val namedRes = DocumentSaveHelper.prepareNamedShareFile(
                        context = context,
                        sourceFile = file,
                        desiredName = doc.fileName.ifBlank { doc.title },
                        defaultExtension = doc.fileExtension.ifBlank { "pdf" }
                    )
                    val target = namedRes.getOrElse { file }
                    val shareRes = DocumentSaveHelper.shareFile(
                        context = context,
                        file = target,
                        mimeType = doc.mimeType,
                        chooserTitle = "Share ${doc.title}"
                    )
                    _uiState.value = _uiState.value.copy(
                        busyDocId = null,
                        errorMessage = shareRes.exceptionOrNull()?.message
                    )
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        busyDocId = null,
                        errorMessage = err.message ?: "Unable to prepare document for sharing."
                    )
                }
            )
        }
    }

    fun deleteDocument(doc: IcleanEhsDocument) {
        if (_uiState.value.busyDocId != null) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busyDocId = doc.id, errorMessage = null, statusMessage = null)
            val res = repo.deleteDocument(doc)
            _uiState.value = res.fold(
                onSuccess = {
                    _uiState.value.copy(
                        busyDocId = null,
                        statusMessage = "Deleted \"${doc.title}\" from ICLEAN EHS DOCUMENTS."
                    )
                },
                onFailure = { err ->
                    _uiState.value.copy(
                        busyDocId = null,
                        errorMessage = err.message ?: "Only workspace Admins can delete documents."
                    )
                }
            )
        }
    }

    fun dismissImagePreview() {
        _uiState.value = _uiState.value.copy(previewImageFile = null, previewImageDoc = null)
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(statusMessage = null, errorMessage = null)
    }

    class Factory(
        private val application: Application,
        private val workspaceId: String,
        private val uid: String,
        private val uploadedByName: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return IcleanEhsDocumentsViewModel(application, workspaceId, uid, uploadedByName) as T
        }
    }
}
