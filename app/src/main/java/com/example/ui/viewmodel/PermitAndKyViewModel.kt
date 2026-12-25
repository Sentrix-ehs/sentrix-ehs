package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.excel.EhsExcelAndPdfExporter
import com.example.data.export.DocumentSaveHelper
import com.example.data.media.EncodedPhoto
import com.example.data.media.PhotoProcessor
import com.example.data.model.ChecklistRecord
import com.example.data.model.EhsPhoto
import com.example.data.model.KyContent
import com.example.data.model.KyRecord
import com.example.data.model.MergeablePermitRecord
import com.example.data.model.PermitModuleType
import com.example.data.model.PermitRecord
import com.example.data.model.SiteProfile
import com.example.data.model.TbtRecord
import com.example.data.permits.FirestoreKyRepository
import com.example.data.permits.FirestorePermitRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PermitAndKyViewModel(
    application: Application,
    private val workspaceId: String,
    private val currentUid: String,
    private val submittedByName: String
) : AndroidViewModel(application) {

    private val permitRepo = FirestorePermitRepository(application)
    private val kyRepo = FirestoreKyRepository(application)

    val tbts: StateFlow<List<TbtRecord>> =
        permitRepo.observeTbts(workspaceId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val permits: StateFlow<List<PermitRecord>> =
        permitRepo.observePermits(workspaceId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val checklists: StateFlow<List<ChecklistRecord>> =
        permitRepo.observeChecklists(workspaceId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val kyRecords: StateFlow<List<KyRecord>> =
        kyRepo.observeKyRecords(workspaceId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    suspend fun compressUri(uri: Uri): Result<EncodedPhoto> =
        PhotoProcessor.compressUriToBase64(getApplication(), uri)

    suspend fun loadPhotos(photoIds: List<String>): Map<String, EhsPhoto> =
        permitRepo.getPhotosByIds(photoIds)

    fun saveTbtOrChecklist(
        module: PermitModuleType,
        customSerial: String,
        date: String,
        description: String,
        location: String,
        photos: List<EncodedPhoto>,
        onSaved: () -> Unit
    ) {
        if (description.isBlank() || location.isBlank()) {
            _message.value = "Description and Location are required."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val nextSerial = when (module) {
                PermitModuleType.TBT -> (tbts.value.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
                PermitModuleType.CHECKLIST -> (checklists.value.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
                PermitModuleType.PERMIT -> 1L
            }
            val res = permitRepo.createTbtOrChecklist(
                module = module,
                workspaceId = workspaceId,
                userId = currentUid,
                submittedByName = submittedByName,
                nextSerial = nextSerial,
                customSerial = customSerial,
                date = date,
                description = description,
                location = location,
                photos = photos
            )
            _isBusy.value = false
            res.onSuccess {
                _message.value = "${module.displayTitle} saved."
                onSaved()
            }.onFailure { _message.value = it.message ?: "Failed to save record." }
        }
    }

    fun savePermit(
        customSerial: String,
        permitRequester: String,
        permitIssued: String,
        verifiedByEhs: String,
        location: String,
        date: String,
        photos: List<EncodedPhoto>,
        onSaved: () -> Unit
    ) {
        if (permitRequester.isBlank() || permitIssued.isBlank() || verifiedByEhs.isBlank() || location.isBlank()) {
            _message.value = "Requester, Issuer, EHS Verifier, and Location are required."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val nextSerial = (permits.value.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
            val res = permitRepo.createPermit(
                workspaceId = workspaceId,
                userId = currentUid,
                submittedByName = submittedByName,
                nextSerial = nextSerial,
                customSerial = customSerial,
                permitRequester = permitRequester,
                permitIssued = permitIssued,
                verifiedByEhs = verifiedByEhs,
                location = location,
                date = date,
                photos = photos
            )
            _isBusy.value = false
            res.onSuccess {
                _message.value = "Work Permit saved."
                onSaved()
            }.onFailure { _message.value = it.message ?: "Failed to save permit." }
        }
    }

    fun updateTbtOrChecklist(
        module: PermitModuleType,
        recordId: String,
        customSerial: String,
        date: String,
        description: String,
        location: String,
        keptPhotoIds: List<String>,
        newPhotos: List<EncodedPhoto>,
        onSaved: () -> Unit
    ) {
        if (description.isBlank() || location.isBlank()) {
            _message.value = "Description and Location are required."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = permitRepo.updateTbtOrChecklist(
                module = module,
                recordId = recordId,
                workspaceId = workspaceId,
                actorUid = currentUid,
                actorName = submittedByName,
                customSerial = customSerial,
                date = date,
                description = description,
                location = location,
                keptPhotoIds = keptPhotoIds,
                newPhotos = newPhotos
            )
            _isBusy.value = false
            res.onSuccess {
                _message.value = "${module.displayTitle} updated."
                onSaved()
            }.onFailure { _message.value = it.message ?: "Failed to update record." }
        }
    }

    fun updatePermit(
        recordId: String,
        customSerial: String,
        permitRequester: String,
        permitIssued: String,
        verifiedByEhs: String,
        location: String,
        date: String,
        keptPhotoIds: List<String>,
        newPhotos: List<EncodedPhoto>,
        onSaved: () -> Unit
    ) {
        if (permitRequester.isBlank() || permitIssued.isBlank() || verifiedByEhs.isBlank() || location.isBlank()) {
            _message.value = "Requester, Issuer, EHS Verifier, and Location are required."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = permitRepo.updatePermit(
                recordId = recordId,
                workspaceId = workspaceId,
                actorUid = currentUid,
                actorName = submittedByName,
                customSerial = customSerial,
                permitRequester = permitRequester,
                permitIssued = permitIssued,
                verifiedByEhs = verifiedByEhs,
                location = location,
                date = date,
                keptPhotoIds = keptPhotoIds,
                newPhotos = newPhotos
            )
            _isBusy.value = false
            res.onSuccess {
                _message.value = "Work Permit updated."
                onSaved()
            }.onFailure { _message.value = it.message ?: "Failed to update permit." }
        }
    }

    fun deletePermitModuleRecord(module: PermitModuleType, id: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = permitRepo.deleteRecord(module, id, workspaceId)
            _isBusy.value = false
            res.onSuccess { _message.value = "Record deleted." }
                .onFailure { _message.value = it.message ?: "Delete failed." }
        }
    }

    fun exportMergedPermitsPdf(
        context: Context,
        selected: List<MergeablePermitRecord>,
        siteProfile: SiteProfile?,
        fileName: String
    ) {
        if (selected.isEmpty()) {
            _message.value = "Select at least one record to merge."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val allIds = selected.flatMap { it.photoIds }.distinct()
            val photos = permitRepo.getPhotosByIds(allIds)
            var stats: com.example.data.excel.ExportPhotoStats? = null
            val res = DocumentSaveHelper.createShareableExportFile(context, fileName) { os ->
                stats = EhsExcelAndPdfExporter.writeMergedPermitsPdf(selected, photos, siteProfile, os)
            }
            _isBusy.value = false
            res.onSuccess { file ->
                DocumentSaveHelper.shareFile(context, file, DocumentSaveHelper.MIME_PDF, "Share Merged Permits PDF")
                    .onSuccess {
                        _message.value = stats?.formatSummary("Merged Permits PDF", "ready to share")
                            ?: "Ready to share $fileName"
                    }
                    .onFailure { _message.value = it.message ?: "Unable to open share sheet." }
            }.onFailure { _message.value = it.message ?: "PDF merge failed." }
        }
    }

    fun saveMergedPermitsPdfToUri(
        uri: Uri,
        selected: List<MergeablePermitRecord>,
        siteProfile: SiteProfile?
    ) {
        if (selected.isEmpty()) {
            _message.value = "Select at least one record to merge."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val allIds = selected.flatMap { it.photoIds }.distinct()
            val photos = permitRepo.getPhotosByIds(allIds)
            var stats: com.example.data.excel.ExportPhotoStats? = null
            val res = DocumentSaveHelper.writeToUri(getApplication(), uri) { os ->
                stats = EhsExcelAndPdfExporter.writeMergedPermitsPdf(selected, photos, siteProfile, os)
            }
            _isBusy.value = false
            _message.value = res.fold(
                onSuccess = {
                    stats?.formatSummary("Merged Permits PDF", "saved")
                        ?: "Merged Permits PDF saved to device."
                },
                onFailure = { it.message ?: "Failed to save PDF." }
            )
        }
    }

    fun saveKyRecord(
        existing: KyRecord?,
        customSerial: String,
        date: String,
        project: String,
        workActivity: String,
        location: String,
        companyTeam: String,
        workerCount: String,
        supervisor: String,
        permitNo: String,
        content: KyContent,
        onSaved: () -> Unit
    ) {
        if (workActivity.isBlank() || location.isBlank()) {
            _message.value = "Work Activity and Location are required."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val nextSerial = (kyRecords.value.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
            val res = kyRepo.saveKyRecord(
                existing = existing,
                workspaceId = workspaceId,
                userId = currentUid,
                submittedByName = submittedByName,
                nextSerial = nextSerial,
                customSerial = customSerial,
                date = date,
                project = project,
                workActivity = workActivity,
                location = location,
                companyTeam = companyTeam,
                workerCount = workerCount,
                supervisor = supervisor,
                permitNo = permitNo,
                content = content
            )
            _isBusy.value = false
            res.onSuccess {
                _message.value = if (existing == null) "K.Y. Sheet saved." else "K.Y. Sheet updated."
                onSaved()
            }.onFailure { _message.value = it.message ?: "Failed to save K.Y. Sheet." }
        }
    }

    fun deleteKyRecord(id: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = kyRepo.deleteKyRecord(id, workspaceId)
            _isBusy.value = false
            res.onSuccess { _message.value = "K.Y. Sheet deleted." }
                .onFailure { _message.value = it.message ?: "Delete failed." }
        }
    }

    fun exportKyPdf(context: Context, record: KyRecord, siteProfile: SiteProfile?, fileName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = DocumentSaveHelper.createShareableExportFile(context, fileName) { os ->
                EhsExcelAndPdfExporter.writeKySheetPdf(record, siteProfile, os)
            }
            _isBusy.value = false
            res.onSuccess { file ->
                DocumentSaveHelper.shareFile(context, file, DocumentSaveHelper.MIME_PDF, "Share K.Y. Sheet PDF")
                    .onSuccess { _message.value = "Ready to share $fileName" }
                    .onFailure { _message.value = it.message ?: "Unable to open share sheet." }
            }.onFailure { _message.value = it.message ?: "K.Y. PDF export failed." }
        }
    }

    fun saveKyPdfToUri(uri: Uri, record: KyRecord, siteProfile: SiteProfile?) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = DocumentSaveHelper.writeToUri(getApplication(), uri) { os ->
                EhsExcelAndPdfExporter.writeKySheetPdf(record, siteProfile, os)
            }
            _isBusy.value = false
            _message.value = res.fold(
                onSuccess = { "K.Y. Sheet PDF saved to device." },
                onFailure = { it.message ?: "Failed to save K.Y. PDF." }
            )
        }
    }

    class Factory(
        private val application: Application,
        private val workspaceId: String,
        private val currentUid: String,
        private val submittedByName: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PermitAndKyViewModel(application, workspaceId, currentUid, submittedByName) as T
        }
    }
}
