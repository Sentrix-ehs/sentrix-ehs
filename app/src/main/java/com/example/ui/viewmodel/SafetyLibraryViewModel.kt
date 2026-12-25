package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.certificates.CertificateFileValidator
import com.example.data.export.DocumentSaveHelper
import com.example.data.library.LibraryContentType
import com.example.data.library.LibraryLanguageMode
import com.example.data.library.PosterPaperSize
import com.example.data.library.SafetyLibraryCatalog
import com.example.data.library.SafetyLibraryCategory
import com.example.data.library.SafetyLibraryDetails
import com.example.data.library.SafetyLibraryItem
import com.example.data.library.SafetyLibraryRepository
import com.example.data.library.SafetyLibrarySearchEngine
import com.example.data.model.SiteProfile
import com.example.data.pdf.SafetyPosterPdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class SafetyLibraryViewModel(
    application: Application,
    private val workspaceId: String,
    private val currentUid: String,
    private val actorName: String,
    private val isManager: Boolean,
    private val siteProfileProvider: () -> SiteProfile?
) : AndroidViewModel(application) {

    private val repo = SafetyLibraryRepository(application)

    val allItems: StateFlow<List<SafetyLibraryItem>> = repo.observeCloudItems(workspaceId)
        .map { cloud -> SafetyLibrarySearchEngine.mergeCatalog(SafetyLibraryCatalog.bundledItems, cloud) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SafetyLibraryCatalog.bundledItems)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun generatePosterFile(
        item: SafetyLibraryItem,
        languageMode: LibraryLanguageMode,
        paperSize: PosterPaperSize,
        onReady: (File) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val safeName = DocumentSaveHelper.sanitizeFileName(
                "${item.titleEn.take(40)}_${paperSize.name}_${languageMode.name}",
                "pdf"
            )
            val res = DocumentSaveHelper.createShareableExportFile(getApplication(), safeName) { out ->
                SafetyPosterPdfGenerator.writePosterPdf(item, languageMode, paperSize, siteProfileProvider(), out)
            }
            _isBusy.value = false
            res.fold(
                onSuccess = { onReady(it) },
                onFailure = { _message.value = it.message ?: "Failed to generate poster PDF." }
            )
        }
    }

    fun saveItem(
        existing: SafetyLibraryItem?,
        category: SafetyLibraryCategory,
        contentType: LibraryContentType,
        workActivity: String,
        titleEn: String,
        titleHi: String,
        shortDescriptionEn: String,
        shortDescriptionHi: String,
        safetyMessageEn: String,
        safetyMessageHi: String,
        details: SafetyLibraryDetails,
        attachmentUri: Uri?,
        onSaved: () -> Unit
    ) {
        if (!isManager) {
            _message.value = "Only managers can publish or edit Safety Library entries."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val validatedAtt = if (attachmentUri != null) {
                val context = getApplication<Application>()
                val read = withContext(Dispatchers.IO) {
                    runCatching {
                        val mime = context.contentResolver.getType(attachmentUri)
                        var name: String? = null
                        context.contentResolver.query(attachmentUri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) name = c.getString(0)
                        }
                        val bytes = context.contentResolver.openInputStream(attachmentUri)?.use { it.readBytes() }
                            ?: throw IllegalStateException("Unable to read file.")
                        Triple(name, mime, bytes)
                    }
                }.getOrElse { err ->
                    _isBusy.value = false
                    _message.value = err.message ?: "Failed to read attachment."
                    return@launch
                }
                CertificateFileValidator.validate(read.first, read.second, read.third).getOrElse { err ->
                    _isBusy.value = false
                    _message.value = err.message ?: "Invalid attachment."
                    return@launch
                }
            } else null

            val res = repo.saveCustomItem(
                existing, workspaceId, currentUid, actorName,
                category, contentType, workActivity, titleEn, titleHi,
                shortDescriptionEn, shortDescriptionHi, safetyMessageEn, safetyMessageHi,
                details, validatedAtt
            )
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _message.value = "Safety Library entry published."
                    onSaved()
                },
                onFailure = { _message.value = it.message ?: "Failed to publish entry." }
            )
        }
    }

    fun toggleArchive(item: SafetyLibraryItem) {
        if (!isManager) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.setArchived(item, workspaceId, currentUid, actorName, !item.archived)
            _isBusy.value = false
            _message.value = res.fold(
                onSuccess = { if (item.archived) "Entry restored." else "Entry archived." },
                onFailure = { it.message ?: "Update failed." }
            )
        }
    }

    fun openAttachment(item: SafetyLibraryItem, onReady: (File) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.fetchAttachment(item)
            _isBusy.value = false
            res.fold(
                onSuccess = { onReady(it) },
                onFailure = { _message.value = it.message ?: "Could not load attachment." }
            )
        }
    }
}
