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
import com.example.data.firestore.EhsRepository
import com.example.data.media.EncodedPhoto
import com.example.data.media.PhotoProcessor
import com.example.data.model.EhsObservation
import com.example.data.model.EhsPhoto
import com.example.data.model.GoodPractice
import com.example.data.model.ObservationStatus
import com.example.data.model.ObservationType
import com.example.data.model.SiteProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class EhsViewModel(
    application: Application,
    private val workspaceId: String,
    private val currentUid: String,
    private val submittedByName: String
) : AndroidViewModel(application) {

    private val repo = EhsRepository(application)

    val observations: StateFlow<List<EhsObservation>> =
        repo.observeObservations(workspaceId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val goodPractices: StateFlow<List<GoodPractice>> =
        repo.observeGoodPractices(workspaceId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    suspend fun loadPhotos(photoIds: List<String>): Map<String, EhsPhoto> =
        repo.getPhotosByIds(photoIds)

    fun saveObservation(
        existing: EhsObservation?,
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
        newClosingPhotos: List<EncodedPhoto>,
        onSaved: () -> Unit
    ) {
        if (description.isBlank() || areaLocation.isBlank()) {
            _message.value = "Description and Area / Location are required."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = if (existing == null) {
                val nextSerial = (observations.value.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
                repo.createObservation(
                    workspaceId = workspaceId,
                    userId = currentUid,
                    submittedByName = submittedByName,
                    nextSerial = nextSerial,
                    observationDate = observationDate,
                    observationType = observationType,
                    description = description,
                    category = category,
                    areaLocation = areaLocation,
                    subcontractorName = subcontractorName,
                    responsiblePerson = responsiblePerson,
                    correctiveMeasure = correctiveMeasure,
                    complianceDate = complianceDate,
                    status = status,
                    reportedBy = reportedBy,
                    remarks = remarks,
                    openPhotos = newOpenPhotos,
                    closingPhotos = newClosingPhotos
                ).map { Unit }
            } else {
                repo.updateObservation(
                    existing = existing,
                    actorUid = currentUid,
                    actorName = submittedByName,
                    observationDate = observationDate,
                    observationType = observationType,
                    description = description,
                    category = category,
                    areaLocation = areaLocation,
                    subcontractorName = subcontractorName,
                    responsiblePerson = responsiblePerson,
                    correctiveMeasure = correctiveMeasure,
                    complianceDate = complianceDate,
                    status = status,
                    reportedBy = reportedBy,
                    remarks = remarks,
                    keptOpenPhotoIds = keptOpenPhotoIds,
                    newOpenPhotos = newOpenPhotos,
                    keptClosingPhotoIds = keptClosingPhotoIds,
                    newClosingPhotos = newClosingPhotos
                )
            }
            _isBusy.value = false
            res.onSuccess {
                _message.value = if (existing == null) "Observation logged." else "Observation updated."
                onSaved()
            }.onFailure { err ->
                _message.value = err.message ?: "Failed to save observation."
            }
        }
    }

    fun deleteObservation(obs: EhsObservation, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.deleteObservation(obs)
            _isBusy.value = false
            res.onSuccess {
                _message.value = "${obs.formattedSerial} deleted."
                onDeleted()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not delete observation."
            }
        }
    }

    fun saveGoodPractice(
        practiceDate: String,
        description: String,
        observedBy: String,
        remarks: String,
        photos: List<EncodedPhoto>,
        onSaved: () -> Unit
    ) {
        if (description.isBlank()) {
            _message.value = "Please describe the safety good practice."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val nextSerial = (goodPractices.value.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
            val res = repo.createGoodPractice(
                workspaceId = workspaceId,
                userId = currentUid,
                submittedByName = submittedByName,
                nextSerial = nextSerial,
                practiceDate = practiceDate,
                description = description,
                observedBy = observedBy,
                remarks = remarks,
                photos = photos
            )
            _isBusy.value = false
            res.onSuccess {
                _message.value = "Good practice recorded."
                onSaved()
            }.onFailure { err ->
                _message.value = err.message ?: "Failed to save good practice."
            }
        }
    }

    fun deleteGoodPractice(gp: GoodPractice) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.deleteGoodPractice(gp)
            _isBusy.value = false
            res.onSuccess { _message.value = "${gp.formattedSerial} deleted." }
                .onFailure { _message.value = it.message ?: "Delete failed." }
        }
    }

    suspend fun compressUri(uri: Uri): Result<EncodedPhoto> =
        PhotoProcessor.compressUriToBase64(getApplication(), uri)

    fun exportObservationsExcel(context: Context, siteProfile: SiteProfile?, fileName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val list = observations.value
            val allPhotoIds = list.flatMap { obs -> obs.openPhotoIds + obs.closingPhotoIds }.distinct()
            val photoMap = repo.getPhotosByIds(allPhotoIds)
            var stats: com.example.data.excel.ExportPhotoStats? = null
            val res = DocumentSaveHelper.createShareableExportFile(context, fileName) { os ->
                stats = EhsExcelAndPdfExporter.writeObservationsXlsx(list, photoMap, siteProfile, os)
            }
            _isBusy.value = false
            res.onSuccess { file ->
                DocumentSaveHelper.shareFile(context, file, DocumentSaveHelper.MIME_XLSX, "Share Observation Register")
                    .onSuccess {
                        _message.value = stats?.formatSummary("Observations Excel", "ready to share")
                            ?: "Ready to share $fileName"
                    }
                    .onFailure { _message.value = it.message ?: "Unable to open share sheet." }
            }.onFailure { _message.value = it.message ?: "Excel export failed." }
        }
    }

    fun saveObservationsExcelToUri(uri: Uri, siteProfile: SiteProfile?) {
        viewModelScope.launch {
            _isBusy.value = true
            val list = observations.value
            val allPhotoIds = list.flatMap { obs -> obs.openPhotoIds + obs.closingPhotoIds }.distinct()
            val photoMap = repo.getPhotosByIds(allPhotoIds)
            var stats: com.example.data.excel.ExportPhotoStats? = null
            val res = DocumentSaveHelper.writeToUri(getApplication(), uri) { os ->
                stats = EhsExcelAndPdfExporter.writeObservationsXlsx(list, photoMap, siteProfile, os)
            }
            _isBusy.value = false
            _message.value = res.fold(
                onSuccess = {
                    stats?.formatSummary("Observations Excel", "saved")
                        ?: "Observations Excel saved to device."
                },
                onFailure = { it.message ?: "Failed to save Excel file." }
            )
        }
    }

    fun exportObservationsPdf(context: Context, siteProfile: SiteProfile?, fileName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val list = observations.value
            val allIds = list.flatMap { it.openPhotoIds.take(6) + it.closingPhotoIds.take(6) }.distinct()
            val photoMap = repo.getPhotosByIds(allIds)
            var stats: com.example.data.excel.ExportPhotoStats? = null
            val res = DocumentSaveHelper.createShareableExportFile(context, fileName) { os ->
                stats = EhsExcelAndPdfExporter.writeObservationsPdf(list, photoMap, siteProfile, os)
            }
            _isBusy.value = false
            res.onSuccess { file ->
                DocumentSaveHelper.shareFile(context, file, DocumentSaveHelper.MIME_PDF, "Share Observation PDF")
                    .onSuccess {
                        _message.value = stats?.formatSummary("Observations PDF", "ready to share")
                            ?: "Ready to share $fileName"
                    }
                    .onFailure { _message.value = it.message ?: "Unable to open share sheet." }
            }.onFailure { _message.value = it.message ?: "PDF export failed." }
        }
    }

    fun saveObservationsPdfToUri(uri: Uri, siteProfile: SiteProfile?) {
        viewModelScope.launch {
            _isBusy.value = true
            val list = observations.value
            val allIds = list.flatMap { it.openPhotoIds.take(6) + it.closingPhotoIds.take(6) }.distinct()
            val photoMap = repo.getPhotosByIds(allIds)
            var stats: com.example.data.excel.ExportPhotoStats? = null
            val res = DocumentSaveHelper.writeToUri(getApplication(), uri) { os ->
                stats = EhsExcelAndPdfExporter.writeObservationsPdf(list, photoMap, siteProfile, os)
            }
            _isBusy.value = false
            _message.value = res.fold(
                onSuccess = {
                    stats?.formatSummary("Observations PDF", "saved")
                        ?: "Observations PDF saved to device."
                },
                onFailure = { it.message ?: "Failed to save PDF file." }
            )
        }
    }

    fun exportGoodPracticesExcel(context: Context, siteProfile: SiteProfile?, fileName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val list = goodPractices.value
            val allIds = list.flatMap { it.photoIds }.distinct()
            val photoMap = repo.getPhotosByIds(allIds)
            var stats: com.example.data.excel.ExportPhotoStats? = null
            val res = DocumentSaveHelper.createShareableExportFile(context, fileName) { os ->
                stats = EhsExcelAndPdfExporter.writeGoodPracticesXlsx(list, photoMap, siteProfile, os)
            }
            _isBusy.value = false
            res.onSuccess { file ->
                DocumentSaveHelper.shareFile(context, file, DocumentSaveHelper.MIME_XLSX, "Share Good Practices Excel")
                    .onSuccess {
                        _message.value = stats?.formatSummary("Good Practices Excel", "ready to share")
                            ?: "Ready to share $fileName"
                    }
                    .onFailure { _message.value = it.message ?: "Unable to open share sheet." }
            }.onFailure { _message.value = it.message ?: "Excel export failed." }
        }
    }

    fun saveGoodPracticesExcelToUri(uri: Uri, siteProfile: SiteProfile?) {
        viewModelScope.launch {
            _isBusy.value = true
            val list = goodPractices.value
            val allIds = list.flatMap { it.photoIds }.distinct()
            val photoMap = repo.getPhotosByIds(allIds)
            var stats: com.example.data.excel.ExportPhotoStats? = null
            val res = DocumentSaveHelper.writeToUri(getApplication(), uri) { os ->
                stats = EhsExcelAndPdfExporter.writeGoodPracticesXlsx(list, photoMap, siteProfile, os)
            }
            _isBusy.value = false
            _message.value = res.fold(
                onSuccess = {
                    stats?.formatSummary("Good Practices Excel", "saved")
                        ?: "Good Practices Excel saved to device."
                },
                onFailure = { it.message ?: "Failed to save Excel file." }
            )
        }
    }

    fun exportGoodPracticesPdf(context: Context, siteProfile: SiteProfile?, fileName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val list = goodPractices.value
            val allIds = list.flatMap { it.photoIds.take(6) }.distinct()
            val photoMap = repo.getPhotosByIds(allIds)
            var stats: com.example.data.excel.ExportPhotoStats? = null
            val res = DocumentSaveHelper.createShareableExportFile(context, fileName) { os ->
                stats = EhsExcelAndPdfExporter.writeGoodPracticesPdf(list, photoMap, siteProfile, os)
            }
            _isBusy.value = false
            res.onSuccess { file ->
                DocumentSaveHelper.shareFile(context, file, DocumentSaveHelper.MIME_PDF, "Share Good Practices PDF")
                    .onSuccess {
                        _message.value = stats?.formatSummary("Good Practices PDF", "ready to share")
                            ?: "Ready to share $fileName"
                    }
                    .onFailure { _message.value = it.message ?: "Unable to open share sheet." }
            }.onFailure { _message.value = it.message ?: "PDF export failed." }
        }
    }

    fun saveGoodPracticesPdfToUri(uri: Uri, siteProfile: SiteProfile?) {
        viewModelScope.launch {
            _isBusy.value = true
            val list = goodPractices.value
            val allIds = list.flatMap { it.photoIds.take(6) }.distinct()
            val photoMap = repo.getPhotosByIds(allIds)
            var stats: com.example.data.excel.ExportPhotoStats? = null
            val res = DocumentSaveHelper.writeToUri(getApplication(), uri) { os ->
                stats = EhsExcelAndPdfExporter.writeGoodPracticesPdf(list, photoMap, siteProfile, os)
            }
            _isBusy.value = false
            _message.value = res.fold(
                onSuccess = {
                    stats?.formatSummary("Good Practices PDF", "saved")
                        ?: "Good Practices PDF saved to device."
                },
                onFailure = { it.message ?: "Failed to save PDF file." }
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
            return EhsViewModel(application, workspaceId, currentUid, submittedByName) as T
        }
    }
}
